package br.com.radarpecas.android.core.network

import kotlinx.serialization.Serializable

@Serializable
data class ApiResponse<T>(
    val success: Boolean = false,
    val message: String = "",
    val data: T? = null,
    val errors: List<String>? = null,
)

@Serializable
data class PagedResult<T>(
    val items: List<T> = emptyList(),
    val totalCount: Int = 0,
    val page: Int = 1,
    val pageSize: Int = 12,
    val totalPages: Int = 0,
    val hasPreviousPage: Boolean = false,
    val hasNextPage: Boolean = false,
)

@Serializable
data class HealthResponse(
    val status: String = "",
    val service: String = "",
    val version: String = "",
    val environment: String = "",
    val timestamp: String = "",
)

@Serializable
data class LoginRequest(
    val email: String,
    val senha: String,
)

@Serializable
data class RefreshTokenRequest(
    val refreshToken: String,
)

@Serializable
data class LoginResponse(
    val token: String = "",
    val refreshToken: String? = null,
    val expiresAtUtc: String? = null,
    val refreshExpiresAtUtc: String? = null,
    val userId: String = "",
    val nome: String = "",
    val email: String = "",
    val tipoUsuario: String = "MOTOCICLISTA",
    val lojaId: String? = null,
    val nomeLoja: String? = null,
)

@Serializable
data class LojaDto(
    val id: String,
    val usuarioId: String = "",
    val nomeFantasia: String,
    val cnpj: String? = null,
    val enderecoCompleto: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val telefoneContato: String? = null,
    val emailContato: String? = null,
    val horariosFuncionamento: String? = null,
    val fotoPerfilUrl: String? = null,
    val galeriaFotosUrls: List<String>? = null,
    val ativa: Boolean = true,
    val mediaAvaliacao: Double = 5.0,
    val totalAvaliacoes: Int = 0,
    val distanciaKm: Double? = null,
)

@Serializable
data class OfertaBuscaItemDto(
    val estoqueId: String,
    val pecaId: Int,
    val nomePeca: String,
    val categoria: String = "",
    val fotoPecaUrl: String? = null,
    val sku: String? = null,
    val codigoEan: String? = null,
    val lojaId: String,
    val nomeLoja: String,
    val enderecoCompleto: String = "",
    val telefoneContato: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val mediaAvaliacaoLoja: Double = 5.0,
    val totalAvaliacoesLoja: Int = 0,
    val precoVenda: Double = 0.0,
    val emPromocao: Boolean = false,
    val precoPromocional: Double? = null,
    val precoEfetivo: Double = 0.0,
    val promocaoAtiva: Boolean = false,
    val quantidadeEstoque: Int = 0,
    val distanciaKm: Double? = null,
    val compativel: Boolean = false,
    val scoreRecomendacao: Double = 0.0,
)

@Serializable
data class BuscaResultadoDto(
    val ofertas: PagedResult<OfertaBuscaItemDto> = PagedResult(),
    val motoFiltroModeloId: Int? = null,
    val motoFiltroDescricao: String? = null,
    val filtroCompatibilidadeAtivo: Boolean = false,
    val raioKmAplicado: Double? = null,
    val ordenacaoAplicada: String = "recomendados",
)

@Serializable
data class GaragemItemDto(
    val id: String,
    val usuarioId: String = "",
    val modeloMotoId: Int,
    val marca: String,
    val modelo: String,
    val anoInicio: Int? = null,
    val anoFim: Int? = null,
    val anoFabricacao: Int,
    val apelido: String? = null,
    val fotoMotoUrl: String? = null,
)

@Serializable
data class ModeloMotoDto(
    val id: Int,
    val marca: String,
    val modelo: String,
    val anoInicio: Int? = null,
    val anoFim: Int? = null,
    val nomeExibicao: String = "",
)

@Serializable
data class LocalizacaoSugestaoDto(
    val displayName: String = "",
    val titulo: String = "",
    val subtitulo: String? = null,
    val cidade: String? = null,
    val estado: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
)
