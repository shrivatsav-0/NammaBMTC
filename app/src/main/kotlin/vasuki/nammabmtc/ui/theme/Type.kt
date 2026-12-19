package vasuki.nammabmtc.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import vasuki.nammabmtc.R

val FigtreeFontFamily = FontFamily(
    Font(R.font.figtree_regular, FontWeight.Normal),
    Font(R.font.figtree_medium, FontWeight.Medium),
    Font(R.font.figtree_semibold, FontWeight.SemiBold),
    Font(R.font.figtree_bold, FontWeight.Bold),
    Font(R.font.figtree_extrabold, FontWeight.ExtraBold)
)

/**
 * Design-spec Figtree typography scale (8 styles) for Namma BMTC 2.0.
 */
@Immutable
data class NammaTypography(
    val display: TextStyle,
    val hero: TextStyle,
    val titleL: TextStyle,
    val title: TextStyle,
    val body: TextStyle,
    val bodyRegular: TextStyle,
    val caption: TextStyle,
    val overline: TextStyle
)

val DefaultNammaTypography = NammaTypography(
    display = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 60.sp,
        lineHeight = 64.sp,
        letterSpacing = (-1.2).sp
    ),
    hero = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.8).sp
    ),
    titleL = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    title = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    body = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    bodyRegular = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    caption = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp
    ),
    overline = TextStyle(
        fontFamily = FigtreeFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.88.sp // +8% of 11sp
    )
)

/**
 * Material3 Typography backed by Figtree and aligned to the Namma BMTC 2.0 scale.
 */
val Typography = Typography(
    displayLarge = DefaultNammaTypography.display,
    displayMedium = DefaultNammaTypography.hero,
    headlineLarge = DefaultNammaTypography.titleL,
    headlineSmall = DefaultNammaTypography.title,
    titleLarge = DefaultNammaTypography.title,
    titleMedium = DefaultNammaTypography.body,
    titleSmall = DefaultNammaTypography.caption.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = DefaultNammaTypography.body,
    bodyMedium = DefaultNammaTypography.bodyRegular,
    bodySmall = DefaultNammaTypography.caption,
    labelLarge = DefaultNammaTypography.body,
    labelMedium = DefaultNammaTypography.caption.copy(fontWeight = FontWeight.Medium),
    labelSmall = DefaultNammaTypography.overline
)
