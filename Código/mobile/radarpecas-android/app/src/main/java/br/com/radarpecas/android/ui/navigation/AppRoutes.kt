package br.com.radarpecas.android.ui.navigation

object AppRoutes {
    const val WELCOME = "welcome"
    const val WELCOME_REPLAY = "welcome/replay"

    const val MAPA = "mapa"
    const val EXPLORAR = "explorar"
    const val GARAGEM = "garagem"
    const val PERFIL = "perfil"

    const val LOJA_DETALHE = "loja/{lojaId}"
    const val OFERTA_DETALHE = "oferta/{estoqueId}"

    const val LOGIN = "auth/login"
    const val LOGIN_FROM_WELCOME = "auth/login?fromWelcome=true"
    const val CADASTRO = "auth/cadastro"
    const val CADASTRO_FROM_WELCOME = "auth/cadastro?fromWelcome=true"
    const val LOGIN_ROUTE_PATTERN = "auth/login?fromWelcome={fromWelcome}"
    const val CADASTRO_ROUTE_PATTERN = "auth/cadastro?fromWelcome={fromWelcome}"

    const val GARAGEM_ADICIONAR = "garagem/adicionar"
    const val GARAGEM_EDITAR = "garagem/editar/{motoId}"

    fun lojaDetalhe(lojaId: String): String = "loja/$lojaId"
    fun ofertaDetalhe(estoqueId: String): String = "oferta/$estoqueId"
    fun garagemEditar(motoId: String): String = "garagem/editar/$motoId"

    fun resolveStartDestination(hasSeenWelcome: Boolean, isAuthenticated: Boolean): String =
        if (!hasSeenWelcome && !isAuthenticated) WELCOME else MAPA
}
