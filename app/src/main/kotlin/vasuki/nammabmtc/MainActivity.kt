package vasuki.nammabmtc

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vasuki.nammabmtc.data.model.PresetItem
import vasuki.nammabmtc.data.model.RouteSearchItem
import vasuki.nammabmtc.data.model.VehicleItem
import vasuki.nammabmtc.data.repository.BmtcRepository
import vasuki.nammabmtc.data.repository.PresetsRepository
import vasuki.nammabmtc.data.repository.ThemePreferencesRepository
import vasuki.nammabmtc.data.updater.AppUpdateInfo
import vasuki.nammabmtc.data.updater.AppUpdateRepository
import vasuki.nammabmtc.ui.components.FloatingPillNav
import vasuki.nammabmtc.ui.components.NammaTab
import vasuki.nammabmtc.ui.components.UpdateAvailableDialog
import vasuki.nammabmtc.ui.planner.JourneyPlannerScreen
import vasuki.nammabmtc.ui.planner.JourneyPlannerViewModel
import vasuki.nammabmtc.ui.presets.PresetsScreen
import vasuki.nammabmtc.ui.presets.PresetsViewModel
import vasuki.nammabmtc.ui.route.RouteTrackingScreen
import vasuki.nammabmtc.ui.route.RouteTrackingViewModel
import vasuki.nammabmtc.ui.search.UnifiedSearchScreen
import vasuki.nammabmtc.ui.theme.NammaBmtcTheme
import vasuki.nammabmtc.ui.theme.NammaTheme
import vasuki.nammabmtc.ui.theme.ThemeSelectionSheet
import vasuki.nammabmtc.ui.tracking.LastSearchedTarget
import vasuki.nammabmtc.ui.tracking.VehicleTrackingScreen
import vasuki.nammabmtc.ui.tracking.VehicleTrackingViewModel

class MainActivity : ComponentActivity() {

    private val themePrefsRepository by lazy { ThemePreferencesRepository(applicationContext) }
    private val container by lazy { AppContainer.get(applicationContext) }
    private val presetsRepository by lazy { container.presetsRepository }
    private val snapshotStore by lazy { container.snapshotStore }
    private val syncManager by lazy { container.syncManager }
    private val bmtcRepository by lazy { container.bmtcRepository }
    private val appUpdateRepository by lazy { AppUpdateRepository(applicationContext) }

