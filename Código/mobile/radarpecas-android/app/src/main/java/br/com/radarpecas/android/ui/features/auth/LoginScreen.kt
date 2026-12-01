package br.com.radarpecas.android.ui.features.auth

import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onBack: () -> Unit,
    onSuccess: () -> Unit,
    onOpenCadastro: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    var senha by remember { mutableStateOf("") }
    var erroLocal by remember { mutableStateOf<String?>(null) }
    val habilitado = !state.isSubmitting

    LaunchedEffect(viewModel) { viewModel.limparMensagens() }

    AuthFormScaffold("Entrar", state.isSubmitting, onBack) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Default.TwoWheeler,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text("RadarPeças", style = MaterialTheme.typography.headlineMedium)
        }
        AuthTextField("E-mail", email, { email = it }, habilitado, KeyboardType.Email)
        AuthPasswordField("Senha", senha, { senha = it }, habilitado)
        AuthError(erroLocal ?: state.errorMessage)
        AuthSubmitButton("Entrar", "Entrando…", state.isSubmitting) {
            erroLocal = when {
                !emailValido(email) -> "Informe um e-mail válido."
                senha.isBlank() -> "Informe sua senha."
                else -> null
            }
            if (erroLocal == null) viewModel.login(email, senha, onSuccess)
        }
        TextButton(
            onClick = onOpenCadastro,
            enabled = habilitado,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text("Ainda não tem conta? Cadastre-se")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AuthFormScaffold(
    titulo: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = isSubmitting) {}
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(titulo) },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !isSubmitting) {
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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

@Composable
internal fun AuthTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun AuthPasswordField(label: String, value: String, onValueChange: (String) -> Unit, enabled: Boolean) {
    var mostrarSenha by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = if (mostrarSenha) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { mostrarSenha = !mostrarSenha }, enabled = enabled) {
                Icon(
                    if (mostrarSenha) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (mostrarSenha) "Ocultar senha" else "Mostrar senha",
                )
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun AuthError(message: String?) {
    if (message != null) {
        Text(
            message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
internal fun AuthSubmitButton(
    label: String,
    loadingLabel: String,
    isSubmitting: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(onClick = onClick, enabled = enabled && !isSubmitting, modifier = Modifier.fillMaxWidth()) {
        if (isSubmitting) {
            CircularProgressIndicator(
                modifier = Modifier.padding(end = 8.dp).size(18.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.dp,
            )
        }
        Text(if (isSubmitting) loadingLabel else label)
    }
}

internal fun emailValido(email: String): Boolean {
    val endereco = email.trim()
    return endereco.length <= 150 && Patterns.EMAIL_ADDRESS.matcher(endereco).matches()
}

internal fun validarNovaSenha(senha: String, confirmacao: String): String? = when {
    senha.length < 8 -> "A senha deve ter pelo menos 8 caracteres."
    !senha.any(Char::isLetter) || !senha.any(Char::isDigit) -> "A senha deve incluir uma letra e um número."
    senha != confirmacao -> "As senhas não coincidem."
    else -> null
}
