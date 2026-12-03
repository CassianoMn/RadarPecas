package br.com.radarpecas.android.ui.features.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.BuildConfig
import br.com.radarpecas.android.core.auth.AuthSession
import br.com.radarpecas.android.ui.components.ActiveMotoBanner
import br.com.radarpecas.android.ui.components.RadarBrandMark
import br.com.radarpecas.android.ui.components.RadarCard
import br.com.radarpecas.android.ui.components.RadarTopHeader
import br.com.radarpecas.android.ui.theme.RadarPrimary
import br.com.radarpecas.android.ui.theme.RadarPrimaryDark

@Composable
fun PerfilScreen(
    viewModel: AuthViewModel,
    onOpenLogin: () -> Unit,
    onOpenCadastro: () -> Unit,
    onOpenGaragem: () -> Unit,
    onOpenLojista: (() -> Unit)? = null,
    onReplayWelcome: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val session = state.session

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RadarTopHeader(
            title = "Perfil",
            subtitle = if (session == null) "Sua conta no RadarPeças" else "Gerencie seus dados e preferências",
        )

        if (session == null) {
            RadarCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadarBrandMark(size = 68.dp, iconSize = 34.dp)
                    Text(
                        text = "Boas-vindas ao RadarPeças",
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Entre na sua conta para salvar motocicletas na Garagem Virtual, avaliar lojas e agilizar suas buscas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(2.dp))
                    Button(
                        onClick = onOpenLogin,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Text("Entrar")
                    }
                    FilledTonalButton(
                        onClick = onOpenCadastro,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("Criar conta gratuita")
                    }
                }
            }

            LgpdPrivacyCard()

            if (onReplayWelcome != null) {
                TextButton(
                    onClick = onReplayWelcome,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text("Ver apresentação do RadarPeças")
                }
            }

            Text(
                text = "RadarPeças Android • Versão ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            )
        } else {
            key(session.userId) {
                PerfilAutenticado(session, state, viewModel, onOpenGaragem, onOpenLojista, onReplayWelcome)
            }
        }
    }
}

