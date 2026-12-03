package br.com.radarpecas.android.ui.features.lojista

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.radarpecas.android.core.data.AuthRepository
import br.com.radarpecas.android.core.data.LojistaRepository
import br.com.radarpecas.android.core.network.ApiResult
import br.com.radarpecas.android.core.network.AtualizarPromocaoRequest
import br.com.radarpecas.android.core.network.CreateEstoqueRequest
import br.com.radarpecas.android.core.network.CreateLojaRequest
import br.com.radarpecas.android.core.network.CreatePecaRequest
import br.com.radarpecas.android.core.network.DashboardLojistaDto
import br.com.radarpecas.android.core.network.EstoqueItemDto
import br.com.radarpecas.android.core.network.ItemMaisProcuradoRegiaoDto
import br.com.radarpecas.android.core.network.LocalizacaoSugestaoDto
import br.com.radarpecas.android.core.network.LojaDto
import br.com.radarpecas.android.core.network.ModeloMotoDto
import br.com.radarpecas.android.core.network.PecaDto
import br.com.radarpecas.android.core.network.UpdateEstoqueRequest
import br.com.radarpecas.android.core.network.UpdateLojaRequest
import br.com.radarpecas.android.core.network.UpdatePecaRequest
import br.com.radarpecas.android.core.util.HorarioDia
import br.com.radarpecas.android.core.util.formatCurrencyBrl
import br.com.radarpecas.android.core.util.isOfertaExpirandoEmBreve
import br.com.radarpecas.android.core.util.isoDateToEpochMillis
import br.com.radarpecas.android.core.util.serializeEspecificacoesJson
import br.com.radarpecas.android.core.util.serializeHorariosEditor
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LojistaSecao(val label: String) {
    RESUMO("Resumo"),
    ESTOQUE("Estoque"),
    OFERTAS("Ofertas"),
    PROCURADOS("Procurados"),
    PERFIL_LOJA("Minha Loja"),
}

enum class FiltroStatusEstoque(val label: String) {
    TODOS("Todos"),
    ESTOQUE_BAIXO("Estoque baixo"),
    ZERADO("Zerado"),
    EM_PROMOCAO("Em promoção"),
}

enum class FiltroOfertas(val label: String) {
    TODAS("Todas"),
    POPULARES("Mais vistas"),
    EXPIRANDO("Expirando"),
}

enum class FiltroProcurados(val label: String) {
    TODOS("Todos"),
    SEM_ESTOQUE("Sem estoque"),
    EM_ALTA("Em alta"),
}

val CATEGORIAS_PADRAO = listOf(
    "Freios",
    "Transmissão",
    "Filtros",
    "Lubrificantes",
    "Ignição",
    "Elétrica",
    "Pneus",
    "Iluminação",
    "Cabos & Comandos",
    "Suspensão",
    "Motor",
    "Carenagem e Acessórios",
)

data class LojistaUiState(
    val isAuthenticated: Boolean = false,
    val isLojista: Boolean = false,
    val lojaNaoEncontrada: Boolean = false,
    val secaoAtiva: LojistaSecao = LojistaSecao.RESUMO,
    val loja: LojaDto? = null,
    val dashboard: DashboardLojistaDto? = null,
    val estoque: List<EstoqueItemDto> = emptyList(),
    val pecasCatalogo: List<PecaDto> = emptyList(),
    val categorias: List<String> = CATEGORIAS_PADRAO,
    val modelosMoto: List<ModeloMotoDto> = emptyList(),
    val errorMessage: String? = null,
    val catalogoError: String? = null,
    val modelosError: String? = null,
    val formError: String? = null,
    val feedbackMessage: String? = null,
    val buscaEstoque: String = "",
    val filtroCategoriaEstoque: String? = null,
    val filtroStatusEstoque: FiltroStatusEstoque = FiltroStatusEstoque.TODOS,
    val buscaOfertas: String = "",
    val filtroOfertas: FiltroOfertas = FiltroOfertas.TODAS,
    val buscaProcurados: String = "",
    val filtroProcurados: FiltroProcurados = FiltroProcurados.TODOS,
    val sugestoesEndereco: List<LocalizacaoSugestaoDto> = emptyList(),
    val isBuscandoEndereco: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isMutating: Boolean = false,
) {
    val categoriasDisponiveis: List<String>
        get() = (categorias + estoque.map { it.categoriaPeca })
            .filter(String::isNotBlank)
            .distinct()

    val estoqueFiltrado: List<EstoqueItemDto>
        get() {
            val termo = buscaEstoque.trim().lowercase()
            val catFiltro = filtroCategoriaEstoque?.trim()?.takeIf(String::isNotBlank)
            return estoque.filter { item ->
                val matchTermo = termo.isEmpty() ||
                    item.nomePeca.lowercase().contains(termo) ||
                    item.categoriaPeca.lowercase().contains(termo) ||
                    item.sku.orEmpty().lowercase().contains(termo) ||
                    item.codigoEan.orEmpty().lowercase().contains(termo) ||
                    item.descricaoCompatibilidade.orEmpty().lowercase().contains(termo)

                val matchCat = catFiltro == null || item.categoriaPeca.equals(catFiltro, ignoreCase = true)

                val matchStatus = when (filtroStatusEstoque) {
                    FiltroStatusEstoque.TODOS -> true
                    FiltroStatusEstoque.ESTOQUE_BAIXO -> item.estoqueBaixo
                    FiltroStatusEstoque.ZERADO -> item.quantidadeEstoque == 0
                    FiltroStatusEstoque.EM_PROMOCAO -> item.emPromocao || item.promocaoAtiva
                }

                matchTermo && matchCat && matchStatus
            }
        }

    val ofertasAtivas: List<EstoqueItemDto>
        get() {
            val termo = buscaOfertas.trim().lowercase()
            val filtradas = estoque
                .filter { it.emPromocao || it.promocaoAtiva }
                .filter { item ->
                    termo.isEmpty() ||
                        item.nomePeca.lowercase().contains(termo) ||
                        item.categoriaPeca.lowercase().contains(termo) ||
                        item.sku.orEmpty().lowercase().contains(termo) ||
                        item.codigoEan.orEmpty().lowercase().contains(termo)
                }
            return when (filtroOfertas) {
                FiltroOfertas.TODAS -> filtradas
                FiltroOfertas.POPULARES -> filtradas.sortedWith(
                    compareByDescending<EstoqueItemDto> { it.visualizacoes }
                        .thenByDescending { it.cliques },
                )
                FiltroOfertas.EXPIRANDO -> filtradas.filter { isOfertaExpirandoEmBreve(it.dataFimPromocao) }
            }
        }

    val ofertasExpirandoCount: Int
        get() = estoque.count {
            (it.emPromocao || it.promocaoAtiva) && isOfertaExpirandoEmBreve(it.dataFimPromocao)
        }

    val procuradosFiltrados: List<ItemMaisProcuradoRegiaoDto>
        get() {
            val termo = buscaProcurados.trim().lowercase()
            return dashboard?.maisProcuradosRegiao.orEmpty().filter { item ->
                val matchTermo = termo.isEmpty() ||
                    item.nomePeca.lowercase().contains(termo) ||
                    item.categoria.lowercase().contains(termo) ||
                    item.compatibilidadeResumo.lowercase().contains(termo)

                val matchFiltro = when (filtroProcurados) {
                    FiltroProcurados.TODOS -> true
                    FiltroProcurados.SEM_ESTOQUE -> item.quantidadeEstoqueLoja == 0
                    FiltroProcurados.EM_ALTA -> item.crescimentoPercentual >= 20
                }

                matchTermo && matchFiltro
            }
        }

    val pecasDisponiveisParaAdicionar: List<PecaDto>
        get() {
            val emEstoqueIds = estoque.mapTo(HashSet()) { it.pecaId }
            return pecasCatalogo.filter { it.id !in emEstoqueIds }
        }
}

