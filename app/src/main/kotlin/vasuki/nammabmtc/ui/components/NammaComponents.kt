package vasuki.nammabmtc.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vasuki.nammabmtc.ui.theme.NammaTheme

enum class NammaTab(val label: String, val icon: ImageVector) {
    LIVE("Live", Icons.Outlined.Navigation),
    PLAN("Plan", Icons.Outlined.Route),
    SAVED("Saved", Icons.Outlined.BookmarkBorder)
}

/**
 * Floating 3-tab pill navigation bar (270x64 dp, 32 dp radius, 12 dp elevation).
 * Position with `Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp)`.
 */
@Composable
fun FloatingPillNav(
    selectedTab: NammaTab,
    onTabSelected: (NammaTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val pillShape = RoundedCornerShape(32.dp)
    Surface(
        modifier = modifier
            .shadow(elevation = 12.dp, shape = pillShape)
            .size(width = 270.dp, height = 64.dp),
        shape = pillShape,
        color = NammaTheme.colors.nav,
        border = BorderStroke(1.dp, NammaTheme.colors.navBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NammaTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val itemShape = RoundedCornerShape(25.dp)
                Box(
                    modifier = Modifier
                        .size(width = 82.dp, height = 50.dp)
                        .clip(itemShape)
                        .background(
                            if (isSelected) NammaTheme.colors.navActive else Color.Transparent
                        )
                        .semantics { selected = isSelected }
                        .clickable(
                            role = Role.Tab,
                            onClick = { onTabSelected(tab) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = if (isSelected) {
                                NammaTheme.colors.accentText
                            } else {
                                NammaTheme.colors.muted
                            }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = NammaTheme.typography.overline.copy(
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                letterSpacing = 0.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) {
                                NammaTheme.colors.text
                            } else {
                                NammaTheme.colors.muted
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Search pill supporting both clickable-trigger mode (when [onClick] is non-null, e.g. Live home)
 * and editable BasicTextField mode (when [onClick] is null, e.g. Search screen).
 */
@Composable
fun PillSearchField(
    query: String,
    onQueryChange: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    placeholder: String = "Bus or route number",
    onClick: (() -> Unit)? = null,
    onClear: (() -> Unit)? = { onQueryChange("") },
    onSettingsClick: (() -> Unit)? = null,
    settingsContentDescription: String = "Settings",
    clearContentDescription: String = "Clear search",
    imeAction: ImeAction = ImeAction.Search,
    onSearch: () -> Unit = {},
    focusRequester: FocusRequester? = null,
    leadingIconTint: Color? = null
) {
    val pillShape = RoundedCornerShape(26.dp)
    val isEditable = onClick == null
    val resolvedLeadingTint = leadingIconTint ?: if (isEditable && query.isNotEmpty()) {
        NammaTheme.colors.accentText
    } else {
        NammaTheme.colors.muted
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(pillShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = pillShape,
        color = NammaTheme.colors.surface,
        border = BorderStroke(1.dp, NammaTheme.colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = 18.dp,
                    end = when {
                        onSettingsClick != null -> 4.dp
                        isEditable && query.isNotEmpty() && onClear != null -> 4.dp
                        else -> 16.dp
                    }
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = resolvedLeadingTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (onClick != null) {
                    Text(
                        text = query.ifEmpty { placeholder },
                        style = NammaTheme.typography.bodyRegular,
                        color = if (query.isEmpty()) {
                            NammaTheme.colors.muted
                        } else {
                            NammaTheme.colors.text
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = NammaTheme.typography.bodyRegular.copy(
                            color = NammaTheme.colors.text
                        ),
                        cursorBrush = SolidColor(NammaTheme.colors.accent),
                        keyboardOptions = KeyboardOptions(imeAction = imeAction),
                        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (focusRequester != null) {
                                    Modifier.focusRequester(focusRequester)
                                } else {
                                    Modifier
                                }
                            ),
                        decorationBox = { innerTextField ->
                            if (query.isEmpty()) {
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
            }

            if (isEditable && query.isNotEmpty() && onClear != null) {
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

            if (onSettingsClick != null) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onSettingsClick),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = CircleShape,
                        color = NammaTheme.colors.surface2,
                        border = BorderStroke(1.dp, NammaTheme.colors.border)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = settingsContentDescription,
                                tint = NammaTheme.colors.text,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Standard rectangular text input (52 dp height, 16 dp radius, surface fill, 1 dp border).
 */
@Composable
fun NammaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leadingIcon: ImageVector? = null,
    onClear: (() -> Unit)? = null,
    clearContentDescription: String = "Clear input",
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {}
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = shape,
        color = NammaTheme.colors.surface,
        border = BorderStroke(1.dp, NammaTheme.colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = if (value.isNotEmpty() && onClear != null) 4.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = NammaTheme.colors.muted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = NammaTheme.typography.bodyRegular.copy(
                        color = NammaTheme.colors.text
                    ),
                    cursorBrush = SolidColor(NammaTheme.colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = imeAction),
                    keyboardActions = KeyboardActions(
                        onDone = { onImeAction() },
                        onSearch = { onImeAction() }
                    ),
                    modifier = Modifier.fillMaxWidth(),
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
            if (value.isNotEmpty() && onClear != null) {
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
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
    leadingIcon: ImageVector? = null,
    loading: Boolean = false
) {
    val height = if (compact) 44.dp else 48.dp
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = height)
            .height(height),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = NammaTheme.colors.accent,
            contentColor = NammaTheme.colors.onAccent,
            disabledContainerColor = NammaTheme.colors.accent.copy(alpha = 0.45f),
            disabledContentColor = NammaTheme.colors.onAccent.copy(alpha = 0.7f)
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = NammaTheme.colors.onAccent,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = NammaTheme.typography.body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
    leadingIcon: ImageVector? = null,
    showBorder: Boolean = false
) {
    val height = if (compact) 44.dp else 48.dp
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = height)
            .height(height),
        shape = RoundedCornerShape(16.dp),
        border = if (showBorder) BorderStroke(1.dp, NammaTheme.colors.border) else null,
        colors = ButtonDefaults.buttonColors(
            containerColor = NammaTheme.colors.surface2,
            contentColor = NammaTheme.colors.text,
            disabledContainerColor = NammaTheme.colors.surface2.copy(alpha = 0.5f),
            disabledContentColor = NammaTheme.colors.muted
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = NammaTheme.typography.body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = NammaTheme.colors.surface,
    iconTint: Color = NammaTheme.colors.text,
    borderColor: Color = NammaTheme.colors.border,
    enabled: Boolean = true
) {
    Surface(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Pill chip (34 dp visual height, 17 dp radius) wrapped in a 44 dp minimum touch target.
 */
@Composable
fun NammaChip(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    showLiveDot: Boolean = false,
    onClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removeContentDescription: String = "Remove $label"
) {
    val chipShape = RoundedCornerShape(17.dp)
    val backgroundColor = if (selected) NammaTheme.colors.text else NammaTheme.colors.surface
    val contentColor = if (selected) NammaTheme.colors.ink else NammaTheme.colors.text
    val borderStroke = if (selected) null else BorderStroke(1.dp, NammaTheme.colors.border)
    val primaryAction = onClick ?: onRemove

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .then(
                if (primaryAction != null) {
                    Modifier.clickable(role = Role.Button, onClick = primaryAction)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.height(34.dp),
            shape = chipShape,
            color = backgroundColor,
            border = borderStroke
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 14.dp,
                    end = if (onRemove != null) 10.dp else 14.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (showLiveDot) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) NammaTheme.colors.accent else NammaTheme.colors.accentText
                            )
                    )
                }
                Text(
                    text = label,
                    style = NammaTheme.typography.caption.copy(
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (onRemove != null) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = removeContentDescription,
                        tint = if (selected) NammaTheme.colors.ink else NammaTheme.colors.muted,
                        modifier = Modifier
                            .size(14.dp)
                            .then(
                                if (onClick != null) {
                                    Modifier.clickable(role = Role.Button, onClick = onRemove)
                                } else {
                                    Modifier
                                }
                            )
                    )
                }
            }
        }
    }
}

enum class BadgeKind(val defaultLabel: String) {
    LIVE("LIVE"),
    STALE("STALE"),
    ESTIMATED("ESTIMATED"),
    OFFLINE("OFFLINE"),
    PINNED("PINNED"),
    LIVE_DOT("LIVE")
}

@Composable
fun StatusBadge(
    kind: BadgeKind,
    modifier: Modifier = Modifier,
    label: String? = null
) {
    val text = label ?: kind.defaultLabel
    val textStyle = NammaTheme.typography.overline.copy(
        fontSize = 11.sp,
        lineHeight = 13.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.4.sp
    )

    if (kind == BadgeKind.LIVE_DOT) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(NammaTheme.colors.accentText)
            )
            Text(
                text = text,
                style = textStyle,
                color = NammaTheme.colors.accentText,
                maxLines = 1
            )
        }
        return
    }

    val isFilled = kind == BadgeKind.LIVE
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = if (isFilled) NammaTheme.colors.accent else Color.Transparent,
        border = if (isFilled) null else BorderStroke(1.dp, NammaTheme.colors.borderStrong)
    ) {
        Text(
            text = text,
            style = textStyle,
            color = if (isFilled) {
                NammaTheme.colors.onAccent
            } else {
                NammaTheme.colors.badgeOutlinedText
            },
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun NammaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = NammaTheme.colors.surface,
    borderColor: Color = NammaTheme.colors.border,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun FloatingCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = NammaTheme.colors.surface,
    borderColor: Color = NammaTheme.colors.border,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun SheetHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(width = 40.dp, height = 4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(NammaTheme.colors.sheetHandle)
    )
}

/**
 * Persistent / inline bottom sheet surface (top corners 28 dp, 40x4 handle, 20 dp padding).
 */
@Composable
fun NammaSheetSurface(
    modifier: Modifier = Modifier,
    showHandle: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = NammaTheme.colors.surface,
        border = BorderStroke(1.dp, NammaTheme.colors.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (showHandle) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SheetHandle()
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

/**
 * Modal bottom sheet styled to Namma BMTC 2.0 (28 dp top corners, surface fill, 40x4 handle).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NammaBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    showHandle: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = NammaTheme.colors.surface,
        contentColor = NammaTheme.colors.text,
        scrimColor = BottomSheetDefaults.ScrimColor,
        dragHandle = if (showHandle) {
            {
                Box(
                    modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SheetHandle()
                }
            }
        } else {
            null
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun <T> SegmentedControl(
    options: List<T>,
    selectedOption: T,
    onOptionSelected: (T) -> Unit,
    optionLabel: (T) -> String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = NammaTheme.colors.ink,
        border = BorderStroke(1.dp, NammaTheme.colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { option ->
                val isSelected = option == selectedOption
                val segmentShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(segmentShape)
                        .background(
                            if (isSelected) NammaTheme.colors.text else Color.Transparent
                        )
                        .semantics { selected = isSelected }
                        .clickable(
                            role = Role.Tab,
                            onClick = { onOptionSelected(option) }
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = optionLabel(option),
                        style = NammaTheme.typography.body,
                        color = if (isSelected) {
                            NammaTheme.colors.ink
                        } else {
                            NammaTheme.colors.muted
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Custom pill switch (44x26 dp track, 13 dp radius) inside a 44 dp minimum touch target.
 */
@Composable
fun NammaSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) NammaTheme.colors.accent else NammaTheme.colors.surface2,
        animationSpec = tween(durationMillis = 150),
        label = "switchTrackColor"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 3.dp,
        animationSpec = tween(durationMillis = 150),
        label = "switchThumbOffset"
    )
    val trackShape = RoundedCornerShape(13.dp)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .then(
                if (onCheckedChange != null) {
                    Modifier.toggleable(
                        value = checked,
                        enabled = enabled,
                        role = Role.Switch,
                        onValueChange = onCheckedChange
                    )
                } else {
                    Modifier
                }
            )
            .alpha(if (enabled) 1f else 0.5f),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 44.dp, height = 26.dp)
                .clip(trackShape)
                .background(trackColor)
                .then(
                    if (!checked) {
                        Modifier.border(1.dp, NammaTheme.colors.border, trackShape)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(
                        if (checked) NammaTheme.colors.onAccent else NammaTheme.colors.muted
                    )
            )
        }
    }
}

@Composable
fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    insideCard: Boolean = true
) {
    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 44.dp)
                .then(
                    if (!insideCard) {
                        Modifier.toggleable(
                            value = checked,
                            enabled = enabled,
                            role = Role.Switch,
                            onValueChange = onCheckedChange
                        )
                    } else {
                        Modifier
                    }
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = NammaTheme.colors.accentText,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    style = NammaTheme.typography.body,
                    color = NammaTheme.colors.text
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = NammaTheme.typography.caption,
                        color = NammaTheme.colors.muted
                    )
                }
            }
            NammaSwitch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled
            )
        }
    }

    if (insideCard) {
        val shape = RoundedCornerShape(20.dp)
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange
                ),
            shape = shape,
            color = NammaTheme.colors.surface,
            border = BorderStroke(1.dp, NammaTheme.colors.border)
        ) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                rowContent()
            }
        }
    } else {
        Box(modifier = modifier.fillMaxWidth()) {
            rowContent()
        }
    }
}

