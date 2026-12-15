package com.shelfscout.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

/** How long the colours take to move between the app theme and the Music theme. */
private const val MusicTransitionMs = 450

/**
 * [musicActive] switches the whole app (screen, header, bottom bar, status and navigation bar
 * icons) to the black and white Music theme, with an animated colour change. Other screens are
 * unaffected. When the system animation scale is 0 the switch is instant.
 */
@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    musicActive: Boolean = false,
    content: @Composable () -> Unit
) {
    val target = when {
        musicActive && darkTheme -> MusicDarkColorScheme
        musicActive -> MusicLightColorScheme
        darkTheme -> AppDarkColorScheme
        else -> AppLightColorScheme
    }
    // Only animate when the Music theme is involved; plain light/dark changes stay instant as before.
    var wasMusic by remember { mutableStateOf(musicActive) }
    val animate = !animationsDisabled(LocalContext.current) && (musicActive || wasMusic)
    SideEffect { wasMusic = musicActive }

    SystemBarIcons(musicActive = musicActive, darkTheme = darkTheme)

    MaterialTheme(
        colorScheme = animatedColorScheme(target, animate),
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}

private fun animationsDisabled(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

@Composable
private fun animatedColorScheme(target: ColorScheme, animate: Boolean): ColorScheme {
    val spec: AnimationSpec<Color> = if (animate) tween(MusicTransitionMs) else snap()
    @Composable
    fun c(color: Color): Color = animateColorAsState(color, spec, label = "theme-color").value
    return target.copy(
        primary = c(target.primary),
        onPrimary = c(target.onPrimary),
        primaryContainer = c(target.primaryContainer),
        onPrimaryContainer = c(target.onPrimaryContainer),
        inversePrimary = c(target.inversePrimary),
        secondary = c(target.secondary),
        onSecondary = c(target.onSecondary),
        secondaryContainer = c(target.secondaryContainer),
        onSecondaryContainer = c(target.onSecondaryContainer),
        tertiary = c(target.tertiary),
        onTertiary = c(target.onTertiary),
        tertiaryContainer = c(target.tertiaryContainer),
        onTertiaryContainer = c(target.onTertiaryContainer),
        background = c(target.background),
        onBackground = c(target.onBackground),
        surface = c(target.surface),
        onSurface = c(target.onSurface),
        surfaceVariant = c(target.surfaceVariant),
        onSurfaceVariant = c(target.onSurfaceVariant),
        surfaceTint = c(target.surfaceTint),
        inverseSurface = c(target.inverseSurface),
        inverseOnSurface = c(target.inverseOnSurface),
        error = c(target.error),
        onError = c(target.onError),
        errorContainer = c(target.errorContainer),
        onErrorContainer = c(target.onErrorContainer),
        outline = c(target.outline),
        outlineVariant = c(target.outlineVariant),
        surfaceBright = c(target.surfaceBright),
        surfaceDim = c(target.surfaceDim),
        surfaceContainerLowest = c(target.surfaceContainerLowest),
        surfaceContainerLow = c(target.surfaceContainerLow),
        surfaceContainer = c(target.surfaceContainer),
        surfaceContainerHigh = c(target.surfaceContainerHigh),
        surfaceContainerHighest = c(target.surfaceContainerHighest)
    )
}

/**
 * Status and navigation bar icons follow the Music theme (dark icons on the white light theme).
 * Outside Music the icons follow the system theme, as edge-to-edge does by default.
 */
@Composable
private fun SystemBarIcons(musicActive: Boolean, darkTheme: Boolean) {
    val view = LocalView.current
    val systemDark = isSystemInDarkTheme()
    SideEffect {
        val activity = view.context.unwrapActivity() ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(activity.window, view)
        val lightIcons = if (musicActive) !darkTheme else !systemDark
        controller.isAppearanceLightStatusBars = lightIcons
        controller.isAppearanceLightNavigationBars = lightIcons
    }
}

private fun Context.unwrapActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
