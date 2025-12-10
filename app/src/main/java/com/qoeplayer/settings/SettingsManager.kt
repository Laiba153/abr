package com.qoeplayer.settings

import android.content.Context
import com.qoeplayer.database.ResearchParameters

class SettingsManager(private val context: Context) {

    // Current parameters (in-memory). You can extend to persist in DataStore/SharedPreferences.
    var researchParameters: ResearchParameters = ResearchParameters.DEFAULT
        private set

    // Example setters for UI to call
    fun updateHarmonicMeanSize(size: Int) {
        researchParameters = researchParameters.copy(harmonicMeanSize = size)
    }

    fun updateBufferTargetMs(seconds: Int) {
        researchParameters = researchParameters.copy(bufferTargetMs = (seconds * 1000).toLong())
    }

    fun updateThroughputSafetyFactor(factor: Float) {
        researchParameters = researchParameters.copy(throughputSafetyFactor = factor)
    }

    fun updateEnableResourceAwareness(enabled: Boolean) {
        researchParameters = researchParameters.copy(enableResourceAwareness = enabled)
    }

    fun updateCpuThreshold(cpu: Float) {
        researchParameters = researchParameters.copy(cpuThreshold = cpu)
    }

    fun updateLowLatencyMode(enabled: Boolean) {
        researchParameters = if (enabled) ResearchParameters.LOW_LATENCY else ResearchParameters.DEFAULT
    }

    fun get(): ResearchParameters = researchParameters

    // Call on app start to load persisted settings (not implemented here).
    fun loadPersisted() { /* TODO */ }

    // Call to persist current settings (not implemented here).
    fun persist() { /* TODO */ }
}
