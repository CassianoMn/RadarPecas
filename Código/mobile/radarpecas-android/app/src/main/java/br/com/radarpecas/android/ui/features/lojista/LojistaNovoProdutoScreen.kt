package br.com.radarpecas.android.ui.features.lojista

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import br.com.radarpecas.android.core.util.ImageEncoder
import br.com.radarpecas.android.core.util.addDaysIsoUtc
import br.com.radarpecas.android.core.util.formatIsoDateBr
import br.com.radarpecas.android.core.util.parseDecimalInput
import br.com.radarpecas.android.core.util.todayIsoUtc
import br.com.radarpecas.android.ui.components.ErrorState
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RadarCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LojistaNovoProdutoScreen(
    pecaIdInicial: Int?,
    viewModel: LojistaViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.limparErrosFormulario()
    }
    BackHandler(enabled = state.isMutating) {}

    var modoCatalogo by rememberSaveable { mutableStateOf(true) }
    var pecaSelecionadaId by rememberSaveable { mutableStateOf(pecaIdInicial) }
    var buscaCatalogo by rememberSaveable { mutableStateOf("") }

    var nomePeca by rememberSaveable { mutableStateOf("") }
    var categoria by rememberSaveable { mutableStateOf(state.categoriasDisponiveis.firstOrNull() ?: "Freios") }
    var outraCategoria by rememberSaveable { mutableStateOf(false) }
    var novaCategoria by rememberSaveable { mutableStateOf("") }
    var sku by rememberSaveable { mutableStateOf("") }
    var codigoEan by rememberSaveable { mutableStateOf("") }
    var descricao by rememberSaveable { mutableStateOf("") }
    var especificacoes by rememberSaveable { mutableStateOf("") }
    var fotoNovaPeca by remember { mutableStateOf<String?>(null) }
    var modelosIdsSelecionados by rememberSaveable { mutableStateOf(listOf<Int>()) }
    var abrirSeletorModelos by remember { mutableStateOf(false) }

    var quantidadeTexto by rememberSaveable { mutableStateOf("10") }
    var alertaMinimoTexto by rememberSaveable { mutableStateOf("3") }
    var precoVendaTexto by rememberSaveable { mutableStateOf("") }
    var emPromocao by rememberSaveable { mutableStateOf(false) }
    var precoPromoTexto by rememberSaveable { mutableStateOf("") }
    var dataInicioIso by rememberSaveable { mutableStateOf(todayIsoUtc()) }
    var dataFimIso by rememberSaveable { mutableStateOf(addDaysIsoUtc(7)) }
    var pickingDateInicio by remember { mutableStateOf<Boolean?>(null) }

    var erroLocal by remember { mutableStateOf<String?>(null) }
    var isEncoding by remember { mutableStateOf(false) }
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val habilitado = !state.isMutating && !isEncoding

    val pecasDisponiveis = remember(state.pecasDisponiveisParaAdicionar, buscaCatalogo) {
        val termo = buscaCatalogo.trim().lowercase()
        state.pecasDisponiveisParaAdicionar.filter { p ->
            termo.isEmpty() ||
                p.nome.lowercase().contains(termo) ||
                p.categoria.lowercase().contains(termo) ||
                p.sku.orEmpty().lowercase().contains(termo) ||
                p.codigoEan.orEmpty().lowercase().contains(termo)
        }
    }

    LaunchedEffect(pecaIdInicial, state.pecasDisponiveisParaAdicionar) {
        if (pecaIdInicial != null && state.pecasDisponiveisParaAdicionar.any { it.id == pecaIdInicial }) {
            modoCatalogo = true
            pecaSelecionadaId = pecaIdInicial
        }
    }

    fun processarFoto(encode: suspend () -> String) {
        isEncoding = true
        erroLocal = null
        scope.launch {
            try {
                fotoNovaPeca = encode()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                erroLocal = "Não foi possível preparar a foto da peça."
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

    fun submit() {
        val qtd = quantidadeTexto.trim().toIntOrNull()
        val alerta = alertaMinimoTexto.trim().toIntOrNull()
        val preco = parseDecimalInput(precoVendaTexto)
        val precoPromo = if (emPromocao) parseDecimalInput(precoPromoTexto) else null

        val categoriaFinal = if (outraCategoria) novaCategoria.trim() else categoria.trim()
        val pecaCatId = pecaSelecionadaId

        erroLocal = when {
            modoCatalogo && pecaCatId == null -> "Selecione uma peça do catálogo ou cadastre uma nova peça."
            !modoCatalogo && nomePeca.trim().length !in 2..150 -> "O nome da peça deve ter entre 2 e 150 caracteres."
            !modoCatalogo && (categoriaFinal.isEmpty() || categoriaFinal.length > 50) ->
                "Informe uma categoria válida (até 50 caracteres)."
            !modoCatalogo && sku.trim().length > 50 -> "O SKU deve ter até 50 caracteres."
            !modoCatalogo && codigoEan.trim().length > 13 -> "O código EAN deve ter até 13 caracteres."
            qtd == null || qtd < 0 -> "Informe uma quantidade inicial válida (>= 0)."
            alerta == null || alerta < 0 -> "Informe um alerta de estoque mínimo válido (>= 0)."
            preco == null || preco <= 0.0 -> "Informe um preço de venda maior que zero."
            emPromocao && (precoPromo == null || precoPromo <= 0.0) ->
                "Informe um preço promocional maior que zero."
            emPromocao && precoPromo != null && precoPromo >= preco ->
                "O preço promocional deve ser menor que o preço de venda."
            emPromocao && dataInicioIso > dataFimIso ->
                "A data de término não pode ser anterior ao início."
            else -> null
        }

        if (erroLocal != null || qtd == null || alerta == null || preco == null) return

        if (modoCatalogo && pecaCatId != null) {
            viewModel.adicionarPecaExistenteAoEstoque(
                pecaId = pecaCatId,
                quantidade = qtd,
                alertaMinimo = alerta,
                precoVenda = preco,
                emPromocao = emPromocao,
                precoPromocional = precoPromo,
                dataInicioIso = dataInicioIso,
                dataFimIso = dataFimIso,
                onSuccess = onSaved,
            )
        } else {
            viewModel.criarNovaPecaEAdicionarAoEstoque(
                nome = nomePeca,
                categoria = categoriaFinal,
                sku = sku,
                codigoEan = codigoEan,
                descricao = descricao,
                especificacoes = especificacoes,
                fotoPecaUrl = fotoNovaPeca,
                modelosMotoIds = modelosIdsSelecionados,
                quantidade = qtd,
                alertaMinimo = alerta,
                precoVenda = preco,
                emPromocao = emPromocao,
                precoPromocional = precoPromo,
                dataInicioIso = dataInicioIso,
                dataFimIso = dataFimIso,
                onSuccess = onSaved,
            )
        }
    }

    val noInsets = WindowInsets(0, 0, 0, 0)
    Scaffold(
        contentWindowInsets = noInsets,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                windowInsets = noInsets,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("Novo produto") },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !state.isMutating) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = modoCatalogo,
                        onClick = { modoCatalogo = true },
                        enabled = habilitado,
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        label = { Text("Peça do catálogo") },
                    )
                    SegmentedButton(
                        selected = !modoCatalogo,
                        onClick = { modoCatalogo = false },
                        enabled = habilitado,
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        label = { Text("Nova peça") },
                    )
                }

                if (modoCatalogo) {
                    RadarCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Selecionar do catálogo", style = MaterialTheme.typography.titleMedium)

                            if (state.catalogoError != null) {
                                ErrorState(
                                    message = state.catalogoError!!,
                                    onRetry = viewModel::recarregarAuxiliares,
                                )
                            } else {
                                LojistaSearchField(
                                    value = buscaCatalogo,
                                    onValueChange = { buscaCatalogo = it },
                                    placeholder = "Filtrar peças disponíveis...",
                                )

                                if (pecasDisponiveis.isEmpty()) {
                                    Text(
                                        text = if (state.pecasCatalogo.isEmpty()) {
                                            "Nenhuma peça disponível no catálogo."
                                        } else {
                                            "Nenhuma peça disponível encontrada para o filtro."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        pecasDisponiveis.take(25).forEach { peca ->
                                            val selecionada = pecaSelecionadaId == peca.id
                                            Surface(
                                                onClick = { if (habilitado) pecaSelecionadaId = peca.id },
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (selecionada) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerLow
                                                },
                                                border = BorderStroke(
                                                    width = if (selecionada) 1.5.dp else 1.dp,
                                                    color = if (selecionada) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.outlineVariant
                                                    },
                                                ),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    RadarAsyncImage(
                                                        rawUrl = peca.fotoPecaUrl,
                                                        contentDescription = peca.nome,
                                                        placeholderIcon = Icons.Default.Build,
                                                        categoryHint = peca.categoria,
                                                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)),
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = peca.nome,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        val info = listOfNotNull(
                                                            peca.categoria,
                                                            peca.sku?.takeIf(String::isNotBlank)?.let { "SKU: $it" },
                                                        ).joinToString(" • ")
                                                        Text(
                                                            text = info,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                    RadioButton(
                                                        selected = selecionada,
                                                        onClick = { if (habilitado) pecaSelecionadaId = peca.id },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                TextButton(
                                    onClick = { modoCatalogo = false },
                                    enabled = habilitado,
                                ) {
                                    Text("Não encontrou? Cadastrar como nova peça")
                                }
                            }
                        }
                    }
                } else {
                    RadarCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Dados da nova peça", style = MaterialTheme.typography.titleMedium)

                            OutlinedTextField(
                                value = nomePeca,
                                onValueChange = { nomePeca = it },
                                label = { Text("Nome da peça *") },
                                singleLine = true,
                                enabled = habilitado,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            CategoriaSelector(
                                selecionada = if (outraCategoria) "Outra categoria" else categoria,
                                categorias = state.categoriasDisponiveis,
                                enabled = habilitado,
                                onSelect = {
                                    categoria = it
                                    outraCategoria = false
                                },
                                onSelectOutra = {
                                    outraCategoria = true
                                },
                            )

                            if (outraCategoria) {
                                OutlinedTextField(
                                    value = novaCategoria,
                                    onValueChange = { novaCategoria = it },
                                    label = { Text("Nome da categoria *") },
                                    singleLine = true,
                                    enabled = habilitado,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedTextField(
                                    value = sku,
                                    onValueChange = { sku = it },
                                    label = { Text("SKU (opcional)") },
                                    singleLine = true,
                                    enabled = habilitado,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = codigoEan,
                                    onValueChange = { codigoEan = it },
                                    label = { Text("EAN (opcional)") },
                                    singleLine = true,
                                    enabled = habilitado,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            OutlinedTextField(
                                value = descricao,
                                onValueChange = { descricao = it },
                                label = { Text("Descrição (opcional)") },
                                minLines = 2,
                                maxLines = 3,
                                enabled = habilitado,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            OutlinedTextField(
                                value = especificacoes,
                                onValueChange = { especificacoes = it },
                                label = { Text("Especificações técnicas (opcional)") },
                                placeholder = { Text("Ex.: Viscosidade: 10W-30 (opcional)") },
                                minLines = 1,
                                maxLines = 3,
                                enabled = habilitado,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    RadarCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Foto da peça", style = MaterialTheme.typography.titleMedium)

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                            ) {
                                RadarAsyncImage(
                                    rawUrl = fotoNovaPeca,
                                    contentDescription = "Foto da nova peça",
                                    placeholderIcon = Icons.Default.Build,
                                    categoryHint = if (outraCategoria) novaCategoria else categoria,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (fotoNovaPeca != null) {
                                    Surface(
                                        onClick = { if (habilitado) fotoNovaPeca = null },
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remover foto",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = "Remover",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                        }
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
                                        erroLocal = "Nenhum seletor de fotos disponível neste dispositivo."
                                    }
                                },
                                onTakePhoto = {
                                    try {
                                        camera.launch(null)
                                    } catch (_: ActivityNotFoundException) {
                                        erroLocal = "Nenhuma câmera disponível neste dispositivo."
                                    }
                                },
                            )
                        }
                    }

                    RadarCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Motos compatíveis", style = MaterialTheme.typography.titleMedium)

                            if (state.modelosError != null) {
                                ErrorState(
                                    message = state.modelosError!!,
                                    onRetry = viewModel::recarregarAuxiliares,
                                )
                            } else {
                                val modelosSelecionados = state.modelosMoto.filter { it.id in modelosIdsSelecionados }
                                if (modelosSelecionados.isEmpty()) {
                                    Text(
                                        text = "Nenhuma moto selecionada (peça universal ou selecione abaixo).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        modelosSelecionados.forEach { modelo ->
                                            InputChip(
                                                selected = true,
                                                onClick = {
                                                    if (habilitado) {
                                                        modelosIdsSelecionados = modelosIdsSelecionados.filterNot { it == modelo.id }
                                                    }
                                                },
                                                label = { Text("${modelo.marca} ${modelo.modelo}") },
                                                trailingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Remover",
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                },
                                            )
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { abrirSeletorModelos = true },
                                    enabled = habilitado,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Default.TwoWheeler, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Selecionar motos compatíveis")
                                }
                            }
                        }
                    }
                }

                // Estoque e Preço
                RadarCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Estoque e preço", style = MaterialTheme.typography.titleMedium)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = quantidadeTexto,
                                onValueChange = { quantidadeTexto = it.filter(Char::isDigit) },
                                label = { Text("Quantidade *") },
                                singleLine = true,
                                enabled = habilitado,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = alertaMinimoTexto,
                                onValueChange = { alertaMinimoTexto = it.filter(Char::isDigit) },
                                label = { Text("Alerta mínimo *") },
                                singleLine = true,
                                enabled = habilitado,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            )
                        }

                        OutlinedTextField(
                            value = precoVendaTexto,
                            onValueChange = { precoVendaTexto = it },
                            label = { Text("Preço de venda (R$) *") },
                            placeholder = { Text("Ex.: 89,90") },
                            singleLine = true,
                            enabled = habilitado,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Já lançar em promoção", style = MaterialTheme.typography.titleSmall)
                            Switch(
                                checked = emPromocao,
                                onCheckedChange = { emPromocao = it },
                                enabled = habilitado,
                            )
                        }

                        AnimatedVisibility(visible = emPromocao) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = precoPromoTexto,
                                    onValueChange = { precoPromoTexto = it },
                                    label = { Text("Preço promocional (R$) *") },
                                    placeholder = { Text("Ex.: 74,90") },
                                    singleLine = true,
                                    enabled = habilitado,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    DatePickerButton(
                                        label = "Início",
                                        isoDate = dataInicioIso,
                                        enabled = habilitado,
                                        onClick = { pickingDateInicio = true },
                                        modifier = Modifier.weight(1f),
                                    )
                                    DatePickerButton(
                                        label = "Término",
                                        isoDate = dataFimIso,
                                        enabled = habilitado,
                                        onClick = { pickingDateInicio = false },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    (erroLocal ?: state.formError)?.let { msg ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                    Button(
                        onClick = ::submit,
                        enabled = habilitado,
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
                        Text(if (state.isMutating) "Publicando…" else "Cadastrar e publicar no Radar")
                    }
                }
            }
        }
    }

    pickingDateInicio?.let { isInicio ->
        LojistaDatePickerDialog(
            initialIsoDate = if (isInicio) dataInicioIso else dataFimIso,
            onDismiss = { pickingDateInicio = null },
            onConfirmIso = { iso ->
                if (isInicio) dataInicioIso = iso else dataFimIso = iso
            },
        )
    }

    if (abrirSeletorModelos) {
        ModelosCompativeisSheet(
            modelos = state.modelosMoto,
            selecionados = modelosIdsSelecionados,
            onToggle = { id ->
                modelosIdsSelecionados = if (id in modelosIdsSelecionados) {
                    modelosIdsSelecionados.filterNot { it == id }
                } else {
                    modelosIdsSelecionados + id
                }
            },
            onDismiss = { abrirSeletorModelos = false },
        )
    }
}

