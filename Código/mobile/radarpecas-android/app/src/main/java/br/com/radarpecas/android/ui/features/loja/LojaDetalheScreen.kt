package br.com.radarpecas.android.ui.features.loja

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.core.intent.ExternalIntents
import br.com.radarpecas.android.core.location.GeoPoint
import br.com.radarpecas.android.core.network.AvaliacaoDto
import br.com.radarpecas.android.core.network.EstoqueItemDto
import br.com.radarpecas.android.core.network.LojaDto
import br.com.radarpecas.android.core.util.formatCurrencyBrl
import br.com.radarpecas.android.core.util.formatDistanceKm
import br.com.radarpecas.android.core.util.formatIsoDateBr
import br.com.radarpecas.android.core.util.parseHorariosFuncionamento
import br.com.radarpecas.android.ui.components.AvaliacaoDialog
import br.com.radarpecas.android.ui.components.EmptyState
import br.com.radarpecas.android.ui.components.ErrorState
import br.com.radarpecas.android.ui.components.LoadingState
import br.com.radarpecas.android.ui.components.MapPin
import br.com.radarpecas.android.ui.components.OsmMapView
import br.com.radarpecas.android.ui.components.PromoBadge
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RatingBadge
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LojaDetalheScreen(
    viewModel: LojaDetalheViewModel,
    onBack: () -> Unit,
    onOpenOferta: (String) -> Unit,
    onOpenLogin: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.feedbackMensagem) {
        val msg = state.feedbackMensagem ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumirFeedback()
    }

    val noInsets = WindowInsets(0, 0, 0, 0)
    Scaffold(
        contentWindowInsets = noInsets,
        topBar = {
            TopAppBar(
                windowInsets = noInsets,
                title = {
                    Text(
                        text = state.loja?.nomeFantasia ?: "Detalhes da loja",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when {
            state.isLoadingLoja && state.loja == null -> {
                LoadingState(
                    message = "Carregando informações da loja...",
                    modifier = Modifier.padding(innerPadding).fillMaxSize(),
                )
            }
            state.errorMessage != null && state.loja == null -> {
                ErrorState(
                    message = state.errorMessage.orEmpty(),
                    onRetry = viewModel::carregarTudo,
                    modifier = Modifier.padding(innerPadding).fillMaxSize(),
                )
            }
            state.loja != null -> {
                val loja = state.loja!!
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        LojaHeaderSection(
                            loja = loja,
                            onWhatsApp = {
                                val phone = loja.telefoneContato ?: return@LojaHeaderSection
                                ExternalIntents.openWhatsApp(
                                    context = context,
                                    phone = phone,
                                    message = "Olá! Vi a loja ${loja.nomeFantasia} no RadarPeças e gostaria de consultar peças em estoque.",
                                )
                            },
                            onRota = {
                                ExternalIntents.openRoute(
                                    context = context,
                                    latitude = loja.latitude,
                                    longitude = loja.longitude,
                                    label = loja.nomeFantasia,
                                )
                            },
                        )
                    }

                    item {
                        PrimaryTabRow(selectedTabIndex = selectedTab) {
                            Tab(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                text = { Text("Estoque (${state.totalEstoque})") },
                            )
                            Tab(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                text = {
                                    val count = state.avaliacoesResumo?.totalAvaliacoes ?: loja.totalAvaliacoes
                                    Text("Avaliações ($count)")
                                },
                            )
                        }
                    }

                    if (selectedTab == 0) {
                        item {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = state.buscaEstoque,
                                    onValueChange = viewModel::onBuscaEstoqueChange,
                                    placeholder = { Text("Buscar peça no estoque desta loja") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                FilterChip(
                                    selected = state.apenasPromocao,
                                    onClick = viewModel::onToggleApenasPromocao,
                                    label = { Text("Somente em promoção") },
                                )
                            }
                        }

                        if (state.isLoadingEstoque) {
                            item { LoadingState("Carregando peças em estoque...") }
                        } else if (state.estoque.isEmpty()) {
                            item {
                                EmptyState(
                                    icon = Icons.Default.Inventory2,
                                    title = "Nenhuma peça encontrada",
                                    subtitle = "Tente limpar os filtros para ver todo o estoque da loja.",
                                )
                            }
                        } else {
                            items(state.estoque, key = { it.id }) { item ->
                                EstoqueLojaCard(
                                    item = item,
                                    onClick = { onOpenOferta(item.id) },
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }

                            if (state.hasNextEstoquePage) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = { viewModel.carregarEstoque(reset = false) },
                                            enabled = !state.isLoadingMaisEstoque,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            if (state.isLoadingMaisEstoque) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                )
                                                Spacer(Modifier.width(8.dp))
                                            }
                                            Text("Carregar mais peças")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            AvaliacoesResumoCard(
                                state = state,
                                onAvaliarClick = {
                                    if (state.isAuthenticated) {
                                        viewModel.abrirDialogAvaliacao()
                                    } else {
                                        onOpenLogin()
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }

                        val avaliacoes = state.avaliacoesResumo?.avaliacoes.orEmpty()
                        if (state.isLoadingAvaliacoes && avaliacoes.isEmpty()) {
                            item { LoadingState("Carregando avaliações...") }
                        } else if (avaliacoes.isEmpty()) {
                            item {
                                EmptyState(
                                    icon = Icons.Default.RateReview,
                                    title = "Ainda sem avaliações",
                                    subtitle = "Seja o primeiro motociclista a avaliar esta loja!",
                                )
                            }
                        } else {
                            items(avaliacoes, key = { it.id }) { av ->
                                AvaliacaoItemCard(
                                    avaliacao = av,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }
                        }
                    }
                }

                if (state.avaliacaoDialogAberto) {
                    AvaliacaoDialog(
                        lojaNome = loja.nomeFantasia,
                        isSubmitting = state.enviandoAvaliacao,
                        errorMessage = state.erroAvaliacao,
                        onDismiss = viewModel::fecharDialogAvaliacao,
                        onSubmit = viewModel::enviarAvaliacao,
                    )
                }
            }
        }
    }
}

@Composable
private fun LojaHeaderSection(
    loja: LojaDto,
    onWhatsApp: () -> Unit,
    onRota: () -> Unit,
) {
    val distancia = remember(loja.distanciaKm) { formatDistanceKm(loja.distanciaKm) }
    val horarios = remember(loja.horariosFuncionamento) {
        parseHorariosFuncionamento(loja.horariosFuncionamento)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadarAsyncImage(
                rawUrl = loja.fotoPerfilUrl,
                contentDescription = loja.nomeFantasia,
                placeholderIcon = Icons.Default.Storefront,
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = loja.nomeFantasia, style = MaterialTheme.typography.titleLarge)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RatingBadge(media = loja.mediaAvaliacao, total = loja.totalAvaliacoes)
                    if (distancia != null) {
                        Text(
                            text = "• $distancia",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                if (!loja.telefoneContato.isNullOrBlank()) {
                    Text(
                        text = loja.telefoneContato,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = loja.enderecoCompleto,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (ExternalIntents.hasPhoneNumber(loja.telefoneContato)) {
                Button(onClick = onWhatsApp, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp")
                }
            }
            OutlinedButton(onClick = onRota, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Traçar rota")
            }
        }

        if (loja.latitude != 0.0 || loja.longitude != 0.0) {
            val lojaPoint = remember(loja.latitude, loja.longitude, loja.nomeFantasia) {
                GeoPoint(loja.latitude, loja.longitude, loja.nomeFantasia)
            }
            val pins = remember(loja.id, loja.latitude, loja.longitude, loja.nomeFantasia) {
                listOf(MapPin(loja.id, loja.nomeFantasia, loja.latitude, loja.longitude))
            }
            OsmMapView(
                center = lojaPoint,
                zoom = 14.5,
                pins = pins,
                selectedPinId = loja.id,
                interactive = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
        }

        if (horarios.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Horário de funcionamento",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    horarios.forEach { (dia, hora) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (dia.isNotBlank()) {
                                Text(text = dia, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            }
                            Text(
                                text = hora,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EstoqueLojaCard(
    item: EstoqueItemDto,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadarAsyncImage(
                rawUrl = item.fotoPecaUrl,
                contentDescription = item.nomePeca,
                placeholderIcon = Icons.Default.Build,
                modifier = Modifier
                    .size(66.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = item.nomePeca,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.categoriaPeca,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = formatCurrencyBrl(item.precoEfetivo),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    if (item.promocaoAtiva && item.precoVenda > item.precoEfetivo) {
                        Text(
                            text = formatCurrencyBrl(item.precoVenda),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textDecoration = TextDecoration.LineThrough,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (item.promocaoAtiva) PromoBadge()
                    Text(
                        text = if (item.quantidadeEstoque > 0) "${item.quantidadeEstoque} un." else "Sob consulta",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AvaliacoesResumoCard(
    state: LojaDetalheUiState,
    onAvaliarClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resumo = state.avaliacoesResumo
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    RatingBadge(
                        media = resumo?.mediaNotas ?: state.loja?.mediaAvaliacao ?: 5.0,
                        total = resumo?.totalAvaliacoes ?: state.loja?.totalAvaliacoes ?: 0,
                    )
                    if (resumo != null && resumo.totalAvaliacoes > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.ThumbUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${resumo.percentualRecomendacao.roundToInt()}% recomendam",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Button(onClick = onAvaliarClick) {
                    Text(if (state.isAuthenticated) "Avaliar loja" else "Entrar para avaliar")
                }
            }
        }
    }
}

@Composable
private fun AvaliacaoItemCard(
    avaliacao: AvaliacaoDto,
    modifier: Modifier = Modifier,
) {
    val dataBr = remember(avaliacao.dataAvaliacao) { formatIsoDateBr(avaliacao.dataAvaliacao) }
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = avaliacao.nomeUsuario, style = MaterialTheme.typography.titleSmall)
                if (dataBr.isNotBlank()) {
                    Text(
                        text = dataBr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                repeat(avaliacao.nota.coerceIn(0, 5)) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp),
                    )
                }
                if (avaliacao.recomenda) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "• Recomenda",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            if (!avaliacao.comentario.isNullOrBlank()) {
                Text(
                    text = avaliacao.comentario,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
