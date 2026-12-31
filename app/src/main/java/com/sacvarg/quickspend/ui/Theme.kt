package com.sacvarg.quickspend.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Signature mint accent used on the hero card and positive financial states. */
val Mint = Color(0xFFB9F2D0)

/** Shared motion scale for calm, consistent transitions. */
object SpendMotion {
    const val fast: Int = 140
    const val standard: Int = 220
    const val emphasized: Int = 320
    val easing: Easing = FastOutSlowInEasing
    val emphasizedEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}

/** Shared spacing scale so screens keep a calm, predictable rhythm. */
object SpendSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
}

/** Extended product tokens that do not map onto Material color roles. */
data class SpendColors(
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    val heroAccent: Color,
    val warning: Color,
    val categoryFood: Color,
    val categoryTransport: Color,
    val categoryShopping: Color,
    val categoryBills: Color,
    val categoryHealth: Color,
    val categoryOther: Color
)

private val LightSpendColors = SpendColors(
    heroStart = Color(0xFF17362A),
    heroEnd = Color(0xFF2C6E53),
    onHero = Color.White,
    onHeroMuted = Color(0xFFD5E8DD),
    heroAccent = Mint,
    warning = Color(0xFFFFE0A3),
    categoryFood = Color(0xFFC24E33),
    categoryTransport = Color(0xFF3168A8),
    categoryShopping = Color(0xFF7752B5),
    categoryBills = Color(0xFF9A6B16),
    categoryHealth = Color(0xFFB83F56),
    categoryOther = Color(0xFF3E7356)
)

private val DarkSpendColors = SpendColors(
    heroStart = Color(0xFF123326),
    heroEnd = Color(0xFF28644C),
    onHero = Color(0xFFF4FBF6),
    onHeroMuted = Color(0xFFC4DDD0),
    heroAccent = Mint,
    warning = Color(0xFFFFD48A),
    categoryFood = Color(0xFFF08B70),
    categoryTransport = Color(0xFF7EAEE6),
    categoryShopping = Color(0xFFB69BE6),
    categoryBills = Color(0xFFE0B25A),
    categoryHealth = Color(0xFFE7899B),
    categoryOther = Color(0xFF8CC5A4)
)

private val LocalSpendColors = staticCompositionLocalOf { LightSpendColors }

/** Access extended QuickSpend tokens from any composable via `MaterialTheme.spendColors`. */
val MaterialTheme.spendColors: SpendColors
    @Composable
    @ReadOnlyComposable
    get() = LocalSpendColors.current

private val LightColors = lightColorScheme(
    primary = Color(0xFF15231E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC7F2DA),
    onPrimaryContainer = Color(0xFF0C2A1D),
    inversePrimary = Color(0xFFA5D9BD),
    secondary = Color(0xFF2E7D5A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9EFE2),
    onSecondaryContainer = Color(0xFF123526),
    tertiary = Color(0xFF47606E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD7E8F2),
    onTertiaryContainer = Color(0xFF18313F),
    background = Color(0xFFF4F6F4),
    onBackground = Color(0xFF16211C),
    surface = Color.White,
    onSurface = Color(0xFF16211C),
    surfaceVariant = Color(0xFFE7EDE8),
    onSurfaceVariant = Color(0xFF4F5E56),
    surfaceTint = Color(0xFF2E7D5A),
    inverseSurface = Color(0xFF2B3530),
    inverseOnSurface = Color(0xFFEFF5F0),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    outline = Color(0xFF74817A),
    outlineVariant = Color(0xFFCDD7D0),
    scrim = Color.Black,
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFDEE5DF),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAF8),
    surfaceContainer = Color(0xFFF0F4F1),
    surfaceContainerHigh = Color(0xFFEAF0EC),
    surfaceContainerHighest = Color(0xFFE3EAE5)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB9F2D0),
    onPrimary = Color(0xFF0B2A1D),
    primaryContainer = Color(0xFF23533D),
    onPrimaryContainer = Color(0xFFD2F5E0),
    inversePrimary = Color(0xFF2E6A4C),
    secondary = Color(0xFF8AD5AC),
    onSecondary = Color(0xFF0B2A1D),
    secondaryContainer = Color(0xFF1E4030),
    onSecondaryContainer = Color(0xFFCFEDDD),
    tertiary = Color(0xFFA9C7D8),
    onTertiary = Color(0xFF14303E),
    tertiaryContainer = Color(0xFF27424F),
    onTertiaryContainer = Color(0xFFD6EAF5),
    background = Color(0xFF0F1412),
    onBackground = Color(0xFFE3ECE6),
    surface = Color(0xFF171D1A),
    onSurface = Color(0xFFE3ECE6),
    surfaceVariant = Color(0xFF26312B),
    onSurfaceVariant = Color(0xFFAEC0B4),
    surfaceTint = Color(0xFF8AD5AC),
    inverseSurface = Color(0xFFE3ECE6),
    inverseOnSurface = Color(0xFF1C2621),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF87978D),
    outlineVariant = Color(0xFF3D4A43),
    scrim = Color.Black,
    surfaceBright = Color(0xFF333C37),
    surfaceDim = Color(0xFF0F1412),
    surfaceContainerLowest = Color(0xFF0A0F0D),
    surfaceContainerLow = Color(0xFF141A17),
    surfaceContainer = Color(0xFF191F1C),
    surfaceContainerHigh = Color(0xFF232C27),
    surfaceContainerHighest = Color(0xFF2E3832)
)

private val SpendShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private val SpendFontFamily = FontFamily.SansSerif

private val SpendTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 48.sp,
        lineHeight = 54.sp,
        letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.4).sp
    ),
    displaySmall = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = SpendFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.5.sp
    )
)

/** Aligns monetary figures on a consistent numeric grid. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

@Composable
fun QuickSpendTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(
        LocalSpendColors provides if (dark) DarkSpendColors else LightSpendColors
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            shapes = SpendShapes,
            typography = SpendTypography,
            content = content
        )
    }
}
