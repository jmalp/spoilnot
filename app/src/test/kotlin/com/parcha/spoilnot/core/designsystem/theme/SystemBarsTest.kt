package com.parcha.spoilnot.core.designsystem.theme

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.core.view.WindowCompat
import com.parcha.spoilnot.core.prefs.ThemeMode
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The status and navigation bar icons follow Settings > Appearance, not the phone's dark mode (DESIGN 6.4, after v1,
 * 2026-12-04): dark icons when the app is light, light icons when it is dark, and they change with the setting.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SystemBarsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var mode by mutableStateOf(ThemeMode.System)
    private var colors by mutableStateOf(ColorTheme.SpoilNot)

    private fun show(themeMode: ThemeMode) {
        mode = themeMode
        compose.setContent {
            SpoilNotAppTheme(themeMode = mode, colorTheme = colors) {
                Box(Modifier.fillMaxSize().background(SpoilNotSurfaces.current.page))
            }
        }
        compose.waitForIdle()
    }

    /** Light bars mean dark icons; checks the status bar and the navigation bar together. */
    private fun assertDarkIcons(expected: Boolean, case: String) {
        val window = compose.activity.window
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        assertEquals("$case: status bar", expected, controller.isAppearanceLightStatusBars)
        assertEquals("$case: navigation bar", expected, controller.isAppearanceLightNavigationBars)
    }

    @Test
    @Config(qualifiers = "notnight")
    fun `light phone - Light and System give dark icons, Dark light icons`() {
        show(ThemeMode.Light)
        assertDarkIcons(true, "Light")
        mode = ThemeMode.Dark
        compose.waitForIdle()
        assertDarkIcons(false, "Dark")
        mode = ThemeMode.System
        compose.waitForIdle()
        assertDarkIcons(true, "System")
    }

    @Test
    @Config(qualifiers = "night")
    fun `dark phone - Dark and System give light icons, Light dark icons`() {
        show(ThemeMode.Light)
        assertDarkIcons(true, "Light")
        mode = ThemeMode.Dark
        compose.waitForIdle()
        assertDarkIcons(false, "Dark")
        mode = ThemeMode.System
        compose.waitForIdle()
        assertDarkIcons(false, "System")
    }

    @Test
    @Config(qualifiers = "night")
    fun `a color theme change keeps the icons`() {
        show(ThemeMode.Light)
        ColorTheme.entries.filter { it != ColorTheme.Wallpaper }.forEach { theme ->
            colors = theme
            compose.waitForIdle()
            assertDarkIcons(true, theme.id)
        }
    }

    /**
     * What is behind the bars: every screen's top is the page color, the tab bar is `surfaceContainer` (DESIGN 19.2)
     * and a recipe without a photo has its letter's block (a recipe's photo gets a band of the page color), so for
     * every fixed theme those must be light in light and dark in dark, with icons readable on them.
     */
    @Test
    fun `every fixed theme's page and tab bar suit the icons`() {
        val failures = ColorTheme.entries.filter { it != ColorTheme.Wallpaper }.flatMap { theme ->
            listOf(false, true).flatMap { dark ->
                val scheme = theme.scheme(dark)!!
                val icons = if (dark) Color.White else Color.Black
                listOf(
                    "page" to appSurfaces(scheme, dark).page,
                    "tab bar" to scheme.surfaceContainer,
                    // A recipe without a photo: its letter's block runs under the status bar (DESIGN 19.12).
                    "recipe block primaryContainer" to scheme.primaryContainer,
                    "recipe block secondaryContainer" to scheme.secondaryContainer,
                    "recipe block tertiaryContainer" to scheme.tertiaryContainer,
                    "recipe block surfaceContainerHigh" to scheme.surfaceContainerHigh,
                ).mapNotNull { (name, background) ->
                    val ratio = contrast(icons, background)
                    if (ratio >= MIN_ICON_CONTRAST) {
                        null
                    } else {
                        "${theme.id} ${if (dark) "dark" else "light"} $name: ${"%.2f".format(ratio)}"
                    }
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun contrast(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
    }

    private companion object {
        const val MIN_ICON_CONTRAST = 4.5f
    }
}
