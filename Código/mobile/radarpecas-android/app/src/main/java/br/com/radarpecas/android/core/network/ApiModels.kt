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
data class RegisterMotociclistaRequest(
    val nome: String,
    val email: String,
    val senha: String,
)

@Serializable
data class RegisterLojistaRequest(
    val nome: String,
    val email: String,
    val senha: String,
    val nomeFantasia: String,
    val cnpj: String? = null,
    val enderecoCompleto: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val telefoneContato: String? = null,
    val emailContato: String? = null,
    val horariosFuncionamento: String? = null,
    val fotoPerfilUrl: String? = null,
)

@Serializable
data class UpdateProfileRequest(
    val nome: String,
    val email: String? = null,
    val senhaAtual: String? = null,
    val novaSenha: String? = null,
)

@Serializable
data class DeleteAccountRequest(
    val senhaAtual: String,
)

@Serializable
data class UserProfileDto(
    val id: String,
    val nome: String,
    val email: String,
    val tipoUsuario: String,
    val dataCadastro: String,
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
    val especificacoes: String? = null,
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
    val rua: String? = null,
    val pais: String? = null,
    val nomeFormatadoPadrao: String? = null,
    val tipo: String? = null,
)

@Serializable
data class PecaDto(
    val id: Int,
    val sku: String? = null,
    val codigoEan: String? = null,
    val nome: String,
    val descricao: String? = null,
    val categoria: String,
    val fotoPecaUrl: String? = null,
    val especificacoes: String? = null,
)

@Serializable
data class OfertaDetalheDto(
    val estoqueId: String,
    val peca: PecaDto,
    val loja: LojaDto,
    val compatibilidades: List<ModeloMotoDto>,
    val quantidadeEstoque: Int,
    val precoVenda: Double,
    val emPromocao: Boolean,
    val precoPromocional: Double? = null,
    val precoEfetivo: Double,
    val promocaoAtiva: Boolean,
    val dataInicioPromocao: String? = null,
    val dataFimPromocao: String? = null,
    val distanciaKm: Double? = null,
    val visualizacoes: Int,
    val cliques: Int,
)

@Serializable
data class EstoqueItemDto(
    val id: String,
    val lojaId: String,
    val nomeLoja: String,
    val pecaId: Int,
    val nomePeca: String,
    val categoriaPeca: String,
    val fotoPecaUrl: String? = null,
    val sku: String? = null,
    val codigoEan: String? = null,
    val quantidadeEstoque: Int,
    val alertaEstoqueMinimo: Int,
    val estoqueBaixo: Boolean,
    val precoVenda: Double,
    val emPromocao: Boolean,
    val precoPromocional: Double? = null,
    val precoEfetivo: Double,
    val dataInicioPromocao: String? = null,
    val dataFimPromocao: String? = null,
    val promocaoAtiva: Boolean,
    val visualizacoes: Int,
    val cliques: Int,
    val descricaoCompatibilidade: String? = null,
    val dataAtualizacao: String,
)

@Serializable
data class AvaliacaoDto(
    val id: String,
    val lojaId: String,
    val usuarioId: String,
    val nomeUsuario: String,
    val nota: Int,
    val comentario: String? = null,
    val recomenda: Boolean,
    val dataAvaliacao: String,
)

@Serializable
data class AvaliacoesResumoDto(
    val lojaId: String,
    val mediaNotas: Double,
    val totalAvaliacoes: Int,
    val percentualRecomendacao: Double,
    val avaliacoes: List<AvaliacaoDto>,
)

@Serializable
data class CriarAvaliacaoRequest(
    val nota: Int,
    val comentario: String? = null,
    val recomenda: Boolean,
)

@Serializable
data class AddGaragemMotoRequest(
    val modeloMotoId: Int,
    val anoFabricacao: Int,
    val apelido: String? = null,
    val fotoMotoUrl: String? = null,
)

@Serializable
data class UpdateGaragemMotoRequest(
    val anoFabricacao: Int,
    val apelido: String? = null,
    val fotoMotoUrl: String? = null,
)

@Serializable
data class CreateModeloMotoRequest(
    val marca: String,
    val modelo: String,
    val anoInicio: Int? = null,
    val anoFim: Int? = null,
)

