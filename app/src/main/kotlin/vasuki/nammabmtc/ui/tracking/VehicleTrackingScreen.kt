package vasuki.nammabmtc.ui.tracking

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.delay
import vasuki.nammabmtc.AppContainer
import vasuki.nammabmtc.data.model.LiveLocationItem
import vasuki.nammabmtc.data.model.RouteStopItem
import vasuki.nammabmtc.data.model.StopSearchItem
import vasuki.nammabmtc.data.model.VehicleItem
import vasuki.nammabmtc.data.repository.RecentRouteItem
import vasuki.nammabmtc.data.util.EtaParser
import vasuki.nammabmtc.domain.RouteGeometrySanitizer
import vasuki.nammabmtc.ui.components.BadgeKind
import vasuki.nammabmtc.ui.components.Banner
import vasuki.nammabmtc.ui.components.CircleIconButton
import vasuki.nammabmtc.ui.components.EmptyState
import vasuki.nammabmtc.ui.components.FloatingCard
import vasuki.nammabmtc.ui.components.NammaCard
import vasuki.nammabmtc.ui.components.NammaChip
import vasuki.nammabmtc.ui.components.NammaSheetSurface
import vasuki.nammabmtc.ui.components.PillSearchField
import vasuki.nammabmtc.ui.components.PrimaryButton
import vasuki.nammabmtc.ui.components.SecondaryButton
import vasuki.nammabmtc.ui.components.StatusBadge
import vasuki.nammabmtc.ui.components.StopTimelineState
import vasuki.nammabmtc.ui.components.TimelineStop
import vasuki.nammabmtc.ui.map.BusMapView
import vasuki.nammabmtc.ui.map.MapMarkerData
import vasuki.nammabmtc.ui.theme.NammaTheme

sealed class LastSearchedTarget {
    abstract val label: String

    data class Vehicle(val query: String) : LastSearchedTarget() {
        override val label: String get() = query
    }

    data class Route(val routeNo: String, val routeParentId: Int? = null) : LastSearchedTarget() {
        override val label: String get() = routeNo
    }
}

private data class TrackingSnapshot(
    val busPosition: LatLng?,
    val routeNo: String?,
    val plate: String,
    val destination: String,
    val nextStopName: String,
    val targetStopIndex: Int,
    val etaMinutes: Long?,
    val isEtaEstimated: Boolean,
    val userNearestStopIndex: Int,
    val userNearestStopName: String?,
    val userStopDistanceMeters: Double?,
    val userStopPassed: Boolean,
    val progressFraction: Float,
    val stopPositions: List<LatLng>,
    val travelledGeometry: List<LatLng>,
    val badgeKind: BadgeKind
)

