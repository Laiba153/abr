/**
 * QoE ABR Evaluator - L2A Algorithm Implementation
 *
 * L2A (Learn2Adapt)
 *
 * L2A is a lightweight learning-based ABR algorithm that uses:
 * - Online learning with minimal computational overhead
 * - Contextual bandit approach for quality selection
 * - Fast adaptation to network condition changes
 *
 * Key features:
 * - Learns from streaming experience in real-time
 * - Balances exploration vs exploitation
 * - Mobile-optimized with low memory footprint
 */

package com.qoeplayer.abr

import com.qoeplayer.models.DeviceResourceState
import com.qoeplayer.settings.SettingsManager
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

class L2AController(
    private val settings: SettingsManager,
    private val learningRate: Float = 0.1f,
    private val explorationRate: Float = 0.1f,
    private val discountFactor: Float = 0.95f,
) : BaseABRAlgorithm() {

    override val algorithmType = ABRAlgorithmType.L2A

    private var qualityWeights = mutableListOf<Float>()
    private var qualityRewards = mutableListOf<Float>()
    private var qualityCounts = mutableListOf<Int>()

    private var lastReward: Float = 0f
    private var totalReward: Float = 0f
    private var explorationCount: Int = 0
    private var exploitationCount: Int = 0
    private var qualityChangeCount: Int = 0
    private var totalDecisions: Int = 0

    companion object {
        private const val QUALITY_REWARD_WEIGHT = 1.0f
        private const val REBUFFER_PENALTY = 5.0f
        private const val SWITCH_PENALTY = 0.5f
        private const val UCB_CONSTANT = 2.0f
    }

    override fun initialize(representations: List<com.qoeplayer.models.QualityRepresentation>) {
        super.initialize(representations)

        qualityWeights = MutableList(representations.size) { 1.0f }
        qualityRewards = MutableList(representations.size) { 0f }
        qualityCounts = MutableList(representations.size) { 1 }
    }

    override fun getRecommendedQuality(deviceState: DeviceResourceState?): ABRDecision {
        if (qualityRepresentations.isEmpty()) {
            return createDecision(0, "No quality representations available")
        }

        totalDecisions++

        val cpuUsage = deviceState?.cpuUsage ?: 0f
        val cpuLimit = settings.cpuThreshold.toInt()
//        val learningRate = settings.l2ALearningRate
//        val explorationRate = settings.l2AExplorationRate
//        val discountFactor = settings.l2ADiscountFactor

        val predictedThroughput = calculateEWMA(throughputHistory, 0.3f)
        val previousIndex = currentQualityIndex

        val explore = Random.nextFloat() < explorationRate
        var bestIndex: Int
        var reason: String

        if (explore) {
            bestIndex = selectUCB(predictedThroughput)
            explorationCount++
            reason = "Exploration (UCB selection)"
        } else {
            bestIndex = selectBestAction(predictedThroughput)
            exploitationCount++
            reason = "Exploitation (best known action)"
        }

        // Device resource awareness
        if (settings.enableResourceAwareness && cpuUsage > cpuLimit) {
            if (bestIndex > 0) {
                bestIndex = max(0, bestIndex - 1)
                reason = "Device stress - reduced quality"
            }
        }

//        if (deviceState?.isResourceStressed() == true && bestIndex > 0) {
//            bestIndex = max(0, bestIndex - 1)
//            reason = "Device stress - reduced quality"
//        }

        // Feasible quality constrained by throughput and buffer settings
        val feasibleIndex = findFeasibleQuality(bestIndex, predictedThroughput)
        if (feasibleIndex != bestIndex) {
            bestIndex = feasibleIndex
            reason = "Adjusted for bandwidth constraint"
        }

        // Buffer emergency based on Settings
        if (currentBufferMs < (settings.bufferTarget * 1000).toLong() && bestIndex > 0) {
            bestIndex = max(0, bestIndex - 1)
            reason = "Buffer emergency - reduced quality"
        }

        if (previousIndex != bestIndex) {
            qualityChangeCount++
        }

        val reward = calculateReward(bestIndex, previousIndex, predictedThroughput)
        updateWeights(bestIndex, reward)
        lastReward = reward
        totalReward += reward

        return createDecision(bestIndex, reason)
    }

    private fun selectUCB(throughput: Long): Int {
        val totalCount = qualityCounts.sum()
        var bestIndex = 0
        var bestUCB = Float.NEGATIVE_INFINITY

        for (i in qualityRepresentations.indices) {
            val quality = qualityRepresentations[i]

            if (quality.bitrate > throughput * 0.9) continue

            val averageReward = if (qualityCounts[i] > 0) {
                qualityRewards[i] / qualityCounts[i]
            } else 0f

            val explorationBonus = sqrt(UCB_CONSTANT * ln(totalCount.toFloat()) / qualityCounts[i])
            val ucbValue = averageReward + explorationBonus

            if (ucbValue > bestUCB) {
                bestUCB = ucbValue
                bestIndex = i
            }
        }

        return bestIndex
    }

    private fun selectBestAction(throughput: Long): Int {
        var bestIndex = 0
        var bestScore = Float.NEGATIVE_INFINITY

        for (i in qualityRepresentations.indices) {
            val quality = qualityRepresentations[i]

            if (quality.bitrate > throughput * 0.9) continue

            val score =
                qualityWeights[i] * (qualityRewards.getOrElse(i) { 0f } / qualityCounts.getOrElse(i) { 1 })

            if (score > bestScore) {
                bestScore = score
                bestIndex = i
            }
        }

        return bestIndex
    }

    private fun findFeasibleQuality(preferredIndex: Int, throughput: Long): Int {
        if (throughput <= 0) return 0

        var index = preferredIndex
        while (index > 0 && qualityRepresentations[index].bitrate > throughput * 0.85) {
            index--
        }
        return index
    }

    private fun calculateReward(selectedIndex: Int, previousIndex: Int, throughput: Long): Float {
        val quality = qualityRepresentations[selectedIndex]

        val qualityReward = (quality.bitrate.toFloat() / 1_000_000f) * QUALITY_REWARD_WEIGHT

        val rebufferPenalty = if (quality.bitrate > throughput) {
            REBUFFER_PENALTY * ((quality.bitrate - throughput).toFloat() / throughput)
        } else 0f

        val switchPenalty = if (selectedIndex != previousIndex) {
            SWITCH_PENALTY * kotlin.math.abs(selectedIndex - previousIndex)
        } else 0f

        return qualityReward - rebufferPenalty - switchPenalty
    }

    private fun updateWeights(selectedIndex: Int, reward: Float) {
        if (selectedIndex < qualityWeights.size) {
            qualityCounts[selectedIndex]++
            qualityRewards[selectedIndex] += reward

            val learningFactor = learningRate / qualityCounts[selectedIndex]
            qualityWeights[selectedIndex] += learningFactor * (reward - qualityWeights[selectedIndex])

            for (i in qualityWeights.indices) {
                qualityWeights[i] *= discountFactor
            }
        }
    }

    override fun getAlgorithmState(): Map<String, Any> {
        return mapOf(
            "algorithm" to "L2A",
            "currentQualityIndex" to currentQualityIndex,
            "lastReward" to lastReward,
            "totalReward" to totalReward,
//            "explorationRate" to settings.l2AExplorationRate,
            "explorationRate" to explorationRate,
            "explorationCount" to explorationCount,
            "exploitationCount" to exploitationCount,
            "qualityWeights" to qualityWeights.toList(),
            "qualityCounts" to qualityCounts.toList(),
            "qualityChanges" to qualityChangeCount,
            "totalDecisions" to totalDecisions,
            "switchRate" to if (totalDecisions > 0) qualityChangeCount.toFloat() / totalDecisions else 0f
        )
    }

    override fun reset() {
        super.reset()
        qualityWeights = MutableList(qualityRepresentations.size) { 1.0f }
        qualityRewards = MutableList(qualityRepresentations.size) { 0f }
        qualityCounts = MutableList(qualityRepresentations.size) { 1 }
        lastReward = 0f
        totalReward = 0f
        explorationCount = 0
        exploitationCount = 0
        qualityChangeCount = 0
        totalDecisions = 0
    }
}
