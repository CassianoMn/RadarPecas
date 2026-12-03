package br.com.radarpecas.android

import br.com.radarpecas.android.core.auth.AuthSession
import br.com.radarpecas.android.core.data.SessionHolder
import br.com.radarpecas.android.core.network.AddGaragemMotoRequest
import br.com.radarpecas.android.core.network.ApiResponse
import br.com.radarpecas.android.core.network.AtualizarPromocaoRequest
import br.com.radarpecas.android.core.network.AvaliacaoDto
import br.com.radarpecas.android.core.network.AvaliacoesResumoDto
import br.com.radarpecas.android.core.network.BuscaResultadoDto
import br.com.radarpecas.android.core.network.CreateEstoqueRequest
import br.com.radarpecas.android.core.network.CreateLojaRequest
import br.com.radarpecas.android.core.network.CreateModeloMotoRequest
import br.com.radarpecas.android.core.network.CreatePecaRequest
import br.com.radarpecas.android.core.network.CriarAvaliacaoRequest
import br.com.radarpecas.android.core.network.DashboardLojistaDto
import br.com.radarpecas.android.core.network.DeleteAccountRequest
import br.com.radarpecas.android.core.network.EstoqueItemDto
import br.com.radarpecas.android.core.network.GaragemItemDto
import br.com.radarpecas.android.core.network.HealthResponse
import br.com.radarpecas.android.core.network.ItemMaisProcuradoRegiaoDto
import br.com.radarpecas.android.core.network.LocalizacaoSugestaoDto
import br.com.radarpecas.android.core.network.LoginRequest
import br.com.radarpecas.android.core.network.LoginResponse
import br.com.radarpecas.android.core.network.LojaDto
import br.com.radarpecas.android.core.network.ModeloMotoDto
import br.com.radarpecas.android.core.network.OfertaDetalheDto
import br.com.radarpecas.android.core.network.OfertaMaisAcessadaDto
import br.com.radarpecas.android.core.network.PagedResult
import br.com.radarpecas.android.core.network.PecaDetalheDto
import br.com.radarpecas.android.core.network.PecaDto
import br.com.radarpecas.android.core.network.RadarPecasApi
import br.com.radarpecas.android.core.network.RefreshTokenRequest
import br.com.radarpecas.android.core.network.RegisterLojistaRequest
import br.com.radarpecas.android.core.network.RegisterMotociclistaRequest
import br.com.radarpecas.android.core.network.SimpleSuccessResponse
import br.com.radarpecas.android.core.network.UpdateEstoqueRequest
import br.com.radarpecas.android.core.network.UpdateGaragemMotoRequest
import br.com.radarpecas.android.core.network.UpdateLojaRequest
import br.com.radarpecas.android.core.network.UpdatePecaRequest
import br.com.radarpecas.android.core.network.UpdateProfileRequest
import br.com.radarpecas.android.core.network.UserProfileDto
import br.com.radarpecas.android.core.storage.ActiveMotoStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import retrofit2.Call

@OptIn(ExperimentalCoroutinesApi::class)
internal class MainDispatcherRule : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

internal class InMemorySessionHolder(initialSession: AuthSession? = null) : SessionHolder {
    private var currentSession = initialSession

    override fun getSession() = currentSession

    override fun saveSession(session: AuthSession) {
        currentSession = session
    }

    override fun clear() {
        currentSession = null
    }
}

internal class InMemoryActiveMotoStorage(initialMoto: GaragemItemDto? = null) : ActiveMotoStorage {
    private val mutableActiveMoto = MutableStateFlow(initialMoto)
    override val activeMoto = mutableActiveMoto.asStateFlow()

    override fun setActiveMoto(moto: GaragemItemDto?) {
        mutableActiveMoto.value = moto
    }
}

internal class FakeRadarPecasApi : RadarPecasApi {
    var onLogin: suspend (LoginRequest) -> ApiResponse<LoginResponse> = { chamadaNaoConfigurada("login") }
    var onRefreshSync: (RefreshTokenRequest) -> Call<ApiResponse<LoginResponse>> =
        { chamadaNaoConfigurada("refreshSync") }
    var onRegisterMotociclista: suspend (RegisterMotociclistaRequest) -> ApiResponse<LoginResponse> =
        { chamadaNaoConfigurada("registerMotociclista") }
    var onRegisterLojista: suspend (RegisterLojistaRequest) -> ApiResponse<LoginResponse> =
        { chamadaNaoConfigurada("registerLojista") }
    var onGetProfile: suspend () -> ApiResponse<UserProfileDto> = { chamadaNaoConfigurada("getProfile") }
    var onUpdateProfile: suspend (UpdateProfileRequest) -> ApiResponse<UserProfileDto> =
        { chamadaNaoConfigurada("updateProfile") }
    var onDeleteAccount: suspend (DeleteAccountRequest) -> ApiResponse<Boolean> =
        { chamadaNaoConfigurada("deleteAccount") }

