package br.com.radarpecas.android.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.radarpecas.android.BuildConfig
import br.com.radarpecas.android.core.intent.ExternalIntents
import br.com.radarpecas.android.core.location.GeoPoint
import br.com.radarpecas.android.core.location.LocationProvider
import br.com.radarpecas.android.core.network.LojaDto
import br.com.radarpecas.android.core.network.RadarPecasApi
import br.com.radarpecas.android.ui.components.OsmMapView
import br.com.radarpecas.android.ui.theme.RadarAccentGold
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScaffoldHomeScreen(
    api: RadarPecasApi,
    locationProvider: LocationProvider,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var currentLocation by remember { mutableStateOf(LocationProvider.ITABAIANA_SE) }
    var statusText by remember { mutableStateOf("Conectando à API em produção...") }
    var isLoading by remember { mutableStateOf(true) }
    var lojas by remember { mutableStateOf<List<LojaDto>>(emptyList()) }

    suspend fun carregarDados(point: GeoPoint) {
        isLoading = true
        statusText = "Conectando (${BuildConfig.API_BASE_URL})..."
        try {
            val health = api.health()
            val lojasResp = api.listarLojas(userLat = point.latitude, userLon = point.longitude)
            lojas = lojasResp.data.orEmpty()
            statusText = "API ${health.status} • ${lojas.size} lojas carregadas (${point.label})"
        } catch (ex: Exception) {
            statusText = "Sem conexão no momento (cold start ou rede): ${ex.localizedMessage ?: "tente novamente"}"
        } finally {
            isLoading = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        if (granted.values.any { it }) {
            scope.launch {
                val gps = locationProvider.getCurrentLocationOrNull()
                if (gps != null) {
                    currentLocation = gps
                    carregarDados(gps)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val initialPoint = locationProvider.getCurrentLocationOrNull() ?: LocationProvider.ITABAIANA_SE
        currentLocation = initialPoint
        carregarDados(initialPoint)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("RadarPeças", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                actions = {
                    IconButton(
                        onClick = {
                            if (locationProvider.hasLocationPermission()) {
                                scope.launch {
                                    val gps = locationProvider.getCurrentLocationOrNull()
                                    if (gps != null) {
                                        currentLocation = gps
                                        carregarDados(gps)
                                    }
                                }
                            } else {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    ),
                                )
                            }
                        },
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = "Usar minha localização")
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Explore, contentDescription = null) },
                    label = { Text("Explorar") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text("Produtos") },
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Build, contentDescription = null) },
                    label = { Text("Garagem") },
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Person, contentDescription = null) },
                    label = { Text("Perfil") },
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (selectedTab == 0) {
                OsmMapView(
                    center = currentLocation,
                    zoom = 13.0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                )

                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(lojas, key = { it.id }) { loja ->
                        LojaPreviewCard(
                            loja = loja,
                            onRouteClick = {
                                ExternalIntents.openRoute(
                                    context = context,
                                    latitude = loja.latitude,
                                    longitude = loja.longitude,
                                    label = loja.nomeFantasia,
                                )
                            },
                        )
                    }
                }
            } else {
                val tabName = when (selectedTab) {
                    1 -> "Explorar Produtos (/api/busca)"
                    2 -> "Garagem Virtual (/api/garagem)"
                    else -> "Conta e Perfil (/api/auth)"
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = tabName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Esqueleto pronto para implementação conforme docs/mobile-android.md.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LojaPreviewCard(
    loja: LojaDto,
    onRouteClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = loja.nomeFantasia,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = RadarAccentGold,
                        modifier = Modifier.height(16.dp),
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f", loja.mediaAvaliacao),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = loja.enderecoCompleto,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val distLabel = loja.distanciaKm?.let {
                    String.format(Locale.forLanguageTag("pt-BR"), "%.1f km", it)
                } ?: "Sergipe"
                Text(
                    text = distLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
                FilledTonalButton(
                    onClick = onRouteClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.height(16.dp))
                    Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                    Text("Rota")
                }
            }
        }
    }
}
