package br.com.radarpecas.android.ui.features.explorar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.core.network.OfertaBuscaItemDto
import br.com.radarpecas.android.core.util.formatCurrencyBrl
import br.com.radarpecas.android.core.util.formatDistanceKm
import br.com.radarpecas.android.ui.components.ActiveMotoBanner
import br.com.radarpecas.android.ui.components.CompatibilidadeBadge
import br.com.radarpecas.android.ui.components.EmptyState
import br.com.radarpecas.android.ui.components.ErrorState
import br.com.radarpecas.android.ui.components.LoadingState
import br.com.radarpecas.android.ui.components.PromoBadge
import br.com.radarpecas.android.ui.components.RadarAsyncImage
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

@OptIn(ExperimentalLayoutApi::class)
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

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "busca") {
            OutlinedTextField(
                value = state.termo,
                onValueChange = viewModel::onTermoChange,
                label = { Text("Buscar peças") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.termo.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onTermoChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Limpar busca")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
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
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.apenasPromocoes,
                        onClick = viewModel::onPromocoesClick,
                        label = { Text("Promoções") },
                    )
                }
                item {
                    FilterChip(
                        selected = state.precoMaximoTexto.isNotBlank() || state.raioKm != null,
                        onClick = abrirFiltros,
                        label = { Text("Filtros") },
                        leadingIcon = {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                    )
                }
                items(state.categorias, key = { it }) { categoria ->
                    FilterChip(
                        selected = categoria == state.categoriaSelecionada,
                        onClick = { viewModel.onCategoriaClick(categoria) },
                        label = { Text(categoria) },
                    )
                }
            }
        }
        item(key = "resumo") {
            Column {
                Text(
                    text = state.locationLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!state.isLoading && (erro == null || state.ofertas.isNotEmpty())) {
                        val total = state.totalCount
                        Text(
                            text = if (total == 1) "1 oferta encontrada" else "$total ofertas encontradas",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                    }
                    AssistChip(
                        onClick = abrirFiltros,
                        label = { Text(ordenacoes.getValue(state.ordenacao)) },
                    )
                }
            }
        }
        when {
            state.isLoading -> item(key = "carregando") { LoadingState(message = "Buscando ofertas…") }
            state.ofertas.isEmpty() && erro != null -> item(key = "erro") {
                ErrorState(message = erro, onRetry = viewModel::recarregar)
            }
            state.ofertas.isEmpty() -> item(key = "sem-ofertas") {
                EmptyState(
                    icon = Icons.Default.Search,
                    title = "Nenhuma oferta encontrada",
                    subtitle = "Tente outro termo ou ajuste os filtros.",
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
                )
            }
        }
        if (state.hasNextPage && !state.isLoading && (state.ofertas.isNotEmpty() || erro == null)) {
            item(key = "paginacao") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (state.isLoadingMore) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    } else {
                        if (erro != null) {
                            Text(erro, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        OutlinedButton(onClick = viewModel::carregarMais) {
                            Text(if (erro == null) "Carregar mais" else "Tentar novamente")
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

private fun chaveOferta(oferta: OfertaBuscaItemDto): String = "oferta-${oferta.estoqueId}"

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun FiltrosOfertasSheet(
    state: ExplorarUiState,
    viewModel: ExplorarViewModel,
    onDismiss: () -> Unit,
) {
    val precoInvalido = state.precoMaximoTexto.isNotBlank() && parsePrecoMaximo(state.precoMaximoTexto) == null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Filtros", style = MaterialTheme.typography.headlineSmall)
            Column {
                Text("Ordenação", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ordenacoes.forEach { (valor, label) ->
                        FilterChip(
                            selected = state.ordenacao == valor,
                            onClick = { viewModel.onOrdenacaoSelected(valor) },
                            label = { Text(label) },
                        )
                    }
                }
            }
            OutlinedTextField(
                value = state.precoMaximoTexto,
                onValueChange = viewModel::onPrecoMaximoChange,
                label = { Text("Preço máximo (R$)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = precoInvalido,
                supportingText = if (precoInvalido) {
                    { Text("Informe um valor entre R$ 0 e R$ 9.999.999.") }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Column {
                Text("Raio de busca", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    raios.forEach { (label, raio) ->
                        FilterChip(
                            selected = state.raioKm == raio,
                            onClick = { viewModel.onRaioSelected(raio) },
                            label = { Text(label) },
                        )
                    }
                }
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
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
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RadarAsyncImage(
                    rawUrl = oferta.fotoPecaUrl,
                    contentDescription = null,
                    modifier = Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = oferta.nomePeca,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (oferta.categoria.isNotBlank()) {
                        Text(
                            oferta.categoria,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = oferta.nomeLoja,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RatingBadge(media = oferta.mediaAvaliacaoLoja, total = oferta.totalAvaliacoesLoja)
                        formatDistanceKm(oferta.distanciaKm)?.let { distancia ->
                            Text(
                                text = distancia,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically),
                            )
                        }
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = formatCurrencyBrl(oferta.precoEfetivo),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                if (oferta.promocaoAtiva) {
                    Text(
                        text = formatCurrencyBrl(oferta.precoVenda),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textDecoration = TextDecoration.LineThrough,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }
            if (oferta.promocaoAtiva || mostrarCompatibilidade) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (oferta.promocaoAtiva) PromoBadge()
                    if (mostrarCompatibilidade) CompatibilidadeBadge()
                }
            }
        }
    }
}
