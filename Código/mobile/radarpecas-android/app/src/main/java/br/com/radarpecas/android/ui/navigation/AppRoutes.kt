package br.com.radarpecas.android.ui.navigation

object AppRoutes {
    const val WELCOME = "welcome"
    const val WELCOME_REPLAY = "welcome/replay"

    const val LOJISTA = "lojista"
    const val LOJISTA_NOVO_PRODUTO = "lojista/novo-produto"
    const val LOJISTA_NOVO_PRODUTO_ROUTE_PATTERN = "lojista/novo-produto?pecaId={pecaId}"
    const val LOJISTA_OFERTA = "lojista/oferta"
    const val LOJISTA_OFERTA_ROUTE_PATTERN = "lojista/oferta?estoqueId={estoqueId}"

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
    fun lojistaNovoProduto(pecaId: Int? = null): String =
        if (pecaId != null) "$LOJISTA_NOVO_PRODUTO?pecaId=$pecaId" else LOJISTA_NOVO_PRODUTO
    fun lojistaOferta(estoqueId: String? = null): String =
        if (!estoqueId.isNullOrBlank()) "$LOJISTA_OFERTA?estoqueId=$estoqueId" else LOJISTA_OFERTA

    fun resolveStartDestination(
        hasSeenWelcome: Boolean,
        isAuthenticated: Boolean,
        isLojista: Boolean = false,
    ): String = when {
        !hasSeenWelcome && !isAuthenticated -> WELCOME
        isAuthenticated && isLojista -> LOJISTA
        else -> MAPA
    }
}
