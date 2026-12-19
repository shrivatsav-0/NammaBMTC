package vasuki.nammabmtc.ui.map

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.location.Location
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.google.android.gms.maps.model.LatLng
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.infowindow.InfoWindow
import vasuki.nammabmtc.domain.RouteGeometrySanitizer
import vasuki.nammabmtc.ui.theme.NammaTheme

data class MapMarkerData(
    val id: String,
    val position: LatLng,
    val title: String,
    val snippet: String? = null,
    val heading: Float = 0f,
    val isBus: Boolean = true,
    val isEstimated: Boolean = false,
    val isSelected: Boolean = false,
    val showHeading: Boolean = true
)

private data class BusDrawableKey(
    val quantHeading: Int,
    val isEstimated: Boolean,
    val isSelected: Boolean,
    val hasSelectionContext: Boolean,
    val showHeading: Boolean,
    val accentArgb: Int,
    val onAccentArgb: Int,
    val densityBits: Int
)

private data class CircleDrawableKey(
    val sizeDp: Float,
    val strokeDp: Float,
    val fillArgb: Int,
    val strokeArgb: Int,
    val densityBits: Int
)

private val busMarkerCache = HashMap<BusDrawableKey, Drawable>()
private val stopMarkerCache = HashMap<CircleDrawableKey, Drawable>()
private val userPositionCache = HashMap<CircleDrawableKey, Drawable>()

