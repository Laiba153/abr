/**
 * QoE ABR Evaluator - FastABR Algorithm Implementation
 *
 * FastABR
 *
 * FastABR is designed for rapid adaptation to network changes with:
 * - Short-term throughput prediction using recent samples
 * - Aggressive quality switching for low latency scenarios
 * - Minimal computational overhead for mobile devices
 *
 * Key features:
 * - Uses sliding window of last N samples for quick response
 * - Implements fast quality switching with hysteresis
 * - Optimized for real-time streaming applications
 */

package com.qoeplayer.abr

import com.qoeplayer.models.DeviceResourceState
import com.qoeplayer.settings.SettingsManager
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class FastABRController(
    private val settings: SettingsManager,
    private val windowSize: Int = 5,
    private val upSwitchThreshold: Float = 1.2f,
    private val downSwitchThreshold: Float = 0.8f,
    private val hysteresisFactor: Float = 0.1f,
) : BaseABRAlgorithm() {

    override val algorithmType = ABRAlgorithmType.FAST_ABR

    private var shortTermThroughput: Long = 0L
    private var lastSwitchTime: Long = 0L
    private var consecutiveUpSignals: Int = 0
    private var consecutiveDownSignals: Int = 0
    private var qualityChangeCount: Int = 0
    private var totalDecisions: Int = 0
    private var fastSwitchCount: Int = 0

    companion object {
        private const val MIN_SWITCH_INTERVAL_MS = 2000L
        private const val UP_CONFIRMATION_COUNT = 2
        private const val DOWN_CONFIRMATION_COUNT = 1
        private const val SAFETY_MARGIN = 0.85f
    }

    override val currentQualityIndex: Int
        get() = _currentQualityIndex

    override fun getRecommendedQuality(deviceState: DeviceResourceState?): ABRDecision {
        if (qualityRepresentations.isEmpty()) {
            return createDecision(0, "No quality representations available")
        }

        totalDecisions++

//        val windowSize = settings.fastABRWindowSize
//        val upSwitchThreshold = settings.fastABRUpThreshold
//        val downSwitchThreshold = settings.fastABRDownThreshold
//        val hysteresisFactor = settings.fastABRHysteresis
        val cpuUsage = deviceState?.cpuUsage ?: 0f
        val cpuLimit = settings.cpuThreshold.toInt()

        val recentSamples = throughputHistory.takeLast(windowSize)
        shortTermThroughput = recentSamples.minOrNull() ?: lastThroughput

//        val recentSamples = throughputHistory.takeLast(windowSize)
//        shortTermThroughput = if (recentSamples.isNotEmpty()) {
//            recentSamples.minOrNull() ?: 0L
//        } else {
//            lastThroughput
//        }

        val previousIndex = currentQualityIndex
        val currentBitrate = getQualityBitrate(currentQualityIndex)
        val nextBitrate = getQualityBitrate(currentQualityIndex + 1)
        val prevBitrate = getQualityBitrate(currentQualityIndex - 1)

        var reason = ""
        val currentTime = System.currentTimeMillis()
        val timeSinceLastSwitch = currentTime - lastSwitchTime

//        if (deviceState?.isResourceStressed() == true) {
//            if (currentQualityIndex > 0) {
//                _currentQualityIndex--
//                lastSwitchTime = currentTime
//                reason = "Device stress - immediate quality reduction"
//                consecutiveUpSignals = 0
//                consecutiveDownSignals = 0
//            }
//        }
        if (settings.enableResourceAwareness && cpuUsage > cpuLimit) {
            if (currentQualityIndex > 0) {
                _currentQualityIndex--
                lastSwitchTime = currentTime
                reason = "Device CPU > threshold - reduced quality"
                consecutiveUpSignals = 0
                consecutiveDownSignals = 0
            }
        } else if (shortTermThroughput < currentBitrate * downSwitchThreshold) {
            consecutiveDownSignals++
            consecutiveUpSignals = 0

            if (consecutiveDownSignals >= DOWN_CONFIRMATION_COUNT && currentQualityIndex > 0) {
                _currentQualityIndex--
                lastSwitchTime = currentTime
                fastSwitchCount++
                reason = "Fast downgrade - throughput dropped significantly"
                consecutiveDownSignals = 0
            } else {
                reason =
                    "Monitoring potential downgrade (${consecutiveDownSignals}/${DOWN_CONFIRMATION_COUNT})"
            }
        } else if (shortTermThroughput > nextBitrate * upSwitchThreshold &&
            currentQualityIndex < qualityRepresentations.size - 1
        ) {

            consecutiveUpSignals++
            consecutiveDownSignals = 0

            if (consecutiveUpSignals >= UP_CONFIRMATION_COUNT &&
                timeSinceLastSwitch > MIN_SWITCH_INTERVAL_MS
            ) {

                _currentQualityIndex++
                lastSwitchTime = currentTime
                reason = "Upgrade confirmed - sustained high throughput"
                consecutiveUpSignals = 0
            } else {
                reason =
                    "Monitoring potential upgrade (${consecutiveUpSignals}/${UP_CONFIRMATION_COUNT})"
            }
        } else {
            consecutiveDownSignals = max(0, consecutiveDownSignals - 1)
            reason = "Stable - maintaining current quality"
        }

        // Buffer emergency based on Settings
        if (currentBufferMs < (settings.bufferTarget * 1000).toLong() && currentQualityIndex > 0) {
            val bufferBasedIndex = max(0, currentQualityIndex - 1)
            if (bufferBasedIndex < currentQualityIndex) {
                _currentQualityIndex = bufferBasedIndex
                reason = "Buffer emergency - reduced quality"
                lastSwitchTime = currentTime
            }
        }

        if (previousIndex != currentQualityIndex) {
            qualityChangeCount++
        }

        return createDecision(currentQualityIndex, reason)
    }

    override fun getAlgorithmState(): Map<String, Any> {
        return mapOf(
            "algorithm" to "FastABR",
            "currentQualityIndex" to currentQualityIndex,
            "shortTermThroughput" to shortTermThroughput,
            "windowSize" to windowSize,
            "consecutiveUpSignals" to consecutiveUpSignals,
            "consecutiveDownSignals" to consecutiveDownSignals,
            "upThreshold" to upSwitchThreshold,
            "downThreshold" to downSwitchThreshold,
            "bufferLevel" to currentBufferMs,
            "fastSwitchCount" to fastSwitchCount,
            "qualityChanges" to qualityChangeCount,
            "totalDecisions" to totalDecisions,
            "switchRate" to if (totalDecisions > 0) qualityChangeCount.toFloat() / totalDecisions else 0f
//          "windowSize" to settings.fastABRWindowSize,
//          "upThreshold" to settings.fastABRUpThreshold,
//          "downThreshold" to settings.fastABRDownThreshold,
//          "hysteresisFactor" to settings.fastABRHysteresis,
        )
    }

    override fun reset() {
        super.reset()
        shortTermThroughput = 0L
        lastSwitchTime = 0L
        consecutiveUpSignals = 0
        consecutiveDownSignals = 0
        qualityChangeCount = 0
        totalDecisions = 0
        fastSwitchCount = 0
    }
}
