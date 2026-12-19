package vasuki.nammabmtc.ui.presets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vasuki.nammabmtc.data.model.PresetItem
import vasuki.nammabmtc.data.sync.PrefetchOutcome
import vasuki.nammabmtc.data.sync.PrefetchRunStatus
import vasuki.nammabmtc.data.sync.SyncScheduleState
import vasuki.nammabmtc.ui.components.CircleIconButton
import vasuki.nammabmtc.ui.components.NammaBottomSheet
import vasuki.nammabmtc.ui.components.PrimaryButton
import vasuki.nammabmtc.ui.components.SecondaryButton
import vasuki.nammabmtc.ui.components.SegmentedControl
import vasuki.nammabmtc.ui.components.ToggleRow
import vasuki.nammabmtc.ui.theme.NammaTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrefetchScheduleSheet(
    scheduleState: SyncScheduleState,
    lastRunStatus: PrefetchRunStatus,
    isImmediateSyncRunning: Boolean,
    presets: List<PresetItem>,
    hasPrefetchTargets: (PresetItem) -> Boolean,
    computeNextRunDelayMillis: (Int, Int) -> Long,
    onRunNow: () -> Unit,
    onSave: (Boolean, Int, Int, Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val eligiblePresets = remember(presets) { presets.filter(hasPrefetchTargets) }
    val eligibleIds = remember(eligiblePresets) { eligiblePresets.map { it.id }.toSet() }
    val initialSelectedIds = remember(scheduleState.presetIds, eligibleIds) {
        scheduleState.presetIds.intersect(eligibleIds)
    }
    val journeyOnlyCount = presets.size - eligiblePresets.size

    var scheduleEnabled by remember(scheduleState.enabled) { mutableStateOf(scheduleState.enabled) }
    var selectedHour by remember(scheduleState.hour) { mutableIntStateOf(scheduleState.hour) }
    var selectedMinute by remember(scheduleState.minute) { mutableIntStateOf(scheduleState.minute) }
    var selectedPresetIds by remember(initialSelectedIds) { mutableStateOf(initialSelectedIds) }

    val isPm = selectedHour >= 12
    val hour12 = when (val h = selectedHour % 12) {
        0 -> 12
        else -> h
    }
    val formattedTime = String.format(
        Locale.US,
        "%d:%02d %s",
        hour12,
        selectedMinute,
        if (isPm) "PM" else "AM"
    )
    val nextDelayMillis = computeNextRunDelayMillis(selectedHour, selectedMinute)
    val nextRunAtMillis = System.currentTimeMillis() + nextDelayMillis
    val nextDayLabel = if (isSameCalendarDay(nextRunAtMillis, System.currentTimeMillis())) "Today" else "Tomorrow"
    val countdownHours = nextDelayMillis / (1000 * 60 * 60)
    val countdownMinutes = (nextDelayMillis / (1000 * 60)) % 60
    val canSave = !scheduleEnabled || selectedPresetIds.isNotEmpty()
    val hasChanges = scheduleEnabled != scheduleState.enabled ||
        selectedHour != scheduleState.hour ||
        selectedMinute != scheduleState.minute ||
        selectedPresetIds != initialSelectedIds
    val hasAnyRunNowTarget = selectedPresetIds.isNotEmpty() || eligiblePresets.any { it.pinned }

    val onToggleEnabled: (Boolean) -> Unit = { next ->
        scheduleEnabled = next
        if (next && selectedPresetIds.isEmpty() && eligiblePresets.isNotEmpty()) {
            val pinnedEligible = eligiblePresets.filter { it.pinned }.map { it.id }.toSet()
            selectedPresetIds = pinnedEligible.ifEmpty { eligibleIds }
        }
    }

    NammaBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth()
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
                        text = "Daily prefetch",
                        style = NammaTheme.typography.title,
                        color = NammaTheme.colors.text
                    )
                    Text(
                        text = "Pre-download routes and buses before peak hours",
                        style = NammaTheme.typography.caption,
                        color = NammaTheme.colors.muted
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                CircleIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close",
                    onClick = onDismiss
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ToggleRow(
                    label = "Scheduled prefetch",
                    subtitle = if (scheduleEnabled) {
                        "Runs automatically every day"
                    } else {
                        "Turn on to sync on a daily schedule"
                    },
                    checked = scheduleEnabled,
                    onCheckedChange = onToggleEnabled,
                    insideCard = true
                )

                if (scheduleEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircleIconButton(
                                icon = Icons.Default.Remove,
                                contentDescription = "Decrease hour",
                                onClick = { selectedHour = (selectedHour - 1 + 24) % 24 }
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = String.format(Locale.US, "%02d", hour12),
                                style = NammaTheme.typography.titleL,
                                color = NammaTheme.colors.text
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            CircleIconButton(
                                icon = Icons.Default.Add,
                                contentDescription = "Increase hour",
                                onClick = { selectedHour = (selectedHour + 1) % 24 }
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = ":",
                                style = NammaTheme.typography.titleL,
                                color = NammaTheme.colors.text
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            CircleIconButton(
                                icon = Icons.Default.Remove,
                                contentDescription = "Decrease minute",
                                onClick = { selectedMinute = (selectedMinute - 5 + 60) % 60 }
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = String.format(Locale.US, "%02d", selectedMinute),
                                style = NammaTheme.typography.titleL,
                                color = NammaTheme.colors.text
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            CircleIconButton(
                                icon = Icons.Default.Add,
                                contentDescription = "Increase minute",
                                onClick = { selectedMinute = (selectedMinute + 5) % 60 }
                            )
                        }

                        SegmentedControl(
                            options = listOf("AM", "PM"),
                            selectedOption = if (isPm) "PM" else "AM",
                            onOptionSelected = { period ->
                                if (period == "AM" && selectedHour >= 12) {
                                    selectedHour -= 12
                                } else if (period == "PM" && selectedHour < 12) {
                                    selectedHour += 12
                                }
                            },
                            optionLabel = { it }
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PRESETS",
                                style = NammaTheme.typography.overline,
                                color = NammaTheme.colors.muted
                            )
                            if (eligiblePresets.isNotEmpty()) {
                                val allSelected = selectedPresetIds.size == eligiblePresets.size
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(
                                            role = Role.Button,
                                            onClick = {
                                                selectedPresetIds = if (allSelected) emptySet() else eligibleIds
                                            }
                                        )
                                        .padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Text(
                                        text = if (allSelected) "Clear all" else "Select all",
                                        style = NammaTheme.typography.body,
                                        color = NammaTheme.colors.accentText
                                    )
                                }
                            }
                        }

                        if (eligiblePresets.isEmpty()) {
                            Text(
                                text = "No presets with routes or buses yet. Add a route or vehicle number to a preset to schedule daily prefetch.",
                                style = NammaTheme.typography.caption,
                                color = NammaTheme.colors.muted
                            )
                        } else {
                            eligiblePresets.forEach { preset ->
                                val isChecked = preset.id in selectedPresetIds
                                PresetChecklistRow(
                                    name = preset.name,
                                    summary = routeAndVehicleSummary(preset),
                                    checked = isChecked,
                                    onToggle = {
                                        selectedPresetIds = if (isChecked) {
                                            selectedPresetIds - preset.id
                                        } else {
                                            selectedPresetIds + preset.id
                                        }
                                    }
                                )
                            }

                            if (selectedPresetIds.isEmpty()) {
                                Text(
                                    text = "Select at least one preset to enable scheduled prefetch.",
                                    style = NammaTheme.typography.caption,
                                    color = NammaTheme.colors.muted
                                )
                            }
                        }

                        if (journeyOnlyCount > 0) {
                            Text(
                                text = "$journeyOnlyCount journey-only preset${if (journeyOnlyCount == 1) "" else "s"} excluded (live-only)",
                                style = NammaTheme.typography.caption,
                                color = NammaTheme.colors.muted
                            )
                        }
                    }
                }

                LastRunStatusRow(
                    lastRunStatus = lastRunStatus,
                    isRunning = isImmediateSyncRunning
                )

                if (scheduleEnabled) {
                    Text(
                        text = "Next run: $nextDayLabel at $formattedTime (in ${countdownHours}h ${countdownMinutes}m)",
                        style = NammaTheme.typography.caption,
                        color = NammaTheme.colors.muted
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (hasChanges) {
                SecondaryButton(
                    text = "Save schedule",
                    onClick = {
                        onSave(scheduleEnabled, selectedHour, selectedMinute, selectedPresetIds)
                    },
                    enabled = canSave,
                    showBorder = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            PrimaryButton(
                text = if (isImmediateSyncRunning) "Prefetching..." else "Prefetch now",
                onClick = onRunNow,
                enabled = hasAnyRunNowTarget && !isImmediateSyncRunning,
                loading = isImmediateSyncRunning,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PresetChecklistRow(
    name: String,
    summary: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .clickable(role = Role.Checkbox, onClick = onToggle),
        shape = shape,
        color = NammaTheme.colors.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (checked) NammaTheme.colors.borderStrong else NammaTheme.colors.border
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (checked) NammaTheme.colors.accent else NammaTheme.colors.surface2)
                    .then(
                        if (!checked) {
                            Modifier.border(1.5.dp, NammaTheme.colors.borderStrong, RoundedCornerShape(6.dp))
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (checked) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = NammaTheme.colors.onAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Text(
                text = name,
                style = NammaTheme.typography.body,
                color = NammaTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = summary,
                style = NammaTheme.typography.caption,
                color = NammaTheme.colors.muted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LastRunStatusRow(
    lastRunStatus: PrefetchRunStatus,
    isRunning: Boolean
) {
    val (statusTitle, isSuccess) = when {
        isRunning -> "Prefetch in progress" to true
        lastRunStatus.outcome == PrefetchOutcome.SUCCESS -> "Last prefetch succeeded" to true
        lastRunStatus.outcome == PrefetchOutcome.PARTIAL -> "Last prefetch partially synced" to false
        lastRunStatus.outcome == PrefetchOutcome.FAILED -> "Last prefetch failed" to false
        lastRunStatus.outcome == PrefetchOutcome.SKIPPED -> "Last prefetch skipped" to false
        else -> "No prefetch runs yet" to false
    }

    val detailText = when {
        isRunning -> "Downloading selected routes and buses..."
        lastRunStatus.timestampMillis > 0L -> {
            val timeLabel = formatRelativeTimestamp(lastRunStatus.timestampMillis)
            if (lastRunStatus.message.isNotBlank()) {
                "$timeLabel · ${lastRunStatus.message}"
            } else {
                timeLabel
            }
        }
        else -> "Run now to cache offline snapshots immediately"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when {
            isRunning -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = NammaTheme.colors.accentText,
                    strokeWidth = 2.dp
                )
            }
            isSuccess -> {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = NammaTheme.colors.accentText,
                    modifier = Modifier.size(18.dp)
                )
            }
            lastRunStatus.outcome == PrefetchOutcome.NEVER -> {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = NammaTheme.colors.muted,
                    modifier = Modifier.size(18.dp)
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = NammaTheme.colors.muted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = statusTitle,
                style = NammaTheme.typography.body,
                color = NammaTheme.colors.text
            )
            Text(
                text = detailText,
                style = NammaTheme.typography.caption,
                color = NammaTheme.colors.muted
            )
        }
    }
}

private fun routeAndVehicleSummary(item: PresetItem): String {
    val parts = mutableListOf<String>()
    if (item.routes.isNotEmpty()) {
        parts.add("${item.routes.size} route${if (item.routes.size == 1) "" else "s"}")
    }
    if (item.vehicles.isNotEmpty()) {
        parts.add("${item.vehicles.size} bus${if (item.vehicles.size == 1) "" else "es"}")
    }
    return parts.joinToString(" · ")
}

private fun isSameCalendarDay(aMillis: Long, bMillis: Long): Boolean {
    val calA = Calendar.getInstance().apply { timeInMillis = aMillis }
    val calB = Calendar.getInstance().apply { timeInMillis = bMillis }
    return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
        calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
}

fun formatRelativeTimestamp(timestampMillis: Long): String {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = timestampMillis }
    val timeStr = SimpleDateFormat("h:mm a", Locale.US).format(Date(timestampMillis))
    if (now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
    ) {
        return "Today, $timeStr"
    }
    val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (yesterday.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
        yesterday.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
    ) {
        return "Yesterday, $timeStr"
    }
    val dateStr = SimpleDateFormat("MMM dd", Locale.US).format(Date(timestampMillis))
    return "$dateStr, $timeStr"
}