    var onObterMinhaLoja: suspend () -> ApiResponse<LojaDto> = { chamadaNaoConfigurada("obterMinhaLoja") }
    var onCriarLoja: suspend (CreateLojaRequest) -> ApiResponse<LojaDto> = { chamadaNaoConfigurada("criarLoja") }
    var onAtualizarLoja: suspend (String, UpdateLojaRequest) -> ApiResponse<LojaDto> =
        { _, _ -> chamadaNaoConfigurada("atualizarLoja") }
    var onDesativarLoja: suspend (String) -> ApiResponse<LojaDto> = { chamadaNaoConfigurada("desativarLoja") }
    var onReativarLoja: suspend (String) -> ApiResponse<LojaDto> = { chamadaNaoConfigurada("reativarLoja") }
    var onExcluirLoja: suspend (String) -> ApiResponse<Boolean> = { chamadaNaoConfigurada("excluirLoja") }
    var onObterDashboardLojista: suspend (String) -> ApiResponse<DashboardLojistaDto> =
        { chamadaNaoConfigurada("obterDashboardLojista") }

    var onListarLojas: suspend (Double?, Double?, Double?, String?) -> ApiResponse<List<LojaDto>> =
        { _, _, _, _ -> respostaOk(emptyList()) }
    var onObterLoja: suspend (String, Double?, Double?) -> ApiResponse<LojaDto> =
        { _, _, _ -> chamadaNaoConfigurada("obterLoja") }
    var onListarEstoqueLoja: suspend (String, String?, Boolean?, Int, Int) -> ApiResponse<PagedResult<EstoqueItemDto>> =
        { _, _, _, page, pageSize -> respostaOk(PagedResult(page = page, pageSize = pageSize)) }
    var onObterAvaliacoes: suspend (String) -> ApiResponse<AvaliacoesResumoDto> =
        { chamadaNaoConfigurada("obterAvaliacoes") }
    var onAvaliarLoja: suspend (String, CriarAvaliacaoRequest) -> ApiResponse<AvaliacaoDto> =
        { _, _ -> chamadaNaoConfigurada("avaliarLoja") }

    var onBuscarOfertas: suspend (BuscaOfertasCall) -> ApiResponse<BuscaResultadoDto> =
        { respostaOk(BuscaResultadoDto(ofertas = PagedResult(page = it.page, pageSize = it.pageSize))) }
    var onObterDetalheOferta: suspend (String, Double?, Double?) -> ApiResponse<OfertaDetalheDto> =
        { _, _, _ -> chamadaNaoConfigurada("obterDetalheOferta") }
    var onRegistrarClique: suspend (String) -> SimpleSuccessResponse = { SimpleSuccessResponse(success = true) }
    var onListarCategorias: suspend () -> ApiResponse<List<String>> = { respostaOk(emptyList()) }

    var onAdicionarEstoque: suspend (CreateEstoqueRequest) -> ApiResponse<EstoqueItemDto> =
        { chamadaNaoConfigurada("adicionarEstoque") }
    var onAtualizarEstoque: suspend (String, UpdateEstoqueRequest) -> ApiResponse<EstoqueItemDto> =
        { _, _ -> chamadaNaoConfigurada("atualizarEstoque") }
    var onAtualizarPromocao: suspend (String, AtualizarPromocaoRequest) -> ApiResponse<EstoqueItemDto> =
        { _, _ -> chamadaNaoConfigurada("atualizarPromocao") }
    var onRemoverEstoque: suspend (String) -> ApiResponse<Boolean> =
        { chamadaNaoConfigurada("removerEstoque") }
    var onListarPecas: suspend (String?, String?, Int?, Int, Int) -> ApiResponse<PagedResult<PecaDto>> =
        { _, _, _, page, pageSize -> respostaOk(PagedResult(page = page, pageSize = pageSize)) }
    var onObterPeca: suspend (Int) -> ApiResponse<PecaDetalheDto> =
        { chamadaNaoConfigurada("obterPeca") }
    var onCriarPeca: suspend (CreatePecaRequest) -> ApiResponse<PecaDto> =
        { chamadaNaoConfigurada("criarPeca") }
    var onAtualizarPeca: suspend (Int, UpdatePecaRequest) -> ApiResponse<PecaDto> =
        { _, _ -> chamadaNaoConfigurada("atualizarPeca") }