@Serializable
data class SimpleSuccessResponse(val success: Boolean = false)

// Módulo do Lojista
@Serializable
data class OfertaMaisAcessadaDto(
    val estoqueId: String,
    val nomePeca: String,
    val preco: Double = 0.0,
    val visualizacoes: Int = 0,
    val cliques: Int = 0,
)

@Serializable
data class ItemMaisProcuradoRegiaoDto(
    val pecaId: Int,
    val nomePeca: String,
    val categoria: String = "",
    val fotoPecaUrl: String? = null,
    val compatibilidadeResumo: String = "Universal",
    val totalBuscas7d: Int = 0,
    val crescimentoPercentual: Int = 0,
    val quantidadeEstoqueLoja: Int = 0,
    val estoqueIdLoja: String? = null,
    val precoVendaLoja: Double? = null,
)

@Serializable
data class DashboardLojistaDto(
    val lojaId: String,
    val nomeLoja: String = "",
    val totalProdutosCadastrados: Int = 0,
    val totalItensEstoqueBaixo: Int = 0,
    val totalOfertasAtivas: Int = 0,
    val buscasRadar24h: Int = 0,
    val totalVisualizacoesOfertas: Int = 0,
    val totalCliquesOfertas: Int = 0,
    val mediaAvaliacaoLoja: Double = 5.0,
    val totalAvaliacoes: Int = 0,
    val itensEstoqueCritico: List<EstoqueItemDto> = emptyList(),
    val ofertasMaisAcessadas: List<OfertaMaisAcessadaDto> = emptyList(),
    val maisProcuradosRegiao: List<ItemMaisProcuradoRegiaoDto> = emptyList(),
)

@Serializable
data class CreateLojaRequest(
    val nomeFantasia: String,
    val cnpj: String? = null,
    val enderecoCompleto: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val telefoneContato: String? = null,
    val emailContato: String? = null,
    val horariosFuncionamento: String? = null,
    val fotoPerfilUrl: String? = null,
    val galeriaFotosUrls: List<String>? = null,
)

@Serializable
data class UpdateLojaRequest(
    val nomeFantasia: String,
    val cnpj: String? = null,
    val enderecoCompleto: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val telefoneContato: String? = null,
    val emailContato: String? = null,
    val horariosFuncionamento: String? = null,
    val fotoPerfilUrl: String? = null,
    val galeriaFotosUrls: List<String>? = null,
    val ativa: Boolean? = null,
)

@Serializable
data class CreateEstoqueRequest(
    val lojaId: String,
    val pecaId: Int,
    val quantidadeEstoque: Int,
    val alertaEstoqueMinimo: Int,
    val precoVenda: Double,
    val emPromocao: Boolean,
    val precoPromocional: Double? = null,
    val dataInicioPromocao: String? = null,
    val dataFimPromocao: String? = null,
)

@Serializable
data class UpdateEstoqueRequest(
    val quantidadeEstoque: Int,
    val alertaEstoqueMinimo: Int,
    val precoVenda: Double,
)

@Serializable
data class AtualizarPromocaoRequest(
    val emPromocao: Boolean,
    val precoPromocional: Double? = null,
    val dataInicioPromocao: String? = null,
    val dataFimPromocao: String? = null,
)

@Serializable
data class PecaDetalheDto(
    val id: Int,
    val sku: String? = null,
    val codigoEan: String? = null,
    val nome: String,
    val descricao: String? = null,
    val categoria: String,
    val fotoPecaUrl: String? = null,
    val especificacoes: String? = null,
    val compatibilidades: List<ModeloMotoDto> = emptyList(),
)

@Serializable
data class CreatePecaRequest(
    val sku: String? = null,
    val codigoEan: String? = null,
    val nome: String,
    val descricao: String? = null,
    val categoria: String,
    val fotoPecaUrl: String? = null,
    val especificacoes: String? = null,
    val modelosMotoIds: List<Int>? = null,
)

@Serializable
data class UpdatePecaRequest(
    val sku: String? = null,
    val codigoEan: String? = null,
    val nome: String,
    val descricao: String? = null,
    val categoria: String,
    val fotoPecaUrl: String? = null,
    val especificacoes: String? = null,
)
