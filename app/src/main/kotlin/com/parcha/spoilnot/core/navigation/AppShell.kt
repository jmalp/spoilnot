package com.parcha.spoilnot.core.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.CoachMarks
import com.parcha.spoilnot.core.designsystem.component.ExpandedMinWidth
import com.parcha.spoilnot.core.designsystem.component.LocalCoachMarks
import com.parcha.spoilnot.core.designsystem.component.LocalFloatingButtonRoom
import com.parcha.spoilnot.core.designsystem.component.LocalIsExpanded
import com.parcha.spoilnot.core.designsystem.component.MaxContentWidth
import com.parcha.spoilnot.core.designsystem.component.SettingsButton
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSnackbarHost
import com.parcha.spoilnot.core.designsystem.component.coachMark
import com.parcha.spoilnot.core.designsystem.component.rememberScreenReaderOn
import com.parcha.spoilnot.core.designsystem.motion.Motion
import com.parcha.spoilnot.core.designsystem.motion.StretchOverscrollWarmUp
import com.parcha.spoilnot.core.designsystem.motion.rememberReduceMotion
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.core.ui.MessageEffect
import com.parcha.spoilnot.core.ui.showWithAction
import com.parcha.spoilnot.feature.grocery.domain.StoreModeEvent
import com.parcha.spoilnot.feature.grocery.ui.GroceriesScreen
import com.parcha.spoilnot.feature.home.ui.HomeNavigation
import com.parcha.spoilnot.feature.home.ui.HomeScreen
import com.parcha.spoilnot.feature.household.domain.Role
import com.parcha.spoilnot.feature.household.domain.Session
import com.parcha.spoilnot.feature.household.ui.HouseholdSettingsScreen
import com.parcha.spoilnot.feature.insights.ui.InsightsScreen
import com.parcha.spoilnot.feature.notifications.ui.NotificationExplainer
import com.parcha.spoilnot.feature.notifications.ui.NotificationSettingsScreen
import com.parcha.spoilnot.feature.notifications.ui.RemindersViewModel
import com.parcha.spoilnot.feature.notifications.ui.rememberTurnOnNotifications
import com.parcha.spoilnot.feature.pantry.domain.PantryFilter
import com.parcha.spoilnot.feature.pantry.ui.LocalUnits
import com.parcha.spoilnot.feature.pantry.ui.PantryScreen
import com.parcha.spoilnot.feature.plan.ui.PlanNavigation
import com.parcha.spoilnot.feature.plan.ui.PlanScreen
import com.parcha.spoilnot.feature.recipes.domain.RecipeContent
import com.parcha.spoilnot.feature.recipes.ui.CookModeScreen
import com.parcha.spoilnot.feature.recipes.ui.RecipeBrowserScreen
import com.parcha.spoilnot.feature.recipes.ui.RecipeDetailScreen
import com.parcha.spoilnot.feature.recipes.ui.RecipeEditScreen
import com.parcha.spoilnot.feature.recipes.ui.RecipeImportScreen
import com.parcha.spoilnot.feature.recipes.ui.RecipesNavigation
import com.parcha.spoilnot.feature.recipes.ui.RecipesScreen
import com.parcha.spoilnot.feature.settings.ui.AboutScreen
import com.parcha.spoilnot.feature.settings.ui.SettingsScreen
import com.parcha.spoilnot.feature.tutorial.domain.TourEvent
import com.parcha.spoilnot.feature.tutorial.domain.TourTab
import com.parcha.spoilnot.feature.tutorial.domain.TourTarget
import com.parcha.spoilnot.feature.tutorial.ui.TourOverlay
import com.parcha.spoilnot.feature.tutorial.ui.TourViewModel
import kotlinx.coroutines.launch

/** Waiting join requests, shown as a badge on the Settings avatar for the owner (DESIGN 5.1). */
val LocalJoinRequestCount = compositionLocalOf { 0 }

/** What Home's floating button asked another tab to start adding (DESIGN 20.8). */
private enum class HomeAdd { GroceryItem, Meal, Recipe }

