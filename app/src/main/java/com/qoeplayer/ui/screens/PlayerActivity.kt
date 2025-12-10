/**
 * QoE ABR Evaluator - Player Activity
 *
 * Video player screen with ExoPlayer and real-time QoE metrics
 */

package com.qoeplayer.ui.screens

import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.qoeplayer.DEFAULT_STREAM_URL
import com.qoeplayer.abr.*
import com.qoeplayer.logging.SessionLogger
import com.qoeplayer.models.*
import com.qoeplayer.monitors.DeviceResourceMonitor
import com.qoeplayer.settings.SettingsManager
import com.qoeplayer.ui.components.QoEMetricsPanel
import com.qoeplayer.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class PlayerActivity : ComponentActivity() {
    private var streamUrl: String = DEFAULT_STREAM_URL
    private var algorithmName: String = "LLAMA"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        streamUrl = intent.getStringExtra("STREAM_URL") ?: DEFAULT_STREAM_URL
        algorithmName = intent.getStringExtra("ALGORITHM") ?: "LLAMA"

        setContent {
            QoEABREvaluatorTheme {
                PlayerScreen(
                    streamUrl = streamUrl,
                    algorithmName = algorithmName,
                    onBackPressed = { finish() }
                )
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    streamUrl: String,
    algorithmName: String,
    onBackPressed: () -> Unit,
) {
    val context = LocalContext.current
    val settingsManager = remember { SettingsManager(context) } // load saved settings
    val scope = rememberCoroutineScope()

    val sessionLogger = remember { SessionLogger(context) }
    val deviceMonitor = remember { DeviceResourceMonitor(context) }
    val abrController = remember {
        when (algorithmName.uppercase()) {
            "LOL+", "LOLPLUS" -> LOLPlusController(settingsManager)
            "L2A" -> L2AController(settingsManager)
            "FASTABR", "FAST_ABR" -> FastABRController(settingsManager)
            "BOLA" -> BOLAController(settingsManager)
            "STALLION" -> StallionController(settingsManager)
            else -> LlamaABRController(settingsManager)
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var hasError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var currentMetrics by remember { mutableStateOf(QoEMetrics()) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            val mediaItem = MediaItem.fromUri(streamUrl)
            setMediaItem(mediaItem)
            prepare()
            playWhenReady = true
        }
    }

    LaunchedEffect(Unit) {
        val sampleQualities = listOf(
            QualityRepresentation(0, 500_000, 640, 360),
            QualityRepresentation(1, 1_000_000, 854, 480),
            QualityRepresentation(2, 2_500_000, 1280, 720),
            QualityRepresentation(3, 5_000_000, 1920, 1080),
            QualityRepresentation(4, 8_000_000, 2560, 1440)
        )
        abrController.initialize(sampleQualities)
        deviceMonitor.initialize()
        sessionLogger.startSession(streamUrl, algorithmName)
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
            }

            override fun onPlayerError(error: PlaybackException) {
                hasError = true
                errorMessage = "Playback error: ${error.message ?: "Unknown error"}"
            }
        }

        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            deviceMonitor.cleanup()
            sessionLogger.endSession()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)

            scope.launch {
                val resourceState = deviceMonitor.getResourceState()

                val videoFormat = exoPlayer.videoFormat
                val bitrate = videoFormat?.bitrate?.toLong() ?: 0L
                val width = videoFormat?.width ?: 0
                val height = videoFormat?.height ?: 0
                val resolution = if (width > 0 && height > 0) "${width}x${height}" else "Unknown"

                val bufferedPosition = exoPlayer.bufferedPosition
                val currentPosition = exoPlayer.currentPosition
                val bufferDuration = bufferedPosition - currentPosition

                val droppedFrames = exoPlayer.videoDecoderCounters?.droppedBufferCount ?: 0

                if (bitrate > 0) {
                    abrController.recordThroughput(bitrate)
                }
                abrController.recordBufferLevel(bufferDuration)

                val decision = abrController.getRecommendedQuality(resourceState)

                val vmaf = VideoQualityEstimator.estimateVMAF(bitrate, width, height)
                val ssim = VideoQualityEstimator.estimateSSIM(bitrate, width, height)
                val psnr = VideoQualityEstimator.estimatePSNR(bitrate, width, height)

                val mos = ITUP1203Estimator.estimateMOS(
                    bitrate, resolution, 0f, 0, 0f
                )

                currentMetrics = QoEMetrics(
                    timestamp = System.currentTimeMillis(),
                    bitrate = bitrate,
                    resolution = resolution,
                    width = width,
                    height = height,
                    bufferDurationMs = bufferDuration,
                    droppedFrames = droppedFrames,
                    batteryLevel = resourceState.batteryLevel,
                    wifiStrength = resourceState.wifiStrengthDbm,
                    cpuUsage = resourceState.cpuUsage,
                    memoryUsageMb = resourceState.memoryUsageMb,
                    networkType = resourceState.networkType,
                    latencyMs = resourceState.latencyMs,
                    vmafScore = vmaf,
                    ssim = ssim,
                    psnr = psnr,
                    ituP1203Mos = mos,
                    algorithmRecommendedBitrate = decision.bitrate,
                    throughput = resourceState.estimatedThroughput
                )

                sessionLogger.logMetrics(currentMetrics)
            }
        }
    }

    if (hasError) {
        AlertDialog(
            onDismissRequest = { hasError = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Error,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text("Playback Error", fontWeight = FontWeight.Bold) },
            text = { Text(errorMessage) },
            confirmButton = {
                TextButton(onClick = onBackPressed) {
                    Text("Go Back")
                }
            },
            dismissButton = {
                TextButton(onClick = { hasError = false }) {
                    Text("Dismiss")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "QoE Player - $algorithmName",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        StreamStatusIndicator(isPlaying = isPlaying, isBuffering = isBuffering)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackPressed) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = true
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    )
                }

                SessionInfoCard(
                    sessionId = sessionLogger.getCurrentSessionId() ?: "N/A",
                    entryCount = sessionLogger.getCurrentSessionEntryCount(),
                    streamUrl = streamUrl,
                    algorithm = algorithmName
                )

                Text(
                    text = "Real-time QoE Metrics",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )

                QoEMetricsPanel(
                    metrics = currentMetrics,
                    algorithmName = algorithmName,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun StreamStatusIndicator(isPlaying: Boolean, isBuffering: Boolean) {
    val statusColor = when {
        isBuffering -> Color.Yellow
        isPlaying -> MetricGreen
        else -> MetricRed
    }

    val statusText = when {
        isBuffering -> "Buffering"
        isPlaying -> "Live"
        else -> "Stopped"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(
                color = statusColor.copy(alpha = 0.2f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Circle,
            contentDescription = null,
            modifier = Modifier.size(8.dp),
            tint = statusColor
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun SessionInfoCard(
    sessionId: String,
    entryCount: Int,
    streamUrl: String,
    algorithm: String,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Session: ${sessionId.takeLast(12)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Logged: $entryCount entries",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Algorithm: $algorithm",
                    style = MaterialTheme.typography.labelMedium,
                    color = getAlgorithmColor(algorithm),
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = streamUrl.take(60) + if (streamUrl.length > 60) "..." else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1
            )
        }
    }
}
