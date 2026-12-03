package br.com.radarpecas.android.ui.features.lojista

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.core.network.CreateLojaRequest
import br.com.radarpecas.android.core.network.EstoqueItemDto
import br.com.radarpecas.android.core.network.LojaDto
import br.com.radarpecas.android.core.util.ImageEncoder
import br.com.radarpecas.android.core.util.formatDecimalInput
import br.com.radarpecas.android.core.util.parseDecimalInput
import br.com.radarpecas.android.ui.components.DetailSkeleton
import br.com.radarpecas.android.ui.components.EmptyState
import br.com.radarpecas.android.ui.components.ErrorState
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RadarCard
import br.com.radarpecas.android.ui.components.RatingBadge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LojistaScreen(
    viewModel: LojistaViewModel,
    onOpenLogin: () -> Unit,
    onOpenLojaPublica: (String) -> Unit,
    onOpenOferta: (String) -> Unit,
    onOpenNovoProduto: (pecaId: Int?) -> Unit,
    onOpenConfigurarOferta: (estoqueId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (!state.isAuthenticated) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Default.Storefront,
                title = "Área do Lojista",
                subtitle = "Entre com sua conta de lojista para gerenciar estoque, ofertas e o perfil da sua autopeças.",
                actionLabel = "Entrar",
                onAction = onOpenLogin,
            )
        }
        return
    }

    if (!state.isLojista) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Default.Storefront,
                title = "Acesso restrito a lojistas",
                subtitle = "Esta área é exclusiva para contas cadastradas como autopeças / lojista.",
            )
        }
        return
    }

    if (state.lojaNaoEncontrada) {
        CriarLojaOnboardingCard(
            state = state,
            onBuscarSugestoes = viewModel::buscarSugestoesEndereco,
            onLimparSugestoes = viewModel::limparSugestoesEndereco,
            onCriarLoja = { request -> viewModel.criarLojaInicial(request) },
            modifier = modifier,
        )
        return
    }

    if (state.isLoading && state.loja == null) {
        DetailSkeleton(modifier = modifier.fillMaxSize())
        return
    }

    if (state.errorMessage != null && state.loja == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ErrorState(
                message = state.errorMessage.orEmpty(),
                onRetry = { viewModel.carregarTudo() },
            )
        }
        return
    }

    val loja = state.loja ?: return
    val snackbar = remember { SnackbarHostState() }
    var itemParaEditar by remember { mutableStateOf<EstoqueItemDto?>(null) }
    var itemParaRemover by remember { mutableStateOf<EstoqueItemDto?>(null) }
    var ofertaParaEncerrar by remember { mutableStateOf<EstoqueItemDto?>(null) }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        viewModel.consumirFeedback(msg)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            when (state.secaoAtiva) {
                LojistaSecao.RESUMO, LojistaSecao.ESTOQUE -> {
                    ExtendedFloatingActionButton(
                        onClick = { onOpenNovoProduto(null) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(16.dp),
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        text = { Text("Novo produto") },
                    )
                }
                LojistaSecao.OFERTAS -> {
                    ExtendedFloatingActionButton(
                        onClick = { onOpenConfigurarOferta(null) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(16.dp),
                        icon = { Icon(Icons.Default.LocalOffer, contentDescription = null) },
                        text = { Text("Nova oferta") },
                    )
                }
                else -> Unit
            }
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.carregarTudo(silencioso = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                LojistaHeaderBar(
                    loja = loja,
                    mediaAvaliacao = state.dashboard?.mediaAvaliacaoLoja ?: loja.mediaAvaliacao,
                    totalAvaliacoes = state.dashboard?.totalAvaliacoes ?: loja.totalAvaliacoes,
                    isRefreshing = state.isRefreshing,
                    onRefresh = { viewModel.carregarTudo(silencioso = true) },
                )

                state.errorMessage?.let { erro ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = erro,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { viewModel.carregarTudo(silencioso = true) }) {
                                Text("Atualizar")
                            }
                        }
                    }
                }

                PrimaryScrollableTabRow(
                    selectedTabIndex = state.secaoAtiva.ordinal,
                    containerColor = MaterialTheme.colorScheme.surface,
                    edgePadding = 12.dp,
                ) {
                    LojistaSecao.entries.forEach { secao ->
                        val countSuffix = when (secao) {
                            LojistaSecao.ESTOQUE -> " (${state.estoque.size})"
                            LojistaSecao.OFERTAS -> " (${state.estoque.count { it.emPromocao || it.promocaoAtiva }})"
                            else -> ""
                        }
                        Tab(
                            selected = state.secaoAtiva == secao,
                            onClick = { viewModel.selecionarSecao(secao) },
                            text = { Text("${secao.label}$countSuffix") },
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (state.secaoAtiva) {
                        LojistaSecao.RESUMO -> LojistaResumoTab(
                            state = state,
                            onNavigateSecao = viewModel::selecionarSecao,
                            onOpenEstoqueComFiltro = { filtro ->
                                viewModel.onFiltroStatusEstoqueChange(filtro)
                                viewModel.selecionarSecao(LojistaSecao.ESTOQUE)
                            },
                            onOpenNovoProduto = { onOpenNovoProduto(null) },
                            onOpenConfigurarOferta = { onOpenConfigurarOferta(null) },
                            onOpenLojaPublica = { onOpenLojaPublica(loja.id) },
                            onOpenOferta = onOpenOferta,
                            onEditarItem = {
                                viewModel.limparErrosFormulario()
                                itemParaEditar = it
                            },
                        )

                        LojistaSecao.ESTOQUE -> LojistaEstoqueTab(
                            state = state,
                            onBuscaChange = viewModel::onBuscaEstoqueChange,
                            onStatusChange = viewModel::onFiltroStatusEstoqueChange,
                            onCategoriaChange = viewModel::onFiltroCategoriaEstoqueChange,
                            onEditarItem = {
                                viewModel.limparErrosFormulario()
                                itemParaEditar = it
                            },
                            onConfigurarOferta = { onOpenConfigurarOferta(it.id) },
                            onConfirmarRemover = { itemParaRemover = it },
                            onOpenNovoProduto = { onOpenNovoProduto(null) },
                        )

                        LojistaSecao.OFERTAS -> LojistaOfertasTab(
                            state = state,
                            onBuscaChange = viewModel::onBuscaOfertasChange,
                            onFiltroChange = viewModel::onFiltroOfertasChange,
                            onEditarOferta = { onOpenConfigurarOferta(it.id) },
                            onConfirmarEncerrar = { ofertaParaEncerrar = it },
                            onCriarOferta = { onOpenConfigurarOferta(null) },
                        )

                        LojistaSecao.PROCURADOS -> LojistaMaisProcuradosTab(
                            state = state,
                            onBuscaChange = viewModel::onBuscaProcuradosChange,
                            onFiltroChange = viewModel::onFiltroProcuradosChange,
                            onAdicionarAoEstoque = { pecaId -> onOpenNovoProduto(pecaId) },
                            onAjustarEstoque = {
                                viewModel.limparErrosFormulario()
                                itemParaEditar = it
                            },
                        )

                        LojistaSecao.PERFIL_LOJA -> LojistaPerfilTab(
                            loja = loja,
                            state = state,
                            onBuscarSugestoes = viewModel::buscarSugestoesEndereco,
                            onLimparSugestoes = viewModel::limparSugestoesEndereco,
                            onSalvarPerfil = viewModel::atualizarPerfilLoja,
                            onDesativarLoja = { viewModel.desativarLoja() },
                            onReativarLoja = { viewModel.reativarLoja() },
                            onExcluirLoja = { viewModel.excluirLoja() },
                        )
                    }
                }
            }
        }
    }

    itemParaEditar?.let { itemOriginal ->
        val itemAtual = state.estoque.firstOrNull { it.id == itemOriginal.id } ?: itemOriginal
        EditarEstoqueBottomSheet(
            item = itemAtual,
            isMutating = state.isMutating,
            formError = state.formError,
            onDismiss = { if (!state.isMutating) itemParaEditar = null },
            onSalvarEstoque = { qtd, alerta, preco ->
                viewModel.atualizarItemEstoque(itemAtual.id, qtd, alerta, preco) {
                    itemParaEditar = null
                }
            },
            onAtualizarFoto = { novaFoto ->
                viewModel.atualizarFotoPeca(itemAtual.pecaId, novaFoto)
            },
            onAbrirOferta = {
                itemParaEditar = null
                onOpenConfigurarOferta(itemAtual.id)
            },
        )
    }

    itemParaRemover?.let { item ->
        AlertDialog(
            onDismissRequest = { if (!state.isMutating) itemParaRemover = null },
            title = { Text("Remover do estoque?") },
            text = { Text("Remover \"${item.nomePeca}\" do inventário da sua loja?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removerItemEstoque(item.id) { itemParaRemover = null }
                    },
                    enabled = !state.isMutating,
                ) {
                    Text("Remover", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemParaRemover = null }, enabled = !state.isMutating) {
                    Text("Cancelar")
                }
            },
        )
    }

    ofertaParaEncerrar?.let { item ->
        AlertDialog(
            onDismissRequest = { if (!state.isMutating) ofertaParaEncerrar = null },
            title = { Text("Encerrar promoção?") },
            text = { Text("O preço de \"${item.nomePeca}\" voltará ao valor regular.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        ofertaParaEncerrar = null
                        viewModel.encerrarPromocao(item.id)
                    },
                    enabled = !state.isMutating,
                ) {
                    Text("Encerrar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { ofertaParaEncerrar = null }, enabled = !state.isMutating) {
                    Text("Cancelar")
                }
            },
        )
    }
}

