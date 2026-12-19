package vasuki.nammabmtc.ui.planner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vasuki.nammabmtc.data.model.RouteLegItem
import vasuki.nammabmtc.data.model.StopSearchItem
import vasuki.nammabmtc.ui.components.BadgeKind
import vasuki.nammabmtc.ui.components.CircleIconButton
import vasuki.nammabmtc.ui.components.EmptyState
import vasuki.nammabmtc.ui.components.NammaCard
import vasuki.nammabmtc.ui.components.NammaChip
import vasuki.nammabmtc.ui.components.PrimaryButton
import vasuki.nammabmtc.ui.components.SecondaryButton
import vasuki.nammabmtc.ui.components.StatusBadge
import vasuki.nammabmtc.ui.theme.NammaTheme
import java.util.Locale

private enum class PlanFilter(val label: String) {
    LEAVE_NOW("Leave now"),
    FEWEST_CHANGES("Fewest changes")
}

private enum class ActiveStopField {
    ORIGIN,
    DESTINATION
}

@Composable
fun JourneyPlannerScreen(
    viewModel: JourneyPlannerViewModel,
    onTrackRoute: (String) -> Unit,
    onDetailVisibilityChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val originFocusRequester = remember { FocusRequester() }
    val destinationFocusRequester = remember { FocusRequester() }

    var selectedFilter by rememberSaveable { mutableStateOf(PlanFilter.LEAVE_NOW) }
    var selectedRouteIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var activeInput by remember { mutableStateOf<ActiveStopField?>(null) }

    val displayedRoutes = remember(state.routes, selectedFilter) {
        when (selectedFilter) {
            PlanFilter.LEAVE_NOW -> state.routes
            PlanFilter.FEWEST_CHANGES -> state.routes.sortedBy { it.size }
        }
    }

    LaunchedEffect(state.routes, selectedFilter) {
        selectedRouteIndex = null
    }

    val selectedRoute = selectedRouteIndex?.let { displayedRoutes.getOrNull(it) }
    val isDetailVisible = selectedRoute != null

    LaunchedEffect(isDetailVisible) {
        onDetailVisibilityChange(isDetailVisible)
    }
    DisposableEffect(Unit) {
        onDispose { onDetailVisibilityChange(false) }
    }

    val activeSuggestions = when {
        activeInput == ActiveStopField.ORIGIN -> state.originSuggestions
        activeInput == ActiveStopField.DESTINATION -> state.destinationSuggestions
        state.originSuggestions.isNotEmpty() -> state.originSuggestions
        state.destinationSuggestions.isNotEmpty() -> state.destinationSuggestions
        else -> emptyList()
    }
    val isSearchingActiveStop = when (activeInput) {
        ActiveStopField.ORIGIN -> state.isSearchingOrigin
        ActiveStopField.DESTINATION -> state.isSearchingDestination
        null -> state.isSearchingOrigin || state.isSearchingDestination
    }
    val isShowingSuggestions = activeInput != null ||
        state.originSuggestions.isNotEmpty() ||
        state.destinationSuggestions.isNotEmpty() ||
        state.isSearchingOrigin ||
        state.isSearchingDestination

    fun dismissKeyboardAndFocus() {
        keyboardController?.hide()
        focusManager.clearFocus()
        activeInput = null
    }

    BackHandler(
        enabled = selectedRoute != null ||
            isShowingSuggestions ||
            state.isPlanning ||
            state.routes.isNotEmpty() ||
            state.errorMessage != null
    ) {
        when {
            selectedRoute != null -> selectedRouteIndex = null
            isShowingSuggestions -> {
                dismissKeyboardAndFocus()
                if (state.originSuggestions.isNotEmpty() || state.destinationSuggestions.isNotEmpty()) {
                    viewModel.resetResults()
                }
            }
            else -> viewModel.resetResults()
        }
    }

    if (selectedRoute != null) {
        val originTitle = state.originQuery.trim()
            .ifEmpty { selectedRoute.firstOrNull()?.fromStationName.orEmpty() }
        val destinationTitle = state.destinationQuery.trim()
            .ifEmpty { selectedRoute.lastOrNull()?.toStationName.orEmpty() }

        JourneyLegsDetailView(
            originLabel = originTitle,
            destinationLabel = destinationTitle,
            legs = selectedRoute,
            onBack = { selectedRouteIndex = null },
            onTrackRoute = onTrackRoute,
            modifier = modifier
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NammaTheme.colors.ink)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Where to?",
            style = NammaTheme.typography.titleL,
            color = NammaTheme.colors.text
        )

        Spacer(modifier = Modifier.height(16.dp))

        FromToCard(
            originQuery = state.originQuery,
            destinationQuery = state.destinationQuery,
            originFocusRequester = originFocusRequester,
            destinationFocusRequester = destinationFocusRequester,
            onOriginChange = {
                activeInput = ActiveStopField.ORIGIN
                viewModel.updateOriginQuery(it)
            },
            onDestinationChange = {
                activeInput = ActiveStopField.DESTINATION
                viewModel.updateDestinationQuery(it)
            },
            onOriginFocus = { activeInput = ActiveStopField.ORIGIN },
            onDestinationFocus = { activeInput = ActiveStopField.DESTINATION },
            onClearOrigin = {
                activeInput = ActiveStopField.ORIGIN
                viewModel.updateOriginQuery("")
                originFocusRequester.requestFocus()
            },
            onClearDestination = {
                activeInput = ActiveStopField.DESTINATION
                viewModel.updateDestinationQuery("")
                destinationFocusRequester.requestFocus()
            },
            onOriginImeAction = {
                if (state.destinationQuery.isBlank()) {
                    activeInput = ActiveStopField.DESTINATION
                    destinationFocusRequester.requestFocus()
                } else {
                    dismissKeyboardAndFocus()
                    viewModel.planTrip()
                }
            },
            onDestinationImeAction = {
                if (state.originQuery.isBlank()) {
                    activeInput = ActiveStopField.ORIGIN
                    originFocusRequester.requestFocus()
                } else {
                    dismissKeyboardAndFocus()
                    viewModel.planTrip()
                }
            },
            onSwap = {
                val shouldReplan = (state.routes.isNotEmpty() || state.errorMessage != null) &&
                    state.originQuery.isNotBlank() &&
                    state.destinationQuery.isNotBlank()
                dismissKeyboardAndFocus()
                viewModel.swapStops()
                if (shouldReplan) {
                    viewModel.planTrip()
                }
            }
        )

        if (!isShowingSuggestions &&
            !state.isPlanning &&
            state.routes.isEmpty() &&
            state.errorMessage == null &&
            state.originQuery.isNotBlank() &&
            state.destinationQuery.isNotBlank()
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            PrimaryButton(
                text = "Find buses",
                onClick = {
                    dismissKeyboardAndFocus()
                    viewModel.planTrip()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        when {
            isShowingSuggestions -> {
                val selectingOrigin = activeInput == ActiveStopField.ORIGIN ||
                    (activeInput == null && state.originSuggestions.isNotEmpty())
                StopSuggestionsSection(
                    isSearching = isSearchingActiveStop,
                    suggestions = activeSuggestions,
                    recentSearches = state.recentSearches,
                    onSelectStop = { stop ->
                        if (selectingOrigin) {
                            viewModel.selectOrigin(stop)
                            if (state.destinationQuery.isNotBlank()) {
                                dismissKeyboardAndFocus()
                                viewModel.planTrip()
                            } else {
                                activeInput = ActiveStopField.DESTINATION
                                destinationFocusRequester.requestFocus()
                            }
                        } else {
                            viewModel.selectDestination(stop)
                            if (state.originQuery.isNotBlank()) {
                                dismissKeyboardAndFocus()
                                viewModel.planTrip()
                            } else {
                                activeInput = ActiveStopField.ORIGIN
                                originFocusRequester.requestFocus()
                            }
                        }
                    },
                    onSelectRecent = { pair ->
                        dismissKeyboardAndFocus()
                        viewModel.selectRecentJourney(pair)
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            state.isPlanning -> {
                PlanningLoadingState(
                    origin = state.originQuery.trim(),
                    destination = state.destinationQuery.trim(),
                    modifier = Modifier.weight(1f)
                )
            }

            state.errorMessage != null && state.routes.isEmpty() -> {
                NoBusesEmptyState(
                    message = state.errorMessage,
                    onEditStops = {
                        viewModel.resetResults()
                        activeInput = ActiveStopField.ORIGIN
                        originFocusRequester.requestFocus()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            displayedRoutes.isNotEmpty() -> {
                PlanResultsSection(
                    routes = displayedRoutes,
                    selectedFilter = selectedFilter,
                    onFilterSelected = { selectedFilter = it },
                    onExpandOption = { index -> selectedRouteIndex = index },
                    onTrackRoute = onTrackRoute,
                    modifier = Modifier.weight(1f)
                )
            }

            else -> {
                IdleRecentSection(
                    recentSearches = state.recentSearches,
                    onSelectRecent = { pair ->
                        dismissKeyboardAndFocus()
                        viewModel.selectRecentJourney(pair)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun FromToCard(
    originQuery: String,
    destinationQuery: String,
    originFocusRequester: FocusRequester,
    destinationFocusRequester: FocusRequester,
    onOriginChange: (String) -> Unit,
    onDestinationChange: (String) -> Unit,
    onOriginFocus: () -> Unit,
    onDestinationFocus: () -> Unit,
    onClearOrigin: () -> Unit,
    onClearDestination: () -> Unit,
    onOriginImeAction: () -> Unit,
    onDestinationImeAction: () -> Unit,
    onSwap: () -> Unit
) {
    NammaCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                StopInputRow(
                    value = originQuery,
                    onValueChange = onOriginChange,
                    placeholder = "Origin",
                    leadingIcon = Icons.Outlined.LocationOn,
                    leadingIconTint = NammaTheme.colors.accentText,
                    focusRequester = originFocusRequester,
                    onFocused = onOriginFocus,
                    onClear = onClearOrigin,
                    clearContentDescription = "Clear origin stop",
                    imeAction = if (destinationQuery.isBlank()) ImeAction.Next else ImeAction.Search,
                    onImeAction = onOriginImeAction
                )

                HorizontalDivider(
                    modifier = Modifier.padding(start = 28.dp, end = 4.dp),
                    thickness = 1.dp,
                    color = NammaTheme.colors.border
                )

                StopInputRow(
                    value = destinationQuery,
                    onValueChange = onDestinationChange,
                    placeholder = "Destination",
                    leadingIcon = Icons.Outlined.Navigation,
                    leadingIconTint = if (destinationQuery.isNotBlank()) {
                        NammaTheme.colors.text
                    } else {
                        NammaTheme.colors.muted
                    },
                    focusRequester = destinationFocusRequester,
                    onFocused = onDestinationFocus,
                    onClear = onClearDestination,
                    clearContentDescription = "Clear destination stop",
                    imeAction = ImeAction.Search,
                    onImeAction = onDestinationImeAction
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            CircleIconButton(
                icon = Icons.Default.SwapVert,
                contentDescription = "Swap origin and destination stops",
                onClick = onSwap,
                containerColor = NammaTheme.colors.surface2
            )
        }
    }
}

@Composable
private fun StopInputRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    leadingIconTint: Color,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClear: () -> Unit,
    clearContentDescription: String,
    imeAction: ImeAction,
    onImeAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 46.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            tint = leadingIconTint,
            modifier = Modifier.size(18.dp)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = NammaTheme.typography.body.copy(
                    color = NammaTheme.colors.text
                ),
                cursorBrush = SolidColor(NammaTheme.colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = imeAction),
                keyboardActions = KeyboardActions(
                    onNext = { onImeAction() },
                    onSearch = { onImeAction() },
                    onDone = { onImeAction() }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            onFocused()
                        }
                    },
                decorationBox = { innerTextField ->
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = NammaTheme.typography.bodyRegular,
                            color = NammaTheme.colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
            )
        }

        if (value.isNotEmpty()) {
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = clearContentDescription,
                    tint = NammaTheme.colors.muted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun PlanResultsSection(
    routes: List<List<RouteLegItem>>,
    selectedFilter: PlanFilter,
    onFilterSelected: (PlanFilter) -> Unit,
    onExpandOption: (Int) -> Unit,
    onTrackRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlanFilter.entries.forEach { filter ->
                NammaChip(
                    label = filter.label,
                    selected = selectedFilter == filter,
                    onClick = { onFilterSelected(filter) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "${routes.size} ${if (routes.size == 1) "OPTION" else "OPTIONS"}",
            style = NammaTheme.typography.overline,
            color = NammaTheme.colors.muted
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 112.dp)
        ) {
            itemsIndexed(routes) { index, legs ->
                JourneyOptionCard(
                    legs = legs,
                    onExpand = { onExpandOption(index) },
                    onTrackRoute = onTrackRoute
                )
            }
        }
    }
}

@Composable
private fun JourneyOptionCard(
    legs: List<RouteLegItem>,
    onExpand: () -> Unit,
    onTrackRoute: (String) -> Unit
) {
    val firstLeg = legs.firstOrNull()
    val lastLeg = legs.lastOrNull()
    val durationText = formatDurationDisplay(firstLeg?.totalDuration ?: firstLeg?.duration)
    val summaryText = buildOptionSummary(legs, firstLeg, lastLeg)
    val hasLiveSignal = legs.any {
        !it.busNo.isNullOrBlank() || it.vehicleId != null || !it.etaFromStation.isNullOrBlank()
    }

    NammaCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onExpand
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = durationText,
                style = NammaTheme.typography.hero,
                color = NammaTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (hasLiveSignal) {
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(kind = BadgeKind.LIVE_DOT)
            }
        }

        if (summaryText.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = summaryText,
                style = NammaTheme.typography.caption,
                color = NammaTheme.colors.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (legs.size == 1 && firstLeg != null) {
            val target = legTrackTarget(firstLeg)
            val routeLabel = legDisplayLabel(firstLeg)
            PrimaryButton(
                text = "Track $routeLabel",
                onClick = { target?.let(onTrackRoute) },
                enabled = target != null,
                compact = true,
                modifier = Modifier.fillMaxWidth()
            )
        } else if (legs.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                legs.forEachIndexed { index, leg ->
                    val target = legTrackTarget(leg)
                    val routeLabel = legDisplayLabel(leg)
                    if (index == 0) {
                        PrimaryButton(
                            text = routeLabel,
                            onClick = { target?.let(onTrackRoute) },
                            enabled = target != null,
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        SecondaryButton(
                            text = routeLabel,
                            onClick = { target?.let(onTrackRoute) },
                            enabled = target != null,
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StopSuggestionsSection(
    isSearching: Boolean,
    suggestions: List<StopSearchItem>,
    recentSearches: List<Pair<String, String>>,
    onSelectStop: (StopSearchItem) -> Unit,
    onSelectRecent: (Pair<String, String>) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        if (isSearching) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = NammaTheme.colors.accent
                    )
                    Text(
                        text = "Searching stops...",
                        style = NammaTheme.typography.caption,
                        color = NammaTheme.colors.muted
                    )
                }
            }
        }

        items(suggestions.take(8)) { stop ->
            val name = stop.routeName.orEmpty().ifBlank { "Unnamed stop" }
            val subLabel = stop.routeNo?.trim()?.takeIf { it.isNotEmpty() }?.let { "Stop · $it" }
                ?: "Stop"
            NammaCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onSelectStop(stop) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = name,
                            style = NammaTheme.typography.body,
                            color = NammaTheme.colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subLabel,
                            style = NammaTheme.typography.caption,
                            color = NammaTheme.colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = NammaTheme.colors.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (recentSearches.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "RECENT",
                    style = NammaTheme.typography.overline,
                    color = NammaTheme.colors.muted
                )
            }

            items(recentSearches.take(5)) { pair ->
                RecentJourneyCard(
                    pair = pair,
                    onClick = { onSelectRecent(pair) }
                )
            }
        }
    }
}

@Composable
private fun IdleRecentSection(
    recentSearches: List<Pair<String, String>>,
    onSelectRecent: (Pair<String, String>) -> Unit,
    modifier: Modifier = Modifier
) {
    if (recentSearches.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 96.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyState(
                icon = Icons.Outlined.Route,
                title = "Plan a BMTC journey",
                caption = "Enter origin and destination stops above to find direct or transfer routes."
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        item {
            Text(
                text = "RECENT",
                style = NammaTheme.typography.overline,
                color = NammaTheme.colors.muted
            )
        }
        items(recentSearches.take(8)) { pair ->
            RecentJourneyCard(
                pair = pair,
                onClick = { onSelectRecent(pair) }
            )
        }
    }
}

@Composable
private fun RecentJourneyCard(
    pair: Pair<String, String>,
    onClick: () -> Unit
) {
    NammaCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${pair.first} → ${pair.second}",
                    style = NammaTheme.typography.body,
                    color = NammaTheme.colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Recent journey",
                    style = NammaTheme.typography.caption,
                    color = NammaTheme.colors.muted,
                    maxLines = 1
                )
            }
            Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = null,
                tint = NammaTheme.colors.muted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun JourneyLegsDetailView(
    originLabel: String,
    destinationLabel: String,
    legs: List<RouteLegItem>,
    onBack: () -> Unit,
    onTrackRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val firstLeg = legs.firstOrNull()
    val totalDurationText = formatDurationDisplay(firstLeg?.totalDuration ?: firstLeg?.duration)
    val firstTrackTarget = firstLeg?.let(::legTrackTarget)
    val firstRouteLabel = firstLeg?.let(::legDisplayLabel) ?: "bus"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NammaTheme.colors.ink)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircleIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to route options",
                onClick = onBack
            )
            Text(
                text = "$originLabel → $destinationLabel",
                style = NammaTheme.typography.body,
                color = NammaTheme.colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Approx. journey time",
            style = NammaTheme.typography.caption,
            color = NammaTheme.colors.muted
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = totalDurationText,
            style = NammaTheme.typography.hero,
            color = NammaTheme.colors.text
        )

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            itemsIndexed(legs) { index, leg ->
                val legTarget = legTrackTarget(leg)
                val legLabel = legDisplayLabel(leg)
                val isLegLive = !leg.busNo.isNullOrBlank() ||
                    leg.vehicleId != null ||
                    !leg.etaFromStation.isNullOrBlank()
                val etdText = formatTimeDisplay(leg.etaFromStation)
                val legDurationText = leg.duration?.let { formatDurationDisplay(it) }
                    ?.takeIf { it != "--" }
                val metaParts = buildList {
                    if (etdText != null) add("ETD $etdText")
                    if (legDurationText != null) add(legDurationText)
                    val dist = leg.distance
                    if (dist != null && dist > 0.0) {
                        add(String.format(Locale.US, "%.1f km", dist))
                    }
                }

                NammaCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = if (legTarget != null) {
                        { onTrackRoute(legTarget) }
                    } else {
                        null
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = NammaTheme.colors.text
                            ) {
                                Text(
                                    text = legLabel,
                                    style = NammaTheme.typography.caption.copy(
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = NammaTheme.colors.ink,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = if (legs.size == 1) "Direct" else "Leg ${index + 1}",
                                style = NammaTheme.typography.caption,
                                color = NammaTheme.colors.muted
                            )
                        }

                        if (isLegLive) {
                            StatusBadge(kind = BadgeKind.LIVE_DOT)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "${leg.fromStationName.orEmpty()} → ${leg.toStationName.orEmpty()}",
                        style = NammaTheme.typography.body,
                        color = NammaTheme.colors.text
                    )

                    if (metaParts.isNotEmpty() || legs.size > 1 && legTarget != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = metaParts.joinToString(" · "),
                                style = NammaTheme.typography.caption,
                                color = NammaTheme.colors.muted,
                                modifier = Modifier.weight(1f)
                            )
                            if (legs.size > 1 && legTarget != null) {
                                Text(
                                    text = "Track $legLabel",
                                    style = NammaTheme.typography.caption.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = NammaTheme.colors.accentText
                                )
                            }
                        }
                    }
                }

                if (index < legs.lastIndex) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = NammaTheme.colors.muted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Change bus at ${leg.toStationName.orEmpty()}",
                            style = NammaTheme.typography.caption,
                            color = NammaTheme.colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 8.dp, bottom = 96.dp)
        ) {
            PrimaryButton(
                text = "Track $firstRouteLabel",
                onClick = { firstTrackTarget?.let(onTrackRoute) },
                enabled = firstTrackTarget != null,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PlanningLoadingState(
    origin: String,
    destination: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 96.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(32.dp),
                strokeWidth = 3.dp,
                color = NammaTheme.colors.accent
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Planning your journey...",
                style = NammaTheme.typography.body,
                color = NammaTheme.colors.text
            )
            if (origin.isNotEmpty() && destination.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$origin → $destination",
                    style = NammaTheme.typography.caption,
                    color = NammaTheme.colors.muted,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NoBusesEmptyState(
    message: String?,
    onEditStops: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 96.dp),
        contentAlignment = Alignment.Center
    ) {
        EmptyState(
            icon = Icons.Outlined.WarningAmber,
            title = "No buses available",
            caption = message?.takeIf { it.isNotBlank() }
                ?: "Try changing your stops or searching nearby junctions.",
            actionLabel = "Edit stops",
            onAction = onEditStops,
            primaryAction = false
        )
    }
}

private fun legTrackTarget(leg: RouteLegItem): String? =
    leg.routeNo?.trim()?.takeIf { it.isNotEmpty() }
        ?: leg.busNo?.trim()?.takeIf { it.isNotEmpty() }
        ?: leg.vehicleId?.toString()

private fun legDisplayLabel(leg: RouteLegItem): String =
    leg.routeNo?.trim()?.takeIf { it.isNotEmpty() }
        ?: leg.busNo?.trim()?.takeIf { it.isNotEmpty() }
        ?: "BMTC"

private fun buildOptionSummary(
    legs: List<RouteLegItem>,
    firstLeg: RouteLegItem?,
    lastLeg: RouteLegItem?
): String {
    val startTime = formatTimeDisplay(firstLeg?.etaFromStation)
    val endTime = formatTimeDisplay(lastLeg?.etaToStation)
    val timeWindow = when {
        startTime != null && endTime != null -> "$startTime → $endTime"
        startTime != null -> "ETD $startTime"
        else -> null
    }
    val transferText = when {
        legs.size <= 1 -> "Direct"
        legs.size == 2 -> {
            val transferStop = firstLeg?.toStationName?.trim().orEmpty()
            if (transferStop.isNotEmpty()) "Change at $transferStop" else "1 change"
        }
        else -> "${legs.size - 1} changes"
    }
    return listOfNotNull(timeWindow, transferText).joinToString(" · ")
}

private fun formatTimeDisplay(raw: String?): String? {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val timeSegment = if (trimmed.contains(" ")) {
        trimmed.split(" ").firstOrNull { it.contains(":") } ?: trimmed
    } else {
        trimmed
    }
    val parts = timeSegment.split(":")
    if (parts.size < 2) return trimmed.take(5)
    val hour = parts[0].toIntOrNull() ?: return timeSegment.take(5)
    val minute = parts[1].take(2).padStart(2, '0')
    return "$hour:$minute"
}

private fun formatDurationDisplay(raw: String?): String {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return "--"
    if (trimmed.contains(":")) {
        val parts = trimmed.split(":")
        val hours = parts.getOrNull(0)?.toIntOrNull()
        val minutes = parts.getOrNull(1)?.toIntOrNull()
        if (hours != null && minutes != null) {
            return when {
                hours > 0 && minutes > 0 -> "$hours h $minutes min"
                hours > 0 -> "$hours h"
                else -> "$minutes min"
            }
        }
    }
    return trimmed
        .replace("hrs", "h", ignoreCase = true)
        .replace("hr", "h", ignoreCase = true)
        .replace("mins", "min", ignoreCase = true)
}
