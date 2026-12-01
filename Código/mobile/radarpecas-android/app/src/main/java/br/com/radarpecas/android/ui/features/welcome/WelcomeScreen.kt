package br.com.radarpecas.android.ui.features.welcome

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.radarpecas.android.ui.components.RadarBrandMark
import br.com.radarpecas.android.ui.components.RadarCard
import br.com.radarpecas.android.ui.theme.RadarAccentGold
import br.com.radarpecas.android.ui.theme.RadarPrimary
import br.com.radarpecas.android.ui.theme.RadarPrimaryDark
import br.com.radarpecas.android.ui.theme.RadarPrimaryOnDark
import br.com.radarpecas.android.ui.theme.RadarWhatsAppGreenDark
import br.com.radarpecas.android.ui.theme.RadarWhatsAppGreenLight
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private data class WelcomeSlide(
    val badge: String,
    val title: String,
    val subtitle: String,
)

private val welcomeSlides = listOf(
    WelcomeSlide(
        badge = "Busca inteligente na sua região",
        title = "Encontre a peça certa perto de você",
        subtitle = "Veja preços reais e estoque das motopeças de Sergipe no mapa interativo — sem perder tempo rodando a cidade.",
    ),
    WelcomeSlide(
        badge = "Garagem Virtual",
        title = "Compatibilidade garantida para sua moto",
        subtitle = "Salve suas motocicletas na Garagem Virtual e filtre automaticamente peças compatíveis com o modelo e ano exatos.",
    ),
    WelcomeSlide(
        badge = "Do app direto ao balcão",
        title = "Confirme no WhatsApp e retire na hora",
        subtitle = "Fale direto com o lojista, trace a rota pelo mapa e avalie o atendimento. Entre ou crie sua conta gratuita para começar!",
    ),
)

