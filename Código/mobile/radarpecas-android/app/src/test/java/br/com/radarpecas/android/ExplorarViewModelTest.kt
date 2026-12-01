package br.com.radarpecas.android

import androidx.lifecycle.viewModelScope
import br.com.radarpecas.android.core.data.OfertaRepository
import br.com.radarpecas.android.core.location.LocationStateHolder
import br.com.radarpecas.android.core.network.BuscaResultadoDto
import br.com.radarpecas.android.core.network.GaragemItemDto
import br.com.radarpecas.android.core.network.OfertaBuscaItemDto
import br.com.radarpecas.android.core.network.PagedResult
import br.com.radarpecas.android.ui.features.explorar.ExplorarViewModel
import br.com.radarpecas.android.ui.features.explorar.parsePrecoMaximo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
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
class ExplorarViewModelTest {
    @get:Rule
    val mainDispatcherRule: TestRule = MainDispatcherRule()

    private lateinit var viewModel: ExplorarViewModel

    @After
    fun cancelarCorrotinas() {
        if (::viewModel.isInitialized) viewModel.viewModelScope.cancel()
    }

    @Test
    fun carregamentoInicialUsaMotoAtivaECarregaCategorias() = runTest {
        val moto = motoFixture()
        val oferta = ofertaFixture("oferta-1")
        val chamadas = mutableListOf<BuscaOfertasCall>()
        val api = FakeRadarPecasApi().apply {
            onBuscarOfertas = {
                chamadas += it
                respostaOk(BuscaResultadoDto(ofertas = PagedResult(items = listOf(oferta), totalCount = 1)))
            }
            onListarCategorias = { respostaOk(listOf("Freios", "", "Motor", "Freios")) }
        }
        criarViewModel(api, moto)
        runCurrent()

        val busca = chamadas.single()
        assertEquals(moto.id, busca.garagemVirtualId)
        assertEquals(moto.modeloMotoId, busca.modeloMotoId)
        assertEquals(moto.anoFabricacao, busca.anoFabricacao)
        val state = viewModel.uiState.value
        assertEquals(moto, state.activeMoto)
        assertTrue(state.filtrarPorMotoAtiva)
        assertEquals(listOf("Freios", "Motor"), state.categorias)
        assertEquals(listOf(oferta), state.ofertas)
        assertFalse(state.isLoading)
    }

    @Test
    fun desativarFiltroDeMotoRemoveSeusParametrosDaProximaBusca() = runTest {
        val moto = motoFixture()
        val chamadas = mutableListOf<BuscaOfertasCall>()
        val api = FakeRadarPecasApi().apply {
            onBuscarOfertas = {
                chamadas += it
                respostaOk(BuscaResultadoDto())
            }
        }
        criarViewModel(api, moto)
        runCurrent()

        viewModel.onFiltroMotoClick()
        runCurrent()

        assertEquals(2, chamadas.size)
        assertEquals(moto.id, chamadas.first().garagemVirtualId)
        val busca = chamadas.last()
        assertNull(busca.garagemVirtualId)
        assertNull(busca.modeloMotoId)
        assertNull(busca.anoFabricacao)
        assertFalse(viewModel.uiState.value.filtrarPorMotoAtiva)
        assertEquals(moto, viewModel.uiState.value.activeMoto)
    }

    @Test
    fun onTermoChangeReiniciaDebounceEEnviaApenasUltimoTermo() = runTest {
        val termos = mutableListOf<String?>()
        val api = FakeRadarPecasApi().apply {
            onBuscarOfertas = {
                termos += it.termo
                respostaOk(BuscaResultadoDto())
            }
        }
        criarViewModel(api)
        runCurrent()
        assertEquals(listOf<String?>(null), termos)

        viewModel.onTermoChange("pas")
        runCurrent()
        advanceTimeBy(200)
        viewModel.onTermoChange("  pastilha  ")
        runCurrent()
        advanceTimeBy(349)
        runCurrent()

        assertEquals(listOf<String?>(null), termos)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(null, "pastilha"), termos)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun carregarMaisConcatenaPaginasSemDuplicarEstoqueId() = runTest {
        val primeira = ofertaFixture("oferta-1")
        val repetida = ofertaFixture("oferta-2")
        val terceira = ofertaFixture("oferta-3")
        val paginas = mutableListOf<Int>()
        val api = FakeRadarPecasApi().apply {
            onBuscarOfertas = { busca ->
                paginas += busca.page
                val items = when (busca.page) {
                    1 -> listOf(primeira, repetida)
                    2 -> listOf(repetida.copy(nomePeca = "Duplicata da segunda página"), terceira)
                    else -> throw AssertionError("Página inesperada: ${busca.page}")
                }
                respostaOk(
                    BuscaResultadoDto(
                        ofertas = PagedResult(
                            items = items,
                            totalCount = 3,
                            page = busca.page,
                            pageSize = busca.pageSize,
                            totalPages = 2,
                            hasNextPage = busca.page == 1,
                        ),
                    ),
                )
            }
        }
        criarViewModel(api)
        runCurrent()
        assertEquals(listOf(primeira, repetida), viewModel.uiState.value.ofertas)
        assertTrue(viewModel.uiState.value.hasNextPage)

        viewModel.carregarMais()
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(listOf(1, 2), paginas)
        assertEquals(listOf(primeira, repetida, terceira), state.ofertas)
        assertEquals(3, state.totalCount)
        assertEquals(2, state.page)
        assertFalse(state.hasNextPage)
        assertFalse(state.isLoadingMore)
    }

