package br.com.radarpecas.android.ui.features.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.radarpecas.android.core.network.RegisterLojistaRequest
import br.com.radarpecas.android.ui.components.RadarCard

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

    fun submitCadastro() {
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

    AuthFormScaffold("Criar conta", state.isSubmitting, onBack) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = !lojista,
                onClick = { lojista = false },
                enabled = habilitado,
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                icon = {
                    Icon(Icons.Default.TwoWheeler, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                label = { Text("Motociclista") },
            )
            SegmentedButton(
                selected = lojista,
                onClick = { lojista = true },
                enabled = habilitado,
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                icon = {
                    Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                label = { Text("Lojista") },
            )
        }

        RadarCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Dados de acesso", style = MaterialTheme.typography.titleMedium)
                AuthTextField(
                    label = if (lojista) "Nome do responsável" else "Nome completo",
                    value = nome,
                    onValueChange = { nome = it },
                    enabled = habilitado,
                    leadingIcon = Icons.Default.Person,
                )
                AuthTextField(
                    label = if (lojista) "E-mail de acesso" else "E-mail",
                    value = email,
                    onValueChange = { email = it },
                    enabled = habilitado,
                    keyboardType = KeyboardType.Email,
                    leadingIcon = Icons.Default.Email,
                )
                AuthPasswordField(
                    label = "Senha (mínimo 8 caracteres)",
                    value = senha,
                    onValueChange = { senha = it },
                    enabled = habilitado,
                )
                AuthPasswordField(
                    label = "Confirmar senha",
                    value = confirmacao,
                    onValueChange = { confirmacao = it },
                    enabled = habilitado,
                    imeAction = if (lojista) ImeAction.Next else ImeAction.Done,
                    onImeAction = if (lojista) null else ::submitCadastro,
                )
            }
        }

        AnimatedVisibility(visible = lojista) {
            RadarCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Dados da autopeças", style = MaterialTheme.typography.titleMedium)
                    AuthTextField(
                        label = "Nome Fantasia da loja",
                        value = nomeLoja,
                        onValueChange = { nomeLoja = it },
                        enabled = habilitado,
                        leadingIcon = Icons.Default.Storefront,
                    )
                    AuthTextField(
                        label = "Endereço completo",
                        value = endereco,
                        onValueChange = { endereco = it },
                        enabled = habilitado,
                        leadingIcon = Icons.Default.LocationOn,
                    )
                    AuthTextField(
                        label = "CNPJ (opcional)",
                        value = cnpj,
                        onValueChange = { cnpj = it },
                        enabled = habilitado,
                        keyboardType = KeyboardType.Number,
                        leadingIcon = Icons.Default.Badge,
                    )
                    AuthTextField(
                        label = "Telefone / WhatsApp (opcional)",
                        value = telefone,
                        onValueChange = { telefone = it },
                        enabled = habilitado,
                        keyboardType = KeyboardType.Phone,
                        leadingIcon = Icons.Default.Phone,
                        imeAction = ImeAction.Done,
                        onImeAction = ::submitCadastro,
                    )
                }
            }
        }

        AuthError(erroLocal ?: state.errorMessage)
        AuthSubmitButton("Criar conta", "Criando conta…", state.isSubmitting, onClick = ::submitCadastro)
        TextButton(
            onClick = onOpenLogin,
            enabled = habilitado,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text("Já tenho conta? Entrar")
        }
    }
}
