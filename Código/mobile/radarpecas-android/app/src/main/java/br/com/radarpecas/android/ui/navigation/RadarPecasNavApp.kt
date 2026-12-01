package br.com.radarpecas.android.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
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
import br.com.radarpecas.android.ui.features.mapa.MapaScreen
import br.com.radarpecas.android.ui.features.mapa.MapaViewModel
import br.com.radarpecas.android.ui.features.oferta.OfertaDetalheScreen
import br.com.radarpecas.android.ui.features.oferta.OfertaDetalheViewModel

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val bottomTabs = listOf(
    BottomTab(AppRoutes.MAPA, "Mapa", Icons.Filled.Map, Icons.Outlined.Map),
    BottomTab(AppRoutes.EXPLORAR, "Explorar", Icons.Filled.Search, Icons.Outlined.Search),
    BottomTab(AppRoutes.GARAGEM, "Garagem", Icons.Filled.TwoWheeler, Icons.Outlined.TwoWheeler),
    BottomTab(AppRoutes.PERFIL, "Perfil", Icons.Filled.Person, Icons.Outlined.Person),
)

private val topLevelRoutes = bottomTabs.map(BottomTab::route).toSet()

@Composable
fun RadarPecasNavApp(container: AppContainer) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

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

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val showBottomBar = currentRoute in topLevelRoutes

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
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
            ColdStartBanner(
                status = warmupStatus,
                onRetry = {
                    warmupAttempt++
                    mapaViewModel.carregarLojas()
                },
            )

            NavHost(
                navController = navController,
                startDestination = AppRoutes.MAPA,
                modifier = Modifier.weight(1f),
                enterTransition = { fadeIn(animationSpec = tween(180)) },
                exitTransition = { fadeOut(animationSpec = tween(150)) },
                popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                popExitTransition = { fadeOut(animationSpec = tween(150)) },
            ) {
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
                    )
                }

                composable(
                    route = AppRoutes.LOJA_DETALHE,
                    arguments = listOf(navArgument("lojaId") { type = NavType.StringType }),
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(240),
                        ) + fadeIn(tween(180))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(220),
                        ) + fadeOut(tween(160))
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
                            animationSpec = tween(240),
                        ) + fadeIn(tween(180))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(220),
                        ) + fadeOut(tween(160))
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
                    route = AppRoutes.LOGIN,
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Up,
                            animationSpec = tween(240),
                        ) + fadeIn(tween(180))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.Down,
                            animationSpec = tween(220),
                        ) + fadeOut(tween(160))
                    },
                ) {
                    LoginScreen(
                        viewModel = authViewModel,
                        onBack = { navController.popBackStack() },
                        onSuccess = { navController.popBackStack() },
                        onOpenCadastro = {
                            navController.navigate(AppRoutes.CADASTRO) {
                                popUpTo(AppRoutes.LOGIN) { inclusive = true }
                            }
                        },
                    )
                }

                composable(
                    route = AppRoutes.CADASTRO,
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Up,
                            animationSpec = tween(240),
                        ) + fadeIn(tween(180))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.Down,
                            animationSpec = tween(220),
                        ) + fadeOut(tween(160))
                    },
                ) {
                    CadastroScreen(
                        viewModel = authViewModel,
                        onBack = { navController.popBackStack() },
                        onSuccess = { navController.popBackStack() },
                        onOpenLogin = {
                            navController.navigate(AppRoutes.LOGIN) {
                                popUpTo(AppRoutes.CADASTRO) { inclusive = true }
                            }
                        },
                    )
                }

                composable(
                    route = AppRoutes.GARAGEM_ADICIONAR,
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(240),
                        ) + fadeIn(tween(180))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(220),
                        ) + fadeOut(tween(160))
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
                            animationSpec = tween(240),
                        ) + fadeIn(tween(180))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(220),
                        ) + fadeOut(tween(160))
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