@Composable
private fun LgpdPrivacyCard() {
    RadarCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Privacidade e LGPD", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Seus tokens ficam criptografados no Android Keystore. Coordenadas do GPS são usadas apenas em memória para ordenar lojas e peças por proximidade.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PerfilAutenticado(
    session: AuthSession,
    state: AuthUiState,
    viewModel: AuthViewModel,
    onOpenGaragem: () -> Unit,
    onOpenLojista: (() -> Unit)? = null,
    onReplayWelcome: (() -> Unit)? = null,
) {
    val profile = state.profile?.takeIf { it.id == session.userId }
    val nome = profile?.nome ?: session.nome
    val email = profile?.email ?: session.email
    val tipo = profile?.tipoUsuario ?: session.tipoUsuario
    val loja = profile?.nomeLoja ?: session.nomeLoja
    var confirmarSaida by rememberSaveable { mutableStateOf(false) }
    var confirmarExclusao by rememberSaveable { mutableStateOf(false) }
    var senhaExclusao by remember { mutableStateOf("") }
    var erroExclusao by remember { mutableStateOf<String?>(null) }

    PerfilCabecalhoCard(nome, email, tipo, loja)

    if (tipo.equals("LOJISTA", ignoreCase = true) && onOpenLojista != null) {
        PainelLojistaAtalhoCard(nomeLoja = loja, onClick = onOpenLojista)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Garagem Virtual", style = MaterialTheme.typography.titleMedium)
        ActiveMotoBanner(
            moto = state.activeMoto,
            filtroAtivo = state.activeMoto != null,
            onToggleFiltro = null,
            onOpenGaragem = onOpenGaragem,
        )
    }

    EditorPerfil(nome, email, state, viewModel)

    OutlinedButton(
        onClick = { confirmarSaida = true },
        enabled = !state.isSubmitting,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth().height(48.dp),
    ) {
        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Sair da conta")
    }

    TextButton(
        onClick = {
            viewModel.limparMensagens()
            senhaExclusao = ""
            erroExclusao = null
            confirmarExclusao = true
        },
        enabled = !state.isSubmitting,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Excluir minha conta (LGPD)")
    }

    if (onReplayWelcome != null) {
        TextButton(
            onClick = onReplayWelcome,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Rever apresentação do RadarPeças")
        }
    }

    Text(
        text = "RadarPeças Android • Versão ${BuildConfig.VERSION_NAME}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    )

    if (confirmarSaida) {
        AlertDialog(
            onDismissRequest = { confirmarSaida = false },
            title = { Text("Sair da conta?") },
            text = { Text("Você precisará entrar novamente para acessar seu perfil e sua garagem.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarSaida = false
                    viewModel.logout()
                }) { Text("Sair", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmarSaida = false }) { Text("Cancelar") } },
        )
    }

    if (confirmarExclusao) {
        AlertDialog(
            onDismissRequest = {
                if (!state.isSubmitting) {
                    confirmarExclusao = false
                    senhaExclusao = ""
                    erroExclusao = null
                    viewModel.limparMensagens()
                }
            },
            title = { Text("Excluir conta permanentemente?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = buildString {
                            append("Em conformidade com a LGPD, seus dados pessoais, garagem e avaliações serão removidos em definitivo.")
                            if (tipo.equals("LOJISTA", ignoreCase = true)) {
                                append(" Sua loja vinculada, estoque e métricas também serão excluídos.")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    AuthPasswordField(
                        label = "Confirme sua senha atual",
                        value = senhaExclusao,
                        onValueChange = {
                            senhaExclusao = it
                            erroExclusao = null
                        },
                        enabled = !state.isSubmitting,
                        imeAction = ImeAction.Done,
                    )
                    AuthError(erroExclusao ?: state.errorMessage)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !state.isSubmitting,
                    onClick = {
                        if (senhaExclusao.isBlank()) {
                            erroExclusao = "Informe sua senha atual para confirmar."
                        } else {
                            viewModel.excluirConta(senhaExclusao) {
                                confirmarExclusao = false
                                senhaExclusao = ""
                                erroExclusao = null
                            }
                        }
                    },
                ) {
                    Text(
                        text = if (state.isSubmitting) "Excluindo…" else "Excluir conta",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !state.isSubmitting,
                    onClick = {
                        confirmarExclusao = false
                        senhaExclusao = ""
                        erroExclusao = null
                        viewModel.limparMensagens()
                    },
                ) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun PainelLojistaAtalhoCard(
    nomeLoja: String?,
    onClick: () -> Unit,
) {
    RadarCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        elevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Storefront,
                        contentDescription = null,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Painel do Lojista",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (!nomeLoja.isNullOrBlank()) {
                        "Gerencie $nomeLoja, estoque e ofertas"
                    } else {
                        "Gerencie estoque, ofertas e dados da loja"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun PerfilCabecalhoCard(nome: String, email: String, tipo: String, loja: String?) {
    val iniciais = nome.split(' ').filter(String::isNotBlank).take(2)
        .joinToString("") { it.first().uppercase() }.ifEmpty { email.take(1).uppercase() }
    val tipoLegivel = if (tipo.equals("LOJISTA", ignoreCase = true)) "Lojista" else "Motociclista"

    RadarCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(colors = listOf(RadarPrimary, RadarPrimaryDark))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = iniciais,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = nome,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Text(
                            text = tipoLegivel,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    if (tipo == "LOJISTA" && !loja.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = loja,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorPerfil(
    nome: String,
    email: String,
    state: AuthUiState,
    viewModel: AuthViewModel,
) {
    var nomeEditado by rememberSaveable { mutableStateOf<String?>(null) }
    var emailEditado by rememberSaveable { mutableStateOf<String?>(null) }
    var trocarSenha by rememberSaveable { mutableStateOf(false) }
    var senhaAtual by remember { mutableStateOf("") }
    var novaSenha by remember { mutableStateOf("") }
    var confirmacao by remember { mutableStateOf("") }
    var erroLocal by remember { mutableStateOf<String?>(null) }
    val habilitado = !state.isSubmitting && !state.isLoadingProfile
    val nomeFormulario = nomeEditado ?: nome
    val emailFormulario = emailEditado ?: email

    fun fecharTrocaSenha() {
        trocarSenha = false
        senhaAtual = ""
        novaSenha = ""
        confirmacao = ""
    }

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
                Text("Dados da conta", style = MaterialTheme.typography.titleMedium)
                if (state.isLoadingProfile) {
                    Text(
                        text = "Sincronizando…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            AuthTextField(
                label = "Nome",
                value = nomeFormulario,
                onValueChange = { nomeEditado = it },
                enabled = habilitado,
                leadingIcon = Icons.Default.Person,
            )
            AuthTextField(
                label = "E-mail",
                value = emailFormulario,
                onValueChange = { emailEditado = it },
                enabled = habilitado,
                keyboardType = KeyboardType.Email,
                leadingIcon = Icons.Default.Email,
                imeAction = if (trocarSenha) ImeAction.Next else ImeAction.Done,
            )

            TextButton(
                onClick = {
                    erroLocal = null
                    if (trocarSenha) fecharTrocaSenha() else trocarSenha = true
                },
                enabled = habilitado,
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (trocarSenha) "Cancelar troca de senha" else "Alterar senha")
            }

            AnimatedVisibility(visible = trocarSenha) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AuthPasswordField("Senha atual", senhaAtual, { senhaAtual = it }, habilitado)
                    AuthPasswordField("Nova senha", novaSenha, { novaSenha = it }, habilitado)
                    AuthPasswordField(
                        label = "Confirmar nova senha",
                        value = confirmacao,
                        onValueChange = { confirmacao = it },
                        enabled = habilitado,
                        imeAction = ImeAction.Done,
                    )
                }
            }

            AuthError(erroLocal ?: state.errorMessage)
            if (state.profile == null && state.errorMessage != null && !state.isLoadingProfile) {
                TextButton(onClick = viewModel::carregarPerfil, enabled = habilitado) {
                    Text("Tentar carregar perfil novamente")
                }
            }

            state.feedbackMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = msg,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            AuthSubmitButton(
                label = "Salvar alterações",
                loadingLabel = "Salvando…",
                isSubmitting = state.isSubmitting,
                enabled = habilitado,
            ) {
                erroLocal = when {
                    nomeFormulario.trim().length !in 2..100 -> "Informe um nome entre 2 e 100 caracteres."
                    !emailValido(emailFormulario) -> "Informe um e-mail válido."
                    trocarSenha && senhaAtual.isBlank() -> "Informe sua senha atual."
                    trocarSenha -> validarNovaSenha(novaSenha, confirmacao)
                    else -> null
                }
                if (erroLocal == null) {
                    viewModel.atualizarPerfil(
                        nome = nomeFormulario,
                        email = emailFormulario.trim().takeUnless { it.equals(email, ignoreCase = true) },
                        senhaAtual = senhaAtual.takeIf { trocarSenha },
                        novaSenha = novaSenha.takeIf { trocarSenha },
                        onSuccess = {
                            nomeEditado = null
                            emailEditado = null
                            fecharTrocaSenha()
                        },
                    )
                }
            }
        }
    }
}
