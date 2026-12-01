package br.com.radarpecas.android.core.data

import br.com.radarpecas.android.core.network.AddGaragemMotoRequest
import br.com.radarpecas.android.core.network.CreateModeloMotoRequest
import br.com.radarpecas.android.core.network.RadarPecasApi
import br.com.radarpecas.android.core.network.UpdateGaragemMotoRequest
import br.com.radarpecas.android.core.network.safeApiCall

class GaragemRepository(private val api: RadarPecasApi) {
    suspend fun listarGaragem() = safeApiCall { api.listarGaragem() }

    suspend fun adicionarMoto(request: AddGaragemMotoRequest) = safeApiCall { api.adicionarMoto(request) }

    suspend fun atualizarMoto(id: String, request: UpdateGaragemMotoRequest) =
        safeApiCall { api.atualizarMoto(id, request) }

    suspend fun removerMoto(id: String) = safeApiCall { api.removerMoto(id) }

    suspend fun listarMarcas() = safeApiCall { api.listarMarcas() }

    suspend fun listarModelos(marca: String? = null, busca: String? = null) =
        safeApiCall { api.listarModelosMoto(marca, busca) }

    suspend fun criarModelo(request: CreateModeloMotoRequest) = safeApiCall { api.criarModelo(request) }
}
