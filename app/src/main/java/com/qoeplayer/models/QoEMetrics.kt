/**
 * QoE ABR Evaluator - Enhanced QoE Metrics Models
 * 
 * This file contains all data classes for Quality of Experience metrics including:
 * - Video quality metrics (VMAF, SSIM, PSNR estimation)
 * - Streaming performance metrics (rebuffer ratio, stall duration, latency)
 * - ITU P.1203 MOS score estimation
 * - Device resource metrics (CPU, RAM, battery, storage)
 */

package com.qoeplayer.models

import com.google.gson.annotations.SerializedName
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Segment information for ABR decision making
 */
data class SegmentInfo(
    val index: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val bitrate: Long,
    val downloadTimeMs: Long
)

/**
 * Video quality representation
 */
data class QualityRepresentation(
    val index: Int,
    val bitrate: Long,
    val width: Int,
    val height: Int
) {
    val resolution: String get() = "${width}x${height}"
    
    val qualityLevel: String get() = when {
        height >= 2160 -> "4K UHD"
        height >= 1440 -> "1440p QHD"
        height >= 1080 -> "1080p FHD"
        height >= 720 -> "720p HD"
        height >= 480 -> "480p SD"
        height >= 360 -> "360p"
        else -> "Low"
    }
}

/**
 * Device resource state for algorithm decisions
 */
data class DeviceResourceState(
    val cpuUsage: Float = 0f,
    val memoryUsageMb: Long = 0L,
    val batteryLevel: Int = 100,
    val isCharging: Boolean = false,
    val networkType: String = "Unknown",
    val wifiStrengthDbm: Int = 0,
    val estimatedThroughput: Long = 0L,
    val latencyMs: Long = 0L,
    val storageUsedMb: Long = 0L,
    val storageAvailableMb: Long = 0L
) {
    fun isResourceStressed(): Boolean {
        return cpuUsage > 80f ||
               memoryUsageMb > 500 ||
               (batteryLevel < 20 && !isCharging)
    }
    
    fun getResourceScore(): Float {
        val cpuScore = max(0f, 100f - cpuUsage) / 100f
        val memoryScore = max(0f, 1f - memoryUsageMb / 1000f)
        val batteryScore = batteryLevel / 100f
        return (cpuScore + memoryScore + batteryScore) / 3f
    }
}

/**
 * Enhanced QoE Metrics with all research parameters
 */
data class QoEMetrics(
    @SerializedName("timestamp")
    val timestamp: Long = System.currentTimeMillis(),
    
    @SerializedName("bitrate")
    val bitrate: Long = 0L,
    
    @SerializedName("resolution")
    val resolution: String = "Unknown",
    
    @SerializedName("width")
    val width: Int = 0,
    
    @SerializedName("height")
    val height: Int = 0,
    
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
    
    @SerializedName("latency_ms")
    val latencyMs: Long = 0L,
    
    @SerializedName("vmaf_score")
    val vmafScore: Float = 0f,
    
    @SerializedName("ssim")
    val ssim: Float = 0f,
    
    @SerializedName("psnr")
    val psnr: Float = 0f,
    
    @SerializedName("quality_variability")
    val qualityVariability: Float = 0f,
    
    @SerializedName("rebuffer_ratio")
    val rebufferRatio: Float = 0f,
    
    @SerializedName("stall_duration_ms")
    val stallDurationMs: Long = 0L,
    
    @SerializedName("stall_count")
    val stallCount: Int = 0,
    
    @SerializedName("itu_p1203_mos")
    val ituP1203Mos: Float = 0f,
    
    @SerializedName("algorithm_bitrate")
    val algorithmRecommendedBitrate: Long = 0L,
    
    @SerializedName("throughput")
    val throughput: Long = 0L,
    
    @SerializedName("storage_used_mb")
    val storageUsedMb: Long = 0L
) {
    fun getBitrateFormatted(): String {
        return when {
            bitrate >= 1_000_000 -> String.format("%.2f Mbps", bitrate / 1_000_000.0)
            bitrate >= 1_000 -> String.format("%.2f Kbps", bitrate / 1_000.0)
            else -> "$bitrate bps"
        }
    }
    
    fun getBufferFormatted(): String {
        val seconds = bufferDurationMs / 1000.0
        return String.format("%.2f s", seconds)
    }
    
    fun getMosFormatted(): String {
        return String.format("%.2f", ituP1203Mos)
    }
    
    fun getQualityLevel(): String = when {
        height >= 2160 -> "4K"
        height >= 1440 -> "1440p"
        height >= 1080 -> "1080p"
        height >= 720 -> "720p"
        height >= 480 -> "480p"
        else -> "360p"
    }
}

