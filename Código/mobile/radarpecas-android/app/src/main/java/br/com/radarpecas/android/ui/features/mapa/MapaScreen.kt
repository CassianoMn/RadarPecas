package br.com.radarpecas.android.ui.features.mapa

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.core.intent.ExternalIntents
import br.com.radarpecas.android.core.network.LocalizacaoSugestaoDto
import br.com.radarpecas.android.core.network.LojaDto
import br.com.radarpecas.android.core.util.formatDistanceKm
import br.com.radarpecas.android.ui.components.EmptyState
import br.com.radarpecas.android.ui.components.ErrorState
import br.com.radarpecas.android.ui.components.MapPin
import br.com.radarpecas.android.ui.components.OsmMapView
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RadarCard
import br.com.radarpecas.android.ui.components.RatingBadge
import br.com.radarpecas.android.ui.components.StoreCardSkeleton
import br.com.radarpecas.android.ui.components.WhatsAppButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapaScreen(
    viewModel: MapaViewModel,
    onOpenLoja: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        if (granted.values.any { it }) {
            viewModel.usarGpsAtual()
        }
    }

    fun requestOrRefreshGps() {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        )
    }

    val pins = remember(state.lojasFiltradas) {
        state.lojasFiltradas
            .filter { it.latitude != 0.0 || it.longitude != 0.0 }
            .map { loja ->
                MapPin(
                    id = loja.id,
                    title = loja.nomeFantasia,
                    latitude = loja.latitude,
                    longitude = loja.longitude,
                )
            }
    }

    val zoom = remember(state.raioKm) {
        when (state.raioKm) {
            5.0 -> 13.5
            15.0 -> 12.2
            30.0 -> 11.2
            50.0 -> 10.2
            else -> 9.6
        }
    }

    AnimatedContent(
        targetState = state.viewMode,
        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
        modifier = modifier.fillMaxSize(),
        label = "mapa_view_mode",
    ) { currentMode ->
        if (currentMode == MapaViewMode.MAPA) {
            // Mapa full-bleed com controles flutuantes estilo Google Maps
            Box(modifier = Modifier.fillMaxSize()) {
            OsmMapView(
                center = state.location.point,
                zoom = zoom,
                pins = pins,
                selectedPinId = state.selectedLoja?.id,
                userLocation = state.location.point,
                interactive = true,
                onPinClick = viewModel::onSelectLojaById,
                modifier = Modifier.fillMaxSize(),
            )

            // Controles flutuantes superiores (Localização + Busca + Chips de Raio)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FloatingSearchAndLocationCard(
                    locationLabel = state.location.point.label,
                    isGps = state.location.isGps,
                    buscaTexto = state.buscaTexto,
                    viewMode = state.viewMode,
                    onOpenLocation = viewModel::abrirSeletorEndereco,
                    onBuscaChange = viewModel::onBuscaTextoChange,
                    onToggleViewMode = { viewModel.onViewModeChange(MapaViewMode.LISTA) },
                )

                RadiusFilterRow(
                    selectedRaio = state.raioKm,
                    elevated = true,
                    onSelect = viewModel::onRaioSelected,
                )
            }

            // Pílula de status/contagem centralizada no rodapé (sem colidir com o ícone de atribuição OSM)
            Surface(
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when {
                        state.isLoading -> {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            Text("Buscando lojas...", style = MaterialTheme.typography.labelMedium)
                        }
                        state.errorMessage != null -> {
                            Text(
                                text = state.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Default.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (state.lojasFiltradas.size == 1) {
                                    "1 loja próxima"
                                } else {
                                    "${state.lojasFiltradas.size} lojas próximas"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // Botões flutuantes empilhados (GPS + Atualizar) no canto inferior direito
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MapFloatingControlButton(
                    onClick = { requestOrRefreshGps() },
                    contentDescription = "Usar minha localização GPS",
                ) {
                    if (state.location.isLocating) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                MapFloatingControlButton(
                    onClick = viewModel::carregarLojas,
                    contentDescription = "Atualizar lojas",
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    } else {
        // Modo Lista com PullToRefresh e skeletons
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FloatingSearchAndLocationCard(
                    locationLabel = state.location.point.label,
                    isGps = state.location.isGps,
                    buscaTexto = state.buscaTexto,
                    viewMode = state.viewMode,
                    onOpenLocation = viewModel::abrirSeletorEndereco,
                    onBuscaChange = viewModel::onBuscaTextoChange,
                    onToggleViewMode = { viewModel.onViewModeChange(MapaViewMode.MAPA) },
                )

                RadiusFilterRow(
                    selectedRaio = state.raioKm,
                    elevated = false,
                    onSelect = viewModel::onRaioSelected,
                )
            }

            PullToRefreshBox(
                isRefreshing = state.isLoading && state.lojasFiltradas.isNotEmpty(),
                onRefresh = viewModel::carregarLojas,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                when {
                    state.isLoading && state.lojasFiltradas.isEmpty() -> {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(5) { StoreCardSkeleton() }
                        }
                    }

                    state.errorMessage != null && state.lojasFiltradas.isEmpty() -> {
                        ErrorState(
                            message = state.errorMessage.orEmpty(),
                            onRetry = viewModel::carregarLojas,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    state.lojasFiltradas.isEmpty() -> {
                        EmptyState(
                            icon = Icons.Default.Storefront,
                            title = "Nenhuma loja encontrada",
                            subtitle = "Amplie o raio de busca ou altere o filtro de endereço.",
                            actionLabel = "Ver todas as regiões",
                            onAction = { viewModel.onRaioSelected(null) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = 2.dp,
                                bottom = 20.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            item {
                                Text(
                                    text = "${state.lojasFiltradas.size} loja(s) ordenadas por proximidade",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                )
                            }
                            items(state.lojasFiltradas, key = { it.id }) { loja ->
                                LojaCard(
                                    loja = loja,
                                    onClick = { onOpenLoja(loja.id) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }

    // Bottom Sheet da loja selecionada no mapa
    state.selectedLoja?.let { loja ->
        ModalBottomSheet(
            onDismissRequest = viewModel::onDismissLojaSheet,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            LojaBottomSheetContent(
                loja = loja,
                onVerDetalhes = {
                    viewModel.onDismissLojaSheet()
                    onOpenLoja(loja.id)
                },
                onWhatsApp = {
                    val phone = loja.telefoneContato ?: return@LojaBottomSheetContent
                    ExternalIntents.openWhatsApp(
                        context = context,
                        phone = phone,
                        message = "Olá! Encontrei a ${loja.nomeFantasia} no RadarPeças e gostaria de confirmar a disponibilidade de uma peça.",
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
    }

    // Bottom Sheet de busca/autocomplete de endereço
    if (state.enderecoDialogAberto) {
        ModalBottomSheet(
            onDismissRequest = viewModel::fecharSeletorEndereco,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            EnderecoAutocompleteSheet(
                query = state.enderecoQuery,
                sugestoes = state.sugestoes,
                carregando = state.carregandoSugestoes,
                erro = state.erroSugestoes,
                onQueryChange = viewModel::onEnderecoQueryChange,
                onSelect = viewModel::selecionarSugestao,
                onUsarGps = {
                    viewModel.fecharSeletorEndereco()
                    requestOrRefreshGps()
                },
                onUsarPadrao = viewModel::resetarLocalizacaoPadrao,
            )
        }
    }
}

@Composable
private fun FloatingSearchAndLocationCard(
    locationLabel: String,
    isGps: Boolean,
    buscaTexto: String,
    viewMode: MapaViewMode,
    onOpenLocation: () -> Unit,
    onBuscaChange: (String) -> Unit,
    onToggleViewMode: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Linha 1: Localização clicável + Toggle Mapa/Lista
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenLocation)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isGps) Icons.Default.MyLocation else Icons.Default.LocationOn,
                                contentDescription = "Alterar localização",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGps) "GPS ativo" else "Região de busca",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = locationLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                Surface(
                    onClick = onToggleViewMode,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (viewMode == MapaViewMode.MAPA) {
                                Icons.AutoMirrored.Filled.FormatListBulleted
                            } else {
                                Icons.Default.Map
                            },
                            contentDescription = "Alternar mapa e lista",
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (viewMode == MapaViewMode.MAPA) "Lista" else "Mapa",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(horizontal = 12.dp),
            )

            // Linha 2: Input compacto de busca de loja
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (buscaTexto.isEmpty()) {
                        Text(
                            text = "Filtrar autopeças por nome ou rua...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = buscaTexto,
                        onValueChange = onBuscaChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (buscaTexto.isNotEmpty()) {
                    IconButton(
                        onClick = { onBuscaChange("") },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Limpar filtro",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadiusFilterRow(
    selectedRaio: Double?,
    elevated: Boolean,
    onSelect: (Double?) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(MapaViewModel.RAIO_OPCOES) { (label, km) ->
            val selected = selectedRaio == km
            val chipBg by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                animationSpec = tween(180),
                label = "raio_bg_$label",
            )
            val chipFg by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                animationSpec = tween(180),
                label = "raio_fg_$label",
            )
            Surface(
                onClick = { onSelect(km) },
                shape = RoundedCornerShape(20.dp),
                shadowElevation = if (elevated) 3.dp else 0.dp,
                color = chipBg,
                contentColor = chipFg,
                border = if (selected) {
                    null
                } else {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                },
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun MapFloatingControlButton(
    onClick: () -> Unit,
    contentDescription: String,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        shadowElevation = 4.dp,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.size(46.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun LojaCard(
    loja: LojaDto,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val distancia = remember(loja.distanciaKm) { formatDistanceKm(loja.distanciaKm) }
    RadarCard(
        onClick = onClick,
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
                rawUrl = loja.fotoPerfilUrl,
                contentDescription = loja.nomeFantasia,
                placeholderIcon = Icons.Default.Storefront,
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = loja.nomeFantasia,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = loja.enderecoCompleto,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RatingBadge(media = loja.mediaAvaliacao, total = loja.totalAvaliacoes)
                    if (distancia != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = distancia,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LojaBottomSheetContent(
    loja: LojaDto,
    onVerDetalhes: () -> Unit,
    onWhatsApp: () -> Unit,
    onRota: () -> Unit,
) {
    val distancia = remember(loja.distanciaKm) { formatDistanceKm(loja.distanciaKm) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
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
                    .size(70.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = loja.nomeFantasia,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RatingBadge(media = loja.mediaAvaliacao, total = loja.totalAvaliacoes)
                    if (distancia != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = distancia,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                WhatsAppButton(
                    text = "WhatsApp",
                    onClick = onWhatsApp,
                    modifier = Modifier.weight(1f),
                )
            }
            FilledTonalButton(
                onClick = onRota,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Traçar rota")
            }
        }

        Button(
            onClick = onVerDetalhes,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
            Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Ver loja, estoque e avaliações")
        }
    }
}

@Composable
private fun EnderecoAutocompleteSheet(
    query: String,
    sugestoes: List<LocalizacaoSugestaoDto>,
    carregando: Boolean,
    erro: String?,
    onQueryChange: (String) -> Unit,
    onSelect: (LocalizacaoSugestaoDto) -> Unit,
    onUsarGps: () -> Unit,
    onUsarPadrao: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Definir localização de busca",
            style = MaterialTheme.typography.headlineSmall,
        )

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text("Cidade, bairro ou rua") },
            placeholder = { Text("Ex.: Itabaiana, Aracaju, Av. Ivo de Carvalho...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Limpar")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilledTonalButton(
                onClick = onUsarGps,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(44.dp),
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Usar GPS")
            }
            Surface(
                onClick = onUsarPadrao,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.weight(1f).height(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Itabaiana - SE",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Sua localização fica apenas no aparelho para ordenar lojas por proximidade (LGPD).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        when {
            carregando -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Buscando endereços...", style = MaterialTheme.typography.bodySmall)
                }
            }
            erro != null -> {
                Text(
                    text = erro,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            sugestoes.isNotEmpty() -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                ) {
                    items(sugestoes) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(item) }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.titulo.ifBlank { item.displayName },
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val sub = item.subtitulo ?: item.nomeFormatadoPadrao ?: item.displayName
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}
