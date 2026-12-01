package br.com.radarpecas.android.core.data

import br.com.radarpecas.android.core.network.RadarPecasApi
import br.com.radarpecas.android.core.network.safeApiCall
import br.com.radarpecas.android.core.network.safeRawApiCall

class OfertaRepository(private val api: RadarPecasApi) {
    suspend fun buscarOfertas(
        termo: String? = null,
        categoria: String? = null,
        apenasPromocoes: Boolean? = null,
        apenasEmEstoque: Boolean? = null,
        marca: String? = null,
        precoMaximo: Double? = null,
        garagemVirtualId: String? = null,
        modeloMotoId: Int? = null,
        anoFabricacao: Int? = null,
        userLatitude: Double? = null,
        userLongitude: Double? = null,
        raioKm: Double? = null,
        ordenacao: String = "recomendados",
        page: Int = 1,
        pageSize: Int = 10,
    ) = safeApiCall {
        api.buscarOfertas(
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
        )
    }

    suspend fun listarCategorias() = safeApiCall { api.listarCategorias() }

    suspend fun obterDetalheOferta(estoqueId: String, userLat: Double? = null, userLon: Double? = null) =
        safeApiCall { api.obterDetalheOferta(estoqueId, userLat, userLon) }

    suspend fun registrarVisualizacao(estoqueId: String) = safeRawApiCall { api.registrarVisualizacao(estoqueId) }

    suspend fun registrarClique(estoqueId: String) = safeRawApiCall { api.registrarClique(estoqueId) }
}
