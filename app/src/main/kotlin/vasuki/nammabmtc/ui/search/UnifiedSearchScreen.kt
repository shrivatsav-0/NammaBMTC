package vasuki.nammabmtc.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import vasuki.nammabmtc.data.api.apiMessageOr
import vasuki.nammabmtc.data.cache.VehicleFleetCache
import vasuki.nammabmtc.data.model.RouteSearchItem
import vasuki.nammabmtc.data.model.StopSearchItem
import vasuki.nammabmtc.data.model.VehicleItem
import vasuki.nammabmtc.data.repository.BmtcRepository
import vasuki.nammabmtc.data.repository.RecentRouteItem
import vasuki.nammabmtc.ui.components.Banner
import vasuki.nammabmtc.ui.components.EmptyState
import vasuki.nammabmtc.ui.components.NammaCard
import vasuki.nammabmtc.ui.components.NammaChip
import vasuki.nammabmtc.ui.components.PillSearchField
import vasuki.nammabmtc.ui.route.RouteTrackingViewModel
import vasuki.nammabmtc.ui.theme.NammaTheme
import vasuki.nammabmtc.ui.tracking.VehicleTrackingViewModel

private enum class SearchFilter(val label: String) {
    ALL("All"),
    BUSES("Buses"),
    ROUTES("Routes"),
    STOPS("Stops")
}

private sealed interface RecentEntry {
    data class Vehicle(val regNo: String, val isPinned: Boolean) : RecentEntry
    data class Route(val item: RecentRouteItem) : RecentEntry
}

private val VEHICLE_PLATE_REGEX = Regex("^[A-Z]{2}[- ]?\\d{1,2}[- ]?[A-Z]{0,3}[- ]?\\d{1,4}$")
private val KA_PLATE_PREFIX_REGEX = Regex("^KA\\d{1,2}.*")
private val KA_CLEAR_PLATE_REGEX = Regex("^KA\\d{2}.*")
private val ROUTE_CODE_REGEX = Regex("^\\d+[A-Z]?(-[A-Z0-9]+)?$")

