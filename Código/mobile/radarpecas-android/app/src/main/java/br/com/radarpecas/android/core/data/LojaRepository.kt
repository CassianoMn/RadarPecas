package br.com.radarpecas.android.core.data

import br.com.radarpecas.android.core.network.CriarAvaliacaoRequest
import br.com.radarpecas.android.core.network.RadarPecasApi
import br.com.radarpecas.android.core.network.safeApiCall
import br.com.radarpecas.android.core.network.safeRawApiCall

class LojaRepository(private val api: RadarPecasApi) {
    suspend fun checkHealth() = safeRawApiCall { api.health() }

    suspend fun listarLojas(userLat: Double? = null, userLon: Double? = null, raioKm: Double? = null) =
        safeApiCall { api.listarLojas(userLat, userLon, raioKm) }

    suspend fun obterLoja(id: String, userLat: Double? = null, userLon: Double? = null) =
        safeApiCall { api.obterLoja(id, userLat, userLon) }

    suspend fun listarEstoqueLoja(
        lojaId: String,
        busca: String? = null,
        apenasPromocao: Boolean? = null,
        page: Int = 1,
        pageSize: Int = 10,
    ) = safeApiCall { api.listarEstoqueLoja(lojaId, busca, apenasPromocao, page, pageSize) }

    suspend fun obterAvaliacoes(lojaId: String) = safeApiCall { api.obterAvaliacoes(lojaId) }

    suspend fun avaliarLoja(lojaId: String, nota: Int, comentario: String? = null, recomenda: Boolean) =
        safeApiCall { api.avaliarLoja(lojaId, CriarAvaliacaoRequest(nota, comentario, recomenda)) }

    suspend fun sugerirEnderecos(query: String, limite: Int = 15) =
        safeApiCall { api.sugerirEnderecos(query, limite) }
}
