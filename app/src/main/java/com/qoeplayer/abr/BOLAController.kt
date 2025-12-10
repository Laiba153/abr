/**
 * QoE ABR Evaluator - BOLA Algorithm Implementation
 *
 * BOLA (Buffer Occupancy based Lyapunov Algorithm)
 *
 * BOLA is a buffer-centric ABR algorithm that:
 * - Uses Lyapunov optimization theory
 * - Makes decisions based primarily on buffer level
 * - Provides theoretical optimality guarantees
 *
 * Reference: "BOLA: Near-Optimal Bitrate Adaptation for Online Videos"
 * Spiteri et al., IEEE INFOCOM 2016
 *
 * Key features:
 * - Buffer occupancy is the primary decision factor
 * - Throughput-agnostic (doesn't rely on throughput estimation)
 * - Provably near-optimal for video QoE
 */

package com.qoeplayer.abr

import com.qoeplayer.models.DeviceResourceState
import com.qoeplayer.models.QualityRepresentation
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import com.qoeplayer.settings.SettingsManager
import com.qoeplayer.utils.MobileDeviceResourceMonitor

class BOLAController(
    private val settings: SettingsManager,
    private val segmentDurationSec: Float = 4.0f,
    private val maxBufferSec: Float = 30.0f,
    private val minBufferSec: Float = 2.0f,
    private val gamma: Float = 5.0f,
) : BaseABRAlgorithm() {

    override val algorithmType = ABRAlgorithmType.BOLA

    private var utilities = listOf<Float>()
    private var vParameter: Float = 0f
    private var lastScore: Float = 0f
    private var qualityChangeCount: Int = 0
    private var totalDecisions: Int = 0
    private var bufferBasedDecisions: Int = 0

    companion object {
        private const val UTILITY_OFFSET = 1.0f
    }

    override fun initialize(representations: List<QualityRepresentation>) {
        super.initialize(representations)

        if (representations.isEmpty()) return

        utilities = representations.map { quality ->
            ln((quality.bitrate.toFloat() / representations.first().bitrate) + UTILITY_OFFSET)
        }

        val utilityRange = utilities.last() - utilities.first()
        val bitrateMax = representations.last().bitrate.toFloat()
        val bitrateMin = representations.first().bitrate.toFloat()
//        val maxBufferSec = settings.bufferTarget
//        val minBufferSec = 2f

        vParameter =
            (maxBufferSec - minBufferSec) / (utilityRange + gamma * bitrateMax / bitrateMin)
    }

    override fun getRecommendedQuality(deviceState: MobileDeviceResourceMonitor?): ABRDecision {
        if (qualityRepresentations.isEmpty() || utilities.isEmpty()) {
            return createDecision(0, "Not initialized")
        }

        totalDecisions++

        val params = settings.get()
        val bufferLevelSec = currentBufferMs / 1000f
        val previousIndex = currentQualityIndex

        val cpuUsage = deviceState?.getCpuUsagePercent() ?: 0f
//        val cpuLimit = settings.cpuThreshold.toInt()
//        val maxBufferSec = settings.bufferTarget
        val minBufferSec = 2f

        var bestIndex = 0
        var bestScore = Float.NEGATIVE_INFINITY
        var reason = ""

        for (i in qualityRepresentations.indices) {
            val quality = qualityRepresentations[i]
            val utility = utilities[i]

            val bitrateNormalized =
                quality.bitrate.toFloat() / qualityRepresentations.first().bitrate

            val score = (vParameter * (utility + gamma) - bufferLevelSec) / bitrateNormalized

            if (score > bestScore) {
                bestScore = score
                bestIndex = i
            }
        }

        lastScore = bestScore

        if (bufferLevelSec < minBufferSec) {
            bestIndex = 0
            reason = "Buffer critical (${
                String.format(
                    "%.1f",
                    bufferLevelSec
                )
            }s) - selecting lowest quality"
            bufferBasedDecisions++
        } else if (bufferLevelSec > maxBufferSec * 0.9f && bestIndex < qualityRepresentations.size - 1) {
            bestIndex = min(bestIndex + 1, qualityRepresentations.size - 1)
            reason = "Buffer high (${
                String.format(
                    "%.1f",
                    bufferLevelSec
                )
            }s) - can afford higher quality"
            bufferBasedDecisions++
        } else {
            reason = "BOLA optimal selection (buffer: ${
                String.format(
                    "%.1f",
                    bufferLevelSec
                )
            }s, score: ${String.format("%.2f", bestScore)})"
        }

        // Device resource awareness using SettingsManager
//        if (settings.enableResourceAwareness && cpuUsage > cpuLimit) {
//            if (bestIndex > 0) {
//                bestIndex--
//                reason = "Device CPU > threshold - reducing quality"
//            }
//        }

        // Throughput safety check
//        val maxFeasibleIndex = findMaxFeasibleIndex(settings.throughputSafety)
//        if (bestIndex > maxFeasibleIndex) {
//            bestIndex = maxFeasibleIndex
//            reason = "Constrained by throughput estimate"
//        }
//
//        if (deviceState?.isResourceStressed() == true && bestIndex > 0) {
//            bestIndex = max(0, bestIndex - 1)
//            reason = "Device stress - reduced from BOLA optimal"
//        }

        if (previousIndex != bestIndex) {
            qualityChangeCount++
        }

        return createDecision(bestIndex, reason)
    }

    private fun findMaxFeasibleIndex(safetyFactor: Float = 0.9f): Int {
        if (throughputHistory.isEmpty()) return qualityRepresentations.size - 1

        val estimatedThroughput = calculateHarmonicMean(throughputHistory.takeLast(5))
        val safeThroughput = (estimatedThroughput * safetyFactor).toLong()

        for (i in qualityRepresentations.indices.reversed()) {
            if (qualityRepresentations[i].bitrate <= safeThroughput) {
                return i
            }
        }
        return 0
    }

    override fun getAlgorithmState(): Map<String, Any> {
        return mapOf(
            "algorithm" to "BOLA",
            "currentQualityIndex" to currentQualityIndex,
            "bufferLevel" to currentBufferMs,
            "bufferLevelSec" to currentBufferMs / 1000f,
            "vParameter" to vParameter,
            "gamma" to gamma,
            "lastScore" to lastScore,
            "utilities" to utilities,
            "bufferBasedDecisions" to bufferBasedDecisions,
            "qualityChanges" to qualityChangeCount,
            "totalDecisions" to totalDecisions,
            "switchRate" to if (totalDecisions > 0) qualityChangeCount.toFloat() / totalDecisions else 0f
        )
    }

    override fun reset() {
        super.reset()
        lastScore = 0f
        qualityChangeCount = 0
        totalDecisions = 0
        bufferBasedDecisions = 0
    }
}