/**
 * ITU P.1203 Mode 0 QoE Estimator
 * Simplified estimation based on bitrate and resolution
 */
object ITUP1203Estimator {
    
    fun estimateMOS(
        bitrate: Long,
        resolution: String,
        rebufferRatio: Float,
        stallCount: Int,
        qualityVariability: Float
    ): Float {
        val (width, height) = parseResolution(resolution)
        
        val videoQualityMos = estimateVideoQuality(bitrate, width, height)
        
        val rebufferPenalty = calculateRebufferPenalty(rebufferRatio, stallCount)
        
        val variabilityPenalty = qualityVariability * 0.5f
        
        val finalMos = max(1f, min(5f, videoQualityMos - rebufferPenalty - variabilityPenalty))
        
        return finalMos
    }
    
    private fun estimateVideoQuality(bitrate: Long, width: Int, height: Int): Float {
        val pixels = width * height
        val bitsPerPixel = if (pixels > 0) bitrate.toFloat() / pixels else 0f
        
        val baseMos = when {
            bitsPerPixel >= 0.15 -> 4.5f
            bitsPerPixel >= 0.10 -> 4.0f
            bitsPerPixel >= 0.06 -> 3.5f
            bitsPerPixel >= 0.03 -> 3.0f
            bitsPerPixel >= 0.02 -> 2.5f
            else -> 2.0f
        }
        
        val resolutionBonus = when {
            height >= 1080 -> 0.3f
            height >= 720 -> 0.2f
            height >= 480 -> 0.1f
            else -> 0f
        }
        
        return min(5f, baseMos + resolutionBonus)
    }
    
    private fun calculateRebufferPenalty(rebufferRatio: Float, stallCount: Int): Float {
        val ratioPenalty = rebufferRatio * 3f
        val countPenalty = min(1.5f, stallCount * 0.3f)
        return ratioPenalty + countPenalty
    }
    
    private fun parseResolution(resolution: String): Pair<Int, Int> {
        return try {
            val parts = resolution.split("x")
            if (parts.size == 2) {
                Pair(parts[0].toInt(), parts[1].toInt())
            } else {
                Pair(1920, 1080)
            }
        } catch (e: Exception) {
            Pair(1920, 1080)
        }
    }
}

/**
 * Video Quality Estimator for VMAF, SSIM, PSNR
 * These are approximations based on bitrate and resolution since actual
 * computation requires reference video comparison
 */
object VideoQualityEstimator {
    
    fun estimateVMAF(bitrate: Long, width: Int, height: Int): Float {
        val pixels = width * height
        val bitsPerPixel = if (pixels > 0) bitrate.toFloat() / pixels else 0f
        
        val vmaf = when {
            bitsPerPixel >= 0.20 -> 95f + (bitsPerPixel - 0.20f) * 20f
            bitsPerPixel >= 0.15 -> 90f + (bitsPerPixel - 0.15f) * 100f
            bitsPerPixel >= 0.10 -> 80f + (bitsPerPixel - 0.10f) * 200f
            bitsPerPixel >= 0.06 -> 65f + (bitsPerPixel - 0.06f) * 375f
            bitsPerPixel >= 0.03 -> 45f + (bitsPerPixel - 0.03f) * 667f
            else -> 20f + bitsPerPixel * 833f
        }
        
        return min(100f, max(0f, vmaf))
    }
    