@Composable
fun BusMapView(
    modifier: Modifier = Modifier,
    busMarkers: List<MapMarkerData> = emptyList(),
    stopPositions: List<LatLng> = emptyList(),
    routeGeometry: List<LatLng> = emptyList(),
    travelledGeometry: List<LatLng> = emptyList(),
    focusPosition: LatLng? = null,
    userPosition: LatLng? = null,
    selectedBusId: String? = null,
    selectedStopPosition: LatLng? = null,
    trackingKey: Int? = null,
    recenterSignal: Int = 0,
    isEstimated: Boolean = false,
    allowStopFallbackLine: Boolean = true,
    showAttribution: Boolean = true,
    attributionBottomPadding: Dp = 12.dp,
    onMarkerClick: (MapMarkerData) -> Unit = {},
    onBusSelected: (MapMarkerData) -> Unit = {},
    onStopClick: (Int, LatLng) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val colors = NammaTheme.colors
    val isDark = colors.isDark
    val mapLoadingArgb = colors.mapLoading.toArgb()
    val inkArgb = colors.ink.toArgb()
    val routeArgb = colors.route.toArgb()
    val borderStrongArgb = colors.borderStrong.toArgb()
    val textArgb = colors.text.toArgb()
    val accentArgb = colors.accent.toArgb()
    val onAccentArgb = colors.onAccent.toArgb()

    val darkTileFilter = remember { createDarkTileColorFilter() }

    val mapView = remember {
        val config = Configuration.getInstance()
        config.userAgentValue = "${context.packageName}/1.0 (Android; BMTC Transit Tracker)"
        config.osmdroidBasePath = File(context.cacheDir, "osmdroid")
        config.osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")

        val openStreetMapHttps = XYTileSource(
            "OpenStreetMapHttps",
            0,
            19,
            256,
            ".png",
            arrayOf(
                "https://a.tile.openstreetmap.org/",
                "https://b.tile.openstreetmap.org/",
                "https://c.tile.openstreetmap.org/"
            )
        )

        MapView(context).apply {
            setTileSource(openStreetMapHttps)
            setMultiTouchControls(true)
            setUseDataConnection(true)
            isTilesScaledToDpi = false
            clipToPadding = true
            clipToOutline = true
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 8.0
            maxZoomLevel = 19.0
            controller.setZoom(13.8)
            controller.setCenter(GeoPoint(12.9716, 77.5946))
            overlayManager.tilesOverlay.apply {
                loadingBackgroundColor = mapLoadingArgb
                loadingLineColor = android.graphics.Color.TRANSPARENT
                setColorFilter(if (isDark) darkTileFilter else null)
            }
        }
    }

    val overlayState = remember(mapView) { MapOverlayState() }
    var isMapReady by remember { mutableStateOf(false) }

    DisposableEffect(mapView) {
        val handler = Handler(Looper.getMainLooper()) {
            isMapReady = true
            true
        }
        val handlers = mapView.tileProvider.tileRequestCompleteHandlers
        handlers.add(handler)

        onDispose {
            handlers.remove(handler)
        }
    }

    LaunchedEffect(mapView) {
        delay(1000L)
        isMapReady = true
    }

    LaunchedEffect(mapView, overlayState) {
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        mapView.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                }

                MotionEvent.ACTION_MOVE -> {
                    if (overlayState.trackingKey != null &&
                        (abs(event.x - downX) > touchSlop ||
                            abs(event.y - downY) > touchSlop)
                    ) {
                        overlayState.autoFollow = false
                    }
                }

                MotionEvent.ACTION_POINTER_DOWN -> {
                    if (overlayState.trackingKey != null) {
                        overlayState.autoFollow = false
                    }
                }
            }
            false
        }
    }

    DisposableEffect(mapView) {
        onDispose {
            overlayState.busOverlays.values.forEach { cancelAnimation(it) }
            mapView.onDetach()
        }
    }

    LifecycleResumeEffect(mapView) {
        mapView.onResume()
        onPauseOrDispose { mapView.onPause() }
    }

    LaunchedEffect(focusPosition, trackingKey) {
        if (trackingKey == null &&
            focusPosition != null &&
            isInBengaluru(focusPosition)
        ) {
            mapView.controller.animateTo(
                GeoPoint(focusPosition.latitude, focusPosition.longitude),
                14.5,
                600L
            )
        }
    }

    LaunchedEffect(recenterSignal, trackingKey, selectedBusId, focusPosition, userPosition) {
        if (recenterSignal == 0) return@LaunchedEffect
        if (trackingKey != null) {
            overlayState.autoFollow = true
            val preferred = selectedBusId?.let { overlayState.busOverlays[it]?.target }
                ?.takeIf { isInBengaluru(it) }
                ?: overlayState.busOverlays.values
                    .firstOrNull { isInBengaluru(it.target) }
                    ?.target
                ?: return@LaunchedEffect
            mapView.controller.animateTo(
                GeoPoint(preferred.latitude, preferred.longitude),
                mapView.zoomLevelDouble,
                600L
            )
        } else {
            val target = when {
                focusPosition != null && isInBengaluru(focusPosition) -> focusPosition
                userPosition != null && isValidCoordinate(userPosition) -> userPosition
                else -> selectedBusId?.let { overlayState.busOverlays[it]?.target }
                    ?.takeIf { isInBengaluru(it) }
                    ?: overlayState.busOverlays.values
                        .firstOrNull { isInBengaluru(it.target) }
                        ?.target
            }
            if (target != null) {
                val targetZoom = if (focusPosition == null && userPosition != null && target == userPosition) {
                    15.2
                } else {
                    mapView.zoomLevelDouble.coerceAtLeast(14.5)
                }
                mapView.controller.animateTo(
                    GeoPoint(target.latitude, target.longitude),
                    targetZoom,
                    600L
                )
            } else {
                val fitPoints = if (routeGeometry.size >= 2) routeGeometry else stopPositions
                if (fitPoints.size >= 2) {
                    zoomToFitPoints(mapView, fitPoints)
                } else {
                    mapView.controller.animateTo(GeoPoint(12.9716, 77.5946), 13.8, 600L)
                }
            }
        }
    }

    LaunchedEffect(stopPositions, routeGeometry, focusPosition, trackingKey) {
        if (trackingKey != null) return@LaunchedEffect
        val fitPoints = if (routeGeometry.size >= 2) routeGeometry else stopPositions
        if (fitPoints.size >= 2 && focusPosition == null) {
            zoomToFitPoints(mapView, fitPoints)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { map ->
                if (overlayState.lastIsDark != isDark || overlayState.lastMapLoadingArgb != mapLoadingArgb) {
                    overlayState.lastIsDark = isDark
                    overlayState.lastMapLoadingArgb = mapLoadingArgb
                    map.overlayManager.tilesOverlay.apply {
                        loadingBackgroundColor = mapLoadingArgb
                        loadingLineColor = android.graphics.Color.TRANSPARENT
                        setColorFilter(if (isDark) darkTileFilter else null)
                    }
                }

                val isFallbackGeometry = allowStopFallbackLine && routeGeometry.size < 2
                val geometry = when {
                    routeGeometry.size >= 2 -> routeGeometry
                    allowStopFallbackLine -> stopPositions
                    else -> emptyList()
                }
                syncRoute(
                    map = map,
                    state = overlayState,
                    points = geometry,
                    travelledPoints = travelledGeometry,
                    isFallback = isFallbackGeometry,
                    inkArgb = inkArgb,
                    routeArgb = routeArgb,
                    borderStrongArgb = borderStrongArgb,
                    context = context
                )
                syncStops(
                    map = map,
                    state = overlayState,
                    points = stopPositions,
                    selectedStopPosition = selectedStopPosition,
                    inkArgb = inkArgb,
                    textArgb = textArgb,
                    accentArgb = accentArgb,
                    onAccentArgb = onAccentArgb,
                    context = context,
                    onStopClick = onStopClick
                )
                syncUserPosition(
                    map = map,
                    state = overlayState,
                    userPosition = userPosition,
                    routeArgb = routeArgb,
                    onAccentArgb = onAccentArgb,
                    context = context
                )
                syncBuses(
                    map = map,
                    state = overlayState,
                    buses = busMarkers,
                    selectedBusId = selectedBusId,
                    isEstimated = isEstimated,
                    trackingKey = trackingKey,
                    accentArgb = accentArgb,
                    onAccentArgb = onAccentArgb,
                    inkArgb = inkArgb,
                    textArgb = textArgb,
                    context = context,
                    onMarkerClick = { bus ->
                        onMarkerClick(bus)
                        onBusSelected(bus)
                    }
                )
                reorderOverlays(map, overlayState)
                map.invalidate()
            }
        )

        if (showAttribution) {
            OsmAttributionText(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = attributionBottomPadding)
            )
        }

        AnimatedVisibility(
            visible = !isMapReady,
            enter = fadeIn(),
            exit = fadeOut(animationSpec = tween(300))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.mapLoading),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = colors.accent,
                        strokeWidth = 2.5.dp
                    )
                    Text(
                        text = "Loading map...",
                        style = NammaTheme.typography.caption,
                        color = colors.muted
                    )
                }
            }
        }
    }
}

