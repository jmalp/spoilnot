package com.parcha.spoilnot

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parcha.spoilnot.core.designsystem.theme.ColorTheme
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotAppTheme
import com.parcha.spoilnot.core.firebase.RequestEmulatorNetworkAccess
import com.parcha.spoilnot.core.navigation.DeepLink
import com.parcha.spoilnot.core.navigation.DeepLinkRouter
import com.parcha.spoilnot.core.navigation.SpoilNotRoot
import com.parcha.spoilnot.core.prefs.AppPreferences
import com.parcha.spoilnot.core.prefs.ThemeMode
import com.parcha.spoilnot.feature.grocery.domain.SharedGroceryText
import com.parcha.spoilnot.feature.grocery.domain.StoreModeTracker
import com.parcha.spoilnot.feature.household.domain.Session
import com.parcha.spoilnot.feature.household.domain.SessionManager
import com.parcha.spoilnot.feature.recipes.domain.SourceUrl
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var deepLinks: DeepLinkRouter

    @Inject lateinit var preferences: AppPreferences

    @Inject lateinit var sessionManager: SessionManager

    @Inject lateinit var storeMode: StoreModeTracker

    /** A notification, a share or an invite brought the app up: it decides what shows (DESIGN 20.15). */
    private var fromLink = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // The splash stays until the session is known (usually from the local cache in a few hundred
        // milliseconds), so the app does not flash a spinner; never longer than SPLASH_MAX_MS.
        val start = SystemClock.uptimeMillis()
        installSplashScreen().setKeepOnScreenCondition {
            sessionManager.session.value == Session.Loading && SystemClock.uptimeMillis() - start < SPLASH_MAX_MS
        }
        // The phone's light or dark until the app's own setting is read (SpoilNotAppTheme, DESIGN 6.4).
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A tapped digest opens the app with the FCM data as extras (DESIGN 10.2); a share brings a link (11.1).
        if (savedInstanceState == null) open(intent)
        setContent {
            val themeMode by preferences.themeMode.collectAsStateWithLifecycle(ThemeMode.System)
            val colorTheme by preferences.colorTheme.collectAsStateWithLifecycle(ColorTheme.Wallpaper)
            // Also sets the system bars' icons from the app's light or dark, not the phone's (DESIGN 6.4).
            SpoilNotAppTheme(themeMode = themeMode, colorTheme = colorTheme) {
                RequestEmulatorNetworkAccess()
                SpoilNotRoot(Modifier.semantics { testTagsAsResourceId = EXPOSE_TEST_TAGS })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        open(intent)
    }

    private fun open(intent: Intent) {
        val link = linkFrom(intent) ?: return
        fromLink = true
        deepLinks.open(link)
    }

    // Store mode looks at the phone's location only between these two (DESIGN 20.15).
    override fun onResume() {
        super.onResume()
        storeMode.onResume(fromLink)
        fromLink = false
    }

    override fun onPause() {
        storeMode.onPause()
        super.onPause()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        storeMode.onUserInteraction()
    }

    private fun linkFrom(intent: Intent): DeepLink? = when {
        intent.action == Intent.ACTION_SEND -> {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            val url = SourceUrl.fromSharedText(sharedText)
            if (url != null) {
                DeepLink.ImportRecipe(url)
            } else {
                val items = SharedGroceryText.parse(sharedText)
                if (items.isNotEmpty()) {
                    DeepLink.Groceries(quickAddItems = items)
                } else {
                    DeepLink.ImportRecipe(null)
                }
            }
        }

        intent.data != null -> {
            val data = checkNotNull(intent.data)
            val joinCode = data.getQueryParameter("join") ?: data.getQueryParameter("code")
            val addParam = data.getQueryParameter("add")
            when {
                !joinCode.isNullOrBlank() -> DeepLink.JoinHousehold(joinCode)

                !addParam.isNullOrBlank() || data.path == DeepLink.GROCERIES -> {
                    val items = if (addParam.isNullOrBlank()) emptyList() else SharedGroceryText.parse(addParam)
                    val store = data.getQueryParameter("store")?.takeIf { it.isNotBlank() }
                    val inStore = data.getQueryParameter("inStore") == "1"
                    val checkout = data.getQueryParameter("checkout") == "1"
                    DeepLink.Groceries(
                        listId = store,
                        inStore = inStore,
                        openCheckout = checkout,
                        quickAddItems = items,
                    )
                }

                else -> DeepLink.parse(intent.getStringExtra(DeepLink.EXTRA_ROUTE))
            }
        }

        else -> DeepLink.parse(intent.getStringExtra(DeepLink.EXTRA_ROUTE))
    }

    private companion object {
        const val SPLASH_MAX_MS = 1_500L

        /**
         * The benchmark build shows the screens' test tags to UI Automator as resource ids, so the baseline profile
         * journey can check that each step opened its screen (DESIGN 13.1, after v1 review PERF-06). Other builds
         * don't.
         */
        val EXPOSE_TEST_TAGS = BuildConfig.BUILD_TYPE == "benchmark"
    }
}
