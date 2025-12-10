/**
 * QoE ABR Evaluator - Player Manager
 *
 * This class manages the ExoPlayer instance with full ABR algorithm integration.
 * It coordinates between the player, ABR algorithm, bandwidth meter, and metrics collection.
 */

package com.qoeplayer.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import com.qoeplayer.abr.*
import com.qoeplayer.models.*
import com.qoeplayer.monitors.DeviceResourceMonitor
import com.qoeplayer.network.NetworkSimulator
import com.qoeplayer.settings.SettingsManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.IOException

/**
 * Player state for UI updates
 */
data class PlayerState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPosition: Long = 0L,
    val duration: Long = 0L,
    val bufferLevel: Long = 0L,
    val currentQualityIndex: Int = 0,
    val currentBitrate: Long = 0L,
    val currentResolution: String = "Unknown",
    val error: String? = null,
)

/**
 * QoE Player Manager with full ABR integration
 */
@OptIn(UnstableApi::class)
class QoEPlayerManager(
    private val context: Context,
    private val algorithmType: ABRAlgorithmType = ABRAlgorithmType.LLAMA,
    private val networkSimulator: NetworkSimulator? = null,
) {
    private var exoPlayer: ExoPlayer? = null
    private var abrTrackSelector: ABRTrackSelector? = null
    private var bandwidthMeter: ABRBandwidthMeter? = null
    private var deviceMonitor: DeviceResourceMonitor? = null

    private val abrAlgorithm: ABRAlgorithm = createAlgorithm(algorithmType)

    private val _playerState = MutableStateFlow(PlayerState())
    val playerState: StateFlow<PlayerState> = _playerState

    private val _currentMetrics = MutableStateFlow(QoEMetrics())
    val currentMetrics: StateFlow<QoEMetrics> = _currentMetrics

    private val metricsHistory = mutableListOf<QoEMetrics>()
    private var metricsJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private var totalStallDuration = 0L
    private var stallCount = 0
    private var lastStallStart = 0L
    private var qualityHistory = mutableListOf<Int>()
    private var throughputHistory = mutableListOf<Long>()
    private var sessionStartTime = 0L

    private val settingsManager = SettingsManager(context)

    private var onMetricsUpdate: ((QoEMetrics) -> Unit)? = null
    private var onError: ((String) -> Unit)? = null

    private fun createAlgorithm(type: ABRAlgorithmType): ABRAlgorithm {
        return when (type) {
            ABRAlgorithmType.LLAMA -> LlamaABRController(settingsManager)
            ABRAlgorithmType.LOL_PLUS -> LOLPlusController(settingsManager)
            ABRAlgorithmType.L2A -> L2AController(settingsManager)
            ABRAlgorithmType.FAST_ABR -> FastABRController(settingsManager)
            ABRAlgorithmType.BOLA -> BOLAController(settingsManager)
            ABRAlgorithmType.STALLION -> StallionController(settingsManager)
        }
    }

    /**
     * Initialize the player with ABR integration
     */
    fun initialize() {
        deviceMonitor = DeviceResourceMonitor(context)
        deviceMonitor?.initialize()

        bandwidthMeter = ABRBandwidthMeter(context, networkSimulator)
        bandwidthMeter?.setOnThroughputMeasuredListener { throughput, segmentInfo ->
            abrTrackSelector?.reportThroughput(throughput, segmentInfo)
            throughputHistory.add(throughput)
        }

        abrTrackSelector = ABRTrackSelector(context, abrAlgorithm, deviceMonitor)
        abrTrackSelector?.setOnQualityChangedListener { index, bitrate, reason ->
            qualityHistory.add(index)
        }

        exoPlayer = ExoPlayer.Builder(context)
            .setTrackSelector(abrTrackSelector!!)
            .setBandwidthMeter(bandwidthMeter!!)
            .build()

        abrTrackSelector?.setPlayer(exoPlayer!!)

        setupPlayerListeners()

        sessionStartTime = System.currentTimeMillis()
    }

    private fun setupPlayerListeners() {
        exoPlayer?.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _playerState.value = _playerState.value.copy(isPlaying = isPlaying)
            }

            override fun onPlaybackStateChanged(state: Int) {
                val isBuffering = state == Player.STATE_BUFFERING

                if (isBuffering && !_playerState.value.isBuffering) {
                    lastStallStart = System.currentTimeMillis()
                } else if (!isBuffering && _playerState.value.isBuffering && lastStallStart > 0) {
                    val stallDuration = System.currentTimeMillis() - lastStallStart
                    if (stallDuration > 100) {
                        totalStallDuration += stallDuration
                        stallCount++
                    }
                    lastStallStart = 0L
                }

                _playerState.value = _playerState.value.copy(isBuffering = isBuffering)
            }

            override fun onPlayerError(error: PlaybackException) {
                val errorMessage = "Playback error: ${error.message ?: "Unknown"}"
                _playerState.value = _playerState.value.copy(error = errorMessage)
                onError?.invoke(errorMessage)
            }
        })

        exoPlayer?.addAnalyticsListener(object : AnalyticsListener {
            override fun onLoadCompleted(
                eventTime: AnalyticsListener.EventTime,
                loadEventInfo: LoadEventInfo,
                mediaLoadData: MediaLoadData,
            ) {
                if (mediaLoadData.dataType == androidx.media3.common.C.DATA_TYPE_MEDIA) {
                    val downloadTime = loadEventInfo.loadDurationMs
                    val bytesLoaded = loadEventInfo.bytesLoaded

                    if (downloadTime > 0 && bytesLoaded > 0) {
                        val throughput = (bytesLoaded * 8 * 1000) / downloadTime
                        abrTrackSelector?.reportThroughput(
                            throughput, SegmentInfo(
                                index = 0,
                                durationMs = 4000,
                                sizeBytes = bytesLoaded,
                                bitrate = throughput,
                                downloadTimeMs = downloadTime
                            )
                        )
                    }
                }
            }

            override fun onLoadError(
                eventTime: AnalyticsListener.EventTime,
                loadEventInfo: LoadEventInfo,
                mediaLoadData: MediaLoadData,
                error: IOException,
                wasCanceled: Boolean,
            ) {
            }
        })
    }

    /**
     * Start playing a stream
     */
    fun play(streamUrl: String) {
        val mediaItem = MediaItem.fromUri(streamUrl)
        exoPlayer?.setMediaItem(mediaItem)
        exoPlayer?.prepare()
        exoPlayer?.playWhenReady = true

        startMetricsCollection()
    }

    /**
     * Pause playback
     */
    fun pause() {
        exoPlayer?.pause()
    }

    /**
     * Resume playback
     */
    fun resume() {
        exoPlayer?.play()
    }

    /**
     * Stop playback
     */
    fun stop() {
        metricsJob?.cancel()
        exoPlayer?.stop()
    }

    /**
     * Release resources
     */
    fun release() {
        stop()
        exoPlayer?.release()
        deviceMonitor?.cleanup()
        scope.cancel()
    }

    /**
     * Get the ExoPlayer instance for UI binding
     */
    fun getPlayer(): ExoPlayer? = exoPlayer

    /**
     * Start collecting metrics
     */
    private fun startMetricsCollection() {
        metricsJob?.cancel()
        metricsJob = scope.launch {
            while (isActive) {
                collectAndEmitMetrics()
                delay(1000)
            }
        }
    }

    private suspend fun collectAndEmitMetrics() {
        val player = exoPlayer ?: return
        val monitor = deviceMonitor ?: return
        val selector = abrTrackSelector ?: return

        val videoFormat = player.videoFormat
        val bitrate = videoFormat?.bitrate?.toLong() ?: 0L
        val width = videoFormat?.width ?: 0
        val height = videoFormat?.height ?: 0
        val resolution = if (width > 0 && height > 0) "${width}x${height}" else "Unknown"

        val bufferMs = player.bufferedPosition - player.currentPosition
        selector.reportBufferLevel(bufferMs)

        val droppedFrames = player.videoDecoderCounters?.droppedBufferCount ?: 0

        val resourceState = withContext(Dispatchers.IO) {
            monitor.getResourceState()
        }

        val sessionDuration = System.currentTimeMillis() - sessionStartTime
        val rebufferRatio = if (sessionDuration > 0) {
            totalStallDuration.toFloat() / sessionDuration
        } else 0f

        val qualityVariability = calculateQualityVariability()

        val vmaf = VideoQualityEstimator.estimateVMAF(bitrate, width, height)
        val ssim = VideoQualityEstimator.estimateSSIM(bitrate, width, height)
        val psnr = VideoQualityEstimator.estimatePSNR(bitrate, width, height)

        val mos = ITUP1203Estimator.estimateMOS(
            bitrate, resolution, rebufferRatio, stallCount, qualityVariability
        )

        val decision = selector.getABRRecommendation()

        val metrics = QoEMetrics(
            timestamp = System.currentTimeMillis(),
            bitrate = bitrate,
            resolution = resolution,
            width = width,
            height = height,
            bufferDurationMs = bufferMs,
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
            qualityVariability = qualityVariability,
            rebufferRatio = rebufferRatio,
            stallDurationMs = totalStallDuration,
            stallCount = stallCount,
            ituP1203Mos = mos,
            algorithmRecommendedBitrate = decision.bitrate,
            throughput = resourceState.estimatedThroughput,
            storageUsedMb = resourceState.storageUsedMb
        )

        _currentMetrics.value = metrics
        metricsHistory.add(metrics)

        _playerState.value = _playerState.value.copy(
            currentPosition = player.currentPosition,
            duration = player.duration,
            bufferLevel = bufferMs,
            currentQualityIndex = decision.qualityIndex,
            currentBitrate = bitrate,
            currentResolution = resolution
        )

        onMetricsUpdate?.invoke(metrics)
    }

    private fun calculateQualityVariability(): Float {
        if (qualityHistory.size < 2) return 0f

        var totalVariation = 0f
        for (i in 1 until qualityHistory.size) {
            totalVariation += kotlin.math.abs(qualityHistory[i] - qualityHistory[i - 1]).toFloat()
        }

        return totalVariation / (qualityHistory.size - 1)
    }

    /**
     * Get all collected metrics
     */
    fun getMetricsHistory(): List<QoEMetrics> = metricsHistory.toList()

    /**
     * Get algorithm state for debugging
     */
    fun getAlgorithmState(): Map<String, Any> {
        return abrTrackSelector?.getAlgorithmState() ?: emptyMap()
    }

    /**
     * Set metrics update callback
     */
    fun setOnMetricsUpdateListener(listener: (QoEMetrics) -> Unit) {
        onMetricsUpdate = listener
    }

    /**
     * Set error callback
     */
    fun setOnErrorListener(listener: (String) -> Unit) {
        onError = listener
    }

    /**
     * Get session summary
     */
    fun getSessionSummary(): AlgorithmTestResult {
        val sessionDuration = System.currentTimeMillis() - sessionStartTime

        return AlgorithmTestResult(
            algorithm = algorithmType.displayName,
            videoName = "Live Session",
            testDurationMs = sessionDuration,
            avgBitrate = if (metricsHistory.isNotEmpty()) {
                metricsHistory.map { it.bitrate }.average().toLong()
            } else 0L,
            avgVmaf = if (metricsHistory.isNotEmpty()) {
                metricsHistory.map { it.vmafScore }.average().toFloat()
            } else 0f,
            avgMos = if (metricsHistory.isNotEmpty()) {
                metricsHistory.map { it.ituP1203Mos }.average().toFloat()
            } else 0f,
            rebufferRatio = if (sessionDuration > 0) {
                totalStallDuration.toFloat() / sessionDuration
            } else 0f,
            totalStallDurationMs = totalStallDuration,
            stallCount = stallCount,
            qualitySwitches = countQualitySwitches(),
            qualityVariability = calculateQualityVariability(),
            avgLatencyMs = if (metricsHistory.isNotEmpty()) {
                metricsHistory.map { it.latencyMs }.average().toLong()
            } else 0L,
            avgCpuUsage = if (metricsHistory.isNotEmpty()) {
                metricsHistory.map { it.cpuUsage }.average().toFloat()
            } else 0f,
            avgMemoryMb = if (metricsHistory.isNotEmpty()) {
                metricsHistory.map { it.memoryUsageMb }.average().toLong()
            } else 0L,
            batteryDrainPercent = deviceMonitor?.getBatteryDrain() ?: 0,
            storageUsedMb = (deviceMonitor?.getStorageUsed() ?: 0L) / (1024 * 1024)
        )
    }

    private fun countQualitySwitches(): Int {
        var switches = 0
        for (i in 1 until qualityHistory.size) {
            if (qualityHistory[i] != qualityHistory[i - 1]) {
                switches++
            }
        }
        return switches
    }
}
