package br.com.radarpecas.android.ui.features.garagem

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Button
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.core.network.GaragemItemDto
import br.com.radarpecas.android.core.util.ImageEncoder
import br.com.radarpecas.android.core.util.limitesAnoMoto
import br.com.radarpecas.android.ui.components.ErrorState
import br.com.radarpecas.android.ui.components.LoadingState
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RadarCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MotoFormScreen(
    motoId: String?,
    viewModel: GaragemViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val moto = motoId?.let(viewModel::obterMotoLocal)

    LaunchedEffect(motoId, state.isAuthenticated) {
        viewModel.limparErroFormulario()
        if (motoId == null && state.isAuthenticated) viewModel.carregarMarcas()
    }
    BackHandler(enabled = state.isSaving) {}

    val noInsets = WindowInsets(0, 0, 0, 0)
    Scaffold(
        contentWindowInsets = noInsets,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                windowInsets = noInsets,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                title = { Text(if (motoId == null) "Nova motocicleta" else "Editar motocicleta") },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !state.isSaving) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
            )
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) {
            when {
                !state.isAuthenticated -> Text(
                    "Entre na sua conta para gerenciar suas motos.",
                    modifier = Modifier.padding(20.dp),
                )
                motoId != null && moto == null -> {
                    if (state.isLoading) {
                        LoadingState("Carregando motocicleta…", modifier = Modifier.align(Alignment.Center))
                    } else {
                        val mensagem = state.errorMessage
                        if (mensagem != null) {
                            ErrorState(mensagem, onRetry = viewModel::carregarGaragem)
                        } else {
                            Text("Motocicleta não encontrada na sua garagem.", modifier = Modifier.padding(20.dp))
                        }
                    }
                }
                else -> MotoForm(moto, state, viewModel, onSaved)
            }
        }
    }
}

