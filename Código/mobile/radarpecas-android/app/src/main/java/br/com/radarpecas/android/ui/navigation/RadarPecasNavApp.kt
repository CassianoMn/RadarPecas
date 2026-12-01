package br.com.radarpecas.android.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import br.com.radarpecas.android.core.di.AppContainer
import br.com.radarpecas.android.core.network.ApiResult
import br.com.radarpecas.android.ui.components.ColdStartBanner
import br.com.radarpecas.android.ui.components.WarmupStatus
import br.com.radarpecas.android.ui.features.auth.AuthViewModel
import br.com.radarpecas.android.ui.features.auth.CadastroScreen
import br.com.radarpecas.android.ui.features.auth.LoginScreen
import br.com.radarpecas.android.ui.features.auth.PerfilScreen
import br.com.radarpecas.android.ui.features.explorar.ExplorarScreen
import br.com.radarpecas.android.ui.features.explorar.ExplorarViewModel
import br.com.radarpecas.android.ui.features.garagem.GaragemScreen
import br.com.radarpecas.android.ui.features.garagem.GaragemViewModel
import br.com.radarpecas.android.ui.features.garagem.MotoFormScreen
import br.com.radarpecas.android.ui.features.loja.LojaDetalheScreen
import br.com.radarpecas.android.ui.features.loja.LojaDetalheViewModel
import br.com.radarpecas.android.ui.features.lojista.LojistaNovoProdutoScreen
import br.com.radarpecas.android.ui.features.lojista.LojistaOfertaFormScreen
import br.com.radarpecas.android.ui.features.lojista.LojistaScreen
import br.com.radarpecas.android.ui.features.lojista.LojistaViewModel
import br.com.radarpecas.android.ui.features.mapa.MapaScreen
import br.com.radarpecas.android.ui.features.mapa.MapaViewModel
import br.com.radarpecas.android.ui.features.oferta.OfertaDetalheScreen
import br.com.radarpecas.android.ui.features.oferta.OfertaDetalheViewModel
import br.com.radarpecas.android.ui.features.welcome.WelcomeScreen

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val lojistaTab = BottomTab(
    route = AppRoutes.LOJISTA,
    label = "Painel",
    selectedIcon = Icons.Filled.Storefront,
    unselectedIcon = Icons.Outlined.Storefront,
)

private val bottomTabs = listOf(
    BottomTab(AppRoutes.MAPA, "Mapa", Icons.Filled.Map, Icons.Outlined.Map),
    BottomTab(AppRoutes.EXPLORAR, "Explorar", Icons.Filled.Search, Icons.Outlined.Search),
    BottomTab(AppRoutes.GARAGEM, "Garagem", Icons.Filled.TwoWheeler, Icons.Outlined.TwoWheeler),
    BottomTab(AppRoutes.PERFIL, "Perfil", Icons.Filled.Person, Icons.Outlined.Person),
)

