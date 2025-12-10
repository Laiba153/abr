/**
 * QoE ABR Evaluator - Multi-Algorithm Test Runner
 * 
 * This file implements the sequential testing of all ABR algorithms
 * on each video and generates comparison results.
 */

package com.qoeplayer.comparison

import android.content.Context
import com.qoeplayer.abr.*
import com.qoeplayer.database.ResearchDatabase
import com.qoeplayer.database.ResearchParameters
import com.qoeplayer.database.TestVideoConfig
import com.qoeplayer.models.*
import com.qoeplayer.network.NetworkSimulator
import com.qoeplayer.settings.SettingsManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.max

/**
 * Test progress state
 */
data class TestProgress(
    val currentAlgorithm: String = "",
    val currentVideo: String = "",
    val algorithmProgress: Int = 0,
    val totalAlgorithms: Int = 6,
    val videoProgress: Int = 0,
    val totalVideos: Int = 3,
    val overallProgress: Float = 0f,
    val status: TestStatus = TestStatus.IDLE,
    val currentMetrics: QoEMetrics? = null,
    val elapsedTimeMs: Long = 0L
)

enum class TestStatus {
    IDLE, RUNNING, PAUSED, COMPLETED, ERROR
}

/**
 * Algorithm Test Runner
 */
class AlgorithmTestRunner(
    private val context: Context,
    private val networkSimulator: NetworkSimulator,
    private val researchDatabase: ResearchDatabase
) {
    private val settingsManager = SettingsManager(context)

    private val _progress = MutableStateFlow(TestProgress())
    val progress: StateFlow<TestProgress> = _progress
    
    private val results = mutableListOf<AlgorithmTestResult>()
    private var isRunning = false
    private var testJob: Job? = null
    
    private val algorithms: List<ABRAlgorithm> = listOf(
        LlamaABRController(settingsManager),
        LOLPlusController(settingsManager),
        L2AController(settingsManager),
        FastABRController(settingsManager),
        BOLAController(settingsManager),
        StallionController(settingsManager)
    )
    
    /**
     * Run tests on all algorithms for all videos
     */
    suspend fun runAllTests(
        videos: List<TestVideoConfig> = TestVideoConfig.getAllVideos(),
        testDurationPerVideoSec: Int = 60,
        parameters: ResearchParameters = ResearchParameters.DEFAULT
    ): List<AlgorithmTestResult> = withContext(Dispatchers.Default) {
        
        results.clear()
        isRunning = true
        val startTime = System.currentTimeMillis()
        
        _progress.value = TestProgress(
            status = TestStatus.RUNNING,
            totalAlgorithms = algorithms.size,
            totalVideos = videos.size
        )
        
        for ((videoIndex, video) in videos.withIndex()) {
            for ((algoIndex, algorithm) in algorithms.withIndex()) {
                if (!isRunning) break
                
                _progress.value = _progress.value.copy(
                    currentAlgorithm = algorithm.name,
                    currentVideo = video.name,
                    algorithmProgress = algoIndex + 1,
                    videoProgress = videoIndex + 1,
                    overallProgress = calculateOverallProgress(videoIndex, algoIndex, videos.size, algorithms.size),
                    elapsedTimeMs = System.currentTimeMillis() - startTime
                )
                
                val result = runSingleTest(algorithm, video, testDurationPerVideoSec, parameters)
                results.add(result)
                
                algorithm.reset()
                networkSimulator.reset()
                
                delay(500)
            }
        }
        
        isRunning = false
        _progress.value = _progress.value.copy(
            status = TestStatus.COMPLETED,
            overallProgress = 1f,
            elapsedTimeMs = System.currentTimeMillis() - startTime
        )
        
        results.toList()
    }
    
    private fun calculateOverallProgress(
        videoIndex: Int,
        algoIndex: Int,
        totalVideos: Int,
        totalAlgorithms: Int
    ): Float {
        val completedTests = videoIndex * totalAlgorithms + algoIndex
        val totalTests = totalVideos * totalAlgorithms
        return (completedTests + 1).toFloat() / totalTests
    }
    
    /**
     * Run single algorithm test on a video
     */
    private suspend fun runSingleTest(
        algorithm: ABRAlgorithm,
        video: TestVideoConfig,
        durationSec: Int,
        parameters: ResearchParameters
    ): AlgorithmTestResult {
        
        val qualityReps = video.bitrateLadder.mapIndexed { index, bitrate ->
            val height = when (index) {
                0 -> 360
                1 -> 480
                2 -> 720
                3 -> 1080
                4 -> 1440
                else -> 2160
            }
            val width = (height * 16) / 9
            QualityRepresentation(index, bitrate, width, height)
        }
        algorithm.initialize(qualityReps)
        
        val metrics = mutableListOf<QoEMetrics>()
        val qualityHistory = mutableListOf<Int>()
        var totalStallMs = 0L
        var stallCount = 0
        var totalCpuUsage = 0f
        var totalMemoryMb = 0L
        var sampleCount = 0
        var startBattery = 100
        var currentBattery = 100
        var storageUsed = 0L
        
        val segmentDurationMs = parameters.segmentDurationMs
        val simulationIntervalMs = 1000L
        var elapsedMs = 0L
        var bufferMs = parameters.bufferTargetMs
        var lastQualityIndex = 0
        
        while (elapsedMs < durationSec * 1000) {
            val throughput = networkSimulator.getCurrentThroughputBps()
            val latency = networkSimulator.getCurrentLatencyMs()
            
            algorithm.recordThroughput(throughput)
            algorithm.recordBufferLevel(bufferMs)
            
            val cpuUsage = 20f + (Math.random() * 30).toFloat()
            val memoryMb = 150L + (Math.random() * 100).toLong()
            
            val deviceState = DeviceResourceState(
                cpuUsage = cpuUsage,
                memoryUsageMb = memoryMb,
                batteryLevel = currentBattery,
                networkType = networkSimulator.getNetworkType(),
                latencyMs = latency,
                estimatedThroughput = throughput
            )
            
            val decision = algorithm.getRecommendedQuality(deviceState)
            qualityHistory.add(decision.qualityIndex)
            
            val selectedQuality = qualityReps.getOrNull(decision.qualityIndex) ?: qualityReps.first()
            val segmentSizeBytes = (selectedQuality.bitrate * segmentDurationMs) / 8000
            
            val downloadTimeMs = if (throughput > 0) {
                (segmentSizeBytes * 8 * 1000) / throughput
            } else {
                segmentDurationMs * 2
            }
            
            bufferMs = bufferMs - simulationIntervalMs + 
                       if (downloadTimeMs < simulationIntervalMs) simulationIntervalMs else 0
            
            if (bufferMs < 0) {
                val stallDuration = abs(bufferMs)
                totalStallMs += stallDuration
                stallCount++
                bufferMs = 0
            }
            
            bufferMs = bufferMs.coerceIn(0, parameters.maxBufferMs)
            
            val vmaf = VideoQualityEstimator.estimateVMAF(
                selectedQuality.bitrate, 
                selectedQuality.width, 
                selectedQuality.height
            )
            val ssim = VideoQualityEstimator.estimateSSIM(
                selectedQuality.bitrate,
                selectedQuality.width,
                selectedQuality.height
            )
            val psnr = VideoQualityEstimator.estimatePSNR(
                selectedQuality.bitrate,
                selectedQuality.width,
                selectedQuality.height
            )
            
            val rebufferRatio = totalStallMs.toFloat() / max(1L, elapsedMs)
            val qualityVar = calculateQualityVariability(qualityHistory)
            
            val mos = ITUP1203Estimator.estimateMOS(
                selectedQuality.bitrate,
                selectedQuality.resolution,
                rebufferRatio,
                stallCount,
                qualityVar
            )
            
            val metric = QoEMetrics(
                timestamp = System.currentTimeMillis(),
                bitrate = selectedQuality.bitrate,
                resolution = selectedQuality.resolution,
                width = selectedQuality.width,
                height = selectedQuality.height,
                bufferDurationMs = bufferMs,
                cpuUsage = cpuUsage,
                memoryUsageMb = memoryMb,
                batteryLevel = currentBattery,
                networkType = networkSimulator.getNetworkType(),
                latencyMs = latency,
                vmafScore = vmaf,
                ssim = ssim,
                psnr = psnr,
                qualityVariability = qualityVar,
                rebufferRatio = rebufferRatio,
                stallDurationMs = totalStallMs,
                stallCount = stallCount,
                ituP1203Mos = mos,
                algorithmRecommendedBitrate = decision.bitrate,
                throughput = throughput
            )
            
            metrics.add(metric)
            
            _progress.value = _progress.value.copy(currentMetrics = metric)
            
            totalCpuUsage += cpuUsage
            totalMemoryMb += memoryMb
            sampleCount++
            storageUsed += segmentSizeBytes / 1024
            currentBattery = max(0, currentBattery - (if (elapsedMs % 60000 < 1000) 1 else 0))
            lastQualityIndex = decision.qualityIndex
            
            elapsedMs += simulationIntervalMs
            delay(10)
        }
        
        val qualitySwitches = countQualitySwitches(qualityHistory)
        
        return AlgorithmTestResult(
            algorithm = algorithm.name,
            videoName = video.name,
            testDurationMs = elapsedMs,
            avgBitrate = if (metrics.isNotEmpty()) metrics.map { it.bitrate }.average().toLong() else 0L,
            avgVmaf = if (metrics.isNotEmpty()) metrics.map { it.vmafScore }.average().toFloat() else 0f,
            avgMos = if (metrics.isNotEmpty()) metrics.map { it.ituP1203Mos }.average().toFloat() else 0f,
            rebufferRatio = totalStallMs.toFloat() / max(1L, elapsedMs),
            totalStallDurationMs = totalStallMs,
            stallCount = stallCount,
            qualitySwitches = qualitySwitches,
            qualityVariability = calculateQualityVariability(qualityHistory),
            avgLatencyMs = if (metrics.isNotEmpty()) metrics.map { it.latencyMs }.average().toLong() else 0L,
            avgCpuUsage = if (sampleCount > 0) totalCpuUsage / sampleCount else 0f,
            avgMemoryMb = if (sampleCount > 0) totalMemoryMb / sampleCount else 0L,
            batteryDrainPercent = startBattery - currentBattery,
            storageUsedMb = storageUsed / 1024
        )
    }
    
    private fun calculateQualityVariability(qualityHistory: List<Int>): Float {
        if (qualityHistory.size < 2) return 0f
        
        var totalVariation = 0f
        for (i in 1 until qualityHistory.size) {
            totalVariation += abs(qualityHistory[i] - qualityHistory[i - 1]).toFloat()
        }
        
        return totalVariation / (qualityHistory.size - 1)
    }
    
    private fun countQualitySwitches(qualityHistory: List<Int>): Int {
        var switches = 0
        for (i in 1 until qualityHistory.size) {
            if (qualityHistory[i] != qualityHistory[i - 1]) {
                switches++
            }
        }
        return switches
    }
    
    /**
     * Generate comparison between algorithms
     */
    fun generateComparison(videoName: String): AlgorithmComparison {
        val videoResults = results.filter { it.videoName == videoName }
        
        val bestOverall = videoResults.maxByOrNull { it.getOverallScore() }?.algorithm ?: "N/A"
        val bestQuality = videoResults.maxByOrNull { it.avgMos }?.algorithm ?: "N/A"
        val bestStability = videoResults.minByOrNull { it.qualityVariability + it.qualitySwitches * 0.1f }?.algorithm ?: "N/A"
        val bestLowLatency = videoResults.minByOrNull { it.avgLatencyMs + it.totalStallDurationMs * 0.01 }?.algorithm ?: "N/A"
        val bestResource = videoResults.minByOrNull { it.avgCpuUsage + it.avgMemoryMb * 0.1f }?.algorithm ?: "N/A"
        
        val llamaResult = videoResults.find { it.algorithm == "LLAMA" }
        val llamaWeaknesses = mutableListOf<String>()
        
        if (llamaResult != null) {
            val bestMos = videoResults.maxOf { it.avgMos }
            if (llamaResult.avgMos < bestMos * 0.95f) {
                llamaWeaknesses.add("Lower QoE score compared to ${videoResults.maxByOrNull { it.avgMos }?.algorithm}")
            }
            
            val minRebuffer = videoResults.minOf { it.rebufferRatio }
            if (llamaResult.rebufferRatio > minRebuffer * 1.2f) {
                llamaWeaknesses.add("Higher rebuffering compared to ${videoResults.minByOrNull { it.rebufferRatio }?.algorithm}")
            }
            
            val minSwitches = videoResults.minOf { it.qualitySwitches }
            if (llamaResult.qualitySwitches > minSwitches * 1.5f) {
                llamaWeaknesses.add("More quality switches than ${videoResults.minByOrNull { it.qualitySwitches }?.algorithm}")
            }
            
            val minCpu = videoResults.minOf { it.avgCpuUsage }
            if (llamaResult.avgCpuUsage > minCpu * 1.3f) {
                llamaWeaknesses.add("Higher CPU usage compared to ${videoResults.minByOrNull { it.avgCpuUsage }?.algorithm}")
            }
        }
        
        return AlgorithmComparison(
            videoName = videoName,
            results = videoResults,
            bestOverall = bestOverall,
            bestQuality = bestQuality,
            bestStability = bestStability,
            bestLowLatency = bestLowLatency,
            bestResourceEfficiency = bestResource,
            llamaWeaknesses = llamaWeaknesses
        )
    }
    
    /**
     * Stop running tests
     */
    fun stopTests() {
        isRunning = false
        testJob?.cancel()
        _progress.value = _progress.value.copy(status = TestStatus.IDLE)
    }
    
    /**
     * Get all results
     */
    fun getResults(): List<AlgorithmTestResult> = results.toList()
    
    /**
     * Clear results
     */
    fun clearResults() {
        results.clear()
        _progress.value = TestProgress()
    }
}