    fun estimateSSIM(bitrate: Long, width: Int, height: Int): Float {
        val vmaf = estimateVMAF(bitrate, width, height)
        val ssim = 0.8f + (vmaf / 100f) * 0.2f
        return min(1f, max(0f, ssim))
    }
    
    fun estimatePSNR(bitrate: Long, width: Int, height: Int): Float {
        val vmaf = estimateVMAF(bitrate, width, height)
        val psnr = 25f + (vmaf / 100f) * 25f
        return min(60f, max(20f, psnr))
    }
}

/**
 * Session log entry for a single measurement point
 */
data class SessionLogEntry(
    @SerializedName("session_id")
    val sessionId: String,
    
    @SerializedName("entry_index")
    val entryIndex: Int,
    
    @SerializedName("metrics")
    val metrics: QoEMetrics,
    
    @SerializedName("stream_url")
    val streamUrl: String,
    
    @SerializedName("algorithm")
    val algorithm: String = ""
)

/**
 * Complete session log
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
    
    @SerializedName("algorithm")
    val algorithm: String = "",
    
    @SerializedName("entries")
    val entries: MutableList<SessionLogEntry> = mutableListOf()
)

/**
 * Algorithm test result summary
 */
data class AlgorithmTestResult(
    @SerializedName("algorithm")
    val algorithm: String,
    
    @SerializedName("video_name")
    val videoName: String,
    
    @SerializedName("test_duration_ms")
    val testDurationMs: Long,
    
    @SerializedName("avg_bitrate")
    val avgBitrate: Long,
    
    @SerializedName("avg_vmaf")
    val avgVmaf: Float,
    
    @SerializedName("avg_mos")
    val avgMos: Float,
    
    @SerializedName("rebuffer_ratio")
    val rebufferRatio: Float,
    
    @SerializedName("total_stall_duration_ms")
    val totalStallDurationMs: Long,
    
    @SerializedName("stall_count")
    val stallCount: Int,
    
    @SerializedName("quality_switches")
    val qualitySwitches: Int,
    
    @SerializedName("quality_variability")
    val qualityVariability: Float,
    
    @SerializedName("avg_latency_ms")
    val avgLatencyMs: Long,
    
    @SerializedName("avg_cpu_usage")
    val avgCpuUsage: Float,
    
    @SerializedName("avg_memory_mb")
    val avgMemoryMb: Long,
    
    @SerializedName("battery_drain_percent")
    val batteryDrainPercent: Int,
    
    @SerializedName("storage_used_mb")
    val storageUsedMb: Long,
    
    @SerializedName("timestamp")
    val timestamp: Long = System.currentTimeMillis()
) {
    fun getOverallScore(): Float {
        val qualityScore = avgMos / 5f * 0.4f
        val rebufferScore = (1f - rebufferRatio) * 0.25f
        val stabilityScore = max(0f, 1f - qualityVariability) * 0.2f
        val resourceScore = max(0f, 1f - avgCpuUsage / 100f) * 0.15f
        
        return (qualityScore + rebufferScore + stabilityScore + resourceScore) * 100f
    }
}

/**
 * Comparison result between all algorithms
 */
data class AlgorithmComparison(
    @SerializedName("video_name")
    val videoName: String,
    
    @SerializedName("results")
    val results: List<AlgorithmTestResult>,
    
    @SerializedName("best_overall")
    val bestOverall: String,
    
    @SerializedName("best_quality")
    val bestQuality: String,
    
    @SerializedName("best_stability")
    val bestStability: String,
    
    @SerializedName("best_low_latency")
    val bestLowLatency: String,
    
    @SerializedName("best_resource_efficiency")
    val bestResourceEfficiency: String,
    
    @SerializedName("llama_weaknesses")
    val llamaWeaknesses: List<String>,
    
    @SerializedName("timestamp")
    val timestamp: Long = System.currentTimeMillis()
)
