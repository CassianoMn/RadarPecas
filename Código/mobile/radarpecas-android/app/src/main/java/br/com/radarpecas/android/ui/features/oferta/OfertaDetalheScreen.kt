package br.com.radarpecas.android.ui.features.oferta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.core.intent.ExternalIntents
import br.com.radarpecas.android.core.location.GeoPoint
import br.com.radarpecas.android.core.network.GaragemItemDto
import br.com.radarpecas.android.core.network.ModeloMotoDto
import br.com.radarpecas.android.core.network.NetworkModule
import br.com.radarpecas.android.core.network.OfertaDetalheDto
import br.com.radarpecas.android.core.util.buildWhatsAppOfertaMessage
import br.com.radarpecas.android.core.util.formatCurrencyBrl
import br.com.radarpecas.android.core.util.formatDistanceKm
import br.com.radarpecas.android.core.util.formatIsoDateBr
import br.com.radarpecas.android.ui.components.CompatibilidadeBadge
import br.com.radarpecas.android.ui.components.ErrorState
import br.com.radarpecas.android.ui.components.LoadingState
import br.com.radarpecas.android.ui.components.MapPin
import br.com.radarpecas.android.ui.components.OsmMapView
import br.com.radarpecas.android.ui.components.PromoBadge
import br.com.radarpecas.android.ui.components.RadarAsyncImage
import br.com.radarpecas.android.ui.components.RatingBadge
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfertaDetalheScreen(
    viewModel: OfertaDetalheViewModel,
    onBack: () -> Unit,
    onOpenLoja: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val oferta = state.oferta
    val feedback = state.feedbackMessage
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        if (feedback != null) {
            snackbarHostState.showSnackbar(feedback)
            viewModel.consumirFeedback(feedback)
        }
    }

    // O Scaffold da navegação já aplica os insets do sistema.
    val insets = WindowInsets(0, 0, 0, 0)
    Scaffold(
        contentWindowInsets = insets,
        topBar = {
            TopAppBar(
                title = { Text("Detalhes da oferta") },
                windowInsets = insets,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (oferta != null) {
                OfertaAcoes(oferta, state.activeMoto, viewModel)
            }
        },
    ) { innerPadding ->
        val contentModifier = Modifier.fillMaxSize().padding(innerPadding)
        when {
            state.isLoading -> LoadingState(message = "Carregando oferta…", modifier = contentModifier)
            oferta == null -> ErrorState(
                message = state.errorMessage ?: "Não foi possível carregar a oferta.",
                onRetry = viewModel::carregarOferta,
                modifier = contentModifier,
            )
            else -> LazyColumn(
                modifier = contentModifier,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item(key = "peca") { OfertaPeca(oferta, state.compativelComMotoAtiva) }
                oferta.peca.descricao?.takeIf(String::isNotBlank)?.let { descricao ->
                    item(key = "descricao") { OfertaTexto("Descrição", descricao) }
                }
                oferta.peca.especificacoes?.takeIf(String::isNotBlank)?.let { especificacoes ->
                    item(key = "especificacoes") {
                        val texto = remember(especificacoes) { formatarEspecificacoes(especificacoes) }
                        if (texto.isNotBlank()) OfertaTexto("Especificações técnicas", texto)
                    }
                }
                item(key = "compatibilidades") { MotosCompativeis(oferta.compatibilidades) }
                item(key = "loja") { OfertaLoja(oferta, onClick = { onOpenLoja(oferta.loja.id) }) }
            }
        }
    }
}

