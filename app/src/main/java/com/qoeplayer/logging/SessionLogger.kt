/**
 * QoE ABR Evaluator - Session Logging Utility
 * 
 * This class handles all logging operations including:
 * - Session log creation and management
 * - QoE metrics logging
 * - Algorithm comparison results export
 * - JSON/CSV export functionality
 */

package com.qoeplayer.logging

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import com.qoeplayer.models.*
import java.io.File
import java.io.FileReader
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*

class SessionLogger(private val context: Context) {
    
    private val gson: Gson = GsonBuilder()
        .setPrettyPrinting()
        .setDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
        .create()
    
    private var currentSession: SessionLog? = null
    private var entryIndex: Int = 0
    private var currentAlgorithm: String = ""
    
    private val logsDir: File by lazy {
        File(context.getExternalFilesDir(null), "logs").also {
            if (!it.exists()) {
                it.mkdirs()
            }
        }
    }
    
    private val resultsDir: File by lazy {
        File(context.getExternalFilesDir(null), "results").also {
            if (!it.exists()) {
                it.mkdirs()
            }
        }
    }
    
    fun startSession(streamUrl: String, algorithm: String = ""): String {
        val sessionId = generateSessionId()
        currentAlgorithm = algorithm
        
        currentSession = SessionLog(
            sessionId = sessionId,
            startTime = System.currentTimeMillis(),
            streamUrl = streamUrl,
            algorithm = algorithm
        )
        
        entryIndex = 0
        
        return sessionId
    }
    
    fun logMetrics(metrics: QoEMetrics) {
        val session = currentSession ?: return
        
        val entry = SessionLogEntry(
            sessionId = session.sessionId,
            entryIndex = entryIndex++,
            metrics = metrics,
            streamUrl = session.streamUrl,
            algorithm = currentAlgorithm
        )
        
        session.entries.add(entry)
        
        if (entryIndex % 10 == 0) {
            saveSessionToFile()
        }
    }
    
    fun endSession() {
        currentSession?.let { session ->
            session.endTime = System.currentTimeMillis()
            saveSessionToFile()
            appendSessionToMasterLog(session)
        }
        
        currentSession = null
        entryIndex = 0
    }
    
    private fun saveSessionToFile() {
        val session = currentSession ?: return
        
        try {
            val sessionFile = File(logsDir, "session_${session.sessionId}.json")
            FileWriter(sessionFile).use { writer ->
                gson.toJson(session, writer)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    private fun appendSessionToMasterLog(session: SessionLog) {
        try {
            val masterLogFile = File(logsDir, "session_log.json")
            val existingSessions = readAllSessions().toMutableList()
            existingSessions.add(session)
            val sessionsToKeep = existingSessions.takeLast(100)
            
            FileWriter(masterLogFile).use { writer ->
                gson.toJson(sessionsToKeep, writer)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    fun readAllSessions(): List<SessionLog> {
        val masterLogFile = File(logsDir, "session_log.json")
        if (!masterLogFile.exists()) {
            return emptyList()
        }
        
        return try {
            FileReader(masterLogFile).use { reader ->
                val type = object : TypeToken<List<SessionLog>>() {}.type
                gson.fromJson<List<SessionLog>>(reader, type) ?: emptyList()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
    
    fun saveAlgorithmResults(results: List<AlgorithmTestResult>): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val fileName = "algorithm_comparison_$timestamp.json"
        val file = File(resultsDir, fileName)
        
        try {
            FileWriter(file).use { writer ->
                gson.toJson(results, writer)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        return file.absolutePath
    }
    
    fun exportResultsToCSV(results: List<AlgorithmTestResult>): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val fileName = "algorithm_comparison_$timestamp.csv"
        val file = File(resultsDir, fileName)
        
        try {
            FileWriter(file).use { writer ->
                writer.write("Algorithm,Video,Duration(ms),Avg Bitrate,Avg VMAF,Avg MOS,")
                writer.write("Rebuffer Ratio,Stall Duration(ms),Stall Count,Quality Switches,")
                writer.write("Quality Variability,Avg Latency(ms),Avg CPU(%),Avg Memory(MB),")
                writer.write("Battery Drain(%),Storage Used(MB),Overall Score\n")
                
                results.forEach { result ->
                    writer.write("${result.algorithm},")
                    writer.write("${result.videoName},")
                    writer.write("${result.testDurationMs},")
                    writer.write("${result.avgBitrate},")
                    writer.write("${String.format("%.2f", result.avgVmaf)},")
                    writer.write("${String.format("%.2f", result.avgMos)},")
                    writer.write("${String.format("%.4f", result.rebufferRatio)},")
                    writer.write("${result.totalStallDurationMs},")
                    writer.write("${result.stallCount},")
                    writer.write("${result.qualitySwitches},")
                    writer.write("${String.format("%.2f", result.qualityVariability)},")
                    writer.write("${result.avgLatencyMs},")
                    writer.write("${String.format("%.2f", result.avgCpuUsage)},")
                    writer.write("${result.avgMemoryMb},")
                    writer.write("${result.batteryDrainPercent},")
                    writer.write("${result.storageUsedMb},")
                    writer.write("${String.format("%.2f", result.getOverallScore())}\n")
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        return file.absolutePath
    }
    
    fun saveComparison(comparison: AlgorithmComparison): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val fileName = "comparison_${comparison.videoName.replace(" ", "_")}_$timestamp.json"
        val file = File(resultsDir, fileName)
        
        try {
            FileWriter(file).use { writer ->
                gson.toJson(comparison, writer)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        return file.absolutePath
    }
    
    fun getLastEntriesFormatted(count: Int): List<String> {
        val dateFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val entries = currentSession?.entries?.takeLast(count) ?: emptyList()
        
        return entries.map { entry ->
            val time = dateFormat.format(Date(entry.metrics.timestamp))
            val bitrate = entry.metrics.getBitrateFormatted()
            val resolution = entry.metrics.resolution
            val buffer = entry.metrics.getBufferFormatted()
            val mos = String.format("%.2f", entry.metrics.ituP1203Mos)
            
            "[$time] ${entry.algorithm}: $bitrate | Res: $resolution | Buffer: $buffer | MOS: $mos"
        }
    }
    
    fun getCurrentSessionEntryCount(): Int = currentSession?.entries?.size ?: 0
    
    fun getCurrentSessionId(): String? = currentSession?.sessionId
    
    fun getLogDirectoryPath(): String = logsDir.absolutePath
    
    fun getResultsDirectoryPath(): String = resultsDir.absolutePath
    
    fun clearAllLogs() {
        try {
            logsDir.listFiles()?.forEach { it.delete() }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    private fun generateSessionId(): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val uuid = UUID.randomUUID().toString().take(8)
        return "session_${timestamp}_$uuid"
    }
    
    fun exportCurrentSession(): String? {
        return currentSession?.let { gson.toJson(it) }
    }
    
    fun listSavedResults(): List<String> {
        return resultsDir.listFiles()
            ?.filter { it.extension == "json" || it.extension == "csv" }
            ?.map { it.name }
            ?: emptyList()
    }
}
