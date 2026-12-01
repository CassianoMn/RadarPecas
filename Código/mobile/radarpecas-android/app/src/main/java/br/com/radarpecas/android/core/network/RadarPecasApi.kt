package br.com.radarpecas.android.core.network

import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Contrato Retrofit espelhando os endpoints REST da RadarPeças API (.NET 8).
 * Base URL padrão: https://radarpecas.onrender.com/api/
 */
interface RadarPecasApi {

    @GET("health")
    suspend fun health(): HealthResponse

    // Auth
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): ApiResponse<LoginResponse>

    @POST("auth/refresh")
    fun refreshSync(@Body request: RefreshTokenRequest): Call<ApiResponse<LoginResponse>>

    // Lojas
    @GET("lojas")
    suspend fun listarLojas(
        @Query("userLat") userLat: Double? = null,
        @Query("userLon") userLon: Double? = null,
        @Query("raioKm") raioKm: Double? = null,
        @Query("busca") busca: String? = null,
    ): ApiResponse<List<LojaDto>>

    @GET("lojas/paginadas")
    suspend fun listarLojasPaginadas(
        @Query("userLat") userLat: Double? = null,
        @Query("userLon") userLon: Double? = null,
        @Query("raioKm") raioKm: Double? = null,
        @Query("busca") busca: String? = null,
        @Query("ordenacao") ordenacao: String? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 12,
    ): ApiResponse<PagedResult<LojaDto>>

    // Busca & Ofertas
    @GET("busca")
    suspend fun buscarOfertas(
        @Query("termo") termo: String? = null,
        @Query("categoria") categoria: String? = null,
        @Query("apenasPromocao") apenasPromocao: Boolean? = null,
        @Query("precoMaximo") precoMaximo: Double? = null,
        @Query("garagemVirtualId") garagemVirtualId: String? = null,
        @Query("modeloMotoId") modeloMotoId: Int? = null,
        @Query("anoFabricacao") anoFabricacao: Int? = null,
        @Query("userLat") userLat: Double? = null,
        @Query("userLon") userLon: Double? = null,
        @Query("raioKm") raioKm: Double? = null,
        @Query("ordenacao") ordenacao: String = "recomendados",
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 12,
    ): ApiResponse<BuscaResultadoDto>

    @POST("ofertas/{id}/visualizacao")
    suspend fun registrarVisualizacao(@Path("id") ofertaId: String): ApiResponse<Boolean>

    @POST("ofertas/{id}/clique")
    suspend fun registrarClique(@Path("id") ofertaId: String): ApiResponse<Boolean>

    // Garagem & Modelos
    @GET("garagem")
    suspend fun listarGaragem(): ApiResponse<List<GaragemItemDto>>

    @GET("modelos-moto")
    suspend fun listarModelosMoto(
        @Query("marca") marca: String? = null,
        @Query("busca") busca: String? = null,
    ): ApiResponse<List<ModeloMotoDto>>

    // Geocoding
    @GET("geocoding/sugestoes")
    suspend fun sugerirEnderecos(
        @Query("q") query: String,
        @Query("limite") limite: Int = 6,
    ): ApiResponse<List<LocalizacaoSugestaoDto>>
}
