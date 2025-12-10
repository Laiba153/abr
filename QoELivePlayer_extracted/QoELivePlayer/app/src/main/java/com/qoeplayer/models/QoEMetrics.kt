/**
 * QoE Live Player - Android Application for Thesis Demonstration
 * 
 * QoEMetrics.kt - Data models for Quality of Experience metrics
 * 
 * This file contains all data classes used for:
 * - Real-time QoE metrics display
 * - JSON logging
 * - Device resource monitoring
 */

package com.qoeplayer.models

import com.google.gson.annotations.SerializedName

/**
 * Main QoE Metrics data class
 * Contains all metrics collected every second during streaming
 * 
 * @property timestamp Unix timestamp when metrics were collected
 * @property bitrate Current video bitrate in bits per second
 * @property resolution Current video resolution (e.g., "1920x1080")
 * @property bufferDurationMs Buffer duration in milliseconds
 * @property droppedFrames Total number of dropped frames
 * @property batteryLevel Battery percentage (0-100)
 * @property wifiStrength WiFi signal strength in dBm
 * @property cpuUsage CPU usage percentage
 * @property memoryUsageMb Memory usage in megabytes
 * @property networkType Network type (WiFi, 4G, 3G, etc.)
 * @property llamaPredictedBitrate LLAMA algorithm's recommended bitrate
 * @property latencyMs Network latency in milliseconds
 */
data class QoEMetrics(
    @SerializedName("timestamp")
    val timestamp: Long = System.currentTimeMillis(),
    
    @SerializedName("bitrate")
    val bitrate: Long = 0L,
    
    @SerializedName("resolution")
    val resolution: String = "Unknown",
    
    @SerializedName("buffer_duration_ms")
    val bufferDurationMs: Long = 0L,
    
    @SerializedName("dropped_frames")
    val droppedFrames: Int = 0,
    
    @SerializedName("battery_level")
    val batteryLevel: Int = 0,
    
    @SerializedName("wifi_strength_dbm")
    val wifiStrength: Int = 0,
    
    @SerializedName("cpu_usage_percent")
    val cpuUsage: Float = 0f,
    
    @SerializedName("memory_usage_mb")
    val memoryUsageMb: Long = 0L,
    
    @SerializedName("network_type")
    val networkType: String = "Unknown",
    
    @SerializedName("llama_predicted_bitrate")
    val llamaPredictedBitrate: Long = 0L,
    
    @SerializedName("latency_ms")
    val latencyMs: Long = 0L
) {
    /**
     * Returns a human-readable bitrate string (e.g., "2.5 Mbps")
     */
    fun getBitrateFormatted(): String {
        return when {
            bitrate >= 1_000_000 -> String.format("%.2f Mbps", bitrate / 1_000_000.0)
            bitrate >= 1_000 -> String.format("%.2f Kbps", bitrate / 1_000.0)
            else -> "$bitrate bps"
        }
    }
    
    /**
     * Returns a human-readable buffer duration string
     */
    fun getBufferFormatted(): String {
        val seconds = bufferDurationMs / 1000.0
        return String.format("%.2f s", seconds)
    }
    
    /**
     * Returns a human-readable LLAMA predicted bitrate string
     */
    fun getLlamaBitrateFormatted(): String {
        return when {
            llamaPredictedBitrate >= 1_000_000 -> String.format("%.2f Mbps", llamaPredictedBitrate / 1_000_000.0)
            llamaPredictedBitrate >= 1_000 -> String.format("%.2f Kbps", llamaPredictedBitrate / 1_000.0)
            else -> "$llamaPredictedBitrate bps"
        }
    }
}

/**
 * Session log entry containing all metrics for a single measurement point
 * Used for JSON serialization to session_log.json
 */
data class SessionLogEntry(
    @SerializedName("session_id")
    val sessionId: String,
    
    @SerializedName("entry_index")
    val entryIndex: Int,
    
    @SerializedName("metrics")
    val metrics: QoEMetrics,
    
    @SerializedName("stream_url")
    val streamUrl: String
)

/**
 * Complete session log containing all entries for a streaming session
 */
data class SessionLog(
    @SerializedName("session_id")
    val sessionId: String,
    
    @SerializedName("start_time")
    val startTime: Long,
    
    @SerializedName("end_time")
    var endTime: Long? = null,
    
    @SerializedName("stream_url")
    val streamUrl: String,
    
    @SerializedName("entries")
    val entries: MutableList<SessionLogEntry> = mutableListOf()
)

/**
 * Device resource state for LLAMA algorithm decisions
 */
data class DeviceResourceState(
    val cpuUsage: Float = 0f,
    val memoryUsageMb: Long = 0L,
    val batteryLevel: Int = 100,
    val isCharging: Boolean = false,
    val networkType: String = "Unknown",
    val wifiStrengthDbm: Int = 0,
    val estimatedThroughput: Long = 0L,
    val latencyMs: Long = 0L
) {
    /**
     * Determines if device resources are stressed
     * Used by LLAMA algorithm to decide on quality reduction
     */
    fun isResourceStressed(): Boolean {
        return cpuUsage > 80f || // High CPU usage
               memoryUsageMb > 500 || // High memory usage
               (batteryLevel < 20 && !isCharging) // Low battery and not charging
    }
}

/**
 * Available video quality representation
 * Used by LLAMA algorithm to select appropriate quality
 */
data class QualityRepresentation(
    val index: Int,
    val bitrate: Long,
    val width: Int,
    val height: Int
) {
    val resolution: String get() = "${width}x${height}"
}