@Composable
fun OsmAttributionText(modifier: Modifier = Modifier) {
    Text(
        text = "© OpenStreetMap contributors",
        style = NammaTheme.typography.caption.copy(
            fontSize = 9.sp,
            lineHeight = 12.sp
        ),
        color = NammaTheme.colors.attribution,
        modifier = modifier
    )
}

private fun createDarkTileColorFilter(): ColorMatrixColorFilter {
    val invert = ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    invert.postConcat(ColorMatrix().apply { setSaturation(0f) })
    return ColorMatrixColorFilter(invert)
}

private fun zoomToFitPoints(mapView: MapView, fitPoints: List<LatLng>) {
    val valid = fitPoints.filter { isInBengaluru(it) }
    if (valid.size < 2) return
    var minLat = Double.MAX_VALUE
    var maxLat = -Double.MAX_VALUE
    var minLon = Double.MAX_VALUE
    var maxLon = -Double.MAX_VALUE
    for (point in valid) {
        if (point.latitude < minLat) minLat = point.latitude
        if (point.latitude > maxLat) maxLat = point.latitude
        if (point.longitude < minLon) minLon = point.longitude
        if (point.longitude > maxLon) maxLon = point.longitude
    }
    if (minLat < maxLat && minLon < maxLon) {
        val bbox = BoundingBox(
            maxLat + 0.015,
            maxLon + 0.015,
            minLat - 0.015,
            minLon - 0.015
        )
        mapView.zoomToBoundingBox(bbox, true, 70)
    }
}

private class MapOverlayState {
    var lastIsDark: Boolean? = null
    var lastMapLoadingArgb: Int? = null
    var polylines: List<Polyline> = emptyList()
    var polylinePoints: List<LatLng>? = null
    var travelledPoints: List<LatLng>? = null
    var polylineIsFallback: Boolean = false
    var polylineColorsKey: Triple<Int, Int, Int>? = null
    var stopMarkers: List<Marker> = emptyList()
    var stopPoints: List<LatLng>? = null
    var selectedStopMarker: Marker? = null
    var selectedStopPosition: LatLng? = null
    var stopColorsKey: Pair<Int, Int>? = null
    var selectedStopColorsKey: Pair<Int, Int>? = null
    var userMarker: Marker? = null
    var userPosition: LatLng? = null
    var userColorsKey: Pair<Int, Int>? = null
    val busOverlays = LinkedHashMap<String, BusOverlayState>()
    var trackingKey: Int? = null
    var hasCentered: Boolean = false
    var autoFollow: Boolean = true
}

private class BusOverlayState(
    val marker: Marker,
    var target: LatLng,
    var renderedPosition: LatLng,
    var isSelected: Boolean = false,
    var animator: ValueAnimator? = null
)

