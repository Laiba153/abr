/**
 * QoE Live Player - Android Application for Thesis Demonstration
 * 
 * LlamaABRController.kt - LLAMA Adaptive Bitrate Algorithm Implementation
 * 
 * This class implements the LLAMA (Low Latency Adaptive Media Algorithm) for
 * adaptive bitrate streaming. The algorithm makes intelligent quality decisions
 * based on:
 * - Instant throughput (last segment bitrate)
 * - Smoothed throughput (harmonic mean of last N segments)
 * - Device resource awareness (CPU, memory, battery, network)
 * 
 * Algorithm Reference: See attached LLAMA algorithm pseudocode
 */

package com.qoeplayer.abr

import com.qoeplayer.models.DeviceResourceState
import com.qoeplayer.models.QualityRepresentation
import kotlin.math.max
import kotlin.math.min

/**
 * LLAMA Adaptive Bitrate Controller
 * 
 * Implements Algorithm 1 from the LLAMA paper:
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
 * 
 * @property harmonicMeanSize Number of segments to use for harmonic mean calculation (default: 20)
 */
class LlamaABRController(
    private val harmonicMeanSize: Int = 20
) {
    // Throughput history for harmonic mean calculation
    private val throughputHistory = mutableListOf<Long>()
    
    // Current quality index
    private var currentQualityIndex: Int = 0
    
    // Available quality representations (will be populated from player)
    private var qualityRepresentations: List<QualityRepresentation> = emptyList()
    
    // Last computed values for logging/display
    private var lastInstantThroughput: Long = 0L
    private var lastHarmonicMean: Long = 0L
    private var lastRecommendedBitrate: Long = 0L
    
    /**
     * Initialize the controller with available quality representations
     * Called when the player loads the stream manifest
     * 
     * @param representations List of available quality representations sorted by bitrate (ascending)
     */
    fun initialize(representations: List<QualityRepresentation>) {
        qualityRepresentations = representations.sortedBy { it.bitrate }
        currentQualityIndex = 0 // Start with lowest quality for safety
        throughputHistory.clear()
    }
    
    /**
     * Record a new throughput measurement from segment download
     * 
     * @param throughputBps Measured throughput in bits per second
     */
    fun recordThroughput(throughputBps: Long) {
        throughputHistory.add(throughputBps)
        
        // Keep only the last harmonicMeanSize measurements
        while (throughputHistory.size > harmonicMeanSize) {
            throughputHistory.removeAt(0)
        }
        
        lastInstantThroughput = throughputBps
    }
    
    /**
     * Calculate the harmonic mean of throughput history
     * 
     * Harmonic mean is more suitable for rate-related measurements as it gives
     * less weight to outliers and better represents average transfer rates.
     * 
     * Formula: n / (1/x1 + 1/x2 + ... + 1/xn)
     * 
     * @return Harmonic mean of throughput in bits per second
     */
    private fun calculateHarmonicMean(): Long {
        if (throughputHistory.isEmpty()) return 0L
        
        // Calculate sum of reciprocals
        var reciprocalSum = 0.0
        for (throughput in throughputHistory) {
            if (throughput > 0) {
                reciprocalSum += 1.0 / throughput
            }
        }
        
        if (reciprocalSum <= 0) return 0L
        
        // Harmonic mean = n / sum(1/xi)
        val harmonicMean = throughputHistory.size / reciprocalSum
        lastHarmonicMean = harmonicMean.toLong()
        
        return lastHarmonicMean
    }
    
    /**
     * Get the recommended quality index based on LLAMA algorithm
     * 
     * This is the main decision-making function that implements the LLAMA algorithm
     * 
     * @param deviceState Current device resource state for stress detection
     * @return Recommended quality representation index
     */
    fun getRecommendedQualityIndex(deviceState: DeviceResourceState? = null): Int {
        if (qualityRepresentations.isEmpty()) {
            return 0
        }
        
        // Get current and next quality bitrates
        val currentQuality = qualityRepresentations.getOrNull(currentQualityIndex)
        val nextQuality = qualityRepresentations.getOrNull(currentQualityIndex + 1)
        val prevQuality = qualityRepresentations.getOrNull(currentQualityIndex - 1)
        
        val currentBitrate = currentQuality?.bitrate ?: 0L
        val nextBitrate = nextQuality?.bitrate ?: Long.MAX_VALUE
        
        // Calculate metrics
        val instantThroughput = lastInstantThroughput
        val harmonicMean = calculateHarmonicMean()
        
        // Check for device resource stress - immediately reduce quality
        if (deviceState?.isResourceStressed() == true) {
            if (currentQualityIndex > 0) {
                currentQualityIndex--
                updateRecommendedBitrate()
                return currentQualityIndex
            }
        }
        
        // LLAMA Algorithm Decision Logic:
        
        // Line 5-6: If lastThroughput < currentQualityBitrate, reduce quality
        if (instantThroughput < currentBitrate && currentQualityIndex > 0) {
            currentQualityIndex--
        }
        // Line 7-8: If harmonicMean > nextQualityBitrate AND lastThroughput > nextQualityBitrate
        //           Increase quality representation by one if possible
        else if (harmonicMean > nextBitrate && instantThroughput > nextBitrate) {
            if (currentQualityIndex < qualityRepresentations.size - 1) {
                currentQualityIndex++
            }
        }
        // Line 9-10: Else keep the same quality representation
        // (No action needed - currentQualityIndex stays the same)
        
        updateRecommendedBitrate()
        return currentQualityIndex
    }
    
    /**
     * Update the last recommended bitrate for logging
     */
    private fun updateRecommendedBitrate() {
        lastRecommendedBitrate = qualityRepresentations.getOrNull(currentQualityIndex)?.bitrate ?: 0L
    }
    
    /**
     * Get the recommended bitrate in bits per second
     * Used for QoE metrics display and logging
     */
    fun getRecommendedBitrate(): Long {
        return lastRecommendedBitrate
    }
    
    /**
     * Get the current quality representation
     */
    fun getCurrentQuality(): QualityRepresentation? {
        return qualityRepresentations.getOrNull(currentQualityIndex)
    }
    
    /**
     * Get last instant throughput for display
     */
    fun getLastInstantThroughput(): Long = lastInstantThroughput
    
    /**
     * Get last harmonic mean for display
     */
    fun getLastHarmonicMean(): Long = lastHarmonicMean
    
    /**
     * Get the number of throughput samples collected
     */
    fun getThroughputSampleCount(): Int = throughputHistory.size
    
    /**
     * Reset the controller state
     * Called when starting a new streaming session
     */
    fun reset() {
        throughputHistory.clear()
        currentQualityIndex = 0
        lastInstantThroughput = 0L
        lastHarmonicMean = 0L
        lastRecommendedBitrate = 0L
    }
    
    /**
     * Force set the quality index (for manual override)
     */
    fun setQualityIndex(index: Int) {
        currentQualityIndex = index.coerceIn(0, max(0, qualityRepresentations.size - 1))
        updateRecommendedBitrate()
    }
    
    /**
     * Get all available quality representations
     */
    fun getAvailableQualities(): List<QualityRepresentation> = qualityRepresentations
    
    /**
     * Get detailed algorithm state for debugging/logging
     */
    fun getAlgorithmState(): Map<String, Any> {
        return mapOf(
            "currentQualityIndex" to currentQualityIndex,
            "lastInstantThroughput" to lastInstantThroughput,
            "lastHarmonicMean" to lastHarmonicMean,
            "recommendedBitrate" to lastRecommendedBitrate,
            "sampleCount" to throughputHistory.size,
            "harmonicMeanSize" to harmonicMeanSize
        )
    }
}
