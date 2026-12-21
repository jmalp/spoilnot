package com.parcha.spoilnot.feature.home.ui

import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.HighlightCard
import com.parcha.spoilnot.core.designsystem.component.LabelChip
import com.parcha.spoilnot.core.designsystem.component.LabelChipKind
import com.parcha.spoilnot.core.designsystem.component.ListGroupGap
import com.parcha.spoilnot.core.designsystem.component.ListSegment
import com.parcha.spoilnot.core.designsystem.component.ListSegmentMinHeightOneLine
import com.parcha.spoilnot.core.designsystem.component.LoadError
import com.parcha.spoilnot.core.designsystem.component.LocalIsExpanded
import com.parcha.spoilnot.core.designsystem.component.NameWithTrailing
import com.parcha.spoilnot.core.designsystem.component.OfflineBanner
import com.parcha.spoilnot.core.designsystem.component.SegmentPosition
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSnackbarHost
import com.parcha.spoilnot.core.designsystem.component.StatusPill
import com.parcha.spoilnot.core.designsystem.component.StatusTile
import com.parcha.spoilnot.core.designsystem.component.StatusTileSizeNested
import com.parcha.spoilnot.core.designsystem.component.TabScaffold
import com.parcha.spoilnot.core.designsystem.component.TonalButton
import com.parcha.spoilnot.core.designsystem.component.coachMark
import com.parcha.spoilnot.core.designsystem.component.isLargeText
import com.parcha.spoilnot.core.designsystem.component.segmentPosition
import com.parcha.spoilnot.core.designsystem.component.segmentShape
import com.parcha.spoilnot.core.designsystem.component.userInitials
import com.parcha.spoilnot.core.designsystem.motion.Motion
import com.parcha.spoilnot.core.designsystem.motion.rememberReduceMotion
import com.parcha.spoilnot.core.designsystem.theme.STATUS_TINT_ALPHA
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotStatus
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.core.designsystem.theme.StatusTone
import com.parcha.spoilnot.core.navigation.BottomCardConfig
import com.parcha.spoilnot.core.navigation.TopLevelDestination
import com.parcha.spoilnot.core.navigation.rememberUsingBottomCard
import com.parcha.spoilnot.core.ui.MessageEffect
import com.parcha.spoilnot.feature.home.domain.ActivityEvent
import com.parcha.spoilnot.feature.home.domain.ActivityType
import com.parcha.spoilnot.feature.home.domain.HomeSummary
import com.parcha.spoilnot.feature.household.domain.Member
import com.parcha.spoilnot.feature.insights.domain.InsightsSummary
import com.parcha.spoilnot.feature.insights.ui.OnPrimaryLegend
import com.parcha.spoilnot.feature.insights.ui.UsageRing
import com.parcha.spoilnot.feature.insights.ui.UsageRingColors
import com.parcha.spoilnot.feature.insights.ui.WasteComparisonLine
import com.parcha.spoilnot.feature.insights.ui.moodText
import com.parcha.spoilnot.feature.insights.ui.percent
import com.parcha.spoilnot.feature.pantry.domain.ExpiryStatus
import com.parcha.spoilnot.feature.pantry.domain.PantryFilter
import com.parcha.spoilnot.feature.pantry.domain.PantryItem
import com.parcha.spoilnot.feature.pantry.domain.PantryRow
import com.parcha.spoilnot.feature.pantry.domain.StockBatch
import com.parcha.spoilnot.feature.pantry.ui.Badge
import com.parcha.spoilnot.feature.pantry.ui.ThrowAwayDialog
import com.parcha.spoilnot.feature.pantry.ui.chipText
import com.parcha.spoilnot.feature.pantry.ui.displayName
import com.parcha.spoilnot.feature.pantry.ui.icon
import com.parcha.spoilnot.feature.pantry.ui.label
import com.parcha.spoilnot.feature.pantry.ui.rowAmount
import com.parcha.spoilnot.feature.pantry.ui.statusText
import com.parcha.spoilnot.feature.pantry.ui.tone
import com.parcha.spoilnot.feature.plan.domain.MealSlot
import com.parcha.spoilnot.feature.plan.domain.PlannedMeal
import com.parcha.spoilnot.feature.plan.domain.ThawHint
import com.parcha.spoilnot.feature.plan.ui.CookedLabel
import com.parcha.spoilnot.feature.plan.ui.PlanRecipeDialog
import com.parcha.spoilnot.feature.plan.ui.cookNames
import com.parcha.spoilnot.feature.plan.ui.dayTitle
import com.parcha.spoilnot.feature.plan.ui.slotLabel
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.RecipeStockMatch
import com.parcha.spoilnot.feature.recipes.domain.UseItUpSuggestion
import com.parcha.spoilnot.feature.recipes.ui.durationText
import com.parcha.spoilnot.feature.tutorial.domain.TourTarget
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
    val openPantryItem: (PantryFilter, String) -> Unit = { filter, _ -> openPantry(filter) },
    val openPantryAdd: () -> Unit = { openPantry(PantryFilter.All) },
    /** Asks for notifications, or opens the system's settings for them (after v1, review UX-02). */
    val turnOnReminders: () -> Unit = {},
)

/** How many rows a card lists before "See all". */
private const val CARD_ROWS = 4

