package br.com.radarpecas.android

import androidx.lifecycle.viewModelScope
import br.com.radarpecas.android.core.data.AuthRepository
import br.com.radarpecas.android.core.data.GaragemRepository
import br.com.radarpecas.android.core.network.AddGaragemMotoRequest
import br.com.radarpecas.android.core.network.CreateModeloMotoRequest
import br.com.radarpecas.android.core.network.ModeloMotoDto
import br.com.radarpecas.android.ui.features.garagem.GaragemViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule

@OptIn(ExperimentalCoroutinesApi::class)
class GaragemViewModelTest {
    @get:Rule
    val mainDispatcherRule: TestRule = MainDispatcherRule()

    private val api = FakeRadarPecasApi()
    private val activeMotoStore = InMemoryActiveMotoStorage()
    private val authRepository = AuthRepository(api, InMemorySessionHolder(sessaoFixture()), activeMotoStore)
    private lateinit var viewModel: GaragemViewModel

    @After
    fun cancelarCorrotinas() {
        if (::viewModel.isInitialized) viewModel.viewModelScope.cancel()
    }

    @Test
    fun contaAutenticadaCarregaGaragemESincronizaMotoAtiva() = runTest {
        val motoSalva = motoFixture()
        val motoAtualizada = motoSalva.copy(apelido = "Apelido atualizado")
        val outraMoto = motoSalva.copy(id = "moto-b", modeloMotoId = 43)
        val motos = listOf(motoAtualizada, outraMoto)
        activeMotoStore.setActiveMoto(motoSalva)
        api.onListarGaragem = { respostaOk(motos) }

        criarViewModel()
        runCurrent()

        val state = viewModel.uiState.value
        assertTrue(state.isAuthenticated)
        assertFalse(state.isLoading)
        assertEquals(motos, state.motos)
        assertEquals(motoAtualizada, state.activeMoto)
        assertEquals(motoAtualizada, activeMotoStore.activeMoto.value)

        activeMotoStore.setActiveMoto(outraMoto)
        runCurrent()
        assertEquals(outraMoto, viewModel.uiState.value.activeMoto)
    }

    @Test
    fun salvarNovaMotoCriaModeloAntesDeAdicionarESelecionaComoAtiva() = runTest {
        val motoExistente = motoFixture()
        val modeloNovo = ModeloMotoDto(id = 77, marca = "Yamaha", modelo = "Fazer 250")
        val motoNova = motoExistente.copy(
            id = "moto-nova",
            modeloMotoId = modeloNovo.id,
            marca = modeloNovo.marca,
            modelo = modeloNovo.modelo,
            anoFabricacao = 2024,
            apelido = "Viagem",
        )
        var motosNaApi = listOf(motoExistente)
        val requisicoes = mutableListOf<Any>()
        activeMotoStore.setActiveMoto(motoExistente)
        api.onListarGaragem = { respostaOk(motosNaApi) }
        api.onCriarModelo = { request ->
            requisicoes += request
            respostaOk(modeloNovo)
        }
        api.onAdicionarMoto = { request ->
            requisicoes += request
            motosNaApi = listOf(motoNova, motoExistente)
            respostaOk(motoNova)
        }
        criarViewModel()
        runCurrent()
        assertEquals(motoExistente, viewModel.uiState.value.activeMoto)

        var sucessos = 0
        viewModel.salvarNovaMoto(
            marcaSelecionada = "Outra marca",
            novaMarca = " Yamaha ",
            modeloIdSelecionado = null,
            novoModelo = " Fazer 250 ",
            anoFabricacao = 2024,
            apelido = " Viagem ",
            fotoDataUri = null,
            onSuccess = { sucessos++ },
        )
        runCurrent()

        assertEquals(
            listOf(
                CreateModeloMotoRequest(marca = "Yamaha", modelo = "Fazer 250", anoInicio = 2024, anoFim = 2024),
                AddGaragemMotoRequest(modeloMotoId = modeloNovo.id, anoFabricacao = 2024, apelido = "Viagem"),
            ),
            requisicoes,
        )
        val state = viewModel.uiState.value
        assertEquals(listOf(motoNova, motoExistente), state.motos)
        assertEquals(motoNova, state.activeMoto)
        assertEquals(motoNova, activeMotoStore.activeMoto.value)
        assertFalse(state.isSaving)
        assertNull(state.formError)
        assertEquals(1, sucessos)
    }

    @Test
    fun removerMotoAtivaRemoveDaListaELimpaArmazenamento() = runTest {
        val motoAtiva = motoFixture()
        val outraMoto = motoAtiva.copy(id = "moto-b", modeloMotoId = 43)
        val idsRemovidos = mutableListOf<String>()
        activeMotoStore.setActiveMoto(motoAtiva)
        api.onListarGaragem = { respostaOk(listOf(motoAtiva, outraMoto)) }
        api.onRemoverMoto = { id ->
            idsRemovidos += id
            respostaOk(true)
        }
        criarViewModel()
        runCurrent()
        assertEquals(motoAtiva, viewModel.uiState.value.activeMoto)

        viewModel.removerMoto(motoAtiva.id)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(listOf(motoAtiva.id), idsRemovidos)
        assertEquals(listOf(outraMoto), state.motos)
        assertNull(state.activeMoto)
        assertNull(activeMotoStore.activeMoto.value)
        assertNull(state.deletingId)
    }

    @Test
    fun logoutLimpaEstadoAutenticadoEMotos() = runTest {
        val moto = motoFixture()
        activeMotoStore.setActiveMoto(moto)
        api.onListarGaragem = { respostaOk(listOf(moto)) }
        criarViewModel()
        runCurrent()
        assertTrue(viewModel.uiState.value.isAuthenticated)
        assertEquals(listOf(moto), viewModel.uiState.value.motos)

        authRepository.logout()
        runCurrent()

        val state = viewModel.uiState.value
        assertFalse(state.isAuthenticated)
        assertTrue(state.motos.isEmpty())
        assertNull(state.activeMoto)
        assertFalse(state.isLoading)
    }

    private fun criarViewModel() {
        viewModel = GaragemViewModel(GaragemRepository(api), authRepository, activeMotoStore)
    }
}