/** The signed-in app: five tabs in a bottom navigation bar, each with its own back stack (DESIGN 6.2). */
@Composable
fun AppShell(
    session: Session.InHousehold,
    modifier: Modifier = Modifier,
    shellViewModel: ShellViewModel = hiltViewModel(),
    tourViewModel: TourViewModel = hiltViewModel(),
    remindersViewModel: RemindersViewModel = hiltViewModel(),
) {
    val tourStep by tourViewModel.step.collectAsStateWithLifecycle()
    // Reminders on this phone (after v1, review UX-02): asked on any tab, and Home says when they are off.
    val reminders by remindersViewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        remindersViewModel.refresh()
        onPauseOrDispose { }
    }
    val askSystem = rememberTurnOnNotifications(onFinished = remindersViewModel::turnOnFinished)
    val turnOnReminders = {
        remindersViewModel.turnOnStarted()
        askSystem()
    }
    // A tap on a marked element can move a follow-along step on (DESIGN 5.8).
    val coachMarks = remember {
        CoachMarks { key ->
            TourTarget.entries.firstOrNull { it.key == key }?.let { tourViewModel.on(TourEvent.TargetTapped(it)) }
        }
    }
    val pendingJoinRequests by shellViewModel.pendingJoinRequests.collectAsStateWithLifecycle()
    val shellSnackbar = remember { SnackbarHostState() }
    MessageEffect(shellViewModel.messages, shellSnackbar, onUndo = {})
    val deepLink by shellViewModel.deepLink.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(TabNavigator.START) }
    val backStacks = TopLevelDestination.entries.associateWith { tab -> key(tab) { rememberNavBackStack(tab.root) } }
    // Counted when the Plan tab is left, so it shows today again on return (DESIGN 20.11).
    var planVisits by rememberSaveable { mutableIntStateOf(0) }
    val navigator = remember(backStacks) {
        val showTab = { tab: TopLevelDestination ->
            if (currentTab == TopLevelDestination.Plan) planVisits++
            currentTab = tab
        }
        TabNavigator(backStacks, { currentTab }, showTab, closesOnLeave = ::isSettingsScreen)
    }

    val openSettings = { navigator.navigate(SettingsRoute(navigator.currentTab)) }
    // Each tour step starts on its tab, at its root (Next may move on to another one): taken from Settings, the
    // Home step must close Settings on the Home tab too, or it points at nothing.
    LaunchedEffect(tourStep) {
        tourStep?.tab?.let { tab -> navigator.showRoot(tab.destination()) }
    }
    // A tapped digest or a Home card opens the Pantry tab at its root; the Pantry screen applies the filter.
    LaunchedEffect(deepLink) {
        when (val link = deepLink) {
            is DeepLink.Pantry -> {
                navigator.showRoot(TopLevelDestination.Pantry)
                shellViewModel.navigated(link)
            }

            is DeepLink.Plan -> {
                navigator.showRoot(TopLevelDestination.Plan)
                shellViewModel.navigated(link)
                shellViewModel.consume(link)
            }

            is DeepLink.Groceries -> {
                navigator.showRoot(TopLevelDestination.Groceries)
                shellViewModel.navigated(link)
                if (link.listId == null && !link.inStore && !link.openCheckout && link.quickAddItems.isEmpty()) {
                    shellViewModel.consume(link)
                }
            }

            // A link shared from another app opens its preview on the Recipes tab (DESIGN 11.1).
            is DeepLink.ImportRecipe -> {
                navigator.showRoot(TopLevelDestination.Recipes)
                navigator.navigate(RecipeImportRoute(link.url, TopLevelDestination.Recipes))
                shellViewModel.navigated(link)
                shellViewModel.consume(link)
            }

            // Already inside a household, so a join link doesn't navigate away from the shell.
            is DeepLink.JoinHousehold -> {
                shellViewModel.navigated(link)
                shellViewModel.consume(link)
            }

            null -> Unit
        }
    }
    // Store mode started or ended (DESIGN 20.15): said on any tab. Shop opens by itself only when the app just opened
    // at the store; otherwise the message has the button.
    val resources = LocalResources.current
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(shellViewModel) {
        shellViewModel.storeMessages.collect { (notice, unpack, shared) ->
            val event = notice.event
            val showList = { shellViewModel.open(DeepLink.Groceries(listId = event.listId)) }
            val opens = notice.opensShop && tourViewModel.step.value == null
            if (opens) showList()
            if (notice.quiet) return@collect
            val onShop = opens || navigator.currentTab == TopLevelDestination.Groceries
            launch {
                when (event) {
                    is StoreModeEvent.Arrived -> {
                        val text = resources.getString(
                            if (shared) R.string.store_arrived_shared else R.string.store_arrived,
                            event.storeName,
                        )
                        if (onShop) {
                            shellSnackbar.showSnackbar(text)
                        } else {
                            val button = resources.getString(R.string.store_open_list)
                            if (shellSnackbar.showWithAction(text, button, accessibility)) showList()
                        }
                    }

                    is StoreModeEvent.Left -> {
                        val text = resources.getString(R.string.store_left, event.storeName)
                        if (unpack == 0) {
                            shellSnackbar.showSnackbar(text)
                        } else {
                            val button = resources.getQuantityString(R.plurals.store_unpack, unpack, unpack)
                            if (shellSnackbar.showWithAction(text, button, accessibility)) {
                                shellViewModel.open(DeepLink.Groceries(listId = event.listId, openCheckout = true))
                            }
                        }
                    }
                }
            }
        }
    }
    val leftAtStore by shellViewModel.leftAtStore.collectAsStateWithLifecycle()
    // Saved, so a screen that is still loading when the phone rotates starts adding all the same.
    var homeAdd by rememberSaveable { mutableStateOf<HomeAdd?>(null) }
    val startAdding = { what: HomeAdd, tab: TopLevelDestination ->
        homeAdd = what
        navigator.showRoot(tab)
    }
    val startedAdding = { homeAdd = null }
    val openRecipe = { id: String -> navigator.navigate(RecipeDetailRoute(id, navigator.currentTab)) }
    val provider = entryProvider<NavKey> {
        entry<HomeRoute>(metadata = onTab(TopLevelDestination.Home)) {
            HomeScreen(
                navigation = HomeNavigation(
                    openSettings = openSettings,
                    openPantry = { filter -> shellViewModel.open(DeepLink.Pantry(filter)) },
                    openPantryAdd = { shellViewModel.open(DeepLink.Pantry(PantryFilter.All, openAdd = true)) },
                    addGroceryItem = { startAdding(HomeAdd.GroceryItem, TopLevelDestination.Groceries) },
                    addMeal = { startAdding(HomeAdd.Meal, TopLevelDestination.Plan) },
                    addRecipe = { startAdding(HomeAdd.Recipe, TopLevelDestination.Recipes) },
                    openPantryItem = { filter, batchId -> shellViewModel.open(DeepLink.Pantry(filter, batchId)) },
                    openGroceries = { navigator.showRoot(TopLevelDestination.Groceries) },
                    openGroceryList = { shellViewModel.open(DeepLink.Groceries(listId = it)) },
                    reviewJoinRequests = { navigator.navigate(HouseholdSettingsRoute(navigator.currentTab)) },
                    openInsights = { navigator.navigate(InsightsRoute(navigator.currentTab)) },
                    openRecipe = openRecipe,
                    openCookMode = { recipeId ->
                        navigator.navigate(CookModeRoute(recipeId, null, navigator.currentTab))
                    },
                    openRecipes = { navigator.showRoot(TopLevelDestination.Recipes) },
                    openPlan = { navigator.showRoot(TopLevelDestination.Plan) },
                    turnOnReminders = turnOnReminders,
                ),
                pendingJoinRequests = if (session.role == Role.Owner) pendingJoinRequests else 0,
                remindersOff = reminders.offOnThisPhone,
            )
        }
        entry<PantryRoute>(metadata = onTab(TopLevelDestination.Pantry)) { PantryScreen(onOpenSettings = openSettings) }
        entry<PlanRoute>(metadata = onTab(TopLevelDestination.Plan)) {
            PlanScreen(
                PlanNavigation(openSettings = openSettings, openRecipe = openRecipe),
                visit = planVisits,
                startAdding = homeAdd == HomeAdd.Meal,
                onStartedAdding = startedAdding,
            )
        }
        entry<RecipesRoute>(metadata = onTab(TopLevelDestination.Recipes)) {
            RecipesScreen(
                RecipesNavigation(
                    openSettings = openSettings,
                    openRecipe = openRecipe,
                    importLink = { navigator.navigate(RecipeImportRoute(it, navigator.currentTab)) },
                    openBrowser = { navigator.navigate(RecipeBrowserRoute(null, navigator.currentTab)) },
                    createManually = { navigator.navigate(RecipeEditRoute(null, navigator.currentTab)) },
                ),
                startAdding = homeAdd == HomeAdd.Recipe,
                onStartedAdding = startedAdding,
            )
        }
        entry<RecipeDetailRoute>(metadata = ::onItsTab) { key ->
            RecipeDetailScreen(
                recipeId = key.recipeId,
                onBack = { navigator.goBack() },
                onEdit = { navigator.navigate(RecipeEditRoute(key.recipeId, key.tab)) },
                onCook = { servings -> navigator.navigate(CookModeRoute(key.recipeId, servings, key.tab)) },
            )
        }
        entry<RecipeEditRoute>(metadata = ::onItsTab) { key ->
            RecipeEditScreen(
                recipeId = key.recipeId,
                prefill = key.prefill(),
                onBack = { navigator.goBack() },
                onSaved = { id ->
                    if (key.recipeId == null) navigator.replace(RecipeDetailRoute(id, key.tab)) else navigator.goBack()
                },
            )
        }
        entry<RecipeImportRoute>(metadata = ::onItsTab) { key ->
            RecipeImportScreen(
                url = key.url,
                onBack = { navigator.goBack() },
                onSaved = { navigator.replace(RecipeDetailRoute(it, key.tab)) },
                onOpenExisting = { navigator.replace(RecipeDetailRoute(it, key.tab)) },
                onTryBrowser = { url, prefill ->
                    navigator.replace(
                        RecipeBrowserRoute(
                            url,
                            key.tab,
                            fallback = true,
                            prefill.title.ifEmpty {
                                null
                            },
                            prefill.imageUrl,
                        ),
                    )
                },
            )
        }
        entry<RecipeBrowserRoute>(metadata = ::onItsTab) { key ->
            RecipeBrowserScreen(
                url = key.url,
                fallback = key.fallback,
                prefill = RecipeContent(
                    title = key.prefillTitle.orEmpty(),
                    imageUrl = key.prefillImageUrl,
                    sourceUrl = key.url,
                ),
                onBack = { navigator.goBack() },
                onOpenRecipe = openRecipe,
                onCreateManually = { p ->
                    navigator.navigate(
                        RecipeEditRoute(
                            null,
                            key.tab,
                            p.title.ifEmpty {
                                null
                            },
                            p.imageUrl,
                            p.sourceUrl,
                        ),
                    )
                },
            )
        }
        entry<CookModeRoute>(metadata = ::onItsTab) { key ->
            CookModeScreen(recipeId = key.recipeId, servings = key.servings, onBack = { navigator.goBack() })
        }
        entry<GroceriesRoute>(metadata = onTab(TopLevelDestination.Groceries)) {
            GroceriesScreen(
                onOpenSettings = openSettings,
                onOpenPantry = { navigator.showRoot(TopLevelDestination.Pantry) },
                startAdding = homeAdd == HomeAdd.GroceryItem,
                onStartedAdding = startedAdding,
            )
        }
        entry<SettingsRoute>(metadata = ::onItsTab) {
            SettingsScreen(
                onBack = { navigator.goBack() },
                onOpenHousehold = { navigator.navigate(HouseholdSettingsRoute(navigator.currentTab)) },
                onOpenNotifications = { navigator.navigate(NotificationSettingsRoute(navigator.currentTab)) },
                onOpenKitchen = { navigator.navigate(InsightsRoute(navigator.currentTab)) },
                onOpenAbout = { navigator.navigate(AboutRoute(navigator.currentTab)) },
            )
        }
        entry<AboutRoute>(metadata = ::onItsTab) { AboutScreen(onBack = { navigator.goBack() }) }
        entry<InsightsRoute>(metadata = ::onItsTab) { InsightsScreen(onBack = { navigator.goBack() }) }
        entry<NotificationSettingsRoute>(metadata = ::onItsTab) {
            NotificationSettingsScreen(onBack = { navigator.goBack() })
        }
        entry<HouseholdSettingsRoute>(metadata = ::onItsTab) {
            HouseholdSettingsScreen(onBack = { navigator.goBack() })
        }
    }

    // Decorate every tab's stack on every composition so saved state and ViewModels of hidden tabs survive.
    val entriesByTab: Map<TopLevelDestination, List<NavEntry<NavKey>>> =
        TopLevelDestination.entries.associateWith { tab ->
            key(tab) {
                rememberDecoratedNavEntries(
                    backStack = backStacks.getValue(tab),
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                    entryProvider = provider,
                )
            }
        }
    val visibleEntries = navigator.visible(entriesByTab::getValue)

    var tabBarHidden by remember { mutableStateOf(false) }
    val hideTabBar = remember { { hide: Boolean -> tabBarHidden = hide } }
    // The floating buttons on screen, so the shell's snackbar goes above them.
    val buttonRooms = remember { mutableStateMapOf<Any, Dp>() }
    val reportRoom = remember {
        { key: Any, room: Dp ->
            if (room == 0.dp) buttonRooms.remove(key) else buttonRooms[key] = room
            Unit
        }
    }
    val onTabRoot = backStacks.getValue(currentTab).size == 1

    BoxWithConstraints(modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= ExpandedMinWidth
        CompositionLocalProvider(
            LocalJoinRequestCount provides pendingJoinRequests,
            LocalUnits provides session.units,
            LocalCoachMarks provides coachMarks,
            LocalIsExpanded provides isExpanded,
            LocalHideTabBar provides hideTabBar,
            LocalFloatingButtonRoom provides reportRoom,
        ) {
            val reduceMotion = rememberReduceMotion()
            // TalkBack stays on the tour's card while it shows (review A11Y-10). Only with a screen reader on: a finger
            // still follows the tour by tapping the highlighted tab, and UI tests do the same through the tree.
            val screenReader = rememberScreenReaderOn()
            val onSelectTab: (TopLevelDestination) -> Unit = { tab ->
                navigator.selectTab(tab)
                tourViewModel.on(TourEvent.TabOpened(tab.tourTab()))
            }
            ShellLayout(
                modifier = Modifier.fillMaxSize(),
                expanded = isExpanded,
                hideBehindOverlay = tourStep != null && screenReader,
                bar = { barModifier ->
                    if (onTabRoot && !tabBarHidden) TabBar(currentTab, barModifier, leftAtStore, onSelectTab)
                },
                rail = { railModifier ->
                    TabRail(
                        currentTab = currentTab,
                        onSelect = onSelectTab,
                        onOpenSettings = openSettings,
                        onAddItem = { shellViewModel.open(DeepLink.Pantry(PantryFilter.All, openAdd = true)) },
                        onOpenInsights = { navigator.navigate(InsightsRoute(navigator.currentTab)) },
                        modifier = railModifier,
                        leftAtStore = leftAtStore,
                    )
                },
                overlay = { tourStep?.let { TourOverlay(it, coachMarks, tourViewModel::on) } },
            ) {
                // The quota banner is above the root (SpoilNotRoot), so it shows on every screen (after v1, REL-02).
                NavDisplay(
                    entries = visibleEntries,
                    onBack = { navigator.goBack() },
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = { screenChange(forward = true, newOnTop = true, reduceMotion) },
                    popTransitionSpec = { screenChange(forward = false, newOnTop = false, reduceMotion) },
                    predictivePopTransitionSpec = { screenChange(forward = false, newOnTop = false, reduceMotion) },
                )
                // Refused writes from any screen (after v1, REL-13) and store mode, above the bar and a floating button.
                SpoilNotSnackbarHost(
                    shellSnackbar,
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = buttonRooms.values.maxOrNull() ?: 0.dp)
                        .widthIn(max = MaxContentWidth),
                )
            }
            if (reminders.ask && tourStep == null) {
                NotificationExplainer(reminders.hour, onTurnOn = turnOnReminders, onLater = remindersViewModel::later)
            }
        }
    }
}

