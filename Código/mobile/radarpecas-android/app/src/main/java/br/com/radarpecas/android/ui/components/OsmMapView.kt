package br.com.radarpecas.android.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import br.com.radarpecas.android.core.location.GeoPoint
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

data class MapPin(
    val id: String,
    val title: String,
    val latitude: Double,
    val longitude: Double,
)

private const val USER_SOURCE_ID = "radarpecas-user-source"
private const val USER_LAYER_ID = "radarpecas-user-layer"
private const val STORE_SOURCE_ID = "radarpecas-stores-source"
private const val STORE_LAYER_ID = "radarpecas-stores-layer"

private const val ICON_STORE_DEFAULT = "radarpecas-pin-default"
private const val ICON_STORE_SELECTED = "radarpecas-pin-selected"
private const val ICON_USER_DOT = "radarpecas-user-dot"

private const val PROP_ID = "id"
private const val PROP_TITLE = "title"
private const val PROP_SELECTED = "selected"

/**
 * Componente Jetpack Compose encapsulando MapLibre Native com tiles gratuitos OpenStreetMap
 * (asset://osm_style.json), suporte a pins em GeoJSON/SymbolLayer, seleção por toque e modo mini-mapa.
 */
@Composable
fun OsmMapView(
    center: GeoPoint,
    zoom: Double = 13.0,
    pins: List<MapPin> = emptyList(),
    selectedPinId: String? = null,
    userLocation: GeoPoint? = null,
    interactive: Boolean = true,
    onPinClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnPinClick by rememberUpdatedState(onPinClick)

    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    var lastCameraKey by remember { mutableStateOf<Triple<Double, Double, Double>?>(null) }

    val mapView = remember(context) {
        MapView(context).apply {
            onCreate(Bundle())
            getMapAsync { map ->
                mapRef = map
                map.uiSettings.apply {
                    setAllGesturesEnabled(interactive)
                    isCompassEnabled = interactive
                    isLogoEnabled = false
                    isAttributionEnabled = interactive
                }
                map.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(center.latitude, center.longitude))
                    .zoom(zoom)
                    .build()
                lastCameraKey = Triple(center.latitude, center.longitude, zoom)

                map.setStyle(Style.Builder().fromUri("asset://osm_style.json")) { style ->
                    setupMapLayers(style)
                    styleReady = true
                }

                map.addOnMapClickListener { latLng ->
                    val callback = latestOnPinClick ?: return@addOnMapClickListener false
                    val screenPoint = map.projection.toScreenLocation(latLng)
                    val hitArea = RectF(
                        screenPoint.x - 36f,
                        screenPoint.y - 48f,
                        screenPoint.x + 36f,
                        screenPoint.y + 24f,
                    )
                    val features = map.queryRenderedFeatures(hitArea, STORE_LAYER_ID)
                    val clickedId = features.firstOrNull()?.getStringProperty(PROP_ID)
                    if (!clickedId.isNullOrBlank()) {
                        callback(clickedId)
                        true
                    } else {
                        false
                    }
                }
            }
        }
    }

    // Atualiza pins e marcador do usuário sem recriar o MapView
    LaunchedEffect(styleReady, pins, selectedPinId, userLocation) {
        val style = mapRef?.style?.takeIf { styleReady && it.isFullyLoaded } ?: return@LaunchedEffect
        updateStoreSource(style, pins, selectedPinId)
        updateUserSource(style, userLocation)
    }

    // Move a câmera apenas quando o centro ou zoom mudar efetivamente
    LaunchedEffect(mapRef, center.latitude, center.longitude, zoom) {
        val map = mapRef ?: return@LaunchedEffect
        val key = Triple(center.latitude, center.longitude, zoom)
        if (lastCameraKey != key) {
            lastCameraKey = key
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(LatLng(center.latitude, center.longitude), zoom),
            )
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
    )
}