private fun syncRoute(
    map: MapView,
    state: MapOverlayState,
    points: List<LatLng>,
    travelledPoints: List<LatLng>,
    isFallback: Boolean,
    inkArgb: Int,
    routeArgb: Int,
    borderStrongArgb: Int,
    context: Context
) {
    val valid = points.filter { isInBengaluru(it) }
    val validTravelled = travelledPoints.filter { isInBengaluru(it) }
    val colorsKey = Triple(inkArgb, routeArgb, borderStrongArgb)

    if (state.polylinePoints == valid &&
        state.travelledPoints == validTravelled &&
        state.polylineIsFallback == isFallback &&
        state.polylineColorsKey == colorsKey
    ) {
        return
    }

    state.polylines.forEach { map.overlays.remove(it) }
    state.polylines = emptyList()
    state.polylinePoints = valid
    state.travelledPoints = validTravelled
    state.polylineIsFallback = isFallback
    state.polylineColorsKey = colorsKey

    val mainSegments = if (valid.size >= 2) {
        if (isFallback) listOf(valid) else RouteGeometrySanitizer.sanitizeSegments(valid)
    } else {
        emptyList()
    }
    val travelledSegments = if (validTravelled.size >= 2) {
        RouteGeometrySanitizer.sanitizeSegments(validTravelled)
    } else {
        emptyList()
    }

    if (mainSegments.isEmpty() && travelledSegments.isEmpty()) return

    val density = context.resources.displayMetrics.density
    val created = ArrayList<Polyline>()

    fun buildPolyline(
        segment: List<LatLng>,
        colorArgb: Int,
        widthDp: Float,
        dashed: Boolean = false
    ): Polyline? {
        if (segment.size < 2) return null
        return Polyline(map).apply {
            setPoints(segment.map { GeoPoint(it.latitude, it.longitude) })
            outlinePaint.color = colorArgb
            outlinePaint.strokeWidth = widthDp * density
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
            outlinePaint.isAntiAlias = true
            if (dashed) {
                outlinePaint.pathEffect = DashPathEffect(
                    floatArrayOf(10f * density, 8f * density),
                    0f
                )
            }
            infoWindow = null
            setOnClickListener { _, _, _ -> true }
            map.overlays.add(this)
        }
    }

    // Layer 1: 11 dp ink casing underneath all route segments
    for (segment in mainSegments) {
        buildPolyline(
            segment = segment,
            colorArgb = if (isFallback) ColorUtils.setAlphaComponent(inkArgb, 180) else inkArgb,
            widthDp = 11f,
            dashed = isFallback
        )?.let { created.add(it) }
    }
    for (segment in travelledSegments) {
        buildPolyline(
            segment = segment,
            colorArgb = inkArgb,
            widthDp = 11f
        )?.let { created.add(it) }
    }

    // Layer 2: 6 dp active route line
    for (segment in mainSegments) {
        buildPolyline(
            segment = segment,
            colorArgb = if (isFallback) ColorUtils.setAlphaComponent(routeArgb, 190) else routeArgb,
            widthDp = 6f,
            dashed = isFallback
        )?.let { created.add(it) }
    }

    // Layer 3: 6 dp borderStrong travelled line on top of active route
    for (segment in travelledSegments) {
        buildPolyline(
            segment = segment,
            colorArgb = borderStrongArgb,
            widthDp = 6f
        )?.let { created.add(it) }
    }

    state.polylines = created
}

private fun syncStops(
    map: MapView,
    state: MapOverlayState,
    points: List<LatLng>,
    selectedStopPosition: LatLng?,
    inkArgb: Int,
    textArgb: Int,
    accentArgb: Int,
    onAccentArgb: Int,
    context: Context,
    onStopClick: (Int, LatLng) -> Unit
) {
    val valid = points.filter { isInBengaluru(it) }
    val stopColorsKey = Pair(inkArgb, textArgb)
    val selectedColorsKey = Pair(accentArgb, onAccentArgb)

    if (state.stopPoints != valid || state.stopColorsKey != stopColorsKey) {
        state.stopMarkers.forEach { map.overlays.remove(it) }
        state.stopMarkers = emptyList()
        state.stopPoints = valid
        state.stopColorsKey = stopColorsKey

        if (valid.isNotEmpty()) {
            val stopDrawable = getCachedStopMarkerDrawable(
                context = context,
                fillArgb = inkArgb,
                strokeArgb = textArgb
            )
            state.stopMarkers = valid.mapIndexed { index, latLng ->
                val marker = Marker(map).apply {
                    position = GeoPoint(latLng.latitude, latLng.longitude)
                    icon = stopDrawable
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    infoWindow = null
                    setOnMarkerClickListener { m, _ ->
                        m.closeInfoWindow()
                        InfoWindow.closeAllInfoWindowsOn(map)
                        onStopClick(index, latLng)
                        true
                    }
                }
                map.overlays.add(marker)
                marker
            }
        }
    }

    val validSelected = selectedStopPosition?.takeIf { isInBengaluru(it) }
    if (state.selectedStopPosition != validSelected || state.selectedStopColorsKey != selectedColorsKey) {
        state.selectedStopMarker?.let { map.overlays.remove(it) }
        state.selectedStopMarker = null
        state.selectedStopPosition = validSelected
        state.selectedStopColorsKey = selectedColorsKey

        if (validSelected != null) {
            val selectedDrawable = getCachedCircleMarkerDrawable(
                context = context,
                cache = stopMarkerCache,
                sizeDp = 22f,
                strokeDp = 3f,
                fillArgb = accentArgb,
                strokeArgb = onAccentArgb
            )
            val marker = Marker(map).apply {
                position = GeoPoint(validSelected.latitude, validSelected.longitude)
                icon = selectedDrawable
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                infoWindow = null
                setOnMarkerClickListener { m, _ ->
                    m.closeInfoWindow()
                    InfoWindow.closeAllInfoWindowsOn(map)
                    val idx = valid.indexOfFirst { it == validSelected }
                    onStopClick(idx, validSelected)
                    true
                }
            }
            map.overlays.add(marker)
            state.selectedStopMarker = marker
        }
    }
}

