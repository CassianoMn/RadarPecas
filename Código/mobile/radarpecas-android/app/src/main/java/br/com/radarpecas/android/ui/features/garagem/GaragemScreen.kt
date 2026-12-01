package br.com.radarpecas.android.ui.features.garagem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.core.network.GaragemItemDto
import br.com.radarpecas.android.ui.components.EmptyState
import br.com.radarpecas.android.ui.components.ErrorState
import br.com.radarpecas.android.ui.components.LoadingState
import br.com.radarpecas.android.ui.components.RadarAsyncImage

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
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Default.TwoWheeler,
                title = "Sua Garagem Virtual",
                subtitle = "Cadastre suas motos e selecione a ativa para filtrar automaticamente as peças compatíveis.",
                actionLabel = "Entrar na minha conta",
                onAction = onOpenLogin,
            )
        }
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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddMoto) {
                Icon(Icons.Default.Add, contentDescription = "Adicionar moto")
            }
        },
    ) { padding ->
        val contentModifier = Modifier.fillMaxSize().padding(padding)
        val erro = state.errorMessage
        if (state.motos.isEmpty()) {
            Box(contentModifier, contentAlignment = Alignment.Center) {
                when {
                    state.isLoading -> LoadingState("Carregando sua garagem…")
                    erro != null -> ErrorState(erro, onRetry = viewModel::carregarGaragem)
                    else -> EmptyState(
                        icon = Icons.Default.TwoWheeler,
                        title = "Sua garagem está vazia",
                        subtitle = "Adicione sua primeira moto para encontrar peças compatíveis.",
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = contentModifier,
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (erro != null) {
                    item { ErrorState(erro, onRetry = viewModel::carregarGaragem) }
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
                    )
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
private fun MotoCard(
    moto: GaragemItemDto,
    ativa: Boolean,
    removendo: Boolean,
    podeAlterarGaragem: Boolean,
    onAcao: () -> Unit,
    onEditar: () -> Unit,
    onRemover: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (ativa) colors.primaryContainer else colors.surfaceContainer,
            contentColor = if (ativa) colors.onPrimaryContainer else colors.onSurface,
        ),
        border = if (ativa) BorderStroke(1.dp, colors.primary) else null,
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
                    modifier = Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(moto.nomeParaExibicao(), style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${moto.marca} ${moto.modelo} • ${moto.anoFabricacao}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (ativa) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = colors.primary,
                            contentColor = colors.onPrimary,
                        ) {
                            Text(
                                "Moto ativa",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Button(onClick = onAcao, enabled = !removendo, modifier = Modifier.weight(1f)) {
                    Text(if (ativa) "Buscar peças" else "Usar como ativa")
                }
                IconButton(onClick = onEditar, enabled = podeAlterarGaragem) {
                    Icon(Icons.Default.Edit, contentDescription = "Editar ${moto.nomeParaExibicao()}")
                }
                IconButton(onClick = onRemover, enabled = podeAlterarGaragem) {
                    if (removendo) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Delete, contentDescription = "Remover ${moto.nomeParaExibicao()}")
                    }
                }
            }
        }
    }
}

private fun GaragemItemDto.nomeParaExibicao(): String =
    apelido?.takeIf(String::isNotBlank) ?: "$marca $modelo"