@Composable
fun UnifiedSearchScreen(
    vehicleViewModel: VehicleTrackingViewModel,
    routeViewModel: RouteTrackingViewModel,
    bmtcRepository: BmtcRepository,
    onClose: () -> Unit,
    onSelectVehicle: (String) -> Unit,
    onSelectRoute: (RouteSearchItem) -> Unit,
    onSelectRouteQuery: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val vehicleState by vehicleViewModel.uiState.collectAsState()
    val pinnedVehicles by vehicleViewModel.pinnedVehicles.collectAsState()
    val routeState by routeViewModel.uiState.collectAsState()

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(SearchFilter.ALL) }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }

    var routeResults by remember { mutableStateOf<List<RouteSearchItem>>(emptyList()) }
    var vehicleResults by remember { mutableStateOf<List<VehicleItem>>(emptyList()) }
    var stopResults by remember { mutableStateOf<List<StopSearchItem>>(emptyList()) }
    var expandedStopId by remember { mutableStateOf<Int?>(null) }

    BackHandler(onBack = onClose)

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val trimmedQuery = query.trim()

    LaunchedEffect(trimmedQuery, selectedFilter) {
        expandedStopId = null
        if (trimmedQuery.length < 2) {
            isSearching = false
            searchError = null
            routeResults = emptyList()
            vehicleResults = emptyList()
            stopResults = emptyList()
            return@LaunchedEffect
        }

        delay(350L)
        isSearching = true
        searchError = null
        routeResults = emptyList()
        vehicleResults = emptyList()
        stopResults = emptyList()

        val upperQuery = trimmedQuery.uppercase(Locale.ROOT)
        val compactUpper = upperQuery.replace(" ", "").replace("-", "")
        val looksLikeKaPlate = KA_PLATE_PREFIX_REGEX.matches(compactUpper)
        val isClearKaPlate = KA_CLEAR_PLATE_REGEX.matches(compactUpper)
        val isRouteCode = ROUTE_CODE_REGEX.matches(upperQuery)
        val hasLetters = trimmedQuery.any { it.isLetter() }

        val shouldSearchRoutes = selectedFilter == SearchFilter.ROUTES ||
            (selectedFilter == SearchFilter.ALL && !isClearKaPlate)
        val shouldSearchVehiclesRemote = selectedFilter == SearchFilter.BUSES ||
            (selectedFilter == SearchFilter.ALL && looksLikeKaPlate)
        val shouldCheckLocalVehicles = selectedFilter == SearchFilter.ALL && !looksLikeKaPlate
        val shouldSearchStops = selectedFilter == SearchFilter.STOPS ||
            (selectedFilter == SearchFilter.ALL &&
                trimmedQuery.length >= 3 &&
                hasLetters &&
                !isClearKaPlate &&
                !isRouteCode)

        coroutineScope {
            var hasSuccess = false
            var hasFailure = false
            val jobs = mutableListOf<Job>()

            if (shouldSearchRoutes) {
                jobs += launch {
                    val res = bmtcRepository.searchRoute(trimmedQuery)
                    res.onSuccess {
                        hasSuccess = true
                        routeResults = it
                    }.onFailure { err ->
                        hasFailure = true
                        if (searchError == null) {
                            searchError = err.apiMessageOr("Unable to reach BMTC servers right now.")
                        }
                    }
                }
            }

            if (shouldSearchVehiclesRemote) {
                jobs += launch {
                    val res = bmtcRepository.searchVehicle(trimmedQuery)
                    res.onSuccess {
                        hasSuccess = true
                        vehicleResults = it
                    }.onFailure { err ->
                        hasFailure = true
                        if (searchError == null) {
                            searchError = err.apiMessageOr("Unable to reach BMTC servers right now.")
                        }
                    }
                }
            } else if (shouldCheckLocalVehicles) {
                jobs += launch {
                    val localMatches = VehicleFleetCache.find(trimmedQuery)
                    if (!localMatches.isNullOrEmpty()) {
                        hasSuccess = true
                        vehicleResults = localMatches
                    }
                }
            }

            if (shouldSearchStops) {
                jobs += launch {
                    val res = bmtcRepository.searchStops(trimmedQuery)
                    res.onSuccess {
                        hasSuccess = true
                        stopResults = it
                    }.onFailure { err ->
                        hasFailure = true
                        if (searchError == null) {
                            searchError = err.apiMessageOr("Unable to reach BMTC servers right now.")
                        }
                    }
                }
            }

            jobs.joinAll()
            if (hasSuccess || !hasFailure) {
                searchError = null
            }
            isSearching = false
        }
    }

    val recentEntries = remember(
        pinnedVehicles,
        vehicleState.recentSearches,
        routeState.recentSearches,
        selectedFilter
    ) {
        buildList {
            if (selectedFilter == SearchFilter.ALL || selectedFilter == SearchFilter.ROUTES) {
                routeState.recentSearches.forEach { add(RecentEntry.Route(it)) }
            }
            if (selectedFilter == SearchFilter.ALL || selectedFilter == SearchFilter.BUSES) {
                val seen = HashSet<String>()
                pinnedVehicles.forEach { plate ->
                    val key = plate.trim().replace("-", "").replace(" ", "").uppercase(Locale.ROOT)
                    if (seen.add(key)) {
                        add(RecentEntry.Vehicle(plate, isPinned = true))
                    }
                }
                vehicleState.recentSearches.forEach { plate ->
                    val key = plate.trim().replace("-", "").replace(" ", "").uppercase(Locale.ROOT)
                    if (seen.add(key)) {
                        add(RecentEntry.Vehicle(plate, isPinned = false))
                    }
                }
            }
        }
    }

    val submitSearch: () -> Unit = {
        if (trimmedQuery.isNotEmpty()) {
            keyboardController?.hide()
            focusManager.clearFocus()
            when {
                selectedFilter == SearchFilter.BUSES -> onSelectVehicle(trimmedQuery)
                selectedFilter == SearchFilter.ROUTES -> onSelectRouteQuery(trimmedQuery)
                looksLikeVehicleNumber(trimmedQuery) -> onSelectVehicle(trimmedQuery)
                vehicleResults.size == 1 && routeResults.isEmpty() -> {
                    val reg = vehicleResults.first().vehicleRegNo?.takeIf { it.isNotBlank() } ?: trimmedQuery
                    onSelectVehicle(reg)
                }
                routeResults.isNotEmpty() && vehicleResults.isEmpty() -> {
                    onSelectRoute(routeResults.first())
                }
                else -> onSelectRouteQuery(trimmedQuery)
            }
        }
    }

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
            verticalAlignment = Alignment.CenterVertically
        ) {
            PillSearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Bus, route, or stop",
                onClear = { query = "" },
                onSearch = submitSearch,
                focusRequester = focusRequester,
                leadingIconTint = NammaTheme.colors.accentText,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                    .clickable(role = Role.Button) {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        onClose()
                    }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Cancel",
                    style = NammaTheme.typography.body,
                    color = NammaTheme.colors.text
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SearchFilter.entries) { filter ->
                NammaChip(
                    label = filter.label,
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val showRoutesSection = trimmedQuery.length >= 2 &&
            (selectedFilter == SearchFilter.ALL || selectedFilter == SearchFilter.ROUTES) &&
            routeResults.isNotEmpty()
        val showBusesSection = trimmedQuery.length >= 2 &&
            (selectedFilter == SearchFilter.ALL || selectedFilter == SearchFilter.BUSES) &&
            vehicleResults.isNotEmpty()
        val showStopsSection = trimmedQuery.length >= 2 &&
            (selectedFilter == SearchFilter.ALL || selectedFilter == SearchFilter.STOPS) &&
            stopResults.isNotEmpty()
        val hasAnyResults = showRoutesSection || showBusesSection || showStopsSection

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isSearching && !hasAnyResults) {
                item(key = "searching") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = NammaTheme.colors.accent,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Searching BMTC...",
                            style = NammaTheme.typography.caption,
                            color = NammaTheme.colors.muted
                        )
                    }
                }
            }

            if (searchError != null && !hasAnyResults && !isSearching) {
                item(key = "search_error") {
                    Banner(
                        text = searchError.orEmpty(),
                        icon = Icons.Default.Search
                    )
                }
            }

            if (showRoutesSection) {
                item(key = "header_routes") {
                    SectionOverline("ROUTES")
                }
                items(
                    items = routeResults.take(15),
                    key = { "route_${it.routeParentId ?: it.routeNo.orEmpty()}" }
                ) { route ->
                    val routeNo = route.routeNo.orEmpty().ifBlank { "Route" }
                    SearchResultCard(
                        title = routeNo,
                        subtitle = "BMTC route · tap for live buses & stops",
                        trailingLabel = "ROUTE",
                        trailingAccent = false,
                        leadingIcon = Icons.Outlined.Route,
                        onClick = {
                            keyboardController?.hide()
                            focusManager.clearFocus()
                            onSelectRoute(route)
                        }
                    )
                }
            }

            if (showBusesSection) {
                item(key = "header_buses") {
                    SectionOverline(
                        text = "BUSES",
                        modifier = Modifier.padding(top = if (showRoutesSection) 8.dp else 0.dp)
                    )
                }
                items(
                    items = vehicleResults.take(15),
                    key = { "bus_${it.vehicleId ?: it.vehicleRegNo.orEmpty()}" }
                ) { vehicle ->
                    val plate = vehicle.vehicleRegNo?.takeIf { it.isNotBlank() }
                        ?: "Bus #${vehicle.vehicleId ?: ""}"
                    SearchResultCard(
                        title = plate,
                        subtitle = vehicle.vehicleId?.let { "BMTC vehicle · ID $it" } ?: "BMTC vehicle",
                        trailingLabel = "LIVE",
                        trailingAccent = true,
                        leadingIcon = Icons.Default.DirectionsBus,
                        onClick = {
                            keyboardController?.hide()
                            focusManager.clearFocus()
                            onSelectVehicle(plate)
                        }
                    )
                }
            }

            if (showStopsSection) {
                item(key = "header_stops") {
                    SectionOverline(
                        text = "STOPS",
                        modifier = Modifier.padding(
                            top = if (showRoutesSection || showBusesSection) 8.dp else 0.dp
                        )
                    )
                }
                items(
                    items = stopResults.take(15),
                    key = { "stop_${it.routeId ?: it.routeName.orEmpty()}" }
                ) { stop ->
                    val stopName = stop.routeName?.takeIf { it.isNotBlank() } ?: "Bus stop"
                    val isExpanded = stop.routeId != null && expandedStopId == stop.routeId
                    val subtitle = when {
                        !stop.routeNo.isNullOrBlank() -> "Stop · Route ${stop.routeNo}"
                        isExpanded -> buildString {
                            stop.routeId?.let { append("Stop ID $it") }
                            if (stop.centerLat != null && stop.centerLon != null) {
                                if (isNotEmpty()) append(" · ")
                                append(
                                    String.format(
                                        Locale.US,
                                        "%.4f, %.4f",
                                        stop.centerLat,
                                        stop.centerLon
                                    )
                                )
                            }
                            if (isNotEmpty()) append(" · Use Plan tab for trips")
                        }.ifBlank { "Bus stop · Use Plan tab for trips" }
                        else -> "Bus stop"
                    }
                    SearchResultCard(
                        title = stopName,
                        subtitle = subtitle,
                        trailingLabel = if (!stop.routeNo.isNullOrBlank()) "ROUTE" else "STOP",
                        trailingAccent = false,
                        leadingIcon = Icons.Default.Place,
                        onClick = {
                            if (!stop.routeNo.isNullOrBlank()) {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                onSelectRouteQuery(stop.routeNo)
                            } else {
                                expandedStopId = if (isExpanded) null else stop.routeId
                            }
                        }
                    )
                }
            }

            if (isSearching && hasAnyResults) {
                item(key = "searching_more") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = NammaTheme.colors.accent,
                            strokeWidth = 1.5.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Checking remaining categories...",
                            style = NammaTheme.typography.caption,
                            color = NammaTheme.colors.muted
                        )
                    }
                }
            }

            if (trimmedQuery.length >= 2 && !isSearching && !hasAnyResults && searchError == null) {
                item(key = "no_matches") {
                    EmptyState(
                        icon = Icons.Default.Search,
                        title = "No matches found",
                        caption = "Try a route like 266-T, a plate like KA-57-F-1234, or a stop name.",
                        modifier = Modifier.padding(top = 24.dp)
                    )
                }
            }

            if (recentEntries.isNotEmpty() && (trimmedQuery.length < 2 || hasAnyResults)) {
                item(key = "header_recent") {
                    SectionOverline(
                        text = "RECENT",
                        modifier = Modifier.padding(top = if (hasAnyResults) 8.dp else 0.dp)
                    )
                }
                items(
                    items = recentEntries,
                    key = { entry ->
                        when (entry) {
                            is RecentEntry.Vehicle -> "recent_bus_${entry.regNo}"
                            is RecentEntry.Route -> "recent_route_${entry.item.routeNo}_${entry.item.routeParentId}"
                        }
                    }
                ) { entry ->
                    when (entry) {
                        is RecentEntry.Vehicle -> {
                            SearchResultCard(
                                title = entry.regNo,
                                subtitle = if (entry.isPinned) "Bus · Pinned" else "Bus · Recent",
                                trailingLabel = "BUS",
                                trailingAccent = true,
                                leadingIcon = Icons.Default.DirectionsBus,
                                onClick = {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    onSelectVehicle(entry.regNo)
                                }
                            )
                        }

                        is RecentEntry.Route -> {
                            SearchResultCard(
                                title = entry.item.routeNo,
                                subtitle = "Route · Recent",
                                trailingLabel = "ROUTE",
                                trailingAccent = false,
                                leadingIcon = Icons.Outlined.Route,
                                onClick = {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    onSelectRoute(
                                        RouteSearchItem(
                                            routeNo = entry.item.routeNo,
                                            routeParentId = entry.item.routeParentId
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            } else if (trimmedQuery.length < 2 && recentEntries.isEmpty()) {
                item(key = "blank_empty") {
                    EmptyState(
                        icon = Icons.Default.Search,
                        title = "Search buses, routes & stops",
                        caption = "Type at least 2 characters, like 266-T, KA-57, or Majestic.",
                        modifier = Modifier.padding(top = 24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionOverline(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = NammaTheme.typography.overline,
        color = NammaTheme.colors.muted,
        modifier = modifier.padding(top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun SearchResultCard(
    title: String,
    subtitle: String,
    trailingLabel: String,
    trailingAccent: Boolean,
    leadingIcon: ImageVector,
    onClick: () -> Unit
) {
    NammaCard(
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
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (trailingAccent) NammaTheme.colors.accentText else NammaTheme.colors.muted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = NammaTheme.typography.title,
                        color = NammaTheme.colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = NammaTheme.typography.caption,
                        color = NammaTheme.colors.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = trailingLabel,
                style = NammaTheme.typography.overline,
                color = if (trailingAccent) NammaTheme.colors.accentText else NammaTheme.colors.muted,
                maxLines = 1
            )
        }
    }
}

private fun looksLikeVehicleNumber(query: String): Boolean {
    val upper = query.trim().uppercase(Locale.ROOT)
    val compact = upper.replace(" ", "").replace("-", "")
    if (KA_PLATE_PREFIX_REGEX.matches(compact)) return true
    return VEHICLE_PLATE_REGEX.matches(upper)
}
