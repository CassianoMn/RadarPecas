package br.com.radarpecas.android.core.data

import br.com.radarpecas.android.core.network.ApiResult
import br.com.radarpecas.android.core.network.AtualizarPromocaoRequest
import br.com.radarpecas.android.core.network.CreateEstoqueRequest
import br.com.radarpecas.android.core.network.CreateLojaRequest
import br.com.radarpecas.android.core.network.CreatePecaRequest
import br.com.radarpecas.android.core.network.EstoqueItemDto
import br.com.radarpecas.android.core.network.PagedResult
import br.com.radarpecas.android.core.network.PecaDto
import br.com.radarpecas.android.core.network.RadarPecasApi
import br.com.radarpecas.android.core.network.UpdateEstoqueRequest
import br.com.radarpecas.android.core.network.UpdateLojaRequest
import br.com.radarpecas.android.core.network.UpdatePecaRequest
import br.com.radarpecas.android.core.network.safeApiCall

class LojistaRepository(private val api: RadarPecasApi) {

    suspend fun obterMinhaLoja() = safeApiCall { api.obterMinhaLoja() }

    suspend fun criarLoja(request: CreateLojaRequest) = safeApiCall { api.criarLoja(request) }

    suspend fun atualizarLoja(lojaId: String, request: UpdateLojaRequest) =
        safeApiCall { api.atualizarLoja(lojaId, request) }

    suspend fun desativarLoja(lojaId: String) =
        safeApiCall { api.desativarLoja(lojaId) }

    suspend fun reativarLoja(lojaId: String) =
        safeApiCall { api.reativarLoja(lojaId) }

    suspend fun excluirLoja(lojaId: String) =
        safeApiCall { api.excluirLoja(lojaId) }

    suspend fun obterDashboardLojista(lojaId: String) =
        safeApiCall { api.obterDashboardLojista(lojaId) }

    suspend fun listarTodoEstoqueLoja(lojaId: String): ApiResult<List<EstoqueItemDto>> =
        coletarPaginas { page ->
            safeApiCall { api.listarEstoqueLoja(lojaId = lojaId, page = page, pageSize = PAGE_SIZE_MAX) }
        }

    suspend fun adicionarEstoque(request: CreateEstoqueRequest) =
        safeApiCall { api.adicionarEstoque(request) }

    suspend fun atualizarEstoque(estoqueId: String, request: UpdateEstoqueRequest) =
        safeApiCall { api.atualizarEstoque(estoqueId, request) }

    suspend fun atualizarPromocao(estoqueId: String, request: AtualizarPromocaoRequest) =
        safeApiCall { api.atualizarPromocao(estoqueId, request) }

    suspend fun removerEstoque(estoqueId: String) =
        safeApiCall { api.removerEstoque(estoqueId) }

    suspend fun listarCatalogoPecas(termo: String? = null): ApiResult<List<PecaDto>> =
        coletarPaginas { page ->
            safeApiCall { api.listarPecas(termo = termo, page = page, pageSize = PAGE_SIZE_MAX) }
        }

    suspend fun obterPeca(pecaId: Int) = safeApiCall { api.obterPeca(pecaId) }

    suspend fun criarPeca(request: CreatePecaRequest) = safeApiCall { api.criarPeca(request) }

    suspend fun atualizarPeca(pecaId: Int, request: UpdatePecaRequest) =
        safeApiCall { api.atualizarPeca(pecaId, request) }

    suspend fun listarCategorias() = safeApiCall { api.listarCategorias() }

    suspend fun listarModelosMoto(marca: String? = null, busca: String? = null) =
        safeApiCall { api.listarModelosMoto(marca = marca, busca = busca) }

    suspend fun sugerirEnderecos(query: String, limite: Int = 10) =
        safeApiCall { api.sugerirEnderecos(query = query, limite = limite) }

    private suspend fun <T> coletarPaginas(
        carregarPagina: suspend (Int) -> ApiResult<PagedResult<T>>,
    ): ApiResult<List<T>> {
        val acumulado = mutableListOf<T>()
        var page = 1
        while (page <= MAX_PAGES) {
            when (val result = carregarPagina(page)) {
                is ApiResult.Error -> return result
                is ApiResult.Success -> {
                    acumulado += result.data.items
                    if (!result.data.hasNextPage) {
                        return ApiResult.Success(acumulado, result.message)
                    }
                    page++
                }
            }
        }
        return ApiResult.Success(acumulado)
    }

    private companion object {
        const val PAGE_SIZE_MAX = 100
        const val MAX_PAGES = 5
    }
}
