package com.qoeplayer.utils

import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import android.os.Process
import android.os.StatFs
import java.io.RandomAccessFile

/**
 * DeviceResourceMonitor
 * - getCpuUsagePercent(): Int  (0..100)
 * - getRamUsagePercent(): Int  (0..100)
 * - getBatteryPercent(): Int   (0..100)
 * - getMemoryUsageMb(): Long
 * - getAppStorageUsedBytes(): Long  (approx; can be used per-segment add)
 *
 * Also: startPeriodicSampling(scope, intervalMs, callback)
 */

class MobileDeviceResourceMonitor(private val context: Context) {

    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    private var lastCpuTotal: Long = 0L
    private var lastAppCpu: Long = 0L

    /**
     * Estimate app CPU% by comparing /proc/stat total and Process.getElapsedCpuTime().
     * This is an approximation (sufficient for comparisons between algorithms).
     */
    fun getCpuUsagePercent(): Float {
        try {
            val total = readProcStatTotal()
            val app = Process.getElapsedCpuTime()

            val totalDelta = total - lastCpuTotal
            val appDelta = app - lastAppCpu

            lastCpuTotal = total
            lastAppCpu = app

            if (totalDelta <= 0L) return 0f

            val cpuPercent = (appDelta.toFloat() / totalDelta.toFloat()) * 100f
            return cpuPercent.coerceIn(0f, 100f)
        } catch (e: Exception) {
            return 0f
        }
    }

    private fun readProcStatTotal(): Long {
        return try {
            val raf = RandomAccessFile("/proc/stat", "r")
            val line = raf.readLine()
            raf.close()
            // /proc/stat has leading "cpu  123 45 ..."
            val toks = line.trim().split(Regex("\\s+"))
            // toks[0] == "cpu"
            val values = toks.subList(1, toks.size).map { it.toLongOrNull() ?: 0L }
            values.sum()
        } catch (e: Exception) {
            0L
        }
    }

    fun getRamUsageMb(): Long {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val total = memInfo.totalMem
        val avail = memInfo.availMem
        val usedMb = (total - avail) / (1024 * 1024)
        return usedMb
    }

    fun getBatteryPercent(): Int {
        return try {
            val v = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (v in 0..100) v else 100
        } catch (e: Exception) {
            100
        }
    }

    fun getStorageUsedMb(path: String = context.cacheDir.absolutePath): Long {
        return try {
            val stat = StatFs(path)
            val total = stat.totalBytes
            val avail = stat.availableBytes
            ((total - avail) / (1024 * 1024))
        } catch (e: Exception) {
            0L
        }
    }

    // Lightweight snapshot object you can extend
    data class ResourceState(
        val cpuPercent: Float,
        val ramMb: Long,
        val batteryPercent: Int,
        val storageUsedMb: Long
    )

    fun getSnapshot(): ResourceState {
        return ResourceState(
            cpuPercent = getCpuUsagePercent(),
            ramMb = getRamUsageMb(),
            batteryPercent = getBatteryPercent(),
            storageUsedMb = getStorageUsedMb()
        )
    }

    fun cleanup() {
        // nothing for now
    }
}