private fun syncUserPosition(
    map: MapView,
    state: MapOverlayState,
    userPosition: LatLng?,
    routeArgb: Int,
    onAccentArgb: Int,
    context: Context
) {
    val validPos = userPosition?.takeIf { isValidCoordinate(it) }
    val colorsKey = Pair(routeArgb, onAccentArgb)
    if (state.userPosition == validPos && state.userColorsKey == colorsKey) return

    state.userMarker?.let { map.overlays.remove(it) }
    state.userMarker = null
    state.userPosition = validPos
    state.userColorsKey = colorsKey

    if (validPos == null) return

    val drawable = getCachedCircleMarkerDrawable(
        context = context,
        cache = userPositionCache,
        sizeDp = 18f,
        strokeDp = 2f,
        fillArgb = routeArgb,
        strokeArgb = onAccentArgb
    )
    val marker = Marker(map).apply {
        position = GeoPoint(validPos.latitude, validPos.longitude)
        icon = drawable
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        infoWindow = null
        setOnMarkerClickListener { m, _ ->
            m.closeInfoWindow()
            InfoWindow.closeAllInfoWindowsOn(map)
            true
        }
    }
    map.overlays.add(marker)
    state.userMarker = marker
}

private fun syncBuses(
    map: MapView,
    state: MapOverlayState,
    buses: List<MapMarkerData>,
    selectedBusId: String?,
    isEstimated: Boolean,
    trackingKey: Int?,
    accentArgb: Int,
    onAccentArgb: Int,
    inkArgb: Int,
    textArgb: Int,
    context: Context,
    onMarkerClick: (MapMarkerData) -> Unit
) {
    val valid = buses.filter { isInBengaluru(it.position) }
    val validIds = valid.map { it.id }.toSet()

    val staleIds = state.busOverlays.keys.filter { it !in validIds }
    for (id in staleIds) {
        val overlay = state.busOverlays.remove(id) ?: continue
        cancelAnimation(overlay)
        map.overlays.remove(overlay.marker)
    }

    if (state.trackingKey != trackingKey) {
        state.trackingKey = trackingKey
        state.hasCentered = false
        state.autoFollow = true
    }

    val isTrackingMode = trackingKey != null
    val hasSelectionContext = selectedBusId != null || valid.any { it.isSelected }
    val primaryId = if (isTrackingMode) {
        selectedBusId?.takeIf { it in validIds }
            ?: valid.firstOrNull { it.isSelected }?.id
            ?: valid.firstOrNull()?.id
    } else {
        null
    }

    for (bus in valid) {
        val busSelected = if (selectedBusId != null) {
            bus.id == selectedBusId
        } else {
            bus.isSelected
        }
        val busEstimated = isEstimated || bus.isEstimated

        val overlay = state.busOverlays[bus.id] ?: BusOverlayState(
            marker = Marker(map).apply {
                position = GeoPoint(bus.position.latitude, bus.position.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                map.overlays.add(this)
            },
            target = bus.position,
            renderedPosition = bus.position,
            isSelected = busSelected
        ).also { state.busOverlays[bus.id] = it }

        overlay.isSelected = busSelected
        overlay.marker.title = bus.title
        overlay.marker.snippet = bus.snippet
        overlay.marker.infoWindow = null
        overlay.marker.icon = if (bus.isBus) {
            getCachedBusMarkerDrawable(
                context = context,
                heading = bus.heading,
                isEstimated = busEstimated,
                isSelected = busSelected,
                hasSelectionContext = hasSelectionContext,
                showHeading = bus.showHeading,
                accentArgb = accentArgb,
                onAccentArgb = onAccentArgb
            )
        } else {
            if (busSelected) {
                getCachedCircleMarkerDrawable(
                    context = context,
                    cache = stopMarkerCache,
                    sizeDp = 22f,
                    strokeDp = 3f,
                    fillArgb = accentArgb,
                    strokeArgb = onAccentArgb
                )
            } else {
                getCachedStopMarkerDrawable(
                    context = context,
                    fillArgb = inkArgb,
                    strokeArgb = textArgb
                )
            }
        }
        overlay.marker.setOnMarkerClickListener { m, _ ->
            m.closeInfoWindow()
            InfoWindow.closeAllInfoWindowsOn(map)
            onMarkerClick(bus)
            true
        }

        if (overlay.target == bus.position) continue

        val start = overlay.renderedPosition
        cancelAnimation(overlay)
        overlay.target = bus.position

        val shouldAnimate = isTrackingMode && bus.id == primaryId
        if (!shouldAnimate ||
            start == bus.position ||
            distanceMeters(start, bus.position) > SNAP_DISTANCE_M
        ) {
            overlay.marker.position = GeoPoint(bus.position.latitude, bus.position.longitude)
            overlay.renderedPosition = bus.position
        } else {
            startBusAnimation(map, overlay, start, bus.position)
        }
    }

    if (!isTrackingMode) return

    val primary = primaryId?.let { state.busOverlays[it] } ?: return
    val target = primary.target
    if (!state.hasCentered) {
        state.hasCentered = true
        map.post {
            map.controller.animateTo(
                GeoPoint(target.latitude, target.longitude),
                14.5,
                600L
            )
        }
    } else if (state.autoFollow && !isBusVisible(map, target)) {
        map.controller.animateTo(
            GeoPoint(target.latitude, target.longitude),
            map.zoomLevelDouble,
            600L
        )
    }
}

private fun startBusAnimation(
    map: MapView,
    overlay: BusOverlayState,
    start: LatLng,
    target: LatLng
) {
    val marker = overlay.marker
    val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = MARKER_ANIMATION_MS
        interpolator = DecelerateInterpolator()
        addUpdateListener { valueAnimator ->
            val fraction = valueAnimator.animatedFraction
            val lat = start.latitude + (target.latitude - start.latitude) * fraction
            val lon = start.longitude + (target.longitude - start.longitude) * fraction
            marker.position = GeoPoint(lat, lon)
            overlay.renderedPosition = LatLng(lat, lon)
            map.invalidate()
        }
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (overlay.animator !== animation) return
                marker.position = GeoPoint(target.latitude, target.longitude)
                overlay.renderedPosition = target
                overlay.animator = null
                map.invalidate()
            }
        })
    }
    overlay.animator = animator
    animator.start()
}