@Composable
fun WelcomeScreen(
    onOpenLogin: () -> Unit,
    onOpenCadastro: () -> Unit,
    onExploreAsGuest: () -> Unit,
    modifier: Modifier = Modifier,
    isReplay: Boolean = false,
    onFinishReplay: () -> Unit = onExploreAsGuest,
) {
    val pagerState = rememberPagerState(pageCount = { welcomeSlides.size })
    val scope = rememberCoroutineScope()
    val isDark = isSystemInDarkTheme()
    val isLastPage = pagerState.currentPage == welcomeSlides.lastIndex

    val bgBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(Color(0xFF0A1B2A), MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background)
        } else {
            listOf(Color(0xFFE3F3F7), MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background)
        },
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        // Topo: marca + botão Pular (ou Fechar no modo revisão)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RadarBrandMark(size = 38.dp, iconSize = 20.dp)
                Column {
                    Text(
                        text = "RadarPeças",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Motopeças locais",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (isReplay) {
                TextButton(onClick = onFinishReplay) {
                    Text("Fechar")
                }
            } else if (!isLastPage) {
                TextButton(
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage(welcomeSlides.lastIndex)
                        }
                    },
                ) {
                    Text("Pular")
                }
            }
        }

        // Pager interativo com efeito sutil de parallax / escala
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { page ->
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                .absoluteValue
                .coerceIn(0f, 1f)

            val slide = welcomeSlides[page]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = 1f - (pageOffset * 0.06f)
                        scaleX = scale
                        scaleY = scale
                        alpha = 1f - (pageOffset * 0.45f)
                        translationY = pageOffset * 24f
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(276.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when (page) {
                        0 -> RadarDiscoveryArtwork()
                        1 -> VirtualGarageArtwork()
                        else -> ConversionFlowArtwork()
                    }
                }

                Spacer(Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = slide.badge,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = slide.title,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = if (isReplay && page == welcomeSlides.lastIndex) {
                        "Fale direto com o lojista, trace a rota pelo mapa e avalie o atendimento sempre que precisar."
                    } else {
                        slide.subtitle
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }

        // Indicador animado de páginas
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(welcomeSlides.size) { index ->
                val selected = pagerState.currentPage == index
                val width by animateDpAsState(
                    targetValue = if (selected) 28.dp else 8.dp,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "dot_width_$index",
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .height(8.dp)
                        .width(width)
                        .clip(CircleShape)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            },
                        ),
                )
            }
        }

        // Área inferior de ações (transição suave para o funil de Login / Cadastro)
        AnimatedContent(
            targetState = isLastPage,
            transitionSpec = {
                (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 4 }) togetherWith
                    (fadeOut(tween(160)) + slideOutVertically(tween(160)) { -it / 6 })
            },
            label = "welcome_cta_transition",
        ) { last ->
            if (!last) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        Text("Continuar", fontSize = 15.sp)
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    if (!isReplay) {
                        TextButton(onClick = onOpenLogin) {
                            Text("Já tenho conta • Entrar")
                        }
                    }
                }
            } else if (isReplay) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Button(
                        onClick = onFinishReplay,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        Text("Voltar ao Perfil", fontSize = 15.sp)
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Button(
                        onClick = onOpenLogin,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        Text("Entrar na minha conta", fontSize = 15.sp)
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenCadastro,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Text("Criar conta gratuita", fontSize = 15.sp)
                    }
                    TextButton(onClick = onExploreAsGuest) {
                        Text(
                            text = "Explorar primeiro sem conta",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadarDiscoveryArtwork() {
    val transition = rememberInfiniteTransition(label = "radar_pulse")
    val pulseA by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_a",
    )
    val pulseB = (pulseA + 0.5f) % 1f
    val floatY by transition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "float_y",
    )

    val ringColor = if (isSystemInDarkTheme()) RadarPrimaryOnDark else RadarPrimary

    Box(
        modifier = Modifier.size(264.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxR = size.minDimension * 0.48f
            val baseR = size.minDimension * 0.16f

            // Anéis estáticos sutis de radar
            listOf(0.55f, 0.78f, 0.98f).forEach { factor ->
                drawCircle(
                    color = ringColor.copy(alpha = 0.10f),
                    radius = maxR * factor,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }

            // Ondas pulsantes
            listOf(pulseA, pulseB).forEach { p ->
                val radius = baseR + (maxR - baseR) * p
                val alpha = (1f - p) * 0.35f
                drawCircle(
                    color = ringColor.copy(alpha = alpha),
                    radius = radius,
                    style = Stroke(width = 2.5.dp.toPx()),
                )
            }
        }

        RadarBrandMark(size = 86.dp, iconSize = 42.dp)

        FloatingPillChip(
            icon = Icons.Default.LocationOn,
            text = "Itabaiana - SE",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 8.dp, y = (22f + floatY).dp),
        )
        FloatingPillChip(
            icon = Icons.Default.Storefront,
            text = "13 lojas • 450 m",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-4).dp, y = (-24f - floatY).dp),
        )
        FloatingPillChip(
            icon = Icons.Default.Star,
            text = "5,0",
            tint = RadarAccentGold,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-10).dp, y = (54f - floatY * 0.8f).dp),
        )
    }
}

@Composable
private fun VirtualGarageArtwork() {
    val transition = rememberInfiniteTransition(label = "garage_float")
    val bob by transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "garage_bob",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(256.dp),
        contentAlignment = Alignment.Center,
    ) {
        RadarCard(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .offset(y = bob.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
            borderWidth = 1.5.dp,
            elevation = 4.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(RadarPrimary, RadarPrimaryDark))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.TwoWheeler,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sua Moto Ativa", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text("Honda CG 160 Titan", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Ano 2022 • Garagem Virtual",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Compatível com sua moto",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }

        FloatingPillChip(
            icon = Icons.Default.LocalOffer,
            text = "-14% OFF",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-12).dp, y = (16f - bob).dp),
        )
    }
}

@Composable
private fun ConversionFlowArtwork() {
    val transition = rememberInfiniteTransition(label = "conv_float")
    val bob by transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "conv_bob",
    )
    val whatsGreen = if (isSystemInDarkTheme()) RadarWhatsAppGreenDark else RadarWhatsAppGreenLight

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(256.dp),
        contentAlignment = Alignment.Center,
    ) {
        RadarCard(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .offset(y = bob.dp),
            elevation = 4.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Pastilha de Freio Dianteira", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Em estoque • 750 m de você",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "R$ 30,39",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = whatsGreen,
                        contentColor = Color.White,
                        modifier = Modifier.weight(1.3f).height(42.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("WhatsApp", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f).height(42.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Rota", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        FloatingPillChip(
            icon = Icons.Default.VerifiedUser,
            text = "Privacidade LGPD",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = 16.dp, y = (-12f - bob).dp),
        )
    }
}

@Composable
private fun FloatingPillChip(
    icon: ImageVector,
    text: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 4.dp,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
