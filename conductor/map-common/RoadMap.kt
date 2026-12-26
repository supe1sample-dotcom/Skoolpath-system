@file:Suppress("DEPRECATION")
package com.example

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

data class GeoPoint(val latitude: Double, val longitude: Double) {
    fun position() = LatLng(latitude, longitude)
}

fun mapPoint(lat: Double?, lon: Double?) =
    if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) GeoPoint(lat, lon) else null

fun JSONObject.point() = mapPoint(optDouble("latitude"), optDouble("longitude"))

fun JSONObject?.routeLine(): List<GeoPoint> {
    val geometry = this?.optJSONObject("geometry") ?: return emptyList()
    if (geometry.optString("type") != "LineString") return emptyList()
    val coordinates = geometry.optJSONArray("coordinates") ?: return emptyList()
    return List(coordinates.length()) { i ->
        val pair = coordinates.optJSONArray(i) ?: return emptyList()
        mapPoint(pair.optDouble(1), pair.optDouble(0)) ?: return emptyList()
    }
}

data class Pin(val label: String, val point: GeoPoint, val id: String = "", val bus: Boolean = false,
               val fresh: Boolean = false)
data class RouteMapData(val line: List<GeoPoint> = emptyList(), val pins: List<Pin> = emptyList())

private fun busIcon(view: MapView, colour: Int): org.maplibre.android.annotations.Icon {
    val size = (40 * view.resources.displayMetrics.density).toInt()
    val bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    with(android.graphics.Canvas(bitmap)) {
        scale(size / 40f, size / 40f)
        paint.color = android.graphics.Color.WHITE
        drawRoundRect(1f, 1f, 39f, 39f, 10f, 10f, paint)
        paint.color = colour
        drawRoundRect(3f, 3f, 37f, 37f, 8f, 8f, paint)
        paint.color = android.graphics.Color.WHITE
        drawRoundRect(10f, 8f, 30f, 29f, 4f, 4f, paint)
        for (x in listOf(14f, 26f)) drawCircle(x, 29f, 2.5f, paint)
        paint.color = colour
        drawRect(12f, 12f, 28f, 21f, paint)
        for (x in listOf(14f, 26f)) drawCircle(x, 25f, 1.5f, paint)
    }
    return IconFactory.getInstance(view.context).fromBitmap(bitmap)
}

