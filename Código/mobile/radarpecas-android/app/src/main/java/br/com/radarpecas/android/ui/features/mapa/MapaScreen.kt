package br.com.radarpecas.android.ui.features.mapa

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import br.com.radarpecas.android.ui.components.LoadingState
import br.com.radarpecas.android.ui.components.MapPin
import br.com.radarpecas.android.ui.components.OsmMapView
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RatingBadge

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

    Column(modifier = modifier.fillMaxSize()) {
        // Cabeçalho de localização, busca e filtro de raio
        Surface(
            tonalElevation = 2.dp,
            shadowElevation = 2.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = viewModel::abrirSeletorEndereco),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = "Alterar localização",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.location.isGps) "GPS ativo" else "Localização de busca",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                                Text(
                                    text = state.location.point.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    IconButton(onClick = { requestOrRefreshGps() }) {
                        if (state.location.isLocating) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = "Usar minha localização GPS",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            val next = if (state.viewMode == MapaViewMode.MAPA) {
                                MapaViewMode.LISTA
                            } else {
                                MapaViewMode.MAPA
                            }
                            viewModel.onViewModeChange(next)
                        },
                    ) {
                        Icon(
                            imageVector = if (state.viewMode == MapaViewMode.MAPA) {
                                Icons.AutoMirrored.Filled.FormatListBulleted
                            } else {
                                Icons.Default.Map
                            },
                            contentDescription = "Alternar mapa e lista",
                        )
                    }
                }

                OutlinedTextField(
                    value = state.buscaTexto,
                    onValueChange = viewModel::onBuscaTextoChange,
                    placeholder = { Text("Filtrar autopeças por nome ou endereço") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.buscaTexto.isNotBlank()) {
                            IconButton(onClick = { viewModel.onBuscaTextoChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpar filtro")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(MapaViewModel.RAIO_OPCOES) { (label, km) ->
                        FilterChip(
                            selected = state.raioKm == km,
                            onClick = { viewModel.onRaioSelected(km) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }

        // Conteúdo principal: Mapa ou Lista
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.viewMode == MapaViewMode.MAPA -> {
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

                    // Badge flutuante com contagem de lojas
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        tonalElevation = 4.dp,
                        shadowElevation = 4.dp,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (state.isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Buscando lojas...",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            } else if (state.errorMessage != null) {
                                Text(
                                    text = state.errorMessage ?: "Erro ao carregar",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "${state.lojasFiltradas.size} loja(s) na região • toque em um pino",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }

                    FloatingActionButton(
                        onClick = viewModel::carregarLojas,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Atualizar lojas")
                    }
                }

                state.isLoading && state.lojasFiltradas.isEmpty() -> {
                    LoadingState("Carregando lojas próximas...")
                }

                state.errorMessage != null && state.lojasFiltradas.isEmpty() -> {
                    ErrorState(
                        message = state.errorMessage.orEmpty(),
                        onRetry = viewModel::carregarLojas,
                    )
                }

                state.lojasFiltradas.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Default.Storefront,
                        title = "Nenhuma loja encontrada",
                        subtitle = "Amplie o raio de busca ou altere o filtro de endereço.",
                        actionLabel = "Ver todas as regiões",
                        onAction = { viewModel.onRaioSelected(null) },
                    )
                }

                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.lojasFiltradas, key = { it.id }) { loja ->
                            LojaCard(
                                loja = loja,
                                onClick = { onOpenLoja(loja.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    // Bottom Sheet da loja selecionada no mapa
    state.selectedLoja?.let { loja ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::onDismissLojaSheet,
            sheetState = sheetState,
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
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::fecharSeletorEndereco,
            sheetState = sheetState,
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
private fun LojaCard(
    loja: LojaDto,
    onClick: () -> Unit,
) {
    val distancia = remember(loja.distanciaKm) { formatDistanceKm(loja.distanciaKm) }
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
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
                    .clip(RoundedCornerShape(12.dp)),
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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
            }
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
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadarAsyncImage(
                rawUrl = loja.fotoPerfilUrl,
                contentDescription = loja.nomeFantasia,
                placeholderIcon = Icons.Default.Storefront,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
                        Text(
                            text = "• $distancia",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Text(
            text = loja.enderecoCompleto,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (ExternalIntents.hasPhoneNumber(loja.telefoneContato)) {
                OutlinedButton(
                    onClick = onWhatsApp,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp")
                }
            }
            OutlinedButton(
                onClick = onRota,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Traçar rota")
            }
        }

        Button(
            onClick = onVerDetalhes,
            modifier = Modifier.fillMaxWidth(),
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
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = "Sua localização é usada apenas para ordenar lojas e peças por proximidade (LGPD).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text("Cidade, bairro ou rua") },
            placeholder = { Text("Ex.: Itabaiana, Aracaju, Av. Ivo de Carvalho...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = onUsarGps, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Usar GPS")
            }
            TextButton(onClick = onUsarPadrao, modifier = Modifier.weight(1f)) {
                Text("Itabaiana - SE")
            }
        }

        when {
            carregando -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(item) }
                                .padding(vertical = 10.dp),
                        ) {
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
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
