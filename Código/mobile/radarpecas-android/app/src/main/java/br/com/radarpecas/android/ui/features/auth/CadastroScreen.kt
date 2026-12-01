package br.com.radarpecas.android.ui.features.auth

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.core.network.RegisterLojistaRequest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadastroScreen(
    viewModel: AuthViewModel,
    onBack: () -> Unit,
    onSuccess: () -> Unit,
    onOpenLogin: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var lojista by rememberSaveable { mutableStateOf(false) }
    var nome by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var senha by remember { mutableStateOf("") }
    var confirmacao by remember { mutableStateOf("") }
    var nomeLoja by rememberSaveable { mutableStateOf("") }
    var endereco by rememberSaveable { mutableStateOf("") }
    var cnpj by rememberSaveable { mutableStateOf("") }
    var telefone by rememberSaveable { mutableStateOf("") }
    var erroLocal by remember { mutableStateOf<String?>(null) }
    val habilitado = !state.isSubmitting

    LaunchedEffect(viewModel, lojista) {
        erroLocal = null
        viewModel.limparMensagens()
    }

    AuthFormScaffold("Criar conta", state.isSubmitting, onBack) {
        PrimaryTabRow(selectedTabIndex = if (lojista) 1 else 0) {
            Tab(
                selected = !lojista,
                onClick = { lojista = false },
                enabled = habilitado,
                text = { Text("Motociclista") },
            )
            Tab(
                selected = lojista,
                onClick = { lojista = true },
                enabled = habilitado,
                text = { Text("Lojista") },
            )
        }
        AuthTextField(if (lojista) "Nome do responsável" else "Nome", nome, { nome = it }, habilitado)
        AuthTextField(
            if (lojista) "E-mail de acesso" else "E-mail",
            email,
            { email = it },
            habilitado,
            KeyboardType.Email,
        )
        AuthPasswordField("Senha (mínimo de 8 caracteres)", senha, { senha = it }, habilitado)
        AuthPasswordField("Confirmar senha", confirmacao, { confirmacao = it }, habilitado)
        if (lojista) {
            AuthTextField("Nome Fantasia da loja", nomeLoja, { nomeLoja = it }, habilitado)
            AuthTextField("Endereço completo", endereco, { endereco = it }, habilitado)
            AuthTextField("CNPJ (opcional)", cnpj, { cnpj = it }, habilitado, KeyboardType.Number)
            AuthTextField("Telefone/WhatsApp (opcional)", telefone, { telefone = it }, habilitado, KeyboardType.Phone)
        }
        AuthError(erroLocal ?: state.errorMessage)
        AuthSubmitButton("Criar conta", "Criando conta…", state.isSubmitting) {
            val senhaErro = validarNovaSenha(senha, confirmacao)
            erroLocal = when {
                nome.trim().length !in 2..100 -> "Informe um nome entre 2 e 100 caracteres."
                !emailValido(email) -> "Informe um e-mail válido."
                senhaErro != null -> senhaErro
                lojista && nomeLoja.trim().length !in 2..150 -> "Informe um nome fantasia entre 2 e 150 caracteres."
                lojista && endereco.trim().length !in 5..400 -> "Informe um endereço completo entre 5 e 400 caracteres."
                lojista && cnpj.isNotBlank() && (cnpj.trim().length > 18 || cnpj.count(Char::isDigit) != 14) ->
                    "O CNPJ deve ter 14 dígitos."
                lojista && telefone.trim().length > 20 -> "O telefone deve ter até 20 caracteres."
                else -> null
            }
            if (erroLocal == null) {
                if (lojista) {
                    viewModel.registerLojista(
                        RegisterLojistaRequest(
                            nome = nome.trim(),
                            email = email.trim(),
                            senha = senha,
                            nomeFantasia = nomeLoja.trim(),
                            enderecoCompleto = endereco.trim(),
                            cnpj = cnpj.trim().takeIf(String::isNotBlank),
                            telefoneContato = telefone.trim().takeIf(String::isNotBlank),
                        ),
                        onSuccess,
                    )
                } else {
                    viewModel.registerMotociclista(nome, email, senha, onSuccess)
                }
            }
        }
        TextButton(
            onClick = onOpenLogin,
            enabled = habilitado,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text("Já tenho conta? Entrar")
        }
    }
}