@Composable
fun RoadMap(data: RouteMapData, modifier: Modifier, selected: String = "", onSelect: (String) -> Unit = {},
            following: Boolean? = null, onFollow: (Boolean) -> Unit = {},
            extra: @Composable () -> Unit = {}) {
    if (data.pins.isEmpty() && data.line.size < 2) {
        Box(modifier, contentAlignment = Alignment.Center) { Text("Location unavailable") }
        return
    }
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    val style = if (dark) BuildConfig.MAP_STYLE_DARK else BuildConfig.MAP_STYLE
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val callback by rememberUpdatedState(onSelect)
    val followCallback by rememberUpdatedState(onFollow)
    var camera by rememberSaveable { mutableStateOf<org.maplibre.android.camera.CameraPosition?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    key(style, lifecycle, attempt) {
        var view by remember { mutableStateOf<MapView?>(null) }
        var ready by remember { mutableStateOf<MapLibreMap?>(null) }
        var failed by remember { mutableStateOf(false) }
        val previous = remember { mutableMapOf<String, GeoPoint>() }
        val icons = remember { mutableMapOf<Int, org.maplibre.android.annotations.Icon>() }
        var localFollow by rememberSaveable { mutableStateOf(false) }
        var restore by remember { mutableStateOf(camera != null) }
        val follow = following ?: localFollow
        fun changeFollow(value: Boolean) { localFollow = value; followCallback(value) }
        val bus = (data.pins.firstOrNull { it.bus && it.id == selected } ?: data.pins.singleOrNull { it.bus })?.takeIf { it.fresh }
        fun fit(map: MapLibreMap) {
            val points = (data.line + data.pins.map { it.point }).distinct().map { it.position() }
            if (points.isEmpty()) return
            map.moveCamera(if (points.size == 1) CameraUpdateFactory.newLatLngZoom(points.first(), 15.0)
                else CameraUpdateFactory.newLatLngBounds(LatLngBounds.Builder().includes(points).build(), 48))
        }
        Box(modifier) {
            AndroidView(factory = { context ->
                MapLibre.getInstance(context)
                MapView(context).also { v ->
                    view = v
                    v.onCreate(null)
                    v.addOnDidFailLoadingMapListener { failed = true }
                    v.getMapAsync { map ->
                        map.addOnCameraIdleListener { if (ready === map) camera = map.cameraPosition }
                        map.addOnCameraMoveStartedListener { reason ->
                            if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) changeFollow(false)
                        }
                        map.setStyle(style) { if (view === v) ready = map }
                    }
                }
            }, modifier = Modifier.fillMaxSize())
            DisposableEffect(view, lifecycle) {
                val v = view
                val memory = object : android.content.ComponentCallbacks2 {
                    override fun onConfigurationChanged(config: android.content.res.Configuration) = Unit
                    override fun onLowMemory() { v?.onLowMemory() }
                    override fun onTrimMemory(level: Int) {
                        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) onLowMemory()
                    }
                }
                v?.context?.applicationContext?.registerComponentCallbacks(memory)
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> v?.onStart()
                        Lifecycle.Event.ON_RESUME -> v?.onResume()
                        Lifecycle.Event.ON_PAUSE -> v?.onPause()
                        Lifecycle.Event.ON_STOP -> v?.onStop()
                        else -> Unit
                    }
                }
                lifecycle.addObserver(observer)
                onDispose {
                    v?.context?.applicationContext?.unregisterComponentCallbacks(memory)
                    lifecycle.removeObserver(observer)
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) v?.onPause()
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) v?.onStop()
                    v?.onDestroy()
                }
            }
            LaunchedEffect(ready, data, selected) {
                val map = ready ?: return@LaunchedEffect
                map.clear()
                if (data.line.size > 1) map.addPolyline(PolylineOptions().addAll(data.line.map { it.position() })
                    .color(if (dark) 0xff72ceff.toInt() else 0xff1458ae.toInt()).width(5f))
                previous.keys.retainAll(data.pins.filter { it.fresh }.map { it.id }.toSet())
                val ids = data.pins.associate { pin ->
                    val from = if (pin.bus && pin.fresh) previous.put(pin.id, pin.point) else null
                    val target = pin.point
                    val options = MarkerOptions().position(target.position()).title(pin.label)
                    if (pin.bus) view?.let { v ->
                        val colour = if (pin.fresh) 0xff07634c.toInt() else 0xff525b68.toInt()
                        options.icon(icons.getOrPut(colour) { busIcon(v, colour) })
                    }
                    val marker = map.addMarker(options)
                    if (from != null && from != target && kotlin.math.abs(from.longitude-target.longitude)<180) {
                        val result = FloatArray(2)
                        android.location.Location.distanceBetween(from.latitude, from.longitude,
                            target.latitude, target.longitude, result)
                        marker.snippet = "Heading ${((result[1]+360)%360).toInt()}°"
                        if (result[0] < 500) launch {
                            androidx.compose.animation.core.animate(0f, 1f, animationSpec = androidx.compose.animation.core.tween(700)) { t, _ ->
                                marker.position = LatLng(from.latitude + (target.latitude-from.latitude)*t,
                                    from.longitude + (target.longitude-from.longitude)*t)
                            }
                        }
                    }
                    if (selected.isNotEmpty() && pin.id == selected) map.selectMarker(marker)
                    marker.id to pin.id
                }
                map.setOnMarkerClickListener { marker ->
                    ids[marker.id]?.takeIf { it.isNotEmpty() }?.let { callback(it) }
                    false
                }
            }
            LaunchedEffect(ready, data.line, data.pins.map { it.id }) {
                ready?.let { map ->
                    val saved = camera
                    if (restore && saved != null) map.moveCamera(CameraUpdateFactory.newCameraPosition(saved))
                    else if (!follow || bus == null) fit(map)
                    restore = false
                }
            }
            LaunchedEffect(ready, bus, follow) {
                if (follow && bus != null) ready?.animateCamera(CameraUpdateFactory.newLatLng(bus.point.position()))
            }
            if (failed) Button({ attempt++ }, Modifier.align(Alignment.Center)) { Text("Map unavailable · Retry") }
            else if (ready == null) CircularProgressIndicator(Modifier.align(Alignment.Center))
            else Row(Modifier.align(Alignment.TopEnd).horizontalScroll(rememberScrollState()).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                extra()
                if (bus != null) FilledTonalButton({ changeFollow(!follow) }) { Text(if (follow) "Unfollow" else "Follow") }
                FilledTonalButton({ changeFollow(false); ready?.let { fit(it) } }) { Text("Fit") }
                data.pins.firstOrNull { !it.bus && it.label == "School" }?.let { school ->
                    FilledTonalButton({
                        changeFollow(false)
                        ready?.animateCamera(CameraUpdateFactory.newLatLngZoom(school.point.position(), 15.0))
                    }) { Text("School") }
                }
                FilledTonalButton({ ready?.animateCamera(CameraUpdateFactory.zoomIn()) }) { Text("Zoom in") }
                FilledTonalButton({ ready?.animateCamera(CameraUpdateFactory.zoomOut()) }) { Text("Zoom out") }
            }
            Surface(Modifier.align(Alignment.BottomCenter)) {
                Text("OpenFreeMap · © OpenMapTiles · © OpenStreetMap", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
