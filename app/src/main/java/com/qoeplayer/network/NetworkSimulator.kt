/**
 * QoE ABR Evaluator - Network Simulation Engine
 * 
 * This file implements network condition simulation for algorithm testing:
 * - Throughput trace playback from dataset files
 * - Latency injection
 * - Network type simulation (WiFi, 4G, 3G)
 * - Variable bandwidth conditions
 */

package com.qoeplayer.network

import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Network trace entry from throughput trace files
 */
data class NetworkTraceEntry(
    val timeMs: Long,
    val throughputKbps: Long
)

/**
 * Network condition profile for simulation
 */
data class NetworkProfile(
    val name: String,
    val baseThruoughputKbps: Long,
    val variabilityPercent: Float,
    val latencyMs: Long,
    val latencyJitterMs: Long,
    val packetLossPercent: Float
) {
    companion object {
        val WIFI_STABLE = NetworkProfile(
            name = "WiFi Stable",
            baseThruoughputKbps = 50_000,
            variabilityPercent = 0.1f,
            latencyMs = 20,
            latencyJitterMs = 5,
            packetLossPercent = 0.01f
        )
        
        val WIFI_VARIABLE = NetworkProfile(
            name = "WiFi Variable",
            baseThruoughputKbps = 30_000,
            variabilityPercent = 0.4f,
            latencyMs = 30,
            latencyJitterMs = 15,
            packetLossPercent = 0.05f
        )
        
        val LTE_GOOD = NetworkProfile(
            name = "4G LTE Good",
            baseThruoughputKbps = 20_000,
            variabilityPercent = 0.2f,
            latencyMs = 50,
            latencyJitterMs = 20,
            packetLossPercent = 0.02f
        )
        
        val LTE_POOR = NetworkProfile(
            name = "4G LTE Poor",
            baseThruoughputKbps = 5_000,
            variabilityPercent = 0.5f,
            latencyMs = 100,
            latencyJitterMs = 50,
            packetLossPercent = 0.1f
        )
        
        val CELLULAR_3G = NetworkProfile(
            name = "3G",
            baseThruoughputKbps = 2_000,
            variabilityPercent = 0.6f,
            latencyMs = 200,
            latencyJitterMs = 100,
            packetLossPercent = 0.15f
        )
        
        val SPIKE_DROP = NetworkProfile(
            name = "Spike/Drop Pattern",
            baseThruoughputKbps = 15_000,
            variabilityPercent = 0.8f,
            latencyMs = 60,
            latencyJitterMs = 40,
            packetLossPercent = 0.08f
        )
    }
}

/**
 * Network Simulator for controlled testing of ABR algorithms
 */
class NetworkSimulator {
    
    private var currentProfile: NetworkProfile = NetworkProfile.WIFI_STABLE
    private var traceEntries: List<NetworkTraceEntry> = emptyList()
    private var traceIndex: Int = 0
    private var traceStartTime: Long = 0L
    private var useTrace: Boolean = false
    
    private var currentThroughputBps: Long = 0L
    private var currentLatencyMs: Long = 0L
    
    /**
     * Load throughput trace from file content
     * Format: "timeSeconds throughputKbps" per line
     */
    fun loadTrace(traceContent: String) {
        val entries = mutableListOf<NetworkTraceEntry>()
        
        traceContent.lines().forEach { line ->
            val parts = line.trim().split("\\s+".toRegex())
            if (parts.size >= 2) {
                try {
                    val timeSeconds = parts[0].toFloat()
                    val throughputKbps = parts[1].toLong()
                    entries.add(NetworkTraceEntry(
                        timeMs = (timeSeconds * 1000).toLong(),
                        throughputKbps = throughputKbps
                    ))
                } catch (e: Exception) {
                    // Skip invalid lines
                }
            }
        }
        
        traceEntries = entries.sortedBy { it.timeMs }
        traceIndex = 0
        traceStartTime = System.currentTimeMillis()
        useTrace = traceEntries.isNotEmpty()
    }
    
    /**
     * Set network profile for simulation
     */
    fun setProfile(profile: NetworkProfile) {
        currentProfile = profile
        useTrace = false
    }
    
    /**
     * Get current simulated throughput
     */
    fun getCurrentThroughputBps(): Long {
        return if (useTrace) {
            getThroughputFromTrace()
        } else {
            getThrouputFromProfile()
        }
    }
    