private fun cancelAnimation(overlay: BusOverlayState) {
    overlay.animator?.removeAllListeners()
    overlay.animator?.removeAllUpdateListeners()
    overlay.animator?.cancel()
    overlay.animator = null
}

private fun reorderOverlays(map: MapView, state: MapOverlayState) {
    val extraCount = (if (state.selectedStopMarker != null) 1 else 0) +
        (if (state.userMarker != null) 1 else 0)
    val desired = ArrayList<Overlay>(
        state.polylines.size + state.stopMarkers.size + state.busOverlays.size + extraCount
    )
    desired.addAll(state.polylines)
    desired.addAll(state.stopMarkers)
    state.selectedStopMarker?.let { desired.add(it) }
    state.userMarker?.let { desired.add(it) }
    state.busOverlays.values.filter { !it.isSelected }.forEach { desired.add(it.marker) }
    state.busOverlays.values.filter { it.isSelected }.forEach { desired.add(it.marker) }

    if (map.overlays.size == desired.size &&
        map.overlays.indices.all { map.overlays[it] === desired[it] }
    ) {
        return
    }

    map.overlays.clear()
    map.overlays.addAll(desired)
}

private fun isBusVisible(map: MapView, target: LatLng): Boolean {
    val box = map.boundingBox ?: return true
    if (box.latNorth <= box.latSouth || box.lonEast <= box.lonWest) return true

    val latMargin = (box.latNorth - box.latSouth) * 0.12
    val lonMargin = (box.lonEast - box.lonWest) * 0.12
    return target.latitude in (box.latSouth + latMargin)..(box.latNorth - latMargin) &&
        target.longitude in (box.lonWest + lonMargin)..(box.lonEast - lonMargin)
}

private fun distanceMeters(from: LatLng, to: LatLng): Double {
    val results = FloatArray(1)
    Location.distanceBetween(
        from.latitude,
        from.longitude,
        to.latitude,
        to.longitude,
        results
    )
    return results[0].toDouble()
}

