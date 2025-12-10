/**
 * QoE ABR Evaluator - Settings Activity
 */

package com.qoeplayer.ui.screens

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qoeplayer.settings.SettingsManager
import com.qoeplayer.ui.theme.QoEABREvaluatorTheme

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QoEABREvaluatorTheme {
                SettingsScreen(onBackPressed = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBackPressed: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { SettingsManager(context) }
    var harmonicMeanSize by remember { mutableStateOf(settings.harmonicMeanSize.toFloat()) }
    var bufferTarget by remember { mutableStateOf(settings.bufferTarget.toFloat()) }
    var throughputSafety by remember { mutableStateOf(settings.throughputSafety) }
    var enableResourceAwareness by remember { mutableStateOf(settings.enableResourceAwareness) }
    var cpuThreshold by remember { mutableStateOf(settings.cpuThreshold.toFloat()) }
    var enableLowLatencyMode by remember { mutableStateOf(settings.lowLatencyMode) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings",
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsSection(title = "Algorithm Parameters") {
                SliderSetting(
                    title = "Harmonic Mean Window Size",
                    description = "Number of samples for LLAMA throughput calculation",
                    value = harmonicMeanSize,
                    onValueChange = {
                        harmonicMeanSize = it
                        settings.harmonicMeanSize = it.toInt()
                    },
                    valueRange = 5f..50f,
                    steps = 8,
                    valueFormatter = { "${it.toInt()} samples" }
                )

                SliderSetting(
                    title = "Buffer Target",
                    description = "Target buffer level for playback",
                    value = bufferTarget,
                    onValueChange = {
                        bufferTarget = it
                        settings.bufferTarget = it.toInt()
                    },
                    valueRange = 2f..30f,
                    steps = 13,
                    valueFormatter = { "${it.toInt()} seconds" }
                )

                SliderSetting(
                    title = "Throughput Safety Factor",
                    description = "Margin for bitrate selection",
                    value = throughputSafety,
                    onValueChange = {
                        throughputSafety = it
                        settings.throughputSafety = it
                    },
                    valueRange = 0.5f..1f,
                    steps = 9,
                    valueFormatter = { "${(it * 100).toInt()}%" }
                )
            }

            SettingsSection(title = "Resource Awareness") {
                SwitchSetting(
                    title = "Enable Resource Awareness",
                    description = "Adjust quality based on device resources",
                    checked = enableResourceAwareness,
                    onCheckedChange = {
                        enableResourceAwareness = it
                        settings.enableResourceAwareness = it
                    }
                )

                if (enableResourceAwareness) {
                    SliderSetting(
                        title = "CPU Threshold",
                        description = "Reduce quality when CPU exceeds this level",
                        value = cpuThreshold,
                        onValueChange = {
                            cpuThreshold = it
                            settings.cpuThreshold = it.toInt()
                        },
                        valueRange = 50f..100f,
                        steps = 9,
                        valueFormatter = { "${it.toInt()}%" }
                    )
                }
            }

            SettingsSection(title = "Streaming Mode") {
                SwitchSetting(
                    title = "Low Latency Mode",
                    description = "Optimize for minimal playback delay",
                    checked = enableLowLatencyMode,
                    onCheckedChange = {
                        enableLowLatencyMode = it
                        settings.lowLatencyMode = it
                    }
                )
            }

            SettingsSection(title = "About") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "QoE ABR Evaluator",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Version 2.0.0",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Multi-Algorithm ABR Testing Platform for Mobile Streaming Research",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Algorithms: LLAMA, LOL+, L2A, FastABR, BOLA, Stallion",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                content = content
            )
        }
    }
}

@Composable
fun SliderSetting(
    title: String,
    description: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueFormatter: (Float) -> String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = valueFormatter(value),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier.fillMaxWidth()
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
fun SwitchSetting(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
}
