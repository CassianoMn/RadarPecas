package br.com.radarpecas.android

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.radarpecas.android.core.data.LojaRepository
import br.com.radarpecas.android.core.data.OfertaRepository
import br.com.radarpecas.android.core.location.GeoPoint
import br.com.radarpecas.android.core.location.LocationStateHolder
import br.com.radarpecas.android.core.network.LocalizacaoSugestaoDto
import br.com.radarpecas.android.core.network.LojaDto
import br.com.radarpecas.android.core.network.ModeloMotoDto
import br.com.radarpecas.android.core.network.OfertaDetalheDto
import br.com.radarpecas.android.core.network.PecaDto
import br.com.radarpecas.android.core.network.SimpleSuccessResponse
import br.com.radarpecas.android.ui.features.mapa.MapaViewModel
import br.com.radarpecas.android.ui.features.oferta.OfertaDetalheViewModel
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
class MapaAndOfertaViewModelTest {
    @get:Rule
    val mainDispatcherRule: TestRule = MainDispatcherRule()

    private val api = FakeRadarPecasApi()
    private val locationState = LocationStateHolder()
    private lateinit var viewModel: ViewModel

    @After
    fun cancelarCorrotinas() {
        if (::viewModel.isInitialized) viewModel.viewModelScope.cancel()
    }

    @Test
    fun mapaFiltraLojasLocalmentePorNomeEEndereco() = runTest {
        val primeira = LojaDto(id = "loja-1", nomeFantasia = "Moto Norte", enderecoCompleto = "Rua da Feira")
        val segunda = LojaDto(id = "loja-2", nomeFantasia = "Duas Rodas", enderecoCompleto = "Avenida Central")
        val buscasNaApi = mutableListOf<String?>()
        api.onListarLojas = { _, _, _, busca ->
            buscasNaApi += busca
            respostaOk(listOf(primeira, segunda))
        }
        val mapa = criarMapa()
        runCurrent()
        assertEquals(listOf(primeira, segunda), mapa.uiState.value.lojasFiltradas)

        mapa.onBuscaTextoChange("  NORTE ")
        assertEquals(listOf(primeira), mapa.uiState.value.lojasFiltradas)

        mapa.onBuscaTextoChange("avenida central")
        assertEquals(listOf(segunda), mapa.uiState.value.lojasFiltradas)

        runCurrent()
        assertEquals(listOf(primeira, segunda), mapa.uiState.value.lojas)
        assertEquals(listOf<String?>(null), buscasNaApi)
    }

    @Test
    fun mapaAlterarRaioRecarregaLojasPelaApi() = runTest {
        val loja = LojaDto(id = "loja-1", nomeFantasia = "Moto Norte", distanciaKm = 12.0)
        val raios = mutableListOf<Double?>()
        api.onListarLojas = { _, _, raio, _ ->
            raios += raio
            respostaOk(if (raio == 5.0) emptyList() else listOf(loja))
        }
        val mapa = criarMapa()
        runCurrent()
        assertEquals(listOf(loja), mapa.uiState.value.lojas)

        mapa.onRaioSelected(5.0)
        runCurrent()

        assertEquals(listOf(30.0, 5.0), raios)
        assertEquals(5.0, mapa.uiState.value.raioKm)
        assertTrue(mapa.uiState.value.lojas.isEmpty())
        assertFalse(mapa.uiState.value.isLoading)
    }

    @Test
    fun mapaConsultaComMenosDeDoisCaracteresCancelaBuscaPendente() = runTest {
        val sugestao = sugestaoFixture()
        val consultas = mutableListOf<String>()
        api.onSugerirEnderecos = { query, _ ->
            consultas += query
            respostaOk(listOf(sugestao))
        }
        val mapa = criarMapa()
        runCurrent()

        mapa.onEnderecoQueryChange("Aracaju")
        advanceUntilIdle()
        assertEquals(listOf(sugestao), mapa.uiState.value.sugestoes)

        mapa.onEnderecoQueryChange("Rua")
        runCurrent()
        advanceTimeBy(100)
        mapa.onEnderecoQueryChange(" R ")
        advanceUntilIdle()

        assertEquals(listOf("Aracaju"), consultas)
        assertTrue(mapa.uiState.value.sugestoes.isEmpty())
        assertFalse(mapa.uiState.value.carregandoSugestoes)
    }