private fun isInBengaluru(position: LatLng): Boolean =
    position.latitude in 11.0..15.5 && position.longitude in 75.0..80.0

private fun isValidCoordinate(position: LatLng): Boolean =
    position.latitude in -90.0..90.0 &&
        position.longitude in -180.0..180.0 &&
        !(position.latitude == 0.0 && position.longitude == 0.0)

private fun getCachedStopMarkerDrawable(
    context: Context,
    fillArgb: Int,
    strokeArgb: Int
): Drawable = getCachedCircleMarkerDrawable(
    context = context,
    cache = stopMarkerCache,
    sizeDp = 12f,
    strokeDp = 2.5f,
    fillArgb = fillArgb,
    strokeArgb = strokeArgb
)

private fun getCachedCircleMarkerDrawable(
    context: Context,
    cache: HashMap<CircleDrawableKey, Drawable>,
    sizeDp: Float,
    strokeDp: Float,
    fillArgb: Int,
    strokeArgb: Int
): Drawable {
    val density = context.resources.displayMetrics.density
    val key = CircleDrawableKey(
        sizeDp = sizeDp,
        strokeDp = strokeDp,
        fillArgb = fillArgb,
        strokeArgb = strokeArgb,
        densityBits = density.toBits()
    )
    cache[key]?.let { return it }

    val size = (sizeDp * density).roundToInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val strokeWidth = strokeDp * density
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = fillArgb
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.strokeWidth = strokeWidth
        color = strokeArgb
    }

    val center = size / 2f
    val radius = (center - (strokeWidth / 2f)).coerceAtLeast(1f)
    canvas.drawCircle(center, center, radius, fillPaint)
    canvas.drawCircle(center, center, radius, strokePaint)

    val drawable = BitmapDrawable(context.resources, bitmap)
    cache[key] = drawable
    return drawable
}

