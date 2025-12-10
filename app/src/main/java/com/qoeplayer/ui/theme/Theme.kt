/**
 * QoE ABR Evaluator - Jetpack Compose Theme
 */

package com.qoeplayer.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val Primary = Color(0xFF1E88E5)
val PrimaryDark = Color(0xFF1565C0)
val PrimaryLight = Color(0xFF64B5F6)
val Secondary = Color(0xFF43A047)
val SecondaryDark = Color(0xFF2E7D32)

val MetricGreen = Color(0xFF00C853)
val MetricYellow = Color(0xFFFFD600)
val MetricOrange = Color(0xFFFF9100)
val MetricRed = Color(0xFFFF1744)

val AlgoLlama = Color(0xFF1E88E5)
val AlgoLolPlus = Color(0xFF43A047)
val AlgoL2A = Color(0xFFFB8C00)
val AlgoFastABR = Color(0xFF8E24AA)
val AlgoBola = Color(0xFFE53935)
val AlgoStallion = Color(0xFF00ACC1)

private val LightColorScheme = lightColorScheme(
    primary = Primary,
    onPrimary = Color.White,
    primaryContainer = PrimaryLight,
    onPrimaryContainer = Color(0xFF002064),
    secondary = Secondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC8E6C9),
    onSecondaryContainer = Color(0xFF1B5E20),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF212121),
    surface = Color.White,
    onSurface = Color(0xFF212121),
    surfaceVariant = Color(0xFFE3F2FD),
    onSurfaceVariant = Color(0xFF757575),
    error = Color(0xFFB00020),
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryLight,
    onPrimary = Color(0xFF002064),
    primaryContainer = PrimaryDark,
    onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFF81C784),
    onSecondary = Color(0xFF003300),
    secondaryContainer = SecondaryDark,
    onSecondaryContainer = Color(0xFFC8E6C9),
    background = Color(0xFF121212),
    onBackground = Color(0xFFE0E0E0),
    surface = Color(0xFF1E1E1E),
    onSurface = Color(0xFFE0E0E0),
    surfaceVariant = Color(0xFF2C2C2C),
    onSurfaceVariant = Color(0xFFB0B0B0),
    error = Color(0xFFCF6679),
    onError = Color.Black
)

@Composable
fun QoEABREvaluatorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.primary.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }
    
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

@Composable
fun QoELivePlayerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    QoEABREvaluatorTheme(darkTheme = darkTheme, content = content)
}

fun getAlgorithmColor(algorithmName: String): Color {
    return when (algorithmName.uppercase()) {
        "LLAMA" -> AlgoLlama
        "LOL+", "LOLPLUS" -> AlgoLolPlus
        "L2A" -> AlgoL2A
        "FASTABR", "FAST_ABR" -> AlgoFastABR
        "BOLA" -> AlgoBola
        "STALLION" -> AlgoStallion
        else -> Primary
    }
}

fun getMetricColor(value: Float, thresholds: Triple<Float, Float, Float>): Color {
    return when {
        value >= thresholds.first -> MetricGreen
        value >= thresholds.second -> MetricYellow
        value >= thresholds.third -> MetricOrange
        else -> MetricRed
    }
}
