package br.com.radarpecas.android.ui.features.explorar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.core.network.OfertaBuscaItemDto
import br.com.radarpecas.android.core.util.formatCurrencyBrl
import br.com.radarpecas.android.core.util.formatDistanceKm
import br.com.radarpecas.android.ui.components.ActiveMotoBanner
import br.com.radarpecas.android.ui.components.CompatibilidadeBadge
import br.com.radarpecas.android.ui.components.DiscountPercentBadge
import br.com.radarpecas.android.ui.components.EmptyState
import br.com.radarpecas.android.ui.components.ErrorState
import br.com.radarpecas.android.ui.components.OfferCardSkeleton
import br.com.radarpecas.android.ui.components.PromoBadge
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RadarCard
import br.com.radarpecas.android.ui.components.RadarTopHeader
import br.com.radarpecas.android.ui.components.RatingBadge
import kotlinx.coroutines.flow.first

private const val OFERTAS_ANTECEDENCIA = 3

private val ordenacoes = mapOf(
    "recomendados" to "Recomendados",
    "menor_preco" to "Menor preço",
    "maior_preco" to "Maior preço",
    "menor_distancia" to "Menor distância",
    "melhor_avaliacao" to "Melhor avaliação",
)

private val raios = listOf("Todos" to null, "10 km" to 10.0, "30 km" to 30.0, "50 km" to 50.0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExplorarScreen(
    viewModel: ExplorarViewModel,
    onOpenOferta: (String) -> Unit,
    onOpenGaragem: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var filtrosAbertos by rememberSaveable { mutableStateOf(false) }
    val abrirFiltros = { filtrosAbertos = true }
    val erro = state.errorMessage
    val podePaginar = state.hasNextPage && !state.isLoading && !state.isLoadingMore && erro == null
    val ultimasOfertas: List<Any> = state.ofertas.takeLast(OFERTAS_ANTECEDENCIA).map(::chaveOferta)

    val filtrosExtrasAtivos = remember(
        state.precoMaximoTexto,
        state.raioKm,
        state.ordenacao,
    ) {
        var count = 0
        if (state.precoMaximoTexto.isNotBlank()) count++
        if (state.raioKm != null) count++
        if (state.ordenacao != "recomendados") count++
        count
    }

    LaunchedEffect(listState, state.isLoading) {
        if (state.isLoading) listState.scrollToItem(0)
    }
    LaunchedEffect(listState, state.page, podePaginar, ultimasOfertas) {
        if (podePaginar && ultimasOfertas.isNotEmpty()) {
            snapshotFlow {
                listState.layoutInfo.visibleItemsInfo.any { it.key in ultimasOfertas }
            }.first { it }
            viewModel.carregarMais()
        }
    }

    PullToRefreshBox(
        isRefreshing = state.isLoading && state.ofertas.isNotEmpty(),
        onRefresh = viewModel::recarregar,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                RadarTopHeader(
                    title = "Explorar Produtos",
                    subtitle = if (state.locationLabel.isNotBlank()) {
                        "Ofertas próximas a ${state.locationLabel}"
                    } else {
                        "Encontre peças nas lojas da região"
                    },
                    trailing = {
                        Surface(
                            onClick = abrirFiltros,
                            shape = RoundedCornerShape(12.dp),
                            color = if (filtrosExtrasAtivos > 0) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                1.dp,
                                if (filtrosExtrasAtivos > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Filtros",
                                    tint = if (filtrosExtrasAtivos > 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                AnimatedVisibility(
                                    visible = filtrosExtrasAtivos > 0,
                                    enter = scaleIn() + fadeIn(),
                                    exit = scaleOut() + fadeOut(),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = filtrosExtrasAtivos.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                )
            }

            item(key = "busca") {
                ExplorarSearchPill(
                    termo = state.termo,
                    onTermoChange = viewModel::onTermoChange,
                )
            }

            item(key = "moto") {
                ActiveMotoBanner(
                    moto = state.activeMoto,
                    filtroAtivo = state.filtrarPorMotoAtiva,
                    onToggleFiltro = if (state.activeMoto != null) viewModel::onFiltroMotoClick else null,
                    onOpenGaragem = onOpenGaragem,
                )
            }

            item(key = "filtros") {
                val chipColors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = MaterialTheme.colorScheme.surface,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = state.apenasPromocoes,
                            onClick = viewModel::onPromocoesClick,
                            colors = chipColors,
                            leadingIcon = {
                                Icon(
                                    Icons.Default.LocalOffer,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("Promoções") },
                        )
                    }
                    items(state.categorias, key = { it }) { categoria ->
                        FilterChip(
                            selected = categoria == state.categoriaSelecionada,
                            onClick = { viewModel.onCategoriaClick(categoria) },
                            colors = chipColors,
                            label = { Text(categoria) },
                        )
                    }
                }
            }

            item(key = "resumo") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!state.isLoading && (erro == null || state.ofertas.isNotEmpty())) {
                        val total = state.totalCount
                        Text(
                            text = if (total == 1) "1 oferta encontrada" else "$total ofertas encontradas",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }

                    Surface(
                        onClick = abrirFiltros,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = ordenacoes[state.ordenacao] ?: "Recomendados",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }

            when {
                state.isLoading -> items(5, key = { "skeleton-$it" }) {
                    OfferCardSkeleton()
                }
                state.ofertas.isEmpty() && erro != null -> item(key = "erro") {
                    ErrorState(message = erro, onRetry = viewModel::recarregar)
                }
                state.ofertas.isEmpty() -> item(key = "sem-ofertas") {
                    EmptyState(
                        icon = Icons.Default.Search,
                        title = "Nenhuma oferta encontrada",
                        subtitle = "Tente outro termo ou ajuste os filtros para ver mais peças da região.",
                        actionLabel = "Limpar filtros",
                        onAction = viewModel::limparFiltros,
                    )
                }
                else -> items(state.ofertas, key = ::chaveOferta, contentType = { "oferta" }) { oferta ->
                    val mostrarCompatibilidade =
                        state.activeMoto != null && state.filtrarPorMotoAtiva && oferta.compativel
                    OfertaCard(
                        oferta = oferta,
                        mostrarCompatibilidade = mostrarCompatibilidade,
                        onClick = { onOpenOferta(oferta.estoqueId) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }

            if (state.hasNextPage && !state.isLoading && (state.ofertas.isNotEmpty() || erro == null)) {
                item(key = "paginacao") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (state.isLoadingMore) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        } else {
                            if (erro != null) {
                                Text(
                                    text = erro,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            OutlinedButton(
                                onClick = viewModel::carregarMais,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(if (erro == null) "Carregar mais ofertas" else "Tentar novamente")
                            }
                        }
                    }
                }
            }
        }
    }

    if (filtrosAbertos) {
        FiltrosOfertasSheet(state, viewModel, onDismiss = { filtrosAbertos = false })
    }
}

@Composable
private fun ExplorarSearchPill(
    termo: String,
    onTermoChange: (String) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().height(50.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (termo.isEmpty()) {
                    Text(
                        text = "Buscar pastilha, óleo, kit relação, vela...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = termo,
                    onValueChange = onTermoChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (termo.isNotEmpty()) {
                IconButton(
                    onClick = { onTermoChange("") },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Limpar busca",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

private fun chaveOferta(oferta: OfertaBuscaItemDto): String = "oferta-${oferta.estoqueId}"

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun FiltrosOfertasSheet(
    state: ExplorarUiState,
    viewModel: ExplorarViewModel,
    onDismiss: () -> Unit,
) {
    val precoInvalido = state.precoMaximoTexto.isNotBlank() && parsePrecoMaximo(state.precoMaximoTexto) == null
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Filtros e ordenação", style = MaterialTheme.typography.headlineSmall)
                TextButton(
                    onClick = {
                        viewModel.limparFiltros()
                        onDismiss()
                    },
                ) {
                    Text("Limpar tudo")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Ordenar por", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    ordenacoes.forEach { (valor, label) ->
                        FilterChip(
                            selected = state.ordenacao == valor,
                            onClick = { viewModel.onOrdenacaoSelected(valor) },
                            colors = chipColors,
                            label = { Text(label) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.precoMaximoTexto,
                onValueChange = viewModel::onPrecoMaximoChange,
                label = { Text("Preço máximo (R$)") },
                placeholder = { Text("Ex.: 150,00") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = precoInvalido,
                supportingText = if (precoInvalido) {
                    { Text("Informe um valor entre R$ 0 e R$ 9.999.999.") }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Raio de distância", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    raios.forEach { (label, raio) ->
                        FilterChip(
                            selected = state.raioKm == raio,
                            onClick = { viewModel.onRaioSelected(raio) },
                            colors = chipColors,
                            label = { Text(label) },
                        )
                    }
                }
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Text("Ver ofertas")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfertaCard(
    oferta: OfertaBuscaItemDto,
    mostrarCompatibilidade: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val distancia = remember(oferta.distanciaKm) { formatDistanceKm(oferta.distanciaKm) }
    RadarCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(modifier = Modifier.size(94.dp)) {
                    RadarAsyncImage(
                        rawUrl = oferta.fotoPecaUrl,
                        contentDescription = oferta.nomePeca,
                        categoryHint = oferta.categoria,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp)),
                    )
                    if (oferta.promocaoAtiva) {
                        DiscountPercentBadge(
                            precoVenda = oferta.precoVenda,
                            precoEfetivo = oferta.precoEfetivo,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(5.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (oferta.categoria.isNotBlank()) {
                        Text(
                            text = oferta.categoria,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = oferta.nomePeca,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = formatCurrencyBrl(oferta.precoEfetivo),
                            fontSize = 19.sp,
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        if (oferta.promocaoAtiva && oferta.precoVenda > oferta.precoEfetivo) {
                            Text(
                                text = formatCurrencyBrl(oferta.precoVenda),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textDecoration = TextDecoration.LineThrough,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = oferta.nomeLoja,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        RatingBadge(media = oferta.mediaAvaliacaoLoja, total = oferta.totalAvaliacoesLoja)
                    }
                }
            }

            if (distancia != null || oferta.promocaoAtiva || mostrarCompatibilidade) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (distancia != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = distancia,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (oferta.promocaoAtiva) PromoBadge()
                    if (mostrarCompatibilidade) CompatibilidadeBadge()
                }
            }
        }
    }
}
