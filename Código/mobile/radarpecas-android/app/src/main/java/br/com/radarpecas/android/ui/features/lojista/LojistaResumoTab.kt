package br.com.radarpecas.android.ui.features.lojista

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.radarpecas.android.core.network.EstoqueItemDto
import br.com.radarpecas.android.core.network.OfertaMaisAcessadaDto
import br.com.radarpecas.android.core.util.formatCurrencyBrl
import br.com.radarpecas.android.ui.components.RadarCard
import br.com.radarpecas.android.ui.components.RatingBadge
import java.util.Locale

@Composable
fun LojistaResumoTab(
    state: LojistaUiState,
    onNavigateSecao: (LojistaSecao) -> Unit,
    onOpenEstoqueComFiltro: (FiltroStatusEstoque) -> Unit,
    onOpenNovoProduto: () -> Unit,
    onOpenConfigurarOferta: () -> Unit,
    onOpenLojaPublica: () -> Unit,
    onOpenOferta: (String) -> Unit,
    onEditarItem: (EstoqueItemDto) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dashboard = state.dashboard
    val loja = state.loja ?: return
    val totalProdutos = dashboard?.totalProdutosCadastrados ?: state.estoque.size
    val totalBaixo = dashboard?.totalItensEstoqueBaixo ?: state.estoque.count { it.estoqueBaixo }
    val totalOfertas = dashboard?.totalOfertasAtivas ?: state.ofertasAtivas.size
    val buscas24h = dashboard?.buscasRadar24h ?: 0
    val visualizacoes = dashboard?.totalVisualizacoesOfertas ?: state.estoque.sumOf { it.visualizacoes }
    val cliques = dashboard?.totalCliquesOfertas ?: state.estoque.sumOf { it.cliques }
    val mediaAvaliacao = dashboard?.mediaAvaliacaoLoja ?: loja.mediaAvaliacao
    val totalAvaliacoes = dashboard?.totalAvaliacoes ?: loja.totalAvaliacoes

    val itensCriticos = remember(dashboard, state.estoque) {
        dashboard?.itensEstoqueCritico?.takeIf { it.isNotEmpty() }
            ?: state.estoque.filter { it.estoqueBaixo }.take(5)
    }
    val maisAcessadas = dashboard?.ofertasMaisAcessadas.orEmpty()

    val ptBr = remember { Locale.forLanguageTag("pt-BR") }
    val ctrTexto = remember(visualizacoes, cliques) {
        val pct = if (visualizacoes > 0) (cliques * 100.0) / visualizacoes else 0.0
        String.format(ptBr, "%.1f%%", pct)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "kpis") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiCard(
                        title = "Produtos",
                        value = totalProdutos.toString(),
                        subtitle = "No inventário",
                        icon = Icons.Default.Inventory2,
                        accentColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        onClick = { onOpenEstoqueComFiltro(FiltroStatusEstoque.TODOS) },
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        title = "Estoque baixo",
                        value = totalBaixo.toString(),
                        subtitle = if (totalBaixo > 0) "Requer atenção" else "Tudo em dia",
                        icon = Icons.Default.WarningAmber,
                        accentColor = if (totalBaixo > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                        containerColor = if (totalBaixo > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                        onClick = { onOpenEstoqueComFiltro(FiltroStatusEstoque.ESTOQUE_BAIXO) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiCard(
                        title = "Ofertas ativas",
                        value = totalOfertas.toString(),
                        subtitle = "Em destaque",
                        icon = Icons.Default.LocalOffer,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        onClick = { onNavigateSecao(LojistaSecao.OFERTAS) },
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        title = "Buscas 24h",
                        value = buscas24h.toString(),
                        subtitle = "Radar regional",
                        icon = Icons.Default.Search,
                        accentColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        onClick = { onNavigateSecao(LojistaSecao.PROCURADOS) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item(key = "engajamento") {
            RadarCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Engajamento e reputação", style = MaterialTheme.typography.titleMedium)
                        RatingBadge(media = mediaAvaliacao, total = totalAvaliacoes)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MiniStatTile(
                            label = "Visualizações",
                            value = visualizacoes.toString(),
                            icon = Icons.Default.Visibility,
                            modifier = Modifier.weight(1f),
                        )
                        MiniStatTile(
                            label = "Cliques",
                            value = cliques.toString(),
                            icon = Icons.Default.TouchApp,
                            modifier = Modifier.weight(1f),
                        )
                        MiniStatTile(
                            label = "Taxa CTR",
                            value = ctrTexto,
                            icon = Icons.Default.CheckCircle,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item(key = "acoes-rapidas") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ações rápidas", style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilledTonalButton(
                            onClick = onOpenNovoProduto,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Novo produto")
                        }
                    }
                    item {
                        FilledTonalButton(
                            onClick = onOpenConfigurarOferta,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Criar oferta")
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { onNavigateSecao(LojistaSecao.PERFIL_LOJA) },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Perfil da loja")
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = onOpenLojaPublica,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ver vitrine")
                        }
                    }
                }
            }
        }

        item(key = "criticos-titulo") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Alertas de estoque crítico", style = MaterialTheme.typography.titleMedium)
                if (itensCriticos.isNotEmpty()) {
                    TextButton(onClick = { onOpenEstoqueComFiltro(FiltroStatusEstoque.ESTOQUE_BAIXO) }) {
                        Text("Ver todos")
                    }
                }
            }
        }

        if (itensCriticos.isEmpty()) {
            item(key = "criticos-vazio") {
                RadarCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Nenhum item em nível crítico no momento.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(itensCriticos, key = { "critico_${it.id}" }) { item ->
                RadarCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = item.nomePeca,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Atual: ${item.quantidadeEstoque} un. • Mínimo: ${item.alertaEstoqueMinimo} • ${formatCurrencyBrl(item.precoEfetivo)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = if (item.quantidadeEstoque == 0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        FilledTonalButton(
                            onClick = { onEditarItem(item) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text("Repor")
                        }
                    }
                }
            }
        }

        if (maisAcessadas.isNotEmpty()) {
            item(key = "acessadas-titulo") {
                Text("Ofertas mais acessadas", style = MaterialTheme.typography.titleMedium)
            }
            item(key = "acessadas-card") {
                RadarCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        maisAcessadas.forEachIndexed { index, oferta ->
                            OfertaMaisAcessadaRow(
                                oferta = oferta,
                                onClick = { onOpenOferta(oferta.estoqueId) },
                            )
                            if (index < maisAcessadas.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RadarCard(
        modifier = modifier,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = CircleShape,
                    color = containerColor,
                    modifier = Modifier.size(32.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MiniStatTile(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun OfertaMaisAcessadaRow(
    oferta: OfertaMaisAcessadaDto,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = oferta.nomePeca,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${oferta.visualizacoes} views • ${oferta.cliques} cliques",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = formatCurrencyBrl(oferta.preco),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