    var onListarGaragem: suspend () -> ApiResponse<List<GaragemItemDto>> = { respostaOk(emptyList()) }
    var onObterMoto: suspend (String) -> ApiResponse<GaragemItemDto> = { chamadaNaoConfigurada("obterMoto") }
    var onAdicionarMoto: suspend (AddGaragemMotoRequest) -> ApiResponse<GaragemItemDto> =
        { chamadaNaoConfigurada("adicionarMoto") }
    var onAtualizarMoto: suspend (String, UpdateGaragemMotoRequest) -> ApiResponse<GaragemItemDto> =
        { _, _ -> chamadaNaoConfigurada("atualizarMoto") }
    var onRemoverMoto: suspend (String) -> ApiResponse<Boolean> = { chamadaNaoConfigurada("removerMoto") }
    var onListarModelosMoto: suspend (String?, String?) -> ApiResponse<List<ModeloMotoDto>> =
        { _, _ -> respostaOk(emptyList()) }
    var onCriarModelo: suspend (CreateModeloMotoRequest) -> ApiResponse<ModeloMotoDto> =
        { chamadaNaoConfigurada("criarModelo") }
    var onSugerirEnderecos: suspend (String, Int) -> ApiResponse<List<LocalizacaoSugestaoDto>> =
        { _, _ -> respostaOk(emptyList()) }

    override suspend fun health() = HealthResponse(status = "ok")
    override suspend fun login(request: LoginRequest) = onLogin(request)
    override fun refreshSync(request: RefreshTokenRequest) = onRefreshSync(request)
    override suspend fun registerMotociclista(request: RegisterMotociclistaRequest) = onRegisterMotociclista(request)
    override suspend fun registerLojista(request: RegisterLojistaRequest) = onRegisterLojista(request)
    override suspend fun getProfile() = onGetProfile()
    override suspend fun updateProfile(request: UpdateProfileRequest) = onUpdateProfile(request)
    override suspend fun deleteAccount(request: DeleteAccountRequest) = onDeleteAccount(request)

    override suspend fun obterMinhaLoja() = onObterMinhaLoja()
    override suspend fun criarLoja(request: CreateLojaRequest) = onCriarLoja(request)
    override suspend fun atualizarLoja(lojaId: String, request: UpdateLojaRequest) = onAtualizarLoja(lojaId, request)
    override suspend fun desativarLoja(lojaId: String) = onDesativarLoja(lojaId)
    override suspend fun reativarLoja(lojaId: String) = onReativarLoja(lojaId)
    override suspend fun excluirLoja(lojaId: String) = onExcluirLoja(lojaId)
    override suspend fun obterDashboardLojista(lojaId: String) = onObterDashboardLojista(lojaId)

    override suspend fun listarLojas(userLat: Double?, userLon: Double?, raioKm: Double?, busca: String?) =
        onListarLojas(userLat, userLon, raioKm, busca)

    override suspend fun listarLojasPaginadas(
        userLat: Double?,
        userLon: Double?,
        raioKm: Double?,
        busca: String?,
        ordenacao: String?,
        page: Int,
        pageSize: Int,
    ) = respostaOk(PagedResult<LojaDto>(page = page, pageSize = pageSize))

    override suspend fun obterLoja(id: String, userLat: Double?, userLon: Double?) =
        onObterLoja(id, userLat, userLon)

    override suspend fun listarEstoqueLoja(
        lojaId: String,
        busca: String?,
        apenasPromocao: Boolean?,
        page: Int,
        pageSize: Int,
    ) = onListarEstoqueLoja(lojaId, busca, apenasPromocao, page, pageSize)

    override suspend fun obterAvaliacoes(lojaId: String) = onObterAvaliacoes(lojaId)
    override suspend fun avaliarLoja(lojaId: String, request: CriarAvaliacaoRequest) = onAvaliarLoja(lojaId, request)