@Composable
private fun LojistaHeaderBar(
    loja: LojaDto,
    mediaAvaliacao: Double,
    totalAvaliacoes: Int,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RadarAsyncImage(
                rawUrl = loja.fotoPerfilUrl,
                contentDescription = loja.nomeFantasia,
                placeholderIcon = Icons.Default.Storefront,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = loja.nomeFantasia,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LojistaStatusPill(
                        text = if (loja.ativa) "Ativa no Radar" else "Pausada",
                        containerColor = if (loja.ativa) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        contentColor = if (loja.ativa) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    RatingBadge(media = mediaAvaliacao, total = totalAvaliacoes)
                }
            }
            IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                if (isRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = "Atualizar painel")
                }
            }
        }
    }
}

@Composable
private fun CriarLojaOnboardingCard(
    state: LojistaUiState,
    onBuscarSugestoes: (String) -> Unit,
    onLimparSugestoes: () -> Unit,
    onCriarLoja: (CreateLojaRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    var nomeFantasia by rememberSaveable { mutableStateOf("") }
    var endereco by rememberSaveable { mutableStateOf("") }
    var coordenadas by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var cnpj by rememberSaveable { mutableStateOf("") }
    var telefone by rememberSaveable { mutableStateOf("") }
    var emailContato by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RadarCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Storefront,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                    Column {
                        Text("Configure sua loja", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Sua conta de lojista ainda não possui uma loja vinculada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                OutlinedTextField(
                    value = nomeFantasia,
                    onValueChange = { nomeFantasia = it },
                    label = { Text("Nome Fantasia da loja *") },
                    leadingIcon = { Icon(Icons.Default.Storefront, contentDescription = null) },
                    singleLine = true,
                    enabled = !state.isMutating,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = endereco,
                    onValueChange = {
                        endereco = it
                        coordenadas = null
                        onBuscarSugestoes(it)
                    },
                    label = { Text("Endereço completo *") },
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                    minLines = 2,
                    maxLines = 3,
                    enabled = !state.isMutating,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (state.sugestoesEndereco.isNotEmpty()) {
                    EnderecoSugestoesCard(
                        sugestoes = state.sugestoesEndereco,
                        onSelect = { sug ->
                            endereco = sug.nomeFormatadoPadrao?.takeIf(String::isNotBlank) ?: sug.displayName
                            coordenadas = sug.latitude to sug.longitude
                            onLimparSugestoes()
                        },
                    )
                }

                OutlinedTextField(
                    value = cnpj,
                    onValueChange = { cnpj = it },
                    label = { Text("CNPJ (opcional)") },
                    leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                    singleLine = true,
                    enabled = !state.isMutating,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = telefone,
                    onValueChange = { telefone = it },
                    label = { Text("Telefone / WhatsApp (opcional)") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    singleLine = true,
                    enabled = !state.isMutating,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = emailContato,
                    onValueChange = { emailContato = it },
                    label = { Text("E-mail de contato (opcional)") },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                    singleLine = true,
                    enabled = !state.isMutating,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                state.formError?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Button(
                    onClick = {
                        onCriarLoja(
                            CreateLojaRequest(
                                nomeFantasia = nomeFantasia,
                                cnpj = cnpj.takeIf(String::isNotBlank),
                                enderecoCompleto = endereco,
                                latitude = coordenadas?.first,
                                longitude = coordenadas?.second,
                                telefoneContato = telefone.takeIf(String::isNotBlank),
                                emailContato = emailContato.takeIf(String::isNotBlank),
                            ),
                        )
                    },
                    enabled = !state.isMutating,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    if (state.isMutating) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(end = 8.dp).size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                    }
                    Text(if (state.isMutating) "Cadastrando loja…" else "Cadastrar minha loja")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditarEstoqueBottomSheet(
    item: EstoqueItemDto,
    isMutating: Boolean,
    formError: String?,
    onDismiss: () -> Unit,
    onSalvarEstoque: (quantidade: Int, alertaMinimo: Int, precoVenda: Double) -> Unit,
    onAtualizarFoto: (novaFotoUrl: String?) -> Unit,
    onAbrirOferta: () -> Unit,
) {
    var quantidade by rememberSaveable(item.id) { mutableIntStateOf(item.quantidadeEstoque) }
    var quantidadeTexto by rememberSaveable(item.id) { mutableStateOf(item.quantidadeEstoque.toString()) }
    var alertaTexto by rememberSaveable(item.id) { mutableStateOf(item.alertaEstoqueMinimo.toString()) }
    var precoTexto by rememberSaveable(item.id) { mutableStateOf(formatDecimalInput(item.precoVenda)) }
    var erroLocal by remember { mutableStateOf<String?>(null) }
    var isEncoding by remember { mutableStateOf(false) }

    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val habilitado = !isMutating && !isEncoding

    fun processarFoto(encode: suspend () -> String) {
        isEncoding = true
        erroLocal = null
        scope.launch {
            try {
                val dataUri = encode()
                onAtualizarFoto(dataUri)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                erroLocal = "Não foi possível preparar a foto."
            } finally {
                isEncoding = false
            }
        }
    }

    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) processarFoto { ImageEncoder.encode(uri, resolver) }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) processarFoto { ImageEncoder.encode(bitmap) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RadarAsyncImage(
                    rawUrl = item.fotoPecaUrl,
                    contentDescription = item.nomePeca,
                    placeholderIcon = Icons.Default.Build,
                    categoryHint = item.categoriaPeca,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.categoriaPeca,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = item.nomePeca,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Foto da peça
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Foto da peça", style = MaterialTheme.typography.titleSmall)
                    if (!item.fotoPecaUrl.isNullOrBlank()) {
                        TextButton(
                            onClick = { if (habilitado) onAtualizarFoto(null) },
                            enabled = habilitado,
                        ) {
                            Text("Remover foto", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                LojistaImagePickerRow(
                    enabled = habilitado,
                    isEncoding = isEncoding,
                    onPickGallery = {
                        try {
                            galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } catch (_: ActivityNotFoundException) {
                            erroLocal = "Nenhum seletor de fotos disponível."
                        }
                    },
                    onTakePhoto = {
                        try {
                            camera.launch(null)
                        } catch (_: ActivityNotFoundException) {
                            erroLocal = "Nenhuma câmera disponível."
                        }
                    },
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Quantidade com botões - / + e campo numérico sincronizado
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Quantidade em estoque", style = MaterialTheme.typography.titleSmall)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            if (quantidade > 0) {
                                quantidade--
                                quantidadeTexto = quantidade.toString()
                            }
                        },
                        enabled = habilitado && quantidade > 0,
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Diminuir")
                    }
                    OutlinedTextField(
                        value = quantidadeTexto,
                        onValueChange = { raw ->
                            val digits = raw.filter(Char::isDigit).take(6)
                            quantidadeTexto = digits
                            quantidade = digits.toIntOrNull() ?: 0
                        },
                        singleLine = true,
                        enabled = habilitado,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        textStyle = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.width(84.dp),
                    )
                    FilledTonalIconButton(
                        onClick = {
                            quantidade++
                            quantidadeTexto = quantidade.toString()
                        },
                        enabled = habilitado,
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Aumentar")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = alertaTexto,
                    onValueChange = { alertaTexto = it.filter(Char::isDigit) },
                    label = { Text("Alerta mínimo") },
                    singleLine = true,
                    enabled = habilitado,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.45f),
                )
                OutlinedTextField(
                    value = precoTexto,
                    onValueChange = { precoTexto = it },
                    label = { Text("Preço de venda (R$)") },
                    singleLine = true,
                    enabled = habilitado,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.55f),
                )
            }

            (erroLocal ?: formError)?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                onClick = {
                    val qtdParsed = quantidadeTexto.trim().toIntOrNull()
                    val alerta = alertaTexto.trim().toIntOrNull()
                    val preco = parseDecimalInput(precoTexto)
                    erroLocal = when {
                        qtdParsed == null || qtdParsed < 0 -> "Informe uma quantidade válida (>= 0)."
                        alerta == null || alerta < 0 -> "Informe um alerta mínimo válido (>= 0)."
                        preco == null || preco <= 0.0 -> "Informe um preço de venda maior que zero."
                        else -> null
                    }
                    if (erroLocal == null && qtdParsed != null && alerta != null && preco != null) {
                        onSalvarEstoque(qtdParsed, alerta, preco)
                    }
                },
                enabled = habilitado,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                if (isMutating) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(end = 8.dp).size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                }
                Text(if (isMutating) "Salvando…" else "Salvar estoque e preço")
            }

            OutlinedButton(
                onClick = onAbrirOferta,
                enabled = habilitado,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp),
            ) {
                Icon(Icons.Default.LocalOffer, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Configurar promoção deste item")
            }
        }
    }
}
