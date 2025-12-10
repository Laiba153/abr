/**
 * QoE ABR Evaluator - Algorithm Test Activity
 * 
 * Runs sequential tests on all ABR algorithms
 */

package com.qoeplayer.ui.screens

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qoeplayer.comparison.AlgorithmTestRunner
import com.qoeplayer.comparison.TestProgress
import com.qoeplayer.comparison.TestStatus
import com.qoeplayer.database.ResearchDatabase
import com.qoeplayer.database.TestVideoConfig
import com.qoeplayer.logging.SessionLogger
import com.qoeplayer.models.AlgorithmTestResult
import com.qoeplayer.network.NetworkSimulator
import com.qoeplayer.ui.theme.QoEABREvaluatorTheme
import com.qoeplayer.ui.theme.getAlgorithmColor
import kotlinx.coroutines.launch

class AlgorithmTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QoEABREvaluatorTheme {
                AlgorithmTestScreen(onBackPressed = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlgorithmTestScreen(onBackPressed: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    val networkSimulator = remember { NetworkSimulator() }
    val researchDatabase = remember { ResearchDatabase(context) }
    val testRunner = remember { AlgorithmTestRunner(context, networkSimulator, researchDatabase) }
    val sessionLogger = remember { SessionLogger(context) }
    
    val progress by testRunner.progress.collectAsState()
    var results by remember { mutableStateOf<List<AlgorithmTestResult>>(emptyList()) }
    var testDuration by remember { mutableStateOf(60) }
    var selectedVideos by remember { mutableStateOf(TestVideoConfig.getAllVideos()) }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Algorithm Testing",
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
                TestConfigurationCard(
                    testDuration = testDuration,
                    onDurationChange = { testDuration = it },
                    isRunning = progress.status == TestStatus.RUNNING
                )
            }
            
            item {
                TestControlCard(
                    progress = progress,
                    onStartTests = {
                        scope.launch {
                            results = testRunner.runAllTests(
                                videos = selectedVideos,
                                testDurationPerVideoSec = testDuration
                            )
                            sessionLogger.saveAlgorithmResults(results)
                        }
                    },
                    onStopTests = { testRunner.stopTests() },
                    onExportResults = {
                        if (results.isNotEmpty()) {
                            val csvPath = sessionLogger.exportResultsToCSV(results)
                            val jsonPath = sessionLogger.saveAlgorithmResults(results)
                        }
                    },
                    onViewComparison = {
                        val intent = Intent(context, ComparisonDashboardActivity::class.java)
                        context.startActivity(intent)
                    }
                )
            }
            
            if (progress.status == TestStatus.RUNNING) {
                item {
                    TestProgressCard(progress = progress)
                }
            }
            
            if (results.isNotEmpty()) {
                item {
                    Text(
                        text = "Test Results",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                
                items(results) { result ->
                    ResultCard(result = result)
                }
            }
        }
    }
}

@Composable
fun TestConfigurationCard(
    testDuration: Int,
    onDurationChange: (Int) -> Unit,
    isRunning: Boolean
) {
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
                text = "Test Configuration",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "Test Duration: $testDuration seconds per video",
                style = MaterialTheme.typography.bodyMedium
            )
            
            Slider(
                value = testDuration.toFloat(),
                onValueChange = { onDurationChange(it.toInt()) },
                valueRange = 30f..180f,
                steps = 5,
                enabled = !isRunning,
                modifier = Modifier.fillMaxWidth()
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = "Algorithms: LLAMA, LOL+, L2A, FastABR, BOLA, Stallion",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Text(
                text = "Videos: Tears of Steel, Big Buck Bunny, Sintel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TestControlCard(
    progress: TestProgress,
    onStartTests: () -> Unit,
    onStopTests: () -> Unit,
    onExportResults: () -> Unit,
    onViewComparison: () -> Unit
) {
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
            when (progress.status) {
                TestStatus.IDLE -> {
                    Button(
                        onClick = onStartTests,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start All Algorithm Tests")
                    }
                }
                
                TestStatus.RUNNING -> {
                    Button(
                        onClick = onStopTests,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Stop Tests")
                    }
                }
                
                TestStatus.COMPLETED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onViewComparison,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.BarChart, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Compare")
                        }
                        
                        OutlinedButton(
                            onClick = onExportResults,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export")
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Button(
                        onClick = onStartTests,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Run Tests Again")
                    }
                }
                
                else -> {}
            }
        }
    }
}

@Composable
fun TestProgressCard(progress: TestProgress) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Testing: ${progress.currentAlgorithm}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = getAlgorithmColor(progress.currentAlgorithm)
                )
                
                Text(
                    text = "${(progress.overallProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            LinearProgressIndicator(
                progress = progress.overallProgress,
                modifier = Modifier.fillMaxWidth(),
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Video: ${progress.currentVideo}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                Text(
                    text = "Algorithm ${progress.algorithmProgress}/${progress.totalAlgorithms}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            progress.currentMetrics?.let { metrics ->
                Spacer(modifier = Modifier.height(12.dp))
                
                Divider()
                
                Spacer(modifier = Modifier.height(12.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Bitrate", style = MaterialTheme.typography.labelSmall)
                        Text(
                            metrics.getBitrateFormatted(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("MOS", style = MaterialTheme.typography.labelSmall)
                        Text(
                            String.format("%.2f", metrics.ituP1203Mos),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Buffer", style = MaterialTheme.typography.labelSmall)
                        Text(
                            metrics.getBufferFormatted(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ResultCard(result: AlgorithmTestResult) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = result.algorithm,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = getAlgorithmColor(result.algorithm)
                )
                
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Score: ${String.format("%.1f", result.getOverallScore())}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            
            Text(
                text = result.videoName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ResultMetric("MOS", String.format("%.2f", result.avgMos))
                ResultMetric("VMAF", String.format("%.1f", result.avgVmaf))
                ResultMetric("Rebuffer", String.format("%.2f%%", result.rebufferRatio * 100))
                ResultMetric("Switches", result.qualitySwitches.toString())
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ResultMetric("CPU", String.format("%.1f%%", result.avgCpuUsage))
                ResultMetric("RAM", "${result.avgMemoryMb} MB")
                ResultMetric("Battery", "${result.batteryDrainPercent}%")
                ResultMetric("Storage", "${result.storageUsedMb} MB")
            }
        }
    }
}

@Composable
fun ResultMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