@Composable
fun Banner(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    iconTint: Color = NammaTheme.colors.accentText,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = NammaTheme.colors.surface,
        border = BorderStroke(1.dp, NammaTheme.colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = NammaTheme.typography.caption.copy(
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = NammaTheme.colors.text
            )
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    caption: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionIcon: ImageVector? = null,
    primaryAction: Boolean = true
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(72.dp),
            shape = CircleShape,
            color = NammaTheme.colors.surface2,
            border = BorderStroke(1.dp, NammaTheme.colors.border)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = NammaTheme.colors.text,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = NammaTheme.typography.title,
            color = NammaTheme.colors.text,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = caption,
            style = NammaTheme.typography.caption,
            color = NammaTheme.colors.muted,
            textAlign = TextAlign.Center
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(20.dp))
            if (primaryAction) {
                PrimaryButton(
                    text = actionLabel,
                    onClick = onAction,
                    leadingIcon = actionIcon
                )
            } else {
                SecondaryButton(
                    text = actionLabel,
                    onClick = onAction,
                    leadingIcon = actionIcon
                )
            }
        }
    }
}

enum class StopTimelineState {
    PASSED,
    CURRENT,
    UPCOMING
}

@Composable
fun TimelineStop(
    name: String,
    state: StopTimelineState,
    modifier: Modifier = Modifier,
    timeText: String? = null,
    subLabel: String? = null,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .then(
                if (onClick != null) {
                    Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .weight(1f)
                    .background(
                        if (!isFirst) NammaTheme.colors.border else Color.Transparent
                    )
            )
            when (state) {
                StopTimelineState.CURRENT -> {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(NammaTheme.colors.accent)
                    )
                }
                StopTimelineState.PASSED -> {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(NammaTheme.colors.surface)
                            .border(2.dp, NammaTheme.colors.passedStop, CircleShape)
                    )
                }
                StopTimelineState.UPCOMING -> {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(NammaTheme.colors.surface)
                            .border(2.dp, NammaTheme.colors.borderStrong, CircleShape)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .weight(1f)
                    .background(
                        if (!isLast) NammaTheme.colors.border else Color.Transparent
                    )
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Row(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = name,
                style = when (state) {
                    StopTimelineState.CURRENT -> NammaTheme.typography.body.copy(
                        fontWeight = FontWeight.Bold
                    )
                    StopTimelineState.PASSED -> NammaTheme.typography.bodyRegular
                    StopTimelineState.UPCOMING -> NammaTheme.typography.body
                },
                color = when (state) {
                    StopTimelineState.PASSED -> NammaTheme.colors.passedStop
                    StopTimelineState.CURRENT, StopTimelineState.UPCOMING -> NammaTheme.colors.text
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            val trailingText = when {
                !timeText.isNullOrBlank() && !subLabel.isNullOrBlank() -> "$timeText · $subLabel"
                !timeText.isNullOrBlank() -> timeText
                !subLabel.isNullOrBlank() -> subLabel
                else -> null
            }

            if (trailingText != null) {
                Text(
                    text = trailingText,
                    style = NammaTheme.typography.caption,
                    color = NammaTheme.colors.muted,
                    maxLines = 1
                )
            }
        }
    }
}
