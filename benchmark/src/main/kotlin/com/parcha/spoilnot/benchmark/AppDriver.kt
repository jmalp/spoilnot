package com.parcha.spoilnot.benchmark

import android.os.Build
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

/** The dev benchmark build: release code that talks to the local Firebase emulators. */
const val TARGET_PACKAGE = "com.parcha.spoilnot.dev"

/**
 * The emulator-only account with 500 batches, a long grocery list, recipes, a plan and six months of counts, created
 * by `PantryScrollPerfTest` in the app's instrumented tests (run it once with `-e perf true` before generating or
 * benchmarking; docs/RUNBOOK.md).
 */
private const val PERF_EMAIL = "perf-500@example.com"
private const val PERF_PASSWORD = "correct-horse-battery"

private const val TIMEOUT_MS = 20_000L

/** Grants what the app would otherwise ask for, so no system dialog covers it. */
fun MacrobenchmarkScope.grantPermissions() {
    val permissions = buildList {
        if (Build.VERSION.SDK_INT >= 37) add("android.permission.ACCESS_LOCAL_NETWORK")
        if (Build.VERSION.SDK_INT >= 33) add("android.permission.POST_NOTIFICATIONS")
    }
    permissions.forEach { device.executeShellCommand("pm grant $packageName $it") }
}

/**
 * Signs in to the perf household when the app shows the welcome screen (does nothing when already signed in), then
 * skips the app tour if it shows.
 */
fun MacrobenchmarkScope.signInIfNeeded() {
    device.wait(Until.hasObject(By.text(Pattern.compile("Pantry|Sign in"))), TIMEOUT_MS)
    val signIn = device.findObject(button("Sign in")) ?: return skipTourIfShown()
    signIn.click()
    type(field("Email"), PERF_EMAIL)
    type(field("Password"), PERF_PASSWORD)
    device.pressBack() // close the keyboard so the button is visible
    // The screen title also says "Sign in", so look for the clickable button.
    device.wait(Until.findObject(button("Sign in")), TIMEOUT_MS)?.click()
    check(device.wait(Until.hasObject(By.text("Pantry")), TIMEOUT_MS)) {
        "Sign-in failed: run PantryScrollPerfTest with -e perf true first, with the emulators running"
    }
    skipTourIfShown()
}

/** Skips the app tour (DESIGN 5.8) when it shows, so it never covers what is being measured. */
fun MacrobenchmarkScope.skipTourIfShown() {
    device.wait(Until.findObject(button("Skip tour")), 2_000L)?.click()
    device.waitForIdle()
}

/** A Compose button: the clickable node around the label. */
internal fun button(label: String) = By.clickable(true).hasDescendant(By.text(label))

private fun MacrobenchmarkScope.field(label: String): UiObject2 =
    checkNotNull(device.wait(Until.findObject(By.text(label)), TIMEOUT_MS)) { "No $label field" }

private fun MacrobenchmarkScope.type(field: UiObject2, text: String) {
    field.click()
    device.executeShellCommand("input text $text")
}

/**
 * A screen's test tag, which the benchmark build shows to UI Automator as its resource id (MainActivity). Windows of
 * their own (sheets, dialogs) don't get it, so they are found by their text.
 */
internal fun screen(tag: String) = By.res(tag)

/** Fails the journey with [what] unless [selector] shows within the timeout, so no step passes without doing it. */
internal fun MacrobenchmarkScope.expect(selector: BySelector, what: String) {
    check(device.wait(Until.hasObject(selector), TIMEOUT_MS)) { "$what didn't show" }
}

/** Opens a tab by its label and checks that its screen (`screen_<label>`, Shop's is `screen_groceries`) shows. */
fun MacrobenchmarkScope.openTab(label: String) {
    val tab = checkNotNull(device.wait(Until.findObject(By.text(label)), TIMEOUT_MS)) { "No $label tab" }
    tab.click()
    expect(screen(if (label == "Shop") "screen_groceries" else "screen_${label.lowercase()}"), "The $label tab")
    device.waitForIdle()
}