/**
 * Home's line above its title (DESIGN 19.7): today as the phone's language writes a weekday with its date,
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
    val searchText by viewModel.searchText.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var planningRecipe by remember { mutableStateOf<Recipe?>(null) }
    var throwingBatch by remember { mutableStateOf<StockBatch?>(null) }
    var digestOpen by rememberSaveable { mutableStateOf(false) }
    MessageEffect(viewModel.messages, snackbar, onUndo = viewModel::undo)
    rememberUsingBottomCard(
        tab = TopLevelDestination.Home,
        config = BottomCardConfig(
            query = searchText,
            onQueryChange = viewModel::setSearch,
            placeholder = stringResource(R.string.home_search_compact),
            clearLabel = stringResource(R.string.action_clear_search),
            actionLabel = stringResource(R.string.action_add_item),
            onActionClick = navigation.openPantryAdd,
            fieldTestTag = "home_search",
            actionTestTag = "home_quick_add",
        ),
    )
    // A start ends when Home's cards (or its error) replace the skeleton, not at the first frame: Android records
    // that as the time to full display, and StartupBenchmark measures it (DESIGN 13.1, after v1 review PERF-05).
    ReportDrawnWhen { state.summary != null || state.loadFailed }
    val locale = LocalConfiguration.current.locales[0]
    TabScaffold(
        title = stringResource(R.string.tab_home),
        eyebrow = state.today.takeIf { it != LocalDate.MIN }?.let { homeDate(it, locale) },
        onOpenSettings = navigation.openSettings,
        actions = {
            BellButton(active = digestOpen, onClick = { digestOpen = !digestOpen })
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
                Modifier.verticalScroll(
                    rememberScrollState(),
                ).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (digestOpen && state.summary != null) {
                    MorningDigestPreviewCard(
                        summary = state.summary!!,
                        today = state.today,
                        thawHint = state.thawHints.firstOrNull(),
                        onUsedUp = { batch ->
                            digestOpen = false
                            viewModel.usedUp(batch)
                        },
                        onStillGood = { batch ->
                            digestOpen = false
                            viewModel.snooze(batch)
                        },
                        onMoveToFridge = { batch ->
                            digestOpen = false
                            viewModel.moveToFridge(batch)
                        },
                        onClose = { digestOpen = false },
                    )
                }
                if (pendingJoinRequests > 0) JoinRequestsCard(pendingJoinRequests, navigation.reviewJoinRequests)
                if (searchText.isNotBlank()) {
                    HomeSearchResultsCard(
                        matches = state.searchMatches,
                        onOpenPantryItem = { id ->
                            viewModel.setSearch("")
                            navigation.openPantryItem(PantryFilter.All, id)
                        },
                        onOpenRecipe = { id ->
                            viewModel.setSearch("")
                            navigation.openRecipe(id)
                        },
                        onOpenGroceries = {
                            viewModel.setSearch("")
                            navigation.openGroceries()
                        },
                    )
                }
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
                        armedStoreName = state.armedStoreName,
                        groceryListNames = state.groceryListNames,
                        defaultListName = state.defaultListName,
                        groceryPreviewNames = state.groceryPreviewNames,
                        featuredRecipe = state.featuredRecipe,
                        featuredRecipeMatch = state.featuredRecipeMatch,
                        featuredExpiringName = state.featuredExpiringName,
                        onPlanRecipe = { planningRecipe = it },
                        onMoveToFridge = viewModel::moveToFridge,
                        onUsedUp = viewModel::usedUp,
                        onStillGood = viewModel::snooze,
                        onThrowAway = { throwingBatch = it },
                    )
                }
            }
        }
    }
    throwingBatch?.let { batch ->
        ThrowAwayDialog(
            name = batch.productName,
            onReason = { reason -> viewModel.throwAway(batch, reason) },
            onDismiss = { throwingBatch = null },
        )
    }
    planningRecipe?.let { recipe ->
        val slotLabels = MealSlot.entries.associateWith { slotLabel(it) }
        PlanRecipeDialog(
            title = recipe.title,
            weekStart = viewModel.weekStart(),
            today = state.today.takeIf { it != LocalDate.MIN } ?: LocalDate.now(),
            onPlan = { date, slot ->
                planningRecipe = null
                viewModel.planRecipe(recipe, date, slot, slotLabels.getValue(slot), dayTitle(date))
            },
            onDismiss = { planningRecipe = null },
        )
    }
}

/**
 * Home's cards in the Tactile Expressive look (DESIGN 5.6, 19.8, 19.12): Your kitchen used-before-expiring hero card
 * at the top on mobile (and top of the right column on expanded desktop), followed by Needs attention, Thaw hints,
 * Today's meals, Use it up, the grocery list and Recent activity.
 */
@Composable
internal fun HomeCards(
    summary: HomeSummary,
    today: LocalDate,
    myUid: String,
    navigation: HomeNavigation,
    insights: InsightsSummary? = null,
    useItUp: List<UseItUpSuggestion> = emptyList(),
    todayMeals: List<PlannedMeal> = emptyList(),
    members: List<Member> = emptyList(),
    remindersOff: Boolean = false,
    recipesEmpty: Boolean = false,
    armedStoreName: String? = null,
    groceryListNames: Map<String, String> = emptyMap(),
    defaultListName: String? = null,
    groceryPreviewNames: List<String> = emptyList(),
    featuredRecipe: Recipe? = null,
    featuredRecipeMatch: RecipeStockMatch? = null,
    featuredExpiringName: String? = null,
    onPlanRecipe: ((Recipe) -> Unit)? = null,
    thawHints: List<ThawHint> = emptyList(),
    onMoveToFridge: ((StockBatch) -> Unit)? = null,
    onUsedUp: ((StockBatch) -> Unit)? = null,
    onStillGood: ((StockBatch) -> Unit)? = null,
    onThrowAway: ((StockBatch) -> Unit)? = null,
) {
    if (summary.pantryEmpty && summary.groceryCount == 0 && recipesEmpty) {
        StartHereCard(navigation)
    }
    if (LocalIsExpanded.current) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(7f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (todayMeals.isNotEmpty()) {
                    TodaySection(
                        meals = todayMeals,
                        members = members,
                        myUid = myUid,
                        thawHints = thawHints,
                        featuredRecipe = featuredRecipe,
                        featuredRecipeMatch = featuredRecipeMatch,
                        featuredExpiringName = featuredExpiringName,
                        onOpenPlan = navigation.openPlan,
                        onOpenRecipe = navigation.openRecipe,
                        onCookRecipe = navigation.openCookMode,
                        onMoveToFridge = onMoveToFridge,
                    )
                } else if (thawHints.isNotEmpty()) {
                    ThawHintsCard(thawHints, navigation.openPlan, onMoveToFridge)
                }
                NeedsAttentionCard(
                    summary = summary,
                    today = today,
                    navigation = navigation,
                    remindersOff = remindersOff,
                    groceryListNames = groceryListNames,
                    defaultListName = defaultListName,
                    onUsedUp = onUsedUp,
                    onStillGood = onStillGood,
                    onThrowAway = onThrowAway,
                )
                if (useItUp.isNotEmpty()) {
                    UseItUpCard(useItUp, today, navigation.openRecipe, navigation.openRecipes, onPlanRecipe)
                }
            }
            Column(Modifier.weight(5f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                insights?.let { KitchenCard(it, navigation.openInsights) }
                GroceryCard(summary, armedStoreName, groceryPreviewNames, navigation.openGroceries)
                PlainCard(
                    title = stringResource(R.string.home_recent_activity),
                    icon = Icons.Rounded.History,
                    tag = "card_home_activity",
                    calm = if (summary.recent.isEmpty()) stringResource(R.string.home_activity_none) else null,
                ) {
                    summary.recent.forEach { ActivityLine(it, myUid) }
                }
            }
        }
    } else {
        insights?.let { KitchenCard(it, navigation.openInsights) }
        if (todayMeals.isNotEmpty()) {
            TodaySection(
                meals = todayMeals,
                members = members,
                myUid = myUid,
                thawHints = thawHints,
                featuredRecipe = featuredRecipe,
                featuredRecipeMatch = featuredRecipeMatch,
                featuredExpiringName = featuredExpiringName,
                onOpenPlan = navigation.openPlan,
                onOpenRecipe = navigation.openRecipe,
                onCookRecipe = navigation.openCookMode,
                onMoveToFridge = onMoveToFridge,
            )
        } else if (thawHints.isNotEmpty()) {
            ThawHintsCard(thawHints, navigation.openPlan, onMoveToFridge)
        }
        NeedsAttentionCard(
            summary = summary,
            today = today,
            navigation = navigation,
            remindersOff = remindersOff,
            groceryListNames = groceryListNames,
            defaultListName = defaultListName,
            onUsedUp = onUsedUp,
            onStillGood = onStillGood,
            onThrowAway = onThrowAway,
        )
        if (useItUp.isNotEmpty()) {
            UseItUpCard(useItUp, today, navigation.openRecipe, navigation.openRecipes, onPlanRecipe)
        }
        GroceryCard(summary, armedStoreName, groceryPreviewNames, navigation.openGroceries)
        PlainCard(
            title = stringResource(R.string.home_recent_activity),
            icon = Icons.Rounded.History,
            tag = "card_home_activity",
            calm = if (summary.recent.isEmpty()) stringResource(R.string.home_activity_none) else null,
        ) {
            summary.recent.forEach { ActivityLine(it, myUid) }
        }
    }
}

