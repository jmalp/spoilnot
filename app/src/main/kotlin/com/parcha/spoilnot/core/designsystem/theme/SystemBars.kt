package com.parcha.spoilnot.core.designsystem.theme

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.parcha.spoilnot.core.prefs.ThemeMode

/**
 * The app's theme as Settings > Appearance sets it (DESIGN 6.4): [themeMode] picks light or dark (System follows the
 * phone), [colorTheme] the colors, and the status and navigation bar icons follow that choice rather than the phone's
 * dark mode, so they stay readable on the page behind them (after v1, 2026-12-04).
 */
@Composable
fun SpoilNotAppTheme(themeMode: ThemeMode, colorTheme: ColorTheme, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    SystemBarsFollowTheme(dark)
    SpoilNotTheme(darkTheme = dark, colorTheme = colorTheme, content = content)
}

/**
 * Dark status and navigation bar icons on a light app, light icons on a dark one. `enableEdgeToEdge()`'s defaults
 * decide from the phone's dark mode, which left white icons on a light page when the phone is dark and the app is set
 * to Light (owner, 2026-12-04). Every screen's top is the page color and the tab bar a surface container, both light
 * in light and dark in dark for every theme (`SystemBarsTest`), so the app's choice alone is enough. Bottom sheets are
 * their own window and set their bars from their own colors.
 */
@Composable
private fun SystemBarsFollowTheme(dark: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    DisposableEffect(activity, dark) {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
            // The scrims only show on Android 8 and 9 (gesture bars from Android 10 are transparent and the phone
            // keeps three-button bars readable); the same colors as enableEdgeToEdge()'s defaults.
            navigationBarStyle = SystemBarStyle.auto(LightNavigationScrim, DarkNavigationScrim) { dark },
        )
        onDispose {}
    }
}

private val LightNavigationScrim = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DarkNavigationScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
