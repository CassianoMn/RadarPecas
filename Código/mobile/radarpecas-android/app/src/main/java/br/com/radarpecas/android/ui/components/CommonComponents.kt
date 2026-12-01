package br.com.radarpecas.android.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.TireRepair
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.com.radarpecas.android.BuildConfig
import br.com.radarpecas.android.core.config.AssetUrlResolver
import br.com.radarpecas.android.core.network.GaragemItemDto
import br.com.radarpecas.android.ui.theme.RadarPrimary
import br.com.radarpecas.android.ui.theme.RadarPrimaryDark
import br.com.radarpecas.android.ui.theme.RadarWhatsAppGreenDark
import br.com.radarpecas.android.ui.theme.RadarWhatsAppGreenLight
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Superfície padrão elevada/delineada do RadarPeças (sem lavanda padrão do M3),
 * com resposta tátil suave em mola ao pressionar quando clicável.
 */
@Composable
fun RadarCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(18.dp),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    borderWidth: Dp = 1.dp,
    elevation: Dp = if (isSystemInDarkTheme()) 0.dp else 1.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors(containerColor = containerColor)
    val cardElevation = CardDefaults.cardElevation(defaultElevation = elevation)
    val border = BorderStroke(borderWidth, borderColor)
    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (pressed) 0.978f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "card_press_scale",
        )
        Card(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
            shape = shape,
            colors = colors,
            elevation = cardElevation,
            border = border,
            content = content,
        )
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = colors,
            elevation = cardElevation,
            border = border,
            content = content,
        )
    }
}

/**
 * Entrada suave escalonada (fade + leve elevação vertical) para blocos de conteúdo.
 */
@Composable
fun StaggeredReveal(
    delayMillis: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) kotlinx.coroutines.delay(delayMillis.toLong())
        visible = true
    }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "stagger_reveal",
    )
    Box(
        modifier = modifier.graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * 20f
        },
    ) {
        content()
    }
}

/**
 * Cabeçalho editorial limpo para abas principais (Explorar, Garagem, Perfil).
 */
@Composable
fun RadarTopHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

/**
 * Emblema circular da marca RadarPeças com gradiente teal.
 */
