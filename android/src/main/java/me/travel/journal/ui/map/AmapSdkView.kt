package me.travel.journal.ui.map

import android.content.ComponentCallbacks
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.os.RemoteException
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import me.travel.journal.ui.settings.LocalAppPrivacyUi
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.MapView
import com.amap.api.maps.MapsInitializer
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.LatLngBounds
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.BitmapDescriptor
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.amap.api.maps.model.PolylineOptions

/** SDK construction is gated by real consent + an independently configured Android SDK Key. */
@Composable
fun AmapSdkView(
    session: AmapSdkSession,
    credentialRevision: Int,
    privacy: AmapPrivacyConsent,
    content: AmapMapContent,
    modifier: Modifier = Modifier,
    onState: (AmapSdkState) -> Unit,
    onPickEvent: (String) -> Unit,
    interactive: Boolean = true,
    logoBottomInset: Dp? = null,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val networkAllowed = LocalAppPrivacyUi.current?.mode?.allowsNetwork != false
    val state = remember(session, credentialRevision, privacy, networkAllowed) {
        if (!networkAllowed || !session.allowsNetwork()) return@remember AmapSdkState.Offline
        if (privacy.accepted) {
            MapsInitializer.updatePrivacyShow(context, privacy.includesAmapPolicy, privacy.shown)
            MapsInitializer.updatePrivacyAgree(context, privacy.agreed)
        }
        try {
            session.prepare(privacy, credentialRevision) { key ->
                MapsInitializer.setApiKey(key)
                MapsInitializer.initialize(context.applicationContext)
            }
        } catch (_: RemoteException) { AmapSdkState.InitializationFailed }
    }
    LaunchedEffect(state) { onState(state) }
    if (state != AmapSdkState.Initialized) return
    val view = rememberSaveable(context, session, owner, saver = Saver<MapView, Bundle>(
        save = { map -> Bundle().also { map.onSaveInstanceState(it) } },
        restore = { saved -> MapView(context).apply { onCreate(saved) } },
    )) { MapView(context).apply { onCreate(null) } }
    val currentPick by rememberUpdatedState(onPickEvent)
    var mapLoaded by remember(view) { mutableStateOf(false) }
    var framedPoints by rememberSaveable(view) { mutableStateOf<List<Double>?>(null) }
    var framedFocus by rememberSaveable(view) { mutableStateOf<List<Double>?>(null) }
    DisposableEffect(view, owner) {
        if (!interactive) {
            view.map.uiSettings.apply {
                setAllGesturesEnabled(false)
                isCompassEnabled = false
                isScaleControlsEnabled = false
            }
            view.importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        var resumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> { view.onResume(); resumed = true }
                Lifecycle.Event.ON_PAUSE -> { view.onPause(); resumed = false }
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        view.map.uiSettings.isZoomControlsEnabled = false
        view.map.setOnMapLoadedListener { mapLoaded = true }
        view.map.setOnMarkerClickListener { marker ->
            (marker.`object` as? String)?.let { currentPick(it) }
            true
        }
        val application = context.applicationContext
        val callbacks = object : ComponentCallbacks {
            override fun onConfigurationChanged(configuration: Configuration) = Unit
            override fun onLowMemory() { view.onLowMemory() }
        }
        application.registerComponentCallbacks(callbacks)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            application.unregisterComponentCallbacks(callbacks)
            if (resumed) view.onPause()
            view.onDestroy()
        }
    }
    val logoBottomPx = with(LocalDensity.current) { logoBottomInset?.roundToPx() }
    val scale = LocalDensity.current.density
    val pins = remember(view, scale) { listOf(mapPin(scale, selected = false), mapPin(scale, selected = true)) }
    val roadTextures = remember(view) { mutableMapOf<Int, BitmapDescriptor>() }
    LaunchedEffect(view, logoBottomPx) {
        logoBottomPx?.let { view.map.uiSettings.setLogoBottomMargin(it) }
    }
    fun me.travel.journal.services.AmapCoordinate.sdk() = LatLng(lat, lng)
    AndroidView(factory = { view }, modifier = modifier)
    LaunchedEffect(view, content.markers, content.paths, content.selectedEventId, scale) {
        val map = view.map
        map.clear()
        content.paths.forEach { route ->
            val points = route.points.map { it.sdk() }
            val width = if (route.schematic) 4f else 7f
            val z = if (route.schematic) 0f else 2f
            fun options(): PolylineOptions = PolylineOptions().addAll(points)
                .lineCapType(PolylineOptions.LineCapType.LineCapRound)
                .lineJoinType(PolylineOptions.LineJoinType.LineJoinRound)
            map.addPolyline(options().width((width + 4f) * scale).zIndex(z).color(Color.WHITE)
                .setDottedLine(route.schematic).setDottedLineType(PolylineOptions.DOTTEDLINE_TYPE_SQUARE))
            val stroke = options().width(width * scale).zIndex(z + 1f).color(route.color)
            if (route.schematic) {
                stroke.setDottedLine(true).setDottedLineType(PolylineOptions.DOTTEDLINE_TYPE_SQUARE)
            } else {
                stroke.setCustomTexture(roadTextures.getOrPut(route.color) { roadTexture(route.color) }).setUseTexture(true)
            }
            map.addPolyline(stroke)
        }
        content.markers.groupBy { it.coordinate }.values.forEach { group ->
            val marker = group.firstOrNull { it.eventId == content.selectedEventId } ?: group.first()
            val selected = marker.eventId == content.selectedEventId
            map.addMarker(MarkerOptions().position(marker.coordinate.sdk()).title(marker.title)
                .anchor(.5f, .5f).icon(pins[if (selected) 1 else 0])
                .zIndex(if (selected) 1f else 0f))?.`object` = marker.eventId
        }
    }
    LaunchedEffect(view, mapLoaded, content.markers.map { it.coordinate }, content.focus) {
        val pointInput = content.markers.flatMap { listOf(it.coordinate.lng, it.coordinate.lat) }
        val focusInput = content.focus?.let { listOf(it.lng, it.lat) }
        if (mapLoaded && (framedPoints != pointInput || framedFocus != focusInput)) {
            val points = content.markers.map { it.coordinate }
            when {
                content.focus != null -> view.map.moveCamera(CameraUpdateFactory.newLatLngZoom(content.focus.sdk(), 15f))
                points.distinct().size == 1 -> view.map.moveCamera(CameraUpdateFactory.newLatLngZoom(points.first().sdk(), 14f))
                points.isNotEmpty() -> view.map.moveCamera(CameraUpdateFactory.newLatLngBounds(
                    LatLngBounds.builder().apply { points.forEach { include(it.sdk()) } }.build(), 75))
            }
            framedPoints = pointInput
            framedFocus = focusInput
        }
    }
}

private fun mapPin(scale: Float, selected: Boolean): BitmapDescriptor {
    val size = (40f * scale).toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap).apply { scale(size / 40f, size / 40f) }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val accent = 0xffc95f4a.toInt()
    val radius = if (selected) 15f else 14f
    if (selected) {
        paint.color = 0x36c95f4a
        canvas.drawCircle(20f, 20f, 19f, paint)
    }
    paint.color = Color.WHITE
    canvas.drawCircle(20f, 20f, radius, paint)
    paint.color = accent
    canvas.drawCircle(20f, 20f, 4f, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = if (selected) 2.5f else 2f
    paint.alpha = if (selected) 255 else 217
    canvas.drawCircle(20f, 20f, radius - paint.strokeWidth / 2f, paint)
    return BitmapDescriptorFactory.fromBitmap(bitmap)
}

private fun roadTexture(color: Int): BitmapDescriptor {
    val bitmap = Bitmap.createBitmap(32, 128, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
    val arrow = Path().apply {
        moveTo(6f, 71f)
        lineTo(16f, 59f)
        lineTo(26f, 71f)
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 5f
    }
    Canvas(bitmap).drawPath(arrow, paint)
    return BitmapDescriptorFactory.fromBitmap(bitmap)
}
