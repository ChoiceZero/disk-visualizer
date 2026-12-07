package dev.diskvisualizer.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.materialkolor.dynamiccolor.DynamicScheme
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeMonochrome
import com.materialkolor.scheme.SchemeTonalSpot
import dev.diskvisualizer.ThemeMode
import dev.diskvisualizer.ThemePalette

/** Material 3 Expressive: springy motion and rounder, softer shapes. */
private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Whether [mode] is dark right now. */
@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}

/** Whether the system offers wallpaper colors. */
val wallpaperColorsAvailable: Boolean get() = Build.VERSION.SDK_INT >= 31

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DiskVisualizerTheme(mode: ThemeMode, palette: ThemePalette, content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = colorSchemeFor(palette, isDark(mode)),
        motionScheme = MotionScheme.expressive(),
        shapes = ExpressiveShapes,
        content = content,
    )
}

/** The color scheme of [palette], light or [dark]. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun colorSchemeFor(palette: ThemePalette, dark: Boolean): ColorScheme {
    val context = LocalContext.current
    return when {
        palette == ThemePalette.Wallpaper && wallpaperColorsAvailable ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        palette == ThemePalette.Wallpaper || palette == ThemePalette.Default ->
            if (dark) darkColorScheme() else expressiveLightColorScheme()
        else -> remember(palette, dark) { seededColorScheme(palette, dark) }
    }
}

/** A full Material 3 color scheme generated from the palette's seed color, as Android does for wallpapers. */
fun seededColorScheme(palette: ThemePalette, dark: Boolean): ColorScheme {
    val seed = Hct.fromInt((palette.seed ?: ThemePalette.Default.seed!!).toInt())
    val s: DynamicScheme =
        if (palette == ThemePalette.Mono) SchemeMonochrome(seed, dark, 0.0) else SchemeTonalSpot(seed, dark, 0.0)
    fun c(argb: Int) = Color(argb)
    return ColorScheme(
        primary = c(s.primary),
        onPrimary = c(s.onPrimary),
        primaryContainer = c(s.primaryContainer),
        onPrimaryContainer = c(s.onPrimaryContainer),
        inversePrimary = c(s.inversePrimary),
        secondary = c(s.secondary),
        onSecondary = c(s.onSecondary),
        secondaryContainer = c(s.secondaryContainer),
        onSecondaryContainer = c(s.onSecondaryContainer),
        tertiary = c(s.tertiary),
        onTertiary = c(s.onTertiary),
        tertiaryContainer = c(s.tertiaryContainer),
        onTertiaryContainer = c(s.onTertiaryContainer),
        background = c(s.background),
        onBackground = c(s.onBackground),
        surface = c(s.surface),
        onSurface = c(s.onSurface),
        surfaceVariant = c(s.surfaceVariant),
        onSurfaceVariant = c(s.onSurfaceVariant),
        surfaceTint = c(s.surfaceTint),
        inverseSurface = c(s.inverseSurface),
        inverseOnSurface = c(s.inverseOnSurface),
        error = c(s.error),
        onError = c(s.onError),
        errorContainer = c(s.errorContainer),
        onErrorContainer = c(s.onErrorContainer),
        outline = c(s.outline),
        outlineVariant = c(s.outlineVariant),
        scrim = c(s.scrim),
        surfaceBright = c(s.surfaceBright),
        surfaceDim = c(s.surfaceDim),
        surfaceContainer = c(s.surfaceContainer),
        surfaceContainerHigh = c(s.surfaceContainerHigh),
        surfaceContainerHighest = c(s.surfaceContainerHighest),
        surfaceContainerLow = c(s.surfaceContainerLow),
        surfaceContainerLowest = c(s.surfaceContainerLowest),
        primaryFixed = c(s.primaryFixed),
        primaryFixedDim = c(s.primaryFixedDim),
        onPrimaryFixed = c(s.onPrimaryFixed),
        onPrimaryFixedVariant = c(s.onPrimaryFixedVariant),
        secondaryFixed = c(s.secondaryFixed),
        secondaryFixedDim = c(s.secondaryFixedDim),
        onSecondaryFixed = c(s.onSecondaryFixed),
        onSecondaryFixedVariant = c(s.onSecondaryFixedVariant),
        tertiaryFixed = c(s.tertiaryFixed),
        tertiaryFixedDim = c(s.tertiaryFixedDim),
        onTertiaryFixed = c(s.onTertiaryFixed),
        onTertiaryFixedVariant = c(s.onTertiaryFixedVariant),
    )
}