private fun setupMapLayers(style: Style) {
    if (style.getImage(ICON_STORE_DEFAULT) == null) {
        style.addImage(ICON_STORE_DEFAULT, createPinBitmap(fillHex = "#006375", sizePx = 76))
    }
    if (style.getImage(ICON_STORE_SELECTED) == null) {
        style.addImage(ICON_STORE_SELECTED, createPinBitmap(fillHex = "#F59E0B", sizePx = 92))
    }
    if (style.getImage(ICON_USER_DOT) == null) {
        style.addImage(ICON_USER_DOT, createUserDotBitmap(sizePx = 44))
    }

    if (style.getSource(USER_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(USER_SOURCE_ID, FeatureCollection.fromFeatures(emptyList())))
    }
    if (style.getSource(STORE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(STORE_SOURCE_ID, FeatureCollection.fromFeatures(emptyList())))
    }

    if (style.getLayer(USER_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(USER_LAYER_ID, USER_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(ICON_USER_DOT),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )
    }

    if (style.getLayer(STORE_LAYER_ID) == null) {
        val iconExpression = Expression.switchCase(
            Expression.eq(Expression.get(PROP_SELECTED), Expression.literal(true)),
            Expression.literal(ICON_STORE_SELECTED),
            Expression.literal(ICON_STORE_DEFAULT),
        )
        style.addLayer(
            SymbolLayer(STORE_LAYER_ID, STORE_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(iconExpression),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )
    }
}

private fun updateStoreSource(style: Style, pins: List<MapPin>, selectedPinId: String?) {
    val source = style.getSourceAs<GeoJsonSource>(STORE_SOURCE_ID) ?: return
    val features = pins.map { pin ->
        Feature.fromGeometry(Point.fromLngLat(pin.longitude, pin.latitude)).apply {
            addStringProperty(PROP_ID, pin.id)
            addStringProperty(PROP_TITLE, pin.title)
            addBooleanProperty(PROP_SELECTED, pin.id == selectedPinId)
        }
    }
    source.setGeoJson(FeatureCollection.fromFeatures(features))
}

private fun updateUserSource(style: Style, userLocation: GeoPoint?) {
    val source = style.getSourceAs<GeoJsonSource>(USER_SOURCE_ID) ?: return
    val features = if (userLocation != null) {
        listOf(Feature.fromGeometry(Point.fromLngLat(userLocation.longitude, userLocation.latitude)))
    } else {
        emptyList()
    }
    source.setGeoJson(FeatureCollection.fromFeatures(features))
}

private fun createPinBitmap(fillHex: String, sizePx: Int): Bitmap {
    val width = sizePx
    val height = (sizePx * 1.25f).toInt()
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val cx = width / 2f
    val radius = width * 0.36f
    val cy = radius + width * 0.08f

    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(55, 15, 23, 42)
        style = Paint.Style.FILL
    }
    canvas.drawOval(cx - radius * 0.48f, height - 10f, cx + radius * 0.48f, height - 2f, shadowPaint)

    val pinPath = Path().apply {
        addCircle(cx, cy, radius, Path.Direction.CW)
        moveTo(cx - radius * 0.72f, cy + radius * 0.48f)
        lineTo(cx, height - 7f)
        lineTo(cx + radius * 0.72f, cy + radius * 0.48f)
        close()
    }

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = width * 0.08f
        strokeJoin = Paint.Join.ROUND
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor(fillHex)
        style = Paint.Style.FILL
    }
    val innerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    canvas.drawPath(pinPath, borderPaint)
    canvas.drawPath(pinPath, fillPaint)
    canvas.drawCircle(cx, cy, radius * 0.36f, innerDotPaint)
    return bitmap
}

private fun createUserDotBitmap(sizePx: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val center = sizePx / 2f

    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(65, 37, 99, 235)
        style = Paint.Style.FILL
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2563EB")
        style = Paint.Style.FILL
    }

    canvas.drawCircle(center, center, center, haloPaint)
    canvas.drawCircle(center, center, center * 0.58f, borderPaint)
    canvas.drawCircle(center, center, center * 0.42f, dotPaint)
    return bitmap
}
