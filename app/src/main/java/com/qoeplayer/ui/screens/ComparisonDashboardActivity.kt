/**
 * QoE ABR Evaluator - Comparison Dashboard Activity
 * 
 * Displays side-by-side comparison of all ABR algorithms
 */

package com.qoeplayer.ui.screens

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.qoeplayer.models.AlgorithmTestResult
import com.qoeplayer.ui.theme.QoEABREvaluatorTheme
import com.qoeplayer.ui.theme.getAlgorithmColor
import com.qoeplayer.ui.theme.*

class ComparisonDashboardActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QoEABREvaluatorTheme {
                ComparisonDashboardScreen(onBackPressed = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComparisonDashboardScreen(onBackPressed: () -> Unit) {
    val sampleResults = remember { generateSampleResults() }
    var selectedMetric by remember { mutableStateOf("Overall Score") }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Algorithm Comparison",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackPressed) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                BestPerformersCard(results = sampleResults)
            }
            
            item {
                LlamaAnalysisCard(results = sampleResults)
            }
            
            item {
                Text(
                    text = "Detailed Comparison",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            
            item {
                MetricComparisonTable(results = sampleResults)
            }
            
            item {
                ResourceUsageCard(results = sampleResults)
            }
            
            item {
                QoEComparisonCard(results = sampleResults)
            }
        }
    }
}

@Composable
fun BestPerformersCard(results: List<AlgorithmTestResult>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Best Performers",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val bestOverall = results.maxByOrNull { it.getOverallScore() }
                val bestQuality = results.maxByOrNull { it.avgMos }
                val bestStability = results.minByOrNull { it.qualitySwitches }
                
                BestPerformerChip(
                    icon = Icons.Default.EmojiEvents,
                    label = "Overall",
                    algorithm = bestOverall?.algorithm ?: "N/A"
                )
                
                BestPerformerChip(
                    icon = Icons.Default.HighQuality,
                    label = "Quality",
                    algorithm = bestQuality?.algorithm ?: "N/A"
                )
                
                BestPerformerChip(
                    icon = Icons.Default.Straighten,
                    label = "Stability",
                    algorithm = bestStability?.algorithm ?: "N/A"
                )
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val bestLatency = results.minByOrNull { it.avgLatencyMs }
                val bestResource = results.minByOrNull { it.avgCpuUsage }
                val leastRebuffer = results.minByOrNull { it.rebufferRatio }
                
                BestPerformerChip(
                    icon = Icons.Default.Speed,
                    label = "Low Latency",
                    algorithm = bestLatency?.algorithm ?: "N/A"
                )
                
                BestPerformerChip(
                    icon = Icons.Default.Memory,
                    label = "Efficiency",
                    algorithm = bestResource?.algorithm ?: "N/A"
                )
                
                BestPerformerChip(
                    icon = Icons.Default.PlayCircle,
                    label = "Smooth",
                    algorithm = leastRebuffer?.algorithm ?: "N/A"
                )
            }
        }
    }
}

@Composable
fun BestPerformerChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    algorithm: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(100.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = getAlgorithmColor(algorithm),
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = algorithm,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = getAlgorithmColor(algorithm)
        )
    }
}

