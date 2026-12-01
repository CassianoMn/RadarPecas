package br.com.radarpecas.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Paleta oficial RadarPeças
val RadarPrimary = Color(0xFF006375)
val RadarPrimaryDark = Color(0xFF003844)
val RadarPrimaryLight = Color(0xFFDCF2F6)
val RadarPrimaryOnDark = Color(0xFF4DD0E1)
val RadarPrimaryContainerDark = Color(0xFF0B3C49)

val RadarBackground = Color(0xFFF4F7F9)
val RadarSurface = Color(0xFFFFFFFF)
val RadarSurfaceAlt = Color(0xFFEEF3F6)
val RadarText = Color(0xFF0F172A)
val RadarTextMuted = Color(0xFF52637A)

val RadarDarkBackground = Color(0xFF09111D)
val RadarDarkSurface = Color(0xFF111B2B)
val RadarDarkSurfaceAlt = Color(0xFF1A273B)
val RadarDarkText = Color(0xFFF1F5F9)
val RadarDarkTextMuted = Color(0xFF94A3B8)

val RadarAccentGold = Color(0xFFF59E0B)
val RadarGoldContainerLight = Color(0xFFFEF3C7)
val RadarGoldContainerDark = Color(0xFF452A00)
val RadarAccentRed = Color(0xFFDC2626)
val RadarSuccess = Color(0xFF15803D)
val RadarSuccessContainerLight = Color(0xFFDCFCE7)
val RadarSuccessContainerDark = Color(0xFF14532D)

// Cor dedicada para CTAs de conversão via WhatsApp (contraste WCAG AA garantido com texto branco)
val RadarWhatsAppGreenLight = Color(0xFF15803D)
val RadarWhatsAppGreenDark = Color(0xFF16A34A)

private val RadarLightColors = lightColorScheme(
    primary = RadarPrimary,
    onPrimary = Color.White,
    primaryContainer = RadarPrimaryLight,
    onPrimaryContainer = RadarPrimaryDark,
    secondary = RadarAccentGold,
    onSecondary = RadarText,
    // Mantém pílulas de navegação e FilterChips selecionados harmonizados com o teal da marca
    secondaryContainer = RadarPrimaryLight,
    onSecondaryContainer = RadarPrimaryDark,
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
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF0F4F7),
    surfaceContainerHighest = Color(0xFFE5EDF1),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
)

private val RadarDarkColors = darkColorScheme(
    primary = RadarPrimaryOnDark,
    onPrimary = Color(0xFF00323B),
    primaryContainer = RadarPrimaryContainerDark,
    onPrimaryContainer = Color(0xFFB2EBF2),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF1E1300),
    secondaryContainer = Color(0xFF0F404D),
    onSecondaryContainer = Color(0xFFA5F3FC),
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color(0xFF052E16),
    tertiaryContainer = RadarSuccessContainerDark,
    onTertiaryContainer = Color(0xFFBBF7D0),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5C151B),
    onErrorContainer = Color(0xFFFECACA),
    background = RadarDarkBackground,
    onBackground = RadarDarkText,
    surface = RadarDarkSurface,
    onSurface = RadarDarkText,
    surfaceVariant = RadarDarkSurfaceAlt,
    onSurfaceVariant = RadarDarkTextMuted,
    surfaceContainerLowest = Color(0xFF070E18),
    surfaceContainerLow = Color(0xFF0E1726),
    surfaceContainer = Color(0xFF111B2B),
    surfaceContainerHigh = Color(0xFF172438),
    surfaceContainerHighest = Color(0xFF203048),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF1E2D42),
)

private val RadarShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

private val RadarTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.25).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.15).sp,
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
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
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
        shapes = RadarShapes,
        content = content,
    )
}
