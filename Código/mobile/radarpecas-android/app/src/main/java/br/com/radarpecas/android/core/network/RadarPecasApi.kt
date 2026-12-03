package br.com.radarpecas.android.core.network

import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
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

    @POST("auth/register-motociclista")
    suspend fun registerMotociclista(@Body request: RegisterMotociclistaRequest): ApiResponse<LoginResponse>

    @POST("auth/register-lojista")
    suspend fun registerLojista(@Body request: RegisterLojistaRequest): ApiResponse<LoginResponse>

    @GET("auth/me")
    suspend fun getProfile(): ApiResponse<UserProfileDto>

    @PUT("auth/profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequest): ApiResponse<UserProfileDto>

    @HTTP(method = "DELETE", path = "auth/profile", hasBody = true)
    suspend fun deleteAccount(@Body request: DeleteAccountRequest): ApiResponse<Boolean>

    // Lojas
    @GET("lojas/minha-loja")
    suspend fun obterMinhaLoja(): ApiResponse<LojaDto>

    @POST("lojas")
    suspend fun criarLoja(@Body request: CreateLojaRequest): ApiResponse<LojaDto>

    @PUT("lojas/{id}")
    suspend fun atualizarLoja(
        @Path("id") lojaId: String,
        @Body request: UpdateLojaRequest,
    ): ApiResponse<LojaDto>

    @PATCH("lojas/{id}/desativar")
    suspend fun desativarLoja(@Path("id") lojaId: String): ApiResponse<LojaDto>

    @PATCH("lojas/{id}/reativar")
    suspend fun reativarLoja(@Path("id") lojaId: String): ApiResponse<LojaDto>

    @DELETE("lojas/{id}")
    suspend fun excluirLoja(@Path("id") lojaId: String): ApiResponse<Boolean>

    @GET("lojas/{id}/dashboard")
    suspend fun obterDashboardLojista(@Path("id") lojaId: String): ApiResponse<DashboardLojistaDto>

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

    @GET("lojas/{id}")
    suspend fun obterLoja(
        @Path("id") id: String,
        @Query("userLat") userLat: Double? = null,
        @Query("userLon") userLon: Double? = null,
    ): ApiResponse<LojaDto>

    @GET("lojas/{id}/estoque")
    suspend fun listarEstoqueLoja(
        @Path("id") lojaId: String,
        @Query("busca") busca: String? = null,
        @Query("apenasPromocao") apenasPromocao: Boolean? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 10,
    ): ApiResponse<PagedResult<EstoqueItemDto>>

    @GET("lojas/{id}/avaliacoes")
    suspend fun obterAvaliacoes(@Path("id") lojaId: String): ApiResponse<AvaliacoesResumoDto>

    @POST("lojas/{id}/avaliacoes")
    suspend fun avaliarLoja(
        @Path("id") lojaId: String,
        @Body request: CriarAvaliacaoRequest,
    ): ApiResponse<AvaliacaoDto>

    // Busca & Ofertas
    @GET("busca")
    suspend fun buscarOfertas(
        @Query("termo") termo: String? = null,
        @Query("categoria") categoria: String? = null,
        @Query("apenasPromocoes") apenasPromocoes: Boolean? = null,
        @Query("apenasEmEstoque") apenasEmEstoque: Boolean? = null,
        @Query("marca") marca: String? = null,
        @Query("precoMaximo") precoMaximo: Double? = null,
        @Query("garagemVirtualId") garagemVirtualId: String? = null,
        @Query("modeloMotoId") modeloMotoId: Int? = null,
        @Query("anoFabricacao") anoFabricacao: Int? = null,
        @Query("userLatitude") userLatitude: Double? = null,
        @Query("userLongitude") userLongitude: Double? = null,
        @Query("raioKm") raioKm: Double? = null,
        @Query("ordenacao") ordenacao: String = "recomendados",
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 10,
    ): ApiResponse<BuscaResultadoDto>

    @GET("ofertas/{id}")
    suspend fun obterDetalheOferta(
        @Path("id") estoqueId: String,
        @Query("userLat") userLat: Double? = null,
        @Query("userLon") userLon: Double? = null,
    ): ApiResponse<OfertaDetalheDto>

    @POST("ofertas/{id}/visualizacao")
    suspend fun registrarVisualizacao(@Path("id") estoqueId: String): SimpleSuccessResponse

    @POST("ofertas/{id}/clique")
    suspend fun registrarClique(@Path("id") estoqueId: String): SimpleSuccessResponse

    @GET("pecas/categorias")
    suspend fun listarCategorias(): ApiResponse<List<String>>

    // Estoque & Peças (Lojista)
    @POST("estoque")
    suspend fun adicionarEstoque(@Body request: CreateEstoqueRequest): ApiResponse<EstoqueItemDto>

    @PUT("estoque/{id}")
    suspend fun atualizarEstoque(
        @Path("id") estoqueId: String,
        @Body request: UpdateEstoqueRequest,
    ): ApiResponse<EstoqueItemDto>

    @PUT("estoque/{id}/promocao")
    suspend fun atualizarPromocao(
        @Path("id") estoqueId: String,
        @Body request: AtualizarPromocaoRequest,
    ): ApiResponse<EstoqueItemDto>

    @DELETE("estoque/{id}")
    suspend fun removerEstoque(@Path("id") estoqueId: String): ApiResponse<Boolean>

    @GET("pecas")
    suspend fun listarPecas(
        @Query("termo") termo: String? = null,
        @Query("categoria") categoria: String? = null,
        @Query("modeloMotoId") modeloMotoId: Int? = null,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 100,
    ): ApiResponse<PagedResult<PecaDto>>

    @GET("pecas/{id}")
    suspend fun obterPeca(@Path("id") pecaId: Int): ApiResponse<PecaDetalheDto>

    @POST("pecas")
    suspend fun criarPeca(@Body request: CreatePecaRequest): ApiResponse<PecaDto>

    @PUT("pecas/{id}")
    suspend fun atualizarPeca(
        @Path("id") pecaId: Int,
        @Body request: UpdatePecaRequest,
    ): ApiResponse<PecaDto>

    // Garagem & Modelos
    @GET("garagem")
    suspend fun listarGaragem(): ApiResponse<List<GaragemItemDto>>

    @GET("garagem/{id}")
    suspend fun obterMoto(@Path("id") id: String): ApiResponse<GaragemItemDto>

    @POST("garagem")
    suspend fun adicionarMoto(@Body request: AddGaragemMotoRequest): ApiResponse<GaragemItemDto>

    @PUT("garagem/{id}")
    suspend fun atualizarMoto(
        @Path("id") id: String,
        @Body request: UpdateGaragemMotoRequest,
    ): ApiResponse<GaragemItemDto>

    @DELETE("garagem/{id}")
    suspend fun removerMoto(@Path("id") id: String): ApiResponse<Boolean>

    @GET("modelos-moto")
    suspend fun listarModelosMoto(
        @Query("marca") marca: String? = null,
        @Query("busca") busca: String? = null,
    ): ApiResponse<List<ModeloMotoDto>>

    @GET("modelos-moto/marcas")
    suspend fun listarMarcas(): ApiResponse<List<String>>

    @POST("modelos-moto")
    suspend fun criarModelo(@Body request: CreateModeloMotoRequest): ApiResponse<ModeloMotoDto>

    // Geocoding
    @GET("geocoding/sugestoes")
    suspend fun sugerirEnderecos(
        @Query("query") query: String,
        @Query("limite") limite: Int = 15,
    ): ApiResponse<List<LocalizacaoSugestaoDto>>
}
