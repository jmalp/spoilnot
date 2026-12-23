package com.parcha.spoilnot.feature.home.ui

import android.text.format.DateFormat
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.FabMenu
import com.parcha.spoilnot.core.designsystem.component.FabMenuAction
import com.parcha.spoilnot.core.designsystem.component.LoadError
import com.parcha.spoilnot.core.designsystem.component.LocalIsExpanded
import com.parcha.spoilnot.core.designsystem.component.OfflineBanner
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSnackbarHost
import com.parcha.spoilnot.core.designsystem.component.TabScaffold
import com.parcha.spoilnot.core.designsystem.component.listBottomPadding
import com.parcha.spoilnot.core.ui.MessageEffect
import com.parcha.spoilnot.feature.grocery.ui.StoresNow
import com.parcha.spoilnot.feature.home.domain.HomeSummary
import com.parcha.spoilnot.feature.household.domain.Member
import com.parcha.spoilnot.feature.insights.domain.InsightsSummary
import com.parcha.spoilnot.feature.pantry.domain.PantryFilter
import com.parcha.spoilnot.feature.pantry.domain.StockBatch
import com.parcha.spoilnot.feature.plan.domain.PlannedMeal
import com.parcha.spoilnot.feature.plan.domain.ThawHint
import com.parcha.spoilnot.feature.recipes.domain.UseItUpSuggestion
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Where the Home cards lead. */
class HomeNavigation(
    val openSettings: () -> Unit,
    val openPantry: (PantryFilter) -> Unit,
    val openGroceries: () -> Unit,
    val reviewJoinRequests: () -> Unit,
    val openInsights: () -> Unit = {},
    val openRecipe: (String) -> Unit = {},
    val openCookMode: (String) -> Unit = { openRecipe(it) },
    val openRecipes: () -> Unit = {},
    val openPlan: () -> Unit = {},
    /** The floating button's other choices (DESIGN 20.8): each opens its tab, ready to add one. */
    val addGroceryItem: () -> Unit = {},
    val addMeal: () -> Unit = {},
    val addRecipe: () -> Unit = {},
    val openPantryItem: (PantryFilter, String) -> Unit = { filter, _ -> openPantry(filter) },
    /** Shop, on the list with this id. */
    val openGroceryList: (String) -> Unit = {},
    val openPantryAdd: () -> Unit = { openPantry(PantryFilter.All) },
    /** Asks for notifications, or opens the system's settings for them (after v1, review UX-02). */
    val turnOnReminders: () -> Unit = {},
)

/**
 * Home's line above its title in a wide window (DESIGN 20.19): today as the phone's language writes a weekday with its date,
 * "Saturday, Nov 14" in American English.
 */
fun homeDate(date: LocalDate, locale: Locale): String =
    date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEMMMd"), locale))

@Composable
fun HomeScreen(
    navigation: HomeNavigation,
    pendingJoinRequests: Int,
    modifier: Modifier = Modifier,
    remindersOff: Boolean = false,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    MessageEffect(viewModel.messages, snackbar, onUndo = viewModel::undo)
    // A start ends when Home's cards (or its error) replace the skeleton, not at the first frame: Android records
    // that as the time to full display, and StartupBenchmark measures it (DESIGN 13.1, after v1 review PERF-05).
    ReportDrawnWhen { state.summary != null || state.loadFailed }
    val locale = LocalConfiguration.current.locales[0]
    var addMenuOpen by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val scrolled by remember { derivedStateOf { scroll.value > 0 } }
    TabScaffold(
        title = stringResource(R.string.tab_home),
        eyebrow = state.today.takeIf { it != LocalDate.MIN }?.let { homeDate(it, locale) },
        onOpenSettings = navigation.openSettings,
        scrolled = scrolled,
        // A wide window has Add item in its rail and each tab's own buttons (DESIGN 20.19).
        fabMenu = if (LocalIsExpanded.current) {
            null
        } else {
            { HomeAddMenu(addMenuOpen, onOpenChange = { addMenuOpen = it }, navigation) }
        },
        snackbarHost = { SpoilNotSnackbarHost(snackbar) },
        modifier = modifier.testTag("screen_home"),
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (state.loadFailed) {
                LoadError(onRetry = viewModel::retryLoad)
            } else {
                OfflineBanner(offline = state.offline && state.summary != null)
            }
            Column(
                Modifier
                    .verticalScroll(scroll)
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = if (LocalIsExpanded.current) 16.dp else listBottomPadding(),
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (stores.isNotEmpty()) StoresNow(stores, navigation.openGroceryList)
                if (pendingJoinRequests > 0) JoinRequestsCard(pendingJoinRequests, navigation.reviewJoinRequests)
                val summary = state.summary
                if (summary == null) {
                    if (!state.loadFailed) SkeletonCards()
                } else {
                    HomeCards(
                        summary = summary,
                        today = state.today,
                        myUid = state.myUid,
                        navigation = navigation,
                        insights = state.insights,
                        useItUp = state.useItUp,
                        todayMeals = state.todayMeals,
                        thawHints = state.thawHints,
                        members = state.members,
                        remindersOff = remindersOff,
                        recipesEmpty = state.recipesEmpty,
                        tonightRecipe = state.tonightRecipe,
                        onMoveToFridge = viewModel::moveToFridge,
                        onUsedUp = viewModel::usedUp,
                        cookedQuestion = state.cooked?.meal?.title,
                        onCooked = { state.cooked?.let(viewModel::cooked) },
                        onNotCooked = { state.cooked?.let(viewModel::notCooked) },
                    )
                }
            }
        }
    }
}

