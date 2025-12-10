/**
 * QoE ABR Evaluator - ABR Algorithm Base Interface
 * 
 * This file defines the common interface and base class for all ABR algorithms.
 * Each algorithm must implement quality selection logic based on network conditions.
 */

package com.qoeplayer.abr

import com.qoeplayer.models.DeviceResourceState
import com.qoeplayer.models.DeviceState
import com.qoeplayer.models.QualityRepresentation
import com.qoeplayer.models.SegmentInfo
import com.qoeplayer.utils.MobileDeviceResourceMonitor

/**
 * Enum representing all supported ABR algorithms
 */
enum class ABRAlgorithmType(val displayName: String, val description: String) {
    LLAMA("LLAMA", "Low Latency Adaptive Media Algorithm - Uses harmonic mean throughput"),
    LOL_PLUS("LOL+", "Lyapunov Optimization for Low-latency - Buffer and throughput aware"),
    L2A("L2A", "Learn2Adapt - Lightweight learning-based adaptation"),
    FAST_ABR("FastABR", "Fast Adaptive Bitrate - Quick response to network changes"),
    BOLA("BOLA", "Buffer Occupancy based Lyapunov Algorithm - Buffer-centric approach"),
    STALLION("Stallion", "Stall-aware Low-latency - Minimizes stalling events")
}

/**
 * Quality decision result from ABR algorithm
 */
data class ABRDecision(
    val qualityIndex: Int,
    val bitrate: Long,
    val resolution: String,
    val confidence: Float = 1.0f,
    val reason: String = "",
    val algorithmState: Map<String, Any> = emptyMap()
)

/**
 * Base interface for all ABR algorithms
 */
interface ABRAlgorithm {
    val algorithmType: ABRAlgorithmType
    val name: String get() = algorithmType.displayName
    
    /**
     * Initialize the algorithm with available quality representations
     */
    fun initialize(representations: List<QualityRepresentation>)
    
    /**
     * Record throughput measurement from segment download
     */
    fun recordThroughput(throughputBps: Long, segmentInfo: SegmentInfo? = null)
    
    /**
     * Record buffer level update
     */
    fun recordBufferLevel(bufferMs: Long)
    
    /**
     * Get the recommended quality for next segment
     */
    fun getRecommendedQuality(deviceState: MobileDeviceResourceMonitor? = null): ABRDecision
    
    /**
     * Get current quality index
     */
    val currentQualityIndex: Int

    /**
     * Get algorithm-specific state for logging
     */
    fun getAlgorithmState(): Map<String, Any>
    
    /**
     * Reset the algorithm state
     */
    fun reset()
}

/**
 * Abstract base class with common ABR algorithm functionality
 */
abstract class BaseABRAlgorithm : ABRAlgorithm {
    protected var deviceState: DeviceState? = null

    protected var qualityRepresentations: List<QualityRepresentation> = emptyList()
    protected var _currentQualityIndex: Int = 0
    protected val throughputHistory = mutableListOf<Long>()
    protected var lastThroughput: Long = 0L
    protected var currentBufferMs: Long = 0L
    
    protected companion object {
        const val MAX_HISTORY_SIZE = 30
        const val MIN_BUFFER_MS = 2000L
        const val SAFE_BUFFER_MS = 8000L
        const val MAX_BUFFER_MS = 30000L
    }

    /**
     * Update device resource snapshot (called by player/monitor)
     */
    fun updateDeviceState(state: DeviceState) {
        deviceState = state
    }

    override val currentQualityIndex: Int
        get() = _currentQualityIndex
    
    override fun initialize(representations: List<QualityRepresentation>) {
        qualityRepresentations = representations.sortedBy { it.bitrate }
        _currentQualityIndex = 0
        throughputHistory.clear()
    }
    
    override fun recordThroughput(throughputBps: Long, segmentInfo: SegmentInfo?) {
        lastThroughput = throughputBps
        throughputHistory.add(throughputBps)
        while (throughputHistory.size > MAX_HISTORY_SIZE) {
            throughputHistory.removeAt(0)
        }
    }
    
    override fun recordBufferLevel(bufferMs: Long) {
        currentBufferMs = bufferMs
    }
    
    override fun reset() {
        _currentQualityIndex = 0
        throughputHistory.clear()
        lastThroughput = 0L
        currentBufferMs = 0L
    }
    
    protected fun getQualityBitrate(index: Int): Long {
        return qualityRepresentations.getOrNull(index)?.bitrate ?: 0L
    }
    
    protected fun findBestQualityForBandwidth(bandwidthBps: Long, safetyFactor: Float = 0.9f): Int {
        val safeBandwidth = (bandwidthBps * safetyFactor).toLong()
        var bestIndex = 0
        for (i in qualityRepresentations.indices) {
            if (qualityRepresentations[i].bitrate <= safeBandwidth) {
                bestIndex = i
            } else {
                break
            }
        }
        return bestIndex
    }
    
    protected fun calculateHarmonicMean(values: List<Long>): Long {
        if (values.isEmpty()) return 0L
        var reciprocalSum = 0.0
        for (value in values) {
            if (value > 0) {
                reciprocalSum += 1.0 / value
            }
        }
        if (reciprocalSum <= 0) return 0L
        return (values.size / reciprocalSum).toLong()
    }
    
    protected fun calculateArithmeticMean(values: List<Long>): Long {
        if (values.isEmpty()) return 0L
        return values.sum() / values.size
    }
    
    protected fun calculateEWMA(values: List<Long>, alpha: Float = 0.3f): Long {
        if (values.isEmpty()) return 0L
        var ewma = values.first().toDouble()
        for (i in 1 until values.size) {
            ewma = alpha * values[i] + (1 - alpha) * ewma
        }
        return ewma.toLong()
    }

    protected fun createDecision(
        qualityIndex: Int,
        reason: String,
        confidence: Float = 1.0f
    ): ABRDecision {
        val quality = qualityRepresentations.getOrNull(qualityIndex)
        _currentQualityIndex = qualityIndex
        return ABRDecision(
            qualityIndex = qualityIndex,
            bitrate = quality?.bitrate ?: 0L,
            resolution = quality?.resolution ?: "Unknown",
            confidence = confidence,
            reason = reason,
            algorithmState = getAlgorithmState()
        )
    }
}