@Composable
internal fun DatePickerButton(
    label: String,
    isoDate: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.CalendarToday,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formatIsoDateBr(isoDate).ifBlank { isoDate },
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoriaSelector(
    selecionada: String,
    categorias: List<String>,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    onSelectOutra: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { expanded = it && enabled },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selecionada,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text("Categoria *") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded && enabled) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { expanded = false },
        ) {
            categorias.forEach { cat ->
                DropdownMenuItem(
                    text = { Text(cat) },
                    onClick = {
                        expanded = false
                        onSelect(cat)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("Outra categoria") },
                onClick = {
                    expanded = false
                    onSelectOutra()
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelosCompativeisSheet(
    modelos: List<br.com.radarpecas.android.core.network.ModeloMotoDto>,
    selecionados: List<Int>,
    onToggle: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var busca by rememberSaveable { mutableStateOf("") }
    val filtrados = remember(modelos, busca) {
        val termo = busca.trim().lowercase()
        modelos.filter { m ->
            termo.isEmpty() ||
                m.marca.lowercase().contains(termo) ||
                m.modelo.lowercase().contains(termo) ||
                m.nomeExibicao.lowercase().contains(termo)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Motos compatíveis", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onDismiss) { Text("Concluir") }
            }
            LojistaSearchField(
                value = busca,
                onValueChange = { busca = it },
                placeholder = "Buscar marca ou modelo...",
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(340.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filtrados, key = { it.id }) { modelo ->
                    val checked = modelo.id in selecionados
                    Surface(
                        onClick = { onToggle(modelo.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (checked) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { onToggle(modelo.id) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${modelo.marca} ${modelo.modelo}", style = MaterialTheme.typography.titleSmall)
                                val faixa = listOfNotNull(modelo.anoInicio, modelo.anoFim)
                                    .takeIf { it.isNotEmpty() }
                                    ?.joinToString("–")
                                if (faixa != null) {
                                    Text(
                                        text = "Anos: $faixa",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (checked) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
