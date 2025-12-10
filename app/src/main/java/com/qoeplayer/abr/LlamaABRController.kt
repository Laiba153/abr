/**
 * QoE ABR Evaluator - LLAMA Algorithm Implementation
 * 
 * LLAMA (Low Latency Adaptive Media Algorithm)
 * 
 * Algorithm Reference:
 * 1. harmonicMeanSize ← 20 (configurable)
 * 2. for segment, n do
 * 3.   lastThroughput ← Calculate throughput of the previous segment
 * 4.   harmonicMean ← Calculate harmonic mean of throughput of the previous harmonicMeanSize segments
 * 5.   if lastThroughput < currentQualityBitrate then
 * 6.     Reduce quality representation by one if possible
 * 7.   else if harmonicMean > nextQualityBitrate and lastThroughput > nextQualityBitrate then
 * 8.     Increase quality representation by one if possible
 * 9.   else
 * 10.    Keep the same quality representation
 * 11.  end if
 * 12. end for
 */

package com.qoeplayer.abr

import com.qoeplayer.settings.SettingsManager
import com.qoeplayer.utils.MobileDeviceResourceMonitor

class LlamaABRController(
    private val settings: SettingsManager
) : BaseABRAlgorithm() {

    override val algorithmType = ABRAlgorithmType.LLAMA

    private var lastHarmonicMean: Long = 0L
    private var lastRecommendedBitrate: Long = 0L
    private var qualityChangeCount: Int = 0
    private var totalDecisions: Int = 0

    override fun getRecommendedQuality(deviceState: MobileDeviceResourceMonitor?): ABRDecision {
        if (qualityRepresentations.isEmpty()) {
            return createDecision(0, "No quality representations available")
        }

        totalDecisions++

        // Load settings dynamically
        val params = settings.get()
        val harmonicSize = params.harmonicMeanSize
//        val safetyFactor = params.throughputSafety
        val resourceAware = params.enableResourceAwareness
        val cpuUsage = deviceState?.getCpuUsagePercent() ?: 0f
        val cpuLimit = params.cpuThreshold
//        val lowLatency = params.lowLatencyMode

        val currentBitrate = getQualityBitrate(currentQualityIndex)
        val nextBitrate = getQualityBitrate(currentQualityIndex + 1)
        val harmonicMean = calculateHarmonicMean(
            throughputHistory.takeLast(harmonicSize)
        )
        lastHarmonicMean = harmonicMean

        val previousIndex = currentQualityIndex
        var reason = ""

//        if (deviceState?.isResourceStressed() == true) {
//            if (currentQualityIndex > 0) {
//                _currentQualityIndex--
//                reason = "Device resource stress detected - reducing quality"
//            }
//        }
        // Device resource awareness
        if (resourceAware && cpuUsage > cpuLimit && currentQualityIndex > 0) {
//            if (currentQualityIndex > 0) {
//                _currentQualityIndex--
//                reason = "Device CPU > threshold - reducing quality"
//            }
            _currentQualityIndex = maxOf(0, currentQualityIndex - 1)
            reason = "Device CPU above threshold - reducing quality"
        }
        // Instant throughput check
        else if (lastThroughput > 0 && lastThroughput < currentBitrate && currentQualityIndex > 0) {
            _currentQualityIndex = maxOf(0, currentQualityIndex - 1)
            reason = "Instant throughput below current bitrate - reducing quality"
        }
        // Harmonic mean + throughput upgrade
        else if (harmonicMean > nextBitrate && lastThroughput > nextBitrate) {
            if (currentQualityIndex < qualityRepresentations.size - 1) {
                _currentQualityIndex = minOf(currentQualityIndex + 1, qualityRepresentations.size - 1)
                reason = "Harmonic + instant throughput support upgrade"
            }
        } else {
            reason = "Maintaining current quality level"
        }

        // Apply low-latency adjustment
//        if (lowLatency && _currentQualityIndex > 0) {
//            // Prefer slightly lower quality to reduce buffer
//            _currentQualityIndex = (_currentQualityIndex - 1).coerceAtLeast(0)
//            reason += " | Low-latency mode applied"
//        }

        if (previousIndex != currentQualityIndex) {
            qualityChangeCount++
        }

        // Apply throughput safety factor
//        val safeIndex = findBestQualityForBandwidth(lastThroughput, safetyFactor)
//        if (safeIndex < currentQualityIndex) {
//            _currentQualityIndex = safeIndex
//            reason += " | Throughput safety applied"
//        }

        lastRecommendedBitrate = getQualityBitrate(currentQualityIndex)

        return createDecision(currentQualityIndex, reason)
    }

    override fun getAlgorithmState(): Map<String, Any> {
        return mapOf(
//            "algorithm" to "LLAMA",
//            "currentQualityIndex" to currentQualityIndex,
//            "lastThroughput" to lastThroughput,
//            "harmonicMean" to lastHarmonicMean,
//            "recommendedBitrate" to lastRecommendedBitrate,
//            "sampleCount" to throughputHistory.size,
//            "harmonicMeanSize" to settings.harmonicMeanSize,
//            "qualityChanges" to qualityChangeCount,
//            "totalDecisions" to totalDecisions,
//            "switchRate" to if (totalDecisions > 0) qualityChangeCount.toFloat() / totalDecisions else 0f,
//            "resourceAware" to settings.enableResourceAwareness,
//            "cpuThreshold" to settings.cpuThreshold,
//            "lowLatencyMode" to settings.lowLatencyMode,
//            "throughputSafety" to settings.throughputSafety

            "algorithm" to "LLAMA",
            "currentQualityIndex" to currentQualityIndex,
            "lastThroughput" to lastThroughput,
            "harmonicMean" to lastHarmonicMean,
            "recommendedBitrate" to lastRecommendedBitrate,
            "sampleCount" to throughputHistory.size,
            "harmonicMeanSize" to settings.get().harmonicMeanSize,
            "qualityChanges" to qualityChangeCount,
            "totalDecisions" to totalDecisions,
            "switchRate" to if (totalDecisions > 0) qualityChangeCount.toFloat() / totalDecisions else 0f

        )
    }

    override fun reset() {
        super.reset()
        lastHarmonicMean = 0L
        lastRecommendedBitrate = 0L
        qualityChangeCount = 0
        totalDecisions = 0
    }
}