@Composable
fun RadarBrandMark(
    size: Dp = 64.dp,
    iconSize: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(RadarPrimary, RadarPrimaryDark),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.TwoWheeler,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Botão dedicado para conversão via WhatsApp com alto contraste (WCAG AA).
 */
@Composable
fun WhatsAppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val bg = if (isSystemInDarkTheme()) RadarWhatsAppGreenDark else RadarWhatsAppGreenLight
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = Color.White,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier.height(48.dp),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Chat,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Placeholder visual temático com gradiente suave e ícone semântico por categoria de peça/entidade.
 */
@Composable
fun CategoryArtworkPlaceholder(
    categoryHint: String? = null,
    fallbackIcon: ImageVector = Icons.Default.Build,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val normalized = remember(categoryHint) { categoryHint?.lowercase(Locale.ROOT).orEmpty() }
    val (icon, tintA, tintB, iconTint) = remember(normalized, fallbackIcon, dark) {
        when {
            "lubrific" in normalized || "óleo" in normalized || "oleo" in normalized -> QuadStyle(
                Icons.Default.Opacity,
                if (dark) Color(0xFF1D2C3F) else Color(0xFFE6F4F7),
                if (dark) Color(0xFF132234) else Color(0xFFD5ECF2),
                if (dark) Color(0xFF67E8F9) else Color(0xFF006375),
            )
            "elétr" in normalized || "eletr" in normalized || "igni" in normalized || "bater" in normalized -> QuadStyle(
                Icons.Default.Bolt,
                if (dark) Color(0xFF2B2416) else Color(0xFFFEF7E0),
                if (dark) Color(0xFF1F1A11) else Color(0xFFFDECC8),
                if (dark) Color(0xFFFBBF24) else Color(0xFFB45309),
            )
            "freio" in normalized || "pastilh" in normalized || "disco" in normalized -> QuadStyle(
                Icons.Default.RadioButtonChecked,
                if (dark) Color(0xFF2B1A20) else Color(0xFFFEECEC),
                if (dark) Color(0xFF1E1418) else Color(0xFFFCDADA),
                if (dark) Color(0xFFF87171) else Color(0xFFB91C1C),
            )
            "filtro" in normalized -> QuadStyle(
                Icons.Default.FilterAlt,
                if (dark) Color(0xFF152925) else Color(0xFFE8F7F0),
                if (dark) Color(0xFF10201D) else Color(0xFFD2EFE2),
                if (dark) Color(0xFF4ADE80) else Color(0xFF15803D),
            )
            "transmiss" in normalized || "relaç" in normalized || "corrent" in normalized || "motor" in normalized -> QuadStyle(
                Icons.Default.Settings,
                if (dark) Color(0xFF192438) else Color(0xFFEBF1F7),
                if (dark) Color(0xFF121C2B) else Color(0xFFDCE6F0),
                if (dark) Color(0xFF93C5FD) else Color(0xFF1E40AF),
            )
            "pneu" in normalized || "roda" in normalized -> QuadStyle(
                Icons.Default.TireRepair,
                if (dark) Color(0xFF1C2430) else Color(0xFFEEF2F6),
                if (dark) Color(0xFF141B25) else Color(0xFFE2E8F0),
                if (dark) Color(0xFFCBD5E1) else Color(0xFF334155),
            )
            fallbackIcon == Icons.Default.TwoWheeler -> QuadStyle(
                Icons.Default.TwoWheeler,
                if (dark) Color(0xFF0E2B36) else Color(0xFFE4F3F6),
                if (dark) Color(0xFF0B1F28) else Color(0xFFD1EAEF),
                if (dark) Color(0xFF4DD0E1) else Color(0xFF006375),
            )
            fallbackIcon == Icons.Default.Storefront -> QuadStyle(
                Icons.Default.Storefront,
                if (dark) Color(0xFF152536) else Color(0xFFE9F2F7),
                if (dark) Color(0xFF0E1B29) else Color(0xFFD9E8F0),
                if (dark) Color(0xFF67E8F9) else Color(0xFF006375),
            )
            else -> QuadStyle(
                fallbackIcon,
                if (dark) Color(0xFF172536) else Color(0xFFEBF2F6),
                if (dark) Color(0xFF111C2B) else Color(0xFFDFE9EF),
                if (dark) Color(0xFF67E8F9) else Color(0xFF006375),
            )
        }
    }

    Box(
        modifier = modifier.background(Brush.linearGradient(colors = listOf(tintA, tintB))),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = iconTint.copy(alpha = if (dark) 0.16f else 0.12f),
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

private data class QuadStyle(
    val icon: ImageVector,
    val start: Color,
    val end: Color,
    val tint: Color,
)

@Composable
fun RadarAsyncImage(
    rawUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    placeholderIcon: ImageVector = Icons.Default.Build,
    categoryHint: String? = null,
) {
    val context = LocalContext.current
    val resolved = remember(rawUrl) { AssetUrlResolver.resolve(rawUrl, BuildConfig.API_BASE_URL) }
    val bundledFallback = remember(rawUrl) { AssetUrlResolver.resolveBundledSeedAsset(rawUrl) }
    var useBundledFallback by remember(rawUrl) { mutableStateOf(false) }

    val activeUrl = if (useBundledFallback && bundledFallback != null) bundledFallback else resolved

    if (activeUrl == null) {
        CategoryArtworkPlaceholder(
            categoryHint = categoryHint,
            fallbackIcon = placeholderIcon,
            modifier = modifier,
        )
    } else {
        val request = remember(activeUrl) {
            ImageRequest.Builder(context)
                .data(activeUrl)
                .crossfade(true)
                .build()
        }
        SubcomposeAsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
            onError = {
                if (!useBundledFallback && bundledFallback != null) {
                    useBundledFallback = true
                }
            },
            loading = {
                ShimmerBox(modifier = Modifier.matchParentSize(), shape = RoundedCornerShape(0.dp))
            },
            error = {
                if (!useBundledFallback && bundledFallback != null) {
                    ShimmerBox(modifier = Modifier.matchParentSize(), shape = RoundedCornerShape(0.dp))
                } else {
                    CategoryArtworkPlaceholder(
                        categoryHint = categoryHint,
                        fallbackIcon = placeholderIcon,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            },
        )
    }
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
) {
    val transition = rememberInfiniteTransition(label = "radar_shimmer")
    val progress by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_x",
    )
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(progress * 400f, 0f),
        end = Offset((progress + 1f) * 400f, 200f),
    )
    Box(modifier = modifier.clip(shape).background(brush))
}

@Composable
fun OfferCardSkeleton(modifier: Modifier = Modifier) {
    RadarCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShimmerBox(modifier = Modifier.size(92.dp), shape = RoundedCornerShape(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.38f).height(12.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.92f).height(16.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.65f).height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShimmerBox(modifier = Modifier.width(86.dp).height(20.dp))
                    ShimmerBox(modifier = Modifier.width(56.dp).height(16.dp))
                }
            }
        }
    }
}

