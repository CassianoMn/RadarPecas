package br.com.radarpecas.android.ui.features.oferta

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.core.intent.ExternalIntents
import br.com.radarpecas.android.core.location.GeoPoint
import br.com.radarpecas.android.core.network.GaragemItemDto
import br.com.radarpecas.android.core.network.ModeloMotoDto
import br.com.radarpecas.android.core.network.NetworkModule
import br.com.radarpecas.android.core.network.OfertaDetalheDto
import br.com.radarpecas.android.core.util.buildWhatsAppOfertaMessage
import br.com.radarpecas.android.core.util.formatCurrencyBrl
import br.com.radarpecas.android.core.util.formatDistanceKm
import br.com.radarpecas.android.core.util.formatIsoDateBr
import br.com.radarpecas.android.ui.components.CompatibilidadeBadge
import br.com.radarpecas.android.ui.components.DetailSkeleton
import br.com.radarpecas.android.ui.components.DiscountPercentBadge
import br.com.radarpecas.android.ui.components.ErrorState
import br.com.radarpecas.android.ui.components.MapPin
import br.com.radarpecas.android.ui.components.OsmMapView
import br.com.radarpecas.android.ui.components.PromoBadge
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RadarCard
import br.com.radarpecas.android.ui.components.RatingBadge
import br.com.radarpecas.android.ui.components.StaggeredReveal
import br.com.radarpecas.android.ui.components.WhatsAppButton
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfertaDetalheScreen(
    viewModel: OfertaDetalheViewModel,
    onBack: () -> Unit,
    onOpenLoja: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val oferta = state.oferta
    val feedback = state.feedbackMessage
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        if (feedback != null) {
            snackbarHostState.showSnackbar(feedback)
            viewModel.consumirFeedback(feedback)
        }
    }

    val insets = WindowInsets(0, 0, 0, 0)
    Scaffold(
        contentWindowInsets = insets,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = oferta?.peca?.categoria?.takeIf(String::isNotBlank) ?: "Detalhes da oferta",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                windowInsets = insets,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            AnimatedVisibility(
                visible = oferta != null,
                enter = slideInVertically(tween(240)) { it } + fadeIn(tween(180)),
                exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(140)),
            ) {
                if (oferta != null) {
                    OfertaAcoesBar(oferta, state.activeMoto, viewModel)
                }
            }
        },
    ) { innerPadding ->
        val contentModifier = Modifier.fillMaxSize().padding(innerPadding)
        when {
            state.isLoading -> DetailSkeleton(modifier = contentModifier)
            oferta == null -> ErrorState(
                message = state.errorMessage ?: "Não foi possível carregar a oferta.",
                onRetry = viewModel::carregarOferta,
                modifier = contentModifier,
            )
            else -> LazyColumn(
                modifier = contentModifier,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "hero") {
                    StaggeredReveal(delayMillis = 0) {
                        OfertaHeroSection(
                            oferta = oferta,
                            activeMoto = state.activeMoto,
                            compativelComMotoAtiva = state.compativelComMotoAtiva,
                        )
                    }
                }

                oferta.peca.descricao?.takeIf(String::isNotBlank)?.let { descricao ->
                    item(key = "descricao") {
                        StaggeredReveal(delayMillis = 60) {
                            RadarCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Sobre a peça", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = descricao,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                oferta.peca.especificacoes?.takeIf(String::isNotBlank)?.let { rawSpecs ->
                    item(key = "especificacoes") {
                        val rows = remember(rawSpecs) { parseEspecificacoesRows(rawSpecs) }
                        if (rows.isNotEmpty()) {
                            StaggeredReveal(delayMillis = 100) {
                                EspecificacoesCard(rows)
                            }
                        }
                    }
                }

                item(key = "compatibilidades") {
                    StaggeredReveal(delayMillis = 130) {
                        MotosCompativeisCard(
                            motos = oferta.compatibilidades,
                            activeMoto = state.activeMoto,
                        )
                    }
                }

                item(key = "loja") {
                    StaggeredReveal(delayMillis = 160) {
                        OfertaLojaCard(
                            oferta = oferta,
                            onOpenLoja = { onOpenLoja(oferta.loja.id) },
                            onOpenRota = {
                                viewModel.registrarCliqueAssincrono()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfertaAcoesBar(
    oferta: OfertaDetalheDto,
    activeMoto: GaragemItemDto?,
    viewModel: OfertaDetalheViewModel,
) {
    val context = LocalContext.current
    val loja = oferta.loja
    val telefone = loja.telefoneContato?.takeIf(ExternalIntents::hasPhoneNumber)

    Column {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = {
                        viewModel.registrarCliqueAssincrono()
                        if (!ExternalIntents.openRoute(context, loja.latitude, loja.longitude, loja.nomeFantasia)) {
                            viewModel.mostrarFeedback("Não foi possível abrir a rota.")
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(if (telefone != null) 0.38f else 1f)
                        .height(48.dp),
                ) {
                    Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Rota", maxLines = 1)
                }

                if (telefone != null) {
                    WhatsAppButton(
                        text = "Confirmar no WhatsApp",
                        onClick = {
                            viewModel.registrarCliqueAssincrono()
                            val motoDescricao = activeMoto?.let { "${it.marca} ${it.modelo} (${it.anoFabricacao})" }
                            val mensagem = buildWhatsAppOfertaMessage(
                                nomePeca = oferta.peca.nome,
                                nomeLoja = loja.nomeFantasia,
                                precoEfetivo = oferta.precoEfetivo,
                                motoDescricao = motoDescricao,
                            )
                            if (!ExternalIntents.openWhatsApp(context, telefone, mensagem)) {
                                viewModel.mostrarFeedback("Não foi possível abrir o WhatsApp.")
                            }
                        },
                        modifier = Modifier.weight(0.62f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfertaHeroSection(
    oferta: OfertaDetalheDto,
    activeMoto: GaragemItemDto?,
    compativelComMotoAtiva: Boolean,
) {
    val peca = oferta.peca
    val economia = (oferta.precoVenda - oferta.precoEfetivo).takeIf { oferta.promocaoAtiva && it > 0.01 }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Hero de imagem com badges sobrepostos
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(22.dp)),
        ) {
            RadarAsyncImage(
                rawUrl = peca.fotoPecaUrl,
                contentDescription = peca.nome,
                categoryHint = peca.categoria,
                modifier = Modifier.fillMaxSize(),
            )
            if (oferta.promocaoAtiva) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DiscountPercentBadge(
                        precoVenda = oferta.precoVenda,
                        precoEfetivo = oferta.precoEfetivo,
                    )
                    PromoBadge()
                }
            }
            if (compativelComMotoAtiva) {
                val label = activeMoto?.let { "Compatível com ${it.marca} ${it.modelo}" }
                    ?: "Compatível com sua moto"
                CompatibilidadeBadge(
                    label = label,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp),
                )
            }
        }

        // Card principal de título, preço, economia e disponibilidade
        RadarCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = peca.nome,
                    style = MaterialTheme.typography.headlineSmall,
                )

                val sku = peca.sku?.takeIf(String::isNotBlank)
                val ean = peca.codigoEan?.takeIf(String::isNotBlank)
                if (sku != null || ean != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (sku != null) MetadataPill("SKU $sku")
                        if (ean != null) MetadataPill("EAN $ean")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = formatCurrencyBrl(oferta.precoEfetivo),
                            fontSize = 28.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (oferta.promocaoAtiva && oferta.precoVenda > oferta.precoEfetivo) {
                            Text(
                                text = formatCurrencyBrl(oferta.precoVenda),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textDecoration = TextDecoration.LineThrough,
                            )
                        }
                    }

                    if (economia != null) {
                        val validade = formatIsoDateBr(oferta.dataFimPromocao)
                        Text(
                            text = buildString {
                                append("Economize ${formatCurrencyBrl(economia)}")
                                if (validade.isNotBlank()) append(" • válida até $validade")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }

                // Indicador semântico de estoque
                val quantidade = oferta.quantidadeEstoque
                val (dotColor, stockText) = when {
                    quantidade <= 0 -> MaterialTheme.colorScheme.error to "Sem estoque no momento"
                    quantidade <= 3 -> MaterialTheme.colorScheme.secondary to "Últimas $quantidade unidades disponíveis"
                    else -> MaterialTheme.colorScheme.tertiary to "$quantidade unidades disponíveis para retirada"
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = dotColor,
                            modifier = Modifier.size(8.dp),
                        ) {}
                        Text(
                            text = stockText,
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataPill(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun EspecificacoesCard(rows: List<Pair<String, String>>) {
    RadarCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Especificações técnicas", style = MaterialTheme.typography.titleMedium)
            rows.forEachIndexed { index, (chave, valor) ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (chave.isNotBlank()) {
                        Text(
                            text = chave,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.45f),
                        )
                        Text(
                            text = valor,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(0.55f),
                        )
                    } else {
                        Text(
                            text = valor,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MotosCompativeisCard(
    motos: List<ModeloMotoDto>,
    activeMoto: GaragemItemDto?,
) {
    RadarCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Motos compatíveis", style = MaterialTheme.typography.titleMedium)
            if (motos.isEmpty()) {
                Text(
                    text = "Nenhum modelo compatível informado pelo lojista.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    motos.forEach { moto ->
                        val isMatch = activeMoto != null &&
                            moto.id == activeMoto.modeloMotoId &&
                            (moto.anoInicio == null || activeMoto.anoFabricacao >= moto.anoInicio) &&
                            (moto.anoFim == null || activeMoto.anoFabricacao <= moto.anoFim)

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isMatch) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = if (isMatch) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary)
                            } else {
                                null
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = if (isMatch) Icons.Default.CheckCircle else Icons.Default.TwoWheeler,
                                    contentDescription = null,
                                    tint = if (isMatch) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = moto.nomeExibicao.ifBlank { "${moto.marca} ${moto.modelo}" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isMatch) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfertaLojaCard(
    oferta: OfertaDetalheDto,
    onOpenLoja: () -> Unit,
    onOpenRota: () -> Unit,
) {
    val loja = oferta.loja
    val context = LocalContext.current
    val distancia = remember(oferta.distanciaKm, loja.distanciaKm) {
        formatDistanceKm(oferta.distanciaKm ?: loja.distanciaKm)
    }

    RadarCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenLoja)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadarAsyncImage(
                    rawUrl = loja.fotoPerfilUrl,
                    contentDescription = loja.nomeFantasia,
                    placeholderIcon = Icons.Default.Storefront,
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("Vendido por", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = loja.nomeFantasia,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RatingBadge(media = loja.mediaAvaliacao, total = loja.totalAvaliacoes)
                        if (distancia != null) {
                            Text(
                                text = "• $distancia",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Ver loja",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (loja.enderecoCompleto.isNotBlank()) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = loja.enderecoCompleto,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (loja.latitude != 0.0 || loja.longitude != 0.0) {
                val ponto = remember(loja.latitude, loja.longitude, loja.nomeFantasia) {
                    GeoPoint(loja.latitude, loja.longitude, loja.nomeFantasia)
                }
                val pins = remember(loja.id, ponto) {
                    listOf(MapPin(loja.id, loja.nomeFantasia, loja.latitude, loja.longitude))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(164.dp)
                        .clickable {
                            onOpenRota()
                            ExternalIntents.openRoute(context, loja.latitude, loja.longitude, loja.nomeFantasia)
                        },
                ) {
                    OsmMapView(
                        center = ponto,
                        zoom = 15.0,
                        pins = pins,
                        selectedPinId = loja.id,
                        interactive = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        shadowElevation = 3.dp,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Directions,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Abrir no mapa",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parseEspecificacoesRows(texto: String): List<Pair<String, String>> {
    val objeto = try {
        NetworkModule.json.parseToJsonElement(texto) as? JsonObject
    } catch (_: SerializationException) {
        null
    } ?: return texto.lines().mapNotNull { line ->
        val clean = line.trim().takeIf(String::isNotBlank) ?: return@mapNotNull null
        "" to clean
    }

    val ptBr = Locale.forLanguageTag("pt-BR")
    return objeto.entries.map { (chave, valor) ->
        val rotulo = chave.replace('_', ' ').replaceFirstChar { it.titlecase(ptBr) }
        val conteudo = (valor as? JsonPrimitive)?.content ?: valor.toString()
        rotulo to conteudo
    }
}