/** Home's floating button (DESIGN 20.8): what to add, each on the tab it belongs to. */
@Composable
private fun HomeAddMenu(open: Boolean, onOpenChange: (Boolean) -> Unit, navigation: HomeNavigation) {
    FabMenu(
        open = open,
        onOpenChange = onOpenChange,
        name = stringResource(R.string.home_add),
        actions = listOf(
            FabMenuAction(
                stringResource(R.string.home_add_pantry_item),
                Icons.Outlined.Kitchen,
                "home_add_pantry_item",
                navigation.openPantryAdd,
            ),
            FabMenuAction(
                stringResource(R.string.home_add_grocery_item),
                Icons.Outlined.ShoppingCart,
                "home_add_grocery_item",
                navigation.addGroceryItem,
            ),
            FabMenuAction(
                stringResource(R.string.home_add_meal),
                Icons.Outlined.CalendarMonth,
                "home_add_meal",
                navigation.addMeal,
            ),
            FabMenuAction(
                stringResource(R.string.home_add_recipe),
                Icons.AutoMirrored.Outlined.MenuBook,
                "home_add_recipe",
                navigation.addRecipe,
            ),
        ),
        modifier = Modifier.testTag("fab_home_add"),
    )
}

/**
 * Home's cards (DESIGN 20.8), in one column on a phone and two in a wide window, each in the phone's order. [todayMeals]
 * is null until the plan has loaded, so Tonight doesn't offer to plan a dinner that is planned.
 */
@Composable
internal fun HomeCards(
    summary: HomeSummary,
    today: LocalDate,
    myUid: String,
    navigation: HomeNavigation,
    insights: InsightsSummary? = null,
    useItUp: List<UseItUpSuggestion> = emptyList(),
    todayMeals: List<PlannedMeal>? = null,
    members: List<Member> = emptyList(),
    remindersOff: Boolean = false,
    recipesEmpty: Boolean = false,
    tonightRecipe: TonightRecipe? = null,
    thawHints: List<ThawHint> = emptyList(),
    onMoveToFridge: (StockBatch) -> Unit = {},
    onUsedUp: (StockBatch) -> Unit = {},
    cookedQuestion: String? = null,
    onCooked: () -> Unit = {},
    onNotCooked: () -> Unit = {},
) {
    if (summary.pantryEmpty && summary.groceryCount == 0 && recipesEmpty) StartHereCard(navigation)
    if (cookedQuestion != null) CookedQuestionCard(cookedQuestion, onCooked, onNotCooked)
    val attention = @Composable { NeedsAttentionCard(summary, today, navigation, remindersOff, onUsedUp) }
    val tonight = @Composable {
        if (todayMeals != null) {
            TonightCard(todayMeals, tonightRecipe, thawHints, members, myUid, navigation, onMoveToFridge)
        }
    }
    val used = @Composable { insights?.let { UsedBeforeExpiringCard(it, navigation.openInsights) } }
    val rescue = @Composable {
        if (useItUp.isNotEmpty()) RescueRecipes(useItUp, today, navigation.openRecipe)
    }
    val groceries = @Composable { GroceriesRow(summary, navigation.openGroceries) }
    val activity = @Composable { RecentActivity(summary.recent, myUid) }
    if (LocalIsExpanded.current) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(7f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                attention()
                tonight()
                rescue()
            }
            Column(Modifier.weight(5f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                used()
                groceries()
                activity()
            }
        }
    } else {
        attention()
        tonight()
        used()
        rescue()
        groceries()
        activity()
    }
}