/** Circular outlined Bell icon button in the Home header to toggle the Morning Digest quick-actions card. */
@Composable
private fun BellButton(active: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    IconButton(onClick = onClick, modifier = Modifier.testTag("home_bell_preview")) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (active) colors.primaryContainer else SpoilNotSurfaces.current.row)
                .border(
                    1.dp,
                    if (active) colors.primary else colors.outlineVariant.copy(alpha = 0.85f),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Notifications,
                contentDescription = stringResource(R.string.home_bell_preview),
                tint = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Floating Morning Digest quick-actions preview card toggled from Home's header Bell icon. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MorningDigestPreviewCard(
    summary: HomeSummary,
    today: LocalDate,
    thawHint: ThawHint?,
    onUsedUp: (StockBatch) -> Unit,
    onStillGood: (StockBatch) -> Unit,
    onMoveToFridge: (StockBatch) -> Unit,
    onClose: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val topUrgent = summary.attention.usable.firstOrNull()
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("home_digest_preview"),
        shape = RoundedCornerShape(SpoilNotCorners.Card),
        color = SpoilNotSurfaces.current.row,
        contentColor = colors.onSurface,
        border = BorderStroke(1.5.dp, colors.primary.copy(alpha = 0.45f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier.size(28.dp).background(colors.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    stringResource(R.string.home_bell_digest_title),
                    style = SpoilNotText.RowTitle,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (topUrgent == null && thawHint == null) {
                Text(
                    stringResource(R.string.home_bell_digest_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            } else {
                topUrgent?.let { item ->
                    Text(
                        "${item.name} · ${statusText(item.batch.expiryDate, item.batch.dateType, today)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                thawHint?.let { hint ->
                    Text(
                        stringResource(R.string.home_thaw_hint, hint.product.name, hint.mealTitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    topUrgent?.let { item ->
                        Surface(
                            onClick = { onUsedUp(item.batch) },
                            shape = CircleShape,
                            color = colors.primary,
                            contentColor = colors.onPrimary,
                        ) {
                            Text(
                                stringResource(R.string.notif_action_used_up),
                                style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                        Surface(
                            onClick = { onStillGood(item.batch) },
                            shape = CircleShape,
                            color = colors.surfaceContainerHigh,
                            contentColor = colors.onSurface,
                        ) {
                            Text(
                                stringResource(R.string.notif_action_still_good),
                                style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                    thawHint?.let { hint ->
                        Surface(
                            onClick = { onMoveToFridge(hint.batch) },
                            shape = CircleShape,
                            color = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                        ) {
                            Text(
                                stringResource(R.string.notif_action_move_fridge),
                                style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSearchResultsCard(
    matches: List<HomeViewModel.SearchMatch>,
    onOpenPantryItem: (String) -> Unit,
    onOpenRecipe: (String) -> Unit,
    onOpenGroceries: () -> Unit,
) {
    PlainCard(
        title = stringResource(R.string.home_search_placeholder),
        icon = Icons.Rounded.Search,
        tag = "card_home_search_results",
        calm = if (matches.isEmpty()) stringResource(R.string.home_search_no_matches) else null,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(ListGroupGap)) {
            matches.forEachIndexed { idx, match ->
                val icon = when (match.kind) {
                    HomeViewModel.SearchKind.Pantry -> Icons.Rounded.Kitchen
                    HomeViewModel.SearchKind.Recipe -> Icons.Rounded.RestaurantMenu
                    HomeViewModel.SearchKind.Grocery -> Icons.Rounded.ShoppingCart
                }
                val kindLabel = when (match.kind) {
                    HomeViewModel.SearchKind.Pantry -> stringResource(R.string.tab_pantry)
                    HomeViewModel.SearchKind.Recipe -> stringResource(R.string.tab_recipes)
                    HomeViewModel.SearchKind.Grocery -> stringResource(R.string.tab_groceries)
                }
                ListSegment(
                    position = segmentPosition(idx, matches.size),
                    onClick = {
                        when (match.kind) {
                            HomeViewModel.SearchKind.Pantry -> onOpenPantryItem(match.id)
                            HomeViewModel.SearchKind.Recipe -> onOpenRecipe(match.id)
                            HomeViewModel.SearchKind.Grocery -> onOpenGroceries()
                        }
                    },
                    color = SpoilNotSurfaces.current.nestedRow,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text(match.title, style = SpoilNotText.RowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            kindLabel,
                            style = SpoilNotText.RowSupporting,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                }
            }
        }
    }
}

/** Reminder to thaw freezer-only items needed for tomorrow's planned meals, with 1-tap Move to Fridge. */
@Composable
private fun ThawHintsCard(hints: List<ThawHint>, onOpenPlan: () -> Unit, onMoveToFridge: ((StockBatch) -> Unit)?) {
    PlainCard(
        title = stringResource(R.string.home_thaw_title),
        icon = Icons.Rounded.AcUnit,
        tag = "card_home_thaw",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(ListGroupGap)) {
            hints.forEachIndexed { idx, hint ->
                ListSegment(
                    position = segmentPosition(idx, hints.size),
                    onClick = onOpenPlan,
                    color = SpoilNotSurfaces.current.nestedRow,
                    contentPadding = PaddingValues(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    modifier = Modifier.testTag("home_thaw_${hint.product.id}"),
                ) {
                    Text(
                        stringResource(R.string.home_thaw_hint, hint.product.name, hint.mealTitle),
                        style = SpoilNotText.RowTitle,
                        modifier = Modifier.weight(1f),
                    )
                    if (onMoveToFridge != null) {
                        TextButton(
                            onClick = { onMoveToFridge(hint.batch) },
                            modifier = Modifier.testTag("home_thaw_move_${hint.product.id}"),
                        ) {
                            Text(
                                stringResource(R.string.home_thaw_move_fridge),
                                style = SpoilNotText.ButtonMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Quick-start actions for a brand-new empty household. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StartHereCard(navigation: HomeNavigation) {
    PlainCard(
        title = stringResource(R.string.home_start_here_title),
        icon = Icons.Rounded.Add,
        tag = "card_home_start_here",
    ) {
        Text(
            stringResource(R.string.home_start_here_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TonalButton(
                text = stringResource(R.string.action_add_item),
                onClick = { navigation.openPantry(PantryFilter.All) },
                icon = Icons.Rounded.Add,
            )
            TonalButton(
                text = stringResource(R.string.tab_groceries),
                onClick = navigation.openGroceries,
                icon = Icons.AutoMirrored.Rounded.ListAlt,
            )
            TonalButton(
                text = stringResource(R.string.tab_recipes),
                onClick = navigation.openRecipes,
                icon = Icons.AutoMirrored.Outlined.MenuBook,
            )
        }
    }
}

/**
 * Needs attention (Tactile Expressive, DESIGN 5.6, 19.8): clean on-page section heading with an urgent count pill
 * and "See all N in Pantry" action, followed by crisp outlined segmented rows with right-aligned status pills and a
 * tap-to-expand inline quick action tray (Used up / +3d / Throw).
 */
@Composable
private fun NeedsAttentionCard(
    summary: HomeSummary,
    today: LocalDate,
    navigation: HomeNavigation,
    remindersOff: Boolean,
    groceryListNames: Map<String, String> = emptyMap(),
    defaultListName: String? = null,
    onUsedUp: ((StockBatch) -> Unit)? = null,
    onStillGood: ((StockBatch) -> Unit)? = null,
    onThrowAway: ((StockBatch) -> Unit)? = null,
) {
    val attention = summary.attention
    val title = stringResource(R.string.home_attention)
    val modifier = Modifier.coachMark(TourTarget.HomeCards.key).testTag("card_home_attention")
    if (attention.isEmpty()) {
        CalmCard(
            title = title,
            message = stringResource(
                if (summary.pantryEmpty) R.string.home_attention_start else R.string.home_attention_none,
            ),
            // A new household has nothing done yet: no check mark (after v1, UX-07).
            icon = if (summary.pantryEmpty) Icons.Rounded.Kitchen else Icons.Rounded.CheckCircle,
            modifier = modifier,
            // What reminders would tell, and the phone that blocks them, belong together: a line, not another banner.
            footer = if (remindersOff) {
                { RemindersOffLine(navigation.turnOnReminders, MaterialTheme.colorScheme.primary) }
            } else {
                null
            },
        )
        return
    }
    var expandedId by remember { mutableStateOf<String?>(null) }
    val allShown = attention.expired.isEmpty() && attention.usable.size <= CARD_ROWS
    val fullSeeAll = if (allShown) {
        stringResource(R.string.home_open_pantry)
    } else {
        pluralStringResource(R.plurals.home_see_all, attention.size, attention.size)
    }
    val compact = !LocalIsExpanded.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = SpoilNotText.SectionTitle, modifier = Modifier.semantics { heading() })
            CountBadge(attention.size)
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = { navigation.openPantry(PantryFilter.NeedsAttention) },
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = fullSeeAll },
            ) {
                Text(
                    if (compact) stringResource(R.string.home_see_all_short) else fullSeeAll,
                    style = SpoilNotText.ButtonMedium,
                )
            }
        }
        val usable = attention.usable.take(CARD_ROWS)
        val rows = usable.size + if (attention.expired.isEmpty()) 0 else 1
        Column(verticalArrangement = Arrangement.spacedBy(ListGroupGap)) {
            usable.forEachIndexed { index, item ->
                val isOpen = expandedId == item.batch.id
                val isAuto = item.product?.autoAddToGrocery == true
                val autoStore = if (isAuto) {
                    item.product.preferredListId?.let(groceryListNames::get)
                        ?: defaultListName
                        ?: stringResource(R.string.tab_groceries)
                } else {
                    null
                }
                AttentionRow(
                    item = item,
                    today = today,
                    position = segmentPosition(index, rows),
                    expanded = isOpen,
                    autoStoreName = autoStore,
                    onClick = {
                        if (onUsedUp != null || onStillGood != null || onThrowAway != null) {
                            expandedId = if (isOpen) null else item.batch.id
                        } else {
                            navigation.openPantryItem(PantryFilter.NeedsAttention, item.batch.id)
                        }
                    },
                    onOpenPantry = { navigation.openPantryItem(PantryFilter.NeedsAttention, item.batch.id) },
                    onUsedUp = onUsedUp?.let { fn ->
                        {
                            expandedId = null
                            fn(item.batch)
                        }
                    },
                    onStillGood = onStillGood?.let { fn ->
                        {
                            expandedId = null
                            fn(item.batch)
                        }
                    },
                    onThrowAway = onThrowAway?.let { fn ->
                        {
                            expandedId = null
                            fn(item.batch)
                        }
                    },
                )
            }
            if (attention.expired.isNotEmpty()) {
                ExpiredRow(
                    count = attention.expired.size,
                    position = segmentPosition(rows - 1, rows),
                    onClick = { navigation.openPantry(PantryFilter.Expired) },
                )
            }
        }
        if (remindersOff) RemindersOffLine(navigation.turnOnReminders, MaterialTheme.colorScheme.primary)
    }
}

/**
 * The number of purchases needing attention, beside the section heading. Not read: the rows and "See all N" say it.
 */
@Composable
private fun CountBadge(count: Int) {
    val urgent = SpoilNotStatus.colors.urgent
    Box(
        Modifier
            .heightIn(min = 24.dp)
            .widthIn(min = 24.dp)
            .background(urgent.copy(alpha = STATUS_TINT_ALPHA), CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            count.toString(),
            style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
            color = urgent,
        )
    }
}

/**
 * One purchase that can still be used (Tactile Expressive, DESIGN 19.6): circular status badge, name, right-aligned
 * tinted [StatusPill], and tap-to-expand inline action tray (Used up / +3d / Throw).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttentionRow(
    item: PantryItem.Purchase,
    today: LocalDate,
    position: SegmentPosition,
    expanded: Boolean,
    autoStoreName: String? = null,
    onClick: () -> Unit,
    onOpenPantry: () -> Unit,
    onUsedUp: (() -> Unit)? = null,
    onStillGood: (() -> Unit)? = null,
    onThrowAway: (() -> Unit)? = null,
) {
    val batch = item.batch
    val status = ExpiryStatus.of(batch.expiryDate, today)
    val full = statusText(batch.expiryDate, batch.dateType, today)
    val amount = rowAmount(batch.quantity, batch.unit)
    val locationLabel = batch.location.displayName()
    val metaPrefix = listOfNotNull(locationLabel, amount).joinToString(" · ")
    val outer = SpoilNotCorners.GroupOuter
    val inner by animateDpAsState(
        targetValue = if (expanded) outer else SpoilNotCorners.GroupInner,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 400f),
        label = "attention_corner",
    )
    val shape = segmentShape(position, outer = outer, inner = inner)
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = SpoilNotSurfaces.current.row,
        contentColor = colors.onSurface,
        border = BorderStroke(
            width = if (expanded) 1.5.dp else 1.dp,
            color = if (expanded) colors.primary else colors.outlineVariant.copy(alpha = 0.85f),
        ),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .clickable(onClick = onClick)
                    .heightIn(min = ListSegmentMinHeightOneLine)
                    .padding(start = 10.dp, end = 14.dp, top = 9.dp, bottom = 9.dp)
                    .semantics(mergeDescendants = true) {}
                    .testTag("home_attention_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatusTile(status.tone(), status.icon(), size = StatusTileSizeNested)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    NameWithTrailing(
                        name = {
                            Text(
                                item.name,
                                style = SpoilNotText.RowTitle,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = it,
                            )
                        },
                        trailing = {
                            StatusPill(
                                text = chipText(batch.expiryDate, batch.dateType, today),
                                tone = status.tone(),
                                modifier = Modifier.semantics { contentDescription = full },
                            )
                        },
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            metaPrefix,
                            style = SpoilNotText.RowSupporting,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (autoStoreName != null) {
                            Text("·", style = SpoilNotText.RowSupporting, color = colors.onSurfaceVariant)
                            Icon(
                                Icons.Rounded.Autorenew,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                stringResource(R.string.home_auto_restock_store, autoStoreName),
                                style = SpoilNotText.RowSupporting.copy(fontWeight = FontWeight.Bold),
                                color = colors.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            AnimatedVisibility(visible = expanded) {
                FlowRow(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (onUsedUp != null) {
                        Surface(
                            onClick = onUsedUp,
                            shape = CircleShape,
                            color = colors.primary,
                            contentColor = colors.onPrimary,
                            modifier = Modifier.testTag("home_used_up_${batch.id}"),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Done, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(
                                    stringResource(
                                        if (autoStoreName != null) {
                                            R.string.home_used_up_restock
                                        } else {
                                            R.string.action_used_up
                                        },
                                    ),
                                    style = SpoilNotText.ButtonMedium,
                                )
                            }
                        }
                    }
                    if (onStillGood != null) {
                        Surface(
                            onClick = onStillGood,
                            shape = CircleShape,
                            color = colors.surfaceContainerHigh,
                            contentColor = colors.onSurface,
                            modifier = Modifier.testTag("home_snooze_${batch.id}"),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(
                                    stringResource(R.string.home_attention_snooze_short),
                                    style = SpoilNotText.ButtonMedium,
                                )
                            }
                        }
                    }
                    if (onThrowAway != null) {
                        Surface(
                            onClick = onThrowAway,
                            shape = CircleShape,
                            color = colors.errorContainer,
                            contentColor = colors.onErrorContainer,
                            modifier = Modifier.testTag("home_throw_away_${batch.id}"),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    stringResource(R.string.home_attention_throw_short),
                                    style = SpoilNotText.ButtonMedium,
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onOpenPantry,
                        shape = CircleShape,
                        color = colors.surfaceContainerLow,
                        contentColor = colors.onSurfaceVariant,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = stringResource(R.string.action_edit),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** "3 expired items to throw away or check": the expired folded into the last row (after v1, UX-01). */
@Composable
private fun ExpiredRow(count: Int, position: SegmentPosition, onClick: () -> Unit) {
    ListSegment(
        position = position,
        onClick = onClick,
        color = SpoilNotSurfaces.current.row,
        minHeight = ListSegmentMinHeightOneLine,
        contentPadding = PaddingValues(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        modifier = Modifier.semantics(mergeDescendants = true) {}.testTag("home_attention_expired"),
    ) {
        StatusTile(StatusTone.Expired, Icons.Rounded.DeleteOutline, size = StatusTileSizeNested)
        Text(
            pluralStringResource(R.plurals.home_attention_expired, count, count),
            style = SpoilNotText.RowTitle,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Hero "Tonight · Dinner" mint HighlightCard (Tactile Expressive, DESIGN 5.9, 19.12): highlights the main meal
 * with primary Cook now + View recipe pills, inline thaw pill, and embedded thaw strips on expanded screens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodaySection(
    meals: List<PlannedMeal>,
    members: List<Member>,
    myUid: String,
    thawHints: List<ThawHint> = emptyList(),
    featuredRecipe: Recipe? = null,
    featuredRecipeMatch: RecipeStockMatch? = null,
    featuredExpiringName: String? = null,
    onOpenPlan: () -> Unit,
    onOpenRecipe: (String) -> Unit,
    onCookRecipe: (String) -> Unit = onOpenRecipe,
    onMoveToFridge: ((StockBatch) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val featured = meals.firstOrNull { it.slot == MealSlot.Dinner } ?: meals.last()
    val firstThaw = thawHints.firstOrNull()
    val expanded = LocalIsExpanded.current
    val eyebrow = if (featured.slot == MealSlot.Dinner) {
        stringResource(R.string.home_tonight_dinner)
    } else {
        stringResource(R.string.home_today_featured, slotLabel(featured.slot))
    }
    val recipeMinutes = featuredRecipe?.content?.let { c ->
        c.totalMinutes ?: ((c.prepMinutes ?: 0) + (c.cookMinutes ?: 0)).takeIf { it > 0 }
    }
    val duration = durationText(recipeMinutes)
    val compactMeta = listOfNotNull(
        duration,
        featuredExpiringName?.let { stringResource(R.string.home_tonight_uses, it) },
        featuredRecipeMatch?.takeIf { it.total > 0 }?.let {
            stringResource(R.string.home_tonight_stocked, it.matched, it.total)
        },
    ).joinToString(" · ")
    HighlightCard(Modifier.testTag("card_home_today")) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(34.dp).background(colors.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(19.dp),
                )
            }
            Text(
                eyebrow.uppercase(),
                style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.primary,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (!expanded && firstThaw != null) {
                Row(
                    Modifier
                        .background(SpoilNotSurfaces.current.nestedRow, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Rounded.AcUnit,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        stringResource(R.string.home_tonight_thaw_pill, firstThaw.product.name),
                        style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                TextButton(
                    onClick = onOpenPlan,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.onPrimaryContainer),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.home_today_open), style = SpoilNotText.ButtonMedium)
                }
            }
        }
        if (!expanded) {
            val cooks = cookNames(featured.cooks, members, myUid)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { featured.recipeId?.let(onOpenRecipe) ?: onOpenPlan() }
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    featured.title,
                    style = SpoilNotText.CardTitle,
                    color = colors.onPrimaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (compactMeta.isNotEmpty()) {
                    Text(
                        compactMeta,
                        style = SpoilNotText.RowSupporting,
                        color = colors.onPrimaryContainer.copy(alpha = 0.8f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (cooks.isNotEmpty() || featured.cookedAt != null) {
                    FlowRow(
                        Modifier.padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        cooks.forEach { LabelChip(it, icon = Icons.Rounded.Person, kind = LabelChipKind.Person) }
                        if (featured.cookedAt != null) CookedLabel()
                    }
                }
            }
        } else {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                meals.forEach { meal ->
                    val isFeatured = meal.id == featured.id
                    MealTile(
                        meal = meal,
                        cooks = cookNames(meal.cooks, members, myUid),
                        featured = isFeatured,
                        onClick = { meal.recipeId?.let(onOpenRecipe) ?: onOpenPlan() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        if (featured.recipeId != null || (!expanded && firstThaw != null && onMoveToFridge != null)) {
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                featured.recipeId?.let { rid ->
                    Button(
                        onClick = { onCookRecipe(rid) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(stringResource(R.string.home_cook_now), style = SpoilNotText.ButtonMedium)
                    }
                    Surface(
                        onClick = { onOpenRecipe(rid) },
                        shape = CircleShape,
                        color = SpoilNotSurfaces.current.nestedRow,
                        contentColor = colors.onSurface,
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.85f)),
                    ) {
                        Text(
                            stringResource(R.string.home_view_recipe),
                            style = SpoilNotText.ButtonMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
                if (!expanded && firstThaw != null && onMoveToFridge != null) {
                    Surface(
                        onClick = { onMoveToFridge(firstThaw.batch) },
                        shape = CircleShape,
                        color = SpoilNotSurfaces.current.nestedRow,
                        contentColor = colors.onSurface,
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.85f)),
                        modifier = Modifier.testTag("home_thaw_move_${firstThaw.product.id}"),
                    ) {
                        Text(
                            stringResource(R.string.home_thaw_move_fridge),
                            style = SpoilNotText.ButtonMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
        if (expanded && thawHints.isNotEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp).testTag("card_home_thaw"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                thawHints.forEach { hint ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SpoilNotSurfaces.current.nestedRow.copy(alpha = 0.88f),
                        contentColor = colors.onSurface,
                        modifier = Modifier.fillMaxWidth().testTag("home_thaw_${hint.product.id}"),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Rounded.AcUnit,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                stringResource(R.string.home_thaw_hint, hint.product.name, hint.mealTitle),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            if (onMoveToFridge != null) {
                                Button(
                                    onClick = { onMoveToFridge(hint.batch) },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("home_thaw_move_${hint.product.id}"),
                                ) {
                                    Text(
                                        stringResource(R.string.home_thaw_move_fridge),
                                        style = SpoilNotText.ButtonMedium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One meal inside TodaySection: featured uses bold headline on mint; secondary sits on crisp nested pill surface. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealTile(
    meal: PlannedMeal,
    cooks: List<String>,
    featured: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    // "Breakfast: Porridge, cooking: You, Cooked".
    val description = listOfNotNull(
        stringResource(R.string.home_today_meal_description, slotLabel(meal.slot), meal.title),
        cooks.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.home_today_cooking, it.joinToString()) },
        meal.cookedAt?.let { stringResource(R.string.plan_cooked) },
    ).joinToString(", ")
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        shape = RoundedCornerShape(if (featured) 16.dp else 18.dp),
        color = if (featured) Color.Transparent else SpoilNotSurfaces.current.nestedRow.copy(alpha = 0.85f),
        contentColor = if (featured) colors.onPrimaryContainer else colors.onSurface,
        border = if (featured) null else BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(
            Modifier.padding(
                horizontal = if (featured) 2.dp else 14.dp,
                vertical = if (featured) 4.dp else 10.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!featured) {
                Text(
                    slotLabel(meal.slot),
                    style = SpoilNotText.ChipLabel,
                    color = colors.onSurfaceVariant,
                )
            }
            Text(
                meal.title,
                style = if (featured) SpoilNotText.CardTitle else SpoilNotText.RowTitle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (cooks.isNotEmpty() || meal.cookedAt != null) {
                FlowRow(
                    Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    cooks.forEach { LabelChip(it, icon = Icons.Rounded.Person, kind = LabelChipKind.Person) }
                    if (meal.cookedAt != null) CookedLabel()
                }
            }
        }
    }
}

/**
 * Your kitchen this month (Tactile Expressive, DESIGN 5.7, 19.8): primary hero metric card with trophy eyebrow,
 * oversized %, usage ring, and translucent bottom insight strip.
 */
@Composable
private fun KitchenCard(insights: InsightsSummary, onOpen: () -> Unit) {
    val month = insights.current
    val share = month.usedShare
    val description = if (share == null) {
        stringResource(R.string.insights_ring_empty)
    } else {
        stringResource(R.string.insights_ring_description, month.used, month.thrownTotal, percent(share))
    }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(SpoilNotCorners.Highlight)
    Surface(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClickLabel = stringResource(R.string.insights_see), onClick = onOpen)
            .testTag("card_home_insights"),
        shape = shape,
        color = colors.primary,
        contentColor = colors.onPrimary,
    ) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        // onPrimary, not the lighter primaryContainer: that is under 4.5:1 on four light themes' primary.
                        Text(
                            stringResource(R.string.home_kitchen_used_before_expiring),
                            style = SpoilNotText.RowSupporting,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    // The ring's sentence says the numbers; what is written here isn't read again.
                    Column(Modifier.clearAndSetSemantics { }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (share == null) {
                            Text(moodText(insights.mood), style = MaterialTheme.typography.bodyMedium)
                        } else {
                            Text(
                                stringResource(R.string.insights_percent, percent(share)),
                                style = SpoilNotText.BigNumber,
                            )
                            OnPrimaryLegend(month.used, month.thrownTotal)
                        }
                    }
                }
                UsageRing(
                    used = month.used,
                    thrown = month.thrownTotal,
                    centerText = "",
                    description = description,
                    size = 84.dp,
                    colors = UsageRingColors.onPrimary(),
                )
            }
            // Translucent bottom insight strip (visual decoration; whole card is already a clickable button).
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(colors.onPrimary.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .clearAndSetSemantics { },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    val cmp = insights.wasteComparison
                    when {
                        cmp != null -> WasteComparisonLine(cmp, month.month)

                        share != null -> Text(
                            moodText(insights.mood),
                            style = SpoilNotText.RowSupporting,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        else -> Text(
                            stringResource(R.string.insights_see),
                            style = SpoilNotText.RowSupporting,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    stringResource(R.string.home_kitchen_insights_link),
                    style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                )
            }
        }
    }
}

/**
 * Rescue recipes / "Use it up" (Tactile Expressive, DESIGN 5.6, 19.8): clean section heading + crisp white outlined
 * cards with circular culinary icon badges and 1-tap Plan button.
 */
@Composable
private fun UseItUpCard(
    suggestions: List<UseItUpSuggestion>,
    today: LocalDate,
    onOpen: (String) -> Unit,
    onBrowseAll: () -> Unit = {},
    onPlan: ((Recipe) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().testTag("card_home_use_it_up"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.home_rescue_recipes_title),
                style = SpoilNotText.SectionTitle,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            TextButton(onClick = onBrowseAll, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.home_browse_recipes), style = SpoilNotText.ButtonMedium)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            suggestions.forEach { suggestion ->
                val uses = suggestion.uses.map { use ->
                    "${use.product.name} (${chipText(use.batch.expiryDate, use.batch.dateType, today)})"
                }.joinToString(", ")
                Surface(
                    shape = RoundedCornerShape(SpoilNotCorners.Card),
                    color = SpoilNotSurfaces.current.row,
                    contentColor = colors.onSurface,
                    border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.85f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier.size(44.dp).background(colors.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.RestaurantMenu,
                                contentDescription = null,
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClickLabel = stringResource(R.string.home_use_it_up_open)) {
                                    onOpen(suggestion.recipe.id)
                                }
                                .padding(vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                suggestion.recipe.title,
                                style = SpoilNotText.RowTitle,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                stringResource(R.string.home_use_it_up_uses, uses),
                                style = SpoilNotText.RowSupporting,
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (onPlan != null) {
                            IconButton(
                                onClick = { onPlan(suggestion.recipe) },
                                modifier = Modifier.testTag("home_plan_${suggestion.recipe.id}"),
                            ) {
                                Icon(
                                    Icons.Rounded.CalendarMonth,
                                    contentDescription = stringResource(R.string.action_plan_recipe),
                                    tint = colors.primary,
                                )
                            }
                        } else {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.padding(end = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * The grocery list: what is left to buy, and what is running low (after v1, R1 and R2: Low stock was its own card,
 * though every low product is already on the list). A household with no Keep some in stock yet is told how to start.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroceryCard(
    summary: HomeSummary,
    armedStoreName: String?,
    previewNames: List<String> = emptyList(),
    onOpen: () -> Unit,
) {
    if (!LocalIsExpanded.current) {
        val colors = MaterialTheme.colorScheme
        val title = if (summary.groceryCount == 0) {
            stringResource(R.string.home_groceries_compact_empty)
        } else {
            stringResource(R.string.home_groceries_compact_title, summary.groceryCount)
        }
        val subtitle = when {
            armedStoreName != null && previewNames.isNotEmpty() ->
                "${stringResource(R.string.home_auto_store_armed, armedStoreName)} · ${previewNames.joinToString(", ")}"

            armedStoreName != null -> stringResource(R.string.home_auto_store_armed, armedStoreName)

            previewNames.isNotEmpty() -> previewNames.joinToString(", ")

            else -> stringResource(R.string.home_groceries_tap_hint)
        }
        Surface(
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth().testTag("card_home_groceries"),
            shape = RoundedCornerShape(SpoilNotCorners.Card),
            color = SpoilNotSurfaces.current.row,
            contentColor = colors.onSurface,
            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.85f)),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier.size(42.dp).background(colors.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.ShoppingCart,
                            contentDescription = null,
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                title,
                                style = SpoilNotText.RowTitle,
                                modifier = Modifier.semantics { heading() },
                            )
                            if (armedStoreName != null) {
                                LabelChip(
                                    text = stringResource(R.string.home_auto_store_badge),
                                    icon = Icons.Rounded.LocationOn,
                                    kind = LabelChipKind.Person,
                                )
                            }
                        }
                        Text(
                            subtitle,
                            style = SpoilNotText.RowSupporting,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        Modifier.size(32.dp).background(colors.surfaceContainerHigh, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = stringResource(R.string.home_open_list),
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (summary.lowStock.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.home_running_low),
                            style = SpoilNotText.ChipLabel,
                            color = colors.onSurfaceVariant,
                        )
                        summary.lowStock.take(CARD_ROWS).forEach { row -> LowStockRow(row) }
                    }
                } else if (summary.noStaples) {
                    Text(
                        stringResource(R.string.home_grocery_start),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.testTag("home_grocery_start"),
                    )
                }
            }
        }
        return
    }
    PlainCard(
        title = stringResource(R.string.home_grocery_list),
        icon = Icons.AutoMirrored.Rounded.ListAlt,
        tag = "card_home_groceries",
        action = stringResource(R.string.home_open_list) to onOpen,
    ) {
        if (armedStoreName != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LabelChip(
                    text = stringResource(R.string.home_auto_store_badge),
                    icon = Icons.Rounded.LocationOn,
                    kind = LabelChipKind.Person,
                )
                Text(
                    stringResource(R.string.home_auto_store_armed, armedStoreName),
                    style = SpoilNotText.RowSupporting,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            if (summary.groceryCount == 0) {
                stringResource(R.string.home_grocery_empty)
            } else {
                pluralStringResource(R.plurals.home_grocery_count, summary.groceryCount, summary.groceryCount)
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        if (summary.lowStock.isNotEmpty()) {
            Text(
                stringResource(R.string.home_running_low),
                style = SpoilNotText.RowSupporting,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            summary.lowStock.take(CARD_ROWS).forEach { row -> LowStockRow(row) }
            val more = summary.lowStock.size - CARD_ROWS
            if (more > 0) {
                Text(
                    pluralStringResource(R.plurals.home_running_low_more, more, more),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (summary.noStaples) {
            Text(
                stringResource(R.string.home_grocery_start),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("home_grocery_start"),
            )
        }
    }
}

/**
 * A plain card (DESIGN 19.8): the row surface with 24 dp corners, an icon and a title, its content, and a filled
 * button at the end. With [calm] it is one compact row instead (after v1).
 */
@Composable
private fun PlainCard(
    title: String,
    icon: ImageVector,
    tag: String,
    action: Pair<String, () -> Unit>? = null,
    calm: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (calm != null) {
        CalmCard(title, calm, icon, Modifier.testTag(tag))
        return
    }
    Surface(
        Modifier.fillMaxWidth().testTag(tag),
        shape = RoundedCornerShape(SpoilNotCorners.Card),
        color = SpoilNotSurfaces.current.row,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = SpoilNotText.SectionTitle, modifier = Modifier.weight(1f).semantics { heading() })
            }
            content()
            action?.let { (label, onClick) -> CardButton(label, onClick, Modifier.align(Alignment.End)) }
        }
    }
}

/** Nothing to show: a compact plain card with an icon, the title and one line (after v1). */
@Composable
private fun CalmCard(
    title: String,
    message: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    footer: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(SpoilNotCorners.Card),
        color = SpoilNotSurfaces.current.row,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(title, style = SpoilNotText.RowTitle, modifier = Modifier.semantics { heading() })
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            footer?.invoke()
        }
    }
}

/** A card's filled button: `primary`, fully round, 48 dp (DESIGN 19.9). */
@Composable
private fun CardButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onClick, modifier = modifier.heightIn(min = 48.dp)) {
        Text(text, style = SpoilNotText.ButtonMedium)
    }
}

/**
 * "Reminders are off on this phone · Turn on" (after v1, review UX-02): the member wants reminders and this phone blocks
 * them. Said in words with an icon, not by color. [buttonColor] keeps Turn on readable on the card it sits on.
 */
@Composable
private fun RemindersOffLine(onTurnOn: () -> Unit, buttonColor: Color) {
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp).testTag("home_reminders_off"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Rounded.NotificationsOff, contentDescription = null)
        Text(
            stringResource(R.string.home_reminders_off),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = onTurnOn,
            modifier = Modifier.heightIn(min = 48.dp).testTag("home_reminders_turn_on"),
            colors = ButtonDefaults.textButtonColors(contentColor = buttonColor),
        ) { Text(stringResource(R.string.home_reminders_turn_on), style = SpoilNotText.ButtonMedium) }
    }
}

/** "Olive oil · Low" as one sentence, the badge under the name from 1.5× text (review A11Y-04, A11Y-07). */
@Composable
private fun LowStockRow(row: PantryRow) {
    NameWithTrailing(
        Modifier.semantics(mergeDescendants = true) {},
        name = {
            Text(
                row.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = it,
            )
        },
        trailing = { Badge(stringResource(if (row.isOut) R.string.badge_out else R.string.badge_low)) },
    )
}

/** "Sam added Eggs to Groceries · 5 min ago" (DESIGN 5.6). */
@Composable
private fun ActivityLine(event: ActivityEvent, myUid: String) {
    val resources = LocalResources.current
    val who = if (event.actorUid == myUid) stringResource(R.string.activity_you) else event.actorName
    val name = event.name.orEmpty()
    val text = when (event.type) {
        ActivityType.StockAdded -> stringResource(R.string.activity_stock_added, who, name)

        ActivityType.GroceryAdded -> when {
            event.count != null -> pluralStringResource(
                R.plurals.activity_grocery_added_from_recipe,
                event.count,
                who,
                event.count,
                name,
                event.listName ?: stringResource(R.string.activity_the_list),
            )

            else -> stringResource(
                R.string.activity_grocery_added,
                who,
                name,
                event.listName ?: stringResource(R.string.activity_the_list),
            )
        }

        ActivityType.GroceryChecked -> stringResource(R.string.activity_grocery_checked, who, name)

        ActivityType.RecipeSaved -> stringResource(R.string.activity_recipe_saved, who, name)

        ActivityType.Cooked -> stringResource(R.string.activity_recipe_cooked, who, name)

        ActivityType.MemberJoined -> stringResource(R.string.activity_member_joined, who)

        ActivityType.HouseholdReset -> stringResource(R.string.activity_household_reset, who)

        ActivityType.Discarded -> event.reason?.let {
            stringResource(R.string.activity_discarded_reason, who, name, stringResource(it.label()).lowercase())
        } ?: stringResource(R.string.activity_discarded, who, name)
    }
    val time = event.createdAt?.let {
        val now = System.currentTimeMillis()
        if (now - it.toEpochMilli() < DateUtils.MINUTE_IN_MILLIS) {
            resources.getString(R.string.activity_just_now)
        } else {
            DateUtils.getRelativeTimeSpanString(it.toEpochMilli(), now, DateUtils.MINUTE_IN_MILLIS).toString()
        }
    }
    val initials = userInitials(who) ?: who.take(1).uppercase()
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(32.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                initials,
                style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        time?.let {
            Text(
                it,
                style = SpoilNotText.ChipLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Shown on the first load only (DESIGN 6.7); one shared transition and graphicsLayer alpha, still on reduce motion. */
@Composable
private fun SkeletonCards() {
    val reduceMotion = rememberReduceMotion()
    val alphaState = if (reduceMotion) {
        null
    } else {
        rememberInfiniteTransition(label = "skeleton").animateFloat(
            initialValue = 0.4f,
            targetValue = 0.9f,
            animationSpec = infiniteRepeatable(
                tween(Motion.SKELETON_PULSE_MS, easing = LinearEasing),
                RepeatMode.Reverse,
            ),
            label = "skeleton alpha",
        )
    }
    val bar = SpoilNotSurfaces.current.tile
    repeat(4) {
        Surface(
            Modifier.fillMaxWidth().testTag("home_skeleton"),
            shape = RoundedCornerShape(SpoilNotCorners.Card),
            color = SpoilNotSurfaces.current.row,
        ) {
            Column(
                Modifier.padding(16.dp).graphicsLayer { alpha = alphaState?.value ?: 0.6f },
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.fillMaxWidth(0.4f).height(20.dp).background(bar, MaterialTheme.shapes.small))
                Box(Modifier.fillMaxWidth(0.9f).height(16.dp).background(bar, MaterialTheme.shapes.small))
                Box(Modifier.fillMaxWidth(0.7f).height(16.dp).background(bar, MaterialTheme.shapes.small))
            }
        }
    }
}

/** Shown to the owner while someone is waiting for approval (DESIGN 5.6). */
@Composable
private fun JoinRequestsCard(count: Int, onReview: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier.fillMaxWidth().testTag("card_home_join_requests"),
        shape = RoundedCornerShape(SpoilNotCorners.Card),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        val text = @Composable { textModifier: Modifier ->
            Row(textModifier, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Icon(Icons.Rounded.GroupAdd, contentDescription = null)
                Text(pluralStringResource(R.plurals.home_join_requests, count, count), style = SpoilNotText.RowTitle)
            }
        }
        val button = @Composable { CardButton(stringResource(R.string.action_review), onReview) }
        // From 1.5× text the button goes under the sentence; beside it, the sentence broke one syllable per line
        // (review A11Y-04).
        if (isLargeText()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                text(Modifier)
                Box(Modifier.align(Alignment.End)) { button() }
            }
        } else {
            Row(
                Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                text(Modifier.weight(1f))
                button()
            }
        }
    }
}