    private val vehicleViewModel: VehicleTrackingViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return VehicleTrackingViewModel(
                    application = application,
                    repository = bmtcRepository,
                    snapshotStore = snapshotStore,
                    presetsRepository = presetsRepository
                ) as T
            }
        }
    }

    private val routeViewModel: RouteTrackingViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return RouteTrackingViewModel(
                    application = application,
                    repository = bmtcRepository,
                    snapshotStore = snapshotStore,
                    presetsRepository = presetsRepository
                ) as T
            }
        }
    }

    private val plannerViewModel: JourneyPlannerViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return JourneyPlannerViewModel(
                    application = application,
                    repository = bmtcRepository,
                    presetsRepository = presetsRepository
                ) as T
            }
        }
    }

    private val presetsViewModel: PresetsViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return PresetsViewModel(
                    presetsRepository = presetsRepository,
                    repository = bmtcRepository,
                    snapshotStore = snapshotStore,
                    syncManager = syncManager
                ) as T
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val currentThemeMode by themePrefsRepository.themeMode.collectAsState()
            val checkUpdates by themePrefsRepository.checkUpdates.collectAsState()
            var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
            var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }

            LaunchedEffect(checkUpdates) {
                if (checkUpdates) {
                    delay(1500L)
                    val update = appUpdateRepository.checkForUpdate()
                    if (update != null) {
                        availableUpdate = update
                    }
                }
            }

            NammaBmtcTheme(themeMode = currentThemeMode) {
                BmtcAppContent(
                    vehicleViewModel = vehicleViewModel,
                    routeViewModel = routeViewModel,
                    plannerViewModel = plannerViewModel,
                    presetsViewModel = presetsViewModel,
                    bmtcRepository = bmtcRepository,
                    presetsRepository = presetsRepository,
                    showSettingsSheet = showSettingsSheet,
                    onOpenSettings = { showSettingsSheet = true },
                    onDismissSettings = { showSettingsSheet = false }
                )

                if (showSettingsSheet) {
                    ThemeSelectionSheet(
                        themeMode = currentThemeMode,
                        onThemeModeChange = { themePrefsRepository.setThemeMode(it) },
                        checkUpdates = checkUpdates,
                        onCheckUpdatesChange = { themePrefsRepository.setCheckUpdates(it) },
                        onDismissRequest = { showSettingsSheet = false }
                    )
                }

                availableUpdate?.let { info ->
                    UpdateAvailableDialog(
                        updateInfo = info,
                        onDismissRequest = { availableUpdate = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun BmtcAppContent(
    vehicleViewModel: VehicleTrackingViewModel,
    routeViewModel: RouteTrackingViewModel,
    plannerViewModel: JourneyPlannerViewModel,
    presetsViewModel: PresetsViewModel,
    bmtcRepository: BmtcRepository,
    presetsRepository: PresetsRepository,
    showSettingsSheet: Boolean,
    onOpenSettings: () -> Unit,
    onDismissSettings: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(NammaTab.LIVE) }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var isRouteActiveInLive by rememberSaveable { mutableStateOf(false) }
    var isBusDetailOpen by rememberSaveable { mutableStateOf(false) }
    var isRouteListOpen by rememberSaveable { mutableStateOf(false) }
    var isJourneyDetailOpen by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val routeState by routeViewModel.uiState.collectAsState()
    var lastSearchedTarget by remember { mutableStateOf(loadLastSearchedTarget(context)) }
    val recordLastTarget: (LastSearchedTarget) -> Unit = { target ->
        lastSearchedTarget = target
        saveLastSearchedTarget(context, target)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val showPillNav = !showSettingsSheet && !(
        selectedTab == NammaTab.LIVE && (
            isSearchOpen ||
                isBusDetailOpen ||
                (isRouteActiveInLive && isRouteListOpen)
            )
        ) && !(selectedTab == NammaTab.PLAN && isJourneyDetailOpen)

    BackHandler(
        enabled = showSettingsSheet ||
            (selectedTab == NammaTab.LIVE && (isSearchOpen || isBusDetailOpen || isRouteActiveInLive)) ||
            (selectedTab != NammaTab.LIVE && !(selectedTab == NammaTab.PLAN && isJourneyDetailOpen))
    ) {
        when {
            showSettingsSheet -> onDismissSettings()
            selectedTab == NammaTab.LIVE && isSearchOpen -> isSearchOpen = false
            selectedTab == NammaTab.LIVE && isBusDetailOpen -> isBusDetailOpen = false
            selectedTab == NammaTab.LIVE && isRouteActiveInLive -> {
                isRouteActiveInLive = false
                isRouteListOpen = false
            }
            selectedTab != NammaTab.LIVE -> selectedTab = NammaTab.LIVE
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NammaTheme.colors.ink)
    ) {
        when (selectedTab) {
            NammaTab.LIVE -> {
                when {
                    isSearchOpen -> {
                        UnifiedSearchScreen(
                            vehicleViewModel = vehicleViewModel,
                            routeViewModel = routeViewModel,
                            bmtcRepository = bmtcRepository,
                            onClose = { isSearchOpen = false },
                            onSelectVehicle = { query ->
                                recordLastTarget(LastSearchedTarget.Vehicle(query.trim()))
                                isSearchOpen = false
                                isRouteActiveInLive = false
                                isRouteListOpen = false
                                isBusDetailOpen = false
                                vehicleViewModel.updateSearchQuery(query)
                                vehicleViewModel.searchVehicle(query)
                            },
                            onSelectRoute = { routeItem ->
                                val rNo = routeItem.routeNo.orEmpty()
                                if (rNo.isNotBlank()) {
                                    recordLastTarget(LastSearchedTarget.Route(rNo, routeItem.routeParentId))
                                }
                                isSearchOpen = false
                                isRouteActiveInLive = true
                                isRouteListOpen = false
                                isBusDetailOpen = false
                                routeViewModel.updateSearchQuery(rNo)
                                routeViewModel.selectRoute(routeItem)
                            },
                            onSelectRouteQuery = { query ->
                                val trimmed = query.trim()
                                if (trimmed.isNotBlank()) {
                                    recordLastTarget(LastSearchedTarget.Route(trimmed, null))
                                }
                                isSearchOpen = false
                                isRouteActiveInLive = true
                                isRouteListOpen = false
                                isBusDetailOpen = false
                                routeViewModel.updateSearchQuery(trimmed)
                                routeViewModel.searchRoute(trimmed)
                            },
                            onSelectStop = { stop ->
                                isSearchOpen = false
                                isBusDetailOpen = false
                                isRouteListOpen = false
                                isJourneyDetailOpen = false
                                plannerViewModel.selectDestination(stop)
                                selectedTab = NammaTab.PLAN
                            }
                        )
                    }

                    isRouteActiveInLive -> {
                        RouteTrackingScreen(
                            viewModel = routeViewModel,
                            onBack = {
                                isRouteActiveInLive = false
                                isRouteListOpen = false
                            },
                            onTrackVehicle = { vehicleNo ->
                                recordLastTarget(LastSearchedTarget.Vehicle(vehicleNo.trim()))
                                isRouteActiveInLive = false
                                isRouteListOpen = false
                                isBusDetailOpen = false
                                vehicleViewModel.updateSearchQuery(vehicleNo)
                                vehicleViewModel.searchVehicle(vehicleNo)
                            },
                            onListModeChange = { listOpen ->
                                isRouteListOpen = listOpen
                            }
                        )
                    }

                    else -> {
                        VehicleTrackingScreen(
                            viewModel = vehicleViewModel,
                            onOpenSearch = { isSearchOpen = true },
                            onOpenSettings = onOpenSettings,
                            onSaveBus = { vehicle ->
                                saveBusToPresets(
                                    vehicle = vehicle,
                                    presetsRepository = presetsRepository,
                                    onMessage = { message ->
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(message)
                                        }
                                    }
                                )
                            },
                            onShowDetailChange = { show ->
                                isBusDetailOpen = show
                            },
                            lastSearchedTarget = lastSearchedTarget,
                            recentRoutes = routeState.recentSearches,
                            onTrackLastSearched = { target ->
                                recordLastTarget(target)
                                when (target) {
                                    is LastSearchedTarget.Vehicle -> {
                                        isRouteActiveInLive = false
                                        isRouteListOpen = false
                                        isBusDetailOpen = false
                                        vehicleViewModel.updateSearchQuery(target.query)
                                        vehicleViewModel.searchVehicle(target.query)
                                    }
                                    is LastSearchedTarget.Route -> {
                                        isRouteActiveInLive = true
                                        isRouteListOpen = false
                                        isBusDetailOpen = false
                                        routeViewModel.updateSearchQuery(target.routeNo)
                                        if (target.routeParentId != null) {
                                            routeViewModel.selectRoute(RouteSearchItem(target.routeNo, target.routeParentId))
                                        } else {
                                            routeViewModel.searchRoute(target.routeNo)
                                        }
                                    }
                                }
                            },
                            onSelectRecentRoute = { recent ->
                                recordLastTarget(LastSearchedTarget.Route(recent.routeNo, recent.routeParentId))
                                isRouteActiveInLive = true
                                isRouteListOpen = false
                                isBusDetailOpen = false
                                routeViewModel.selectRecentRoute(recent)
                            },
                            onSelectPlateTarget = { plate ->
                                recordLastTarget(LastSearchedTarget.Vehicle(plate.trim()))
                            }
                        )
                    }
                }
            }

            NammaTab.PLAN -> {
                JourneyPlannerScreen(
                    viewModel = plannerViewModel,
                    onTrackRoute = { target ->
                        val trimmed = target.trim()
                        if (trimmed.isNotEmpty()) {
                            selectedTab = NammaTab.LIVE
                            isSearchOpen = false
                            isBusDetailOpen = false
                            if (isLikelyVehicleTarget(trimmed)) {
                                recordLastTarget(LastSearchedTarget.Vehicle(trimmed))
                                isRouteActiveInLive = false
                                isRouteListOpen = false
                                vehicleViewModel.updateSearchQuery(trimmed)
                                vehicleViewModel.searchVehicle(trimmed)
                            } else {
                                recordLastTarget(LastSearchedTarget.Route(trimmed, null))
                                isRouteActiveInLive = true
                                isRouteListOpen = false
                                routeViewModel.updateSearchQuery(trimmed)
                                routeViewModel.searchRoute(trimmed)
                            }
                        }
                    },
                    onDetailVisibilityChange = { open -> isJourneyDetailOpen = open }
                )
            }

            NammaTab.SAVED -> {
                PresetsScreen(
                    viewModel = presetsViewModel,
                    snackbarHostState = snackbarHostState,
                    onApplyJourney = { origin, destination ->
                        selectedTab = NammaTab.PLAN
                        isSearchOpen = false
                        isBusDetailOpen = false
                        plannerViewModel.selectRecentJourney(origin to destination)
                    },
                    onApplyRoute = { route ->
                        recordLastTarget(LastSearchedTarget.Route(route.routeNo, route.routeParentId))
                        selectedTab = NammaTab.LIVE
                        isSearchOpen = false
                        isBusDetailOpen = false
                        isRouteActiveInLive = true
                        isRouteListOpen = false
                        val parentId = route.routeParentId
                        routeViewModel.updateSearchQuery(route.routeNo)
                        if (parentId != null) {
                            routeViewModel.selectRoute(RouteSearchItem(route.routeNo, parentId))
                        } else {
                            routeViewModel.searchRoute(route.routeNo)
                        }
                    },
                    onApplyVehicle = { regNo ->
                        recordLastTarget(LastSearchedTarget.Vehicle(regNo.trim()))
                        selectedTab = NammaTab.LIVE
                        isSearchOpen = false
                        isBusDetailOpen = false
                        isRouteActiveInLive = false
                        isRouteListOpen = false
                        vehicleViewModel.updateSearchQuery(regNo)
                        vehicleViewModel.searchVehicle(regNo)
                    }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (showPillNav) 100.dp else 24.dp
                )
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(16.dp),
                containerColor = NammaTheme.colors.surface2,
                contentColor = NammaTheme.colors.text,
                actionColor = NammaTheme.colors.accentText
            )
        }

        if (showPillNav) {
            FloatingPillNav(
                selectedTab = selectedTab,
                onTabSelected = { tab ->
                    if (tab != selectedTab) {
                        selectedTab = tab
                        if (tab != NammaTab.LIVE) {
                            isSearchOpen = false
                        }
                        if (tab != NammaTab.PLAN) {
                            isJourneyDetailOpen = false
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp)
            )
        }
    }
}

private fun saveBusToPresets(
    vehicle: VehicleItem,
    presetsRepository: PresetsRepository,
    onMessage: (String) -> Unit
) {
    val regNo = vehicle.vehicleRegNo?.trim()?.takeIf { it.isNotEmpty() }
        ?: vehicle.vehicleId?.toString()
        ?: return
    val normalizedTarget = regNo.replace("-", "").replace(" ", "").uppercase()
    val existingPreset = presetsRepository.presets.value.firstOrNull { preset ->
        preset.vehicles.any {
            it.trim().replace("-", "").replace(" ", "").uppercase() == normalizedTarget
        }
    }
    if (existingPreset != null) {
        if (!existingPreset.pinned) {
            presetsRepository.setPinned(existingPreset.id, true)
            onMessage("Pinned $regNo to Saved")
        } else {
            onMessage("$regNo is already saved")
        }
    } else {
        presetsRepository.upsert(
            PresetItem(
                id = UUID.randomUUID().toString(),
                name = regNo.uppercase(),
                createdAt = System.currentTimeMillis(),
                vehicles = listOf(regNo.uppercase()),
                pinned = true
            )
        )
        onMessage("Saved $regNo")
    }
}

private fun isLikelyVehicleTarget(raw: String): Boolean {
    val clean = raw.trim().uppercase().replace("-", "").replace(" ", "")
    if (clean.isEmpty()) return false
    if (Regex("^KA\\d{2}[A-Z]{1,3}\\d{1,4}$").matches(clean)) return true
    if (clean.length >= 4 && clean.all { it.isDigit() }) return true
    return false
}

private const val UI_STATE_PREFS = "bmtc_ui_state"
private const val KEY_LAST_TARGET_TYPE = "last_target_type"
private const val KEY_LAST_TARGET_LABEL = "last_target_label"
private const val KEY_LAST_TARGET_PARENT_ID = "last_target_parent_id"

private fun loadLastSearchedTarget(context: Context): LastSearchedTarget? {
    val prefs = context.getSharedPreferences(UI_STATE_PREFS, Context.MODE_PRIVATE)
    val type = prefs.getString(KEY_LAST_TARGET_TYPE, null) ?: return null
    val label = prefs.getString(KEY_LAST_TARGET_LABEL, null)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return when (type) {
        "route" -> {
            val parentId = prefs.getInt(KEY_LAST_TARGET_PARENT_ID, -1).takeIf { it > 0 }
            LastSearchedTarget.Route(label, parentId)
        }
        "vehicle" -> LastSearchedTarget.Vehicle(label)
        else -> null
    }
}

private fun saveLastSearchedTarget(context: Context, target: LastSearchedTarget) {
    val prefs = context.getSharedPreferences(UI_STATE_PREFS, Context.MODE_PRIVATE)
    prefs.edit().apply {
        when (target) {
            is LastSearchedTarget.Route -> {
                putString(KEY_LAST_TARGET_TYPE, "route")
                putString(KEY_LAST_TARGET_LABEL, target.routeNo)
                putInt(KEY_LAST_TARGET_PARENT_ID, target.routeParentId ?: -1)
            }
            is LastSearchedTarget.Vehicle -> {
                putString(KEY_LAST_TARGET_TYPE, "vehicle")
                putString(KEY_LAST_TARGET_LABEL, target.query)
                remove(KEY_LAST_TARGET_PARENT_ID)
            }
        }
        apply()
    }
}