    override suspend fun buscarOfertas(
        termo: String?,
        categoria: String?,
        apenasPromocoes: Boolean?,
        apenasEmEstoque: Boolean?,
        marca: String?,
        precoMaximo: Double?,
        garagemVirtualId: String?,
        modeloMotoId: Int?,
        anoFabricacao: Int?,
        userLatitude: Double?,
        userLongitude: Double?,
        raioKm: Double?,
        ordenacao: String,
        page: Int,
        pageSize: Int,
    ) = onBuscarOfertas(
        BuscaOfertasCall(
            termo = termo,
            categoria = categoria,
            apenasPromocoes = apenasPromocoes,
            apenasEmEstoque = apenasEmEstoque,
            marca = marca,
            precoMaximo = precoMaximo,
            garagemVirtualId = garagemVirtualId,
            modeloMotoId = modeloMotoId,
            anoFabricacao = anoFabricacao,
            userLatitude = userLatitude,
            userLongitude = userLongitude,
            raioKm = raioKm,
            ordenacao = ordenacao,
            page = page,
            pageSize = pageSize,
        ),
    )

    override suspend fun obterDetalheOferta(estoqueId: String, userLat: Double?, userLon: Double?) =
        onObterDetalheOferta(estoqueId, userLat, userLon)

    override suspend fun registrarVisualizacao(estoqueId: String) = SimpleSuccessResponse(success = true)
    override suspend fun registrarClique(estoqueId: String) = onRegistrarClique(estoqueId)
    override suspend fun listarCategorias() = onListarCategorias()

    override suspend fun adicionarEstoque(request: CreateEstoqueRequest) = onAdicionarEstoque(request)
    override suspend fun atualizarEstoque(estoqueId: String, request: UpdateEstoqueRequest) =
        onAtualizarEstoque(estoqueId, request)

    override suspend fun atualizarPromocao(estoqueId: String, request: AtualizarPromocaoRequest) =
        onAtualizarPromocao(estoqueId, request)

    override suspend fun removerEstoque(estoqueId: String) = onRemoverEstoque(estoqueId)
    override suspend fun listarPecas(
        termo: String?,
        categoria: String?,
        modeloMotoId: Int?,
        page: Int,
        pageSize: Int,
    ) = onListarPecas(termo, categoria, modeloMotoId, page, pageSize)

    override suspend fun obterPeca(pecaId: Int) = onObterPeca(pecaId)
    override suspend fun criarPeca(request: CreatePecaRequest) = onCriarPeca(request)
    override suspend fun atualizarPeca(pecaId: Int, request: UpdatePecaRequest) = onAtualizarPeca(pecaId, request)

    override suspend fun listarGaragem() = onListarGaragem()
    override suspend fun obterMoto(id: String) = onObterMoto(id)
    override suspend fun adicionarMoto(request: AddGaragemMotoRequest) = onAdicionarMoto(request)
    override suspend fun atualizarMoto(id: String, request: UpdateGaragemMotoRequest) = onAtualizarMoto(id, request)
    override suspend fun removerMoto(id: String) = onRemoverMoto(id)
    override suspend fun listarModelosMoto(marca: String?, busca: String?) = onListarModelosMoto(marca, busca)
    override suspend fun listarMarcas() = respostaOk(emptyList<String>())
    override suspend fun criarModelo(request: CreateModeloMotoRequest) = onCriarModelo(request)

    override suspend fun sugerirEnderecos(query: String, limite: Int) = onSugerirEnderecos(query, limite)

    private fun chamadaNaoConfigurada(endpoint: String): Nothing =
        throw AssertionError("Configure a resposta de $endpoint no teste.")
}

internal data class BuscaOfertasCall(
    val termo: String?,
    val categoria: String?,
    val apenasPromocoes: Boolean?,
    val apenasEmEstoque: Boolean?,
    val marca: String?,
    val precoMaximo: Double?,
    val garagemVirtualId: String?,
    val modeloMotoId: Int?,
    val anoFabricacao: Int?,
    val userLatitude: Double?,
    val userLongitude: Double?,
    val raioKm: Double?,
    val ordenacao: String,
    val page: Int,
    val pageSize: Int,
)

internal fun <T> respostaOk(data: T) = ApiResponse(success = true, data = data)

internal fun sessaoFixture(userId: String = "usuario-a") = AuthSession(
    accessToken = "access-$userId",
    refreshToken = "refresh-$userId",
    userId = userId,
    nome = "Ana",
    email = "$userId@example.test",
    tipoUsuario = "MOTOCICLISTA",
)

internal fun sessaoLojistaFixture(
    userId: String = "lojista-a",
    lojaId: String? = "loja-a",
    nomeLoja: String? = "Itabaiana Motos",
) = AuthSession(
    accessToken = "access-$userId",
    refreshToken = "refresh-$userId",
    userId = userId,
    nome = "Sodré",
    email = "$userId@example.test",
    tipoUsuario = "LOJISTA",
    lojaId = lojaId,
    nomeLoja = nomeLoja,
)