/**
 * A phone's navigation bar (DESIGN 20.7): five tabs, 64 dp tall on `surfaceContainer`, the chosen one's filled icon on
 * a `secondaryContainer` pill, every label always shown. [leftAtStore] is not null while this phone is at a store.
 */
@Composable
internal fun TabBar(
    currentTab: TopLevelDestination,
    modifier: Modifier = Modifier,
    leftAtStore: Int? = null,
    onSelect: (TopLevelDestination) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = ShortNavigationBarItemDefaults.colors(
        selectedIconColor = scheme.onSecondaryContainer,
        selectedTextColorTopIconPosition = scheme.onSurface,
        selectedIndicatorColor = scheme.secondaryContainer,
        unselectedIconColor = scheme.onSurfaceVariant,
        unselectedTextColor = scheme.onSurfaceVariant,
    )
    Box(modifier) {
        // Drawn first, so the bar's opaque surface covers it (DESIGN 13.1).
        StretchOverscrollWarmUp(Modifier.matchParentSize())
        ShortNavigationBar(Modifier.testTag("tab_bar"), containerColor = scheme.surfaceContainer) {
            TopLevelDestination.entries.forEach { tab ->
                val selected = tab == currentTab
                ShortNavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(tab) },
                    modifier = Modifier
                        .coachMark(tab.tourTarget()?.key ?: "tab_${tab.name}")
                        .storeDescription(tab, leftAtStore),
                    icon = { TabIcon(tab, selected, leftAtStore) },
                    label = { TabLabel(stringResource(tab.label)) },
                    colors = colors,
                )
            }
        }
    }
}

