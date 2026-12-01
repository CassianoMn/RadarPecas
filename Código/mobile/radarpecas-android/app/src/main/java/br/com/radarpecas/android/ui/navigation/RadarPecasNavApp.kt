package br.com.radarpecas.android.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
    val icon: ImageVector,
)

private val bottomTabs = listOf(
    BottomTab(AppRoutes.MAPA, "Mapa", Icons.Default.Map),
    BottomTab(AppRoutes.EXPLORAR, "Explorar", Icons.Default.Search),
    BottomTab(AppRoutes.GARAGEM, "Garagem", Icons.Default.TwoWheeler),
    BottomTab(AppRoutes.PERFIL, "Perfil", Icons.Default.Person),
)

private val topLevelRoutes = bottomTabs.map(BottomTab::route).toSet()

@Composable
fun RadarPecasNavApp(container: AppContainer) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // ViewModels de topo compartilhados entre abas e fluxos filhos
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

    // Warmup do servidor (Render cold start)
    var warmupStatus by remember { mutableStateOf(WarmupStatus.CHECKING) }
    var warmupAttempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(warmupAttempt) {
        warmupStatus = WarmupStatus.CHECKING
        warmupStatus = when (container.lojaRepository.checkHealth()) {
            is ApiResult.Success -> WarmupStatus.READY
            is ApiResult.Error -> WarmupStatus.OFFLINE
        }
    }

    // Atualiza GPS silenciosamente se a permissão já estiver concedida (LGPD: apenas em memória)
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
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { navigateTopLevel(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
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

                composable(AppRoutes.LOGIN) {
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

                composable(AppRoutes.CADASTRO) {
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

                composable(AppRoutes.GARAGEM_ADICIONAR) {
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
