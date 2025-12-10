/**
 * QoE Live Player - Android Application for Thesis Demonstration
 * 
 * SessionLogger.kt - JSON Session Logging Utility
 * 
 * This class handles all logging operations for the streaming session:
 * - Creates and manages session log files
 * - Writes QoE metrics every second
 * - Reads log entries for display
 * - Manages log file storage in app-specific directory
 * 
 * Log files are stored at: /Android/data/com.qoeplayer/logs/session_log.json
 */

package com.qoeplayer.logging

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import com.qoeplayer.models.QoEMetrics
import com.qoeplayer.models.SessionLog
import com.qoeplayer.models.SessionLogEntry
import java.io.File
import java.io.FileReader
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Session Logger for QoE Metrics
 * 
 * Handles persistent logging of all QoE metrics to JSON files.
 * Each streaming session creates a new log entry appended to the session_log.json file.
 * 
 * @param context Android application context
 */
class SessionLogger(private val context: Context) {
    
    // Gson instance for JSON serialization
    private val gson: Gson = GsonBuilder()
        .setPrettyPrinting()
        .setDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
        .create()
    
    // Current session data
    private var currentSession: SessionLog? = null
    private var entryIndex: Int = 0
    
    // Log file paths
    private val logsDir: File by lazy {
        File(context.getExternalFilesDir(null), "logs").also {
            if (!it.exists()) {
                it.mkdirs()
            }
        }
    }
    
    private val sessionLogFile: File by lazy {
        File(logsDir, "session_log.json")
    }
    
    /**
     * Start a new logging session
     * 
     * @param streamUrl The URL being streamed
     * @return Session ID for this session
     */
    fun startSession(streamUrl: String): String {
        val sessionId = generateSessionId()
        
        currentSession = SessionLog(
            sessionId = sessionId,
            startTime = System.currentTimeMillis(),
            streamUrl = streamUrl
        )
        
        entryIndex = 0
        
        return sessionId
    }
    
    /**
     * Log a QoE metrics entry
     * 
     * @param metrics The QoE metrics to log
     */
    fun logMetrics(metrics: QoEMetrics) {
        val session = currentSession ?: return
        
        val entry = SessionLogEntry(
            sessionId = session.sessionId,
            entryIndex = entryIndex++,
            metrics = metrics,
            streamUrl = session.streamUrl
        )
        
        session.entries.add(entry)
        
        // Write to file periodically (every 10 entries to reduce I/O)
        if (entryIndex % 10 == 0) {
            saveSessionToFile()
        }
    }
    
    /**
     * End the current session and finalize the log file
     */
    fun endSession() {
        currentSession?.let { session ->
            session.endTime = System.currentTimeMillis()
            saveSessionToFile()
            appendSessionToMasterLog(session)
        }
        
        currentSession = null
        entryIndex = 0
    }
    
    /**
     * Save the current session to its own file
     */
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
    
    /**
     * Append completed session summary to master log file
     */
    private fun appendSessionToMasterLog(session: SessionLog) {
        try {
            // Read existing sessions
            val existingSessions = readAllSessions().toMutableList()
            
            // Add new session
            existingSessions.add(session)
            
            // Keep only last 100 sessions to prevent file from growing too large
            val sessionsToKeep = existingSessions.takeLast(100)
            
            // Write back to master log
            FileWriter(sessionLogFile).use { writer ->
                gson.toJson(sessionsToKeep, writer)
            }
            
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    /**
     * Read all sessions from the master log file
     * 
     * @return List of all logged sessions
     */
    fun readAllSessions(): List<SessionLog> {
        if (!sessionLogFile.exists()) {
            return emptyList()
        }
        
        return try {
            FileReader(sessionLogFile).use { reader ->
                val type = object : TypeToken<List<SessionLog>>() {}.type
                gson.fromJson<List<SessionLog>>(reader, type) ?: emptyList()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
    
    /**
     * Get the last N log entries from all sessions
     * 
     * @param count Number of entries to retrieve
     * @return List of recent log entries
     */
    fun getLastEntries(count: Int): List<SessionLogEntry> {
        val allEntries = mutableListOf<SessionLogEntry>()
        
        // Get entries from current session
        currentSession?.entries?.let { allEntries.addAll(it) }
        
        // Get entries from saved sessions
        readAllSessions().forEach { session ->
            allEntries.addAll(session.entries)
        }
        
        // Sort by timestamp descending and take last N
        return allEntries
            .sortedByDescending { it.metrics.timestamp }
            .take(count)
    }
    
    /**
     * Get the last N log entries as formatted strings for display
     * 
     * @param count Number of entries to retrieve
     * @return List of formatted log entry strings
     */
    fun getLastEntriesFormatted(count: Int): List<String> {
        val dateFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        
        return getLastEntries(count).map { entry ->
            val time = dateFormat.format(Date(entry.metrics.timestamp))
            val bitrate = entry.metrics.getBitrateFormatted()
            val resolution = entry.metrics.resolution
            val buffer = entry.metrics.getBufferFormatted()
            val battery = entry.metrics.batteryLevel
            val llama = entry.metrics.getLlamaBitrateFormatted()
            
            "[$time] Bitrate: $bitrate | Res: $resolution | Buffer: $buffer | Battery: $battery% | LLAMA: $llama"
        }
    }
    
    /**
     * Get current session entry count
     */
    fun getCurrentSessionEntryCount(): Int {
        return currentSession?.entries?.size ?: 0
    }
    
    /**
     * Get current session ID
     */
    fun getCurrentSessionId(): String? {
        return currentSession?.sessionId
    }
    
    /**
     * Get log directory path for reference
     */
    fun getLogDirectoryPath(): String {
        return logsDir.absolutePath
    }
    
    /**
     * Clear all logs
     */
    fun clearAllLogs() {
        try {
            logsDir.listFiles()?.forEach { it.delete() }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    /**
     * Generate unique session ID
     */
    private fun generateSessionId(): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val uuid = UUID.randomUUID().toString().take(8)
        return "session_${timestamp}_$uuid"
    }
    
    /**
     * Export current session as JSON string
     */
    fun exportCurrentSession(): String? {
        return currentSession?.let { gson.toJson(it) }
    }
    
    /**
     * Read a specific session by ID
     */
    fun readSession(sessionId: String): SessionLog? {
        val sessionFile = File(logsDir, "session_$sessionId.json")
        
        if (!sessionFile.exists()) {
            return null
        }
        
        return try {
            FileReader(sessionFile).use { reader ->
                gson.fromJson(reader, SessionLog::class.java)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