@Composable
fun VehicleTrackingScreen(
    viewModel: VehicleTrackingViewModel,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onSaveBus: (VehicleItem) -> Unit = {},
    onShowDetailChange: (Boolean) -> Unit = {},
    lastSearchedTarget: LastSearchedTarget? = null,
    recentRoutes: List<RecentRouteItem> = emptyList(),
    onTrackLastSearched: (LastSearchedTarget) -> Unit = { target ->
        if (target is LastSearchedTarget.Vehicle) {
            viewModel.updateSearchQuery(target.query)
            viewModel.searchVehicle(target.query)
        }
    },
    onSelectRecentRoute: (RecentRouteItem) -> Unit = {},
    onSelectPlateTarget: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val pinnedVehicles by viewModel.pinnedVehicles.collectAsState()
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    var showDetail by remember { mutableStateOf(false) }
    var showStopsOnMap by remember { mutableStateOf(true) }
    var showNearbyStops by remember { mutableStateOf(false) }
    var nearbyStops by remember { mutableStateOf<List<StopSearchItem>>(emptyList()) }
    var selectedNearbyStopName by remember { mutableStateOf<String?>(null) }
    var userPosition by remember { mutableStateOf<LatLng?>(readLastKnownBengaluruLocation(context)) }
    var crtsUserStopEtaMinutes by remember { mutableStateOf<Long?>(null) }
    var recenterSignal by remember { mutableIntStateOf(0) }
    var selectedStopPosition by remember { mutableStateOf<LatLng?>(null) }
    var isSavedFeedback by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.any { it }
        if (granted) {
            userPosition = readLastKnownBengaluruLocation(context)
        }
        recenterSignal++
    }

    val live = state.liveLocation
    val hasTrackedData = state.selectedVehicle != null &&
        (live != null || state.routeStops.isNotEmpty() || state.isSimulated)
    val isLocating = !hasTrackedData && (
        state.isLoading ||
            (state.selectedVehicle != null && live == null && state.routeStops.isEmpty() && !state.isSimulated)
        )
    val isPicker = !hasTrackedData && !state.isLoading &&
        state.selectedVehicle == null && state.searchResults.size > 1
    val isErrorState = !hasTrackedData && !state.isLoading &&
        state.selectedVehicle == null && state.errorMessage != null

    LaunchedEffect(state.selectedVehicle?.vehicleId, state.selectedVehicle?.vehicleRegNo) {
        isSavedFeedback = false
        selectedStopPosition = null
        if (!hasTrackedData) {
            showDetail = false
        }
    }

    LaunchedEffect(showDetail, hasTrackedData) {
        onShowDetailChange(showDetail && hasTrackedData)
    }

    DisposableEffect(Unit) {
        onDispose { onShowDetailChange(false) }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.setTrackingActive(true)
        if (hasLocationPermission(context)) {
            userPosition = readLastKnownBengaluruLocation(context)
        }
        onPauseOrDispose { viewModel.setTrackingActive(false) }
    }

    LaunchedEffect(showNearbyStops, hasTrackedData, userPosition) {
        if (!hasTrackedData && showNearbyStops) {
            val anchor = userPosition ?: LatLng(12.9716, 77.5946)
            AppContainer.get(context).bmtcRepository
                .getNearbyStops(anchor.latitude, anchor.longitude)
                .onSuccess { stops ->
                    nearbyStops = stops
                    if (stops.isEmpty()) {
                        Toast.makeText(context, "No nearby stops found", Toast.LENGTH_SHORT).show()
                    }
                }
                .onFailure {
                    Toast.makeText(context, "Unable to load nearby stops", Toast.LENGTH_SHORT).show()
                }
        } else if (!showNearbyStops) {
            selectedNearbyStopName = null
        }
    }

    BackHandler(enabled = showDetail) {
        showDetail = false
    }

    BackHandler(
        enabled = !showDetail && (
            state.selectedVehicle != null ||
                live != null ||
                state.searchResults.isNotEmpty() ||
                state.errorMessage != null
            )
    ) {
        showDetail = false
        viewModel.resetSearch()
    }

    val nowMillis by produceState(System.currentTimeMillis(), state.lastCheckedAtMillis, state.lastDataChangeAtMillis) {
        while (true) {
            value = System.currentTimeMillis()
            delay(5_000L)
        }
    }

    val baseSnapshot = remember(state, nowMillis, userPosition) {
        buildTrackingSnapshot(
            state = state,
            nowMillis = nowMillis,
            userPosition = userPosition,
            crtsUserStopEtaMinutes = null
        )
    }

    val userStopForCrts = baseSnapshot.userNearestStopIndex.takeIf { it >= 0 }
        ?.let { state.routeStops.getOrNull(it) }
    val userStopStationId = userStopForCrts?.stationId
    val userStopRouteId = userStopForCrts?.routeId
    val trackedPlate = baseSnapshot.plate

    LaunchedEffect(
        hasTrackedData,
        state.isSimulated,
        userStopStationId,
        userStopRouteId,
        trackedPlate,
        state.lastCheckedAtMillis
    ) {
        if (!hasTrackedData || state.isSimulated || userStopStationId == null || userStopRouteId == null) {
            crtsUserStopEtaMinutes = null
            return@LaunchedEffect
        }
        AppContainer.get(context).bmtcRepository
            .getStopBusEtaMinutes(userStopStationId, userStopRouteId, trackedPlate)
            .onSuccess { eta -> crtsUserStopEtaMinutes = eta }
    }

    val trackingSnapshot = remember(state, nowMillis, userPosition, crtsUserStopEtaMinutes) {
        buildTrackingSnapshot(
            state = state,
            nowMillis = nowMillis,
            userPosition = userPosition,
            crtsUserStopEtaMinutes = crtsUserStopEtaMinutes
        )
    }

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    when {
        isErrorState -> {
            VehicleNotFoundContent(
                query = state.searchQuery,
                isSearchFailed = state.searchFailed,
                errorMessage = state.errorMessage.orEmpty(),
                onBack = {
                    showDetail = false
                    viewModel.resetSearch()
                },
                onQueryChange = viewModel::updateSearchQuery,
                onSearch = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    viewModel.searchVehicle()
                },
                onClear = {
                    viewModel.resetSearch()
                    viewModel.updateSearchQuery("")
                },
                onRetry = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    viewModel.searchVehicle()
                },
                modifier = modifier
            )
        }

        isPicker -> {
            VehiclePickerContent(
                query = state.searchQuery,
                results = state.searchResults,
                onBack = {
                    showDetail = false
                    viewModel.resetSearch()
                },
                onOpenSearch = onOpenSearch,
                onOpenSettings = onOpenSettings,
                onSelectVehicle = { vehicle -> viewModel.trackVehicle(vehicle) },
                modifier = modifier
            )
        }

        hasTrackedData && showDetail -> {
            BusDetailContent(
                state = state,
                snapshot = trackingSnapshot,
                showStopsOnMap = showStopsOnMap,
                userPosition = userPosition,
                selectedStopPosition = selectedStopPosition,
                recenterSignal = recenterSignal,
                isSavedFeedback = isSavedFeedback,
                onBack = { showDetail = false },
                onStopClick = { pos -> selectedStopPosition = pos },
                onSaveBus = {
                    state.selectedVehicle?.let { vehicle ->
                        onSaveBus(vehicle)
                        isSavedFeedback = true
                    }
                },
                onRecenter = {
                    selectedStopPosition = null
                    recenterSignal++
                },
                modifier = modifier
            )
        }

        else -> {
            val markers = remember(
                trackingSnapshot.busPosition,
                live?.heading,
                trackingSnapshot.plate,
                trackingSnapshot.routeNo,
                trackingSnapshot.nextStopName,
                live?.vehicleId,
                state.selectedVehicle?.vehicleId,
                state.isSimulated
            ) {
                val pos = trackingSnapshot.busPosition
                if (pos != null && hasTrackedData) {
                    listOf(
                        MapMarkerData(
                            id = (live?.vehicleId ?: state.selectedVehicle?.vehicleId)?.toString() ?: "bus",
                            position = pos,
                            title = trackingSnapshot.plate + if (state.isSimulated) " (Estimated)" else "",
                            snippet = trackingSnapshot.nextStopName,
                            heading = live?.heading ?: 0f,
                            isBus = true,
                            isEstimated = state.isSimulated,
                            isSelected = true
                        )
                    )
                } else {
                    emptyList()
                }
            }

            val visibleStops = when {
                hasTrackedData && showStopsOnMap -> trackingSnapshot.stopPositions
                !hasTrackedData && showNearbyStops -> nearbyStops.mapNotNull { stop ->
                    extractValidLatLng(stop.centerLat, stop.centerLon)
                }
                else -> emptyList()
            }

            val visibleRoute = if (hasTrackedData) state.routeWaypoints else emptyList()
            val visibleTravelled = if (hasTrackedData) trackingSnapshot.travelledGeometry else emptyList()
            val trackingKey = if (hasTrackedData) {
                state.selectedVehicle?.vehicleId ?: live?.vehicleId ?: state.selectedVehicle?.vehicleRegNo?.hashCode()
            } else {
                null
            }

            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(NammaTheme.colors.ink)
            ) {
                BusMapView(
                    modifier = Modifier.fillMaxSize(),
                    busMarkers = markers,
                    stopPositions = visibleStops,
                    routeGeometry = visibleRoute,
                    travelledGeometry = visibleTravelled,
                    focusPosition = state.focusPosition ?: trackingSnapshot.busPosition,
                    userPosition = userPosition,
                    trackingKey = trackingKey,
                    recenterSignal = recenterSignal,
                    isEstimated = state.isSimulated,
                    allowStopFallbackLine = hasTrackedData,
                    showAttribution = true,
                    attributionBottomPadding = navBottomInset + 8.dp,
                    onStopClick = { index, _ ->
                        if (!hasTrackedData && showNearbyStops) {
                            val tapped = nearbyStops.getOrNull(index)?.routeName
                            if (!tapped.isNullOrBlank()) {
                                selectedNearbyStopName = tapped
                            }
                        }
                    }
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 12.dp)
                ) {
                    if (hasTrackedData || isLocating) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircleIconButton(
                                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Back to home",
                                onClick = {
                                    showDetail = false
                                    viewModel.resetSearch()
                                }
                            )
                            PillSearchField(
                                query = "",
                                placeholder = "Bus or route number",
                                onClick = onOpenSearch,
                                onSettingsClick = onOpenSettings,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        PillSearchField(
                            query = "",
                            placeholder = "Bus or route number",
                            onClick = onOpenSearch,
                            onSettingsClick = onOpenSettings,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }

                    if ((hasTrackedData || isLocating) && (state.isSimulated || state.refreshError != null)) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Banner(
                            text = if (state.isRefreshing) {
                                "Reconnecting to BMTC..."
                            } else {
                                "Reconnecting to BMTC · tap to retry"
                            },
                            icon = Icons.Default.Refresh,
                            onClick = { viewModel.retryLive() },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    } else if (!isLocating) {
                        Spacer(modifier = Modifier.height(8.dp))
                        PinnedAndRecentBusChips(
                            activePlate = if (hasTrackedData) trackingSnapshot.plate else null,
                            activeChipLabel = if (hasTrackedData) {
                                buildActiveChipLabel(trackingSnapshot)
                            } else {
                                null
                            },
                            activeIsLive = hasTrackedData && trackingSnapshot.badgeKind == BadgeKind.LIVE_DOT,
                            pinnedVehicles = pinnedVehicles,
                            recentVehicles = state.recentSearches,
                            recentRoutes = recentRoutes,
                            onSelectPlate = { plate ->
                                onSelectPlateTarget(plate)
                                viewModel.updateSearchQuery(plate)
                                viewModel.searchVehicle(plate)
                            },
                            onSelectRoute = onSelectRecentRoute,
                            onAddClick = onOpenSearch
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isLocating) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                CircleIconButton(
                                    icon = Icons.Outlined.Navigation,
                                    contentDescription = "Recenter map",
                                    onClick = {
                                        if (hasTrackedData) {
                                            recenterSignal++
                                        } else if (hasLocationPermission(context)) {
                                            userPosition = readLastKnownBengaluruLocation(context)
                                            recenterSignal++
                                        } else {
                                            locationPermissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        }
                                    }
                                )
                                val layersActive = if (hasTrackedData) showStopsOnMap else showNearbyStops
                                CircleIconButton(
                                    icon = Icons.Outlined.Layers,
                                    contentDescription = if (hasTrackedData) {
                                        if (showStopsOnMap) "Hide stop markers" else "Show stop markers"
                                    } else {
                                        if (showNearbyStops) "Hide nearby stops" else "Show nearby stops"
                                    },
                                    iconTint = if (layersActive) {
                                        NammaTheme.colors.accentText
                                    } else {
                                        NammaTheme.colors.text
                                    },
                                    onClick = {
                                        if (hasTrackedData) {
                                            showStopsOnMap = !showStopsOnMap
                                        } else {
                                            showNearbyStops = !showNearbyStops
                                        }
                                    }
                                )
                            }
                        }
                    }

                    when {
                        isLocating -> {
                            LocatingBusCard(
                                plate = state.selectedVehicle?.vehicleRegNo
                                    ?.takeIf { it.isNotBlank() }
                                    ?: state.searchQuery.ifBlank { "Locating" },
                                statusText = if (state.refreshError != null) {
                                    "Waiting for live GPS · tap banner to retry"
                                } else {
                                    "Waiting for live GPS"
                                }
                            )
                        }

                        hasTrackedData -> {
                            LiveEtaFloatingCard(
                                snapshot = trackingSnapshot,
                                isSimulated = state.isSimulated,
                                lastCheckedAtMillis = state.lastCheckedAtMillis,
                                nowMillis = nowMillis,
                                onClick = { showDetail = true }
                            )
                        }

                        else -> {
                            HomePromptCard(
                                lastSearchedTarget = lastSearchedTarget,
                                pinnedVehicles = pinnedVehicles,
                                recentVehicles = state.recentSearches,
                                recentRoutes = recentRoutes,
                                selectedNearbyStopName = selectedNearbyStopName,
                                onOpenSearch = onOpenSearch,
                                onTrackTarget = onTrackLastSearched
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinnedAndRecentBusChips(
    activePlate: String?,
    activeChipLabel: String?,
    activeIsLive: Boolean,
    pinnedVehicles: List<String>,
    recentVehicles: List<String>,
    recentRoutes: List<RecentRouteItem>,
    onSelectPlate: (String) -> Unit,
    onSelectRoute: (RecentRouteItem) -> Unit,
    onAddClick: () -> Unit
) {
    val activeKey = activePlate?.let(::normalizePlateKey)
    val otherPlates = remember(pinnedVehicles, recentVehicles, activeKey) {
        val seen = HashSet<String>()
        if (activeKey != null) seen.add(activeKey)
        buildList {
            for (plate in pinnedVehicles + recentVehicles) {
                val key = normalizePlateKey(plate)
                if (key.isNotEmpty() && seen.add(key)) {
                    add(plate)
                }
            }
        }.take(4)
    }
    val visibleRoutes = remember(recentRoutes) {
        recentRoutes.distinctBy { it.routeNo.trim().uppercase() }.take(3)
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (activeChipLabel != null && activePlate != null) {
            item(key = "active_$activePlate") {
                NammaChip(
                    label = activeChipLabel,
                    selected = true,
                    showLiveDot = activeIsLive,
                    onClick = { onSelectPlate(activePlate) }
                )
            }
        }

        items(visibleRoutes, key = { "route_${it.routeNo}" }) { route ->
            NammaChip(
                label = route.routeNo,
                selected = false,
                onClick = { onSelectRoute(route) }
            )
        }

        items(otherPlates, key = { "bus_$it" }) { plate ->
            NammaChip(
                label = plate,
                selected = false,
                onClick = { onSelectPlate(plate) }
            )
        }

        item(key = "add_bus") {
            NammaChip(
                label = "+ Add",
                selected = false,
                onClick = onAddClick
            )
        }
    }
}

@Composable
private fun LiveEtaFloatingCard(
    snapshot: TrackingSnapshot,
    isSimulated: Boolean,
    lastCheckedAtMillis: Long?,
    nowMillis: Long,
    onClick: () -> Unit
) {
    FloatingCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RouteOrPlateBadge(
                    text = snapshot.routeNo?.takeIf { it.isNotBlank() } ?: snapshot.plate
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "to ${snapshot.destination}",
                    style = NammaTheme.typography.bodyRegular,
                    color = NammaTheme.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusBadge(kind = snapshot.badgeKind)
        }

        Spacer(modifier = Modifier.height(10.dp))

        val etaText = when {
            snapshot.etaMinutes == null -> "--"
            isSimulated || snapshot.isEtaEstimated -> "~${snapshot.etaMinutes}"
            else -> snapshot.etaMinutes.toString()
        }

        AnimatedContent(
            targetState = etaText,
            transitionSpec = {
                fadeIn(animationSpec = tween(150)) togetherWith fadeOut(animationSpec = tween(150))
            },
            label = "liveEtaDigits"
        ) { animatedEta ->
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = animatedEta,
                    style = NammaTheme.typography.display,
                    color = NammaTheme.colors.text,
                    modifier = Modifier.alignByBaseline()
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "min",
                    style = NammaTheme.typography.title,
                    color = NammaTheme.colors.muted,
                    modifier = Modifier.alignByBaseline()
                )
            }
        }

        val nearestStopTargetText = when {
            snapshot.userNearestStopName != null && !snapshot.userStopPassed -> {
                val distSuffix = snapshot.userStopDistanceMeters?.let { d ->
                    if (d < 1000.0) " · ${d.toInt()} m away"
                    else String.format(java.util.Locale.US, " · %.1f km away", d / 1000.0)
                }.orEmpty()
                "To ${snapshot.userNearestStopName}$distSuffix"
            }
            snapshot.userNearestStopName != null && snapshot.userStopPassed -> {
                "Passed ${snapshot.userNearestStopName} · next ${snapshot.nextStopName}"
            }
            else -> null
        }
        if (nearestStopTargetText != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = nearestStopTargetText,
                style = NammaTheme.typography.caption.copy(fontWeight = FontWeight.Medium),
                color = NammaTheme.colors.accentText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        EtaProgressBar(
            fraction = snapshot.progressFraction,
            dashed = isSimulated
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (isSimulated) {
            Text(
                text = "Simulated along the route from the last ETA",
                style = NammaTheme.typography.caption,
                color = NammaTheme.colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            val checkedLabel = formatCheckedAge(lastCheckedAtMillis, nowMillis)
            val busLocationText = if (snapshot.userNearestStopName != null && !snapshot.userStopPassed) {
                "${snapshot.plate} · near ${snapshot.nextStopName}"
            } else {
                "${snapshot.plate} · ${snapshot.nextStopName}"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = busLocationText,
                    style = NammaTheme.typography.caption,
                    color = NammaTheme.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (checkedLabel != null) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = checkedLabel,
                        style = NammaTheme.typography.caption,
                        color = NammaTheme.colors.muted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun LocatingBusCard(
    plate: String,
    statusText: String
) {
    FloatingCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RouteOrPlateBadge(text = plate)
            Text(
                text = "Locating bus...",
                style = NammaTheme.typography.bodyRegular,
                color = NammaTheme.colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Box(
            modifier = Modifier
                .size(width = 108.dp, height = 52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(NammaTheme.colors.surface2)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(NammaTheme.colors.surface2)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = statusText,
            style = NammaTheme.typography.caption,
            color = NammaTheme.colors.muted
        )
    }
}

@Composable
private fun HomePromptCard(
    lastSearchedTarget: LastSearchedTarget?,
    pinnedVehicles: List<String>,
    recentVehicles: List<String>,
    recentRoutes: List<RecentRouteItem>,
    selectedNearbyStopName: String? = null,
    onOpenSearch: () -> Unit,
    onTrackTarget: (LastSearchedTarget) -> Unit
) {
    val primaryTarget = remember(lastSearchedTarget, pinnedVehicles, recentVehicles, recentRoutes) {
        lastSearchedTarget
            ?: recentRoutes.firstOrNull()?.let { LastSearchedTarget.Route(it.routeNo, it.routeParentId) }
            ?: recentVehicles.firstOrNull()?.let { LastSearchedTarget.Vehicle(it) }
            ?: pinnedVehicles.firstOrNull()?.let { LastSearchedTarget.Vehicle(it) }
    }

    FloatingCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = selectedNearbyStopName ?: "Search a bus or route",
            style = NammaTheme.typography.title,
            color = NammaTheme.colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (selectedNearbyStopName != null) {
                "Nearby BMTC stop · tap Search to view routes from here."
            } else if (primaryTarget != null) {
                "Pick a saved route or bus above, or search by plate, route, or stop."
            } else {
                "Enter a bus plate like KA-57-F-1234 or a route like 266-T."
            },
            style = NammaTheme.typography.caption,
            color = NammaTheme.colors.muted
        )
        Spacer(modifier = Modifier.height(14.dp))
        if (primaryTarget != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrimaryButton(
                    text = "Track ${primaryTarget.label}",
                    onClick = { onTrackTarget(primaryTarget) },
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
                SecondaryButton(
                    text = "Search",
                    onClick = onOpenSearch,
                    compact = true
                )
            }
        } else {
            PrimaryButton(
                text = "Search buses & routes",
                onClick = onOpenSearch,
                compact = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun VehicleNotFoundContent(
    query: String,
    isSearchFailed: Boolean,
    errorMessage: String,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NammaTheme.colors.ink)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircleIconButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Back to home",
                onClick = onBack
            )
            PillSearchField(
                query = query,
                onQueryChange = onQueryChange,
                onClear = onClear,
                onSearch = onSearch,
                leadingIconTint = NammaTheme.colors.accentText,
                modifier = Modifier.weight(1f)
            )
        }

        EmptyState(
            icon = Icons.Default.WarningAmber,
            title = if (isSearchFailed) "Can't search right now" else "Vehicle not found",
            caption = errorMessage.ifBlank { "Check the vehicle number and try again." },
            actionLabel = "Retry",
            actionIcon = Icons.Default.Refresh,
            onAction = onRetry,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 64.dp)
        )
    }
}

@Composable
private fun VehiclePickerContent(
    query: String,
    results: List<VehicleItem>,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectVehicle: (VehicleItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NammaTheme.colors.ink)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircleIconButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Back to home",
                onClick = onBack
            )
            PillSearchField(
                query = query,
                placeholder = "Bus or route number",
                onClick = onOpenSearch,
                onSettingsClick = onOpenSettings,
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = "MATCHING BUSES (${results.size})",
            style = NammaTheme.typography.overline,
            color = NammaTheme.colors.muted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(results, key = { it.vehicleId ?: it.vehicleRegNo.orEmpty() }) { vehicle ->
                val plate = vehicle.vehicleRegNo?.takeIf { it.isNotBlank() }
                    ?: "Bus #${vehicle.vehicleId ?: ""}"
                NammaCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onSelectVehicle(vehicle) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = plate,
                                style = NammaTheme.typography.title,
                                color = NammaTheme.colors.text
                            )
                            Text(
                                text = vehicle.vehicleId?.let { "Vehicle ID $it" } ?: "Tap to track live",
                                style = NammaTheme.typography.caption,
                                color = NammaTheme.colors.muted
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "TRACK",
                                style = NammaTheme.typography.overline,
                                color = NammaTheme.colors.accentText
                            )
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = NammaTheme.colors.accentText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BusDetailContent(
    state: VehicleTrackingUiState,
    snapshot: TrackingSnapshot,
    showStopsOnMap: Boolean,
    userPosition: LatLng?,
    selectedStopPosition: LatLng?,
    recenterSignal: Int,
    isSavedFeedback: Boolean,
    onBack: () -> Unit,
    onStopClick: (LatLng) -> Unit,
    onSaveBus: () -> Unit,
    onRecenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val live = state.liveLocation
    val markers = remember(
        snapshot.busPosition,
        live?.heading,
        snapshot.plate,
        snapshot.nextStopName,
        live?.vehicleId,
        state.selectedVehicle?.vehicleId,
        state.isSimulated
    ) {
        val pos = snapshot.busPosition
        if (pos != null) {
            listOf(
                MapMarkerData(
                    id = (live?.vehicleId ?: state.selectedVehicle?.vehicleId)?.toString() ?: "bus",
                    position = pos,
                    title = snapshot.plate,
                    snippet = snapshot.nextStopName,
                    heading = live?.heading ?: 0f,
                    isBus = true,
                    isEstimated = state.isSimulated,
                    isSelected = true
                )
            )
        } else {
            emptyList()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NammaTheme.colors.ink)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.42f)
        ) {
            BusMapView(
                modifier = Modifier.fillMaxSize(),
                busMarkers = markers,
                stopPositions = if (showStopsOnMap) snapshot.stopPositions else emptyList(),
                routeGeometry = state.routeWaypoints,
                travelledGeometry = snapshot.travelledGeometry,
                focusPosition = selectedStopPosition ?: state.focusPosition ?: snapshot.busPosition,
                userPosition = userPosition,
                selectedStopPosition = selectedStopPosition,
                trackingKey = if (selectedStopPosition == null) {
                    state.selectedVehicle?.vehicleId ?: live?.vehicleId
                } else {
                    null
                },
                recenterSignal = recenterSignal,
                isEstimated = state.isSimulated,
                showAttribution = true,
                attributionBottomPadding = 8.dp
            )

            CircleIconButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Back to live map",
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 16.dp, top = 12.dp)
            )
        }

        NammaSheetSurface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.58f),
            showHandle = true,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RouteOrPlateBadge(
                        text = snapshot.routeNo?.takeIf { it.isNotBlank() } ?: snapshot.plate
                    )
                    if (!snapshot.routeNo.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = snapshot.plate,
                            style = NammaTheme.typography.bodyRegular,
                            color = NammaTheme.colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    StatusBadge(kind = snapshot.badgeKind)
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (snapshot.userNearestStopName != null && !snapshot.userStopPassed) {
                            snapshot.userNearestStopName
                        } else {
                            snapshot.nextStopName
                        },
                        style = NammaTheme.typography.titleL.copy(
                            fontSize = 24.sp,
                            lineHeight = 28.sp
                        ),
                        color = NammaTheme.colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    val etaDisplay = when {
                        snapshot.etaMinutes == null -> "--"
                        state.isSimulated || snapshot.isEtaEstimated -> "~${snapshot.etaMinutes}"
                        else -> snapshot.etaMinutes.toString()
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = etaDisplay,
                            style = NammaTheme.typography.titleL,
                            color = NammaTheme.colors.text,
                            modifier = Modifier.alignByBaseline()
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "min",
                            style = NammaTheme.typography.body,
                            color = NammaTheme.colors.muted,
                            modifier = Modifier.alignByBaseline()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (state.routeStops.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No stop timeline available for this trip.",
                            style = NammaTheme.typography.caption,
                            color = NammaTheme.colors.muted
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        itemsIndexed(state.routeStops) { index, stop ->
                            val timelineState = when {
                                snapshot.targetStopIndex == -1 -> StopTimelineState.UPCOMING
                                index < snapshot.targetStopIndex -> StopTimelineState.PASSED
                                index == snapshot.targetStopIndex -> StopTimelineState.CURRENT
                                else -> StopTimelineState.UPCOMING
                            }
                            val isUserNearest = index == snapshot.userNearestStopIndex
                            val subLabel = when {
                                isUserNearest && !snapshot.userStopPassed -> "Your nearest stop"
                                index == snapshot.targetStopIndex -> "Bus next stop"
                                else -> null
                            }
                            val timeText = formatStopTime(stop) ?: if (isUserNearest && !snapshot.userStopPassed && snapshot.etaMinutes != null) {
                                val prefix = if (snapshot.isEtaEstimated) "~" else ""
                                "$prefix${snapshot.etaMinutes} min"
                            } else null
                            val stopLat = stop.latitude
                            val stopLon = stop.longitude
                            val clickAction: (() -> Unit)? = if (stopLat != null &&
                                stopLon != null &&
                                isInBengaluruBounds(stopLat, stopLon)
                            ) {
                                { onStopClick(LatLng(stopLat, stopLon)) }
                            } else {
                                null
                            }

                            TimelineStop(
                                name = stop.stationName.orEmpty().ifBlank { "Stop ${index + 1}" },
                                state = timelineState,
                                timeText = timeText,
                                subLabel = subLabel,
                                isFirst = index == 0,
                                isLast = index == state.routeStops.lastIndex,
                                onClick = clickAction
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PrimaryButton(
                        text = if (isSavedFeedback) "Saved" else "Save bus",
                        leadingIcon = if (isSavedFeedback) {
                            Icons.Default.Check
                        } else {
                            Icons.Outlined.BookmarkBorder
                        },
                        onClick = onSaveBus,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryButton(
                        text = "Recenter",
                        leadingIcon = Icons.Outlined.Navigation,
                        onClick = onRecenter
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteOrPlateBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = NammaTheme.colors.text
    ) {
        Text(
            text = text,
            style = NammaTheme.typography.caption.copy(
                fontWeight = FontWeight.ExtraBold
            ),
            color = NammaTheme.colors.ink,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun EtaProgressBar(
    fraction: Float,
    dashed: Boolean
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val trackColor = NammaTheme.colors.surface2
    val fillColor = NammaTheme.colors.accent

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = trackColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = radius
        )

        val fillWidth = (size.width * clamped).coerceAtLeast(size.height)
        if (!dashed) {
            drawRoundRect(
                color = fillColor,
                topLeft = Offset.Zero,
                size = Size(fillWidth, size.height),
                cornerRadius = radius
            )
        } else {
            val dashWidth = 10.dp.toPx()
            val gapWidth = 6.dp.toPx()
            var x = 0f
            while (x < fillWidth) {
                val segWidth = (fillWidth - x).coerceAtMost(dashWidth)
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(x, 0f),
                    size = Size(segWidth, size.height),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                x += dashWidth + gapWidth
            }
        }
    }
}

private fun buildTrackingSnapshot(
    state: VehicleTrackingUiState,
    nowMillis: Long,
    userPosition: LatLng?,
    crtsUserStopEtaMinutes: Long?
): TrackingSnapshot {
    val live = state.liveLocation
    val busPos = extractValidLatLng(live?.latitude, live?.longitude)
    val stops = state.routeStops
    val stopPositions = stops.mapNotNull { stop ->
        extractValidLatLng(stop.latitude, stop.longitude)
    }

    val routeNo = live?.routeNo?.takeIf { it.isNotBlank() }
        ?: stops.firstOrNull()?.routeNo?.takeIf { it.isNotBlank() }
    val plate = live?.vehicleNumber?.takeIf { it.isNotBlank() }
        ?: state.selectedVehicle?.vehicleRegNo?.takeIf { it.isNotBlank() }
        ?: state.searchQuery.ifBlank { "BMTC Bus" }

    val targetStopIndex = resolveTargetStopIndex(stops, live, busPos)
    val targetStop = stops.getOrNull(targetStopIndex)

    val nextStopName = live?.nextStop?.takeIf { it.isNotBlank() }
        ?: targetStop?.stationName?.takeIf { it.isNotBlank() }
        ?: "Next stop"

    val destination = stops.firstOrNull()?.destinationStation?.takeIf { it.isNotBlank() }
        ?: stops.lastOrNull()?.stationName?.takeIf { it.isNotBlank() }
        ?: nextStopName

    var isEtaEstimated = state.isSimulated
    val etaFromStatus = targetStop?.etaStatus?.let { raw ->
        val arrivalMillis = EtaParser.parseEtaToArrivalMillis(raw, nowMillis)
        arrivalMillis?.let { ((it - nowMillis) / 60_000L).coerceAtLeast(0L) }
    }
    val nextStopEtaMinutes = when {
        etaFromStatus != null && !state.isSimulated -> etaFromStatus
        busPos != null && targetStop?.latitude != null && targetStop.longitude != null -> {
            isEtaEstimated = true
            val stopPos = LatLng(targetStop.latitude, targetStop.longitude)
            val estMillis = EtaParser.estimateDurationBetweenStopsMillis(busPos, stopPos)
            (estMillis / 60_000L).coerceAtLeast(1L)
        }
        etaFromStatus != null -> etaFromStatus
        else -> null
    }

    val (userNearestStopIndex, userStopDistMeters, userStopPassed) = resolveUserNearestStop(
        stops = stops,
        userPos = userPosition,
        targetStopIndex = targetStopIndex
    )
    val userNearestStop = stops.getOrNull(userNearestStopIndex)
    val userNearestStopName = userNearestStop?.stationName?.takeIf { it.isNotBlank() }

    val etaMinutes = when {
        userNearestStop != null && !userStopPassed -> {
            when {
                crtsUserStopEtaMinutes != null && crtsUserStopEtaMinutes >= 0L && !state.isSimulated -> {
                    isEtaEstimated = false
                    crtsUserStopEtaMinutes
                }
                userNearestStopIndex == targetStopIndex -> nextStopEtaMinutes
                else -> {
                    isEtaEstimated = true
                    estimateMinutesToUserStop(
                        busPos = busPos,
                        stops = stops,
                        targetStopIndex = targetStopIndex,
                        userStopIndex = userNearestStopIndex,
                        firstHopMinutes = nextStopEtaMinutes
                    ) ?: nextStopEtaMinutes
                }
            }
        }
        else -> nextStopEtaMinutes
    }

    val progressFraction = if (stops.size > 1 && targetStopIndex >= 0) {
        (targetStopIndex.toFloat() / (stops.size - 1).toFloat()).coerceIn(0.08f, 1f)
    } else {
        0.5f
    }

    val travelledGeometry = computeTravelledGeometry(
        routeWaypoints = state.routeWaypoints,
        stopPositions = stopPositions,
        busPos = busPos,
        targetStopIndex = targetStopIndex
    )

    val isStale = !state.isSimulated && live != null && (
        live.lastReceivedDateTimeFlag == 1 ||
            (state.lastDataChangeAtMillis != null && nowMillis - state.lastDataChangeAtMillis >= 90_000L)
        )

    val badgeKind = when {
        state.isSimulated -> BadgeKind.ESTIMATED
        isStale -> BadgeKind.STALE
        else -> BadgeKind.LIVE_DOT
    }

    return TrackingSnapshot(
        busPosition = busPos,
        routeNo = routeNo,
        plate = plate,
        destination = destination,
        nextStopName = nextStopName,
        targetStopIndex = targetStopIndex,
        etaMinutes = etaMinutes,
        isEtaEstimated = isEtaEstimated,
        userNearestStopIndex = userNearestStopIndex,
        userNearestStopName = userNearestStopName,
        userStopDistanceMeters = userStopDistMeters,
        userStopPassed = userStopPassed,
        progressFraction = progressFraction,
        stopPositions = stopPositions,
        travelledGeometry = travelledGeometry,
        badgeKind = badgeKind
    )
}

private data class NearestStopMatch(
    val index: Int,
    val distanceMeters: Double?,
    val passed: Boolean
)

private fun resolveUserNearestStop(
    stops: List<RouteStopItem>,
    userPos: LatLng?,
    targetStopIndex: Int
): NearestStopMatch {
    if (userPos == null || stops.isEmpty()) return NearestStopMatch(-1, null, false)
    val startIdx = targetStopIndex.coerceAtLeast(0)

    var bestUpcomingIdx = -1
    var bestUpcomingDist = Double.MAX_VALUE
    for (i in startIdx until stops.size) {
        val pos = extractValidLatLng(stops[i].latitude, stops[i].longitude) ?: continue
        val d = EtaParser.distanceMeters(userPos, pos)
        if (d < bestUpcomingDist) {
            bestUpcomingDist = d
            bestUpcomingIdx = i
        }
    }

    var bestPassedIdx = -1
    var bestPassedDist = Double.MAX_VALUE
    for (i in 0 until startIdx.coerceAtMost(stops.size)) {
        val pos = extractValidLatLng(stops[i].latitude, stops[i].longitude) ?: continue
        val d = EtaParser.distanceMeters(userPos, pos)
        if (d < bestPassedDist) {
            bestPassedDist = d
            bestPassedIdx = i
        }
    }

    return when {
        bestUpcomingIdx != -1 && bestUpcomingDist <= 10_000.0 &&
            (bestPassedIdx == -1 || bestUpcomingDist <= bestPassedDist * 1.5) -> {
            NearestStopMatch(bestUpcomingIdx, bestUpcomingDist, passed = false)
        }
        bestPassedIdx != -1 && bestPassedDist <= 10_000.0 -> {
            NearestStopMatch(bestPassedIdx, bestPassedDist, passed = true)
        }
        bestUpcomingIdx != -1 && bestUpcomingDist <= 15_000.0 -> {
            NearestStopMatch(bestUpcomingIdx, bestUpcomingDist, passed = false)
        }
        else -> NearestStopMatch(-1, null, false)
    }
}

private fun estimateMinutesToUserStop(
    busPos: LatLng?,
    stops: List<RouteStopItem>,
    targetStopIndex: Int,
    userStopIndex: Int,
    firstHopMinutes: Long?
): Long? {
    if (userStopIndex < 0 || userStopIndex >= stops.size) return null
    val startIdx = targetStopIndex.coerceAtLeast(0)
    if (userStopIndex < startIdx) return null

    var totalMeters = 0.0
    var prevPos = busPos
    if (prevPos == null) {
        prevPos = extractValidLatLng(stops[startIdx].latitude, stops[startIdx].longitude)
    }

    var totalSeconds = 0.0
    if (firstHopMinutes != null && startIdx < userStopIndex) {
        totalSeconds += firstHopMinutes * 60.0
        prevPos = extractValidLatLng(stops[startIdx].latitude, stops[startIdx].longitude)
        for (i in (startIdx + 1)..userStopIndex) {
            val cur = extractValidLatLng(stops[i].latitude, stops[i].longitude) ?: continue
            if (prevPos != null) {
                totalMeters += EtaParser.distanceMeters(prevPos, cur)
            }
            prevPos = cur
        }
        totalSeconds += (totalMeters / 5.0) + ((userStopIndex - startIdx) * 20.0)
    } else {
        for (i in startIdx..userStopIndex) {
            val cur = extractValidLatLng(stops[i].latitude, stops[i].longitude) ?: continue
            if (prevPos != null) {
                totalMeters += EtaParser.distanceMeters(prevPos, cur)
            }
            prevPos = cur
        }
        totalSeconds += (totalMeters / 5.0) + ((userStopIndex - startIdx).coerceAtLeast(0) * 20.0)
    }
    return ((totalSeconds + 30.0) / 60.0).toLong().coerceAtLeast(1L)
}

private fun resolveTargetStopIndex(
    stops: List<RouteStopItem>,
    live: LiveLocationItem?,
    busPos: LatLng?
): Int {
    if (stops.isEmpty()) return -1

    val liveNext = live?.nextStop?.trim()
    if (!liveNext.isNullOrEmpty()) {
        val exactMatch = stops.indexOfFirst {
            it.stationName?.trim()?.equals(liveNext, ignoreCase = true) == true
        }
        if (exactMatch != -1) return exactMatch
    }

    if (busPos != null) {
        var closestIndex = -1
        var minDistSq = Double.MAX_VALUE
        stops.forEachIndexed { index, stop ->
            val lat = stop.latitude
            val lon = stop.longitude
            if (lat != null && lon != null && isInBengaluruBounds(lat, lon)) {
                val dLat = lat - busPos.latitude
                val dLon = lon - busPos.longitude
                val distSq = dLat * dLat + dLon * dLon
                if (distSq < minDistSq) {
                    minDistSq = distSq
                    closestIndex = index
                }
            }
        }
        if (closestIndex != -1) {
            val stop = stops[closestIndex]
            val passedAlready = !stop.actualArrivalTime.isNullOrBlank() &&
                !stop.actualArrivalTime.equals("N/A", ignoreCase = true)
            return if (passedAlready && closestIndex + 1 < stops.size) {
                closestIndex + 1
            } else {
                closestIndex
            }
        }
    }

    val firstUpcoming = stops.indexOfFirst {
        it.actualArrivalTime.isNullOrBlank() || it.actualArrivalTime.equals("N/A", ignoreCase = true)
    }
    return if (firstUpcoming != -1) firstUpcoming else stops.lastIndex
}

private fun computeTravelledGeometry(
    routeWaypoints: List<LatLng>,
    stopPositions: List<LatLng>,
    busPos: LatLng?,
    targetStopIndex: Int
): List<LatLng> {
    if (routeWaypoints.size >= 2 && busPos != null) {
        var closestIdx = -1
        var minDistMeters = Double.MAX_VALUE
        for (i in routeWaypoints.indices) {
            val d = EtaParser.distanceMeters(busPos, routeWaypoints[i])
            if (d < minDistMeters) {
                minDistMeters = d
                closestIdx = i
            }
        }
        if (closestIdx >= 1 && minDistMeters <= 1_500.0) {
            val slice = routeWaypoints.subList(0, closestIdx + 1)
            if (!RouteGeometrySanitizer.hasDiscontinuity(slice)) {
                return slice
            }
        }
    }
    if (stopPositions.size >= 2 && targetStopIndex >= 1) {
        return stopPositions.subList(0, targetStopIndex.coerceAtMost(stopPositions.size))
    }
    return emptyList()
}

private fun buildActiveChipLabel(snapshot: TrackingSnapshot): String {
    val head = snapshot.routeNo?.takeIf { it.isNotBlank() } ?: snapshot.plate
    val eta = snapshot.etaMinutes ?: return head
    val prefix = if (snapshot.isEtaEstimated) "~" else ""
    return "$head · $prefix$eta min"
}

private fun formatCheckedAge(lastCheckedAtMillis: Long?, nowMillis: Long): String? {
    if (lastCheckedAtMillis == null) return null
    val ageMs = (nowMillis - lastCheckedAtMillis).coerceAtLeast(0L)
    return when {
        ageMs < 5_000L -> "Checked just now"
        ageMs < 60_000L -> "Checked ${(ageMs / 1_000L)}s ago"
        else -> "Checked ${(ageMs / 60_000L)}m ago"
    }
}

private fun formatStopTime(stop: RouteStopItem): String? {
    val actual = stop.actualArrivalTime?.trim()?.takeIf {
        it.isNotEmpty() && !it.equals("N/A", ignoreCase = true)
    }
    if (actual != null) return trimSecondsIfClock(actual)
    val eta = stop.etaStatus?.trim()?.takeIf {
        it.isNotEmpty() && !it.equals("N/A", ignoreCase = true)
    }
    return eta?.let(::trimSecondsIfClock)
}

private fun trimSecondsIfClock(value: String): String {
    val parts = value.substringAfter(' ').split(':')
    return if (parts.size == 3 && parts[0].length == 2 && parts[1].length == 2) {
        "${parts[0]}:${parts[1]}"
    } else {
        value
    }
}

private fun extractValidLatLng(lat: Double?, lon: Double?): LatLng? {
    if (lat == null || lon == null) return null
    return if (isInBengaluruBounds(lat, lon)) LatLng(lat, lon) else null
}

private fun isInBengaluruBounds(lat: Double, lon: Double): Boolean =
    lat in 11.0..15.5 && lon in 75.0..80.0

private fun normalizePlateKey(plate: String): String =
    plate.trim().replace("-", "").replace(" ", "").uppercase()

private fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

@SuppressLint("MissingPermission")
private fun readLastKnownBengaluruLocation(context: Context): LatLng? {
    if (!hasLocationPermission(context)) return null
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
    val best = providers.mapNotNull { provider ->
        runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
    }.maxByOrNull { it.time } ?: return null
    return extractValidLatLng(best.latitude, best.longitude)
}
