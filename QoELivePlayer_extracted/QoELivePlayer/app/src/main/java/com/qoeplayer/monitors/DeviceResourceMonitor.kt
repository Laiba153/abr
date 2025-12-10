/**
 * QoE Live Player - Android Application for Thesis Demonstration
 * 
 * DeviceResourceMonitor.kt - Device Resource Monitoring Utilities
 * 
 * This file contains classes for monitoring device resources:
 * - CPU usage
 * - Memory usage
 * - Battery level and charging state
 * - Network type and WiFi signal strength
 * - Network latency
 * 
 * These metrics are used by the LLAMA algorithm for resource-aware decisions
 * and are logged for QoE analysis.
 */

package com.qoeplayer.monitors

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.Process
import com.qoeplayer.models.DeviceResourceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.FileReader
import java.io.RandomAccessFile
import java.net.InetAddress

/**
 * Main device resource monitor class
 * Aggregates all device metrics for LLAMA algorithm and logging
 * 
 * @param context Android application context
 */
class DeviceResourceMonitor(private val context: Context) {
    
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    
    // Battery level tracking
    private var batteryLevel: Int = 100
    private var isCharging: Boolean = false
    
    // CPU tracking variables
    private var lastCpuTime: Long = 0
    private var lastAppCpuTime: Long = 0
    
    /**
     * Initialize battery monitoring receiver
     */
    fun initialize() {
        // Register for battery updates
        val batteryIntentFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        context.registerReceiver(batteryReceiver, batteryIntentFilter)
    }
    
    /**
     * Battery state change receiver
     */
    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent?.let {
                val level = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                batteryLevel = if (level >= 0 && scale > 0) {
                    (level * 100 / scale)
                } else {
                    100
                }
                
                val status = it.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                            status == BatteryManager.BATTERY_STATUS_FULL
            }
        }
    }
    
    /**
     * Get current battery level (0-100)
     */
    fun getBatteryLevel(): Int = batteryLevel
    
    /**
     * Check if device is currently charging
     */
    fun isCharging(): Boolean = isCharging
    
    /**
     * Get CPU usage percentage for this app
     * Uses /proc/stat and process CPU time for calculation
     * 
     * @return CPU usage as percentage (0-100)
     */
    fun getCpuUsage(): Float {
        try {
            // Read total CPU time from /proc/stat
            val reader = RandomAccessFile("/proc/stat", "r")
            val cpuLine = reader.readLine()
            reader.close()
            
            val cpuParts = cpuLine.split("\\s+".toRegex())
            if (cpuParts.size < 5) return 0f
            
            // Calculate total CPU time (user + nice + system + idle)
            val totalCpuTime = cpuParts[1].toLong() + cpuParts[2].toLong() +
                              cpuParts[3].toLong() + cpuParts[4].toLong()
            
            // Get app CPU time
            val appCpuTime = Process.getElapsedCpuTime()
            
            // Calculate CPU usage since last measurement
            val cpuTimeDelta = totalCpuTime - lastCpuTime
            val appCpuTimeDelta = appCpuTime - lastAppCpuTime
            
            // Update last values
            lastCpuTime = totalCpuTime
            lastAppCpuTime = appCpuTime
            
            // Calculate percentage
            if (cpuTimeDelta > 0) {
                val cpuUsage = (appCpuTimeDelta.toFloat() / cpuTimeDelta.toFloat()) * 100f
                return cpuUsage.coerceIn(0f, 100f)
            }
            
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        return 0f
    }
    
    /**
     * Get memory usage in megabytes
     * Uses ActivityManager to get process memory info
     */
    fun getMemoryUsageMb(): Long {
        try {
            val memoryInfo = Debug.MemoryInfo()
            Debug.getMemoryInfo(memoryInfo)
            
            // Total PSS (Proportional Set Size) in KB, convert to MB
            val totalPssKb = memoryInfo.totalPss
            return (totalPssKb / 1024).toLong()
            
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        return 0L
    }
    
    /**
     * Get available memory in megabytes
     */
    fun getAvailableMemoryMb(): Long {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        return memInfo.availMem / (1024 * 1024)
    }
    
    /**
     * Get network type as a string
     * Returns: "WiFi", "4G", "3G", "2G", "Ethernet", "Unknown"
     */
    fun getNetworkType(): String {
        try {
            val network = connectivityManager.activeNetwork ?: return "No Connection"
            val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return "Unknown"
            
            return when {
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WiFi"
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                    // Try to determine cellular generation
                    if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) {
                        "5G" // Rough approximation
                    } else {
                        "Cellular"
                    }
                }
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> "Bluetooth"
                else -> "Unknown"
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return "Unknown"
        }
    }
    
    /**
     * Get WiFi signal strength in dBm
     * More negative values indicate weaker signal
     * Typical range: -30 dBm (excellent) to -90 dBm (very weak)
     */
    fun getWifiStrengthDbm(): Int {
        try {
            val wifiInfo = wifiManager.connectionInfo
            return wifiInfo?.rssi ?: 0
        } catch (e: Exception) {
            e.printStackTrace()
            return 0
        }
    }
    
    /**
     * Get WiFi signal level as percentage (0-100)
     */
    fun getWifiStrengthPercent(): Int {
        val rssi = getWifiStrengthDbm()
        return WifiManager.calculateSignalLevel(rssi, 100)
    }
    
    /**
     * Get estimated network throughput in bits per second
     * Uses NetworkCapabilities to estimate bandwidth
     */
    fun getEstimatedThroughput(): Long {
        try {
            val network = connectivityManager.activeNetwork ?: return 0L
            val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return 0L
            
            // Get link downstream bandwidth in Kbps
            val bandwidthKbps = capabilities.linkDownstreamBandwidthKbps
            return bandwidthKbps * 1000L // Convert to bps
            
        } catch (e: Exception) {
            e.printStackTrace()
            return 0L
        }
    }
    
    /**
     * Measure network latency by pinging a host
     * 
     * @param host Host to ping (default: google.com)
     * @return Latency in milliseconds, or -1 if failed
     */
    suspend fun measureLatency(host: String = "8.8.8.8"): Long {
        return withContext(Dispatchers.IO) {
            try {
                val startTime = System.currentTimeMillis()
                val reachable = InetAddress.getByName(host).isReachable(3000) // 3 second timeout
                val endTime = System.currentTimeMillis()
                
                if (reachable) {
                    endTime - startTime
                } else {
                    -1L
                }
            } catch (e: Exception) {
                e.printStackTrace()
                -1L
            }
        }
    }
    
    /**
     * Get complete device resource state
     * Used by LLAMA algorithm for decision making
     */
    suspend fun getResourceState(): DeviceResourceState {
        val latency = measureLatency()
        
        return DeviceResourceState(
            cpuUsage = getCpuUsage(),
            memoryUsageMb = getMemoryUsageMb(),
            batteryLevel = batteryLevel,
            isCharging = isCharging,
            networkType = getNetworkType(),
            wifiStrengthDbm = getWifiStrengthDbm(),
            estimatedThroughput = getEstimatedThroughput(),
            latencyMs = if (latency > 0) latency else 0L
        )
    }
    
    /**
     * Cleanup and unregister receivers
     */
    fun cleanup() {
        try {
            context.unregisterReceiver(batteryReceiver)
        } catch (e: Exception) {
            // Receiver might not be registered
        }
    }
}
