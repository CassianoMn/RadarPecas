package br.com.radarpecas.android

import androidx.lifecycle.viewModelScope
import br.com.radarpecas.android.core.data.AuthRepository
import br.com.radarpecas.android.core.data.LojistaRepository
import br.com.radarpecas.android.core.network.AtualizarPromocaoRequest
import br.com.radarpecas.android.core.network.CreateEstoqueRequest
import br.com.radarpecas.android.core.network.CreateLojaRequest
import br.com.radarpecas.android.core.network.CreatePecaRequest
import br.com.radarpecas.android.core.network.EstoqueItemDto
import br.com.radarpecas.android.core.network.ItemMaisProcuradoRegiaoDto
import br.com.radarpecas.android.core.network.LocalizacaoSugestaoDto
import br.com.radarpecas.android.core.network.ModeloMotoDto
import br.com.radarpecas.android.core.network.PagedResult
import br.com.radarpecas.android.core.network.PecaDetalheDto
import br.com.radarpecas.android.core.network.UpdateEstoqueRequest
import br.com.radarpecas.android.core.network.UpdateLojaRequest
import br.com.radarpecas.android.core.network.UpdatePecaRequest
import br.com.radarpecas.android.core.network.UserProfileDto
import br.com.radarpecas.android.core.util.DEFAULT_HORARIOS_LOJA
import br.com.radarpecas.android.core.util.addDaysIsoUtc
import br.com.radarpecas.android.core.util.todayIsoUtc
import br.com.radarpecas.android.ui.features.lojista.FiltroOfertas
import br.com.radarpecas.android.ui.features.lojista.FiltroProcurados
import br.com.radarpecas.android.ui.features.lojista.FiltroStatusEstoque
import br.com.radarpecas.android.ui.features.lojista.LojistaViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class LojistaViewModelTest {
    @get:Rule
    val mainDispatcherRule: TestRule = MainDispatcherRule()

    private val api = FakeRadarPecasApi()
    private val activeMotoStore = InMemoryActiveMotoStorage()
    private val sessions = InMemorySessionHolder(sessaoLojistaFixture())
    private val authRepository = AuthRepository(api, sessions, activeMotoStore)
    private lateinit var viewModel: LojistaViewModel

    @After
    fun cancelarCorrotinas() {
        if (::viewModel.isInitialized) viewModel.viewModelScope.cancel()
    }

    @Test
    fun lojistaAutenticadoCarregaLojaDashboardEEstoquePaginadoEmParalelo() = runTest {
        val loja = lojaFixture()
        val item1 = estoqueItemFixture(id = "est-1", pecaId = 10, nomePeca = "Pastilha Dianteira")
        val item2 = estoqueItemFixture(id = "est-2", pecaId = 11, nomePeca = "Óleo 10W30", quantidadeEstoque = 2)
        val peca10 = pecaFixture(id = 10, nome = "Pastilha Dianteira")
        val peca20 = pecaFixture(id = 20, nome = "Vela Iridium")
        val modelo = ModeloMotoDto(id = 1, marca = "Honda", modelo = "CG 160")

        api.onObterMinhaLoja = { respostaOk(loja) }
        api.onObterDashboardLojista = { respostaOk(dashboardLojistaFixture(loja.id, itensCritico = listOf(item2))) }
        api.onListarEstoqueLoja = { _, _, _, page, _ ->
            if (page == 1) {
                respostaOk(PagedResult(items = listOf(item1), totalCount = 2, page = 1, pageSize = 100, totalPages = 2, hasNextPage = true))
            } else {
                respostaOk(PagedResult(items = listOf(item2), totalCount = 2, page = 2, pageSize = 100, totalPages = 2, hasNextPage = false))
            }
        }
        api.onListarPecas = { _, _, _, _, _ ->
            respostaOk(PagedResult(items = listOf(peca10, peca20), totalCount = 2, page = 1, pageSize = 100, totalPages = 1))
        }
        api.onListarCategorias = { respostaOk(listOf("Freios", "Filtros Especiais")) }
        api.onListarModelosMoto = { _, _ -> respostaOk(listOf(modelo)) }

        criarViewModel()
        runCurrent()

        val state = viewModel.uiState.value
        assertTrue(state.isAuthenticated)
        assertTrue(state.isLojista)
        assertFalse(state.isLoading)
        assertFalse(state.lojaNaoEncontrada)
        assertEquals(loja, state.loja)
        assertEquals(listOf(item1, item2), state.estoque)
        assertEquals(listOf(peca20), state.pecasDisponiveisParaAdicionar)
        assertTrue("Filtros Especiais" in state.categoriasDisponiveis)
        assertEquals(listOf(modelo), state.modelosMoto)
        assertNull(state.errorMessage)
        assertNull(state.catalogoError)
        assertNull(state.modelosError)
    }

    @Test
    fun loja404SinalizaCriacaoInicialECriaLojaComSucesso() = runTest {
        val lojaCriada = lojaFixture(id = "loja-nova", nomeFantasia = "Moto Peças Sergipe")
        var jaCriada = false
        api.onObterMinhaLoja = {
            if (!jaCriada) throw httpException(404, """{"success":false,"message":"Loja não encontrada."}""")
            respostaOk(lojaCriada)
        }
        api.onCriarLoja = { req ->
            jaCriada = true
            assertEquals("Moto Peças Sergipe", req.nomeFantasia)
            respostaOk(lojaCriada)
        }
        api.onGetProfile = {
            respostaOk(
                UserProfileDto(
                    id = "lojista-a",
                    nome = "Sodré",
                    email = "lojista-a@example.test",
                    tipoUsuario = "LOJISTA",
                    dataCadastro = "2026-12-01T00:00:00Z",
                    lojaId = lojaCriada.id,
                    nomeLoja = lojaCriada.nomeFantasia,
                ),
            )
        }
        api.onObterDashboardLojista = { respostaOk(dashboardLojistaFixture(lojaCriada.id)) }
        api.onListarEstoqueLoja = { _, _, _, _, _ -> respostaOk(PagedResult()) }
        api.onListarPecas = { _, _, _, _, _ -> respostaOk(PagedResult()) }

        criarViewModel()
        runCurrent()

        assertTrue(viewModel.uiState.value.lojaNaoEncontrada)
        assertNull(viewModel.uiState.value.errorMessage)

        var sucesso = false
        viewModel.criarLojaInicial(
            CreateLojaRequest(
                nomeFantasia = "  Moto Peças Sergipe ",
                enderecoCompleto = "Rua Percílio Andrade, 100, Itabaiana - SE",
            ),
        ) { sucesso = true }
        runCurrent()

        assertTrue(sucesso)
        assertFalse(viewModel.uiState.value.lojaNaoEncontrada)
        assertEquals(lojaCriada, viewModel.uiState.value.loja)
        assertEquals("loja-nova", authRepository.session.value?.lojaId)
    }

    @Test
    fun falhasNasConsultasAuxiliaresSaoExpostasSemMascararEstadoVazio() = runTest {
        val loja = lojaFixture()
        var falharAuxiliares = true
        api.onObterMinhaLoja = { respostaOk(loja) }
        api.onObterDashboardLojista = { respostaOk(dashboardLojistaFixture(loja.id)) }
        api.onListarEstoqueLoja = { _, _, _, _, _ -> respostaOk(PagedResult(items = listOf(estoqueItemFixture()))) }
        api.onListarPecas = { _, _, _, _, _ ->
            if (falharAuxiliares) throw IOException("timeout")
            respostaOk(PagedResult(items = listOf(pecaFixture(id = 30, nome = "Corrente DID"))))
        }
        api.onListarModelosMoto = { _, _ ->
            if (falharAuxiliares) throw IOException("timeout")
            respostaOk(listOf(ModeloMotoDto(id = 5, marca = "Yamaha", modelo = "FZ25")))
        }

        criarViewModel()
        runCurrent()

        var state = viewModel.uiState.value
        assertNull(state.errorMessage)
        assertNotNull(state.catalogoError)
        assertNotNull(state.modelosError)
        assertTrue(state.pecasCatalogo.isEmpty())

        falharAuxiliares = false
        viewModel.recarregarAuxiliares()
        runCurrent()

        state = viewModel.uiState.value
        assertNull(state.catalogoError)
        assertNull(state.modelosError)
        assertEquals(1, state.pecasCatalogo.size)
        assertEquals(1, state.modelosMoto.size)
    }

    @Test
    fun filtrosDeEstoqueOfertasEProcuradosFiltramCorretamente() = runTest {
        val loja = lojaFixture()
        val hoje = todayIsoUtc()
        val itemNormal = estoqueItemFixture(id = "e1", pecaId = 1, nomePeca = "Pastilha", quantidadeEstoque = 10)
        val itemBaixo = estoqueItemFixture(
            id = "e2",
            pecaId = 2,
            nomePeca = "Cabo Embreagem",
            categoriaPeca = "Cabos",
            quantidadeEstoque = 2,
            alertaEstoqueMinimo = 3,
            emPromocao = true,
            precoPromocional = 25.0,
            dataFimPromocao = addDaysIsoUtc(2, hoje),
            visualizacoes = 95,
        )
        val itemZerado = estoqueItemFixture(
            id = "e3",
            pecaId = 3,
            nomePeca = "Bateria 5Ah",
            categoriaPeca = "Elétrica",
            quantidadeEstoque = 0,
            alertaEstoqueMinimo = 2,
            emPromocao = true,
            precoPromocional = 140.0,
            dataFimPromocao = addDaysIsoUtc(10, hoje),
            visualizacoes = 30,
        )
        val procurados = listOf(
            ItemMaisProcuradoRegiaoDto(
                pecaId = 1,
                nomePeca = "Pastilha",
                categoria = "Freios",
                crescimentoPercentual = 10,
                quantidadeEstoqueLoja = 10,
                estoqueIdLoja = "e1",
            ),
            ItemMaisProcuradoRegiaoDto(
                pecaId = 99,
                nomePeca = "Kit Relação Vaz",
                categoria = "Transmissão",
                crescimentoPercentual = 35,
                quantidadeEstoqueLoja = 0,
                estoqueIdLoja = null,
            ),
        )

        api.onObterMinhaLoja = { respostaOk(loja) }
        api.onObterDashboardLojista = { respostaOk(dashboardLojistaFixture(loja.id, procurados = procurados)) }
        api.onListarEstoqueLoja = { _, _, _, _, _ ->
            respostaOk(PagedResult(items = listOf(itemNormal, itemBaixo, itemZerado)))
        }

        criarViewModel()
        runCurrent()

        viewModel.onFiltroStatusEstoqueChange(FiltroStatusEstoque.ESTOQUE_BAIXO)
        assertEquals(listOf("e2", "e3"), viewModel.uiState.value.estoqueFiltrado.map { it.id })

        viewModel.onFiltroStatusEstoqueChange(FiltroStatusEstoque.ZERADO)
        assertEquals(listOf("e3"), viewModel.uiState.value.estoqueFiltrado.map { it.id })

        viewModel.onFiltroStatusEstoqueChange(FiltroStatusEstoque.EM_PROMOCAO)
        viewModel.onFiltroCategoriaEstoqueChange("Cabos")
        assertEquals(listOf("e2"), viewModel.uiState.value.estoqueFiltrado.map { it.id })

        assertEquals(1, viewModel.uiState.value.ofertasExpirandoCount)
        viewModel.onFiltroOfertasChange(FiltroOfertas.POPULARES)
        assertEquals(listOf("e2", "e3"), viewModel.uiState.value.ofertasAtivas.map { it.id })
        viewModel.onFiltroOfertasChange(FiltroOfertas.EXPIRANDO)
        assertEquals(listOf("e2"), viewModel.uiState.value.ofertasAtivas.map { it.id })

        viewModel.onFiltroProcuradosChange(FiltroProcurados.SEM_ESTOQUE)
        assertEquals(listOf(99), viewModel.uiState.value.procuradosFiltrados.map { it.pecaId })
        viewModel.onFiltroProcuradosChange(FiltroProcurados.EM_ALTA)
        assertEquals(listOf(99), viewModel.uiState.value.procuradosFiltrados.map { it.pecaId })
    }

    @Test
    fun editarEstoqueAtualizarFotoERemoverItemSincronizamEstado() = runTest {
        val loja = lojaFixture()
        var item = estoqueItemFixture(id = "est-1", pecaId = 10, quantidadeEstoque = 5, precoVenda = 60.0)
        val pecaDetalhe = PecaDetalheDto(
            id = 10,
            sku = "SKU-10",
            codigoEan = "7891234567890",
            nome = "Pastilha de Freio Cobreq",
            descricao = "Original",
            categoria = "Freios",
            fotoPecaUrl = "/seed/pastilha-freio.webp",
            especificacoes = "Semimetálica",
        )
        val pecaUpdates = mutableListOf<UpdatePecaRequest>()
        var estoqueRemovido = false

        api.onObterMinhaLoja = { respostaOk(loja) }
        api.onObterDashboardLojista = { respostaOk(dashboardLojistaFixture(loja.id)) }
        api.onListarEstoqueLoja = { _, _, _, _, _ ->
            respostaOk(PagedResult(items = if (estoqueRemovido) emptyList() else listOf(item)))
        }
        api.onAtualizarEstoque = { id, req ->
            assertEquals("est-1", id)
            assertEquals(UpdateEstoqueRequest(quantidadeEstoque = 15, alertaEstoqueMinimo = 4, precoVenda = 72.5), req)
            item = item.copy(quantidadeEstoque = req.quantidadeEstoque, alertaEstoqueMinimo = req.alertaEstoqueMinimo, precoVenda = req.precoVenda, precoEfetivo = req.precoVenda)
            respostaOk(item)
        }
        api.onObterPeca = { respostaOk(pecaDetalhe) }
        api.onAtualizarPeca = { id, req ->
            assertEquals(10, id)
            pecaUpdates += req
            respostaOk(pecaFixture(id = 10).copy(fotoPecaUrl = req.fotoPecaUrl))
        }
        api.onRemoverEstoque = { id ->
            assertEquals("est-1", id)
            estoqueRemovido = true
            respostaOk(true)
        }

        criarViewModel()
        runCurrent()

        var editOk = false
        viewModel.atualizarItemEstoque("est-1", quantidade = 15, alertaMinimo = 4, precoVenda = 72.5) {
            editOk = true
        }
        runCurrent()
        assertTrue(editOk)
        assertEquals(15, viewModel.uiState.value.estoque.single().quantidadeEstoque)
        assertEquals(72.5, viewModel.uiState.value.estoque.single().precoVenda, 0.001)

        var fotoOk = false
        viewModel.atualizarFotoPeca(10, "data:image/jpeg;base64,ABC") { fotoOk = true }
        runCurrent()
        assertTrue(fotoOk)
        assertEquals("SKU-10", pecaUpdates.single().sku)
        assertEquals("Semimetálica", pecaUpdates.single().especificacoes)
        assertEquals("data:image/jpeg;base64,ABC", viewModel.uiState.value.estoque.single().fotoPecaUrl)

        var remOk = false
        viewModel.removerItemEstoque("est-1") { remOk = true }
        runCurrent()
        assertTrue(remOk)
        assertTrue(viewModel.uiState.value.estoque.isEmpty())
    }

    @Test
    fun criarNovaPecaEPublicarEncerrarPromocaoValidamRegrasECumpremContratos() = runTest {
        val loja = lojaFixture()
        val listaEstoque = mutableListOf<EstoqueItemDto>()
        val createdPeca = pecaFixture(id = 55, nome = "Filtro Esportivo")
        var promoReqCapturada: AtualizarPromocaoRequest? = null

        api.onObterMinhaLoja = { respostaOk(loja) }
        api.onObterDashboardLojista = { respostaOk(dashboardLojistaFixture(loja.id)) }
        api.onListarEstoqueLoja = { _, _, _, _, _ -> respostaOk(PagedResult(items = listaEstoque.toList())) }
        api.onCriarPeca = { req: CreatePecaRequest ->
            assertEquals("Filtro Esportivo", req.nome)
            assertEquals(listOf(1, 2), req.modelosMotoIds)
            respostaOk(createdPeca)
        }
        api.onAdicionarEstoque = { req: CreateEstoqueRequest ->
            assertEquals(55, req.pecaId)
            val novoItem = estoqueItemFixture(
                id = "est-55",
                pecaId = 55,
                nomePeca = createdPeca.nome,
                precoVenda = req.precoVenda,
            )
            listaEstoque += novoItem
            respostaOk(novoItem)
        }
        api.onAtualizarPromocao = { id, req ->
            assertEquals("est-55", id)
            promoReqCapturada = req
            val atualizado = listaEstoque.first().copy(
                emPromocao = req.emPromocao,
                precoPromocional = req.precoPromocional,
                precoEfetivo = req.precoPromocional ?: listaEstoque.first().precoVenda,
                promocaoAtiva = req.emPromocao,
                dataInicioPromocao = req.dataInicioPromocao,
                dataFimPromocao = req.dataFimPromocao,
            )
            listaEstoque[0] = atualizado
            respostaOk(atualizado)
        }

        criarViewModel()
        runCurrent()

        var criou = false
        viewModel.criarNovaPecaEAdicionarAoEstoque(
            nome = "Filtro Esportivo",
            categoria = "Motor e Filtros",
            sku = "FLT-55",
            codigoEan = null,
            descricao = "Alta vazão",
            especificacoes = null,
            fotoPecaUrl = null,
            modelosMotoIds = listOf(1, 2),
            quantidade = 8,
            alertaMinimo = 2,
            precoVenda = 100.0,
            emPromocao = false,
            precoPromocional = null,
            dataInicioIso = null,
            dataFimIso = null,
        ) { criou = true }
        runCurrent()

        assertTrue(criou)
        assertEquals(1, viewModel.uiState.value.estoque.size)

        // Preço promocional >= preço de venda deve falhar localmente
        viewModel.publicarPromocao("est-55", precoPromocional = 100.0, dataInicioIso = "2026-12-01", dataFimIso = "2026-12-05")
        assertNotNull(viewModel.uiState.value.formError)
        assertNull(promoReqCapturada)

        // Publicação válida
        var pubOk = false
        viewModel.publicarPromocao("est-55", precoPromocional = 79.90, dataInicioIso = "2026-12-01", dataFimIso = "2026-12-08") {
            pubOk = true
        }
        runCurrent()
        assertTrue(pubOk)
        assertEquals(true, promoReqCapturada?.emPromocao)
        assertEquals(79.90, requireNotNull(viewModel.uiState.value.estoque.single().precoPromocional), 0.001)

        // Encerramento envia emPromocao = false
        viewModel.encerrarPromocao("est-55")
        runCurrent()
        assertEquals(false, promoReqCapturada?.emPromocao)
        assertFalse(viewModel.uiState.value.estoque.single().emPromocao)
    }

    @Test
    fun atualizarPerfilLojaRespeitaRegraDeCoordenadasEEnderecoAutocomplete() = runTest {
        val loja = lojaFixture(nomeFantasia = "Loja Antiga")
        val requests = mutableListOf<UpdateLojaRequest>()
        var perfilChamado = 0

        api.onObterMinhaLoja = { respostaOk(loja) }
        api.onObterDashboardLojista = { respostaOk(dashboardLojistaFixture(loja.id)) }
        api.onListarEstoqueLoja = { _, _, _, _, _ -> respostaOk(PagedResult()) }
        api.onSugerirEnderecos = { _, _ ->
            respostaOk(
                listOf(
                    LocalizacaoSugestaoDto(
                        displayName = "Av. Ivo de Carvalho, 120, Itabaiana - SE",
                        titulo = "Av. Ivo de Carvalho",
                        latitude = -10.688,
                        longitude = -37.429,
                    ),
                ),
            )
        }
        api.onAtualizarLoja = { _, req ->
            requests += req
            respostaOk(
                loja.copy(
                    nomeFantasia = req.nomeFantasia,
                    enderecoCompleto = req.enderecoCompleto,
                    latitude = req.latitude ?: -10.690,
                    longitude = req.longitude ?: -37.430,
                ),
            )
        }
        api.onGetProfile = {
            perfilChamado++
            respostaOk(
                UserProfileDto(
                    id = "lojista-a",
                    nome = "Sodré",
                    email = "lojista-a@example.test",
                    tipoUsuario = "LOJISTA",
                    dataCadastro = "2026-12-01T00:00:00Z",
                    lojaId = loja.id,
                    nomeLoja = "Loja Nova",
                ),
            )
        }

        criarViewModel()
        runCurrent()

        // Autocomplete debounce
        viewModel.buscarSugestoesEndereco("Ivo de")
        advanceTimeBy(400)
        runCurrent()
        assertEquals(1, viewModel.uiState.value.sugestoesEndereco.size)

        // Endereço alterado manualmente sem sugestão => latitude/longitude null para geocodificar
        viewModel.atualizarPerfilLoja(
            nomeFantasia = "Loja Nova",
            cnpj = loja.cnpj,
            telefoneContato = "79999991111",
            emailContato = "novo@loja.test",
            enderecoCompleto = "Rua Nova, 99, Itabaiana - SE",
            coordenadasSelecionadas = null,
            horarios = DEFAULT_HORARIOS_LOJA,
            fotoPerfilUrl = null,
            galeriaFotosUrls = emptyList(),
            ativa = true,
        )
        runCurrent()

        assertNull(requests[0].latitude)
        assertNull(requests[0].longitude)
        assertEquals(1, perfilChamado)
        assertEquals("Loja Nova", viewModel.uiState.value.loja?.nomeFantasia)

        // Endereço não alterado => preserva coordenadas atuais
        viewModel.atualizarPerfilLoja(
            nomeFantasia = "Loja Nova",
            cnpj = loja.cnpj,
            telefoneContato = "79999991111",
            emailContato = "novo@loja.test",
            enderecoCompleto = "Rua Nova, 99, Itabaiana - SE",
            coordenadasSelecionadas = null,
            horarios = DEFAULT_HORARIOS_LOJA,
            fotoPerfilUrl = null,
            galeriaFotosUrls = emptyList(),
            ativa = true,
        )
        runCurrent()

        assertEquals(-10.690, requireNotNull(requests[1].latitude), 0.001)
        assertEquals(-37.430, requireNotNull(requests[1].longitude), 0.001)
    }

    @Test
    fun criarNovaPecaSerializaEspecificacoesEReaproveitaPecaNoRetry() = runTest {
        val loja = lojaFixture()
        val listaEstoque = mutableListOf<EstoqueItemDto>()
        var criarPecaCalls = 0
        var adicionarEstoqueCalls = 0
        var especificacoesCapturada: String? = null

        api.onObterMinhaLoja = { respostaOk(loja) }
        api.onObterDashboardLojista = { respostaOk(dashboardLojistaFixture(loja.id)) }
        api.onListarEstoqueLoja = { _, _, _, _, _ -> respostaOk(PagedResult(items = listaEstoque.toList())) }
        api.onCriarPeca = { req ->
            criarPecaCalls++
            especificacoesCapturada = req.especificacoes
            respostaOk(pecaFixture(id = 77, nome = req.nome).copy(especificacoes = req.especificacoes))
        }
        api.onAdicionarEstoque = { req ->
            adicionarEstoqueCalls++
            if (adicionarEstoqueCalls == 1) {
                throw httpException(500, """{"success":false,"message":"Falha temporária ao adicionar estoque"}""")
            }
            assertEquals(77, req.pecaId)
            val novoItem = estoqueItemFixture(id = "est-77", pecaId = 77, nomePeca = "Óleo Motor", precoVenda = req.precoVenda)
            listaEstoque += novoItem
            respostaOk(novoItem)
        }

        criarViewModel()
        runCurrent()

        var ok = false
        viewModel.criarNovaPecaEAdicionarAoEstoque(
            nome = "Óleo Motor",
            categoria = "Lubrificantes",
            sku = null,
            codigoEan = null,
            descricao = null,
            especificacoes = "10W-30 Semissintetico 1L",
            fotoPecaUrl = null,
            modelosMotoIds = emptyList(),
            quantidade = 5,
            alertaMinimo = 1,
            precoVenda = 42.0,
            emPromocao = false,
            precoPromocional = null,
            dataInicioIso = null,
            dataFimIso = null,
        ) { ok = true }
        runCurrent()

        assertFalse(ok)
        assertEquals(1, criarPecaCalls)
        assertEquals(1, adicionarEstoqueCalls)
        assertEquals("""{"detalhes":"10W-30 Semissintetico 1L"}""", especificacoesCapturada)
        assertNotNull(viewModel.uiState.value.formError)

        // Retry após erro no estoque reaproveita a peça recém-criada sem duplicar POST /api/pecas
        viewModel.criarNovaPecaEAdicionarAoEstoque(
            nome = "Óleo Motor",
            categoria = "Lubrificantes",
            sku = null,
            codigoEan = null,
            descricao = null,
            especificacoes = "10W-30 Semissintetico 1L",
            fotoPecaUrl = null,
            modelosMotoIds = emptyList(),
            quantidade = 5,
            alertaMinimo = 1,
            precoVenda = 42.0,
            emPromocao = false,
            precoPromocional = null,
            dataInicioIso = null,
            dataFimIso = null,
        ) { ok = true }
        runCurrent()

        assertTrue(ok)
        assertEquals(1, criarPecaCalls)
        assertEquals(2, adicionarEstoqueCalls)
        assertEquals(1, viewModel.uiState.value.estoque.size)
    }

    @Test
    fun atualizarFotoPecaSincronizaDashboardECategoriasAlinhadas() = runTest {
        val loja = lojaFixture()
        val itemCritico = estoqueItemFixture(id = "est-crit", pecaId = 10, quantidadeEstoque = 1, alertaEstoqueMinimo = 3)
        val procurado = ItemMaisProcuradoRegiaoDto(pecaId = 10, nomePeca = "Pastilha", categoria = "Freios")
        val pecaDetalhe = PecaDetalheDto(id = 10, nome = "Pastilha", categoria = "Freios")

        api.onObterMinhaLoja = { respostaOk(loja) }
        api.onObterDashboardLojista = {
            respostaOk(dashboardLojistaFixture(loja.id, itensCritico = listOf(itemCritico), procurados = listOf(procurado)))
        }
        api.onListarEstoqueLoja = { _, _, _, _, _ -> respostaOk(PagedResult(items = listOf(itemCritico))) }
        api.onListarCategorias = { respostaOk(listOf("Freios", "Lubrificantes")) }
        api.onObterPeca = { respostaOk(pecaDetalhe) }
        api.onAtualizarPeca = { id, req ->
            respostaOk(pecaFixture(id = id).copy(fotoPecaUrl = req.fotoPecaUrl))
        }

        criarViewModel()
        runCurrent()

        assertFalse("Motor e Filtros" in viewModel.uiState.value.categorias)
        assertEquals("Freios", viewModel.uiState.value.categorias[0])
        assertEquals("Lubrificantes", viewModel.uiState.value.categorias[1])

        viewModel.atualizarFotoPeca(10, "data:image/jpeg;base64,NOVA")
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals("data:image/jpeg;base64,NOVA", state.estoque.single().fotoPecaUrl)
        assertEquals("data:image/jpeg;base64,NOVA", state.dashboard?.itensEstoqueCritico?.single()?.fotoPecaUrl)
        assertEquals("data:image/jpeg;base64,NOVA", state.dashboard?.maisProcuradosRegiao?.single()?.fotoPecaUrl)
    }

    @Test
    fun logoutLimpaEstadoDoPainel() = runTest {
        val loja = lojaFixture()
        api.onObterMinhaLoja = { respostaOk(loja) }
        api.onObterDashboardLojista = { respostaOk(dashboardLojistaFixture(loja.id)) }
        api.onListarEstoqueLoja = { _, _, _, _, _ -> respostaOk(PagedResult(items = listOf(estoqueItemFixture()))) }

        criarViewModel()
        runCurrent()
        assertTrue(viewModel.uiState.value.isLojista)
        assertEquals(1, viewModel.uiState.value.estoque.size)

        authRepository.logout()
        runCurrent()

        val state = viewModel.uiState.value
        assertFalse(state.isAuthenticated)
        assertFalse(state.isLojista)
        assertNull(state.loja)
        assertNull(state.dashboard)
        assertTrue(state.estoque.isEmpty())
    }

    @Test
    fun desativarEReativarLojaAtualizamEstado() = runTest {
        val loja = lojaFixture()
        api.onObterMinhaLoja = { respostaOk(loja) }
        api.onObterDashboardLojista = { respostaOk(dashboardLojistaFixture(loja.id)) }
        api.onListarEstoqueLoja = { _, _, _, _, _ -> respostaOk(PagedResult()) }
        api.onGetProfile = {
            respostaOk(
                UserProfileDto(
                    id = "lojista-a",
                    nome = "Sodré",
                    email = "lojista-a@example.test",
                    tipoUsuario = "LOJISTA",
                    dataCadastro = "2026-12-01T00:00:00Z",
                    lojaId = loja.id,
                    nomeLoja = loja.nomeFantasia,
                ),
            )
        }
        api.onDesativarLoja = { id ->
            assertEquals(loja.id, id)
            respostaOk(loja.copy(ativa = false))
        }
        api.onReativarLoja = { id ->
            assertEquals(loja.id, id)
            respostaOk(loja.copy(ativa = true))
        }

        criarViewModel()
        runCurrent()
        assertTrue(viewModel.uiState.value.loja!!.ativa)

        var desativou = false
        viewModel.desativarLoja { desativou = true }
        runCurrent()
        assertTrue(desativou)
        assertFalse(viewModel.uiState.value.loja!!.ativa)

        var reativou = false
        viewModel.reativarLoja { reativou = true }
        runCurrent()
        assertTrue(reativou)
        assertTrue(viewModel.uiState.value.loja!!.ativa)
    }

    @Test
    fun excluirLojaLimpaPainelESinalizaCadastroDeNovaLoja() = runTest {
        val loja = lojaFixture()
        api.onObterMinhaLoja = { respostaOk(loja) }
        api.onObterDashboardLojista = { respostaOk(dashboardLojistaFixture(loja.id)) }
        api.onListarEstoqueLoja = { _, _, _, _, _ -> respostaOk(PagedResult(items = listOf(estoqueItemFixture()))) }
        api.onGetProfile = {
            respostaOk(
                UserProfileDto(
                    id = "lojista-a",
                    nome = "Sodré",
                    email = "lojista-a@example.test",
                    tipoUsuario = "LOJISTA",
                    dataCadastro = "2026-12-01T00:00:00Z",
                    lojaId = null,
                    nomeLoja = null,
                ),
            )
        }
        api.onExcluirLoja = { id ->
            assertEquals(loja.id, id)
            respostaOk(true)
        }

        criarViewModel()
        runCurrent()
        assertNotNull(viewModel.uiState.value.loja)
        assertEquals(1, viewModel.uiState.value.estoque.size)

        var excluiu = false
        viewModel.excluirLoja { excluiu = true }
        runCurrent()

        val state = viewModel.uiState.value
        assertTrue(excluiu)
        assertNull(state.loja)
        assertNull(state.dashboard)
        assertTrue(state.estoque.isEmpty())
        assertTrue(state.lojaNaoEncontrada)
        assertNull(authRepository.session.value?.lojaId)
    }

    private fun criarViewModel() {
        viewModel = LojistaViewModel(LojistaRepository(api), authRepository)
    }

    private fun httpException(code: Int, body: String) = HttpException(
        Response.error<Unit>(code, body.toResponseBody("application/json".toMediaType())),
    )
}
