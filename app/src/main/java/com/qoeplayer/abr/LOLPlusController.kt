/**
 * QoE ABR Evaluator - LOL+ Algorithm Implementation
 *
 * LOL+ (Lyapunov Optimization for Low-latency streaming)
 *
 * LOL+ is designed for low-latency live streaming and makes decisions based on:
 * - Buffer occupancy optimization using Lyapunov drift-plus-penalty
 * - Throughput prediction with EWMA
 * - Quality-of-Experience maximization while maintaining low latency
 *
 * Key features:
 * - Balances video quality against rebuffering risk
 * - Considers playback latency constraints
 * - Uses a utility function based on logarithmic bitrate satisfaction
 */

package com.qoeplayer.abr

import com.qoeplayer.models.DeviceResourceState
import com.qoeplayer.settings.SettingsManager
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

class LOLPlusController(
    private val settings: SettingsManager,
    private val targetLatencyMs: Long = 3000L,
    private val maxLatencyMs: Long = 8000L,
    private val vParameter: Float = 10f,
) : BaseABRAlgorithm() {

    override val algorithmType = ABRAlgorithmType.LOL_PLUS

    private var virtualQueue: Float = 0f
    private var lastPredictedThroughput: Long = 0L
    private var currentLatencyMs: Long = 0L
    private var rebufferPenalty: Float = 0f
    private var qualityChangeCount: Int = 0
    private var totalDecisions: Int = 0

//    private val segmentDurationMs: Long
//        get() = settings.lolPlusSegmentDurationMs
//    private val targetLatencyMs: Long
//        get() = settings.lolPlusTargetLatencyMs
//    private val maxLatencyMs: Long
//        get() = settings.lolPlusMaxLatencyMs
//    private val vParameter: Float
//        get() = settings.lolPlusVParameter
//    private val qualityWeight: Float
//        get() = settings.lolPlusQualityWeight
//    private val rebufferWeight: Float
//        get() = settings.lolPlusRebufferWeight
//    private val ewmaAlpha: Float
//        get() = settings.lolPlusEwmaAlpha

    companion object {
        private const val SEGMENT_DURATION_MS = 4000L
        private const val EWMA_ALPHA = 0.3f
        private const val BUFFER_SAFETY_FACTOR = 0.8f
        private const val QUALITY_WEIGHT = 1.0f
        private const val REBUFFER_WEIGHT = 5.0f
    }

    fun updateLatency(latencyMs: Long) {
        currentLatencyMs = latencyMs
    }

    override fun getRecommendedQuality(deviceState: DeviceResourceState?): ABRDecision {
        if (qualityRepresentations.isEmpty()) {
            return createDecision(0, "No quality representations available")
        }

        totalDecisions++

        val predictedThroughput = calculateEWMA(throughputHistory, EWMA_ALPHA)
        lastPredictedThroughput = predictedThroughput

        virtualQueue = max(0f, virtualQueue + (currentLatencyMs - targetLatencyMs).toFloat())

        var bestIndex = 0
        var bestUtility = Float.NEGATIVE_INFINITY
        var bestReason = ""

        for (i in qualityRepresentations.indices) {
            val quality = qualityRepresentations[i]

            val downloadTimeMs = if (predictedThroughput > 0) {
                (quality.bitrate * SEGMENT_DURATION_MS / predictedThroughput)
            } else {
                Long.MAX_VALUE
            }

            val qualityUtility =
                ln((quality.bitrate / 1_000_000.0).coerceAtLeast(0.1).toFloat()) * QUALITY_WEIGHT

            val bufferAfterDownload = currentBufferMs - downloadTimeMs + SEGMENT_DURATION_MS
            val rebufferRisk = if (bufferAfterDownload < MIN_BUFFER_MS) {
                ((MIN_BUFFER_MS - bufferAfterDownload).toFloat() / MIN_BUFFER_MS) * REBUFFER_WEIGHT
            } else {
                0f
            }

//            val rebufferRisk = if (bufferAfterDownload < settings.minBufferMs) {
//                ((settings.minBufferMs - bufferAfterDownload).toFloat() / settings.minBufferMs) * rebufferWeight
//            } else 0f

            val latencyPenalty = if (currentLatencyMs > maxLatencyMs) {
                ((currentLatencyMs - maxLatencyMs).toFloat() / 1000f)
            } else {
                0f
            }

            val lyapunovTerm = virtualQueue * (currentLatencyMs - targetLatencyMs).toFloat() / 1000f

            val utility =
                vParameter * qualityUtility - rebufferRisk - latencyPenalty - lyapunovTerm / vParameter

            if (utility > bestUtility) {
                bestUtility = utility
                bestIndex = i
                bestReason = buildString {
                    append("Quality utility: ${String.format("%.2f", qualityUtility)}")
                    if (rebufferRisk > 0) append(
                        ", Rebuffer risk: ${
                            String.format(
                                "%.2f",
                                rebufferRisk
                            )
                        }"
                    )
                    if (latencyPenalty > 0) append(
                        ", Latency penalty: ${
                            String.format(
                                "%.2f",
                                latencyPenalty
                            )
                        }"
                    )
                }
            }
        }

        // Device resource awareness
        if (settings.enableResourceAwareness && deviceState?.isResourceStressed() == true && bestIndex > 0) {
            bestIndex = max(0, bestIndex - 1)
            bestReason = "Device stress - reduced from optimal"
        }


        if (bestIndex != currentQualityIndex) {
            qualityChangeCount++
        }

        rebufferPenalty = if (currentBufferMs < MIN_BUFFER_MS) {
            ((MIN_BUFFER_MS - currentBufferMs).toFloat() / MIN_BUFFER_MS)
        } else 0f

//        rebufferPenalty = if (currentBufferMs < settings.minBufferMs) {
//            ((settings.minBufferMs - currentBufferMs).toFloat() / settings.minBufferMs)
//        } else 0f

        return createDecision(bestIndex, bestReason)
    }

    override fun getAlgorithmState(): Map<String, Any> {
        return mapOf(
            "algorithm" to "LOL+",
            "currentQualityIndex" to currentQualityIndex,
            "predictedThroughput" to lastPredictedThroughput,
            "virtualQueue" to virtualQueue,
            "currentLatency" to currentLatencyMs,
            "targetLatency" to targetLatencyMs,
            "bufferLevel" to currentBufferMs,
            "rebufferPenalty" to rebufferPenalty,
            "vParameter" to vParameter,
            "qualityChanges" to qualityChangeCount,
            "totalDecisions" to totalDecisions,
            "switchRate" to if (totalDecisions > 0) qualityChangeCount.toFloat() / totalDecisions else 0f
        )
    }

    override fun reset() {
        super.reset()
        virtualQueue = 0f
        lastPredictedThroughput = 0L
        currentLatencyMs = 0L
        rebufferPenalty = 0f
        qualityChangeCount = 0
        totalDecisions = 0
    }
}
