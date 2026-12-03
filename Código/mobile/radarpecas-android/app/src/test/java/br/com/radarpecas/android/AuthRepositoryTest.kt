package br.com.radarpecas.android

import br.com.radarpecas.android.core.data.AuthRepository
import br.com.radarpecas.android.core.network.ApiResponse
import br.com.radarpecas.android.core.network.ApiResult
import br.com.radarpecas.android.core.network.LoginRequest
import br.com.radarpecas.android.core.network.LoginResponse
import br.com.radarpecas.android.core.network.UpdateProfileRequest
import br.com.radarpecas.android.core.network.UserProfileDto
import br.com.radarpecas.android.core.network.safeApiCall
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

class AuthRepositoryTest {
    @Test
    fun loginSalvaSessaoEAtualizaStateFlow() = runTest {
        val esperada = sessaoFixture()
        val request = LoginRequest(email = esperada.email, senha = "senha-teste")
        val api = FakeRadarPecasApi().apply {
            onLogin = {
                assertEquals(request, it)
                ApiResponse(
                    success = true,
                    message = "Login realizado.",
                    data = LoginResponse(
                        token = esperada.accessToken,
                        refreshToken = esperada.refreshToken,
                        userId = esperada.userId,
                        nome = esperada.nome,
                        email = esperada.email,
                        tipoUsuario = esperada.tipoUsuario,
                    ),
                )
            }
        }
        val sessions = InMemorySessionHolder()
        val repository = AuthRepository(api, sessions, InMemoryActiveMotoStorage())

        assertNull(repository.session.value)
        assertEquals(ApiResult.Success(esperada, "Login realizado."), repository.login(request))
        assertEquals(esperada, sessions.getSession())
        assertEquals(esperada, repository.session.value)
    }

    @Test
    fun loginComOutraContaLimpaMotoAtiva() = runTest {
        val sessaoA = sessaoFixture()
        val sessaoB = sessaoFixture("usuario-b").copy(nome = "Bruno")
        val sessions = InMemorySessionHolder(sessaoA)
        val activeMotoStore = InMemoryActiveMotoStorage(motoFixture())
        val api = FakeRadarPecasApi().apply {
            onLogin = {
                respostaOk(
                    LoginResponse(
                        token = sessaoB.accessToken,
                        refreshToken = sessaoB.refreshToken,
                        userId = sessaoB.userId,
                        nome = sessaoB.nome,
                        email = sessaoB.email,
                    ),
                )
            }
        }
        val repository = AuthRepository(api, sessions, activeMotoStore)

        assertEquals(sessaoA, repository.session.value)
        assertEquals(ApiResult.Success(sessaoB), repository.login(LoginRequest(sessaoB.email, "senha-teste")))
        assertEquals(sessaoB, sessions.getSession())
        assertEquals(sessaoB, repository.session.value)
        assertNull(activeMotoStore.activeMoto.value)
    }

    @Test
    fun logoutLimpaSessaoEMotoAtiva() {
        val sessions = InMemorySessionHolder(sessaoFixture())
        val activeMotoStore = InMemoryActiveMotoStorage(motoFixture())
        val repository = AuthRepository(FakeRadarPecasApi(), sessions, activeMotoStore)

        repository.logout()

        assertNull(sessions.getSession())
        assertNull(repository.session.value)
        assertNull(activeMotoStore.activeMoto.value)
    }

    @Test
    fun safeApiCallExtraiMensagemEErrosDoEnvelope422() = runTest {
        val json = """
            {
              "success": false,
              "message": "Dados inválidos.",
              "data": null,
              "errors": ["Informe um e-mail válido.", "Informe a senha."]
            }
        """.trimIndent()

        val result = safeApiCall<Unit> { throw httpException(422, json) }

        assertEquals(
            ApiResult.Error(
                message = "Dados inválidos.",
                httpCode = 422,
                errors = listOf("Informe um e-mail válido.", "Informe a senha."),
            ),
            result,
        )
    }

    @Test
    fun safeApiCallOrientaLoginAoReceber401SemMensagem() = runTest {
        val result = safeApiCall<Unit> { throw httpException(401, "") }

        assertEquals(ApiResult.Error("Faça login para continuar.", httpCode = 401), result)
    }

    @Test
    fun safeApiCallInformaFalhaDeConexaoAoReceberIOException() = runTest {
        val result = safeApiCall<Unit> { throw IOException("connection refused") }

        assertEquals(ApiResult.Error("Sem conexão com a internet. Verifique sua rede."), result)
    }