internal fun motoFixture() = GaragemItemDto(
    id = "moto-a",
    usuarioId = "usuario-a",
    modeloMotoId = 42,
    marca = "Honda",
    modelo = "CG 160",
    anoFabricacao = 2022,
    apelido = "Minha CG",
)

internal fun lojaFixture(
    id: String = "loja-a",
    usuarioId: String = "lojista-a",
    nomeFantasia: String = "Itabaiana Motos",
) = LojaDto(
    id = id,
    usuarioId = usuarioId,
    nomeFantasia = nomeFantasia,
    cnpj = "12345678000190",
    enderecoCompleto = "Av. Dr. Luiz Magalhães, 500, Itabaiana - SE",
    latitude = -10.685,
    longitude = -37.425,
    telefoneContato = "79999990000",
    emailContato = "contato@itabaianamotos.test",
    horariosFuncionamento = """[{"dia":"Segunda","abre":"08:00","fecha":"18:00","fechado":false}]""",
    ativa = true,
    mediaAvaliacao = 4.8,
    totalAvaliacoes = 12,
)

internal fun pecaFixture(
    id: Int = 10,
    nome: String = "Pastilha de Freio Cobreq",
    categoria: String = "Freios",
) = PecaDto(
    id = id,
    sku = "COB-$id",
    codigoEan = "7891234567890",
    nome = nome,
    descricao = "Pastilha dianteira",
    categoria = categoria,
    fotoPecaUrl = "/seed/pastilha-freio.webp",
    especificacoes = "Semimetálica",
)

internal fun estoqueItemFixture(
    id: String = "est-1",
    lojaId: String = "loja-a",
    pecaId: Int = 10,
    nomePeca: String = "Pastilha de Freio Cobreq",
    categoriaPeca: String = "Freios",
    quantidadeEstoque: Int = 12,
    alertaEstoqueMinimo: Int = 3,
    precoVenda: Double = 65.90,
    emPromocao: Boolean = false,
    precoPromocional: Double? = null,
    dataInicioPromocao: String? = null,
    dataFimPromocao: String? = null,
    visualizacoes: Int = 20,
    cliques: Int = 5,
) = EstoqueItemDto(
    id = id,
    lojaId = lojaId,
    nomeLoja = "Itabaiana Motos",
    pecaId = pecaId,
    nomePeca = nomePeca,
    categoriaPeca = categoriaPeca,
    fotoPecaUrl = "/seed/pastilha-freio.webp",
    sku = "COB-$pecaId",
    codigoEan = "7891234567890",
    quantidadeEstoque = quantidadeEstoque,
    alertaEstoqueMinimo = alertaEstoqueMinimo,
    estoqueBaixo = quantidadeEstoque <= alertaEstoqueMinimo,
    precoVenda = precoVenda,
    emPromocao = emPromocao,
    precoPromocional = precoPromocional,
    precoEfetivo = if (emPromocao && precoPromocional != null) precoPromocional else precoVenda,
    dataInicioPromocao = dataInicioPromocao,
    dataFimPromocao = dataFimPromocao,
    promocaoAtiva = emPromocao && precoPromocional != null,
    visualizacoes = visualizacoes,
    cliques = cliques,
    descricaoCompatibilidade = "Honda CG 160",
    dataAtualizacao = "2026-12-01T12:00:00Z",
)

internal fun dashboardLojistaFixture(
    lojaId: String = "loja-a",
    itensCritico: List<EstoqueItemDto> = emptyList(),
    procurados: List<ItemMaisProcuradoRegiaoDto> = emptyList(),
) = DashboardLojistaDto(
    lojaId = lojaId,
    nomeLoja = "Itabaiana Motos",
    totalProdutosCadastrados = 2,
    totalItensEstoqueBaixo = itensCritico.size,
    totalOfertasAtivas = 1,
    buscasRadar24h = 34,
    totalVisualizacoesOfertas = 120,
    totalCliquesOfertas = 18,
    mediaAvaliacaoLoja = 4.8,
    totalAvaliacoes = 12,
    itensEstoqueCritico = itensCritico,
    ofertasMaisAcessadas = listOf(
        OfertaMaisAcessadaDto(
            estoqueId = "est-1",
            nomePeca = "Pastilha de Freio Cobreq",
            preco = 65.90,
            visualizacoes = 80,
            cliques = 12,
        ),
    ),
    maisProcuradosRegiao = procurados,
)