    @Test
    fun mapaBuscaSugestoesAposDebounceParaConsultaComDoisCaracteres() = runTest {
        val sugestao = sugestaoFixture()
        val consultas = mutableListOf<Pair<String, Int>>()
        api.onSugerirEnderecos = { query, limite ->
            consultas += query to limite
            respostaOk(listOf(sugestao))
        }
        val mapa = criarMapa()
        runCurrent()

        mapa.onEnderecoQueryChange("  Ar  ")
        runCurrent()
        advanceTimeBy(349)
        runCurrent()
        assertTrue(consultas.isEmpty())

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("Ar" to 8), consultas)
        assertEquals(listOf(sugestao), mapa.uiState.value.sugestoes)
        assertFalse(mapa.uiState.value.carregandoSugestoes)
    }

    @Test
    fun mapaSelecionarSugestaoAtualizaLocalizacaoCompartilhada() = runTest {
        val sugestao = sugestaoFixture()
        val coordenadas = mutableListOf<Pair<Double?, Double?>>()
        api.onListarLojas = { lat, lon, _, _ ->
            coordenadas += lat to lon
            respostaOk(emptyList())
        }
        api.onSugerirEnderecos = { _, _ -> respostaOk(listOf(sugestao)) }
        val mapa = criarMapa()
        runCurrent()
        mapa.abrirSeletorEndereco()
        mapa.onEnderecoQueryChange("Aracaju")
        advanceUntilIdle()
        assertTrue(mapa.uiState.value.enderecoDialogAberto)

        mapa.selecionarSugestao(mapa.uiState.value.sugestoes.single())
        runCurrent()

        val esperado = GeoPoint(sugestao.latitude, sugestao.longitude, "Aracaju - SE")
        assertEquals(esperado, locationState.currentPoint)
        assertFalse(locationState.state.value.isGps)
        assertEquals(locationState.state.value, mapa.uiState.value.location)
        assertFalse(mapa.uiState.value.enderecoDialogAberto)
        assertEquals(2, coordenadas.size)
        assertEquals(esperado.latitude to esperado.longitude, coordenadas.last())
    }

    @Test
    fun ofertaCalculaCompatibilidadeAoCarregarEQuandoMotoAtivaMuda() = runTest {
        val motoCompativel = motoFixture()
        val modeloCompativel = ModeloMotoDto(
            id = motoCompativel.modeloMotoId,
            marca = motoCompativel.marca,
            modelo = motoCompativel.modelo,
        )
        val outroModeloCompativel = ModeloMotoDto(id = 77, marca = "Yamaha", modelo = "Fazer 250")
        val oferta = ofertaFixture(listOf(outroModeloCompativel, modeloCompativel))
        val activeMotoStore = InMemoryActiveMotoStorage(motoCompativel)
        val detalhe = criarOferta(oferta, activeMotoStore)
        runCurrent()

        assertEquals(oferta, detalhe.uiState.value.oferta)
        assertEquals(motoCompativel, detalhe.uiState.value.activeMoto)
        assertTrue(detalhe.uiState.value.compativelComMotoAtiva)

        val motoIncompativel = motoCompativel.copy(id = "moto-incompativel", modeloMotoId = 999)
        activeMotoStore.setActiveMoto(motoIncompativel)
        runCurrent()
        assertEquals(motoIncompativel, detalhe.uiState.value.activeMoto)
        assertFalse(detalhe.uiState.value.compativelComMotoAtiva)

        activeMotoStore.setActiveMoto(motoCompativel)
        runCurrent()
        assertTrue(detalhe.uiState.value.compativelComMotoAtiva)

        activeMotoStore.clear()
        runCurrent()
        assertNull(detalhe.uiState.value.activeMoto)
        assertFalse(detalhe.uiState.value.compativelComMotoAtiva)
    }

    @Test
    fun ofertaRejeitaCompatibilidadeQuandoAnoForaDaFaixa() = runTest {
        val moto = motoFixture().copy(anoFabricacao = 2012)
        val modeloFaixaRestrita = ModeloMotoDto(
            id = moto.modeloMotoId,
            marca = moto.marca,
            modelo = moto.modelo,
            anoInicio = 2016,
            anoFim = 2026,
        )
        val activeMotoStore = InMemoryActiveMotoStorage(moto)
        val detalhe = criarOferta(ofertaFixture(listOf(modeloFaixaRestrita)), activeMotoStore)
        runCurrent()

        assertFalse(detalhe.uiState.value.compativelComMotoAtiva)

        activeMotoStore.setActiveMoto(moto.copy(anoFabricacao = 2022))
        runCurrent()
        assertTrue(detalhe.uiState.value.compativelComMotoAtiva)
    }

    @Test
    fun ofertaRegistraCliqueParaEstoqueDoDetalhe() = runTest {
        val oferta = ofertaFixture(emptyList())
        val cliques = mutableListOf<String>()
        api.onRegistrarClique = { id ->
            cliques += id
            SimpleSuccessResponse(success = true)
        }
        val detalhe = criarOferta(oferta, InMemoryActiveMotoStorage())
        runCurrent()
        assertTrue(cliques.isEmpty())

        detalhe.registrarCliqueAssincrono()
        runCurrent()

        assertEquals(listOf(oferta.estoqueId), cliques)
    }

    private fun criarMapa() = MapaViewModel(LojaRepository(api), locationState).also { viewModel = it }

    private fun criarOferta(oferta: OfertaDetalheDto, activeMotoStore: InMemoryActiveMotoStorage): OfertaDetalheViewModel {
        api.onObterDetalheOferta = { id, _, _ ->
            assertEquals(oferta.estoqueId, id)
            respostaOk(oferta)
        }
        return OfertaDetalheViewModel(
            estoqueId = oferta.estoqueId,
            ofertaRepository = OfertaRepository(api),
            activeMotoStore = activeMotoStore,
            locationState = locationState,
        ).also { viewModel = it }
    }

    private fun sugestaoFixture() = LocalizacaoSugestaoDto(
        displayName = "Aracaju, Sergipe, Brasil",
        titulo = "Aracaju",
        nomeFormatadoPadrao = "Aracaju - SE",
        latitude = -10.9472,
        longitude = -37.0731,
    )

    private fun ofertaFixture(compatibilidades: List<ModeloMotoDto>) = OfertaDetalheDto(
        estoqueId = "oferta-1",
        peca = PecaDto(id = 1, nome = "Pastilha de freio", categoria = "Freios"),
        loja = LojaDto(id = "loja-1", nomeFantasia = "Moto Norte"),
        compatibilidades = compatibilidades,
        quantidadeEstoque = 2,
        precoVenda = 49.9,
        emPromocao = false,
        precoEfetivo = 49.9,
        promocaoAtiva = false,
        visualizacoes = 0,
        cliques = 0,
    )
}
