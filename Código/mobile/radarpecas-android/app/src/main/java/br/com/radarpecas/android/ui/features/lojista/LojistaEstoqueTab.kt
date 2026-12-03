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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.radarpecas.android.core.network.EstoqueItemDto
import br.com.radarpecas.android.core.util.formatCurrencyBrl
import br.com.radarpecas.android.core.util.isPromocaoExpirada
import br.com.radarpecas.android.ui.components.DiscountPercentBadge
import br.com.radarpecas.android.ui.components.EmptyState
import br.com.radarpecas.android.ui.components.PromoBadge
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RadarCard

@Composable
fun LojistaEstoqueTab(
    state: LojistaUiState,
    onBuscaChange: (String) -> Unit,
    onStatusChange: (FiltroStatusEstoque) -> Unit,
    onCategoriaChange: (String?) -> Unit,
    onEditarItem: (EstoqueItemDto) -> Unit,
    onConfigurarOferta: (EstoqueItemDto) -> Unit,
    onConfirmarRemover: (EstoqueItemDto) -> Unit,
    onOpenNovoProduto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        containerColor = MaterialTheme.colorScheme.surface,
    )
    val itens = state.estoqueFiltrado

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "busca") {
            LojistaSearchField(
                value = state.buscaEstoque,
                onValueChange = onBuscaChange,
                placeholder = "Buscar por nome, SKU, EAN ou moto...",
            )
        }

        item(key = "status-chips") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FiltroStatusEstoque.entries, key = { it.name }) { filtro ->
                    FilterChip(
                        selected = state.filtroStatusEstoque == filtro,
                        onClick = { onStatusChange(filtro) },
                        colors = chipColors,
                        label = { Text(filtro.label) },
                    )
                }
            }
        }

        if (state.categoriasDisponiveis.isNotEmpty()) {
            item(key = "categoria-chips") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "cat-todas") {
                        FilterChip(
                            selected = state.filtroCategoriaEstoque == null,
                            onClick = { onCategoriaChange(null) },
                            colors = chipColors,
                            label = { Text("Todas categorias") },
                        )
                    }
                    items(state.categoriasDisponiveis, key = { it }) { cat ->
                        FilterChip(
                            selected = state.filtroCategoriaEstoque.equals(cat, ignoreCase = true),
                            onClick = { onCategoriaChange(cat) },
                            colors = chipColors,
                            label = { Text(cat) },
                        )
                    }
                }
            }
        }

        if (itens.isEmpty()) {
            item(key = "vazio") {
                val temFiltro = state.buscaEstoque.isNotBlank() ||
                    state.filtroCategoriaEstoque != null ||
                    state.filtroStatusEstoque != FiltroStatusEstoque.TODOS
                EmptyState(
                    icon = Icons.Default.Inventory2,
                    title = if (temFiltro) "Nenhum item encontrado" else "Seu estoque está vazio",
                    subtitle = if (temFiltro) {
                        "Tente ajustar a busca ou limpar os filtros selecionados."
                    } else {
                        "Cadastre produtos no seu estoque para aparecer no Radar dos motociclistas."
                    },
                    actionLabel = if (temFiltro) "Limpar filtros" else "Cadastrar produto",
                    onAction = if (temFiltro) {
                        {
                            onBuscaChange("")
                            onCategoriaChange(null)
                            onStatusChange(FiltroStatusEstoque.TODOS)
                        }
                    } else {
                        onOpenNovoProduto
                    },
                )
            }
        } else {
            items(itens, key = { it.id }) { item ->
                EstoqueItemLojistaCard(
                    item = item,
                    disabled = state.isMutating,
                    onAjustar = { onEditarItem(item) },
                    onOferta = { onConfigurarOferta(item) },
                    onRemover = { onConfirmarRemover(item) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun EstoqueItemLojistaCard(
    item: EstoqueItemDto,
    disabled: Boolean,
    onAjustar: () -> Unit,
    onOferta: () -> Unit,
    onRemover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val estoqueLabel = when {
        item.quantidadeEstoque == 0 -> "Esgotado (0)"
        item.estoqueBaixo -> "Baixo (${item.quantidadeEstoque}/${item.alertaEstoqueMinimo})"
        else -> "${item.quantidadeEstoque} un."
    }
    val (estoqueBg, estoqueFg) = when {
        item.quantidadeEstoque == 0 -> colors.errorContainer to colors.onErrorContainer
        item.estoqueBaixo -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.tertiaryContainer to colors.onTertiaryContainer
    }
    val emPromo = (item.emPromocao || item.promocaoAtiva) && item.precoPromocional != null

    RadarCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                RadarAsyncImage(
                    rawUrl = item.fotoPecaUrl,
                    contentDescription = item.nomePeca,
                    placeholderIcon = Icons.Default.Build,
                    categoryHint = item.categoriaPeca,
                    modifier = Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.categoriaPeca,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        LojistaStatusPill(
                            text = estoqueLabel,
                            containerColor = estoqueBg,
                            contentColor = estoqueFg,
                        )
                    }
                    Text(
                        text = item.nomePeca,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val detalhes = listOfNotNull(
                        item.sku?.takeIf(String::isNotBlank)?.let { "SKU: $it" },
                        item.codigoEan?.takeIf(String::isNotBlank)?.let { "EAN: $it" },
                    ).joinToString(" • ")
                    if (detalhes.isNotEmpty()) {
                        Text(
                            text = detalhes,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    item.descricaoCompatibilidade?.takeIf(String::isNotBlank)?.let { comp ->
                        Text(
                            text = comp,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (emPromo) {
                        val precoPromo = item.precoPromocional!!
                        Text(
                            text = formatCurrencyBrl(precoPromo),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = colors.primary,
                        )
                        Text(
                            text = formatCurrencyBrl(item.precoVenda),
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDecoration = TextDecoration.LineThrough,
                                fontFeatureSettings = "tnum",
                            ),
                            color = colors.onSurfaceVariant,
                        )
                        DiscountPercentBadge(item.precoVenda, precoPromo)
                    } else {
                        Text(
                            text = formatCurrencyBrl(item.precoVenda),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                        )
                    }
                }
                Text(
                    text = "${item.visualizacoes} views • ${item.cliques} cliques",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.onSurfaceVariant,
                )
            }

            if (emPromo && !item.promocaoAtiva) {
                PromoBadge(
                    text = if (isPromocaoExpirada(item.dataFimPromocao)) "Promoção expirada" else "Promoção agendada",
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onAjustar,
                    enabled = !disabled,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Ajustar", maxLines = 1)
                }
                TextButton(
                    onClick = onOferta,
                    enabled = !disabled,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Default.LocalOffer, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Oferta", maxLines = 1)
                }
                IconButton(onClick = onRemover, enabled = !disabled) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Remover ${item.nomePeca}",
                        tint = colors.error,
                    )
                }
            }
        }
    }
}
