package br.com.radarpecas.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val RadarPrimary = Color(0xFF006375)
val RadarPrimaryDark = Color(0xFF003844)
val RadarPrimaryLight = Color(0xFFE6F4F7)
val RadarBackground = Color(0xFFF8FAFC)
val RadarSurface = Color(0xFFFFFFFF)
val RadarSurfaceAlt = Color(0xFFF1F5F9)
val RadarText = Color(0xFF0F172A)
val RadarTextMuted = Color(0xFF64748B)
val RadarAccentGold = Color(0xFFF59E0B)
val RadarAccentRed = Color(0xFFDC2626)

private val RadarLightColors = lightColorScheme(
    primary = RadarPrimary,
    onPrimary = Color.White,
    primaryContainer = RadarPrimaryLight,
    onPrimaryContainer = RadarPrimaryDark,
    secondary = RadarAccentGold,
    onSecondary = RadarText,
    error = RadarAccentRed,
    onError = Color.White,
    background = RadarBackground,
    onBackground = RadarText,
    surface = RadarSurface,
    onSurface = RadarText,
    surfaceVariant = RadarSurfaceAlt,
    onSurfaceVariant = RadarTextMuted,
)

@Composable
fun RadarPecasTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RadarLightColors,
        content = content,
    )
}