@Composable
fun LlamaAnalysisCard(results: List<AlgorithmTestResult>) {
    val llamaResult = results.find { it.algorithm == "LLAMA" }
    val weaknesses = mutableListOf<String>()
    
    if (llamaResult != null) {
        val bestMos = results.maxOf { it.avgMos }
        if (llamaResult.avgMos < bestMos * 0.95f) {
            val better = results.maxByOrNull { it.avgMos }?.algorithm
            weaknesses.add("Lower QoE than $better (${String.format("%.2f", llamaResult.avgMos)} vs ${String.format("%.2f", bestMos)})")
        }
        
        val minSwitches = results.minOf { it.qualitySwitches }
        if (llamaResult.qualitySwitches > minSwitches * 1.5f) {
            val better = results.minByOrNull { it.qualitySwitches }?.algorithm
            weaknesses.add("More quality switches than $better (${llamaResult.qualitySwitches} vs $minSwitches)")
        }
        
        val minCpu = results.minOf { it.avgCpuUsage }
        if (llamaResult.avgCpuUsage > minCpu * 1.2f) {
            weaknesses.add("Higher CPU usage (${String.format("%.1f", llamaResult.avgCpuUsage)}% vs ${String.format("%.1f", minCpu)}%)")
        }
    }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = AlgoLlama.copy(alpha = 0.1f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Analytics,
                    contentDescription = null,
                    tint = AlgoLlama,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "LLAMA Analysis",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AlgoLlama
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            if (weaknesses.isEmpty()) {
                Text(
                    text = "LLAMA performs well across all metrics!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MetricGreen
                )
            } else {
                Text(
                    text = "Areas for Improvement:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                weaknesses.forEach { weakness ->
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MetricOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = weakness,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MetricComparisonTable(results: List<AlgorithmTestResult>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "QoE Metrics Comparison",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Column {
                    TableHeader("Algorithm")
                    results.forEach { result ->
                        TableCell(
                            text = result.algorithm,
                            color = getAlgorithmColor(result.algorithm),
                            bold = true
                        )
                    }
                }
                
                Column {
                    TableHeader("MOS")
                    results.forEach { result ->
                        TableCell(String.format("%.2f", result.avgMos))
                    }
                }
                
                Column {
                    TableHeader("VMAF")
                    results.forEach { result ->
                        TableCell(String.format("%.1f", result.avgVmaf))
                    }
                }
                
                Column {
                    TableHeader("Rebuffer")
                    results.forEach { result ->
                        TableCell(String.format("%.2f%%", result.rebufferRatio * 100))
                    }
                }
                
                Column {
                    TableHeader("Switches")
                    results.forEach { result ->
                        TableCell(result.qualitySwitches.toString())
                    }
                }
                
                Column {
                    TableHeader("Latency")
                    results.forEach { result ->
                        TableCell("${result.avgLatencyMs} ms")
                    }
                }
                
                Column {
                    TableHeader("Score")
                    results.forEach { result ->
                        TableCell(
                            text = String.format("%.1f", result.getOverallScore()),
                            bold = true
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TableHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .width(80.dp)
            .padding(vertical = 8.dp),
        textAlign = TextAlign.Center
    )
}

@Composable
fun TableCell(
    text: String,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        color = color,
        modifier = Modifier
            .width(80.dp)
            .padding(vertical = 8.dp),
        textAlign = TextAlign.Center
    )
}

@Composable
fun ResourceUsageCard(results: List<AlgorithmTestResult>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Resource Usage Comparison",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            results.forEach { result ->
                ResourceBar(
                    algorithm = result.algorithm,
                    cpuUsage = result.avgCpuUsage,
                    memoryMb = result.avgMemoryMb,
                    batteryDrain = result.batteryDrainPercent
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
fun ResourceBar(
    algorithm: String,
    cpuUsage: Float,
    memoryMb: Long,
    batteryDrain: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = algorithm,
            style = MaterialTheme.typography.labelMedium,
            color = getAlgorithmColor(algorithm),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(80.dp)
        )
        
        Column(modifier = Modifier.weight(1f)) {
            LinearProgressIndicator(
                progress =  cpuUsage / 100f ,
                modifier = Modifier.fillMaxWidth(),
                color = getAlgorithmColor(algorithm),
            )
            Text(
                text = "CPU: ${String.format("%.1f", cpuUsage)}% | RAM: ${memoryMb}MB | Battery: ${batteryDrain}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun QoEComparisonCard(results: List<AlgorithmTestResult>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Quality of Experience Ranking",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            val sorted = results.sortedByDescending { it.getOverallScore() }
            
            sorted.forEachIndexed { index, result ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#${index + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(40.dp)
                    )
                    
                    Text(
                        text = result.algorithm,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = getAlgorithmColor(result.algorithm),
                        modifier = Modifier.weight(1f)
                    )
                    
                    Text(
                        text = String.format("%.1f", result.getOverallScore()),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                
                if (index < sorted.size - 1) {
                    Divider()
                }
            }
        }
    }
}

private fun generateSampleResults(): List<AlgorithmTestResult> {
    return listOf(
        AlgorithmTestResult(
            algorithm = "LLAMA",
            videoName = "Tears of Steel",
            testDurationMs = 60000,
            avgBitrate = 3500000,
            avgVmaf = 78.5f,
            avgMos = 3.8f,
            rebufferRatio = 0.02f,
            totalStallDurationMs = 1200,
            stallCount = 2,
            qualitySwitches = 8,
            qualityVariability = 0.45f,
            avgLatencyMs = 45,
            avgCpuUsage = 35f,
            avgMemoryMb = 180,
            batteryDrainPercent = 2,
            storageUsedMb = 25
        ),
        AlgorithmTestResult(
            algorithm = "LOL+",
            videoName = "Tears of Steel",
            testDurationMs = 60000,
            avgBitrate = 3200000,
            avgVmaf = 75.2f,
            avgMos = 3.9f,
            rebufferRatio = 0.01f,
            totalStallDurationMs = 600,
            stallCount = 1,
            qualitySwitches = 5,
            qualityVariability = 0.32f,
            avgLatencyMs = 38,
            avgCpuUsage = 32f,
            avgMemoryMb = 165,
            batteryDrainPercent = 2,
            storageUsedMb = 23
        ),
        AlgorithmTestResult(
            algorithm = "L2A",
            videoName = "Tears of Steel",
            testDurationMs = 60000,
            avgBitrate = 3800000,
            avgVmaf = 80.1f,
            avgMos = 3.7f,
            rebufferRatio = 0.03f,
            totalStallDurationMs = 1800,
            stallCount = 3,
            qualitySwitches = 12,
            qualityVariability = 0.58f,
            avgLatencyMs = 52,
            avgCpuUsage = 38f,
            avgMemoryMb = 195,
            batteryDrainPercent = 3,
            storageUsedMb = 28
        ),
        AlgorithmTestResult(
            algorithm = "FastABR",
            videoName = "Tears of Steel",
            testDurationMs = 60000,
            avgBitrate = 3100000,
            avgVmaf = 74.8f,
            avgMos = 3.6f,
            rebufferRatio = 0.015f,
            totalStallDurationMs = 900,
            stallCount = 2,
            qualitySwitches = 15,
            qualityVariability = 0.65f,
            avgLatencyMs = 35,
            avgCpuUsage = 28f,
            avgMemoryMb = 155,
            batteryDrainPercent = 2,
            storageUsedMb = 22
        ),
        AlgorithmTestResult(
            algorithm = "BOLA",
            videoName = "Tears of Steel",
            testDurationMs = 60000,
            avgBitrate = 3400000,
            avgVmaf = 77.3f,
            avgMos = 4.0f,
            rebufferRatio = 0.005f,
            totalStallDurationMs = 300,
            stallCount = 1,
            qualitySwitches = 4,
            qualityVariability = 0.28f,
            avgLatencyMs = 55,
            avgCpuUsage = 30f,
            avgMemoryMb = 170,
            batteryDrainPercent = 2,
            storageUsedMb = 24
        ),
        AlgorithmTestResult(
            algorithm = "Stallion",
            videoName = "Tears of Steel",
            testDurationMs = 60000,
            avgBitrate = 2900000,
            avgVmaf = 72.5f,
            avgMos = 3.85f,
            rebufferRatio = 0.002f,
            totalStallDurationMs = 120,
            stallCount = 0,
            qualitySwitches = 6,
            qualityVariability = 0.35f,
            avgLatencyMs = 40,
            avgCpuUsage = 33f,
            avgMemoryMb = 175,
            batteryDrainPercent = 2,
            storageUsedMb = 21
        )
    )
}
