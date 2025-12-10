/**
 * QoE ABR Evaluator - Enhanced Device Resource Monitoring
 * 
 * This file provides comprehensive device resource monitoring:
 * - CPU usage per process
 * - Memory usage tracking
 * - Battery level and drain rate
 * - Network type and WiFi signal
 * - Storage usage for segment downloads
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
import android.os.Debug
import android.os.Environment
import android.os.Process
import android.os.StatFs
import com.qoeplayer.models.DeviceResourceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.net.InetAddress

/**
 * Device Resource Monitor for QoE metrics and algorithm decisions
 */
class DeviceResourceMonitor(private val context: Context) {
    
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    
    private var batteryLevel: Int = 100
    private var isCharging: Boolean = false
    private var initialBatteryLevel: Int = 100
    
    private var lastCpuTime: Long = 0
    private var lastAppCpuTime: Long = 0
    
    private var sessionStorageUsed: Long = 0
    
    private var batteryHistory = mutableListOf<Pair<Long, Int>>()
    
    fun initialize() {
        val batteryIntentFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        context.registerReceiver(batteryReceiver, batteryIntentFilter)
        initialBatteryLevel = batteryLevel
        batteryHistory.clear()
    }
    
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
                
                batteryHistory.add(Pair(System.currentTimeMillis(), batteryLevel))
                if (batteryHistory.size > 100) {
                    batteryHistory.removeAt(0)
                }
            }
        }
    }
    
    fun getBatteryLevel(): Int = batteryLevel
    
    fun isCharging(): Boolean = isCharging
    
    fun getBatteryDrain(): Int = initialBatteryLevel - batteryLevel
    
    fun getBatteryDrainRate(): Float {
        if (batteryHistory.size < 2) return 0f
        
        val first = batteryHistory.first()
        val last = batteryHistory.last()
        val timeDeltaHours = (last.first - first.first) / 3600000f
        val batteryDelta = first.second - last.second
        
        return if (timeDeltaHours > 0) batteryDelta / timeDeltaHours else 0f
    }
    
    fun getCpuUsage(): Float {
        try {
            val reader = RandomAccessFile("/proc/stat", "r")
            val cpuLine = reader.readLine()
            reader.close()
            
            val cpuParts = cpuLine.split("\\s+".toRegex())
            if (cpuParts.size < 5) return 0f
            
            val totalCpuTime = cpuParts[1].toLong() + cpuParts[2].toLong() +
                              cpuParts[3].toLong() + cpuParts[4].toLong()
            
            val appCpuTime = Process.getElapsedCpuTime()
            
            val cpuTimeDelta = totalCpuTime - lastCpuTime
            val appCpuTimeDelta = appCpuTime - lastAppCpuTime
            
            lastCpuTime = totalCpuTime
            lastAppCpuTime = appCpuTime
            
            if (cpuTimeDelta > 0) {
                val cpuUsage = (appCpuTimeDelta.toFloat() / cpuTimeDelta.toFloat()) * 100f
                return cpuUsage.coerceIn(0f, 100f)
            }
            
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        return 0f
    }
    
    fun getMemoryUsageMb(): Long {
        try {
            val memoryInfo = Debug.MemoryInfo()
            Debug.getMemoryInfo(memoryInfo)
            
            val totalPssKb = memoryInfo.totalPss
            return (totalPssKb / 1024).toLong()
            
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        return 0L
    }
    
    fun getAvailableMemoryMb(): Long {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        return memInfo.availMem / (1024 * 1024)
    }
    
    fun getTotalMemoryMb(): Long {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        return memInfo.totalMem / (1024 * 1024)
    }
    
    fun getNetworkType(): String {
        try {
            val network = connectivityManager.activeNetwork ?: return "No Connection"
            val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return "Unknown"
            
            return when {
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WiFi"
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                    if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) {
                        "5G"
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
    
    fun getWifiStrengthDbm(): Int {
        try {
            val wifiInfo = wifiManager.connectionInfo
            return wifiInfo?.rssi ?: 0
        } catch (e: Exception) {
            e.printStackTrace()
            return 0
        }
    }
    
    fun getWifiStrengthPercent(): Int {
        val rssi = getWifiStrengthDbm()
        return WifiManager.calculateSignalLevel(rssi, 100)
    }
    
    fun getEstimatedThroughput(): Long {
        try {
            val network = connectivityManager.activeNetwork ?: return 0L
            val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return 0L
            
            val bandwidthKbps = capabilities.linkDownstreamBandwidthKbps
            return bandwidthKbps * 1000L
            
        } catch (e: Exception) {
            e.printStackTrace()
            return 0L
        }
    }
    
    suspend fun measureLatency(host: String = "8.8.8.8"): Long {
        return withContext(Dispatchers.IO) {
            try {
                val startTime = System.currentTimeMillis()
                val reachable = InetAddress.getByName(host).isReachable(3000)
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
    
    fun getStorageUsed(): Long = sessionStorageUsed
    
    fun addStorageUsage(bytes: Long) {
        sessionStorageUsed += bytes
    }
    
    fun resetStorageUsage() {
        sessionStorageUsed = 0
    }
    
    fun getAvailableStorageMb(): Long {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            (stat.availableBlocksLong * stat.blockSizeLong) / (1024 * 1024)
        } catch (e: Exception) {
            0L
        }
    }
    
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
            latencyMs = if (latency > 0) latency else 0L,
            storageUsedMb = sessionStorageUsed / (1024 * 1024),
            storageAvailableMb = getAvailableStorageMb()
        )
    }
    
    fun getResourceSummary(): Map<String, Any> {
        return mapOf(
            "cpuUsage" to getCpuUsage(),
            "memoryUsageMb" to getMemoryUsageMb(),
            "availableMemoryMb" to getAvailableMemoryMb(),
            "batteryLevel" to batteryLevel,
            "batteryDrain" to getBatteryDrain(),
            "batteryDrainRate" to getBatteryDrainRate(),
            "isCharging" to isCharging,
            "networkType" to getNetworkType(),
            "wifiStrength" to getWifiStrengthDbm(),
            "storageUsedMb" to sessionStorageUsed / (1024 * 1024),
            "availableStorageMb" to getAvailableStorageMb()
        )
    }
    
    fun cleanup() {
        try {
            context.unregisterReceiver(batteryReceiver)
        } catch (e: Exception) {
        }
    }
}
