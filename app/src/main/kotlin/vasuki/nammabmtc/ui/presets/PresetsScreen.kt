package vasuki.nammabmtc.ui.presets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vasuki.nammabmtc.data.model.PresetItem
import vasuki.nammabmtc.data.model.PresetRoute
import vasuki.nammabmtc.data.sync.SyncScheduleState
import vasuki.nammabmtc.ui.components.BadgeKind
import vasuki.nammabmtc.ui.components.CircleIconButton
import vasuki.nammabmtc.ui.components.EmptyState
import vasuki.nammabmtc.ui.components.NammaCard
import vasuki.nammabmtc.ui.components.NammaChip
import vasuki.nammabmtc.ui.components.NammaSwitch
import vasuki.nammabmtc.ui.components.PrimaryButton
import vasuki.nammabmtc.ui.components.StatusBadge
import vasuki.nammabmtc.ui.theme.NammaTheme
import java.util.Locale

@Composable
fun PresetsScreen(
    viewModel: PresetsViewModel,
    snackbarHostState: SnackbarHostState,
    onApplyJourney: (String, String) -> Unit,
    onApplyRoute: (PresetRoute) -> Unit,
    onApplyVehicle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val presets by viewModel.presets.collectAsState()
    val editState by viewModel.editState.collectAsState()
    val snapshotTimestamps by viewModel.snapshotTimestamps.collectAsState()
    val isSyncingMap by viewModel.isSyncing.collectAsState()
    val scheduleState by viewModel.scheduleState.collectAsState()
    val lastRunStatus by viewModel.lastRunStatus.collectAsState()
    val isImmediateSyncRunning by viewModel.isImmediateSyncRunning.collectAsState()
    val scope = rememberCoroutineScope()
    var showScheduleSheet by remember { mutableStateOf(false) }
    val isAnySyncing = isSyncingMap.values.any { it }

    val sortedPresets = remember(presets) {
        presets.sortedWith(
            compareByDescending<PresetItem> { it.pinned }.thenByDescending { it.createdAt }
        )
    }

    val eligiblePresetIds = remember(presets) {
        presets.filter(viewModel::hasPrefetchTargets).map { it.id }.toSet()
    }

    val onToggleScheduleFromCard: (Boolean) -> Unit = { enabled ->
        if (!enabled) {
            viewModel.setSchedule(false, scheduleState.hour, scheduleState.minute, scheduleState.presetIds)
        } else {
            val selected = scheduleState.presetIds.intersect(eligiblePresetIds).ifEmpty {
                presets.filter { it.pinned && viewModel.hasPrefetchTargets(it) }
                    .map { it.id }
                    .toSet()
                    .ifEmpty { eligiblePresetIds }
            }
            if (selected.isEmpty()) {
                showScheduleSheet = true
            } else {
                viewModel.setSchedule(true, scheduleState.hour, scheduleState.minute, selected)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.syncMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NammaTheme.colors.ink)
            .statusBarsPadding()
    ) {
        SavedTopBar(
            isAnySyncing = isAnySyncing,
            onSyncAllPinned = viewModel::syncAllPinnedPresets,
            onNewPreset = viewModel::startNewPreset
        )

        if (sortedPresets.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EmptyState(
                    icon = Icons.Outlined.BookmarkBorder,
                    title = "No saved presets",
                    caption = "Save a journey, route or bus for one-tap tracking and offline snapshots.",
                    actionLabel = "New preset",
                    actionIcon = Icons.Default.Add,
                    onAction = viewModel::startNewPreset
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 96.dp)
            ) {
                DailyPrefetchCard(
                    scheduleState = scheduleState,
                    onOpenSchedule = { showScheduleSheet = true },
                    onToggleEnabled = onToggleScheduleFromCard
                )
            }
        } else {
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 96.dp + navBarBottom
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sortedPresets, key = { it.id }) { item ->
                    val isSyncing = isSyncingMap[item.id] == true
                    val snapshotTimestamp = snapshotTimestamps[item.id]
                    val hasTargets = viewModel.hasPrefetchTargets(item)
                    PresetCard(
                        item = item,
                        isSyncing = isSyncing,
                        snapshotTimestamp = snapshotTimestamp,
                        canDownload = hasTargets,
                        onDownload = { viewModel.downloadPreset(item) },
                        onApplyJourney = onApplyJourney,
                        onApplyRoute = onApplyRoute,
                        onApplyVehicle = onApplyVehicle,
                        onToggleCollapse = { viewModel.toggleCollapsed(item.id) },
                        onTogglePin = { viewModel.togglePinned(item.id) },
                        onEdit = { viewModel.startEdit(item) },
                        onDelete = {
                            val removed = viewModel.removePreset(item.id)
                            if (removed != null) {
                                scope.showPresetRemovedSnackbar(snackbarHostState) {
                                    viewModel.restorePreset(removed)
                                }
                            }
                        }
                    )
                }

                item(key = "daily_prefetch_card") {
                    DailyPrefetchCard(
                        scheduleState = scheduleState,
                        onOpenSchedule = { showScheduleSheet = true },
                        onToggleEnabled = onToggleScheduleFromCard
                    )
                }
            }
        }
    }

    if (editState != null) {
        PresetEditSheet(
            viewModel = viewModel,
            snackbarHostState = snackbarHostState,
            onSave = {
                if (viewModel.savePreset()) {
                    scope.showPresetSavedSnackbar(snackbarHostState, "Preset saved")
                }
            },
            onDismiss = viewModel::dismissEdit
        )
    }

    if (showScheduleSheet) {
        PrefetchScheduleSheet(
            scheduleState = scheduleState,
            lastRunStatus = lastRunStatus,
            isImmediateSyncRunning = isImmediateSyncRunning,
            presets = presets,
            hasPrefetchTargets = viewModel::hasPrefetchTargets,
            computeNextRunDelayMillis = viewModel::computeNextRunDelayMillis,
            onRunNow = {
                viewModel.triggerImmediateSync()
                scope.showPresetSavedSnackbar(snackbarHostState, "Prefetch started in background")
            },
            onSave = { enabled, hour, minute, selectedIds ->
                viewModel.setSchedule(enabled, hour, minute, selectedIds)
                showScheduleSheet = false
                val msg = if (enabled) {
                    "Daily prefetch set for ${formatTime12h(hour, minute)}"
                } else {
                    "Daily prefetch disabled"
                }
                scope.showPresetSavedSnackbar(snackbarHostState, msg)
            },
            onDismiss = { showScheduleSheet = false }
        )
    }
}