@Composable
fun RadarPecasNavApp(container: AppContainer) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val session by container.authRepository.session.collectAsStateWithLifecycle()
    val isLojista = session?.isLojista == true

    val activeTabs = remember(isLojista) {
        if (isLojista) listOf(lojistaTab) + bottomTabs else bottomTabs
    }
    val topLevelRoutes = remember(activeTabs) { activeTabs.map(BottomTab::route).toSet() }
    val tabOrder = remember(activeTabs) { activeTabs.mapIndexed { index, tab -> tab.route to index }.toMap() }

    val startDestination = remember {
        val currentSession = container.authRepository.session.value
        AppRoutes.resolveStartDestination(
            hasSeenWelcome = container.onboardingStore.hasSeenWelcome.value,
            isAuthenticated = currentSession != null,
            isLojista = currentSession?.isLojista == true,
        )
    }

    val lojistaViewModel: LojistaViewModel = viewModel(
        factory = LojistaViewModel.factory(container.lojistaRepository, container.authRepository),
    )
    val mapaViewModel: MapaViewModel = viewModel(
        factory = MapaViewModel.factory(container.lojaRepository, container.locationState),
    )
    val explorarViewModel: ExplorarViewModel = viewModel(
        factory = ExplorarViewModel.factory(
            container.ofertaRepository,
            container.activeMotoStore,
            container.locationState,
        ),
    )
    val garagemViewModel: GaragemViewModel = viewModel(
        factory = GaragemViewModel.factory(
            container.garagemRepository,
            container.authRepository,
            container.activeMotoStore,
        ),
    )
    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModel.factory(container.authRepository, container.activeMotoStore),
    )

    var warmupStatus by remember { mutableStateOf(WarmupStatus.CHECKING) }
    var warmupAttempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(warmupAttempt) {
        warmupStatus = WarmupStatus.CHECKING
        warmupStatus = when (container.lojaRepository.checkHealth()) {
            is ApiResult.Success -> WarmupStatus.READY
            is ApiResult.Error -> WarmupStatus.OFFLINE
        }
    }

    LaunchedEffect(Unit) {
        if (container.locationState.hasLocationPermission()) {
            container.locationState.refreshGps()
        }
    }

    LaunchedEffect(isLojista, currentRoute) {
        if (!isLojista && currentRoute?.startsWith(AppRoutes.LOJISTA) == true) {
            navController.navigate(AppRoutes.MAPA) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    fun navigateTopLevel(route: String) {
        val rootRoute = if (isLojista) AppRoutes.LOJISTA else AppRoutes.MAPA
        navController.navigate(route) {
            popUpTo(rootRoute) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun enterAppFromWelcome() {
        container.onboardingStore.markWelcomeSeen()
        navController.navigate(AppRoutes.MAPA) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    fun handleAuthSuccess(fromWelcome: Boolean) {
        if (fromWelcome) {
            container.onboardingStore.markWelcomeSeen()
        }
        val autenticadoComoLojista = container.authRepository.session.value?.isLojista == true
        when {
            autenticadoComoLojista -> {
                navController.navigate(AppRoutes.LOJISTA) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
            fromWelcome -> enterAppFromWelcome()
            else -> navController.popBackStack()
        }
    }

    val showBottomBar = currentRoute in topLevelRoutes
    val isWelcomeRoute = currentRoute?.startsWith(AppRoutes.WELCOME) == true

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(180)),
                exit = slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(140)),
            ) {
                Column {
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        activeTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.12f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                                label = "nav_icon_${tab.route}",
                            )
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        },
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            if (!isWelcomeRoute) {
                ColdStartBanner(
                    status = warmupStatus,
                    onRetry = {
                        warmupAttempt++
                        mapaViewModel.carregarLojas()
                    },
                )
            }

            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.weight(1f),
                enterTransition = {
                    val fromIdx = tabOrder[initialState.destination.route]
                    val toIdx = tabOrder[targetState.destination.route]
                    when {
                        initialState.destination.route?.startsWith(AppRoutes.WELCOME) == true ->
                            fadeIn(tween(300)) + scaleIn(initialScale = 0.96f, animationSpec = tween(300))
                        fromIdx != null && toIdx != null && fromIdx != toIdx -> {
                            val dir = if (toIdx > fromIdx) 1 else -1
                            fadeIn(tween(220)) + slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) {
                                (it * 0.06f * dir).toInt()
                            }
                        }
                        else -> fadeIn(tween(220))
                    }
                },
                exitTransition = {
                    val fromIdx = tabOrder[initialState.destination.route]
                    val toIdx = tabOrder[targetState.destination.route]
                    when {
                        fromIdx != null && toIdx != null && fromIdx != toIdx -> {
                            val dir = if (toIdx > fromIdx) -1 else 1
                            fadeOut(tween(160)) + slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) {
                                (it * 0.05f * dir).toInt()
                            }
                        }
                        targetState.destination.route !in topLevelRoutes ->
                            scaleOut(targetScale = 0.95f, animationSpec = tween(240)) + fadeOut(tween(200))
                        else -> fadeOut(tween(160))
                    }
                },
                popEnterTransition = {
                    if (initialState.destination.route !in topLevelRoutes && targetState.destination.route in topLevelRoutes) {
                        scaleIn(initialScale = 0.95f, animationSpec = tween(240)) + fadeIn(tween(200))
                    } else {
                        fadeIn(tween(200))
                    }
                },
                popExitTransition = { fadeOut(tween(160)) },
            ) {
                composable(
                    route = AppRoutes.WELCOME,
                    enterTransition = { fadeIn(tween(260)) },
                    exitTransition = { fadeOut(tween(220)) + scaleOut(targetScale = 0.96f, animationSpec = tween(240)) },
                ) {
                    WelcomeScreen(
                        onOpenLogin = {
                            navController.navigate(AppRoutes.LOGIN_FROM_WELCOME)
                        },
                        onOpenCadastro = {
                            navController.navigate(AppRoutes.CADASTRO_FROM_WELCOME)
                        },
                        onExploreAsGuest = ::enterAppFromWelcome,
                    )
                }

                composable(
                    route = AppRoutes.WELCOME_REPLAY,
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Up,
                            animationSpec = tween(300, easing = FastOutSlowInEasing),
                        ) + fadeIn(tween(220))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.Down,
                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                        ) + fadeOut(tween(180))
                    },
                ) {
                    WelcomeScreen(
                        onOpenLogin = { navController.popBackStack() },
                        onOpenCadastro = { navController.popBackStack() },
                        onExploreAsGuest = { navController.popBackStack() },
                        isReplay = true,
                        onFinishReplay = { navController.popBackStack() },
                    )
                }

                composable(AppRoutes.LOJISTA) {
                    LojistaScreen(
                        viewModel = lojistaViewModel,
                        onOpenLogin = { navController.navigate(AppRoutes.LOGIN) },
                        onOpenLojaPublica = { lojaId -> navController.navigate(AppRoutes.lojaDetalhe(lojaId)) },
                        onOpenOferta = { estoqueId -> navController.navigate(AppRoutes.ofertaDetalhe(estoqueId)) },
                        onOpenNovoProduto = { pecaId -> navController.navigate(AppRoutes.lojistaNovoProduto(pecaId)) },
                        onOpenConfigurarOferta = { estoqueId -> navController.navigate(AppRoutes.lojistaOferta(estoqueId)) },
                    )
                }

                composable(
                    route = AppRoutes.LOJISTA_NOVO_PRODUTO_ROUTE_PATTERN,
                    arguments = listOf(
                        navArgument("pecaId") {
                            type = NavType.IntType
                            defaultValue = -1
                        },
                    ),
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(280, easing = FastOutSlowInEasing),
                        ) + fadeIn(tween(200))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(250, easing = FastOutSlowInEasing),
                        ) + fadeOut(tween(180))
                    },
                ) { entry ->
                    val pecaId = entry.arguments?.getInt("pecaId")?.takeIf { it > 0 }
                    LojistaNovoProdutoScreen(
                        pecaIdInicial = pecaId,
                        viewModel = lojistaViewModel,
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() },
                    )
                }

                composable(
                    route = AppRoutes.LOJISTA_OFERTA_ROUTE_PATTERN,
                    arguments = listOf(
                        navArgument("estoqueId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(280, easing = FastOutSlowInEasing),
                        ) + fadeIn(tween(200))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(250, easing = FastOutSlowInEasing),
                        ) + fadeOut(tween(180))
                    },
                ) { entry ->
                    val estoqueId = entry.arguments?.getString("estoqueId")?.takeIf(String::isNotBlank)
                    LojistaOfertaFormScreen(
                        estoqueIdInicial = estoqueId,
                        viewModel = lojistaViewModel,
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() },
                    )
                }

                composable(AppRoutes.MAPA) {
                    MapaScreen(
                        viewModel = mapaViewModel,
                        onOpenLoja = { lojaId -> navController.navigate(AppRoutes.lojaDetalhe(lojaId)) },
                    )
                }

                composable(AppRoutes.EXPLORAR) {
                    ExplorarScreen(
                        viewModel = explorarViewModel,
                        onOpenOferta = { estoqueId -> navController.navigate(AppRoutes.ofertaDetalhe(estoqueId)) },
                        onOpenGaragem = { navigateTopLevel(AppRoutes.GARAGEM) },
                    )
                }

                composable(AppRoutes.GARAGEM) {
                    GaragemScreen(
                        viewModel = garagemViewModel,
                        onAddMoto = { navController.navigate(AppRoutes.GARAGEM_ADICIONAR) },
                        onEditMoto = { motoId -> navController.navigate(AppRoutes.garagemEditar(motoId)) },
                        onOpenLogin = { navController.navigate(AppRoutes.LOGIN) },
                        onExploreForMoto = { navigateTopLevel(AppRoutes.EXPLORAR) },
                    )
                }

                composable(AppRoutes.PERFIL) {
                    PerfilScreen(
                        viewModel = authViewModel,
                        onOpenLogin = { navController.navigate(AppRoutes.LOGIN) },
                        onOpenCadastro = { navController.navigate(AppRoutes.CADASTRO) },
                        onOpenGaragem = { navigateTopLevel(AppRoutes.GARAGEM) },
                        onOpenLojista = { navigateTopLevel(AppRoutes.LOJISTA) },
                        onReplayWelcome = {
                            navController.navigate(AppRoutes.WELCOME_REPLAY)
                        },
                    )
                }

                composable(
                    route = AppRoutes.LOJA_DETALHE,
                    arguments = listOf(navArgument("lojaId") { type = NavType.StringType }),
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(280, easing = FastOutSlowInEasing),
                        ) + fadeIn(tween(200))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(250, easing = FastOutSlowInEasing),
                        ) + fadeOut(tween(180))
                    },
                ) { entry ->
                    val lojaId = entry.arguments?.getString("lojaId").orEmpty()
                    val lojaVm: LojaDetalheViewModel = viewModel(
                        viewModelStoreOwner = entry,
                        key = "loja_$lojaId",
                        factory = LojaDetalheViewModel.factory(
                            lojaId = lojaId,
                            lojaRepository = container.lojaRepository,
                            authRepository = container.authRepository,
                            locationState = container.locationState,
                        ),
                    )
                    LojaDetalheScreen(
                        viewModel = lojaVm,
                        onBack = { navController.popBackStack() },
                        onOpenOferta = { estoqueId -> navController.navigate(AppRoutes.ofertaDetalhe(estoqueId)) },
                        onOpenLogin = { navController.navigate(AppRoutes.LOGIN) },
                    )
                }

                composable(
                    route = AppRoutes.OFERTA_DETALHE,
                    arguments = listOf(navArgument("estoqueId") { type = NavType.StringType }),
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(280, easing = FastOutSlowInEasing),
                        ) + fadeIn(tween(200))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(250, easing = FastOutSlowInEasing),
                        ) + fadeOut(tween(180))
                    },
                ) { entry ->
                    val estoqueId = entry.arguments?.getString("estoqueId").orEmpty()
                    val ofertaVm: OfertaDetalheViewModel = viewModel(
                        viewModelStoreOwner = entry,
                        key = "oferta_$estoqueId",
                        factory = OfertaDetalheViewModel.factory(
                            estoqueId = estoqueId,
                            ofertaRepository = container.ofertaRepository,
                            activeMotoStore = container.activeMotoStore,
                            locationState = container.locationState,
                        ),
                    )
                    OfertaDetalheScreen(
                        viewModel = ofertaVm,
                        onBack = { navController.popBackStack() },
                        onOpenLoja = { lojaId -> navController.navigate(AppRoutes.lojaDetalhe(lojaId)) },
                    )
                }

                composable(
                    route = AppRoutes.LOGIN_ROUTE_PATTERN,
                    arguments = listOf(
                        navArgument("fromWelcome") {
                            type = NavType.BoolType
                            defaultValue = false
                        },
                    ),
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Up,
                            animationSpec = tween(280, easing = FastOutSlowInEasing),
                        ) + fadeIn(tween(200))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.Down,
                            animationSpec = tween(240, easing = FastOutSlowInEasing),
                        ) + fadeOut(tween(170))
                    },
                ) { entry ->
                    val fromWelcome = entry.arguments?.getBoolean("fromWelcome") == true
                    LoginScreen(
                        viewModel = authViewModel,
                        onBack = { navController.popBackStack() },
                        onSuccess = { handleAuthSuccess(fromWelcome) },
                        onOpenCadastro = {
                            val target = if (fromWelcome) AppRoutes.CADASTRO_FROM_WELCOME else AppRoutes.CADASTRO
                            navController.navigate(target) {
                                popUpTo(AppRoutes.LOGIN_ROUTE_PATTERN) { inclusive = true }
                            }
                        },
                    )
                }

                composable(
                    route = AppRoutes.CADASTRO_ROUTE_PATTERN,
                    arguments = listOf(
                        navArgument("fromWelcome") {
                            type = NavType.BoolType
                            defaultValue = false
                        },
                    ),
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Up,
                            animationSpec = tween(280, easing = FastOutSlowInEasing),
                        ) + fadeIn(tween(200))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.Down,
                            animationSpec = tween(240, easing = FastOutSlowInEasing),
                        ) + fadeOut(tween(170))
                    },
                ) { entry ->
                    val fromWelcome = entry.arguments?.getBoolean("fromWelcome") == true
                    CadastroScreen(
                        viewModel = authViewModel,
                        onBack = { navController.popBackStack() },
                        onSuccess = { handleAuthSuccess(fromWelcome) },
                        onOpenLogin = {
                            val target = if (fromWelcome) AppRoutes.LOGIN_FROM_WELCOME else AppRoutes.LOGIN
                            navController.navigate(target) {
                                popUpTo(AppRoutes.CADASTRO_ROUTE_PATTERN) { inclusive = true }
                            }
                        },
                    )
                }

                composable(
                    route = AppRoutes.GARAGEM_ADICIONAR,
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(280, easing = FastOutSlowInEasing),
                        ) + fadeIn(tween(200))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(250, easing = FastOutSlowInEasing),
                        ) + fadeOut(tween(180))
                    },
                ) {
                    MotoFormScreen(
                        motoId = null,
                        viewModel = garagemViewModel,
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() },
                    )
                }

                composable(
                    route = AppRoutes.GARAGEM_EDITAR,
                    arguments = listOf(navArgument("motoId") { type = NavType.StringType }),
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(280, easing = FastOutSlowInEasing),
                        ) + fadeIn(tween(200))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(250, easing = FastOutSlowInEasing),
                        ) + fadeOut(tween(180))
                    },
                ) { entry ->
                    val motoId = entry.arguments?.getString("motoId")
                    MotoFormScreen(
                        motoId = motoId,
                        viewModel = garagemViewModel,
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
