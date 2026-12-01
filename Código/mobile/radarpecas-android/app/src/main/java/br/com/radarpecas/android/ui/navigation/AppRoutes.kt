package br.com.radarpecas.android.ui.navigation

object AppRoutes {
    const val MAPA = "mapa"
    const val EXPLORAR = "explorar"
    const val GARAGEM = "garagem"
    const val PERFIL = "perfil"

    const val LOJA_DETALHE = "loja/{lojaId}"
    const val OFERTA_DETALHE = "oferta/{estoqueId}"

    const val LOGIN = "auth/login"
    const val CADASTRO = "auth/cadastro"

    const val GARAGEM_ADICIONAR = "garagem/adicionar"
    const val GARAGEM_EDITAR = "garagem/editar/{motoId}"

    fun lojaDetalhe(lojaId: String): String = "loja/$lojaId"
    fun ofertaDetalhe(estoqueId: String): String = "oferta/$estoqueId"
    fun garagemEditar(motoId: String): String = "garagem/editar/$motoId"
}
