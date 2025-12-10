/**
 * QoE ABR Evaluator - Research Database Integration
 * 
 * This file handles loading and managing research parameters from:
 * - JSON database files (Llama-QoE-Database)
 * - Throughput trace files
 * - Custom research parameters
 */

package com.qoeplayer.database

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Database entry for QoE research data
 */
data class QoEDatabaseEntry(
    val scenarioName: String,
    val videoName: String,
    val qoeScores: List<Float>,
    val metadata: Map<String, Any> = emptyMap()
)

/**
 * Throughput trace data
 */
data class ThroughputTrace(
    val traceId: Int,
    val entries: List<TracePoint>
)

data class TracePoint(
    val timeSeconds: Float,
    val throughputKbps: Long
)

/**
 * Test video configuration
 */
data class TestVideoConfig(
    val name: String,
    val dashUrl: String,
    val hlsUrl: String,
    val duration: Int,
    val bitrateLadder: List<Long>,
    val segmentDuration: Int = 4
) {
    companion object {
        val TEARS_OF_STEEL = TestVideoConfig(
            name = "Tears of Steel",
            dashUrl = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.mpd",
            hlsUrl = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8",
            duration = 734,
            bitrateLadder = listOf(500_000, 1_000_000, 2_500_000, 5_000_000, 8_000_000),
            segmentDuration = 4
        )
        
        val BIG_BUCK_BUNNY = TestVideoConfig(
            name = "Big Buck Bunny",
            dashUrl = "https://dash.akamaized.net/akamai/bbb_30fps/bbb_30fps.mpd",
            hlsUrl = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
            duration = 634,
            bitrateLadder = listOf(400_000, 800_000, 1_500_000, 3_000_000, 6_000_000),
            segmentDuration = 4
        )
        
        val SINTEL = TestVideoConfig(
            name = "Sintel",
            dashUrl = "https://bitdash-a.akamaihd.net/content/sintel/sintel.mpd",
            hlsUrl = "https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8",
            duration = 888,
            bitrateLadder = listOf(500_000, 1_000_000, 2_000_000, 4_000_000, 8_000_000),
            segmentDuration = 4
        )
        
        fun getAllVideos(): List<TestVideoConfig> = listOf(TEARS_OF_STEEL, BIG_BUCK_BUNNY, SINTEL)
    }
}

/**
 * Research Database Manager
 */
class ResearchDatabase(private val context: Context) {
    
    private val gson = Gson()
    private var qoeDatabase: Map<String, Map<String, List<Float>>> = emptyMap()
    private var throughputTraces: List<ThroughputTrace> = emptyList()
    
    /**
     * Load QoE database from JSON file
     */
    suspend fun loadQoEDatabase(jsonContent: String) = withContext(Dispatchers.IO) {
        try {
            val type = object : TypeToken<Map<String, Map<String, List<Float>>>>() {}.type
            qoeDatabase = gson.fromJson(jsonContent, type)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    /**
     * Load QoE database from assets
     */
    suspend fun loadFromAssets(fileName: String) = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.assets.open(fileName)
            val reader = BufferedReader(InputStreamReader(inputStream))
            val content = reader.readText()
            reader.close()
            loadQoEDatabase(content)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    /**
     * Load throughput traces from text files
     */
    suspend fun loadThroughputTraces(traceContents: List<String>) = withContext(Dispatchers.IO) {
        throughputTraces = traceContents.mapIndexed { index, content ->
            parseTrace(index, content)
        }
    }
    
    private fun parseTrace(traceId: Int, content: String): ThroughputTrace {
        val entries = content.lines()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                try {
                    val parts = line.trim().split("\\s+".toRegex())
                    if (parts.size >= 2) {
                        TracePoint(
                            timeSeconds = parts[0].toFloat(),
                            throughputKbps = parts[1].toLong()
                        )
                    } else null
                } catch (e: Exception) {
                    null
                }
            }
        
        return ThroughputTrace(traceId, entries)
    }
    
    /**
     * Get QoE scores for a specific scenario and video
     */
    fun getQoEScores(scenario: String, video: String): List<Float>? {
        return qoeDatabase[scenario]?.get(video)
    }
    
    /**
     * Get all scenarios
     */
    fun getScenarios(): List<String> = qoeDatabase.keys.toList()
    
    /**
     * Get all videos for a scenario
     */
    fun getVideosForScenario(scenario: String): List<String> {
        return qoeDatabase[scenario]?.keys?.toList() ?: emptyList()
    }
    
    /**
     * Get throughput trace by ID
     */
    fun getTrace(traceId: Int): ThroughputTrace? {
        return throughputTraces.getOrNull(traceId)
    }
    
    /**
     * Get all available traces
     */
    fun getAllTraces(): List<ThroughputTrace> = throughputTraces
    
    /**
     * Get trace count
     */
    fun getTraceCount(): Int = throughputTraces.size
    
    /**
     * Get database statistics
     */
    fun getDatabaseStats(): Map<String, Any> {
        return mapOf(
            "scenarios" to qoeDatabase.size,
            "totalVideos" to qoeDatabase.values.sumOf { it.size },
            "traces" to throughputTraces.size,
            "scenarioNames" to qoeDatabase.keys.toList()
        )
    }
    
    /**
     * Export research parameters for algorithm testing
     */
    fun exportResearchParameters(): Map<String, Any> {
        return mapOf(
            "qoeDatabase" to qoeDatabase,
            "traceCount" to throughputTraces.size,
            "testVideos" to TestVideoConfig.getAllVideos().map { 
                mapOf(
                    "name" to it.name,
                    "duration" to it.duration,
                    "bitrateLadder" to it.bitrateLadder
                )
            }
        )
    }
}

/**
 * Research parameters for custom research needs
 */
data class ResearchParameters(
    val bitrateWeight: Float = 1.0f,
    val rebufferWeight: Float = 5.0f,
    val switchWeight: Float = 0.5f,
    val latencyWeight: Float = 2.0f,
    val qualityVariabilityWeight: Float = 1.0f,
    val segmentDurationMs: Long = 4000L,
    val harmonicMeanSize: Int = 20,
    val bufferTargetMs: Long = 8000L,
    val minBufferMs: Long = 2000L,
    val maxBufferMs: Long = 30000L,
    val throughputSafetyFactor: Float = 0.9f,
    val enableResourceAwareness: Boolean = true,
    val cpuThreshold: Float = 80f,
    val memoryThresholdMb: Long = 500L,
    val batteryThreshold: Int = 20
) {
    companion object {
        val DEFAULT = ResearchParameters()
        
        val LOW_LATENCY = ResearchParameters(
            latencyWeight = 4.0f,
            bufferTargetMs = 4000L,
            minBufferMs = 1000L,
            throughputSafetyFactor = 0.85f
        )
        
        val HIGH_QUALITY = ResearchParameters(
            bitrateWeight = 2.0f,
            rebufferWeight = 3.0f,
            bufferTargetMs = 15000L,
            throughputSafetyFactor = 0.95f
        )
        
        val BATTERY_SAVER = ResearchParameters(
            enableResourceAwareness = true,
            cpuThreshold = 60f,
            batteryThreshold = 30,
            throughputSafetyFactor = 0.8f
        )
    }
}
