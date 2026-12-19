package vasuki.nammabmtc.ui.route

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.delay
import vasuki.nammabmtc.data.model.ActiveBusItem
import vasuki.nammabmtc.data.model.RouteSearchItem
import vasuki.nammabmtc.data.model.RouteStopDetail
import vasuki.nammabmtc.ui.components.BadgeKind
import vasuki.nammabmtc.ui.components.Banner
import vasuki.nammabmtc.ui.components.CircleIconButton
import vasuki.nammabmtc.ui.components.EmptyState
import vasuki.nammabmtc.ui.components.FloatingCard
import vasuki.nammabmtc.ui.components.NammaCard
import vasuki.nammabmtc.ui.components.NammaChip
import vasuki.nammabmtc.ui.components.PrimaryButton
import vasuki.nammabmtc.ui.components.SecondaryButton
import vasuki.nammabmtc.ui.components.SegmentedControl
import vasuki.nammabmtc.ui.components.StatusBadge
import vasuki.nammabmtc.ui.components.StopTimelineState
import vasuki.nammabmtc.ui.components.TimelineStop
import vasuki.nammabmtc.ui.map.BusMapView
import vasuki.nammabmtc.ui.map.MapMarkerData
import vasuki.nammabmtc.ui.theme.NammaTheme

private enum class RouteViewMode(val label: String) {
    MAP("Map"),
    LIST("List")
}