    @Test
    fun limparFiltrosRestauraPadroesNoEstadoENaBusca() = runTest {
        val moto = motoFixture()
        val chamadas = mutableListOf<BuscaOfertasCall>()
        val api = FakeRadarPecasApi().apply {
            onBuscarOfertas = {
                chamadas += it
                respostaOk(BuscaResultadoDto())
            }
            onListarCategorias = { respostaOk(listOf("Freios")) }
        }
        criarViewModel(api, moto)
        runCurrent()

        viewModel.onTermoChange("pastilha")
        viewModel.onCategoriaClick("Freios")
        viewModel.onPromocoesClick()
        viewModel.onOrdenacaoSelected("menor_preco")
        viewModel.onRaioSelected(10.0)
        viewModel.onPrecoMaximoChange("125,50")
        advanceUntilIdle()
        val buscaComFiltros = chamadas.last()
        assertEquals("pastilha", buscaComFiltros.termo)
        assertEquals("Freios", buscaComFiltros.categoria)
        assertEquals(true, buscaComFiltros.apenasPromocoes)
        assertEquals(125.5, buscaComFiltros.precoMaximo)
        assertEquals("menor_preco", buscaComFiltros.ordenacao)
        assertEquals(10.0, buscaComFiltros.raioKm)
        assertEquals(moto.id, buscaComFiltros.garagemVirtualId)
        val numeroDeBuscas = chamadas.size

        viewModel.limparFiltros()
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals("", state.termo)
        assertEquals("", state.precoMaximoTexto)
        assertNull(state.categoriaSelecionada)
        assertFalse(state.apenasPromocoes)
        assertEquals("recomendados", state.ordenacao)
        assertNull(state.raioKm)
        assertFalse(state.filtrarPorMotoAtiva)
        assertEquals(moto, state.activeMoto)
        assertEquals(listOf("Freios"), state.categorias)
        assertEquals(numeroDeBuscas + 1, chamadas.size)
        assertEquals(
            buscaComFiltros.copy(
                termo = null,
                categoria = null,
                apenasPromocoes = false,
                precoMaximo = null,
                garagemVirtualId = null,
                modeloMotoId = null,
                anoFabricacao = null,
                raioKm = null,
                ordenacao = "recomendados",
            ),
            chamadas.last(),
        )
    }

    @Test
    fun parsePrecoMaximoAceitaVirgulaEPontoERejeitaNegativosEInvalidos() {
        assertEquals(125.5, parsePrecoMaximo(" 125,50 "))
        assertEquals(125.5, parsePrecoMaximo("125.50"))
        assertEquals(0.0, parsePrecoMaximo("0"))
        assertNull(parsePrecoMaximo("-1,50"))
        assertNull(parsePrecoMaximo("abc"))
        assertNull(parsePrecoMaximo("1,2,3"))
        assertNull(parsePrecoMaximo(""))
    }

    private fun criarViewModel(api: FakeRadarPecasApi, moto: GaragemItemDto? = null) {
        viewModel = ExplorarViewModel(OfertaRepository(api), InMemoryActiveMotoStorage(moto), LocationStateHolder())
    }

    private fun ofertaFixture(id: String) = OfertaBuscaItemDto(
        estoqueId = id,
        pecaId = 1,
        nomePeca = "Pastilha de freio",
        lojaId = "loja-1",
        nomeLoja = "Moto Peças",
    )
}
