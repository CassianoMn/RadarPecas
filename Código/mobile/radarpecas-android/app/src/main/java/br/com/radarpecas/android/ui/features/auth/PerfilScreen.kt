package br.com.radarpecas.android.ui.features.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.BuildConfig
import br.com.radarpecas.android.core.auth.AuthSession
import br.com.radarpecas.android.ui.components.ActiveMotoBanner

@Composable
fun PerfilScreen(
    viewModel: AuthViewModel,
    onOpenLogin: () -> Unit,
    onOpenCadastro: () -> Unit,
    onOpenGaragem: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val session = state.session
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (session == null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Boas-vindas ao RadarPeças", style = MaterialTheme.typography.headlineSmall)
                    Text("Entre na sua conta para acessar seu perfil e gerenciar sua Garagem Virtual.")
                    Button(onClick = onOpenLogin, modifier = Modifier.fillMaxWidth()) { Text("Entrar") }
                    OutlinedButton(onClick = onOpenCadastro, modifier = Modifier.fillMaxWidth()) { Text("Criar conta") }
                }
            }
            Text("Privacidade e LGPD", style = MaterialTheme.typography.titleMedium)
            Text(
                "Usamos seus dados de cadastro para gerenciar sua conta. A localização do dispositivo, " +
                    "quando autorizada, ajuda a encontrar lojas e ofertas próximas.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Versão ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            key(session.userId) {
                PerfilAutenticado(session, state, viewModel, onOpenGaragem)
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
) {
    val profile = state.profile?.takeIf { it.id == session.userId }
    val nome = profile?.nome ?: session.nome
    val email = profile?.email ?: session.email
    val tipo = profile?.tipoUsuario ?: session.tipoUsuario
    val loja = profile?.nomeLoja ?: session.nomeLoja
    var confirmarSaida by rememberSaveable { mutableStateOf(false) }

    PerfilCabecalho(nome, email, tipo, loja)
    Text("Garagem Virtual", style = MaterialTheme.typography.titleMedium)
    ActiveMotoBanner(
        moto = state.activeMoto,
        filtroAtivo = state.activeMoto != null,
        onToggleFiltro = null,
        onOpenGaragem = onOpenGaragem,
    )
    EditorPerfil(nome, email, state, viewModel)
    OutlinedButton(
        onClick = { confirmarSaida = true },
        enabled = !state.isSubmitting,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Sair da conta")
    }

    if (confirmarSaida) {
        AlertDialog(
            onDismissRequest = { confirmarSaida = false },
            title = { Text("Sair da conta?") },
            text = { Text("Entre novamente para acessar seu perfil e sua garagem.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarSaida = false
                    viewModel.logout()
                }) { Text("Sair") }
            },
            dismissButton = { TextButton(onClick = { confirmarSaida = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun PerfilCabecalho(nome: String, email: String, tipo: String, loja: String?) {
    val iniciais = nome.split(' ').filter(String::isNotBlank).take(2)
        .joinToString("") { it.first().uppercase() }.ifEmpty { email.take(1).uppercase() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(58.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(iniciais, style = MaterialTheme.typography.titleLarge)
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(nome, style = MaterialTheme.typography.headlineSmall)
            Text(email, style = MaterialTheme.typography.bodyMedium)
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    tipo,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            if (tipo == "LOJISTA" && !loja.isNullOrBlank()) {
                Text(loja, style = MaterialTheme.typography.bodyMedium)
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

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Editar perfil", style = MaterialTheme.typography.titleMedium)
            if (state.isLoadingProfile) Text("Carregando perfil…")
            AuthTextField("Nome", nomeFormulario, { nomeEditado = it }, habilitado)
            AuthTextField("E-mail", emailFormulario, { emailEditado = it }, habilitado, KeyboardType.Email)
            TextButton(
                onClick = {
                    erroLocal = null
                    if (trocarSenha) fecharTrocaSenha() else trocarSenha = true
                },
                enabled = habilitado,
            ) {
                Text(if (trocarSenha) "Cancelar troca de senha" else "Trocar senha")
            }
            if (trocarSenha) {
                AuthPasswordField("Senha atual", senhaAtual, { senhaAtual = it }, habilitado)
                AuthPasswordField("Nova senha", novaSenha, { novaSenha = it }, habilitado)
                AuthPasswordField("Confirmar nova senha", confirmacao, { confirmacao = it }, habilitado)
            }
            AuthError(erroLocal ?: state.errorMessage)
            if (state.profile == null && state.errorMessage != null && !state.isLoadingProfile) {
                TextButton(onClick = viewModel::carregarPerfil, enabled = habilitado) {
                    Text("Tentar carregar perfil novamente")
                }
            }
            state.feedbackMessage?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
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