/** Material 3 Expressive NavigationRail on expanded screens (>= 840 dp), with emblem, Add item, Insights & Settings. */
@Composable
internal fun TabRail(
    currentTab: TopLevelDestination,
    onSelect: (TopLevelDestination) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    leftAtStore: Int? = null,
    onAddItem: (() -> Unit)? = null,
    onOpenInsights: (() -> Unit)? = null,
) {
    val colors = NavigationRailItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
        selectedTextColor = MaterialTheme.colorScheme.onSurface,
        indicatorColor = MaterialTheme.colorScheme.primary,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    NavigationRail(
        modifier = modifier.testTag("nav_rail"),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Spacer(Modifier.padding(top = 10.dp))
        Box(
            Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "S",
                style = SpoilNotText.CardTitle.copy(fontWeight = FontWeight.Black),
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
        if (onAddItem != null) {
            Spacer(Modifier.padding(top = 10.dp))
            FilledTonalIconButton(
                onClick = onAddItem,
                shape = RoundedCornerShape(16.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier.size(48.dp).testTag("rail_add_item"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_add_item))
            }
        }
        Spacer(Modifier.padding(top = 8.dp))
        TopLevelDestination.entries.forEach { tab ->
            val selected = tab == currentTab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(tab) },
                modifier = Modifier
                    .coachMark(tab.tourTarget()?.key ?: "tab_${tab.name}")
                    .storeDescription(tab, leftAtStore),
                icon = { TabIcon(tab, selected, leftAtStore) },
                label = { TabLabel(stringResource(tab.label)) },
                colors = colors,
            )
        }
        Spacer(Modifier.weight(1f))
        if (onOpenInsights != null) {
            IconButton(
                onClick = onOpenInsights,
                modifier = Modifier.padding(bottom = 4.dp).testTag("rail_insights"),
            ) {
                Icon(
                    Icons.Rounded.BarChart,
                    contentDescription = stringResource(R.string.rail_your_kitchen),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        SettingsButton(onOpenSettings, modifier = Modifier.padding(bottom = 12.dp))
    }
}

/** A tab's icon; Shop's is the storefront while this phone is at a store, with what is left to get (DESIGN 20.7). */
@Composable
private fun TabIcon(tab: TopLevelDestination, selected: Boolean, leftAtStore: Int?) {
    if (tab != TopLevelDestination.Groceries || leftAtStore == null) {
        Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = null)
        return
    }
    BadgedBox(
        badge = {
            // Shop itself says how many.
            if (!selected && leftAtStore > 0) {
                val density = LocalDensity.current
                val capped = Density(density.density, density.fontScale.coerceAtMost(TAB_LABEL_MAX_FONT_SCALE))
                CompositionLocalProvider(LocalDensity provides capped) {
                    Badge(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) { Text(leftAtStore.toString(), Modifier.clearAndSetSemantics { }) }
                }
            }
        },
    ) {
        Icon(if (selected) Icons.Rounded.Storefront else Icons.Outlined.Storefront, contentDescription = null)
    }
}

/** "Shop, in store, 4 left" for screen readers. */
@Composable
private fun Modifier.storeDescription(tab: TopLevelDestination, leftAtStore: Int?): Modifier {
    if (tab != TopLevelDestination.Groceries || leftAtStore == null) return this
    val description = if (leftAtStore == 0) {
        stringResource(R.string.store_tab_done)
    } else {
        pluralStringResource(R.plurals.store_tab_left, leftAtStore, leftAtStore)
    }
    return semantics { contentDescription = description }
}

private fun TourTab.destination(): TopLevelDestination = when (this) {
    TourTab.Home -> TopLevelDestination.Home
    TourTab.Pantry -> TopLevelDestination.Pantry
    TourTab.Plan -> TopLevelDestination.Plan
    TourTab.Recipes -> TopLevelDestination.Recipes
    TourTab.Groceries -> TopLevelDestination.Groceries
}

private fun TopLevelDestination.tourTab(): TourTab = TourTab.entries.first { it.destination() == this }

private fun TopLevelDestination.tourTarget(): TourTarget? = when (this) {
    TopLevelDestination.Home -> null
    TopLevelDestination.Pantry -> TourTarget.PantryTab
    TopLevelDestination.Plan -> TourTarget.PlanTab
    TopLevelDestination.Recipes -> TourTarget.RecipesTab
    TopLevelDestination.Groceries -> TourTarget.GroceriesTab
}

/** A failed import's title, image and link for Create manually (DESIGN 11.2). */
private fun RecipeEditRoute.prefill(): RecipeContent? =
    if (prefillTitle == null && prefillImageUrl == null && prefillSourceUrl == null) {
        null
    } else {
        RecipeContent(title = prefillTitle.orEmpty(), imageUrl = prefillImageUrl, sourceUrl = prefillSourceUrl)
    }

/**
 * How the shell moves between two screens (DESIGN 6.4): Material's shared axis within a tab, a single fade between
 * tabs (after v1, review PERF-09). [newOnTop] is false for a pop, which the navigation draws under the old screen.
 */
private fun AnimatedContentTransitionScope<Scene<NavKey>>.screenChange(
    forward: Boolean,
    newOnTop: Boolean,
    reduceMotion: Boolean,
): ContentTransform = if (initialState.tab() != targetState.tab()) {
    Motion.tabSwitch(newOnTop, reduceMotion)
} else {
    Motion.sharedAxis(forward, reduceMotion)
}

/** The tab a scene's screen belongs to, from its entry's [TAB_METADATA]. */
private fun Scene<NavKey>.tab(): Any? = entries.lastOrNull()?.metadata?.get(TAB_METADATA)

/** An entry's metadata key for its tab, so a transition can tell a tab switch from a push. */
private const val TAB_METADATA = "spoilnot.tab"

/** The metadata of a tab's root on [tab]. */
private fun onTab(tab: TopLevelDestination): Map<String, Any> = mapOf(TAB_METADATA to tab)

/** The metadata of a pushed screen, on the tab it was opened on. */
private fun onItsTab(key: PushedRoute): Map<String, Any> = onTab(key.tab)

/** Settings and its pages close when their tab is left. */
private fun isSettingsScreen(key: NavKey) =
    key is SettingsRoute || key is HouseholdSettingsRoute || key is NotificationSettingsRoute || key is AboutRoute
