package com.parcha.spoilnot.feature.grocery.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.parcha.spoilnot.testing.setThemed
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The banner after leaving a store (DESIGN 5.3): its Unpack and Cancel are text on the card, at least 4.5:1 in every
 * color theme (DESIGN 6.4). They were in the theme's primary, which only has to stand out on the page: with the
 * wallpaper's colors on Android 17 in the dark, the card is light and so is primary, 1.1:1 (review UI-02).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ExitStoreUnpackBannerTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(dark: Boolean, checked: Int = 1) =
        compose.setThemed(dark = dark, fontScale = 1f) { ExitStoreUnpackBanner("FreshMart", checked, {}, {}) }

    /** The wallpaper scheme measured on a Pixel 8 emulator (Android 17, default wallpaper) in the dark. */
    @Test
    fun theButtonsAreReadableOnALightCardInTheDark() {
        compose.setThemed(dark = true, fontScale = 1f) {
            val scheme = MaterialTheme.colorScheme.copy(
                primary = Color(0xFFC4D1F2),
                tertiaryContainer = Color(0xFFE7D4FA),
                onTertiaryContainer = Color(0xFF65527A),
            )
            MaterialTheme(colorScheme = scheme) { ExitStoreUnpackBanner("FreshMart", 1, {}, {}) }
        }
        assertReadable(compose.onNodeWithTag("grocery_exit_unpack_action"), "Unpack")
        assertReadable(compose.onNodeWithText("Cancel"), "Cancel")
    }

    @Test
    fun theButtonsAreReadableInTheDarkTheme() {
        show(dark = true)
        assertReadable(compose.onNodeWithTag("grocery_exit_unpack_action"), "Unpack")
        assertReadable(compose.onNodeWithText("Cancel"), "Cancel")
    }

    @Test
    fun theButtonsAreReadableInTheLightTheme() {
        show(dark = false)
        assertReadable(compose.onNodeWithTag("grocery_exit_unpack_action"), "Unpack")
        assertReadable(compose.onNodeWithText("Cancel"), "Cancel")
    }

    @Test
    fun oneItemIsOneItem() {
        show(dark = false)
        compose.onNodeWithText("Finished at FreshMart? Unpack 1 item to Pantry").assertExists()
    }

    @Test
    fun moreItemsArePlural() {
        show(dark = false, checked = 3)
        compose.onNodeWithText("Finished at FreshMart? Unpack 3 items to Pantry").assertExists()
    }

    /** The button's text against its corner, which is the card: the strongest pixel is the text's own color. */
    private fun assertReadable(button: SemanticsNodeInteraction, what: String) {
        val image = button.captureToImage().asAndroidBitmap()
        val card = Color(image.getPixel(1, image.height / 2))
        var best = 1.0
        for (x in 0 until image.width) {
            for (y in 0 until image.height) best = max(best, contrast(Color(image.getPixel(x, y)), card))
        }
        assertTrue("$what is %.2f:1 on the card".format(best), best >= TEXT)
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return (max(la, lb) / min(la, lb)).toDouble()
    }

    private companion object {
        /** WCAG AA for body text (DESIGN 6.4). */
        const val TEXT = 4.5
    }
}