/** Waits until Home shows its cards, not the loading skeleton (Home then reports itself drawn, DESIGN 13.1). */
fun MacrobenchmarkScope.awaitHomeCards() = expect(screen("card_home_attention"), "Home's cards")

/**
 * Flings the current screen's list down and back up with screen swipes. Swipes keep no reference to the list, which
 * the app redraws as data arrives (a held UiObject2 goes stale).
 */
fun MacrobenchmarkScope.flingList(times: Int = 3) {
    val x = device.displayWidth / 2
    val low = device.displayHeight * 3 / 4
    val high = device.displayHeight / 4
    repeat(times) {
        device.swipe(x, low, x, high, FLING_STEPS)
        device.waitForIdle()
    }
    repeat(times) {
        device.swipe(x, high, x, low, FLING_STEPS)
        device.waitForIdle()
    }
}

/** Swipe steps take about 5 ms each, so 10 steps is a quick fling. */
private const val FLING_STEPS = 10

/**
 * Taps [target] until [opened] shows, at most three times, and says whether it did. A tap right after a fling only
 * stops the fling in Compose, so the first tap can do nothing, and a row found while a list still settles can be
 * gone by the time it is tapped (`StaleObjectException`), which counts as a tap that did nothing.
 */
internal fun MacrobenchmarkScope.tapUntil(target: BySelector, opened: BySelector): Boolean {
    repeat(3) {
        val found = device.wait(Until.findObject(target), TIMEOUT_MS) ?: return false
        try {
            found.click()
        } catch (_: StaleObjectException) {
            return@repeat
        }
        if (device.wait(Until.hasObject(opened), OPEN_TIMEOUT_MS)) return true
    }
    return false
}

/**
 * Presses Back while [shown] is on screen, at most twice (the keyboard, then the window), so a Back never leaves the
 * tab, or the app, by mistake. Fails when it is still there, and then checks that [back] shows again.
 */
internal fun MacrobenchmarkScope.close(shown: BySelector, back: BySelector, what: String) {
    repeat(2) {
        if (!device.hasObject(shown)) return@repeat
        device.pressBack()
        device.wait(Until.gone(shown), OPEN_TIMEOUT_MS)
    }
    check(!device.hasObject(shown)) { "$what didn't close" }
    expect(back, "The screen under $what")
    device.waitForIdle()
}

internal const val OPEN_TIMEOUT_MS = 5_000L

/**
 * Opens the Add item window from the Pantry tab and closes it again. The floating button is found by its name, which
 * it has had since after-v1 review A11Y-01 (before that the journey never found it and skipped the step).
 */
fun MacrobenchmarkScope.openAndCloseAddItem() {
    val opened = By.text("Name")
    check(tapUntil(By.text("Add item"), opened)) { "Pantry's Add item didn't open" }
    close(opened, screen("screen_pantry"), "Add item")
}

/** Opens the add sheet of the first slot on the Plan tab (DESIGN 5.9) and closes it again. */
fun MacrobenchmarkScope.openAndCloseAddMeal() {
    val opened = By.text("Who's cooking?")
    check(tapUntil(By.descStartsWith("Add to "), opened)) { "Plan's add sheet didn't open" }
    close(opened, screen("screen_plan"), "Plan's add sheet")
}

/** Opens Your kitchen from Home's card, flings it and comes back. */
fun MacrobenchmarkScope.openAndCloseInsights() {
    openInsights()
    flingList(times = 1)
    closeInsights()
}

/**
 * Opens Your kitchen from Home's card. Since the new look (DESIGN 19) the whole card is the button, with no "See your
 * kitchen" label to find, so it is found by its test tag.
 */
fun MacrobenchmarkScope.openInsights() {
    val card = screen("card_home_insights")
    device.findObject(By.scrollable(true))?.scrollUntil(Direction.DOWN, Until.findObject(card))
    check(tapUntil(card, screen("screen_insights"))) { "Your kitchen didn't open from Home" }
}

/** Goes back from Your kitchen to Home. */
fun MacrobenchmarkScope.closeInsights() = close(screen("screen_insights"), screen("screen_home"), "Your kitchen")