    private fun getThroughputFromTrace(): Long {
        if (traceEntries.isEmpty()) return 0L
        
        val elapsedMs = System.currentTimeMillis() - traceStartTime
        
        while (traceIndex < traceEntries.size - 1 && 
               traceEntries[traceIndex + 1].timeMs <= elapsedMs) {
            traceIndex++
        }
        
        if (traceIndex >= traceEntries.size - 1) {
            traceIndex = 0
            traceStartTime = System.currentTimeMillis()
        }
        
        val entry = traceEntries[traceIndex]
        currentThroughputBps = entry.throughputKbps * 1000
        
        return currentThroughputBps
    }
    
    private fun getThrouputFromProfile(): Long {
        val baseBps = currentProfile.baseThruoughputKbps * 1000
        
        val variability = currentProfile.variabilityPercent
        val variation = (Random.nextFloat() - 0.5f) * 2 * variability
        
        currentThroughputBps = (baseBps * (1 + variation)).toLong()
        currentThroughputBps = max(100_000L, currentThroughputBps)
        
        return currentThroughputBps
    }
    
    /**
     * Get current simulated latency
     */
    fun getCurrentLatencyMs(): Long {
        val jitter = Random.nextLong(-currentProfile.latencyJitterMs, currentProfile.latencyJitterMs + 1)
        currentLatencyMs = max(1L, currentProfile.latencyMs + jitter)
        return currentLatencyMs
    }
    
    /**
     * Simulate packet loss (returns true if packet should be dropped)
     */
    fun simulatePacketLoss(): Boolean {
        return Random.nextFloat() < currentProfile.packetLossPercent
    }
    
    /**
     * Simulate segment download with network conditions
     * Returns actual download time in milliseconds
     */
    suspend fun simulateSegmentDownload(segmentSizeBytes: Long): Long {
        val throughputBps = getCurrentThroughputBps()
        
        if (throughputBps <= 0) return Long.MAX_VALUE
        
        val theoreticalTimeMs = (segmentSizeBytes * 8 * 1000) / throughputBps
        val latency = getCurrentLatencyMs()
        
        val totalTimeMs = theoreticalTimeMs + latency
        
        delay(min(totalTimeMs, 30000L))
        
        return totalTimeMs
    }
    
    /**
     * Get network type string based on current profile
     */
    fun getNetworkType(): String {
        return when {
            currentProfile.name.contains("WiFi") -> "WiFi"
            currentProfile.name.contains("4G") || currentProfile.name.contains("LTE") -> "4G"
            currentProfile.name.contains("3G") -> "3G"
            else -> "Unknown"
        }
    }
    
    /**
     * Generate spike pattern in throughput
     */
    fun injectSpike(durationMs: Long, multiplier: Float) {
        val spikeProfile = currentProfile.copy(
            baseThruoughputKbps = (currentProfile.baseThruoughputKbps * multiplier).toLong()
        )
        // Temporarily switch to spike profile
        // Implementation would involve scheduling return to normal profile
    }
    
    /**
     * Generate throughput drop
     */
    fun injectDrop(durationMs: Long, reducedThroughputKbps: Long) {
        val dropProfile = currentProfile.copy(
            baseThruoughputKbps = reducedThroughputKbps
        )
        // Temporarily switch to drop profile
    }
    
    /**
     * Reset simulator state
     */
    fun reset() {
        traceIndex = 0
        traceStartTime = System.currentTimeMillis()
        currentThroughputBps = 0L
        currentLatencyMs = 0L
    }
    
    /**
     * Get current state for logging
     */
    fun getState(): Map<String, Any> {
        return mapOf(
            "profile" to currentProfile.name,
            "useTrace" to useTrace,
            "traceIndex" to traceIndex,
            "currentThroughputBps" to currentThroughputBps,
            "currentLatencyMs" to currentLatencyMs
        )
    }
}

/**
 * Network condition generator for various test scenarios
 */
object NetworkConditionGenerator {
    
    /**
     * Generate a complete network trace with various conditions
     */
    fun generateTestTrace(durationSeconds: Int): List<NetworkTraceEntry> {
        val entries = mutableListOf<NetworkTraceEntry>()
        var timeMs = 0L
        val intervalMs = 1000L
        
        while (timeMs < durationSeconds * 1000) {
            val phase = (timeMs / 30000) % 4
            
            val throughputKbps = when (phase.toInt()) {
                0 -> 20000L + Random.nextLong(-2000, 2000)
                1 -> {
                    val spike = if (Random.nextFloat() < 0.3f) 40000L else 15000L
                    spike + Random.nextLong(-3000, 3000)
                }
                2 -> 5000L + Random.nextLong(-1000, 1000)
                3 -> 10000L + (10000 * (timeMs % 30000) / 30000) + Random.nextLong(-1500, 1500)
                else -> 15000L
            }
            
            entries.add(NetworkTraceEntry(timeMs, max(500L, throughputKbps)))
            timeMs += intervalMs
        }
        
        return entries
    }
}
