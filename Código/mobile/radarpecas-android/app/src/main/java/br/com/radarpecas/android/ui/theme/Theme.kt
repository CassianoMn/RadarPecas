package br.com.radarpecas.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val RadarPrimary = Color(0xFF006375)
val RadarPrimaryDark = Color(0xFF003844)
val RadarPrimaryLight = Color(0xFFE6F4F7)
val RadarPrimaryOnDark = Color(0xFF4DD0E1)
val RadarPrimaryContainerDark = Color(0xFF004F5E)

val RadarBackground = Color(0xFFF8FAFC)
val RadarSurface = Color(0xFFFFFFFF)
val RadarSurfaceAlt = Color(0xFFF1F5F9)
val RadarText = Color(0xFF0F172A)
val RadarTextMuted = Color(0xFF64748B)

val RadarDarkBackground = Color(0xFF0B1220)
val RadarDarkSurface = Color(0xFF131D2E)
val RadarDarkSurfaceAlt = Color(0xFF1E293B)
val RadarDarkText = Color(0xFFF1F5F9)
val RadarDarkTextMuted = Color(0xFF94A3B8)

val RadarAccentGold = Color(0xFFF59E0B)
val RadarAccentRed = Color(0xFFDC2626)
val RadarSuccess = Color(0xFF16A34A)
val RadarSuccessContainerLight = Color(0xFFDCFCE7)
val RadarSuccessContainerDark = Color(0xFF14532D)

private val RadarLightColors = lightColorScheme(
    primary = RadarPrimary,
    onPrimary = Color.White,
    primaryContainer = RadarPrimaryLight,
    onPrimaryContainer = RadarPrimaryDark,
    secondary = RadarAccentGold,
    onSecondary = RadarText,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = RadarSuccess,
    onTertiary = Color.White,
    tertiaryContainer = RadarSuccessContainerLight,
    onTertiaryContainer = Color(0xFF14532D),
    error = RadarAccentRed,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = RadarBackground,
    onBackground = RadarText,
    surface = RadarSurface,
    onSurface = RadarText,
    surfaceVariant = RadarSurfaceAlt,
    onSurfaceVariant = RadarTextMuted,
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
)

private val RadarDarkColors = darkColorScheme(
    primary = RadarPrimaryOnDark,
    onPrimary = Color(0xFF003640),
    primaryContainer = RadarPrimaryContainerDark,
    onPrimaryContainer = Color(0xFFB2EBF2),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF1E1300),
    secondaryContainer = Color(0xFF452A00),
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color(0xFF052E16),
    tertiaryContainer = RadarSuccessContainerDark,
    onTertiaryContainer = Color(0xFFBBF7D0),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFECACA),
    background = RadarDarkBackground,
    onBackground = RadarDarkText,
    surface = RadarDarkSurface,
    onSurface = RadarDarkText,
    surfaceVariant = RadarDarkSurfaceAlt,
    onSurfaceVariant = RadarDarkTextMuted,
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF334155),
)

private val RadarTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun RadarPecasTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) RadarDarkColors else RadarLightColors,
        typography = RadarTypography,
        content = content,
    )
}