private fun getCachedBusMarkerDrawable(
    context: Context,
    heading: Float,
    isEstimated: Boolean,
    isSelected: Boolean,
    hasSelectionContext: Boolean,
    showHeading: Boolean,
    accentArgb: Int,
    onAccentArgb: Int
): Drawable {
    val normalized = ((heading % 360f) + 360f) % 360f
    val quantHeading = (((normalized / 15f).roundToInt() * 15) % 360)
    val density = context.resources.displayMetrics.density

    val key = BusDrawableKey(
        quantHeading = quantHeading,
        isEstimated = isEstimated,
        isSelected = isSelected,
        hasSelectionContext = hasSelectionContext,
        showHeading = showHeading,
        accentArgb = accentArgb,
        onAccentArgb = onAccentArgb,
        densityBits = density.toBits()
    )
    busMarkerCache[key]?.let { return it }

    val isSubduedUnselected = hasSelectionContext && !isSelected
    val showHalo = !isSubduedUnselected

    val size = (60f * density).roundToInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val center = size / 2f

    val strokeWidth = (if (isSubduedUnselected) 2.2f else 3f) * density
    val outerRadius = (if (isSubduedUnselected) 14f else 18f) * density
    val circleRadius = outerRadius - (strokeWidth / 2f)

    // 1. Soft accent halo at 16% opacity
    if (showHalo) {
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = ColorUtils.setAlphaComponent(accentArgb, (255f * 0.16f).roundToInt())
        }
        canvas.drawCircle(center, center, 27f * density, haloPaint)
    }

    // 2. Circle fill + stroke (solid accent + 3dp white, or no fill + dashed white if estimated)
    if (isEstimated) {
        val dashedStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            strokeCap = Paint.Cap.BUTT
            color = if (isSubduedUnselected) {
                ColorUtils.setAlphaComponent(onAccentArgb, 200)
            } else {
                onAccentArgb
            }
            pathEffect = DashPathEffect(
                floatArrayOf(4.5f * density, 3.2f * density),
                0f
            )
        }
        canvas.drawCircle(center, center, circleRadius, dashedStrokePaint)
    } else {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = if (isSubduedUnselected) {
                ColorUtils.setAlphaComponent(accentArgb, 215)
            } else {
                accentArgb
            }
        }
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = onAccentArgb
        }
        canvas.drawCircle(center, center, circleRadius, fillPaint)
        canvas.drawCircle(center, center, circleRadius, ringPaint)
    }

    // 3. White heading arrow outside the circle (rotated to quantized 15-degree heading)
    if (showHeading) {
        canvas.save()
        canvas.rotate(quantHeading.toFloat(), center, center)
        val arrowGap = 1.5f * density
        val arrowHeight = (if (isSubduedUnselected) 5.0f else 6.0f) * density
        val arrowHalfWidth = (if (isSubduedUnselected) 3.8f else 4.5f) * density
        val baseY = center - outerRadius - arrowGap
        val tipY = baseY - arrowHeight

        val arrowPath = Path().apply {
            moveTo(center, tipY)
            lineTo(center - arrowHalfWidth, baseY)
            lineTo(center + arrowHalfWidth, baseY)
            close()
        }
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = onAccentArgb
        }
        canvas.drawPath(arrowPath, arrowPaint)
        canvas.restore()
    }

    // 4. Upright white bus glyph in the center
    val glyphScale = if (isSubduedUnselected) 0.8f else 1.0f
    val bWidth = 11.5f * density * glyphScale
    val bHeight = 13.0f * density * glyphScale
    val bLeft = center - (bWidth / 2f)
    val bTop = center - (bHeight / 2f) - (0.5f * density * glyphScale)
    val bRight = bLeft + bWidth
    val bBottom = bTop + bHeight

    if (isEstimated) {
        val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = 1.6f * density * glyphScale
            color = onAccentArgb
        }
        canvas.drawRoundRect(
            bLeft,
            bTop,
            bRight,
            bBottom,
            2.4f * density * glyphScale,
            2.4f * density * glyphScale,
            outlinePaint
        )
        // Windshield divider line
        val dividerY = bTop + (6.2f * density * glyphScale)
        canvas.drawLine(bLeft, dividerY, bRight, dividerY, outlinePaint)

        // Headlights + wheel feet in white
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = onAccentArgb
        }
        val dotRadius = 1.05f * density * glyphScale
        val dotY = bBottom - (2.6f * density * glyphScale)
        canvas.drawCircle(bLeft + (2.8f * density * glyphScale), dotY, dotRadius, dotPaint)
        canvas.drawCircle(bRight - (2.8f * density * glyphScale), dotY, dotRadius, dotPaint)

        val footW = 1.8f * density * glyphScale
        val footH = 1.6f * density * glyphScale
        canvas.drawRoundRect(
            bLeft + (1.4f * density * glyphScale),
            bBottom,
            bLeft + (1.4f * density * glyphScale) + footW,
            bBottom + footH,
            0.7f * density * glyphScale,
            0.7f * density * glyphScale,
            dotPaint
        )
        canvas.drawRoundRect(
            bRight - (1.4f * density * glyphScale) - footW,
            bBottom,
            bRight - (1.4f * density * glyphScale),
            bBottom + footH,
            0.7f * density * glyphScale,
            0.7f * density * glyphScale,
            dotPaint
        )
    } else {
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = onAccentArgb
        }
        val cutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = accentArgb
        }
        canvas.drawRoundRect(
            bLeft,
            bTop,
            bRight,
            bBottom,
            2.4f * density * glyphScale,
            2.4f * density * glyphScale,
            whitePaint
        )
        // Wheel feet
        val footW = 2.0f * density * glyphScale
        val footH = 1.6f * density * glyphScale
        canvas.drawRoundRect(
            bLeft + (1.4f * density * glyphScale),
            bBottom - (0.4f * density * glyphScale),
            bLeft + (1.4f * density * glyphScale) + footW,
            bBottom + footH,
            0.8f * density * glyphScale,
            0.8f * density * glyphScale,
            whitePaint
        )
        canvas.drawRoundRect(
            bRight - (1.4f * density * glyphScale) - footW,
            bBottom - (0.4f * density * glyphScale),
            bRight - (1.4f * density * glyphScale),
            bBottom + footH,
            0.8f * density * glyphScale,
            0.8f * density * glyphScale,
            whitePaint
        )
        // Windshield cutout
        canvas.drawRoundRect(
            bLeft + (1.6f * density * glyphScale),
            bTop + (1.8f * density * glyphScale),
            bRight - (1.6f * density * glyphScale),
            bTop + (6.6f * density * glyphScale),
            1.1f * density * glyphScale,
            1.1f * density * glyphScale,
            cutoutPaint
        )
        // Headlight cutouts
        val dotRadius = 1.1f * density * glyphScale
        val dotY = bBottom - (2.4f * density * glyphScale)
        canvas.drawCircle(bLeft + (2.9f * density * glyphScale), dotY, dotRadius, cutoutPaint)
        canvas.drawCircle(bRight - (2.9f * density * glyphScale), dotY, dotRadius, cutoutPaint)
    }

    val drawable = BitmapDrawable(context.resources, bitmap)
    busMarkerCache[key] = drawable
    return drawable
}

private const val MARKER_ANIMATION_MS = 2_000L
private const val SNAP_DISTANCE_M = 1_000.0