@Composable
private fun MotoForm(
    moto: GaragemItemDto?,
    state: GaragemUiState,
    viewModel: GaragemViewModel,
    onSaved: () -> Unit,
) {
    var marcaSelecionada by rememberSaveable(moto?.id) { mutableStateOf("") }
    var outraMarca by rememberSaveable(moto?.id) { mutableStateOf(false) }
    var novaMarca by rememberSaveable(moto?.id) { mutableStateOf("") }
    var modeloId by rememberSaveable(moto?.id) { mutableStateOf<Int?>(null) }
    var outroModelo by rememberSaveable(moto?.id) { mutableStateOf(false) }
    var novoModelo by rememberSaveable(moto?.id) { mutableStateOf("") }
    var anoSelecionado by rememberSaveable(moto?.id) { mutableStateOf(moto?.anoFabricacao) }
    var apelido by rememberSaveable(moto?.id) { mutableStateOf(moto?.apelido.orEmpty()) }
    var erroLocal by remember(moto?.id) { mutableStateOf<String?>(null) }
    var fotoRemovida by rememberSaveable(moto?.id) { mutableStateOf(false) }
    var novaFoto by remember(moto?.id) { mutableStateOf<String?>(null) }
    val foto = novaFoto ?: moto?.fotoMotoUrl.takeUnless { fotoRemovida }

    val scope = rememberCoroutineScope()
    val resolver = LocalContext.current.contentResolver
    var isEncoding by remember { mutableStateOf(false) }
    val habilitado = !state.isSaving && state.deletingId == null && !isEncoding

    fun processarFoto(encode: suspend () -> String) {
        isEncoding = true
        erroLocal = null
        scope.launch {
            try {
                novaFoto = encode()
                fotoRemovida = false
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                erroLocal = "Não foi possível preparar a foto. Escolha outra imagem ou tente novamente."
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

    if (moto == null) {
        LaunchedEffect(marcaSelecionada) { viewModel.carregarModelos(marcaSelecionada) }
    }
    val modelosDaMarca = state.modelos.filter { it.marca.equals(marcaSelecionada, ignoreCase = true) }
    val modelo = modelosDaMarca.firstOrNull { it.id == modeloId }
    val (anoMinimo, anoMaximo) = limitesAnoMoto(
        moto?.anoInicio ?: modelo?.anoInicio,
        moto?.anoFim ?: modelo?.anoFim,
    )
    val anos = remember(anoMinimo, anoMaximo) { anoMaximo downTo anoMinimo }
    val ano = anoSelecionado?.takeIf { it in anos }

    fun submitForm() {
        val marca = if (outraMarca) novaMarca.trim() else marcaSelecionada
        erroLocal = when {
            moto == null && marca.isBlank() -> "Selecione ou informe a marca da moto."
            moto == null && marca.length > 50 -> "A marca deve ter até 50 caracteres."
            moto == null && modelo == null && (!outroModelo || novoModelo.isBlank()) ->
                "Selecione ou informe o modelo da moto."
            moto == null && outroModelo && novoModelo.trim().length > 100 ->
                "O modelo deve ter até 100 caracteres."
            ano == null -> "Selecione um ano de fabricação entre $anoMinimo e $anoMaximo."
            apelido.trim().length > 50 -> "O apelido deve ter até 50 caracteres."
            else -> null
        }
        if (erroLocal != null || ano == null) return
        val apelidoOpcional = apelido.trim().takeIf(String::isNotBlank)
        if (moto == null) {
            viewModel.salvarNovaMoto(
                marcaSelecionada = marcaSelecionada,
                novaMarca = novaMarca.takeIf { outraMarca }.orEmpty(),
                modeloIdSelecionado = modelo?.id,
                novoModelo = novoModelo,
                anoFabricacao = ano,
                apelido = apelidoOpcional,
                fotoDataUri = foto,
                onSuccess = onSaved,
            )
        } else {
            viewModel.atualizarMotoExistente(moto.id, ano, apelidoOpcional, foto, onSaved)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Card 1: Dados da motocicleta
            RadarCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Dados da motocicleta", style = MaterialTheme.typography.titleMedium)

                    if (moto != null) {
                        OutlinedTextField(
                            value = moto.marca,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Marca") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = moto.modelo,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Modelo") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        SeletorMoto(
                            label = "Marca",
                            valor = if (outraMarca) "Outra marca" else marcaSelecionada,
                            opcoes = state.marcas,
                            textoOpcao = { it },
                            habilitado = habilitado,
                            opcaoExtra = "Outra marca",
                            onSelect = {
                                if (outraMarca || marcaSelecionada != it) {
                                    marcaSelecionada = it
                                    outraMarca = false
                                    modeloId = null
                                    outroModelo = false
                                }
                            },
                            onSelectExtra = {
                                marcaSelecionada = ""
                                outraMarca = true
                                modeloId = null
                                outroModelo = true
                            },
                        )
                        if (outraMarca) {
                            OutlinedTextField(
                                value = novaMarca,
                                onValueChange = { novaMarca = it },
                                label = { Text("Nome da marca") },
                                singleLine = true,
                                enabled = habilitado,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        SeletorMoto(
                            label = "Modelo",
                            valor = if (outroModelo) "Outro modelo" else modelo?.modelo.orEmpty(),
                            opcoes = modelosDaMarca,
                            textoOpcao = { it.modelo },
                            habilitado = habilitado && marcaSelecionada.isNotBlank() && !state.isLoadingModelos,
                            opcaoExtra = "Outro modelo",
                            onSelect = {
                                modeloId = it.id
                                outroModelo = false
                            },
                            onSelectExtra = {
                                modeloId = null
                                outroModelo = true
                            },
                        )
                        if (state.isLoadingModelos) {
                            Text(
                                text = "Carregando modelos…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (outroModelo) {
                            OutlinedTextField(
                                value = novoModelo,
                                onValueChange = { novoModelo = it },
                                label = { Text("Nome do modelo") },
                                singleLine = true,
                                enabled = habilitado,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    SeletorMoto(
                        label = "Ano de fabricação",
                        valor = ano?.toString().orEmpty(),
                        opcoes = anos,
                        textoOpcao = Int::toString,
                        habilitado = habilitado,
                        onSelect = { anoSelecionado = it },
                    )

                    OutlinedTextField(
                        value = apelido,
                        onValueChange = { apelido = it },
                        label = { Text("Apelido (opcional)") },
                        placeholder = { Text("Ex.: Titan do dia a dia") },
                        singleLine = true,
                        enabled = habilitado,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Card 2: Foto da motocicleta
            RadarCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Foto da motocicleta", style = MaterialTheme.typography.titleMedium)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(185.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    ) {
                        RadarAsyncImage(
                            rawUrl = foto,
                            contentDescription = "Prévia da foto da moto",
                            placeholderIcon = Icons.Default.TwoWheeler,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (foto != null) {
                            Surface(
                                onClick = {
                                    if (habilitado) {
                                        novaFoto = null
                                        fotoRemovida = true
                                    }
                                },
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            enabled = habilitado,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(44.dp),
                            onClick = {
                                try {
                                    galeria.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                } catch (_: ActivityNotFoundException) {
                                    erroLocal = "Nenhum seletor de fotos está disponível neste dispositivo."
                                }
                            },
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Galeria")
                        }
                        FilledTonalButton(
                            enabled = habilitado,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(44.dp),
                            onClick = {
                                try {
                                    camera.launch(null)
                                } catch (_: ActivityNotFoundException) {
                                    erroLocal = "Nenhum aplicativo de câmera está disponível neste dispositivo."
                                }
                            },
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Câmera")
                        }
                    }

                    if (isEncoding) {
                        Text(
                            text = "Preparando imagem…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            (erroLocal ?: state.formError)?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        // Rodapé fixo com botão Salvar sempre acessível
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Surface(color = MaterialTheme.colorScheme.surface) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Button(
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    enabled = habilitado,
                    shape = RoundedCornerShape(14.dp),
                    onClick = ::submitForm,
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(end = 8.dp).size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                    }
                    Text(if (state.isSaving) "Salvando…" else "Salvar motocicleta")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> SeletorMoto(
    label: String,
    valor: String,
    opcoes: Iterable<T>,
    textoOpcao: (T) -> String,
    habilitado: Boolean,
    onSelect: (T) -> Unit,
    opcaoExtra: String? = null,
    onSelectExtra: () -> Unit = {},
) {
    var expandido by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expandido && habilitado,
        onExpandedChange = { expandido = it && habilitado },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = valor,
            onValueChange = {},
            readOnly = true,
            enabled = habilitado,
            label = { Text(label) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandido && habilitado) },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, habilitado).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expandido && habilitado, onDismissRequest = { expandido = false }) {
            if (opcaoExtra != null) {
                DropdownMenuItem(
                    text = { Text(opcaoExtra) },
                    onClick = {
                        expandido = false
                        onSelectExtra()
                    },
                )
            }
            for (opcao in opcoes) {
                DropdownMenuItem(
                    text = { Text(textoOpcao(opcao)) },
                    onClick = {
                        expandido = false
                        onSelect(opcao)
                    },
                )
            }
        }
    }
}
