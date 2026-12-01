package br.com.radarpecas.android.ui.features.garagem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.core.network.GaragemItemDto
import br.com.radarpecas.android.ui.components.EmptyState
import br.com.radarpecas.android.ui.components.ErrorState
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RadarBrandMark
import br.com.radarpecas.android.ui.components.RadarCard
import br.com.radarpecas.android.ui.components.RadarTopHeader
import br.com.radarpecas.android.ui.components.StoreCardSkeleton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GaragemScreen(
    viewModel: GaragemViewModel,
    onAddMoto: () -> Unit,
    onEditMoto: (String) -> Unit,
    onOpenLogin: () -> Unit,
    onExploreForMoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    if (!state.isAuthenticated) {
        GaragemGuestView(onOpenLogin = onOpenLogin, modifier = modifier)
        return
    }

    val snackbar = remember { SnackbarHostState() }
    var idParaRemover by rememberSaveable { mutableStateOf<String?>(null) }
    val podeAlterarGaragem = state.deletingId == null && !state.isSaving
    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let { mensagem ->
            snackbar.showSnackbar(mensagem)
            viewModel.consumirFeedback(mensagem)
        }
    }

    val subtitulo = when {
        state.motos.isEmpty() -> "Adicione suas motos para filtrar compatibilidade"
        state.activeMoto != null -> "${state.motos.size} moto(s) • filtro de compatibilidade pronto"
        else -> "${state.motos.size} moto(s) • escolha uma como ativa"
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddMoto,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Nova moto") },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isLoading && state.motos.isNotEmpty(),
            onRefresh = viewModel::carregarGaragem,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val erro = state.errorMessage
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "header") {
                    RadarTopHeader(
                        title = "Garagem Virtual",
                        subtitle = subtitulo,
                    )
                }

                when {
                    state.motos.isEmpty() && state.isLoading -> items(3) {
                        StoreCardSkeleton()
                    }
                    state.motos.isEmpty() && erro != null -> item(key = "erro") {
                        ErrorState(erro, onRetry = viewModel::carregarGaragem)
                    }
                    state.motos.isEmpty() -> item(key = "vazia") {
                        EmptyState(
                            icon = Icons.Default.TwoWheeler,
                            title = "Sua garagem está vazia",
                            subtitle = "Adicione sua primeira motocicleta para receber selos automáticos de compatibilidade.",
                            actionLabel = "Adicionar motocicleta",
                            onAction = onAddMoto,
                        )
                    }
                    else -> {
                        if (erro != null) {
                            item(key = "erro-inline") {
                                ErrorState(erro, onRetry = viewModel::carregarGaragem)
                            }
                        }
                        items(state.motos, key = { it.id }) { moto ->
                            val ativa = state.activeMoto?.id == moto.id
                            MotoCard(
                                moto = moto,
                                ativa = ativa,
                                removendo = state.deletingId == moto.id,
                                podeAlterarGaragem = podeAlterarGaragem,
                                onAcao = {
                                    if (ativa) onExploreForMoto() else viewModel.selecionarMotoAtiva(moto)
                                },
                                onEditar = { onEditMoto(moto.id) },
                                onRemover = { idParaRemover = moto.id },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }

    val motoParaRemover = state.motos.firstOrNull { it.id == idParaRemover }
    if (motoParaRemover != null) {
        AlertDialog(
            onDismissRequest = { idParaRemover = null },
            title = { Text("Remover motocicleta?") },
            text = { Text("Remover ${motoParaRemover.nomeParaExibicao()} da sua Garagem Virtual?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        idParaRemover = null
                        viewModel.removerMoto(motoParaRemover.id)
                    },
                ) { Text("Remover", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { idParaRemover = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun GaragemGuestView(
    onOpenLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RadarTopHeader(
            title = "Garagem Virtual",
            subtitle = "Peças filtradas para o modelo exato da sua moto",
        )

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            RadarCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    RadarBrandMark(size = 64.dp, iconSize = 32.dp)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Cadastre suas motocicletas",
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Entre na sua conta para salvar sua garagem e comprar com segurança.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GaragemBenefitRow(
                            icon = Icons.Default.CheckCircle,
                            text = "Selo automático de compatibilidade por modelo e ano",
                        )
                        GaragemBenefitRow(
                            icon = Icons.Default.Search,
                            text = "Filtro em 1 toque no Explorar Produtos",
                        )
                        GaragemBenefitRow(
                            icon = Icons.Default.TwoWheeler,
                            text = "Alterne entre várias motos quando quiser",
                        )
                    }

                    Button(
                        onClick = onOpenLogin,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Text("Entrar na minha conta")
                    }
                }
            }
        }
    }
}

@Composable
private fun GaragemBenefitRow(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MotoCard(
    moto: GaragemItemDto,
    ativa: Boolean,
    removendo: Boolean,
    podeAlterarGaragem: Boolean,
    onAcao: () -> Unit,
    onEditar: () -> Unit,
    onRemover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val cardBg by animateColorAsState(
        targetValue = if (ativa) colors.primaryContainer else colors.surface,
        animationSpec = tween(220),
        label = "moto_card_bg",
    )
    val cardBorder by animateColorAsState(
        targetValue = if (ativa) colors.primary else colors.outlineVariant,
        animationSpec = tween(220),
        label = "moto_card_border",
    )
    val cardBorderWidth by animateDpAsState(
        targetValue = if (ativa) 1.5.dp else 1.dp,
        animationSpec = tween(220),
        label = "moto_card_border_w",
    )
    RadarCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = cardBg,
        borderColor = cardBorder,
        borderWidth = cardBorderWidth,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RadarAsyncImage(
                    rawUrl = moto.fotoMotoUrl,
                    contentDescription = "Foto de ${moto.nomeParaExibicao()}",
                    placeholderIcon = Icons.Default.TwoWheeler,
                    modifier = Modifier.size(76.dp).clip(RoundedCornerShape(14.dp)),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (ativa) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.primary,
                            contentColor = colors.onPrimary,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "Ativa na busca",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                    Text(
                        text = moto.nomeParaExibicao(),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (ativa) colors.onPrimaryContainer else colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${moto.marca} ${moto.modelo} • ${moto.anoFabricacao}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = if (ativa) {
                            colors.onPrimaryContainer.copy(alpha = 0.8f)
                        } else {
                            colors.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnimatedContent(
                    targetState = ativa,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    modifier = Modifier.weight(1f),
                    label = "moto_cta_transition",
                ) { isAtiva ->
                    if (isAtiva) {
                        Button(
                            onClick = onAcao,
                            enabled = !removendo,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                        ) {
                            Text("Buscar peças")
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onAcao,
                            enabled = !removendo,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                        ) {
                            Text("Usar como ativa")
                        }
                    }
                }
                IconButton(onClick = onEditar, enabled = podeAlterarGaragem) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Editar ${moto.nomeParaExibicao()}",
                        tint = if (ativa) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRemover, enabled = podeAlterarGaragem) {
                    if (removendo) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Remover ${moto.nomeParaExibicao()}",
                            tint = colors.error,
                        )
                    }
                }
            }
        }
    }
}

private fun GaragemItemDto.nomeParaExibicao(): String =
    apelido?.takeIf(String::isNotBlank) ?: "$marca $modelo"
