/**
 * QoE Live Player - Android Application for Thesis Demonstration
 * 
 * MetricCard.kt - Reusable UI component for displaying QoE metrics
 */

package com.qoeplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Battery4Bar
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qoeplayer.ui.theme.MetricBlue
import com.qoeplayer.ui.theme.MetricGreen
import com.qoeplayer.ui.theme.MetricRed
import com.qoeplayer.ui.theme.MetricYellow

/**
 * Single metric display card
 * 
 * @param label Metric label (e.g., "Bitrate", "Resolution")
 * @param value Metric value to display
 * @param icon Icon to show
 * @param iconTint Color for the icon
 * @param modifier Modifier for the card
 */
@Composable
fun MetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    iconTint: Color = MetricBlue,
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon with colored background
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = iconTint.copy(alpha = 0.15f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/**
 * QoE Metrics Grid Panel
 * Displays all QoE metrics in a organized grid layout
 */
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
    Column(
        modifier = modifier.padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Row 1: Bitrate and Resolution
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                label = "Current Bitrate",
                value = bitrate,
                icon = Icons.Default.Speed,
                iconTint = MetricGreen,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                label = "Resolution",
                value = resolution,
                icon = Icons.Default.Tv,
                iconTint = MetricBlue,
                modifier = Modifier.weight(1f)
            )
        }
        
        // Row 2: Buffer and Dropped Frames
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                label = "Buffer Duration",
                value = bufferDuration,
                icon = Icons.Default.Timer,
                iconTint = MetricBlue,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                label = "Dropped Frames",
                value = droppedFrames,
                icon = Icons.Default.Warning,
                iconTint = if (droppedFrames.toIntOrNull() ?: 0 > 10) MetricRed else MetricGreen,
                modifier = Modifier.weight(1f)
            )
        }
        
        // Row 3: Battery and WiFi
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                label = "Battery Level",
                value = batteryLevel,
                icon = Icons.Default.Battery4Bar,
                iconTint = getBatteryColor(batteryLevel),
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                label = "WiFi Strength",
                value = wifiStrength,
                icon = Icons.Default.Wifi,
                iconTint = getWifiColor(wifiStrength),
                modifier = Modifier.weight(1f)
            )
        }
        
        // Row 4: CPU and Memory
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                label = "CPU Usage",
                value = cpuUsage,
                icon = Icons.Default.Memory,
                iconTint = MetricBlue,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                label = "Memory Usage",
                value = memoryUsage,
                icon = Icons.Default.Memory,
                iconTint = MetricBlue,
                modifier = Modifier.weight(1f)
            )
        }
        
        // Row 5: Network and Latency
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricCard(
                label = "Network Type",
                value = networkType,
                icon = Icons.Default.NetworkCheck,
                iconTint = MetricBlue,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                label = "Latency",
                value = latency,
                icon = Icons.Default.Timer,
                iconTint = getLatencyColor(latency),
                modifier = Modifier.weight(1f)
            )
        }
        
        // Row 6: LLAMA Predicted Bitrate (Full Width)
        MetricCard(
            label = "LLAMA Predicted Bitrate",
            value = llamaBitrate,
            icon = Icons.Default.PlayCircle,
            iconTint = MetricGreen,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// Helper functions to determine metric colors based on values
private fun getBatteryColor(value: String): Color {
    val level = value.replace("%", "").toIntOrNull() ?: 0
    return when {
        level >= 50 -> MetricGreen
        level >= 20 -> MetricYellow
        else -> MetricRed
    }
}

private fun getWifiColor(value: String): Color {
    return if (value.contains("dBm")) {
        val rssi = value.replace(" dBm", "").toIntOrNull() ?: -100
        when {
            rssi >= -50 -> MetricGreen
            rssi >= -70 -> MetricYellow
            else -> MetricRed
        }
    } else {
        MetricBlue
    }
}

private fun getLatencyColor(value: String): Color {
    val latency = value.replace(" ms", "").toIntOrNull() ?: 0
    return when {
        latency < 50 -> MetricGreen
        latency < 150 -> MetricYellow
        else -> MetricRed
    }
}