    @Test
    fun safeApiCallInformaDemoraDoServidorAoReceberSocketTimeoutException() = runTest {
        val result = safeApiCall<Unit> { throw SocketTimeoutException("read timed out") }

        assertEquals(
            ApiResult.Error("O servidor está acordando ou demorou para responder. Tente novamente em instantes."),
            result,
        )
    }

    @Test
    fun updateProfileSincronizaNomeEEmailRetornadosNaSessao() = runTest {
        val original = sessaoFixture()
        val sessions = InMemorySessionHolder(original)
        val request = UpdateProfileRequest(nome = "Ana Silva", email = "ANA@example.test")
        val profile = UserProfileDto(
            id = original.userId,
            nome = request.nome,
            email = "ana@example.test",
            tipoUsuario = original.tipoUsuario,
            dataCadastro = "2026-01-10T12:00:00Z",
        )
        val api = FakeRadarPecasApi().apply {
            onUpdateProfile = {
                assertEquals(request, it)
                respostaOk(profile)
            }
        }
        val repository = AuthRepository(api, sessions, InMemoryActiveMotoStorage())

        assertEquals(ApiResult.Success(profile), repository.updateProfile(request))

        val esperada = original.copy(nome = profile.nome, email = profile.email)
        assertEquals(esperada, sessions.getSession())
        assertEquals(esperada, repository.session.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun getProfileDisparadoReentranteAposLoginNaoFalhaPorSessaoMudou() = runTest {
        val sessao = sessaoFixture("usuario-reentrante")
        val profile = UserProfileDto(
            id = sessao.userId,
            nome = sessao.nome,
            email = sessao.email,
            tipoUsuario = sessao.tipoUsuario,
            dataCadastro = "2026-11-30T10:00:00Z",
        )
        val profileGate = CompletableDeferred<ApiResponse<UserProfileDto>>()
        val api = FakeRadarPecasApi().apply {
            onLogin = {
                respostaOk(
                    LoginResponse(
                        token = sessao.accessToken,
                        refreshToken = sessao.refreshToken,
                        userId = sessao.userId,
                        nome = sessao.nome,
                        email = sessao.email,
                        tipoUsuario = sessao.tipoUsuario,
                    ),
                )
            }
            onGetProfile = { profileGate.await() }
        }
        val repository = AuthRepository(api, InMemorySessionHolder(), InMemoryActiveMotoStorage())

        var profileResult: ApiResult<UserProfileDto>? = null
        val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.session.collect { current ->
                if (current != null && profileResult == null) {
                    profileResult = repository.getProfile()
                }
            }
        }

        val loginResult = repository.login(LoginRequest(sessao.email, "Moto#2026"))
        assertEquals(ApiResult.Success(sessao), loginResult)

        profileGate.complete(respostaOk(profile))
        testScheduler.advanceUntilIdle()
        collector.cancel()

        assertEquals(ApiResult.Success(profile), profileResult)
    }

    @Test
    fun deleteAccountLimpaSessaoEMotoAtivaEmSucesso() = runTest {
        val original = sessaoFixture()
        val sessions = InMemorySessionHolder(original)
        val activeMotoStore = InMemoryActiveMotoStorage(motoFixture())
        val api = FakeRadarPecasApi().apply {
            onDeleteAccount = { req ->
                assertEquals("SenhaForte123", req.senhaAtual)
                respostaOk(true)
            }
        }
        val repository = AuthRepository(api, sessions, activeMotoStore)

        val resultado = repository.deleteAccount("SenhaForte123")

        assertEquals(ApiResult.Success(true), resultado)
        assertNull(sessions.getSession())
        assertNull(repository.session.value)
        assertNull(activeMotoStore.activeMoto.value)
    }

    @Test
    fun deleteAccountPreservaSessaoQuandoSenhaIncorreta() = runTest {
        val original = sessaoFixture()
        val sessions = InMemorySessionHolder(original)
        val activeMotoStore = InMemoryActiveMotoStorage(motoFixture())
        val api = FakeRadarPecasApi().apply {
            onDeleteAccount = {
                throw httpException(422, """{"success":false,"message":"A senha atual informada está incorreta."}""")
            }
        }
        val repository = AuthRepository(api, sessions, activeMotoStore)

        val resultado = repository.deleteAccount("SenhaErrada")

        assertEquals(
            ApiResult.Error("A senha atual informada está incorreta.", httpCode = 422),
            resultado,
        )
        assertEquals(original, sessions.getSession())
        assertEquals(original, repository.session.value)
    }

    private fun httpException(code: Int, body: String) = HttpException(
        Response.error<Unit>(code, body.toResponseBody("application/json".toMediaType())),
    )
}