@Composable
private fun SavedTopBar(
    isAnySyncing: Boolean,
    onSyncAllPinned: () -> Unit,
    onNewPreset: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Saved",
            style = NammaTheme.typography.titleL,
            color = NammaTheme.colors.text
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isAnySyncing) {
                Surface(
                    modifier = Modifier.size(44.dp),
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
                    contentDescription = "Sync all pinned presets",
                    onClick = onSyncAllPinned
                )
            }
            CircleIconButton(
                icon = Icons.Default.Add,
                contentDescription = "New preset",
                onClick = onNewPreset
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetCard(
    item: PresetItem,
    isSyncing: Boolean,
    snapshotTimestamp: Long?,
    canDownload: Boolean,
    onDownload: () -> Unit,
    onApplyJourney: (String, String) -> Unit,
    onApplyRoute: (PresetRoute) -> Unit,
    onApplyVehicle: (String) -> Unit,
    onToggleCollapse: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val hasJourney = item.originName != null && item.destinationName != null
    val dataRows = (if (hasJourney) 1 else 0) + item.routes.size + item.vehicles.size
    val isCollapsible = dataRows > 1
    val isExpanded = !item.collapsed || !isCollapsible
    var menuExpanded by remember { mutableStateOf(false) }

    val subtitleText = if (hasJourney) {
        "${item.originName} → ${item.destinationName}"
    } else {
        summaryLabel(item)
    }

    val trackNowAction: () -> Unit = {
        when {
            hasJourney -> onApplyJourney(item.originName.orEmpty(), item.destinationName.orEmpty())
            item.routes.isNotEmpty() -> onApplyRoute(item.routes.first())
            item.vehicles.isNotEmpty() -> onApplyVehicle(item.vehicles.first())
            else -> onEdit()
        }
    }

    NammaCard(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(item.id) {
                detectTapGestures(onLongPress = { onTogglePin() })
            }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (isCollapsible) {
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(role = Role.Button, onClick = onToggleCollapse)
                            } else {
                                Modifier
                            }
                        )
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = item.name,
                            style = NammaTheme.typography.title,
                            color = NammaTheme.colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.pinned) {
                            StatusBadge(kind = BadgeKind.PINNED)
                        }
                    }

                    Text(
                        text = subtitleText,
                        style = NammaTheme.typography.caption,
                        color = NammaTheme.colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isCollapsible) {
                    IconButton(
                        onClick = onToggleCollapse,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse preset" else "Expand preset",
                            tint = NammaTheme.colors.muted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Preset actions",
                            tint = NammaTheme.colors.muted,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = NammaTheme.colors.surface2,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, NammaTheme.colors.border)
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (item.pinned) "Unpin preset" else "Pin preset",
                                    style = NammaTheme.typography.bodyRegular
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.PushPin,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = MenuDefaults.itemColors(
                                textColor = NammaTheme.colors.text,
                                leadingIconColor = if (item.pinned) NammaTheme.colors.accentText else NammaTheme.colors.muted
                            ),
                            onClick = {
                                menuExpanded = false
                                onTogglePin()
                            }
                        )

                        if (canDownload) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (snapshotTimestamp != null) "Refresh offline" else "Download offline",
                                        style = NammaTheme.typography.bodyRegular
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = MenuDefaults.itemColors(
                                    textColor = NammaTheme.colors.text,
                                    leadingIconColor = NammaTheme.colors.muted
                                ),
                                onClick = {
                                    menuExpanded = false
                                    onDownload()
                                }
                            )
                        }

                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Edit preset",
                                    style = NammaTheme.typography.bodyRegular
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = MenuDefaults.itemColors(
                                textColor = NammaTheme.colors.text,
                                leadingIconColor = NammaTheme.colors.muted
                            ),
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )

                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Delete preset",
                                    style = NammaTheme.typography.bodyRegular
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = MenuDefaults.itemColors(
                                textColor = NammaTheme.colors.text,
                                leadingIconColor = NammaTheme.colors.muted
                            ),
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (item.routes.isNotEmpty() || item.vehicles.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            item.routes.forEach { route ->
                                NammaChip(
                                    label = route.routeNo,
                                    onClick = { onApplyRoute(route) }
                                )
                            }
                            item.vehicles.forEach { regNo ->
                                NammaChip(
                                    label = regNo,
                                    onClick = { onApplyVehicle(regNo) }
                                )
                            }
                        }
                    } else if (!hasJourney) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Nothing added yet. Tap edit to add a journey, route, or bus.",
                            style = NammaTheme.typography.caption,
                            color = NammaTheme.colors.muted
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PrimaryButton(
                            text = if (hasJourney || canDownload) "Track now" else "Edit preset",
                            onClick = trackNowAction,
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )

                        Row(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    enabled = !isSyncing,
                                    role = Role.Button,
                                    onClick = onDownload
                                )
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            when {
                                isSyncing -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = NammaTheme.colors.accentText,
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = "Syncing...",
                                        style = NammaTheme.typography.caption,
                                        color = NammaTheme.colors.accentText,
                                        maxLines = 1
                                    )
                                }
                                snapshotTimestamp != null -> {
                                    Icon(
                                        imageVector = Icons.Outlined.FileDownload,
                                        contentDescription = "Refresh offline snapshot",
                                        tint = NammaTheme.colors.muted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = formatOfflineAge(snapshotTimestamp),
                                        style = NammaTheme.typography.caption,
                                        color = NammaTheme.colors.muted,
                                        maxLines = 1
                                    )
                                }
                                canDownload -> {
                                    Icon(
                                        imageVector = Icons.Outlined.FileDownload,
                                        contentDescription = "Download offline snapshot",
                                        tint = NammaTheme.colors.muted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Save offline",
                                        style = NammaTheme.typography.caption,
                                        color = NammaTheme.colors.muted,
                                        maxLines = 1
                                    )
                                }
                                else -> {
                                    Text(
                                        text = "Live only",
                                        style = NammaTheme.typography.caption,
                                        color = NammaTheme.colors.muted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyPrefetchCard(
    scheduleState: SyncScheduleState,
    onOpenSchedule: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit
) {
    val subtitle = if (scheduleState.enabled) {
        "${formatTime12h(scheduleState.hour, scheduleState.minute)} · saves offline snapshots"
    } else {
        "Off · tap to schedule offline snapshots"
    }

    NammaCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpenSchedule
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.FileDownload,
                contentDescription = null,
                tint = if (scheduleState.enabled) NammaTheme.colors.accentText else NammaTheme.colors.muted,
                modifier = Modifier.size(20.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Daily prefetch",
                    style = NammaTheme.typography.body,
                    color = NammaTheme.colors.text
                )
                Text(
                    text = subtitle,
                    style = NammaTheme.typography.caption,
                    color = NammaTheme.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            NammaSwitch(
                checked = scheduleState.enabled,
                onCheckedChange = onToggleEnabled
            )
        }
    }
}

private fun summaryLabel(item: PresetItem): String {
    val parts = mutableListOf<String>()
    if (item.originName != null && item.destinationName != null) {
        parts.add("journey")
    }
    if (item.routes.isNotEmpty()) {
        parts.add("${item.routes.size} route${if (item.routes.size == 1) "" else "s"}")
    }
    if (item.vehicles.isNotEmpty()) {
        parts.add("${item.vehicles.size} bus${if (item.vehicles.size == 1) "" else "es"}")
    }
    return if (parts.isEmpty()) "Empty preset" else parts.joinToString(" · ")
}

private fun formatOfflineAge(timestampMillis: Long): String {
    val diffMillis = (System.currentTimeMillis() - timestampMillis).coerceAtLeast(0L)
    val age = when {
        diffMillis < 60_000L -> "just now"
        diffMillis < 3_600_000L -> "${diffMillis / 60_000L} m ago"
        diffMillis < 86_400_000L -> "${diffMillis / 3_600_000L} h ago"
        else -> "${diffMillis / 86_400_000L} d ago"
    }
    return "Offline · $age"
}

private fun formatTime12h(hour: Int, minute: Int): String {
    val isPm = hour >= 12
    val h12 = when (val h = hour % 12) {
        0 -> 12
        else -> h
    }
    return String.format(Locale.US, "%d:%02d %s", h12, minute, if (isPm) "PM" else "AM")
}