class LojistaViewModel(
    private val lojistaRepository: LojistaRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private data class AccountIdentity(val userId: String, val isLojista: Boolean)

    private val initialSession = authRepository.session.value
    private var currentAccountId: String? = initialSession?.takeIf { it.isLojista }?.userId
    private var currentIsLojista: Boolean = initialSession?.isLojista == true

    private val _uiState = MutableStateFlow(
        LojistaUiState(
            isAuthenticated = initialSession != null,
            isLojista = currentIsLojista,
            isLoading = currentIsLojista,
        ),
    )
    val uiState = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var mutationJob: Job? = null
    private var auxJob: Job? = null
    private var enderecoJob: Job? = null
    private var pendingCreatedPeca: Pair<String, PecaDto>? = null

    init {
        viewModelScope.launch {
            authRepository.session
                .map { session -> session?.let { AccountIdentity(it.userId, it.isLojista) } }
                .distinctUntilChanged()
                .collect { identity ->
                    val novoUserId = identity?.takeIf { it.isLojista }?.userId
                    val mudouConta = currentAccountId != novoUserId ||
                        currentIsLojista != (identity?.isLojista == true)

                    if (mudouConta) {
                        loadJob?.cancel()
                        mutationJob?.cancel()
                        auxJob?.cancel()
                        enderecoJob?.cancel()
                        pendingCreatedPeca = null
                        currentAccountId = novoUserId
                        currentIsLojista = identity?.isLojista == true
                        _uiState.value = LojistaUiState(
                            isAuthenticated = identity != null,
                            isLojista = currentIsLojista,
                            isLoading = currentIsLojista,
                        )
                    } else {
                        _uiState.update { it.copy(isAuthenticated = identity != null) }
                    }

                    if (currentIsLojista && novoUserId != null) {
                        carregarTudo()
                    }
                }
        }
    }

    private fun contaAtual(): String? = currentAccountId?.takeIf { id ->
        val session = authRepository.session.value
        session != null && session.userId == id && session.isLojista
    }

    fun selecionarSecao(secao: LojistaSecao) {
        _uiState.update { it.copy(secaoAtiva = secao) }
    }

    fun onBuscaEstoqueChange(valor: String) {
        _uiState.update { it.copy(buscaEstoque = valor) }
    }

    fun onFiltroCategoriaEstoqueChange(categoria: String?) {
        _uiState.update {
            val nova = if (it.filtroCategoriaEstoque == categoria) null else categoria
            it.copy(filtroCategoriaEstoque = nova)
        }
    }

    fun onFiltroStatusEstoqueChange(status: FiltroStatusEstoque) {
        _uiState.update { it.copy(filtroStatusEstoque = status) }
    }

    fun onBuscaOfertasChange(valor: String) {
        _uiState.update { it.copy(buscaOfertas = valor) }
    }

    fun onFiltroOfertasChange(filtro: FiltroOfertas) {
        _uiState.update { it.copy(filtroOfertas = filtro) }
    }

    fun onBuscaProcuradosChange(valor: String) {
        _uiState.update { it.copy(buscaProcurados = valor) }
    }

    fun onFiltroProcuradosChange(filtro: FiltroProcurados) {
        _uiState.update { it.copy(filtroProcurados = filtro) }
    }

    fun carregarTudo(silencioso: Boolean = false) {
        val contaId = contaAtual() ?: return
        if (loadJob?.isActive == true || mutationJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            sincronizarPainel(contaId, silencioso = silencioso)
        }
    }

    private suspend fun sincronizarPainel(contaId: String, silencioso: Boolean) {
        _uiState.update { state ->
            state.copy(
                isLoading = if (silencioso && state.loja != null) state.isLoading else state.loja == null,
                isRefreshing = silencioso || state.loja != null,
                errorMessage = null,
            )
        }

        val lojaResult = lojistaRepository.obterMinhaLoja()
        if (contaAtual() != contaId) return

        when (lojaResult) {
            is ApiResult.Error -> {
                _uiState.update { state ->
                    if (lojaResult.httpCode == 404) {
                        state.copy(
                            loja = null,
                            lojaNaoEncontrada = true,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                        )
                    } else {
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = lojaResult.message,
                        )
                    }
                }
            }

            is ApiResult.Success -> {
                carregarDadosDaLoja(contaId, lojaResult.data)
            }
        }
    }

    private suspend fun carregarDadosDaLoja(contaId: String, loja: LojaDto) {
        val (dashResult, estoqueResult, pecasResult, categoriasResult, modelosResult) = coroutineScope {
            val d = async { lojistaRepository.obterDashboardLojista(loja.id) }
            val e = async { lojistaRepository.listarTodoEstoqueLoja(loja.id) }
            val p = async { lojistaRepository.listarCatalogoPecas() }
            val c = async { lojistaRepository.listarCategorias() }
            val m = async { lojistaRepository.listarModelosMoto() }
            PanelPayload(d.await(), e.await(), p.await(), c.await(), m.await())
        }
        if (contaAtual() != contaId) return

        val erroPrincipal = (dashResult as? ApiResult.Error)?.message
            ?: (estoqueResult as? ApiResult.Error)?.message

        _uiState.update { state ->
            state.copy(
                loja = loja,
                lojaNaoEncontrada = false,
                dashboard = (dashResult as? ApiResult.Success)?.data ?: state.dashboard,
                estoque = (estoqueResult as? ApiResult.Success)?.data ?: state.estoque,
                pecasCatalogo = (pecasResult as? ApiResult.Success)?.data ?: state.pecasCatalogo,
                categorias = mesclarCategorias(categoriasResult, state.categorias),
                modelosMoto = (modelosResult as? ApiResult.Success)?.data ?: state.modelosMoto,
                errorMessage = erroPrincipal,
                catalogoError = (pecasResult as? ApiResult.Error)?.message,
                modelosError = (modelosResult as? ApiResult.Error)?.message,
                isLoading = false,
                isRefreshing = false,
            )
        }
    }

    fun recarregarAuxiliares() {
        val contaId = contaAtual() ?: return
        if (auxJob?.isActive == true) return
        auxJob = viewModelScope.launch {
            _uiState.update { it.copy(catalogoError = null, modelosError = null) }
            val (pecasResult, categoriasResult, modelosResult) = coroutineScope {
                val p = async { lojistaRepository.listarCatalogoPecas() }
                val c = async { lojistaRepository.listarCategorias() }
                val m = async { lojistaRepository.listarModelosMoto() }
                Triple(p.await(), c.await(), m.await())
            }
            if (contaAtual() != contaId) return@launch
            _uiState.update { state ->
                state.copy(
                    pecasCatalogo = (pecasResult as? ApiResult.Success)?.data ?: state.pecasCatalogo,
                    categorias = mesclarCategorias(categoriasResult, state.categorias),
                    modelosMoto = (modelosResult as? ApiResult.Success)?.data ?: state.modelosMoto,
                    catalogoError = (pecasResult as? ApiResult.Error)?.message,
                    modelosError = (modelosResult as? ApiResult.Error)?.message,
                )
            }
        }
    }

    private fun mesclarCategorias(result: ApiResult<List<String>>, atual: List<String>): List<String> =
        when (result) {
            is ApiResult.Success -> (result.data + CATEGORIAS_PADRAO).filter(String::isNotBlank).distinct()
            is ApiResult.Error -> atual
        }

    private fun <T> runMutation(
        contaId: String,
        useFormError: Boolean = true,
        action: suspend () -> ApiResult<T>,
        onSuccess: suspend (T) -> Unit,
    ) {
        loadJob?.cancel()
        _uiState.update {
            it.copy(
                isMutating = true,
                formError = if (useFormError) null else it.formError,
                errorMessage = null,
            )
        }
        mutationJob = viewModelScope.launch {
            when (val result = action()) {
                is ApiResult.Error -> {
                    if (contaAtual() != contaId) return@launch
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            formError = if (useFormError) result.message else it.formError,
                            errorMessage = if (useFormError) it.errorMessage else result.message,
                        )
                    }
                }
                is ApiResult.Success -> {
                    if (contaAtual() != contaId) return@launch
                    onSuccess(result.data)
                }
            }
        }
    }

    fun criarLojaInicial(
        request: CreateLojaRequest,
        onSuccess: () -> Unit = {},
    ) {
        val contaId = contaAtual() ?: return
        if (mutationJob?.isActive == true) return

        val nome = request.nomeFantasia.trim()
        val endereco = request.enderecoCompleto.trim()
        val cnpj = request.cnpj?.trim()?.takeIf(String::isNotBlank)
        val email = request.emailContato?.trim()?.takeIf(String::isNotBlank)
        val erroValidacao = when {
            nome.length !in 2..150 -> "Informe o nome fantasia entre 2 e 150 caracteres."
            endereco.length !in 5..400 -> "Informe um endereço completo entre 5 e 400 caracteres."
            cnpj != null && (cnpj.length > 18 || cnpj.count(Char::isDigit) != 14) ->
                "O CNPJ deve ter 14 dígitos."
            email != null && !isEmailValido(email) -> "Informe um e-mail de contato válido."
            else -> null
        }
        if (erroValidacao != null) {
            _uiState.update { it.copy(formError = erroValidacao) }
            return
        }

        val payload = request.copy(
            nomeFantasia = nome,
            enderecoCompleto = endereco,
            cnpj = cnpj,
            emailContato = email,
            telefoneContato = request.telefoneContato?.trim()?.takeIf(String::isNotBlank),
        )
        runMutation(
            contaId = contaId,
            action = { lojistaRepository.criarLoja(payload) },
            onSuccess = { novaLoja ->
                authRepository.getProfile()
                if (contaAtual() != contaId) return@runMutation
                carregarDadosDaLoja(contaId, novaLoja)
                if (contaAtual() != contaId) return@runMutation
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        lojaNaoEncontrada = false,
                        feedbackMessage = "Loja cadastrada com sucesso!",
                    )
                }
                onSuccess()
            },
        )
    }

    fun atualizarItemEstoque(
        estoqueId: String,
        quantidade: Int,
        alertaMinimo: Int,
        precoVenda: Double,
        onSuccess: () -> Unit = {},
    ) {
        val contaId = contaAtual() ?: return
        val lojaId = _uiState.value.loja?.id ?: return
        if (mutationJob?.isActive == true) return

        val itemAtual = _uiState.value.estoque.firstOrNull { it.id == estoqueId }
        val precoPromoAtual = itemAtual?.takeIf { it.emPromocao || it.promocaoAtiva }?.precoPromocional
        val erroValidacao = when {
            quantidade < 0 -> "A quantidade em estoque não pode ser negativa."
            alertaMinimo < 0 -> "O alerta de estoque mínimo não pode ser negativo."
            !precoVenda.isFinite() || precoVenda <= 0.0 -> "O preço de venda deve ser maior que zero."
            precoPromoAtual != null && precoVenda <= precoPromoAtual ->
                "O preço de venda deve ser maior que o preço promocional atual (${formatCurrencyBrl(precoPromoAtual)})."
            else -> null
        }
        if (erroValidacao != null) {
            _uiState.update { it.copy(formError = erroValidacao) }
            return
        }

        val request = UpdateEstoqueRequest(
            quantidadeEstoque = quantidade,
            alertaEstoqueMinimo = alertaMinimo,
            precoVenda = precoVenda,
        )
        runMutation(
            contaId = contaId,
            action = { lojistaRepository.atualizarEstoque(estoqueId, request) },
            onSuccess = { atualizado ->
                _uiState.update { state ->
                    state.copy(estoque = state.estoque.map { if (it.id == estoqueId) atualizado else it })
                }
                atualizarDashboardEEstoque(contaId, lojaId)
                if (contaAtual() != contaId) return@runMutation
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        feedbackMessage = "Estoque e preço de \"${atualizado.nomePeca}\" atualizados.",
                    )
                }
                onSuccess()
            },
        )
    }

    fun atualizarFotoPeca(
        pecaId: Int,
        novaFotoUrl: String?,
        onSuccess: () -> Unit = {},
    ) {
        val contaId = contaAtual() ?: return
        if (mutationJob?.isActive == true) return

        runMutation(
            contaId = contaId,
            action = {
                val pecaResult = lojistaRepository.obterPeca(pecaId)
                if (pecaResult is ApiResult.Error) return@runMutation pecaResult
                val pecaAtual = (pecaResult as ApiResult.Success).data
                lojistaRepository.atualizarPeca(
                    pecaId,
                    UpdatePecaRequest(
                        sku = pecaAtual.sku,
                        codigoEan = pecaAtual.codigoEan,
                        nome = pecaAtual.nome,
                        descricao = pecaAtual.descricao,
                        categoria = pecaAtual.categoria,
                        fotoPecaUrl = novaFotoUrl?.trim()?.takeIf(String::isNotBlank),
                        especificacoes = pecaAtual.especificacoes,
                    ),
                )
            },
            onSuccess = { pecaAtualizada ->
                _uiState.update { state ->
                    state.copy(
                        dashboard = state.dashboard?.let { dash ->
                            dash.copy(
                                itensEstoqueCritico = dash.itensEstoqueCritico.map { item ->
                                    if (item.pecaId == pecaId) item.copy(fotoPecaUrl = pecaAtualizada.fotoPecaUrl) else item
                                },
                                maisProcuradosRegiao = dash.maisProcuradosRegiao.map { item ->
                                    if (item.pecaId == pecaId) item.copy(fotoPecaUrl = pecaAtualizada.fotoPecaUrl) else item
                                },
                            )
                        },
                        estoque = state.estoque.map { item ->
                            if (item.pecaId == pecaId) item.copy(fotoPecaUrl = pecaAtualizada.fotoPecaUrl) else item
                        },
                        pecasCatalogo = state.pecasCatalogo.map { peca ->
                            if (peca.id == pecaId) pecaAtualizada else peca
                        },
                        isMutating = false,
                        feedbackMessage = "Foto da peça atualizada com sucesso.",
                    )
                }
                onSuccess()
            },
        )
    }

    fun removerItemEstoque(
        estoqueId: String,
        onSuccess: () -> Unit = {},
    ) {
        val contaId = contaAtual() ?: return
        val lojaId = _uiState.value.loja?.id ?: return
        if (mutationJob?.isActive == true) return

        runMutation(
            contaId = contaId,
            useFormError = false,
            action = { lojistaRepository.removerEstoque(estoqueId) },
            onSuccess = {
                _uiState.update { state ->
                    state.copy(estoque = state.estoque.filterNot { it.id == estoqueId })
                }
                atualizarDashboardEEstoque(contaId, lojaId)
                if (contaAtual() != contaId) return@runMutation
                _uiState.update {
                    it.copy(isMutating = false, feedbackMessage = "Item removido do estoque.")
                }
                onSuccess()
            },
        )
    }

    fun publicarPromocao(
        estoqueId: String,
        precoPromocional: Double,
        dataInicioIso: String?,
        dataFimIso: String?,
        onSuccess: () -> Unit = {},
    ) {
        val contaId = contaAtual() ?: return
        val lojaId = _uiState.value.loja?.id ?: return
        if (mutationJob?.isActive == true) return

        val item = _uiState.value.estoque.firstOrNull { it.id == estoqueId }
        val inicio = dataInicioIso?.trim()?.takeIf(String::isNotBlank)
        val fim = dataFimIso?.trim()?.takeIf(String::isNotBlank)

        val erroValidacao = when {
            !precoPromocional.isFinite() || precoPromocional <= 0.0 ->
                "Informe um preço promocional maior que zero."
            item != null && precoPromocional >= item.precoVenda ->
                "O preço promocional deve ser menor que o preço de venda atual (${formatCurrencyBrl(item.precoVenda)})."
            datasPromocaoInvalidas(inicio, fim) ->
                "A data final da promoção não pode ser anterior à data inicial."
            else -> null
        }
        if (erroValidacao != null) {
            _uiState.update { it.copy(formError = erroValidacao) }
            return
        }

        val request = AtualizarPromocaoRequest(
            emPromocao = true,
            precoPromocional = precoPromocional,
            dataInicioPromocao = inicio,
            dataFimPromocao = fim,
        )
        runMutation(
            contaId = contaId,
            action = { lojistaRepository.atualizarPromocao(estoqueId, request) },
            onSuccess = { atualizado ->
                _uiState.update { state ->
                    state.copy(estoque = state.estoque.map { if (it.id == estoqueId) atualizado else it })
                }
                atualizarDashboardEEstoque(contaId, lojaId)
                if (contaAtual() != contaId) return@runMutation
                _uiState.update {
                    it.copy(isMutating = false, feedbackMessage = "Oferta publicada para \"${atualizado.nomePeca}\".")
                }
                onSuccess()
            },
        )
    }

    fun encerrarPromocao(estoqueId: String) {
        val contaId = contaAtual() ?: return
        val lojaId = _uiState.value.loja?.id ?: return
        if (mutationJob?.isActive == true) return

        val request = AtualizarPromocaoRequest(
            emPromocao = false,
            precoPromocional = null,
            dataInicioPromocao = null,
            dataFimPromocao = null,
        )
        runMutation(
            contaId = contaId,
            useFormError = false,
            action = { lojistaRepository.atualizarPromocao(estoqueId, request) },
            onSuccess = { atualizado ->
                _uiState.update { state ->
                    state.copy(estoque = state.estoque.map { if (it.id == estoqueId) atualizado else it })
                }
                atualizarDashboardEEstoque(contaId, lojaId)
                if (contaAtual() != contaId) return@runMutation
                _uiState.update {
                    it.copy(isMutating = false, feedbackMessage = "Promoção de \"${atualizado.nomePeca}\" encerrada.")
                }
            },
        )
    }

    fun adicionarPecaExistenteAoEstoque(
        pecaId: Int,
        quantidade: Int,
        alertaMinimo: Int,
        precoVenda: Double,
        emPromocao: Boolean,
        precoPromocional: Double?,
        dataInicioIso: String?,
        dataFimIso: String?,
        onSuccess: () -> Unit = {},
    ) {
        val contaId = contaAtual() ?: return
        val lojaId = _uiState.value.loja?.id ?: return
        if (mutationJob?.isActive == true) return

        val erroValidacao = validarCamposEstoque(
            quantidade = quantidade,
            alertaMinimo = alertaMinimo,
            precoVenda = precoVenda,
            emPromocao = emPromocao,
            precoPromocional = precoPromocional,
            dataInicioIso = dataInicioIso,
            dataFimIso = dataFimIso,
        )
        if (erroValidacao != null) {
            _uiState.update { it.copy(formError = erroValidacao) }
            return
        }

        val request = CreateEstoqueRequest(
            lojaId = lojaId,
            pecaId = pecaId,
            quantidadeEstoque = quantidade,
            alertaEstoqueMinimo = alertaMinimo,
            precoVenda = precoVenda,
            emPromocao = emPromocao,
            precoPromocional = precoPromocional.takeIf { emPromocao },
            dataInicioPromocao = dataInicioIso?.trim()?.takeIf { emPromocao && it.isNotBlank() },
            dataFimPromocao = dataFimIso?.trim()?.takeIf { emPromocao && it.isNotBlank() },
        )
        runMutation(
            contaId = contaId,
            action = { lojistaRepository.adicionarEstoque(request) },
            onSuccess = { criado ->
                atualizarDashboardEEstoque(contaId, lojaId)
                if (contaAtual() != contaId) return@runMutation
                _uiState.update {
                    it.copy(isMutating = false, feedbackMessage = "Produto \"${criado.nomePeca}\" adicionado ao estoque.")
                }
                onSuccess()
            },
        )
    }

    fun criarNovaPecaEAdicionarAoEstoque(
        nome: String,
        categoria: String,
        sku: String?,
        codigoEan: String?,
        descricao: String?,
        especificacoes: String?,
        fotoPecaUrl: String?,
        modelosMotoIds: List<Int>,
        quantidade: Int,
        alertaMinimo: Int,
        precoVenda: Double,
        emPromocao: Boolean,
        precoPromocional: Double?,
        dataInicioIso: String?,
        dataFimIso: String?,
        onSuccess: () -> Unit = {},
    ) {
        val contaId = contaAtual() ?: return
        val lojaId = _uiState.value.loja?.id ?: return
        if (mutationJob?.isActive == true) return

        val nomeTrim = nome.trim()
        val categoriaTrim = categoria.trim()
        val skuTrim = sku?.trim()?.takeIf(String::isNotBlank)
        val eanTrim = codigoEan?.trim()?.takeIf(String::isNotBlank)

        val erroPeca = when {
            nomeTrim.length !in 2..150 -> "O nome da peça deve ter entre 2 e 150 caracteres."
            categoriaTrim.isEmpty() || categoriaTrim.length > 50 ->
                "Informe uma categoria válida (até 50 caracteres)."
            skuTrim != null && skuTrim.length > 50 -> "O SKU deve ter até 50 caracteres."
            eanTrim != null && eanTrim.length > 13 -> "O código EAN deve ter até 13 caracteres."
            else -> null
        }
        val erroEstoque = validarCamposEstoque(
            quantidade = quantidade,
            alertaMinimo = alertaMinimo,
            precoVenda = precoVenda,
            emPromocao = emPromocao,
            precoPromocional = precoPromocional,
            dataInicioIso = dataInicioIso,
            dataFimIso = dataFimIso,
        )
        val erro = erroPeca ?: erroEstoque
        if (erro != null) {
            _uiState.update { it.copy(formError = erro) }
            return
        }

        val especificacoesJson = serializeEspecificacoesJson(especificacoes)
        val descricaoTrim = descricao?.trim()?.takeIf(String::isNotBlank)
        val fotoTrim = fotoPecaUrl?.trim()?.takeIf(String::isNotBlank)
        val modelosDistintos = modelosMotoIds.distinct()
        val fingerprint = listOf(
            contaId,
            lojaId,
            nomeTrim,
            categoriaTrim,
            skuTrim.orEmpty(),
            eanTrim.orEmpty(),
            descricaoTrim.orEmpty(),
            especificacoesJson.orEmpty(),
            fotoTrim.orEmpty(),
            modelosDistintos.joinToString(","),
        ).joinToString("|")

        loadJob?.cancel()
        _uiState.update { it.copy(isMutating = true, formError = null, errorMessage = null) }
        mutationJob = viewModelScope.launch {
            val pecaExistente = pendingCreatedPeca?.takeIf { it.first == fingerprint }?.second

            val novaPeca = pecaExistente ?: run {
                val createPecaReq = CreatePecaRequest(
                    sku = skuTrim,
                    codigoEan = eanTrim,
                    nome = nomeTrim,
                    descricao = descricaoTrim,
                    categoria = categoriaTrim,
                    fotoPecaUrl = fotoTrim,
                    especificacoes = especificacoesJson,
                    modelosMotoIds = modelosDistintos.takeIf { it.isNotEmpty() },
                )

                when (val pecaResult = lojistaRepository.criarPeca(createPecaReq)) {
                    is ApiResult.Error -> {
                        if (contaAtual() != contaId) return@launch
                        _uiState.update { it.copy(isMutating = false, formError = pecaResult.message) }
                        return@launch
                    }
                    is ApiResult.Success -> pecaResult.data
                }
            }
            if (contaAtual() != contaId) return@launch

            pendingCreatedPeca = fingerprint to novaPeca
            _uiState.update { state ->
                state.copy(
                    pecasCatalogo = (listOf(novaPeca) + state.pecasCatalogo).distinctBy { it.id },
                    categorias = (state.categorias + novaPeca.categoria).filter(String::isNotBlank).distinct(),
                )
            }

            val estoqueReq = CreateEstoqueRequest(
                lojaId = lojaId,
                pecaId = novaPeca.id,
                quantidadeEstoque = quantidade,
                alertaEstoqueMinimo = alertaMinimo,
                precoVenda = precoVenda,
                emPromocao = emPromocao,
                precoPromocional = precoPromocional.takeIf { emPromocao },
                dataInicioPromocao = dataInicioIso?.trim()?.takeIf { emPromocao && it.isNotBlank() },
                dataFimPromocao = dataFimIso?.trim()?.takeIf { emPromocao && it.isNotBlank() },
            )

            when (val estoqueResult = lojistaRepository.adicionarEstoque(estoqueReq)) {
                is ApiResult.Error -> {
                    if (contaAtual() != contaId) return@launch
                    _uiState.update { it.copy(isMutating = false, formError = estoqueResult.message) }
                }

                is ApiResult.Success -> {
                    if (pendingCreatedPeca?.first == fingerprint) {
                        pendingCreatedPeca = null
                    }
                    if (contaAtual() != contaId) return@launch
                    atualizarDashboardEEstoque(contaId, lojaId)
                    if (contaAtual() != contaId) return@launch
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = "Produto \"${novaPeca.nome}\" cadastrado e publicado no Radar.",
                        )
                    }
                    onSuccess()
                }
            }
        }
    }

    fun atualizarPerfilLoja(
        nomeFantasia: String,
        cnpj: String?,
        telefoneContato: String?,
        emailContato: String?,
        enderecoCompleto: String,
        coordenadasSelecionadas: Pair<Double, Double>?,
        horarios: List<HorarioDia>,
        fotoPerfilUrl: String?,
        galeriaFotosUrls: List<String>,
        ativa: Boolean,
        onSuccess: () -> Unit = {},
    ) {
        val contaId = contaAtual() ?: return
        val lojaAtual = _uiState.value.loja ?: return
        if (mutationJob?.isActive == true) return

        val nomeTrim = nomeFantasia.trim()
        val enderecoTrim = enderecoCompleto.trim()
        val cnpjTrim = cnpj?.trim()?.takeIf(String::isNotBlank)
        val telefoneTrim = telefoneContato?.trim()?.takeIf(String::isNotBlank)
        val emailTrim = emailContato?.trim()?.takeIf(String::isNotBlank)

        val fotosGaleriaLimpas = galeriaFotosUrls.filter(String::isNotBlank)
        val erroValidacao = when {
            nomeTrim.length !in 2..150 -> "Informe o nome fantasia entre 2 e 150 caracteres."
            enderecoTrim.length !in 5..400 -> "Informe um endereço completo entre 5 e 400 caracteres."
            cnpjTrim != null && (cnpjTrim.length > 18 || cnpjTrim.count(Char::isDigit) != 14) ->
                "O CNPJ deve ter 14 dígitos."
            telefoneTrim != null && telefoneTrim.length > 20 -> "O telefone deve ter até 20 caracteres."
            emailTrim != null && !isEmailValido(emailTrim) -> "Informe um e-mail de contato válido."
            fotosGaleriaLimpas.size > MAX_GALERIA_FOTOS ->
                "A galeria da loja pode ter no máximo $MAX_GALERIA_FOTOS fotos."
            else -> null
        }
        if (erroValidacao != null) {
            _uiState.update { it.copy(formError = erroValidacao) }
            return
        }

        // Mantém coordenadas atuais se o endereço não mudou; se mudou sem sugestão selecionada,
        // envia null/null para que o back-end execute a geocodificação automática do novo endereço.
        val enderecoMudou = enderecoTrim != lojaAtual.enderecoCompleto.trim()
        val (lat, lon) = when {
            coordenadasSelecionadas != null -> coordenadasSelecionadas.first to coordenadasSelecionadas.second
            enderecoMudou -> null to null
            else -> lojaAtual.latitude to lojaAtual.longitude
        }

        val request = UpdateLojaRequest(
            nomeFantasia = nomeTrim,
            cnpj = cnpjTrim,
            enderecoCompleto = enderecoTrim,
            latitude = lat,
            longitude = lon,
            telefoneContato = telefoneTrim,
            emailContato = emailTrim,
            horariosFuncionamento = serializeHorariosEditor(horarios),
            fotoPerfilUrl = fotoPerfilUrl?.trim()?.takeIf(String::isNotBlank),
            galeriaFotosUrls = fotosGaleriaLimpas,
            ativa = ativa,
        )
        runMutation(
            contaId = contaId,
            action = { lojistaRepository.atualizarLoja(lojaAtual.id, request) },
            onSuccess = { lojaAtualizada ->
                if (lojaAtualizada.nomeFantasia != lojaAtual.nomeFantasia) {
                    authRepository.getProfile()
                    if (contaAtual() != contaId) return@runMutation
                }
                _uiState.update {
                    it.copy(
                        loja = lojaAtualizada,
                        isMutating = false,
                        sugestoesEndereco = emptyList(),
                        feedbackMessage = "Perfil da loja atualizado com sucesso.",
                    )
                }
                onSuccess()
            },
        )
    }

    fun desativarLoja(onSuccess: () -> Unit = {}) = alterarStatusLoja(ativar = false, onSuccess = onSuccess)

    fun reativarLoja(onSuccess: () -> Unit = {}) = alterarStatusLoja(ativar = true, onSuccess = onSuccess)

    private fun alterarStatusLoja(ativar: Boolean, onSuccess: () -> Unit) {
        val contaId = contaAtual() ?: return
        val lojaAtual = _uiState.value.loja ?: return
        if (mutationJob?.isActive == true) return

        runMutation(
            contaId = contaId,
            useFormError = false,
            action = {
                if (ativar) lojistaRepository.reativarLoja(lojaAtual.id)
                else lojistaRepository.desativarLoja(lojaAtual.id)
            },
            onSuccess = { lojaAtualizada ->
                authRepository.getProfile()
                if (contaAtual() != contaId) return@runMutation
                _uiState.update {
                    it.copy(
                        loja = lojaAtualizada,
                        isMutating = false,
                        feedbackMessage = if (ativar) {
                            "Loja reativada com sucesso."
                        } else {
                            "Loja desativada com sucesso. Ela está oculta nas buscas públicas."
                        },
                    )
                }
                onSuccess()
            },
        )
    }

    fun excluirLoja(onSuccess: () -> Unit = {}) {
        val contaId = contaAtual() ?: return
        val lojaAtual = _uiState.value.loja ?: return
        if (mutationJob?.isActive == true) return

        runMutation(
            contaId = contaId,
            useFormError = false,
            action = { lojistaRepository.excluirLoja(lojaAtual.id) },
            onSuccess = {
                authRepository.getProfile()
                if (contaAtual() != contaId) return@runMutation
                _uiState.update {
                    it.copy(
                        loja = null,
                        dashboard = null,
                        estoque = emptyList(),
                        lojaNaoEncontrada = true,
                        secaoAtiva = LojistaSecao.RESUMO,
                        sugestoesEndereco = emptyList(),
                        isMutating = false,
                        feedbackMessage = "Loja excluída permanentemente.",
                    )
                }
                onSuccess()
            },
        )
    }

    fun buscarSugestoesEndereco(query: String) {
        enderecoJob?.cancel()
        val termo = query.trim()
        if (termo.length < 3) {
            _uiState.update { it.copy(sugestoesEndereco = emptyList(), isBuscandoEndereco = false) }
            return
        }
        val contaId = contaAtual() ?: return
        _uiState.update { it.copy(isBuscandoEndereco = true) }
        enderecoJob = viewModelScope.launch {
            delay(350)
            if (contaAtual() != contaId) return@launch
            when (val result = lojistaRepository.sugerirEnderecos(termo)) {
                is ApiResult.Success -> if (contaAtual() == contaId) {
                    _uiState.update { it.copy(sugestoesEndereco = result.data, isBuscandoEndereco = false) }
                }
                is ApiResult.Error -> if (contaAtual() == contaId) {
                    _uiState.update { it.copy(sugestoesEndereco = emptyList(), isBuscandoEndereco = false) }
                }
            }
        }
    }

    fun limparSugestoesEndereco() {
        enderecoJob?.cancel()
        _uiState.update { it.copy(sugestoesEndereco = emptyList(), isBuscandoEndereco = false) }
    }

    fun limparErrosFormulario() {
        _uiState.update { it.copy(formError = null) }
    }

    fun consumirFeedback(mensagem: String) {
        _uiState.update { if (it.feedbackMessage == mensagem) it.copy(feedbackMessage = null) else it }
    }

    private suspend fun atualizarDashboardEEstoque(contaId: String, lojaId: String) {
        val (dashResult, estoqueResult) = coroutineScope {
            val d = async { lojistaRepository.obterDashboardLojista(lojaId) }
            val e = async { lojistaRepository.listarTodoEstoqueLoja(lojaId) }
            d.await() to e.await()
        }
        if (contaAtual() != contaId) return
        _uiState.update { state ->
            state.copy(
                dashboard = (dashResult as? ApiResult.Success)?.data ?: state.dashboard,
                estoque = (estoqueResult as? ApiResult.Success)?.data ?: state.estoque,
            )
        }
    }

    private fun validarCamposEstoque(
        quantidade: Int,
        alertaMinimo: Int,
        precoVenda: Double,
        emPromocao: Boolean,
        precoPromocional: Double?,
        dataInicioIso: String?,
        dataFimIso: String?,
    ): String? {
        val inicio = dataInicioIso?.trim()?.takeIf(String::isNotBlank)
        val fim = dataFimIso?.trim()?.takeIf(String::isNotBlank)
        return when {
            quantidade < 0 -> "A quantidade em estoque não pode ser negativa."
            alertaMinimo < 0 -> "O alerta de estoque mínimo não pode ser negativo."
            !precoVenda.isFinite() || precoVenda <= 0.0 -> "O preço de venda deve ser maior que zero."
            emPromocao && (precoPromocional == null || !precoPromocional.isFinite() || precoPromocional <= 0.0) ->
                "Informe um preço promocional maior que zero."
            emPromocao && precoPromocional != null && precoPromocional >= precoVenda ->
                "O preço promocional deve ser menor que o preço de venda."
            emPromocao && datasPromocaoInvalidas(inicio, fim) ->
                "A data final da promoção não pode ser anterior à data inicial."
            else -> null
        }
    }

    private fun datasPromocaoInvalidas(inicio: String?, fim: String?): Boolean {
        if (inicio == null || fim == null) return false
        val inicioMillis = isoDateToEpochMillis(inicio)
        val fimMillis = isoDateToEpochMillis(fim)
        return if (inicioMillis != null && fimMillis != null) {
            inicioMillis > fimMillis
        } else {
            inicio > fim
        }
    }

    private fun isEmailValido(email: String): Boolean =
        email.length <= 150 && EMAIL_REGEX.matches(email)

    private data class PanelPayload(
        val dashboard: ApiResult<DashboardLojistaDto>,
        val estoque: ApiResult<List<EstoqueItemDto>>,
        val pecas: ApiResult<List<PecaDto>>,
        val categorias: ApiResult<List<String>>,
        val modelos: ApiResult<List<ModeloMotoDto>>,
    )

    companion object {
        private const val MAX_GALERIA_FOTOS = 12
        private val EMAIL_REGEX = Regex("""^[^\s@]+@[^\s@]+\.[^\s@]{2,}$""")

        fun factory(
            lojistaRepository: LojistaRepository,
            authRepository: AuthRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { LojistaViewModel(lojistaRepository, authRepository) }
        }
    }
}
