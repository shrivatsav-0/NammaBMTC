package vasuki.nammabmtc.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Semantic color tokens for Namma BMTC 2.0.
 * Monochrome neutral scale with a single blue accent for live state, routes, and primary actions.
 */
@Immutable
data class NammaColors(
    val ink: Color,
    val surface: Color,
    val surface2: Color,
    val nav: Color,
    val navActive: Color,
    val navBorder: Color,
    val border: Color,
    val borderStrong: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val accentText: Color,
    val onAccent: Color,
    val route: Color,
    val sheetHandle: Color,
    val passedStop: Color,
    val badgeOutlinedText: Color,
    val attribution: Color,
    val mapLoading: Color,
    val isDark: Boolean
)

val DarkNammaColors = NammaColors(
    ink = Color(0xFF0A0A0B),
    surface = Color(0xFF141416),
    surface2 = Color(0xFF1F1F23),
    nav = Color(0xFF19191C),
    navActive = Color(0xFF2A2A30),
    navBorder = Color(0xFF2E2E33),
    border = Color(0xFF2A2A2F),
    borderStrong = Color(0xFF4A4A52),
    text = Color(0xFFF4F4F5),
    muted = Color(0xFF9A9AA2),
    accent = Color(0xFF2A62F0),
    accentText = Color(0xFF6B9BFF),
    onAccent = Color(0xFFFFFFFF),
    route = Color(0xFF5B8DFF),
    sheetHandle = Color(0xFF3A3A40),
    passedStop = Color(0xFF6C6C74),
    badgeOutlinedText = Color(0xFFC9C9CF),
    attribution = Color(0xFF8A8A92),
    mapLoading = Color(0xFF121214),
    isDark = true
)

/**
 * Light palette derived by inverting the surface/text scale while preserving the #2A62F0 accent.
 */
val LightNammaColors = NammaColors(
    ink = Color(0xFFF4F4F6),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEAEAEE),
    nav = Color(0xFFFFFFFF),
    navActive = Color(0xFFECECF0),
    navBorder = Color(0xFFDCDCE2),
    border = Color(0xFFE2E2E7),
    borderStrong = Color(0xFFB8B8C2),
    text = Color(0xFF0A0A0B),
    muted = Color(0xFF5A5A63),
    accent = Color(0xFF2A62F0),
    accentText = Color(0xFF1E50D8),
    onAccent = Color(0xFFFFFFFF),
    route = Color(0xFF2A62F0),
    sheetHandle = Color(0xFFC8C8D0),
    passedStop = Color(0xFF8C8C94),
    badgeOutlinedText = Color(0xFF3A3A42),
    attribution = Color(0xFF5A5A63),
    mapLoading = Color(0xFFEAEAEE),
    isDark = false
)

// Backward-compatible neutral aliases for unmigrated callers; remove once all UI files migrate to NammaTheme.colors.
@Deprecated("Use NammaTheme.colors.text or NammaTheme.colors.border", ReplaceWith("NammaTheme.colors.border"))
val Zinc200 = LightNammaColors.border

@Deprecated("Use NammaTheme.colors.muted", ReplaceWith("NammaTheme.colors.muted"))
val Zinc400 = DarkNammaColors.muted

@Deprecated("Use NammaTheme.colors.muted", ReplaceWith("NammaTheme.colors.muted"))
val Zinc500 = DarkNammaColors.muted

@Deprecated("Use NammaTheme.colors.border", ReplaceWith("NammaTheme.colors.border"))
val Zinc800 = DarkNammaColors.border

@Deprecated("Use NammaTheme.colors.muted or NammaTheme.colors.badgeOutlinedText", ReplaceWith("NammaTheme.colors.muted"))
val Amber600 = DarkNammaColors.muted