@Composable
fun StoreCardSkeleton(modifier: Modifier = Modifier) {
    RadarCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShimmerBox(modifier = Modifier.size(64.dp), shape = RoundedCornerShape(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.65f).height(16.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.9f).height(12.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.45f).height(12.dp))
            }
        }
    }
}

@Composable
fun DetailSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(230.dp), shape = RoundedCornerShape(20.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.35f).height(14.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.88f).height(24.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.50f).height(28.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(110.dp), shape = RoundedCornerShape(18.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(150.dp), shape = RoundedCornerShape(18.dp))
    }
}

@Composable
fun RatingBadge(
    media: Double,
    total: Int,
    modifier: Modifier = Modifier,
) {
    val ptBr = remember { Locale.forLanguageTag("pt-BR") }
    val notaFormatada = remember(media) { String.format(ptBr, "%.1f", media) }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Star,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = notaFormatada,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (total > 0) {
            Text(
                text = "($total)",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun DiscountPercentBadge(
    precoVenda: Double,
    precoEfetivo: Double,
    modifier: Modifier = Modifier,
) {
    if (precoVenda <= 0.0 || precoEfetivo >= precoVenda) return
    val pct = (((precoVenda - precoEfetivo) / precoVenda) * 100.0).roundToInt()
    if (pct <= 0) return

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.error,
        contentColor = Color.White,
    ) {
        Text(
            text = "-$pct%",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun PromoBadge(
    text: String = "Promoção",
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Default.LocalOffer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun CompatibilidadeBadge(
    label: String = "Compatível com sua moto",
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ActiveMotoBanner(
    moto: GaragemItemDto?,
    filtroAtivo: Boolean,
    onToggleFiltro: (() -> Unit)?,
    onOpenGaragem: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeFilterStyle = moto != null && filtroAtivo
    val containerBg by animateColorAsState(
        targetValue = if (activeFilterStyle) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(220),
        label = "active_moto_bg",
    )
    val containerBorder by animateColorAsState(
        targetValue = if (activeFilterStyle) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(220),
        label = "active_moto_border",
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = containerBg,
        border = BorderStroke(
            width = if (activeFilterStyle) 1.5.dp else 1.dp,
            color = containerBorder,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenGaragem)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = if (activeFilterStyle) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.TwoWheeler,
                        contentDescription = null,
                        tint = if (activeFilterStyle) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                if (moto != null) {
                    Text(
                        text = moto.apelido?.takeIf(String::isNotBlank)
                            ?: "${moto.marca} ${moto.modelo}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (activeFilterStyle) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${moto.marca} ${moto.modelo} • ${moto.anoFabricacao}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activeFilterStyle) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = "Selecione sua moto",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Filtre peças 100% compatíveis na Garagem",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (moto != null && onToggleFiltro != null) {
                Surface(
                    onClick = onToggleFiltro,
                    shape = RoundedCornerShape(10.dp),
                    color = if (filtroAtivo) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (filtroAtivo) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                ) {
                    Text(
                        text = if (filtroAtivo) "Filtrando" else "Filtrar",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

enum class WarmupStatus {
    CHECKING,
    READY,
    OFFLINE,
}

@Composable
fun ColdStartBanner(
    status: WarmupStatus,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = status != WarmupStatus.READY,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier,
    ) {
        val isChecking = status == WarmupStatus.CHECKING
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = if (isChecking) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.CloudQueue,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = if (isChecking) {
                        "Conectando ao servidor RadarPeças..."
                    } else {
                        "Servidor temporariamente indisponível."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isChecking) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                    modifier = Modifier.weight(1f),
                )
                if (!isChecking) {
                    TextButton(onClick = onRetry) {
                        Text("Tentar")
                    }
                }
            }
        }
    }
}

@Composable
fun LoadingState(
    message: String = "Carregando...",
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(strokeWidth = 3.dp)
        Spacer(Modifier.height(14.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Algo não saiu como esperado",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("Tentar novamente")
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(48.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvaliacaoDialog(
    lojaNome: String,
    isSubmitting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (nota: Int, comentario: String?, recomenda: Boolean) -> Unit,
) {
    var nota by remember { mutableIntStateOf(5) }
    var comentario by remember { mutableStateOf("") }
    var recomenda by remember { mutableStateOf(true) }

    val legendaNota = when (nota) {
        1 -> "Péssima experiência"
        2 -> "Abaixo do esperado"
        3 -> "Razoável"
        4 -> "Muito boa"
        else -> "Excelente!"
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Avaliar loja",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = lojaNome,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (star in 1..5) {
                        val starScale by animateFloatAsState(
                            targetValue = if (star == nota) 1.18f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                            label = "star_scale_$star",
                        )
                        IconButton(
                            onClick = { nota = star },
                            enabled = !isSubmitting,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = if (star <= nota) Icons.Default.Star else Icons.Outlined.StarOutline,
                                contentDescription = "$star estrelas",
                                tint = if (star <= nota) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                modifier = Modifier
                                    .size(38.dp)
                                    .graphicsLayer {
                                        scaleX = starScale
                                        scaleY = starScale
                                    },
                            )
                        }
                    }
                }
                AnimatedContent(
                    targetState = legendaNota,
                    transitionSpec = {
                        (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 3 }) togetherWith
                            (fadeOut(tween(120)) + slideOutVertically(tween(120)) { -it / 3 })
                    },
                    label = "rating_caption",
                ) { caption ->
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RecomendacaoPill(
                    selected = recomenda,
                    icon = Icons.Default.ThumbUp,
                    label = "Sim, recomendo",
                    enabled = !isSubmitting,
                    onClick = { recomenda = true },
                    modifier = Modifier.weight(1f),
                )
                RecomendacaoPill(
                    selected = !recomenda,
                    icon = Icons.Default.ThumbDown,
                    label = "Não recomendo",
                    enabled = !isSubmitting,
                    onClick = { recomenda = false },
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = comentario,
                onValueChange = { if (it.length <= 1000) comentario = it },
                label = { Text("Comentário (opcional)") },
                placeholder = { Text("Como foi o atendimento, preço e disponibilidade?") },
                minLines = 3,
                maxLines = 4,
                enabled = !isSubmitting,
                shape = RoundedCornerShape(14.dp),
                supportingText = {
                    Text(
                        text = "${comentario.length}/1000",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.38f).height(48.dp),
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = {
                        onSubmit(nota, comentario.trim().takeIf(String::isNotBlank), recomenda)
                    },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.62f).height(48.dp),
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (isSubmitting) "Enviando..." else "Publicar avaliação")
                }
            }
        }
    }
}

@Composable
private fun RecomendacaoPill(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
