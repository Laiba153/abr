/**
 * QoE ABR Evaluator - Metric Card Components
 */

package com.qoeplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qoeplayer.models.QoEMetrics
import com.qoeplayer.ui.theme.*

@Composable
fun MetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = color
            )
            
            Spacer(modifier = Modifier.height(4.dp))
            
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(2.dp))
            
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = color
            )
        }
    }
}

@Composable
fun QoEMetricsPanel(
    metrics: QoEMetrics,
    algorithmName: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                icon = Icons.Default.Speed,
                label = "Bitrate",
                value = metrics.getBitrateFormatted(),
                color = getMetricColor(metrics.bitrate / 1_000_000f, Triple(4f, 2f, 1f)),
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.AspectRatio,
                label = "Resolution",
                value = metrics.resolution,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.Downloading,
                label = "Buffer",
                value = metrics.getBufferFormatted(),
                color = getMetricColor(metrics.bufferDurationMs / 1000f, Triple(5f, 3f, 1f)),
                modifier = Modifier.weight(1f)
            )
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                icon = Icons.Default.Star,
                label = "MOS Score",
                value = String.format("%.2f", metrics.ituP1203Mos),
                color = getMetricColor(metrics.ituP1203Mos, Triple(4f, 3f, 2f)),
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.HighQuality,
                label = "VMAF",
                value = String.format("%.1f", metrics.vmafScore),
                color = getMetricColor(metrics.vmafScore, Triple(80f, 60f, 40f)),
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.NetworkCheck,
                label = "Latency",
                value = "${metrics.latencyMs} ms",
                color = getMetricColor(100f - metrics.latencyMs, Triple(50f, 20f, 0f)),
                modifier = Modifier.weight(1f)
            )
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                icon = Icons.Default.Memory,
                label = "CPU",
                value = String.format("%.1f%%", metrics.cpuUsage),
                color = getMetricColor(100f - metrics.cpuUsage, Triple(60f, 40f, 20f)),
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.Storage,
                label = "RAM",
                value = "${metrics.memoryUsageMb} MB",
                color = getMetricColor(500f - metrics.memoryUsageMb, Triple(300f, 200f, 100f)),
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.BatteryChargingFull,
                label = "Battery",
                value = "${metrics.batteryLevel}%",
                color = getMetricColor(metrics.batteryLevel.toFloat(), Triple(50f, 30f, 15f)),
                modifier = Modifier.weight(1f)
            )
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                icon = Icons.Default.Wifi,
                label = "Network",
                value = metrics.networkType,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.SignalCellularAlt,
                label = "WiFi Signal",
                value = "${metrics.wifiStrength} dBm",
                color = getMetricColor(metrics.wifiStrength.toFloat() + 100, Triple(70f, 50f, 30f)),
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.Code,
                label = "Algorithm",
                value = algorithmName,
                color = getAlgorithmColor(algorithmName),
                modifier = Modifier.weight(1f)
            )
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "SSIM",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = String.format("%.4f", metrics.ssim),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "PSNR",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = String.format("%.1f dB", metrics.psnr),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Dropped",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${metrics.droppedFrames}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (metrics.droppedFrames > 10) MetricRed else MetricGreen
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Throughput",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatBitrate(metrics.throughput),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private fun formatBitrate(bps: Long): String {
    return when {
        bps >= 1_000_000 -> String.format("%.1f Mbps", bps / 1_000_000.0)
        bps >= 1_000 -> String.format("%.1f Kbps", bps / 1_000.0)
        else -> "$bps bps"
    }
}

@Composable
fun QoEMetricsPanel(
    bitrate: String,
    resolution: String,
    bufferDuration: String,
    droppedFrames: String,
    batteryLevel: String,
    wifiStrength: String,
    cpuUsage: String,
    memoryUsage: String,
    networkType: String,
    llamaBitrate: String,
    latency: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(horizontal = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                icon = Icons.Default.Speed,
                label = "Bitrate",
                value = bitrate,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.AspectRatio,
                label = "Resolution",
                value = resolution,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.Layers,
                label = "Buffer",
                value = bufferDuration,
                modifier = Modifier.weight(1f)
            )
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                icon = Icons.Default.BrokenImage,
                label = "Dropped",
                value = droppedFrames,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.BatteryFull,
                label = "Battery",
                value = batteryLevel,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.Wifi,
                label = "WiFi",
                value = wifiStrength,
                modifier = Modifier.weight(1f)
            )
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                icon = Icons.Default.Memory,
                label = "CPU",
                value = cpuUsage,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.Storage,
                label = "Memory",
                value = memoryUsage,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.NetworkCell,
                label = "Network",
                value = networkType,
                modifier = Modifier.weight(1f)
            )
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                icon = Icons.Default.Code,
                label = "ABR Rec.",
                value = llamaBitrate,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.Default.Timer,
                label = "Latency",
                value = latency,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