@Composable
private fun OfertaAcoes(
    oferta: OfertaDetalheDto,
    activeMoto: GaragemItemDto?,
    viewModel: OfertaDetalheViewModel,
) {
    val context = LocalContext.current
    val loja = oferta.loja
    val telefone = loja.telefoneContato?.takeIf(ExternalIntents::hasPhoneNumber)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (telefone != null) {
                Button(
                    onClick = {
                        viewModel.registrarCliqueAssincrono()
                        val motoDescricao = activeMoto?.let { "${it.marca} ${it.modelo} (${it.anoFabricacao})" }
                        val mensagem = buildWhatsAppOfertaMessage(
                            nomePeca = oferta.peca.nome,
                            nomeLoja = loja.nomeFantasia,
                            precoEfetivo = oferta.precoEfetivo,
                            motoDescricao = motoDescricao,
                        )
                        if (!ExternalIntents.openWhatsApp(context, telefone, mensagem)) {
                            viewModel.mostrarFeedback("Não foi possível abrir o WhatsApp.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Confirmar no WhatsApp")
                }
            }
            OutlinedButton(
                onClick = {
                    viewModel.registrarCliqueAssincrono()
                    if (!ExternalIntents.openRoute(context, loja.latitude, loja.longitude, loja.nomeFantasia)) {
                        viewModel.mostrarFeedback("Não foi possível abrir a rota.")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Traçar rota")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfertaPeca(oferta: OfertaDetalheDto, compativelComMotoAtiva: Boolean) {
    val peca = oferta.peca
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RadarAsyncImage(
            rawUrl = peca.fotoPecaUrl,
            contentDescription = peca.nome,
            modifier = Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(20.dp)),
        )
        if (oferta.promocaoAtiva || compativelComMotoAtiva) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (oferta.promocaoAtiva) PromoBadge()
                if (compativelComMotoAtiva) CompatibilidadeBadge()
            }
        }
        Text(peca.categoria, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(peca.nome, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        val sku = peca.sku?.takeIf(String::isNotBlank)
        val ean = peca.codigoEan?.takeIf(String::isNotBlank)
        if (sku != null || ean != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (sku != null) Text("SKU $sku", style = MaterialTheme.typography.bodySmall)
                if (ean != null) Text("EAN $ean", style = MaterialTheme.typography.bodySmall)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = formatCurrencyBrl(oferta.precoEfetivo),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            if (oferta.promocaoAtiva) {
                Text(
                    text = formatCurrencyBrl(oferta.precoVenda),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textDecoration = TextDecoration.LineThrough,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }
        if (oferta.promocaoAtiva) {
            val validade = formatIsoDateBr(oferta.dataFimPromocao)
            if (validade.isNotBlank()) {
                Text(
                    text = "Promoção válida até $validade",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val quantidade = oferta.quantidadeEstoque
        Text(
            text = when {
                quantidade <= 0 -> "Sem estoque"
                quantidade == 1 -> "1 unidade disponível"
                else -> "$quantidade unidades disponíveis"
            },
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun OfertaTexto(titulo: String, texto: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(titulo, style = MaterialTheme.typography.titleMedium)
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MotosCompativeis(motos: List<ModeloMotoDto>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Motos compatíveis", style = MaterialTheme.typography.titleMedium)
        if (motos.isEmpty()) {
            Text(
                text = "Nenhum modelo compatível cadastrado.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                motos.forEach { moto ->
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            text = moto.nomeExibicao.ifBlank { "${moto.marca} ${moto.modelo}" },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfertaLoja(oferta: OfertaDetalheDto, onClick: () -> Unit) {
    val loja = oferta.loja
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Loja", style = MaterialTheme.typography.titleMedium)
        Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RadarAsyncImage(
                        rawUrl = loja.fotoPerfilUrl,
                        contentDescription = null,
                        placeholderIcon = Icons.Default.Storefront,
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(loja.nomeFantasia, style = MaterialTheme.typography.titleMedium)
                        RatingBadge(media = loja.mediaAvaliacao, total = loja.totalAvaliacoes)
                        if (loja.enderecoCompleto.isNotBlank()) {
                            Text(
                                text = loja.enderecoCompleto,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        formatDistanceKm(oferta.distanciaKm ?: loja.distanciaKm)?.let {
                            Text(it, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                TextButton(onClick = onClick, modifier = Modifier.align(Alignment.End)) {
                    Text("Ver loja")
                }
            }
        }
        val ponto = GeoPoint(loja.latitude, loja.longitude, loja.nomeFantasia)
        val pins = remember(loja.id, ponto) {
            listOf(MapPin(loja.id, loja.nomeFantasia, loja.latitude, loja.longitude))
        }
        OsmMapView(
            center = ponto,
            zoom = 15.0,
            pins = pins,
            selectedPinId = loja.id,
            interactive = false,
            modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(16.dp)),
        )
    }
}

private fun formatarEspecificacoes(texto: String): String {
    val objeto = try {
        NetworkModule.json.parseToJsonElement(texto) as? JsonObject
    } catch (_: SerializationException) {
        null
    } ?: return texto

    val ptBr = Locale.forLanguageTag("pt-BR")
    return objeto.entries.joinToString("\n") { (chave, valor) ->
        val rotulo = chave.replace('_', ' ').replaceFirstChar { it.titlecase(ptBr) }
        val conteudo = (valor as? JsonPrimitive)?.content ?: valor.toString()
        "$rotulo · $conteudo"
    }
}
