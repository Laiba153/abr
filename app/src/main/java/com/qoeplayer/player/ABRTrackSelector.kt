/**
 * QoE ABR Evaluator - Custom Track Selector for ABR Algorithm Integration
 * 
 * This component bridges ExoPlayer's track selection with our ABR algorithms.
 * It intercepts track selection decisions and uses the configured algorithm
 * to select the appropriate video quality.
 */

package com.qoeplayer.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.TrackGroup
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.BandwidthMeter
import com.qoeplayer.abr.*
import com.qoeplayer.models.DeviceResourceState
import com.qoeplayer.models.QualityRepresentation
import com.qoeplayer.models.SegmentInfo
import com.qoeplayer.monitors.DeviceResourceMonitor

/**
 * Custom Track Selector that integrates ABR algorithms with ExoPlayer
 */
@UnstableApi
class ABRTrackSelector(
    context: Context,
    private val abrAlgorithm: ABRAlgorithm,
    private val deviceMonitor: DeviceResourceMonitor? = null
) : DefaultTrackSelector(context) {
    
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentPlayer: ExoPlayer? = null
    private var lastSelectionTime = 0L
    private var qualityRepresentations: List<QualityRepresentation> = emptyList()
    
    private var onQualityChanged: ((Int, Long, String) -> Unit)? = null
    private var onThroughputUpdate: ((Long) -> Unit)? = null
    
    companion object {
        private const val MIN_SELECTION_INTERVAL_MS = 1000L
    }
    
    /**
     * Set the player reference for buffer monitoring
     */
    fun setPlayer(player: ExoPlayer) {
        currentPlayer = player
    }
    
    /**
     * Set callback for quality change events
     */
    fun setOnQualityChangedListener(listener: (Int, Long, String) -> Unit) {
        onQualityChanged = listener
    }
    
    /**
     * Set callback for throughput updates
     */
    fun setOnThroughputUpdateListener(listener: (Long) -> Unit) {
        onThroughputUpdate = listener
    }
    
    /**
     * Report throughput measurement from segment download
     */
    fun reportThroughput(throughputBps: Long, segmentInfo: SegmentInfo? = null) {
        abrAlgorithm.recordThroughput(throughputBps, segmentInfo)
        onThroughputUpdate?.invoke(throughputBps)
    }
    
    /**
     * Report buffer level update
     */
    fun reportBufferLevel(bufferMs: Long) {
        abrAlgorithm.recordBufferLevel(bufferMs)
    }
    
    /**
     * Override track selection to use ABR algorithm
     */
    override fun selectAllTracks(
        mappedTrackInfo: MappedTrackInfo,
        rendererFormatSupports: Array<Array<IntArray>>,
        rendererMixedMimeTypeAdaptationSupports: IntArray,
        params: Parameters
    ): Array<ExoTrackSelection.Definition> {

        val result = super.selectAllTracks(
            mappedTrackInfo,
            rendererFormatSupports,
            rendererMixedMimeTypeAdaptationSupports,
            params
        )

        for (rendererIndex in 0 until mappedTrackInfo.rendererCount) {
            if (mappedTrackInfo.getRendererType(rendererIndex) == C.TRACK_TYPE_VIDEO) {
                extractQualityRepresentations(mappedTrackInfo, rendererIndex)
                break
            }
        }

        return result
    }
    
    /**
     * Extract quality representations from track groups
     */
    private fun extractQualityRepresentations(
        mappedTrackInfo: MappedTrackInfo,
        rendererIndex: Int
    ) {
        val trackGroups = mappedTrackInfo.getTrackGroups(rendererIndex)
        val representations = mutableListOf<QualityRepresentation>()
        
        for (groupIndex in 0 until trackGroups.length) {
            val trackGroup = trackGroups.get(groupIndex)
            for (trackIndex in 0 until trackGroup.length) {
                val format = trackGroup.getFormat(trackIndex)
                representations.add(
                    QualityRepresentation(
                        index = representations.size,
                        bitrate = format.bitrate.toLong(),
                        width = format.width,
                        height = format.height
                    )
                )
            }
        }
        
        if (representations.isNotEmpty()) {
            qualityRepresentations = representations.sortedBy { it.bitrate }
            abrAlgorithm.initialize(qualityRepresentations)
        }
    }
    
    /**
     * Get ABR recommendation for current conditions
     */
    fun getABRRecommendation(): ABRDecision {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastSelectionTime < MIN_SELECTION_INTERVAL_MS) {
            return abrAlgorithm.getRecommendedQuality(null)
        }
        
        lastSelectionTime = currentTime
        
        currentPlayer?.let { player ->
            val bufferMs = player.bufferedPosition - player.currentPosition
            abrAlgorithm.recordBufferLevel(bufferMs)
        }
        
        val deviceState = if (deviceMonitor != null) {
            DeviceResourceState(
                cpuUsage = deviceMonitor.getCpuUsage(),
                memoryUsageMb = deviceMonitor.getMemoryUsageMb(),
                batteryLevel = deviceMonitor.getBatteryLevel(),
                isCharging = deviceMonitor.isCharging(),
                networkType = deviceMonitor.getNetworkType(),
                wifiStrengthDbm = deviceMonitor.getWifiStrengthDbm()
            )
        } else null
        
        val decision = abrAlgorithm.getRecommendedQuality(deviceState)
        
        onQualityChanged?.invoke(decision.qualityIndex, decision.bitrate, decision.reason)
        
        return decision
    }
    
    /**
     * Get current algorithm state for logging
     */
    fun getAlgorithmState(): Map<String, Any> = abrAlgorithm.getAlgorithmState()
    
    /**
     * Get current quality representations
     */
    fun getQualityRepresentations(): List<QualityRepresentation> = qualityRepresentations
    
    /**
     * Reset the algorithm state
     */
    fun reset() {
        abrAlgorithm.reset()
        qualityRepresentations = emptyList()
    }
}

/**
 * Custom Adaptive Track Selection that uses ABR algorithm decisions
 */
@UnstableApi
class ABRAdaptiveTrackSelection(
    group: TrackGroup,
    tracks: IntArray,
    private val abrTrackSelector: ABRTrackSelector,
    bandwidthMeter: BandwidthMeter
) : AdaptiveTrackSelection(
    group,
    tracks,
    C.TRACK_TYPE_VIDEO,
    bandwidthMeter,
    AdaptiveTrackSelection.DEFAULT_MIN_DURATION_FOR_QUALITY_INCREASE_MS.toLong(),
    AdaptiveTrackSelection.DEFAULT_MAX_DURATION_FOR_QUALITY_DECREASE_MS.toLong(),
    AdaptiveTrackSelection.DEFAULT_MIN_DURATION_TO_RETAIN_AFTER_DISCARD_MS.toLong(),
    Int.MAX_VALUE,        // maxWidthToDiscard
    Int.MAX_VALUE,        // maxHeightToDiscard
    AdaptiveTrackSelection.DEFAULT_BANDWIDTH_FRACTION,
    AdaptiveTrackSelection.DEFAULT_BUFFERED_FRACTION_TO_LIVE_EDGE_FOR_QUALITY_INCREASE,
    emptyList(),
    Clock.DEFAULT
) {

    override fun getSelectedIndex(): Int {
        val decision = abrTrackSelector.getABRRecommendation()
        return decision.qualityIndex.coerceIn(0, length - 1)
    }
}
