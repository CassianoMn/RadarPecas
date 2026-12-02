package br.com.radarpecas.android.ui.features.lojista

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.core.util.addDaysIsoUtc
import br.com.radarpecas.android.core.util.calcularDescontoPercentual
import br.com.radarpecas.android.core.util.calcularPrecoComDesconto
import br.com.radarpecas.android.core.util.formatCurrencyBrl
import br.com.radarpecas.android.core.util.formatDecimalInput
import br.com.radarpecas.android.core.util.parseDecimalInput
import br.com.radarpecas.android.core.util.todayIsoUtc
import br.com.radarpecas.android.ui.components.DiscountPercentBadge
import br.com.radarpecas.android.ui.components.EmptyState
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RadarCard

private val descontosRapidos = listOf(10, 15, 20, 25, 30, 40)
private val duracoesRapidas = listOf(7 to "7 dias", 15 to "15 dias", 30 to "30 dias")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LojistaOfertaFormScreen(
    estoqueIdInicial: String?,
    viewModel: LojistaViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.limparErrosFormulario()
    }
    BackHandler(enabled = state.isMutating) {}

    val estoqueList = state.estoque
    var selectedEstoqueId by rememberSaveable(estoqueIdInicial) {
        mutableStateOf(
            estoqueIdInicial?.takeIf { id -> estoqueList.any { it.id == id } }
                ?: estoqueList.firstOrNull()?.id,
        )
    }

    LaunchedEffect(estoqueList, estoqueIdInicial) {
        if (selectedEstoqueId == null || estoqueList.none { it.id == selectedEstoqueId }) {
            selectedEstoqueId = estoqueIdInicial?.takeIf { id -> estoqueList.any { it.id == id } }
                ?: estoqueList.firstOrNull()?.id
        }
    }

    val itemSelecionado = remember(estoqueList, selectedEstoqueId) {
        estoqueList.firstOrNull { it.id == selectedEstoqueId }
    }

    var descontoTexto by rememberSaveable(itemSelecionado?.id) {
        val pct = itemSelecionado?.let { item ->
            item.precoPromocional?.let { calcularDescontoPercentual(item.precoVenda, it) }
        }?.takeIf { it > 0 } ?: 20
        mutableStateOf(pct.toString())
    }
    var precoPromoTexto by rememberSaveable(itemSelecionado?.id) {
        val preco = itemSelecionado?.let { item ->
            item.precoPromocional?.takeIf { it > 0.0 && it < item.precoVenda }
                ?: calcularPrecoComDesconto(item.precoVenda, 20)
        } ?: 0.0
        mutableStateOf(if (preco > 0.0) formatDecimalInput(preco) else "")
    }
    var dataInicioIso by rememberSaveable(itemSelecionado?.id) {
        mutableStateOf(itemSelecionado?.dataInicioPromocao?.takeIf(String::isNotBlank) ?: todayIsoUtc())
    }
    var dataFimIso by rememberSaveable(itemSelecionado?.id) {
        mutableStateOf(itemSelecionado?.dataFimPromocao?.takeIf(String::isNotBlank) ?: addDaysIsoUtc(7))
    }
    var pickingDateInicio by remember { mutableStateOf<Boolean?>(null) }
    var erroLocal by remember { mutableStateOf<String?>(null) }
    var menuAberto by remember { mutableStateOf(false) }
    val habilitado = !state.isMutating

    fun aplicarDesconto(pct: Int) {
        val item = itemSelecionado ?: return
        descontoTexto = pct.toString()
        val novoPreco = calcularPrecoComDesconto(item.precoVenda, pct)
        if (novoPreco > 0.0) {
            precoPromoTexto = formatDecimalInput(novoPreco)
        }
    }

    fun submit() {
        val item = itemSelecionado ?: return
        val preco = parseDecimalInput(precoPromoTexto)
        erroLocal = when {
            preco == null || preco <= 0.0 -> "Informe um preço promocional maior que zero."
            preco >= item.precoVenda ->
                "O preço promocional deve ser menor que ${formatCurrencyBrl(item.precoVenda)}."
            dataInicioIso > dataFimIso -> "A data de término não pode ser anterior à data de início."
            else -> null
        }
        if (erroLocal != null || preco == null) return
        viewModel.publicarPromocao(
            estoqueId = item.id,
            precoPromocional = preco,
            dataInicioIso = dataInicioIso,
            dataFimIso = dataFimIso,
            onSuccess = onSaved,
        )
    }

    val noInsets = WindowInsets(0, 0, 0, 0)
    Scaffold(
        contentWindowInsets = noInsets,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                windowInsets = noInsets,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("Configurar oferta") },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !state.isMutating) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
            )
        },
    ) { padding ->
        if (itemSelecionado == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    icon = Icons.Default.LocalOffer,
                    title = "Nenhum produto no estoque",
                    subtitle = "Adicione ao menos uma peça ao seu estoque antes de publicar uma oferta.",
                    actionLabel = "Voltar",
                    onAction = onBack,
                )
            }
            return@Scaffold
        }

        val precoPreview = parseDecimalInput(precoPromoTexto) ?: 0.0
        val descontoPreview = calcularDescontoPercentual(itemSelecionado.precoVenda, precoPreview)
        val economia = (itemSelecionado.precoVenda - precoPreview).coerceAtLeast(0.0)
        val chipColors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            containerColor = MaterialTheme.colorScheme.surface,
        )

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
                // Card 1: Produto em oferta
                RadarCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Produto selecionado", style = MaterialTheme.typography.titleMedium)

                        ExposedDropdownMenuBox(
                            expanded = menuAberto && habilitado,
                            onExpandedChange = { menuAberto = it && habilitado },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = itemSelecionado.nomePeca,
                                onValueChange = {},
                                readOnly = true,
                                enabled = habilitado,
                                label = { Text("Item do estoque") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuAberto && habilitado) },
                                modifier = Modifier
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, habilitado)
                                    .fillMaxWidth(),
                            )
                            ExposedDropdownMenu(
                                expanded = menuAberto && habilitado,
                                onDismissRequest = { menuAberto = false },
                            ) {
                                estoqueList.forEach { item ->
                                    DropdownMenuItem(
                                        text = {
                                            Text("${item.nomePeca} (${formatCurrencyBrl(item.precoVenda)})")
                                        },
                                        onClick = {
                                            selectedEstoqueId = item.id
                                            menuAberto = false
                                        },
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Preço regular: ${formatCurrencyBrl(itemSelecionado.precoVenda)} • Estoque: ${itemSelecionado.quantidadeEstoque} un.",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Card 2: Desconto e Preço Promocional
                RadarCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Desconto e preço", style = MaterialTheme.typography.titleMedium)

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(descontosRapidos) { pct ->
                                FilterChip(
                                    selected = descontoTexto == pct.toString(),
                                    onClick = { aplicarDesconto(pct) },
                                    colors = chipColors,
                                    label = { Text("-$pct%") },
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = descontoTexto,
                                onValueChange = { raw ->
                                    val digits = raw.filter(Char::isDigit)
                                    descontoTexto = digits
                                    val pct = digits.toIntOrNull()
                                    if (pct != null && pct in 1..99) {
                                        val novo = calcularPrecoComDesconto(itemSelecionado.precoVenda, pct)
                                        if (novo > 0.0) precoPromoTexto = formatDecimalInput(novo)
                                    }
                                },
                                label = { Text("Desconto (%)") },
                                singleLine = true,
                                enabled = habilitado,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(0.42f),
                            )
                            OutlinedTextField(
                                value = precoPromoTexto,
                                onValueChange = { raw ->
                                    precoPromoTexto = raw
                                    val valor = parseDecimalInput(raw)
                                    if (valor != null && valor > 0.0 && valor < itemSelecionado.precoVenda) {
                                        val pct = calcularDescontoPercentual(itemSelecionado.precoVenda, valor)
                                        descontoTexto = pct.toString()
                                    }
                                },
                                label = { Text("Preço promocional (R$)") },
                                singleLine = true,
                                enabled = habilitado,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(0.58f),
                            )
                        }
                    }
                }

                // Card 3: Vigência
                RadarCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Vigência da promoção", style = MaterialTheme.typography.titleMedium)

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(duracoesRapidas) { (dias, label) ->
                                val targetFim = addDaysIsoUtc(dias, dataInicioIso)
                                FilterChip(
                                    selected = dataFimIso == targetFim,
                                    onClick = { dataFimIso = targetFim },
                                    colors = chipColors,
                                    label = { Text(label) },
                                )
                            }
                        }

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

                // Card 4: Prévia
                RadarCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    elevation = 0.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Prévia para o motociclista", style = MaterialTheme.typography.labelLarge)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadarAsyncImage(
                                rawUrl = itemSelecionado.fotoPecaUrl,
                                contentDescription = itemSelecionado.nomePeca,
                                placeholderIcon = Icons.Default.Build,
                                categoryHint = itemSelecionado.categoriaPeca,
                                modifier = Modifier.size(60.dp).clip(RoundedCornerShape(12.dp)),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = itemSelecionado.nomePeca,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (precoPreview > 0.0 && precoPreview < itemSelecionado.precoVenda) {
                                        Text(
                                            text = formatCurrencyBrl(precoPreview),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = formatCurrencyBrl(itemSelecionado.precoVenda),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                textDecoration = TextDecoration.LineThrough,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (descontoPreview > 0) {
                                            DiscountPercentBadge(itemSelecionado.precoVenda, precoPreview)
                                        }
                                    } else {
                                        Text(
                                            text = "Informe um preço abaixo de ${formatCurrencyBrl(itemSelecionado.precoVenda)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                                if (economia > 0.0 && precoPreview > 0.0) {
                                    Text(
                                        text = "Economia de ${formatCurrencyBrl(economia)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = FontWeight.SemiBold,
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
                        Text(if (state.isMutating) "Publicando oferta…" else "Publicar oferta")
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
}