@Composable
fun RouteTrackingScreen(
    viewModel: RouteTrackingViewModel,
    onBack: () -> Unit,
    onTrackVehicle: (String) -> Unit,
    onListModeChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    var viewMode by remember { mutableStateOf(RouteViewMode.MAP) }
    var recenterSignal by remember { mutableIntStateOf(0) }
    var hasPausedOnce by remember { mutableStateOf(false) }

    val isListMode = state.routeDetails != null && viewMode == RouteViewMode.LIST

    LaunchedEffect(isListMode) {
        onListModeChange(isListMode)
    }

    LaunchedEffect(state.routeDetails == null) {
        if (state.routeDetails == null && !state.isLoading) {
            viewMode = RouteViewMode.MAP
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onListModeChange(false)
        }
    }

    val currentState by rememberUpdatedState(state)

    LifecycleResumeEffect(Unit) {
        if (hasPausedOnce &&
            currentState.routeDetails != null &&
            !currentState.isLoading &&
            !currentState.isRefreshing
        ) {
            viewModel.refreshRoute()
        }
        onPauseOrDispose {
            hasPausedOnce = true
        }
    }

    val handleBack = {
        when {
            state.routeDetails != null && viewMode == RouteViewMode.LIST -> {
                viewMode = RouteViewMode.MAP
            }
            state.routeDetails != null && state.matchedRoutes.size > 1 -> {
                viewModel.resetSearch()
            }
            else -> {
                onBack()
            }
        }
    }

    BackHandler(enabled = true) {
        handleBack()
    }

    val routeTitle = state.selectedRoute?.routeNo?.takeIf { it.isNotBlank() }
        ?: state.searchQuery.takeIf { it.isNotBlank() }
        ?: "Route"

    when {
        state.isLoading && state.routeDetails == null -> {
            RouteLoadingState(
                routeTitle = routeTitle,
                onBack = handleBack,
                modifier = modifier
            )
        }

        state.routeDetails == null && state.errorMessage != null -> {
            RouteErrorState(
                routeTitle = routeTitle,
                errorMessage = state.errorMessage.orEmpty(),
                onBack = handleBack,
                onRetry = {
                    val selected = state.selectedRoute
                    if (selected != null) {
                        viewModel.selectRoute(selected)
                    } else {
                        viewModel.searchRoute()
                    }
                },
                modifier = modifier
            )
        }

        state.routeDetails == null && state.matchedRoutes.size > 1 && state.selectedRoute == null -> {
            RouteDisambiguationList(
                query = state.searchQuery,
                routes = state.matchedRoutes,
                onBack = handleBack,
                onSelectRoute = viewModel::selectRoute,
                modifier = modifier
            )
        }

        state.routeDetails == null -> {
            RouteErrorState(
                routeTitle = routeTitle,
                errorMessage = "Select a route to view live buses and stops.",
                actionLabel = "Back",
                onBack = handleBack,
                onRetry = handleBack,
                modifier = modifier
            )
        }

        viewMode == RouteViewMode.MAP -> {
            RouteMapContent(
                state = state,
                routeTitle = routeTitle,
                recenterSignal = recenterSignal,
                onBack = handleBack,
                onViewModeChange = { viewMode = it },
                onSwapDirection = {
                    viewModel.setDirection(if (state.selectedDirection == 0) 1 else 0)
                },
                onRefresh = viewModel::refreshRoute,
                onRecenter = { recenterSignal++ },
                onSelectBus = viewModel::selectBus,
                onTrackVehicle = onTrackVehicle,
                modifier = modifier
            )
        }

        else -> {
            RouteListContent(
                state = state,
                routeTitle = routeTitle,
                onBack = handleBack,
                onViewModeChange = { viewMode = it },
                onSwapDirection = {
                    viewModel.setDirection(if (state.selectedDirection == 0) 1 else 0)
                },
                onRefresh = viewModel::refreshRoute,
                onTrackVehicle = onTrackVehicle,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun RouteMapContent(
    state: RouteTrackingUiState,
    routeTitle: String,
    recenterSignal: Int,
    onBack: () -> Unit,
    onViewModeChange: (RouteViewMode) -> Unit,
    onSwapDirection: () -> Unit,
    onRefresh: () -> Unit,
    onRecenter: () -> Unit,
    onSelectBus: (ActiveBusItem) -> Unit,
    onTrackVehicle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val originName = state.stops.firstOrNull()?.stationName ?: "Origin"
    val destName = state.stops.lastOrNull()?.stationName ?: "Destination"
    val displayedSelectedBus = state.selectedBus ?: state.activeBuses.firstOrNull()
    val selectedMarkerId = state.selectedBus?.let(::busMarkerId)
    val canSwapDirection = state.routeDetails?.let {
        if (state.selectedDirection == 0) !it.down?.stops.isNullOrEmpty() else !it.up?.stops.isNullOrEmpty()
    } ?: false

    val busMarkers = remember(state.activeBuses, selectedMarkerId, state.isOfflineSnapshot) {
        state.activeBuses.mapNotNull { bus ->
            val lat = bus.centerLat
            val lon = bus.centerLong
            if (lat != null && lon != null && isValidBengaluruCoord(lat, lon)) {
                val id = busMarkerId(bus)
                MapMarkerData(
                    id = id,
                    position = LatLng(lat, lon),
                    title = bus.vehicleNumber ?: "BMTC Bus",
                    snippet = bus.eta?.takeIf { it.isNotBlank() },
                    heading = bus.heading ?: 0f,
                    isBus = true,
                    isEstimated = state.isOfflineSnapshot,
                    isSelected = id == selectedMarkerId,
                    showHeading = true
                )
            } else {
                null
            }
        }
    }

    val stopPositions = remember(state.stops) {
        state.stops.mapNotNull { stop ->
            val lat = stop.centerLat
            val lon = stop.centerLong
            if (lat != null && lon != null && isValidBengaluruCoord(lat, lon)) {
                LatLng(lat, lon)
            } else {
                null
            }
        }
    }

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NammaTheme.colors.ink)
    ) {
        BusMapView(
            modifier = Modifier.fillMaxSize(),
            busMarkers = busMarkers,
            stopPositions = stopPositions,
            routeGeometry = state.routeWaypoints,
            focusPosition = state.focusPosition,
            selectedBusId = selectedMarkerId,
            recenterSignal = recenterSignal,
            isEstimated = state.isOfflineSnapshot,
            attributionBottomPadding = navBottomInset + 8.dp,
            onMarkerClick = { marker ->
                state.activeBuses
                    .firstOrNull { busMarkerId(it) == marker.id }
                    ?.let(onSelectBus)
            }
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NammaCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircleIconButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Back",
                        onClick = onBack
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = routeTitle,
                                style = NammaTheme.typography.title,
                                color = NammaTheme.colors.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (state.isOfflineSnapshot) {
                                StatusBadge(kind = BadgeKind.OFFLINE)
                            }
                        }
                        Text(
                            text = "$originName \u2192 $destName",
                            style = NammaTheme.typography.caption,
                            color = NammaTheme.colors.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    RefreshCircleButton(
                        isRefreshing = state.isRefreshing,
                        onClick = onRefresh
                    )

                    CircleIconButton(
                        icon = Icons.Default.SwapVert,
                        contentDescription = "Swap direction",
                        onClick = onSwapDirection,
                        enabled = canSwapDirection
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                SegmentedControl(
                    options = RouteViewMode.entries,
                    selectedOption = RouteViewMode.MAP,
                    onOptionSelected = onViewModeChange,
                    optionLabel = { it.label }
                )
            }

            if (state.isOfflineSnapshot) {
                Banner(
                    text = "Saved snapshot \u00B7 live API offline",
                    icon = Icons.Outlined.WarningAmber,
                    onClick = onRefresh
                )
            } else if (!state.refreshError.isNullOrBlank()) {
                Banner(
                    text = state.refreshError,
                    icon = Icons.Default.Refresh,
                    onClick = onRefresh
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
            Box(modifier = Modifier.fillMaxWidth()) {
                CircleIconButton(
                    icon = Icons.Default.MyLocation,
                    contentDescription = "Recenter map",
                    onClick = onRecenter,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }

            FloatingCard(modifier = Modifier.fillMaxWidth()) {
                val busCountLabel = when (state.activeBuses.size) {
                    0 -> "No active buses"
                    1 -> "1 bus running"
                    else -> "${state.activeBuses.size} buses running"
                }
                val freshnessText = rememberFreshnessLabel(
                    isOfflineSnapshot = state.isOfflineSnapshot,
                    lastCheckedAtMillis = state.lastCheckedAtMillis,
                    snapshotCapturedAtMillis = state.snapshotCapturedAtMillis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = busCountLabel,
                        style = NammaTheme.typography.title,
                        color = NammaTheme.colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!freshnessText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = freshnessText,
                            style = NammaTheme.typography.caption,
                            color = NammaTheme.colors.muted,
                            maxLines = 1
                        )
                    }
                }

                if (state.activeBuses.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = state.activeBuses,
                            key = { busMarkerId(it) }
                        ) { bus ->
                            val plate = bus.vehicleNumber?.takeIf { it.isNotBlank() } ?: "BMTC Bus"
                            val eta = bus.eta?.takeIf { it.isNotBlank() }
                            val label = if (eta != null) "$plate \u00B7 $eta" else plate
                            val isSelected = displayedSelectedBus != null &&
                                busMarkerId(displayedSelectedBus) == busMarkerId(bus)

                            NammaChip(
                                label = label,
                                selected = isSelected,
                                showLiveDot = !state.isOfflineSnapshot,
                                onClick = { onSelectBus(bus) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val trackPlate = displayedSelectedBus?.vehicleNumber?.takeIf { it.isNotBlank() }
                if (trackPlate != null) {
                    PrimaryButton(
                        text = "Track $trackPlate",
                        onClick = { onTrackVehicle(trackPlate) },
                        compact = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    SecondaryButton(
                        text = if (state.isRefreshing) "Refreshing..." else "Refresh buses",
                        onClick = onRefresh,
                        enabled = !state.isRefreshing,
                        compact = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteListContent(
    state: RouteTrackingUiState,
    routeTitle: String,
    onBack: () -> Unit,
    onViewModeChange: (RouteViewMode) -> Unit,
    onSwapDirection: () -> Unit,
    onRefresh: () -> Unit,
    onTrackVehicle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val originName = state.stops.firstOrNull()?.stationName ?: "Origin"
    val destName = state.stops.lastOrNull()?.stationName ?: "Destination"
    val canSwapDirection = state.routeDetails?.let {
        if (state.selectedDirection == 0) !it.down?.stops.isNullOrEmpty() else !it.up?.stops.isNullOrEmpty()
    } ?: false

    val stopBusesMap = remember(state.stops, state.activeBuses) {
        mapActiveBusesToStops(state.stops, state.activeBuses)
    }
    val firstBusStopIndex = remember(stopBusesMap) {
        stopBusesMap.keys.minOrNull()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NammaTheme.colors.ink)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircleIconButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Back to map",
                    onClick = onBack
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = routeTitle,
                            style = NammaTheme.typography.title,
                            color = NammaTheme.colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.isOfflineSnapshot) {
                            StatusBadge(kind = BadgeKind.OFFLINE)
                        } else {
                            StatusBadge(kind = BadgeKind.LIVE_DOT)
                        }
                    }
                    Text(
                        text = "$originName \u2192 $destName",
                        style = NammaTheme.typography.caption,
                        color = NammaTheme.colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                RefreshCircleButton(
                    isRefreshing = state.isRefreshing,
                    onClick = onRefresh
                )

                CircleIconButton(
                    icon = Icons.Default.SwapVert,
                    contentDescription = "Swap direction",
                    onClick = onSwapDirection,
                    enabled = canSwapDirection
                )
            }

            if (state.isOfflineSnapshot) {
                Banner(
                    text = "Saved snapshot \u00B7 live API offline",
                    icon = Icons.Outlined.WarningAmber,
                    onClick = onRefresh
                )
            } else if (!state.refreshError.isNullOrBlank()) {
                Banner(
                    text = state.refreshError,
                    icon = Icons.Default.Refresh,
                    onClick = onRefresh
                )
            }

            SegmentedControl(
                options = RouteViewMode.entries,
                selectedOption = RouteViewMode.LIST,
                onOptionSelected = onViewModeChange,
                optionLabel = { it.label }
            )
        }

        if (state.stops.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                EmptyState(
                    icon = Icons.Outlined.AltRoute,
                    title = "No route stops available",
                    caption = "Try swapping direction or refreshing route details.",
                    actionLabel = "Refresh",
                    onAction = onRefresh
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 96.dp
                )
            ) {
                item(key = "active_buses_header") {
                    Text(
                        text = "ACTIVE BUSES (${state.activeBuses.size})",
                        style = NammaTheme.typography.overline,
                        color = NammaTheme.colors.muted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (state.activeBuses.isEmpty()) {
                        Text(
                            text = "No active buses currently reporting",
                            style = NammaTheme.typography.caption,
                            color = NammaTheme.colors.muted,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = state.activeBuses,
                                key = { busMarkerId(it) }
                            ) { bus ->
                                val plate = bus.vehicleNumber?.takeIf { it.isNotBlank() } ?: "BMTC Bus"
                                val isSelected = state.selectedBus?.let {
                                    busMarkerId(it) == busMarkerId(bus)
                                } == true
                                NammaChip(
                                    label = plate,
                                    selected = isSelected,
                                    showLiveDot = !state.isOfflineSnapshot,
                                    onClick = {
                                        bus.vehicleNumber?.takeIf { it.isNotBlank() }?.let(onTrackVehicle)
                                    }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                item(key = "route_stops_header") {
                    Text(
                        text = "ROUTE STOPS (${state.stops.size})",
                        style = NammaTheme.typography.overline,
                        color = NammaTheme.colors.muted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                itemsIndexed(
                    items = state.stops,
                    key = { index, stop -> "${stop.stationId ?: index}_$index" }
                ) { index, stop ->
                    val busesAtStop = stopBusesMap[index].orEmpty()
                    val hasBus = busesAtStop.isNotEmpty()
                    val timelineState = when {
                        hasBus -> StopTimelineState.CURRENT
                        firstBusStopIndex != null && index < firstBusStopIndex -> StopTimelineState.PASSED
                        else -> StopTimelineState.UPCOMING
                    }
                    val firstBus = busesAtStop.firstOrNull()
                    val etaText = firstBus?.eta?.takeIf { it.isNotBlank() }
                    val trackPlate = firstBus?.vehicleNumber?.takeIf { it.isNotBlank() }

                    TimelineStop(
                        name = stop.stationName?.takeIf { it.isNotBlank() } ?: "Stop ${index + 1}",
                        state = timelineState,
                        timeText = etaText,
                        subLabel = if (hasBus) "bus here" else null,
                        isFirst = index == 0,
                        isLast = index == state.stops.lastIndex,
                        onClick = if (trackPlate != null) {
                            { onTrackVehicle(trackPlate) }
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteLoadingState(
    routeTitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NammaTheme.colors.ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircleIconButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Back",
                onClick = onBack
            )
            Text(
                text = routeTitle,
                style = NammaTheme.typography.title,
                color = NammaTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        NammaCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = NammaTheme.colors.accent,
                    strokeWidth = 2.5.dp
                )
                Text(
                    text = "Loading route stops and live buses...",
                    style = NammaTheme.typography.body,
                    color = NammaTheme.colors.text
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(NammaTheme.colors.surface2)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(NammaTheme.colors.surface2)
            )
        }

        repeat(4) {
            NammaCard(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(NammaTheme.colors.surface2)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.4f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(NammaTheme.colors.surface2)
                )
            }
        }
    }
}

@Composable
private fun RouteErrorState(
    routeTitle: String,
    errorMessage: String,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    actionLabel: String = "Retry"
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NammaTheme.colors.ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircleIconButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Back",
                onClick = onBack
            )
            Text(
                text = routeTitle,
                style = NammaTheme.typography.title,
                color = NammaTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            EmptyState(
                icon = Icons.Outlined.AltRoute,
                title = if (errorMessage.contains("not found", ignoreCase = true)) {
                    "Route not found"
                } else {
                    "Unable to load route"
                },
                caption = errorMessage,
                actionLabel = actionLabel,
                onAction = onRetry
            )
        }
    }
}

@Composable
private fun RouteDisambiguationList(
    query: String,
    routes: List<RouteSearchItem>,
    onBack: () -> Unit,
    onSelectRoute: (RouteSearchItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NammaTheme.colors.ink)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircleIconButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Back",
                onClick = onBack
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Select route",
                    style = NammaTheme.typography.title,
                    color = NammaTheme.colors.text
                )
                if (query.isNotBlank()) {
                    Text(
                        text = "${routes.size} matches for \"$query\"",
                        style = NammaTheme.typography.caption,
                        color = NammaTheme.colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(
                items = routes,
                key = { index, route -> "${index}_${route.routeParentId ?: ""}_${route.routeNo.orEmpty()}" }
            ) { _, route ->
                NammaCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onSelectRoute(route) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = route.routeNo.orEmpty(),
                            style = NammaTheme.typography.title,
                            color = NammaTheme.colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = NammaTheme.colors.muted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RefreshCircleButton(
    isRefreshing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isRefreshing) {
        Surface(
            modifier = modifier.size(44.dp),
            shape = CircleShape,
            color = NammaTheme.colors.surface,
            border = BorderStroke(1.dp, NammaTheme.colors.border)
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = NammaTheme.colors.accentText,
                    strokeWidth = 2.dp
                )
            }
        }
    } else {
        CircleIconButton(
            icon = Icons.Default.Refresh,
            contentDescription = "Refresh route",
            onClick = onClick,
            modifier = modifier
        )
    }
}

@Composable
private fun rememberFreshnessLabel(
    isOfflineSnapshot: Boolean,
    lastCheckedAtMillis: Long?,
    snapshotCapturedAtMillis: Long?
): String? {
    val referenceMillis = if (isOfflineSnapshot) snapshotCapturedAtMillis else lastCheckedAtMillis
    if (referenceMillis == null && !isOfflineSnapshot) return null

    val now by produceState(System.currentTimeMillis(), referenceMillis) {
        while (true) {
            value = System.currentTimeMillis()
            delay(5_000L)
        }
    }

    if (referenceMillis == null) {
        return "Offline snapshot"
    }

    val ageMillis = (now - referenceMillis).coerceAtLeast(0L)
    val prefix = if (isOfflineSnapshot) "Saved" else "Updated"
    return when {
        ageMillis < 10_000L -> "$prefix just now"
        ageMillis < 60_000L -> "$prefix ${ageMillis / 1_000}s ago"
        ageMillis < 3_600_000L -> "$prefix ${ageMillis / 60_000}m ago"
        else -> "$prefix ${ageMillis / 3_600_000}h ago"
    }
}

private fun busMarkerId(bus: ActiveBusItem): String =
    bus.vehicleId?.toString() ?: bus.vehicleNumber.orEmpty()

private fun isValidBengaluruCoord(lat: Double, lon: Double): Boolean =
    lat in 11.0..15.5 && lon in 75.0..80.0

private fun mapActiveBusesToStops(
    stops: List<RouteStopDetail>,
    activeBuses: List<ActiveBusItem>
): Map<Int, List<ActiveBusItem>> {
    if (stops.isEmpty() || activeBuses.isEmpty()) return emptyMap()

    val validStops = stops.mapIndexedNotNull { index, stop ->
        val lat = stop.centerLat
        val lon = stop.centerLong
        if (lat != null && lon != null && isValidBengaluruCoord(lat, lon)) {
            Triple(index, lat, lon)
        } else {
            null
        }
    }
    if (validStops.isEmpty()) return emptyMap()

    val result = mutableMapOf<Int, MutableList<ActiveBusItem>>()
    for (bus in activeBuses) {
        val bLat = bus.centerLat
        val bLon = bus.centerLong
        if (bLat != null && bLon != null && isValidBengaluruCoord(bLat, bLon)) {
            var closestStopIndex = -1
            var minDistanceSq = Double.MAX_VALUE
            for ((index, sLat, sLon) in validStops) {
                val dLat = bLat - sLat
                val dLon = bLon - sLon
                val dSq = dLat * dLat + dLon * dLon
                if (dSq < minDistanceSq) {
                    minDistanceSq = dSq
                    closestStopIndex = index
                }
            }
            if (closestStopIndex != -1) {
                result.getOrPut(closestStopIndex) { mutableListOf() }.add(bus)
            }
        }
    }
    return result
}
