package vasuki.nammabmtc.ui.presets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vasuki.nammabmtc.data.model.StopSearchItem
import vasuki.nammabmtc.ui.components.CircleIconButton
import vasuki.nammabmtc.ui.components.NammaBottomSheet
import vasuki.nammabmtc.ui.components.NammaChip
import vasuki.nammabmtc.ui.components.NammaTextField
import vasuki.nammabmtc.ui.components.PrimaryButton
import vasuki.nammabmtc.ui.components.SecondaryButton
import vasuki.nammabmtc.ui.theme.NammaTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PresetEditSheet(
    viewModel: PresetsViewModel,
    @Suppress("UNUSED_PARAMETER")
    snackbarHostState: SnackbarHostState,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val state = viewModel.editState.collectAsState().value ?: return
    val isEditing = state.editingId != null
    val hasJourney = state.originQuery.isNotBlank() && state.destinationQuery.isNotBlank()
    val partialJourney = state.originQuery.isNotBlank() != state.destinationQuery.isNotBlank()
    val trimmedRouteQuery = state.routeQuery.trim()
    val showManualRouteOption = trimmedRouteQuery.isNotEmpty() &&
        state.routeResults.none { it.routeNo.equals(trimmedRouteQuery, ignoreCase = true) } &&
        state.selectedRoutes.none { it.routeNo.equals(trimmedRouteQuery, ignoreCase = true) }

    NammaBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEditing) "Edit preset" else "New preset",
                    style = NammaTheme.typography.title,
                    color = NammaTheme.colors.text
                )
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
                    .verticalScroll(rememberScrollState())
            ) {
                SectionOverline("PRESET NAME")
                Spacer(modifier = Modifier.height(6.dp))
                NammaTextField(
                    value = state.name,
                    onValueChange = viewModel::updateName,
                    placeholder = "e.g. Daily Commute",
                    onClear = { viewModel.updateName("") },
                    clearContentDescription = "Clear preset name",
                    imeAction = ImeAction.Next
                )

                Spacer(modifier = Modifier.height(16.dp))

                SectionOverline("JOURNEY PLANNER")
                Spacer(modifier = Modifier.height(6.dp))
                NammaTextField(
                    value = state.originQuery,
                    onValueChange = viewModel::updateOriginQuery,
                    placeholder = "Origin stop",
                    onClear = { viewModel.updateOriginQuery("") },
                    clearContentDescription = "Clear origin stop",
                    imeAction = ImeAction.Next
                )
                if (state.originQuery.trim().length >= 2 && state.isSearchingOrigin && state.originSuggestions.isEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Searching stops...",
                        style = NammaTheme.typography.caption,
                        color = NammaTheme.colors.muted
                    )
                }
                if (state.originSuggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    StopSuggestionList(
                        stops = state.originSuggestions,
                        onSelect = viewModel::selectOrigin
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                NammaTextField(
                    value = state.destinationQuery,
                    onValueChange = viewModel::updateDestinationQuery,
                    placeholder = "Destination stop",
                    onClear = { viewModel.updateDestinationQuery("") },
                    clearContentDescription = "Clear destination stop",
                    imeAction = ImeAction.Next
                )
                if (state.destinationQuery.trim().length >= 2 && state.isSearchingDestination && state.destinationSuggestions.isEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Searching stops...",
                        style = NammaTheme.typography.caption,
                        color = NammaTheme.colors.muted
                    )
                }
                if (state.destinationSuggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    StopSuggestionList(
                        stops = state.destinationSuggestions,
                        onSelect = viewModel::selectDestination
                    )
                }
                if (partialJourney && !hasJourney) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Add both stops to save the journey.",
                        style = NammaTheme.typography.caption,
                        color = NammaTheme.colors.muted
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                SectionOverline("ROUTE NUMBERS")
                Spacer(modifier = Modifier.height(6.dp))
                NammaTextField(
                    value = state.routeQuery,
                    onValueChange = viewModel::updateRouteQuery,
                    placeholder = "Search route number",
                    onClear = { viewModel.updateRouteQuery("") },
                    clearContentDescription = "Clear route search",
                    imeAction = ImeAction.Done,
                    onImeAction = { viewModel.addRouteManual() }
                )
                if (trimmedRouteQuery.length >= 2 && state.isSearchingRoutes && state.routeResults.isEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Searching routes...",
                        style = NammaTheme.typography.caption,
                        color = NammaTheme.colors.muted
                    )
                }
                if (state.routeResults.isNotEmpty() || showManualRouteOption) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.routeResults.forEach { route ->
                            SuggestionRow(
                                icon = Icons.Default.AltRoute,
                                label = route.routeNo.orEmpty(),
                                trailingLabel = "Add",
                                onClick = { viewModel.addRoute(route) }
                            )
                        }
                        if (showManualRouteOption) {
                            SuggestionRow(
                                icon = Icons.Default.AltRoute,
                                label = "Add \"$trimmedRouteQuery\"",
                                trailingLabel = "Add",
                                onClick = { viewModel.addRouteManual() }
                            )
                        }
                    }
                }
                if (state.selectedRoutes.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        state.selectedRoutes.forEach { route ->
                            NammaChip(
                                label = route.routeNo,
                                onRemove = { viewModel.removeRoute(route.routeNo) },
                                removeContentDescription = "Remove route ${route.routeNo}"
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                SectionOverline("VEHICLE NUMBERS")
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NammaTextField(
                        value = state.vehicleInput,
                        onValueChange = viewModel::updateVehicleInput,
                        placeholder = "e.g. KA-57-F-1234",
                        onClear = { viewModel.updateVehicleInput("") },
                        clearContentDescription = "Clear vehicle number",
                        imeAction = ImeAction.Done,
                        onImeAction = { viewModel.addVehicle() },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    SecondaryButton(
                        text = "Add",
                        onClick = { viewModel.addVehicle() },
                        enabled = state.vehicleInput.isNotBlank(),
                        showBorder = true
                    )
                }
                if (state.selectedVehicles.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        state.selectedVehicles.forEach { vehicle ->
                            NammaChip(
                                label = vehicle,
                                onRemove = { viewModel.removeVehicle(vehicle) },
                                removeContentDescription = "Remove vehicle $vehicle"
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            PrimaryButton(
                text = "Save preset",
                onClick = onSave,
                enabled = state.name.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SectionOverline(title: String) {
    Text(
        text = title,
        style = NammaTheme.typography.overline,
        color = NammaTheme.colors.muted
    )
}

@Composable
private fun StopSuggestionList(
    stops: List<StopSearchItem>,
    onSelect: (StopSearchItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 180.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        stops.forEach { stop ->
            SuggestionRow(
                icon = Icons.Default.Place,
                label = stop.routeName.orEmpty(),
                onClick = { onSelect(stop) }
            )
        }
    }
}

@Composable
private fun SuggestionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    trailingLabel: String? = null
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
        shape = shape,
        color = NammaTheme.colors.surface2,
        border = BorderStroke(1.dp, NammaTheme.colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NammaTheme.colors.accentText,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = NammaTheme.typography.bodyRegular,
                color = NammaTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!trailingLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = trailingLabel,
                    style = NammaTheme.typography.body,
                    color = NammaTheme.colors.accentText
                )
            }
        }
    }
}
