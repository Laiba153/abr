package com.qoeplayer.models

data class DeviceState(
    val cpuUsagePercent: Int = 0,
    val ramUsagePercent: Int = 0,
    val batteryPercent: Int = 100,
    val memoryUsageMb: Long = 0L,
    val storageUsedBytes: Long = 0L,
    val timestampMs: Long = System.currentTimeMillis()
)