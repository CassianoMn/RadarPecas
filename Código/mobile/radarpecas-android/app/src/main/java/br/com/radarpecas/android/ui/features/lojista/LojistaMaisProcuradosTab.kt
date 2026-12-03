package br.com.radarpecas.android.ui.features.lojista

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.radarpecas.android.core.network.EstoqueItemDto
import br.com.radarpecas.android.core.network.ItemMaisProcuradoRegiaoDto
import br.com.radarpecas.android.core.util.formatCurrencyBrl
import br.com.radarpecas.android.ui.components.EmptyState
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RadarCard
import kotlin.math.roundToInt

@Composable
fun LojistaMaisProcuradosTab(
    state: LojistaUiState,
    onBuscaChange: (String) -> Unit,
    onFiltroChange: (FiltroProcurados) -> Unit,
    onAdicionarAoEstoque: (pecaId: Int) -> Unit,
    onAjustarEstoque: (EstoqueItemDto) -> Unit,
    modifier: Modifier = Modifier,
) {
    val todosProcurados = state.dashboard?.maisProcuradosRegiao.orEmpty()
    val filtrados = state.procuradosFiltrados

    val totalInteracoes = remember(todosProcurados) { todosProcurados.sumOf { it.totalBuscas7d } }
    val semEstoqueCount = remember(todosProcurados) { todosProcurados.count { it.quantidadeEstoqueLoja == 0 } }
    val crescimentoMedio = remember(todosProcurados) {
        if (todosProcurados.isEmpty()) 0 else todosProcurados.map { it.crescimentoPercentual }.average().roundToInt()
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        containerColor = MaterialTheme.colorScheme.surface,
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "insights") {
            RadarCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    InsightCol("Buscas (7d)", totalInteracoes.toString(), Modifier.weight(1f))
                    InsightCol("Sem estoque", semEstoqueCount.toString(), Modifier.weight(1f))
                    InsightCol("Cresc. médio", "+$crescimentoMedio%", Modifier.weight(1f))
                }
            }
        }

        item(key = "busca") {
            LojistaSearchField(
                value = state.buscaProcurados,
                onValueChange = onBuscaChange,
                placeholder = "Buscar peça ou moto compatível...",
            )
        }

        item(key = "filtros") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FiltroProcurados.entries, key = { it.name }) { filtro ->
                    FilterChip(
                        selected = state.filtroProcurados == filtro,
                        onClick = { onFiltroChange(filtro) },
                        colors = chipColors,
                        label = { Text(filtro.label) },
                    )
                }
            }
        }

        if (filtrados.isEmpty()) {
            item(key = "vazio") {
                val temFiltro = state.buscaProcurados.isNotBlank() || state.filtroProcurados != FiltroProcurados.TODOS
                EmptyState(
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    title = if (temFiltro) "Nenhum item para este filtro" else "Sem dados de demanda ainda",
                    subtitle = if (temFiltro) {
                        "Limpe a busca ou altere o filtro para ver os itens mais procurados."
                    } else {
                        "Assim que motociclistas buscarem peças na região, o ranking aparecerá aqui."
                    },
                    actionLabel = if (temFiltro) "Limpar filtros" else null,
                    onAction = if (temFiltro) {
                        {
                            onBuscaChange("")
                            onFiltroChange(FiltroProcurados.TODOS)
                        }
                    } else {
                        null
                    },
                )
            }
        } else {
            itemsIndexed(filtrados, key = { _, item -> "procurado_${item.pecaId}" }) { idx, item ->
                val estoqueLocal = item.estoqueIdLoja?.let { id -> state.estoque.firstOrNull { it.id == id } }
                MaisProcuradoCard(
                    rank = idx + 1,
                    item = item,
                    estoqueLocal = estoqueLocal,
                    disabled = state.isMutating,
                    onAdicionar = { onAdicionarAoEstoque(item.pecaId) },
                    onAjustar = { if (estoqueLocal != null) onAjustarEstoque(estoqueLocal) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun InsightCol(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MaisProcuradoCard(
    rank: Int,
    item: ItemMaisProcuradoRegiaoDto,
    estoqueLocal: EstoqueItemDto?,
    disabled: Boolean,
    onAdicionar: () -> Unit,
    onAjustar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val jaCadastrado = item.estoqueIdLoja != null && estoqueLocal != null

    RadarCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                ) {
                    Text(
                        text = "#$rank",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Text(
                    text = item.categoria,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (item.crescimentoPercentual > 0) {
                    LojistaStatusPill(
                        text = "+${item.crescimentoPercentual}%",
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        containerColor = colors.tertiaryContainer,
                        contentColor = colors.onTertiaryContainer,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!item.fotoPecaUrl.isNullOrBlank()) {
                    RadarAsyncImage(
                        rawUrl = item.fotoPecaUrl,
                        contentDescription = item.nomePeca,
                        placeholderIcon = Icons.Default.Build,
                        categoryHint = item.categoria,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = item.nomePeca,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Text(
                        text = "Compatível: ${item.compatibilidadeResumo}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${item.totalBuscas7d} buscas na região",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = colors.onSurfaceVariant,
                )
                val statusLojaTexto = when {
                    jaCadastrado && item.quantidadeEstoqueLoja > 0 ->
                        "Em estoque (${item.quantidadeEstoqueLoja} un.)"
                    jaCadastrado -> "Zerado (0 un.)"
                    else -> "Sem estoque na loja"
                }
                val (bg, fg) = when {
                    jaCadastrado && item.quantidadeEstoqueLoja > 0 ->
                        colors.tertiaryContainer to colors.onTertiaryContainer
                    else -> colors.errorContainer to colors.onErrorContainer
                }
                LojistaStatusPill(
                    text = statusLojaTexto,
                    containerColor = bg,
                    contentColor = fg,
                )
            }

            if (jaCadastrado && item.precoVendaLoja != null) {
                Text(
                    text = "Seu preço atual: ${formatCurrencyBrl(item.precoVendaLoja)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                )
            }

            if (jaCadastrado) {
                OutlinedButton(
                    onClick = onAjustar,
                    enabled = !disabled,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ajustar estoque e preço")
                }
            } else {
                FilledTonalButton(
                    onClick = onAdicionar,
                    enabled = !disabled,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Adicionar ao estoque")
                }
            }
        }
    }
}
