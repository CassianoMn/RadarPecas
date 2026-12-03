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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import br.com.radarpecas.android.core.util.formatIsoDateBr
import br.com.radarpecas.android.core.util.isOfertaExpirandoEmBreve
import br.com.radarpecas.android.core.util.isPromocaoExpirada
import br.com.radarpecas.android.ui.components.DiscountPercentBadge
import br.com.radarpecas.android.ui.components.EmptyState
import br.com.radarpecas.android.ui.components.PromoBadge
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RadarCard

@Composable
fun LojistaOfertasTab(
    state: LojistaUiState,
    onBuscaChange: (String) -> Unit,
    onFiltroChange: (FiltroOfertas) -> Unit,
    onEditarOferta: (EstoqueItemDto) -> Unit,
    onConfirmarEncerrar: (EstoqueItemDto) -> Unit,
    onCriarOferta: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ofertas = state.ofertasAtivas
    val totalOfertas = state.estoque.count { it.emPromocao || it.promocaoAtiva }
    val totalCliquesOfertas = state.estoque
        .filter { it.emPromocao || it.promocaoAtiva }
        .sumOf { it.cliques }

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
        item(key = "resumo") {
            RadarCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    OfertaResumoCol("Ofertas ativas", totalOfertas.toString(), Modifier.weight(1f))
                    OfertaResumoCol("Expirando (≤3d)", state.ofertasExpirandoCount.toString(), Modifier.weight(1f))
                    OfertaResumoCol("Cliques", totalCliquesOfertas.toString(), Modifier.weight(1f))
                }
            }
        }

        item(key = "busca") {
            LojistaSearchField(
                value = state.buscaOfertas,
                onValueChange = onBuscaChange,
                placeholder = "Buscar oferta por peça ou categoria...",
            )
        }

        item(key = "filtros") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FiltroOfertas.entries, key = { it.name }) { filtro ->
                    FilterChip(
                        selected = state.filtroOfertas == filtro,
                        onClick = { onFiltroChange(filtro) },
                        colors = chipColors,
                        label = { Text(filtro.label) },
                    )
                }
            }
        }

        if (ofertas.isEmpty()) {
            item(key = "vazio") {
                val temFiltro = state.buscaOfertas.isNotBlank() || state.filtroOfertas != FiltroOfertas.TODAS
                EmptyState(
                    icon = Icons.Default.LocalOffer,
                    title = if (temFiltro) "Nenhuma oferta encontrada" else "Nenhuma promoção ativa",
                    subtitle = if (temFiltro) {
                        "Ajuste a busca ou selecione outra aba de ofertas."
                    } else {
                        "Crie uma promoção para destacar suas peças no mapa e na busca."
                    },
                    actionLabel = if (temFiltro) "Limpar filtros" else "Criar primeira oferta",
                    onAction = if (temFiltro) {
                        {
                            onBuscaChange("")
                            onFiltroChange(FiltroOfertas.TODAS)
                        }
                    } else {
                        onCriarOferta
                    },
                )
            }
        } else {
            items(ofertas, key = { "oferta_${it.id}" }) { oferta ->
                OfertaLojistaCard(
                    item = oferta,
                    disabled = state.isMutating,
                    onEditar = { onEditarOferta(oferta) },
                    onEncerrar = { onConfirmarEncerrar(oferta) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun OfertaResumoCol(label: String, value: String, modifier: Modifier = Modifier) {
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
private fun OfertaLojistaCard(
    item: EstoqueItemDto,
    disabled: Boolean,
    onEditar: () -> Unit,
    onEncerrar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val precoPromo = item.precoPromocional ?: item.precoEfetivo
    val expirando = isOfertaExpirandoEmBreve(item.dataFimPromocao)
    val inicioBr = formatIsoDateBr(item.dataInicioPromocao)
    val fimBr = formatIsoDateBr(item.dataFimPromocao)
    val vigencia = when {
        inicioBr.isNotEmpty() && fimBr.isNotEmpty() -> "$inicioBr até $fimBr"
        fimBr.isNotEmpty() -> "Válida até $fimBr"
        inicioBr.isNotEmpty() -> "Desde $inicioBr"
        else -> "Sem prazo definido"
    }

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
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DiscountPercentBadge(item.precoVenda, precoPromo)
                        if (expirando) {
                            PromoBadge(text = "Expira em breve")
                        } else if (!item.promocaoAtiva) {
                            LojistaStatusPill(
                                text = if (isPromocaoExpirada(item.dataFimPromocao)) "Expirada" else "Agendada",
                                containerColor = colors.surfaceVariant,
                                contentColor = colors.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        text = item.nomePeca,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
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
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = vigencia,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.onSurfaceVariant,
                    )
                }
                Text(
                    text = "${item.visualizacoes} views • ${item.cliques} cliques",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onEditar,
                    enabled = !disabled,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Editar oferta")
                }
                TextButton(
                    onClick = onEncerrar,
                    enabled = !disabled,
                ) {
                    Text("Encerrar", color = colors.error)
                }
            }
        }
    }
}
