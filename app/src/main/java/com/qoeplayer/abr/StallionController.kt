/**
 * QoE ABR Evaluator - Stallion Algorithm Implementation
 *
 * Stallion (Stall-aware Low-latency streaming algorithm)
 *
 * Stallion is specifically designed to minimize stalling events:
 * - Prioritizes playback continuity over quality
 * - Uses proactive quality reduction when stall risk is detected
 * - Implements stall prediction based on buffer trajectory
 *
 * Key features:
 * - Stall risk estimation using buffer drain rate
 * - Conservative quality selection under uncertainty
 * - Aggressive recovery after stall events
 */

package com.qoeplayer.abr

import com.qoeplayer.models.DeviceResourceState
import com.qoeplayer.settings.SettingsManager
import kotlin.math.max
import kotlin.math.min

class StallionController(
    private val settings: SettingsManager,
    private val stallThresholdMs: Long = 1000L,
    private val safeBufferMs: Long = 5000L,
    private val riskHorizonMs: Long = 10000L,
) : BaseABRAlgorithm() {

    override val algorithmType = ABRAlgorithmType.STALLION

    private var bufferHistory = mutableListOf<Pair<Long, Long>>()
    private var stallCount: Int = 0
    private var lastStallTime: Long = 0L
    private var isInRecoveryMode: Boolean = false
    private var stallRisk: Float = 0f
    private var bufferDrainRate: Float = 0f
    private var qualityChangeCount: Int = 0
    private var totalDecisions: Int = 0
    private var stallAvoidanceDecisions: Int = 0

    companion object {
        private const val BUFFER_HISTORY_SIZE = 10
        private const val RECOVERY_BUFFER_MS = 8000L
        private const val HIGH_RISK_THRESHOLD = 0.5f
        private const val MEDIUM_RISK_THRESHOLD = 0.2f
        private const val SEGMENT_DURATION_MS = 4000L
    }

    override fun recordBufferLevel(bufferMs: Long) {
        super.recordBufferLevel(bufferMs)

        val currentTime = System.currentTimeMillis()
        bufferHistory.add(Pair(currentTime, bufferMs))

//        while (bufferHistory.size > settings.stallionBufferHistorySize) {
//            bufferHistory.removeAt(0)
//        }

//        if (bufferMs < settings.stallionThresholdMs && !isInRecoveryMode) {
//            stallCount++
//            lastStallTime = currentTime
//            isInRecoveryMode = true
//        }
//        if (isInRecoveryMode && bufferMs >= settings.stallionRecoveryBufferMs) {
//            isInRecoveryMode = false
//        }

        while (bufferHistory.size > BUFFER_HISTORY_SIZE) {
            bufferHistory.removeAt(0)
        }

        if (bufferMs < stallThresholdMs && !isInRecoveryMode) {
            stallCount++
            lastStallTime = currentTime
            isInRecoveryMode = true
        }

        if (isInRecoveryMode && bufferMs >= RECOVERY_BUFFER_MS) {
            isInRecoveryMode = false
        }
    }

    override fun getRecommendedQuality(deviceState: DeviceResourceState?): ABRDecision {
        if (qualityRepresentations.isEmpty()) {
            return createDecision(0, "No quality representations available")
        }

        totalDecisions++

        val cpuUsage = deviceState?.cpuUsage ?: 0f
        val cpuLimit = settings.cpuThreshold.toInt()

        val previousIndex = currentQualityIndex
        calculateStallRisk()

        var targetIndex: Int
        var reason: String

        when {
            isInRecoveryMode -> {
                targetIndex = 0
                reason = "Recovery mode - using lowest quality until buffer recovers"
                stallAvoidanceDecisions++
            }

//            stallRisk > settings.stallionHighRiskThreshold -> {
//                targetIndex = max(0, currentQualityIndex - 2)
//                reason = "High stall risk (${String.format("%.0f", stallRisk * 100)}%) - aggressive quality reduction"
//                stallAvoidanceDecisions++
//            }
//
//            stallRisk > settings.stallionMediumRiskThreshold -> {
//                targetIndex = max(0, currentQualityIndex - 1)
//                reason = "Medium stall risk (${String.format("%.0f", stallRisk * 100)}%) - quality reduction"
//                stallAvoidanceDecisions++
//            }

            stallRisk > HIGH_RISK_THRESHOLD -> {
                targetIndex = max(0, currentQualityIndex - 2)
                reason = "High stall risk (${
                    String.format(
                        "%.0f",
                        stallRisk * 100
                    )
                }%) - aggressive quality reduction"
                stallAvoidanceDecisions++
            }

            stallRisk > MEDIUM_RISK_THRESHOLD -> {
                targetIndex = max(0, currentQualityIndex - 1)
                reason = "Medium stall risk (${
                    String.format(
                        "%.0f",
                        stallRisk * 100
                    )
                }%) - quality reduction"
                stallAvoidanceDecisions++
            }

            else -> {
                targetIndex = selectOptimalQuality()
                reason = "Low stall risk - normal quality selection"
            }
        }

