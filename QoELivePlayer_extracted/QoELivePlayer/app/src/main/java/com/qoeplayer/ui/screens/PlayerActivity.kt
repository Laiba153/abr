/**
 * QoE Live Player - Android Application for Thesis Demonstration
 * 
 * PlayerActivity.kt - Video player screen with ExoPlayer and real-time QoE metrics
 * 
 * This activity provides:
 * - ExoPlayer video playback for HLS/DASH streams
 * - Real-time QoE metrics display (updated every 1 second)
 * - LLAMA adaptive bitrate algorithm integration
 * - Session logging to JSON file
 */

package com.qoeplayer.ui.screens

import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.qoeplayer.abr.LlamaABRController
import com.qoeplayer.logging.SessionLogger
import com.qoeplayer.models.QoEMetrics
import com.qoeplayer.models.QualityRepresentation
import com.qoeplayer.monitors.DeviceResourceMonitor
import com.qoeplayer.ui.components.QoEMetricsPanel
import com.qoeplayer.ui.theme.MetricGreen
import com.qoeplayer.ui.theme.MetricRed
import com.qoeplayer.ui.theme.QoELivePlayerTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class PlayerActivity : ComponentActivity() {
    private var streamUrl: String = DEFAULT_STREAM_URL
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Get stream URL from intent
        streamUrl = intent.getStringExtra("STREAM_URL") ?: DEFAULT_STREAM_URL
        
        setContent {
            QoELivePlayerTheme {
                PlayerScreen(
                    streamUrl = streamUrl,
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
    onBackPressed: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    // Initialize components
    val sessionLogger = remember { SessionLogger(context) }
    val deviceMonitor = remember { DeviceResourceMonitor(context) }
    val llamaController = remember { LlamaABRController(harmonicMeanSize = 20) }
    
    // Player state
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var hasError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    
    // QoE Metrics state
    var currentMetrics by remember { mutableStateOf(QoEMetrics()) }
    
    // ExoPlayer instance
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            // Set up media item
            val mediaItem = MediaItem.fromUri(streamUrl)
            setMediaItem(mediaItem)
            prepare()
            playWhenReady = true
        }
    }
    
    // Initialize LLAMA with sample quality representations
    // In a real implementation, these would be extracted from the stream manifest
    LaunchedEffect(Unit) {
        val sampleQualities = listOf(
            QualityRepresentation(0, 500_000, 640, 360),    // 360p
            QualityRepresentation(1, 1_000_000, 854, 480),  // 480p
            QualityRepresentation(2, 2_500_000, 1280, 720), // 720p
            QualityRepresentation(3, 5_000_000, 1920, 1080),// 1080p
            QualityRepresentation(4, 8_000_000, 2560, 1440) // 1440p
        )
        llamaController.initialize(sampleQualities)
        
        // Initialize device monitor
        deviceMonitor.initialize()
        
        // Start session logging
        sessionLogger.startSession(streamUrl)
    }
    
    // Player event listener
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
                errorMessage = when {
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> 
                        "Network connection failed. Please check your internet connection."
                    
                    error.message?.contains("403") == true ||
                    error.message?.contains("Forbidden") == true ->
                        "Access denied (403 Forbidden). This stream URL is no longer available or requires authentication.\n\nTry one of these working test streams:\n\n" +
                        "• DASH: https://livesim.dashif.org/livesim/testpic_2s/Manifest.mpd\n\n" +
                        "• HLS: https://cph-p2p-msl.akamaized.net/hls/live/2000341/test/master.m3u8"
                    
                    error.message?.contains("404") == true ||
                    error.message?.contains("Not Found") == true ->
                        "Stream not found (404). The URL may be incorrect or the stream is offline."
                    
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
                        "Invalid stream format. Please verify the URL is a valid HLS (.m3u8) or DASH (.mpd) stream."
                    
                    else -> "Playback error: ${error.message ?: "Unknown error"}\n\nError code: ${error.errorCode}"
                }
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
    
    // Metrics collection loop - runs every 1 second
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000) // 1 second interval
            
            scope.launch {
                // Collect device resource state
                val resourceState = deviceMonitor.getResourceState()
                
                // Get player metrics
                val videoFormat = exoPlayer.videoFormat
                val bitrate = videoFormat?.bitrate?.toLong() ?: 0L
                val width = videoFormat?.width ?: 0
                val height = videoFormat?.height ?: 0
                val resolution = if (width > 0 && height > 0) "${width}x${height}" else "Unknown"
                
                // Buffer info
                val bufferedPosition = exoPlayer.bufferedPosition
                val currentPosition = exoPlayer.currentPosition
                val bufferDuration = bufferedPosition - currentPosition
                
                // Dropped frames (from decoder counters if available)
                val droppedFrames = exoPlayer.videoDecoderCounters?.droppedBufferCount ?: 0
                
                // Record throughput for LLAMA
                if (bitrate > 0) {
                    llamaController.recordThroughput(bitrate)
                }
                
                // Get LLAMA recommendation
                val recommendedIndex = llamaController.getRecommendedQualityIndex(resourceState)
                val llamaBitrate = llamaController.getRecommendedBitrate()
                
                // Create metrics object
                currentMetrics = QoEMetrics(
                    timestamp = System.currentTimeMillis(),
                    bitrate = bitrate,
                    resolution = resolution,
                    bufferDurationMs = bufferDuration,
                    droppedFrames = droppedFrames,
                    batteryLevel = resourceState.batteryLevel,
                    wifiStrength = resourceState.wifiStrengthDbm,
                    cpuUsage = resourceState.cpuUsage,
                    memoryUsageMb = resourceState.memoryUsageMb,
                    networkType = resourceState.networkType,
                    llamaPredictedBitrate = llamaBitrate,
                    latencyMs = resourceState.latencyMs
                )
                
                // Log metrics
                sessionLogger.logMetrics(currentMetrics)
            }
        }
    }
    
    // Error Dialog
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
            title = {
                Text(
                    text = "Playback Error",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Start
                )
            },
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "QoE Player",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        // Live indicator
                        StreamStatusIndicator(
                            isPlaying = isPlaying,
                            isBuffering = isBuffering
                        )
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
                // Video Player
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
                
                // Session Info
                SessionInfoCard(
                    sessionId = sessionLogger.getCurrentSessionId() ?: "N/A",
                    entryCount = sessionLogger.getCurrentSessionEntryCount(),
                    streamUrl = streamUrl
                )
                
                // QoE Metrics Panel
                Text(
                    text = "Real-time QoE Metrics",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                
                QoEMetricsPanel(
                    bitrate = currentMetrics.getBitrateFormatted(),
                    resolution = currentMetrics.resolution,
                    bufferDuration = currentMetrics.getBufferFormatted(),
                    droppedFrames = currentMetrics.droppedFrames.toString(),
                    batteryLevel = "${currentMetrics.batteryLevel}%",
                    wifiStrength = "${currentMetrics.wifiStrength} dBm",
                    cpuUsage = String.format("%.1f%%", currentMetrics.cpuUsage),
                    memoryUsage = "${currentMetrics.memoryUsageMb} MB",
                    networkType = currentMetrics.networkType,
                    llamaBitrate = currentMetrics.getLlamaBitrateFormatted(),
                    latency = "${currentMetrics.latencyMs} ms",
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

/**
 * Stream status indicator (playing/buffering/stopped)
 */
@Composable
fun StreamStatusIndicator(
    isPlaying: Boolean,
    isBuffering: Boolean
) {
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

/**
 * Session information card
 */
@Composable
fun SessionInfoCard(
    sessionId: String,
    entryCount: Int,
    streamUrl: String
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
            
            Text(
                text = streamUrl.take(60) + if (streamUrl.length > 60) "..." else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1
            )
        }
    }
}
