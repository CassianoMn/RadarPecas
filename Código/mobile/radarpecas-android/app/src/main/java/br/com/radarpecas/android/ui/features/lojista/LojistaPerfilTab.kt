package br.com.radarpecas.android.ui.features.lojista

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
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
import br.com.radarpecas.android.core.network.LocalizacaoSugestaoDto
import br.com.radarpecas.android.core.network.LojaDto
import br.com.radarpecas.android.core.util.HorarioDia
import br.com.radarpecas.android.core.util.ImageEncoder
import br.com.radarpecas.android.core.util.parseHorariosEditor
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RadarCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Locale

private const val MAX_GALERIA_FOTOS = 12

private data class TimeEditorTarget(
    val dayIndex: Int,
    val isOpening: Boolean,
    val currentValue: String,
)

@Composable
fun LojistaPerfilTab(
    loja: LojaDto,
    state: LojistaUiState,
    onBuscarSugestoes: (String) -> Unit,
    onLimparSugestoes: () -> Unit,
    onSalvarPerfil: (
        nomeFantasia: String,
        cnpj: String?,
        telefone: String?,
        emailContato: String?,
        enderecoCompleto: String,
        coordenadasSelecionadas: Pair<Double, Double>?,
        horarios: List<HorarioDia>,
        fotoPerfilUrl: String?,
        galeriaFotosUrls: List<String>,
        ativa: Boolean,
        onSuccess: () -> Unit,
    ) -> Unit,
    onDesativarLoja: () -> Unit = {},
    onReativarLoja: () -> Unit = {},
    onExcluirLoja: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var nomeFantasia by rememberSaveable(loja.id) { mutableStateOf(loja.nomeFantasia) }
    var cnpj by rememberSaveable(loja.id) { mutableStateOf(loja.cnpj.orEmpty()) }
    var telefone by rememberSaveable(loja.id) { mutableStateOf(loja.telefoneContato.orEmpty()) }
    var emailContato by rememberSaveable(loja.id) { mutableStateOf(loja.emailContato.orEmpty()) }
    var endereco by rememberSaveable(loja.id) { mutableStateOf(loja.enderecoCompleto) }
    var coordenadasSelecionadas by remember(loja.id) { mutableStateOf<Pair<Double, Double>?>(null) }
    var ativa by rememberSaveable(loja.id) { mutableStateOf(loja.ativa) }
    var fotoPerfil by remember(loja.id) { mutableStateOf(loja.fotoPerfilUrl) }
    var galeriaFotos by remember(loja.id) {
        mutableStateOf(loja.galeriaFotosUrls.orEmpty().filter(String::isNotBlank))
    }
    var horarios by remember(loja.id) { mutableStateOf(parseHorariosEditor(loja.horariosFuncionamento)) }

    var isEncoding by remember { mutableStateOf(false) }
    var erroImagem by remember { mutableStateOf<String?>(null) }
    var pickerTarget by rememberSaveable(loja.id) { mutableStateOf<String?>(null) }
    var timeTarget by remember { mutableStateOf<TimeEditorTarget?>(null) }
    var confirmarDesativar by rememberSaveable(loja.id) { mutableStateOf(false) }
    var confirmarExcluir by rememberSaveable(loja.id) { mutableStateOf(false) }

    LaunchedEffect(loja) {
        if (!state.isMutating) {
            nomeFantasia = loja.nomeFantasia
            cnpj = loja.cnpj.orEmpty()
            telefone = loja.telefoneContato.orEmpty()
            emailContato = loja.emailContato.orEmpty()
            endereco = loja.enderecoCompleto
            coordenadasSelecionadas = null
            ativa = loja.ativa
            fotoPerfil = loja.fotoPerfilUrl
            galeriaFotos = loja.galeriaFotosUrls.orEmpty().filter(String::isNotBlank)
            horarios = parseHorariosEditor(loja.horariosFuncionamento)
        }
    }

    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val habilitado = !state.isMutating && !isEncoding

    fun processarImagem(destino: String, encode: suspend () -> String) {
        isEncoding = true
        erroImagem = null
        scope.launch {
            try {
                val encoded = encode()
                if (destino == "perfil") {
                    fotoPerfil = encoded
                } else if (galeriaFotos.size < MAX_GALERIA_FOTOS) {
                    galeriaFotos = galeriaFotos + encoded
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                erroImagem = "Não foi possível processar a imagem selecionada."
            } finally {
                isEncoding = false
            }
        }
    }

    val galeriaLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val destino = pickerTarget ?: return@rememberLauncherForActivityResult
        if (uri != null) processarImagem(destino) { ImageEncoder.encode(uri, resolver) }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        val destino = pickerTarget ?: return@rememberLauncherForActivityResult
        if (bitmap != null) processarImagem(destino) { ImageEncoder.encode(bitmap) }
    }

    fun abrirGaleria(destino: String) {
        pickerTarget = destino
        try {
            galeriaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (_: ActivityNotFoundException) {
            erroImagem = "Nenhum seletor de fotos disponível neste dispositivo."
        }
    }

    fun abrirCamera(destino: String) {
        pickerTarget = destino
        try {
            cameraLauncher.launch(null)
        } catch (_: ActivityNotFoundException) {
            erroImagem = "Nenhuma câmera disponível neste dispositivo."
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Card 1: Foto de perfil e status
        item(key = "foto-perfil") {
            RadarCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Identidade da loja", style = MaterialTheme.typography.titleMedium)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(RoundedCornerShape(18.dp)),
                        ) {
                            RadarAsyncImage(
                                rawUrl = fotoPerfil,
                                contentDescription = "Foto da loja",
                                placeholderIcon = Icons.Default.Storefront,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Foto de perfil da loja",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "Exibida no mapa e nos detalhes da loja.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!fotoPerfil.isNullOrBlank()) {
                                TextButton(
                                    onClick = { if (habilitado) fotoPerfil = null },
                                    contentPadding = PaddingValues(0.dp),
                                ) {
                                    Text("Remover foto", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    LojistaImagePickerRow(
                        enabled = habilitado,
                        isEncoding = isEncoding,
                        onPickGallery = { abrirGaleria("perfil") },
                        onTakePhoto = { abrirCamera("perfil") },
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Loja visível no Radar", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (ativa) "Aparecendo para motociclistas" else "Pausada nas buscas públicas",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = ativa,
                            onCheckedChange = { ativa = it },
                            enabled = habilitado,
                        )
                    }
                }
            }
        }

        // Card 2: Dados cadastrais e endereço com autocomplete
        item(key = "dados-loja") {
            RadarCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Dados e localização", style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = nomeFantasia,
                        onValueChange = { nomeFantasia = it },
                        label = { Text("Nome Fantasia *") },
                        leadingIcon = { Icon(Icons.Default.Storefront, contentDescription = null) },
                        singleLine = true,
                        enabled = habilitado,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = cnpj,
                        onValueChange = { cnpj = it },
                        label = { Text("CNPJ (opcional)") },
                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                        singleLine = true,
                        enabled = habilitado,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = telefone,
                        onValueChange = { telefone = it },
                        label = { Text("Telefone / WhatsApp") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        singleLine = true,
                        enabled = habilitado,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = emailContato,
                        onValueChange = { emailContato = it },
                        label = { Text("E-mail de contato") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        singleLine = true,
                        enabled = habilitado,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = endereco,
                        onValueChange = {
                            endereco = it
                            coordenadasSelecionadas = null
                            onBuscarSugestoes(it)
                        },
                        label = { Text("Endereço completo *") },
                        leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                        trailingIcon = {
                            if (state.isBuscandoEndereco) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            }
                        },
                        minLines = 2,
                        maxLines = 3,
                        enabled = habilitado,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (state.sugestoesEndereco.isNotEmpty()) {
                        EnderecoSugestoesCard(
                            sugestoes = state.sugestoesEndereco,
                            onSelect = { sug ->
                                endereco = sug.nomeFormatadoPadrao?.takeIf(String::isNotBlank) ?: sug.displayName
                                coordenadasSelecionadas = sug.latitude to sug.longitude
                                onLimparSugestoes()
                            },
                        )
                    }
                }
            }
        }

        // Card 3: Galeria de fotos
        item(key = "galeria") {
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
                        Text("Galeria da loja", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${galeriaFotos.size}/$MAX_GALERIA_FOTOS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (galeriaFotos.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(galeriaFotos) { index, url ->
                                Box(
                                    modifier = Modifier
                                        .size(width = 120.dp, height = 88.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                ) {
                                    RadarAsyncImage(
                                        rawUrl = url,
                                        contentDescription = "Foto ${index + 1} da loja",
                                        placeholderIcon = Icons.Default.Storefront,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Surface(
                                        onClick = {
                                            if (habilitado) {
                                                galeriaFotos = galeriaFotos.filterIndexed { i, _ -> i != index }
                                            }
                                        },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(24.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remover foto",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Adicione até $MAX_GALERIA_FOTOS fotos da fachada e oficina.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (galeriaFotos.size < MAX_GALERIA_FOTOS) {
                        LojistaImagePickerRow(
                            enabled = habilitado,
                            isEncoding = isEncoding,
                            onPickGallery = { abrirGaleria("galeria") },
                            onTakePhoto = { abrirCamera("galeria") },
                        )
                    }

                    if (isEncoding) {
                        Text(
                            text = "Preparando imagem…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    erroImagem?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        // Card 4: Horários de funcionamento
        item(key = "horarios") {
            RadarCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Horários de funcionamento", style = MaterialTheme.typography.titleMedium)
                    horarios.forEachIndexed { idx, dia ->
                        HorarioDiaRow(
                            horario = dia,
                            enabled = habilitado,
                            onToggleFechado = { fechado ->
                                horarios = horarios.mapIndexed { i, item ->
                                    if (i == idx) item.copy(fechado = fechado) else item
                                }
                            },
                            onClickAbre = {
                                timeTarget = TimeEditorTarget(idx, isOpening = true, currentValue = dia.abre)
                            },
                            onClickFecha = {
                                timeTarget = TimeEditorTarget(idx, isOpening = false, currentValue = dia.fecha)
                            },
                        )
                        if (idx < horarios.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }

        item(key = "salvar") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.formError?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Button(
                    onClick = {
                        onSalvarPerfil(
                            nomeFantasia,
                            cnpj,
                            telefone,
                            emailContato,
                            endereco,
                            coordenadasSelecionadas,
                            horarios,
                            fotoPerfil,
                            galeriaFotos,
                            ativa,
                        ) {
                            coordenadasSelecionadas = null
                        }
                    },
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
                    Text(if (state.isMutating) "Salvando perfil…" else "Salvar perfil da loja")
                }
            }
        }

        // Card 5: Zona de risco (Desativação / Exclusão da loja)
        item(key = "zona-risco") {
            RadarCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Gerenciamento da loja",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = if (loja.ativa) {
                            "Pause a exibição pública temporariamente ou exclua a loja e todo o seu estoque em definitivo."
                        } else {
                            "Sua loja está desativada nas buscas públicas. Você pode reativá-la ou excluí-la definitivamente."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (loja.ativa) {
                        OutlinedButton(
                            onClick = { confirmarDesativar = true },
                            enabled = habilitado,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Desativar loja")
                        }
                    } else {
                        Button(
                            onClick = onReativarLoja,
                            enabled = habilitado,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Reativar loja")
                        }
                    }

                    OutlinedButton(
                        onClick = { confirmarExcluir = true },
                        enabled = habilitado,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Excluir loja permanentemente")
                    }
                }
            }
        }
    }

    if (confirmarDesativar) {
        AlertDialog(
            onDismissRequest = { if (!state.isMutating) confirmarDesativar = false },
            title = { Text("Desativar loja?") },
            text = {
                Text("A loja \"${loja.nomeFantasia}\" deixará de aparecer no mapa e nas buscas públicas, mantendo seu estoque e avaliações.")
            },
            confirmButton = {
                TextButton(
                    enabled = !state.isMutating,
                    onClick = {
                        confirmarDesativar = false
                        onDesativarLoja()
                    },
                ) {
                    Text("Desativar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !state.isMutating,
                    onClick = { confirmarDesativar = false },
                ) { Text("Cancelar") }
            },
        )
    }

    if (confirmarExcluir) {
        AlertDialog(
            onDismissRequest = { if (!state.isMutating) confirmarExcluir = false },
            title = { Text("Excluir loja permanentemente?") },
            text = {
                Text("A loja \"${loja.nomeFantasia}\", todo o estoque, promoções, métricas e avaliações serão removidos em definitivo. Sua conta de usuário permanecerá ativa.")
            },
            confirmButton = {
                TextButton(
                    enabled = !state.isMutating,
                    onClick = {
                        confirmarExcluir = false
                        onExcluirLoja()
                    },
                ) {
                    Text("Excluir definitivamente", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !state.isMutating,
                    onClick = { confirmarExcluir = false },
                ) { Text("Cancelar") }
            },
        )
    }

    timeTarget?.let { target ->
        LojistaTimePickerDialog(
            initialTime = target.currentValue,
            title = if (target.isOpening) "Horário de abertura" else "Horário de fechamento",
            onDismiss = { timeTarget = null },
            onConfirm = { newTime ->
                horarios = horarios.mapIndexed { idx, item ->
                    if (idx == target.dayIndex) {
                        if (target.isOpening) item.copy(abre = newTime) else item.copy(fecha = newTime)
                    } else {
                        item
                    }
                }
                timeTarget = null
            },
        )
    }
}

@Composable
internal fun EnderecoSugestoesCard(
    sugestoes: List<LocalizacaoSugestaoDto>,
    onSelect: (LocalizacaoSugestaoDto) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            sugestoes.take(5).forEachIndexed { index, sug ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(sug) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sug.titulo.ifBlank { sug.displayName },
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val sub = sug.subtitulo ?: sug.displayName
                        if (sub.isNotBlank()) {
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (index < minOf(sugestoes.size, 5) - 1) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun HorarioDiaRow(
    horario: HorarioDia,
    enabled: Boolean,
    onToggleFechado: (Boolean) -> Unit,
    onClickAbre: () -> Unit,
    onClickFecha: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = horario.dia,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (horario.fechado) "Fechado" else "Aberto",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (horario.fechado) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
                Switch(
                    checked = !horario.fechado,
                    onCheckedChange = { aberto -> onToggleFechado(!aberto) },
                    enabled = enabled,
                )
            }
        }
        if (!horario.fechado) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TimePillButton(
                    label = "Abre",
                    value = horario.abre,
                    enabled = enabled,
                    onClick = onClickAbre,
                    modifier = Modifier.weight(1f),
                )
                TimePillButton(
                    label = "Fecha",
                    value = horario.fecha,
                    enabled = enabled,
                    onClick = onClickFecha,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TimePillButton(
    label: String,
    value: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.AccessTime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "$label: $value",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LojistaTimePickerDialog(
    initialTime: String,
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val parts = initialTime.split(":")
    val initialHour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
    val initialMinute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    val pickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TimePicker(state = pickerState)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val formatted = String.format(
                        Locale.ROOT,
                        "%02d:%02d",
                        pickerState.hour,
                        pickerState.minute,
                    )
                    onConfirm(formatted)
                },
            ) {
                Text("Confirmar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    )
}