//        if (deviceState?.isResourceStressed() == true && targetIndex > 0) {
//            targetIndex = max(0, targetIndex - 1)
//            reason = "Device stress - further quality reduction"
//        }

        // Device resource awareness
        if (settings.enableResourceAwareness && cpuUsage > cpuLimit && targetIndex > 0) {
            targetIndex = max(0, targetIndex - 1)
            reason = "Device stress - further quality reduction"
        }

        targetIndex = constrainByThroughput(targetIndex)

        if (previousIndex != targetIndex) {
            qualityChangeCount++
        }

        return createDecision(targetIndex, reason)
    }

    private fun calculateStallRisk() {
        if (bufferHistory.size < 2) {
            stallRisk = 0f
            bufferDrainRate = 0f
            return
        }

        val first = bufferHistory.first()
        val last = bufferHistory.last()
        val timeDelta = (last.first - first.first).toFloat()
        val bufferDelta = last.second - first.second

        bufferDrainRate = if (timeDelta > 0) {
            -bufferDelta.toFloat() / timeDelta
        } else 0f

        val timeToEmpty = if (bufferDrainRate > 0 && currentBufferMs > 0) {
            currentBufferMs / bufferDrainRate
        } else {
            Float.MAX_VALUE
        }

        stallRisk = when {
            currentBufferMs < stallThresholdMs -> 1.0f
            timeToEmpty < riskHorizonMs -> {
                min(1.0f, riskHorizonMs / timeToEmpty)
            }

            currentBufferMs < safeBufferMs -> {
                (safeBufferMs - currentBufferMs).toFloat() / safeBufferMs * 0.3f
            }

            else -> 0f
        }

//        stallRisk = when {
//            currentBufferMs < settings.stallionThresholdMs -> 1.0f
//            timeToEmpty < settings.stallionRiskHorizonMs -> {
//                min(1.0f, settings.stallionRiskHorizonMs / timeToEmpty)
//            }
//            currentBufferMs < settings.stallionSafeBufferMs -> {
//                (settings.stallionSafeBufferMs - currentBufferMs).toFloat() / settings.stallionSafeBufferMs * 0.3f
//            }
//            else -> 0f
//        }
    }

    private fun selectOptimalQuality(): Int {
        if (throughputHistory.isEmpty()) return currentQualityIndex

        val estimatedThroughput = calculateEWMA(throughputHistory, 0.3f)
        val safetyFactor = when {
            stallCount > 3 -> 0.6f
            stallCount > 1 -> 0.7f
            stallCount > 0 -> 0.8f
            else -> 0.85f
        }

        val safeThroughput = (estimatedThroughput * safetyFactor).toLong()

        var bestIndex = 0
        for (i in qualityRepresentations.indices) {
            if (qualityRepresentations[i].bitrate <= safeThroughput) {
                bestIndex = i
            } else {
                break
            }
        }

        val maxStep = if (currentBufferMs > safeBufferMs) 2 else 1
        return min(currentQualityIndex + maxStep, bestIndex)

//        val maxStep = if (currentBufferMs > settings.stallionSafeBufferMs) 2 else 1
//        return min(currentQualityIndex + maxStep, bestIndex)
    }

    private fun constrainByThroughput(preferredIndex: Int): Int {
        if (throughputHistory.isEmpty()) return preferredIndex

        val minThroughput = throughputHistory.takeLast(3).minOrNull() ?: return preferredIndex
        val safeThroughput = (minThroughput * 0.85).toLong()

        var index = preferredIndex
        while (index > 0 && qualityRepresentations[index].bitrate > safeThroughput) {
            index--
        }

        return index
    }

    override fun getAlgorithmState(): Map<String, Any> {
        return mapOf(
            "algorithm" to "Stallion",
            "currentQualityIndex" to currentQualityIndex,
            "bufferLevel" to currentBufferMs,
            "stallRisk" to stallRisk,
            "bufferDrainRate" to bufferDrainRate,
            "stallCount" to stallCount,
//            "stallThreshold" to settings.stallionThresholdMs,
//            "safeBuffer" to settings.stallionSafeBufferMs,
            "isInRecoveryMode" to isInRecoveryMode,
            "stallThreshold" to stallThresholdMs,
            "safeBuffer" to safeBufferMs,
            "stallAvoidanceDecisions" to stallAvoidanceDecisions,
            "qualityChanges" to qualityChangeCount,
            "totalDecisions" to totalDecisions,
            "switchRate" to if (totalDecisions > 0) qualityChangeCount.toFloat() / totalDecisions else 0f
        )
    }

    override fun reset() {
        super.reset()
        bufferHistory.clear()
        stallCount = 0
        lastStallTime = 0L
        isInRecoveryMode = false
        stallRisk = 0f
        bufferDrainRate = 0f
        qualityChangeCount = 0
        totalDecisions = 0
        stallAvoidanceDecisions = 0
    }
}
