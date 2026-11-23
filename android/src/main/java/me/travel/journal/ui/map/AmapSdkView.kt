package me.travel.journal.ui.map

import android.content.ComponentCallbacks
import android.content.res.Configuration
import android.graphics.Color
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
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.MapView
import com.amap.api.maps.MapsInitializer
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.LatLngBounds
import com.amap.api.maps.model.MarkerOptions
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
    val state = remember(session, credentialRevision, privacy) {
        MapsInitializer.updatePrivacyShow(context, privacy.includesAmapPolicy, privacy.shown)
        MapsInitializer.updatePrivacyAgree(context, privacy.agreed)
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
    LaunchedEffect(view, logoBottomPx) {
        logoBottomPx?.let { view.map.uiSettings.setLogoBottomMargin(it) }
    }
    fun me.travel.journal.services.AmapCoordinate.sdk() = LatLng(lat, lng)
    AndroidView(factory = { view }, modifier = modifier)
    LaunchedEffect(view, content.markers, content.paths, content.selectedEventId) {
        val map = view.map
        map.clear()
        content.paths.forEach { points ->
            map.addPolyline(PolylineOptions().addAll(points.map { it.sdk() }).width(9f).color(Color.rgb(180, 91, 64)))
        }
        content.markers.forEach { marker ->
            val selected = marker.eventId == content.selectedEventId
            map.addMarker(MarkerOptions().position(marker.coordinate.sdk()).title(marker.title)
                .icon(BitmapDescriptorFactory.defaultMarker(if (selected) BitmapDescriptorFactory.HUE_ORANGE else BitmapDescriptorFactory.HUE_RED))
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
