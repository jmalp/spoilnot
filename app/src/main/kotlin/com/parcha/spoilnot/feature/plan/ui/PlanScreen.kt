package com.parcha.spoilnot.feature.plan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.FormTextField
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
import com.parcha.spoilnot.core.designsystem.component.SheetMargin
import com.parcha.spoilnot.core.designsystem.component.SheetTitle
import com.parcha.spoilnot.core.designsystem.component.SpoilNotFab
import com.parcha.spoilnot.core.designsystem.component.SpoilNotMenu
import com.parcha.spoilnot.core.designsystem.component.SpoilNotMenuItem
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSheet
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSnackbarHost
import com.parcha.spoilnot.core.designsystem.component.TabScaffold
import com.parcha.spoilnot.core.designsystem.component.TonalButton
import com.parcha.spoilnot.core.designsystem.component.isLargeText
import com.parcha.spoilnot.core.designsystem.component.listBottomPadding
import com.parcha.spoilnot.core.designsystem.component.segmentPosition
import com.parcha.spoilnot.core.designsystem.motion.rememberReduceMotion
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.core.ui.MessageEffect
import com.parcha.spoilnot.feature.household.domain.Member
import com.parcha.spoilnot.feature.plan.domain.MealPlanLimits
import com.parcha.spoilnot.feature.plan.domain.MealSlot
import com.parcha.spoilnot.feature.plan.domain.MealTemplate
import com.parcha.spoilnot.feature.plan.domain.MealWeek
import com.parcha.spoilnot.feature.plan.domain.PlanDay
import com.parcha.spoilnot.feature.plan.domain.PlannedMeal
import com.parcha.spoilnot.feature.recipes.ui.CookedSheet
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch

/** Where the Plan tab leads. */
class PlanNavigation(val openSettings: () -> Unit, val openRecipe: (String) -> Unit)

/** What the Plan tab's controls do; the sheets they open belong to [PlanScreen]. */
internal class PlanHandlers(
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    val onThisWeek: () -> Unit,
    val onAdd: (LocalDate, MealSlot) -> Unit,
    val onOpen: (PlannedMeal) -> Unit,
    val onShop: () -> Unit,
    val onCopyLastWeek: () -> Unit,
    val onClearWeek: () -> Unit,
    val onRetry: () -> Unit,
    val onCopyOtherWeek: () -> Unit = {},
    val onSaveTemplate: () -> Unit = {},
    val onOpenTemplates: () -> Unit = {},
    val onRescueWeek: () -> Unit = {},
)

/** The Plan tab (DESIGN 5.9). */
@Composable
fun PlanScreen(
    navigation: PlanNavigation,
    modifier: Modifier = Modifier,
    startAdding: Boolean = false,
    onStartedAdding: () -> Unit = {},
    viewModel: PlanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    MessageEffect(viewModel.messages, snackbar, viewModel::undo)
    // The day and slot of the add-meal sheet, saved so it stays open with what was typed (after v1, REL-09).
    var addingDay by rememberSaveable { mutableStateOf<String?>(null) }
    var addingSlot by rememberSaveable { mutableStateOf<MealSlot?>(null) }
    val adding = addingDay?.let(LocalDate::parse)?.let { day -> addingSlot?.let { day to it } }
    val stopAdding = {
        addingDay = null
        addingSlot = null
    }
    var openMealId by rememberSaveable { mutableStateOf<String?>(null) }
    var shopping by rememberSaveable { mutableStateOf(false) }
    var pickingCopyWeek by rememberSaveable { mutableStateOf(false) }
    var savingTemplate by rememberSaveable { mutableStateOf(false) }
    var browsingTemplates by rememberSaveable { mutableStateOf(false) }
    val handlers = remember(viewModel) {
        PlanHandlers(
            onPrevious = viewModel::previousWeek,
            onNext = viewModel::nextWeek,
            onThisWeek = viewModel::thisWeek,
            onAdd = { date, slot ->
                addingDay = date.toString()
                addingSlot = slot
            },
            onOpen = { openMealId = it.id },
            onShop = { shopping = true },
            onCopyLastWeek = viewModel::copyLastWeek,
            onClearWeek = viewModel::clearWeek,
            onRetry = viewModel::retryLoad,
            onCopyOtherWeek = { pickingCopyWeek = true },
            onSaveTemplate = { savingTemplate = true },
            onOpenTemplates = { browsingTemplates = true },
            onRescueWeek = viewModel::autoFillRescueWeek,
        )
    }

    // Meal in Home's add menu lands on today's dinner, whatever week Plan was left on (DESIGN 20.8).
    val today = state.days.firstOrNull { it.isToday }?.date
    LaunchedEffect(startAdding, state.loading, today) {
        when {
            !startAdding || state.loading -> Unit

            today == null -> viewModel.thisWeek()

            else -> {
                handlers.onAdd(today, MealSlot.Dinner)
                onStartedAdding()
            }
        }
    }

    PlanTab(
        state = state,
        snackbar = snackbar,
        onOpenSettings = navigation.openSettings,
        handlers = handlers,
        modifier = modifier,
    )

    adding?.let { (date, slot) ->
        // Collected only while the sheet is open, so the pantry is listened to only then; shown once loaded.
        val useItUp = viewModel.useItUp.collectAsStateWithLifecycle().value ?: return@let
        AddMealSheet(
            date = date,
            slot = slot,
            recipes = state.recipes,
            useItUp = useItUp,
            members = state.members,
            myUid = state.myUid,
            onAddRecipe = { recipe, cooks ->
                viewModel.addRecipe(date, slot, recipe, cooks)
                stopAdding()
            },
            onAddOther = { title, cooks ->
                viewModel.addOther(date, slot, title, cooks)
                stopAdding()
            },
            onDismiss = stopAdding,
        )
    }
    val openMeal = openMealId?.let(state::meal)
    if (openMealId != null && openMeal == null && !state.loading) openMealId = null
    openMeal?.let { meal ->
        MealSheet(
            meal = meal,
            members = state.members,
            myUid = state.myUid,
            recipeExists = meal.recipeId != null && state.recipes.any { it.id == meal.recipeId },
            recipeServings = state.recipes.firstOrNull { it.id == meal.recipeId }?.content?.servings,
            onSave = { servings, cooks, note ->
                viewModel.update(meal, servings, cooks, note)
                openMealId = null
            },
            onCook = {
                openMealId = null
                viewModel.cook(meal)
            },
            weekDays = MealWeek.days(MealWeek.start(meal.date, state.weekStart.dayOfWeek)),
            onMove = { date, slot ->
                openMealId = null
                viewModel.move(meal, date, slot)
            },
            onNotCooked = {
                viewModel.notCooked(meal)
                openMealId = null
            },
            onOpenRecipe = {
                openMealId = null
                meal.recipeId?.let(navigation.openRecipe)
            },
            onRemove = {
                viewModel.remove(meal)
                openMealId = null
            },
            onDismiss = { openMealId = null },
        )
    }
    val cook by viewModel.cook.collectAsStateWithLifecycle()
    cook?.let { c ->
        CookedSheet(
            lines = c.lines,
            onUse = viewModel::cooked,
            onDismiss = viewModel::closeCookSheet,
            markCooked = true,
        )
    }
    if (shopping) {
        val grocery by viewModel.weekGrocery.collectAsStateWithLifecycle()
        val from = stringResource(R.string.plan_shop_from)
        // Shown once loaded: a sheet that grows after it opens keeps its first resting place and hides its button.
        if (!grocery.loading) {
            WeekGrocerySheet(
                state = grocery,
                onChooseList = viewModel::chooseList,
                onAdd = { chosen ->
                    viewModel.addWeekToGrocery(chosen, from)
                    shopping = false
                },
                onDismiss = { shopping = false },
            )
        }
    }
    if (pickingCopyWeek && state.weekStart != LocalDate.MIN) {
        CopyPreviousWeekSheet(
            weekStart = state.weekStart,
            onChoose = { weeksAgo ->
                pickingCopyWeek = false
                viewModel.copyPreviousWeek(weeksAgo)
            },
            onDismiss = { pickingCopyWeek = false },
        )
    }
    if (savingTemplate) {
        SaveTemplateDialog(
            onSave = { name ->
                savingTemplate = false
                viewModel.saveTemplate(name)
            },
            onDismiss = { savingTemplate = false },
        )
    }
    if (browsingTemplates) {
        val templates by viewModel.templates.collectAsStateWithLifecycle()
        WeekTemplatesSheet(
            templates = templates,
            onApply = { template ->
                browsingTemplates = false
                viewModel.applyTemplate(template)
            },
            onDelete = viewModel::deleteTemplate,
            onDismiss = { browsingTemplates = false },
        )
    }
}

/** The day a phone's Plan shows: the one tapped in the row of days, or today, or the week's first day. */
internal class ChosenDay(private val iso: MutableState<String?>) {
    fun choose(date: LocalDate) {
        iso.value = date.toString()
    }

    fun date(state: PlanViewModel.UiState): LocalDate? {
        val chosen = state.days.firstOrNull { it.date.toString() == iso.value }
        return (chosen ?: state.days.firstOrNull { it.isToday } ?: state.days.firstOrNull())?.date
    }
}

/** Forgets the day when another week shows. */
@Composable
internal fun rememberChosenDay(state: PlanViewModel.UiState): ChosenDay {
    val iso = rememberSaveable(state.weekStart) { mutableStateOf<String?>(null) }
    return remember(iso) { ChosenDay(iso) }
}

/**
 * The Plan tab (DESIGN 5.9, 20.11): "This week" under the title while this week shows, the week's ingredients and the
 * ⋮ menu in the header, then the week, with Add meal floating over it for the day that shows.
 */
@Composable
internal fun PlanTab(
    state: PlanViewModel.UiState,
    snackbar: SnackbarHostState,
    onOpenSettings: () -> Unit,
    handlers: PlanHandlers,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val weekMeals = state.days.sumOf { it.meals.size }
    val expanded = LocalIsExpanded.current
    val chosenDay = rememberChosenDay(state)
    val thisWeek = if (state.isThisWeek) stringResource(R.string.plan_eyebrow_this_week) else null
    TabScaffold(
        title = stringResource(R.string.tab_plan),
        subtitle = thisWeek.takeIf { !expanded },
        eyebrow = thisWeek.takeIf { expanded },
        onOpenSettings = onOpenSettings,
        modifier = modifier.testTag("screen_plan"),
        actions = {
            val large = isLargeText()
            val colors = MaterialTheme.colorScheme
            if (state.recipes.isNotEmpty()) {
                if (large) {
                    IconButton(onClick = handlers.onRescueWeek, modifier = Modifier.testTag("plan_rescue_week")) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(R.string.plan_rescue_week),
                        )
                    }
                } else {
                    Surface(
                        onClick = handlers.onRescueWeek,
                        shape = CircleShape,
                        color = colors.primary,
                        contentColor = colors.onPrimary,
                        modifier = Modifier.padding(end = 4.dp).testTag("plan_rescue_week"),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                stringResource(R.string.plan_rescue_week),
                                style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            if (state.canShop) {
                val shopDesc = stringResource(R.string.plan_shop)
                if (large) {
                    IconButton(onClick = handlers.onShop, modifier = Modifier.testTag("plan_shop")) {
                        Icon(Icons.Rounded.AddShoppingCart, contentDescription = shopDesc)
                    }
                } else {
                    Surface(
                        onClick = handlers.onShop,
                        shape = CircleShape,
                        color = colors.secondaryContainer,
                        contentColor = colors.onSecondaryContainer,
                        modifier = Modifier
                            .semantics { contentDescription = shopDesc }
                            .testTag("plan_shop"),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.AddShoppingCart,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                stringResource(R.string.plan_shop_short),
                                style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.testTag("plan_menu")) {
                Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.plan_more_actions))
            }
            SpoilNotMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                SpoilNotMenuItem(
                    text = { Text(stringResource(R.string.plan_copy_last_week)) },
                    onClick = {
                        menuOpen = false
                        handlers.onCopyLastWeek()
                    },
                    modifier = Modifier.testTag("plan_copy_last_week"),
                )
                SpoilNotMenuItem(
                    text = { Text(stringResource(R.string.plan_copy_other_week)) },
                    onClick = {
                        menuOpen = false
                        handlers.onCopyOtherWeek()
                    },
                    modifier = Modifier.testTag("plan_copy_other_week"),
                )
                SpoilNotMenuItem(
                    text = { Text(stringResource(R.string.plan_templates)) },
                    onClick = {
                        menuOpen = false
                        handlers.onOpenTemplates()
                    },
                    modifier = Modifier.testTag("plan_templates"),
                )
                SpoilNotMenuItem(
                    text = { Text(stringResource(R.string.plan_save_template)) },
                    onClick = {
                        menuOpen = false
                        handlers.onSaveTemplate()
                    },
                    enabled = weekMeals > 0,
                    modifier = Modifier.testTag("plan_save_template"),
                )
                SpoilNotMenuItem(
                    text = { Text(stringResource(R.string.plan_clear_week)) },
                    // Undo, no dialog (after v1, R13 and DESIGN 6.1).
                    onClick = {
                        menuOpen = false
                        handlers.onClearWeek()
                    },
                    enabled = weekMeals > 0,
                    modifier = Modifier.testTag("plan_clear_week"),
                )
            }
        },
        snackbarHost = { SpoilNotSnackbarHost(snackbar) },
        floatingActionButton = {
            // A wide window shows the whole week, with an add button on every day (DESIGN 20.19).
            val day = chosenDay.date(state)
            if (!expanded && day != null) {
                SpoilNotFab(
                    text = stringResource(R.string.plan_add_meal),
                    icon = Icons.Rounded.Add,
                    onClick = { handlers.onAdd(day, MealSlot.Dinner) },
                    modifier = Modifier.testTag("fab_add_meal"),
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (state.loadFailed) {
                LoadError(onRetry = handlers.onRetry)
            } else {
                OfflineBanner(offline = state.offline && !state.loading)
            }
            if (state.loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (!state.loadFailed) CircularProgressIndicator()
                }
            } else {
                PlanWeek(state = state, handlers = handlers, chosenDay = chosenDay)
            }
        }
    }
}

/**
 * The week (DESIGN 5.9, 19.12): the switcher and the row of days stay above the days, which scroll; today is the
 * highlight card and every other day a heading over its group of rows.
 */
@Composable
internal fun PlanWeek(
    state: PlanViewModel.UiState,
    handlers: PlanHandlers,
    listState: LazyListState = rememberLazyListState(),
    chosenDay: ChosenDay = rememberChosenDay(state),
) {
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    val expanded = LocalIsExpanded.current
    // An empty week says how to fill it, with Copy last week out of the ⋮ menu too (after v1, UX-15).
    val empty = state.days.all { it.isEmpty }
    val openDinnerCount = state.days.count { it.slots[MealSlot.Dinner].orEmpty().isEmpty() }
    val selectedDate = chosenDay.date(state)
    val shownDays = when {
        !expanded && selectedDate != null -> state.days.filter { it.date == selectedDate }
        else -> state.days
    }
    val showRescueBanner = !empty && state.recipes.isNotEmpty() && openDinnerCount > 0
    // The days follow the empty week's sentence or rescue banner when it shows.
    val firstDay = if (empty || showRescueBanner) 1 else 0
    // On expanded screens this week opens on today; on compact mobile the focused day is already at index 0/1.
    LaunchedEffect(state.weekStart, expanded) {
        if (expanded) {
            val today = state.days.indexOfFirst { it.isToday }
            listState.scrollToItem(if (today >= 0 && !empty) firstDay + today else 0)
        }
    }
    val recipeIds = remember(state.recipes) { state.recipes.mapTo(HashSet()) { it.id } }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (expanded) {
                WeekSwitcher(state.weekStart, handlers.onPrevious, handlers.onNext)
                if (!state.isThisWeek) {
                    TextButton(
                        onClick = handlers.onThisWeek,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .heightIn(min = 48.dp)
                            .testTag("plan_this_week"),
                    ) { Text(stringResource(R.string.plan_this_week), style = SpoilNotText.ButtonMedium) }
                }
            } else {
                CompactWeekBar(
                    start = state.weekStart,
                    isThisWeek = state.isThisWeek,
                    onPrevious = handlers.onPrevious,
                    onNext = handlers.onNext,
                    onThisWeek = handlers.onThisWeek,
                )
            }
            DayRow(
                days = state.days,
                selectedDate = if (expanded) null else selectedDate,
            ) { index ->
                val picked = state.days.getOrNull(index)
                if (!expanded && picked != null) {
                    chosenDay.choose(picked.date)
                    scope.launch { listState.scrollToItem(0) }
                } else {
                    scope.launch {
                        if (reduceMotion) {
                            listState.scrollToItem(firstDay + index)
                        } else {
                            listState.animateScrollToItem(firstDay + index)
                        }
                    }
                }
            }
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = if (expanded) 16.dp else listBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().testTag("plan_days"),
        ) {
            if (empty) {
                item(key = "empty", contentType = "empty") {
                    EmptyWeek(
                        onCopyLastWeek = handlers.onCopyLastWeek,
                        onRescueWeek = if (state.recipes.isNotEmpty()) handlers.onRescueWeek else null,
                    )
                }
            } else if (showRescueBanner) {
                item(key = "rescue-banner", contentType = "rescue-banner") {
                    OpenNightsBanner(openDinnerCount, handlers.onRescueWeek)
                }
            }
            if (expanded) {
                val rows = shownDays.chunked(2)
                items(rows, key = { row -> row.joinToString(",") { it.date.toString() } }) { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { day ->
                            Box(Modifier.weight(1f)) {
                                DayCard(
                                    day = day,
                                    members = state.members,
                                    myUid = state.myUid,
                                    recipeIds = recipeIds,
                                    onAdd = { slot -> handlers.onAdd(day.date, slot) },
                                    onOpen = handlers.onOpen,
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            } else {
                items(
                    shownDays,
                    key = { it.date.toString() },
                    contentType = { if (it.isToday) "today" else "day" },
                ) { day ->
                    DayCard(
                        day = day,
                        members = state.members,
                        myUid = state.myUid,
                        recipeIds = recipeIds,
                        onAdd = { slot -> handlers.onAdd(day.date, slot) },
                        onOpen = handlers.onOpen,
                    )
                }
                item(key = "templates-card", contentType = "templates-card") {
                    TemplatesCard(handlers.onOpenTemplates)
                }
            }
        }
    }
}

@Composable
private fun OpenNightsBanner(openNights: Int, onFill: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(SpoilNotCorners.GroupOuter),
        color = SpoilNotSurfaces.current.row,
        contentColor = colors.onSurface,
        modifier = Modifier.fillMaxWidth().testTag("plan_open_nights_banner"),
    ) {
        Row(
            Modifier.padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    pluralStringResource(R.plurals.plan_open_nights, openNights, openNights),
                    style = SpoilNotText.RowTitle,
                )
                Text(
                    stringResource(R.string.plan_open_nights_hint),
                    style = SpoilNotText.RowSupporting,
                    color = colors.onSurfaceVariant,
                )
            }
            Surface(
                onClick = onFill,
                shape = CircleShape,
                color = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
            ) {
                Text(
                    stringResource(R.string.plan_fill_short),
                    style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun TemplatesCard(onBrowse: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(SpoilNotCorners.GroupOuter),
        color = SpoilNotSurfaces.current.row,
        contentColor = colors.onSurface,
        modifier = Modifier.fillMaxWidth().testTag("plan_templates_card"),
    ) {
        Row(
            Modifier.padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.plan_templates_card_title), style = SpoilNotText.RowTitle)
                Text(
                    stringResource(R.string.plan_templates_card_sub),
                    style = SpoilNotText.RowSupporting,
                    color = colors.onSurfaceVariant,
                )
            }
            Surface(
                onClick = onBrowse,
                shape = CircleShape,
                color = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
            ) {
                Text(
                    stringResource(R.string.plan_browse_short),
                    style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/** "Nothing planned this week…" with Rescue Week & Copy last week (after v1, UX-15), on a plain card. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyWeek(onCopyLastWeek: () -> Unit, onRescueWeek: (() -> Unit)? = null) {
    Surface(
        Modifier.fillMaxWidth().testTag("plan_week_empty"),
        shape = RoundedCornerShape(SpoilNotCorners.Card),
        color = SpoilNotSurfaces.current.row,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.plan_week_empty), style = MaterialTheme.typography.bodyLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onRescueWeek != null) {
                    TonalButton(
                        text = stringResource(R.string.plan_rescue_week),
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = onRescueWeek,
                        modifier = Modifier.testTag("plan_empty_rescue"),
                    )
                }
                TonalButton(
                    text = stringResource(R.string.plan_copy_last_week),
                    onClick = onCopyLastWeek,
                    modifier = Modifier.testTag("plan_empty_copy"),
                )
            }
        }
    }
}

/** Slim inline week switcher for compact mobile: "<  Oct 26 – Nov 1  [This week]  >". */
@Composable
private fun CompactWeekBar(
    start: LocalDate,
    isThisWeek: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onThisWeek: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.size(36.dp).testTag("plan_previous_week")) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.plan_previous_week),
                tint = colors.onSurfaceVariant,
            )
        }
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            Text(
                stringResource(R.string.plan_week_range, shortDate(start), shortDate(MealWeek.end(start))),
                style = SpoilNotText.RowSupporting.copy(fontWeight = FontWeight.Bold),
                color = colors.onSurfaceVariant,
                modifier = Modifier.testTag("plan_week_range"),
            )
            if (!isThisWeek) {
                Surface(
                    onClick = onThisWeek,
                    shape = CircleShape,
                    color = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    modifier = Modifier.testTag("plan_this_week"),
                ) {
                    Text(
                        stringResource(R.string.plan_this_week),
                        style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
        IconButton(onClick = onNext, modifier = Modifier.size(36.dp).testTag("plan_next_week")) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.plan_next_week),
                tint = colors.onSurfaceVariant,
            )
        }
    }
}

/** "Nov 9 – 15" between Previous and Next week, on a round bar of the row color (DESIGN 19.12). */
@Composable
private fun WeekSwitcher(start: LocalDate, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(SpoilNotSurfaces.current.row, CircleShape)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.testTag("plan_previous_week")) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.plan_previous_week),
            )
        }
        Text(
            stringResource(R.string.plan_week_range, shortDate(start), shortDate(MealWeek.end(start))),
            style = SpoilNotText.SectionTitle,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).padding(vertical = 8.dp).testTag("plan_week_range"),
        )
        IconButton(onClick = onNext, modifier = Modifier.testTag("plan_next_week")) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.plan_next_week),
            )
        }
    }
}

/** The least width of a day button once the row scrolls sideways, from 1.5× text. */
private val DayButtonMinWidth = 64.dp

/**
 * The week's days as buttons (DESIGN 19.12), in the week's order: the weekday's short name over the day of the month,
 * today's filled. [onPick] gets the day's index. From 1.5× text the row scrolls sideways instead of shrinking.
 */
@Composable
private fun DayRow(days: List<PlanDay>, selectedDate: LocalDate? = null, onPick: (Int) -> Unit) {
    val large = isLargeText()
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (large) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
            .testTag("plan_day_row"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        days.forEachIndexed { index, day ->
            DayButton(
                day = day,
                selected = selectedDate == day.date,
                hasMeals = !day.isEmpty,
                onClick = { onPick(index) },
                modifier = if (large) Modifier.widthIn(min = DayButtonMinWidth) else Modifier.weight(1f),
            )
        }
    }
}

/** One day: a button named in full for screen readers, "Saturday, Nov 14, today", that shows the day's card. */
@Composable
private fun DayButton(day: PlanDay, selected: Boolean, hasMeals: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val today = day.isToday
    val active = selected || (LocalIsExpanded.current && today)
    val todayTint = !active && today
    val title = dayTitle(day.date)
    val name = if (today) stringResource(R.string.plan_day_today, title) else title
    val shape = if (active) CircleShape else RoundedCornerShape(16.dp)
    val bg = when {
        active -> colors.primary
        todayTint -> colors.primaryContainer
        else -> SpoilNotSurfaces.current.row
    }
    val fg = when {
        active -> colors.onPrimary
        todayTint -> colors.onPrimaryContainer
        else -> colors.onSurface
    }
    Box(
        modifier
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(bg)
            .clickable(onClickLabel = stringResource(R.string.plan_show_day), role = Role.Button, onClick = onClick)
            .semantics { contentDescription = name }
            .testTag("plan_day_button_${day.date}"),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides fg) {
            Column(
                Modifier.padding(horizontal = 4.dp, vertical = 7.dp).clearAndSetSemantics { },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    shortWeekday(day.date),
                    style = SpoilNotText.ChipLabel,
                    color = when {
                        active -> colors.onPrimary.copy(alpha = 0.88f)
                        todayTint -> colors.onPrimaryContainer
                        else -> colors.onSurfaceVariant
                    },
                    maxLines = 1,
                )
                Text(day.date.dayOfMonth.toString(), style = SpoilNotText.SectionTitle, maxLines = 1)
                if (hasMeals) {
                    Box(
                        Modifier
                            .size(5.dp)
                            .background(if (active) colors.onPrimary else colors.primary, CircleShape),
                    )
                }
            }
        }
    }
}

/**
 * One day (DESIGN 5.9, 19.8): today is the highlight card with a Today badge, never color alone; any other day is a
 * heading over a group of rows, a past day's heading in `onSurfaceVariant`. Each slot is a row with + to add to it, or
 * its meals, the first of them carrying the +.
 */
@Composable
internal fun DayCard(
    day: PlanDay,
    members: List<Member>,
    myUid: String,
    recipeIds: Set<String>,
    onAdd: (MealSlot) -> Unit,
    onOpen: (PlannedMeal) -> Unit,
) {
    val title = dayTitle(day.date)
    val expanded = LocalIsExpanded.current
    if (day.isToday) {
        HighlightCard(Modifier.testTag("plan_day_${day.date}")) {
            // From 1.5× text the badge goes under the title, which keeps the card's width (review A11Y-04).
            NameWithTrailing(
                modifier = Modifier.padding(horizontal = 8.dp),
                spacing = 10.dp,
                name = { Text(title, style = SpoilNotText.CardTitle, modifier = it.semantics { heading() }) },
                trailing = { TodayBadge() },
            )
            SlotRows(day, members, myUid, recipeIds, nested = true, onAdd = onAdd, onOpen = onOpen)
        }
    } else if (!expanded) {
        val colors = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier.fillMaxWidth().testTag("plan_day_${day.date}"),
            shape = RoundedCornerShape(SpoilNotCorners.Card),
            color = colors.surfaceContainerLow,
            contentColor = colors.onSurface,
        ) {
            Column(
                Modifier.padding(start = 10.dp, end = 10.dp, top = 16.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    title,
                    style = SpoilNotText.CardTitle,
                    color = if (day.isPast) colors.onSurfaceVariant else colors.onSurface,
                    modifier = Modifier.padding(horizontal = 8.dp).semantics { heading() },
                )
                SlotRows(day, members, myUid, recipeIds, nested = true, onAdd = onAdd, onOpen = onOpen)
            }
        }
    } else {
        val colors = MaterialTheme.colorScheme
        Column(
            Modifier.fillMaxWidth().testTag("plan_day_${day.date}"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                title,
                style = SpoilNotText.SectionTitle,
                color = if (day.isPast) colors.onSurfaceVariant else colors.onSurface,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp).semantics { heading() },
            )
            SlotRows(day, members, myUid, recipeIds, nested = false, onAdd = onAdd, onOpen = onOpen)
        }
    }
}

/** "Today" beside today's title: the card's colors swapped. */
@Composable
private fun TodayBadge() {
    val colors = MaterialTheme.colorScheme
    Text(
        stringResource(R.string.plan_today),
        style = SpoilNotText.ChipLabel,
        fontWeight = FontWeight.ExtraBold,
        color = colors.primaryContainer,
        modifier = Modifier
            .background(colors.onPrimaryContainer, CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** A row of a day's group: an empty slot, or one of its meals. */
internal sealed interface SlotRow {
    val slot: MealSlot

    data class Empty(override val slot: MealSlot) : SlotRow

    /** A planned meal; the slot's [first] meal carries the slot's +. */
    data class Meal(val meal: PlannedMeal, val first: Boolean) : SlotRow {
        override val slot: MealSlot get() = meal.slot
    }
}

/** A day's rows in slot order: an empty slot is one row, a slot with meals one row per meal. */
internal fun slotRows(day: PlanDay): List<SlotRow> = MealSlot.entries.flatMap { slot ->
    val meals = day.slots[slot].orEmpty()
    if (meals.isEmpty()) listOf(SlotRow.Empty(slot)) else meals.mapIndexed { i, meal -> SlotRow.Meal(meal, i == 0) }
}

/** A day's slots as one group of rows (DESIGN 19.5); [nested] inside the highlight card. */
@Composable
private fun SlotRows(
    day: PlanDay,
    members: List<Member>,
    myUid: String,
    recipeIds: Set<String>,
    nested: Boolean,
    onAdd: (MealSlot) -> Unit,
    onOpen: (PlannedMeal) -> Unit,
) {
    val rows = slotRows(day)
    val surfaces = SpoilNotSurfaces.current
    val style = RowStyle(
        color = if (nested) surfaces.nestedRow else surfaces.row,
        outerCorner = if (nested) SpoilNotCorners.NestedOuter else SpoilNotCorners.GroupOuter,
    )
    Column(verticalArrangement = Arrangement.spacedBy(ListGroupGap)) {
        rows.forEachIndexed { index, row ->
            val position = segmentPosition(index, rows.size)
            val add: (@Composable () -> Unit)? = if (row is SlotRow.Empty || (row as SlotRow.Meal).first) {
                { AddButton(day.date, row.slot) { onAdd(row.slot) } }
            } else {
                null
            }
            when (row) {
                is SlotRow.Empty -> EmptySlotRow(row.slot, position, style) { add?.invoke() }

                is SlotRow.Meal -> MealRow(
                    meal = row.meal,
                    cooks = cookNames(row.meal.cooks, members, myUid),
                    deleted = row.meal.recipeId != null && row.meal.recipeId !in recipeIds,
                    position = position,
                    style = style,
                    add = add,
                    onOpen = { onOpen(row.meal) },
                )
            }
        }
    }
}

/** The row color and outside corners of a day's group: nested rows inside today's card. */
private class RowStyle(val color: Color, val outerCorner: Dp)

/** A slot with nothing planned: its name, italic "Nothing planned" on mobile, and circular + button. */
@Composable
private fun EmptySlotRow(slot: MealSlot, position: SegmentPosition, style: RowStyle, add: @Composable () -> Unit) {
    val compact = !LocalIsExpanded.current
    ListSegment(
        position = position,
        color = style.color,
        outerCorner = style.outerCorner,
        minHeight = ListSegmentMinHeightOneLine,
        contentPadding = PaddingValues(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
    ) {
        if (compact) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    slotLabel(slot),
                    style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.plan_nothing_planned),
                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }
        } else {
            Text(
                slotLabel(slot),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
        add()
    }
}

/**
 * A planned meal (DESIGN 5.9, 19.5): its slot over its title, then the servings, who cooks and Cooked. The row is one
 * control that opens the meal, read as one sentence ("Dinner: Tacos, 4 servings, cooking: Sam, Cooked"); + stays its
 * own stop.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealRow(
    meal: PlannedMeal,
    cooks: List<String>,
    deleted: Boolean,
    position: SegmentPosition,
    style: RowStyle,
    add: (@Composable () -> Unit)?,
    onOpen: () -> Unit,
) {
    val details = listOfNotNull(
        if (deleted) stringResource(R.string.plan_recipe_deleted) else null,
        meal.servings?.let { pluralStringResource(R.plurals.plan_servings, it, it) },
    )
    val cooked = meal.cookedAt != null
    val description = (
        listOf(stringResource(R.string.home_today_meal_description, slotLabel(meal.slot), meal.title)) +
            details +
            listOfNotNull(
                cooks.takeIf {
                    it.isNotEmpty()
                }?.let { stringResource(R.string.home_today_cooking, it.joinToString()) },
                if (cooked) stringResource(R.string.plan_cooked) else null,
            )
        ).joinToString(", ")
    ListSegment(
        position = position,
        onClick = onOpen,
        onClickLabel = stringResource(R.string.plan_open_meal),
        color = style.color,
        outerCorner = style.outerCorner,
        modifier = Modifier.semantics { contentDescription = description }.testTag("plan_meal_${meal.id}"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = if (add !=
                null
            ) {
                4.dp
            } else {
                16.dp
            },
            top = 10.dp,
            bottom = 10.dp,
        ),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                slotLabel(meal.slot),
                style = SpoilNotText.RowSupporting,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(meal.title, style = SpoilNotText.RowTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (details.isNotEmpty() || cooks.isNotEmpty() || cooked) {
                FlowRow(
                    Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (details.isNotEmpty()) {
                        Text(
                            details.joinToString(" · "),
                            style = SpoilNotText.RowSupporting,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    cooks.forEach { LabelChip(it, icon = Icons.Rounded.Person, kind = LabelChipKind.Person) }
                    if (cooked) CookedLabel()
                }
            }
        }
        if (LocalIsExpanded.current) {
            add?.invoke()
        } else {
            Box(
                Modifier
                    .padding(end = 6.dp)
                    .size(34.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** + for a slot, named with the slot and the day ("Add to Dinner, Saturday, Nov 14"). */
@Composable
private fun AddButton(date: LocalDate, slot: MealSlot, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.testTag("plan_add_${date}_${slot.wire}")) {
        Box(
            Modifier
                .size(34.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = stringResource(R.string.plan_add_to, slotLabel(slot), dayTitle(date)),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** "Cooked" with a check: an icon and a word, never color alone. */
@Composable
internal fun CookedLabel() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
            Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            stringResource(R.string.plan_cooked),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Cooks' names in household order; members who left are not shown, and the user is "You". */
@Composable
internal fun cookNames(cooks: List<String>, members: List<Member>, myUid: String): List<String> {
    val you = stringResource(R.string.plan_you)
    return members.filter { it.uid in cooks }.map { if (it.uid == myUid) you else it.displayName }
}

@Composable
internal fun slotLabel(slot: MealSlot): String = stringResource(
    when (slot) {
        MealSlot.Breakfast -> R.string.plan_slot_breakfast
        MealSlot.Lunch -> R.string.plan_slot_lunch
        MealSlot.Dinner -> R.string.plan_slot_dinner
    },
)

/** "Thursday, Oct 29". */
internal fun dayTitle(date: LocalDate): String =
    date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()) + ", " + shortDate(date)

/** "Thu" in the phone's language, for the row of days. */
internal fun shortWeekday(date: LocalDate): String = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())

/** "Thu 29" in the phone's language, for the Move chips. */
internal fun shortDay(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("EEE d", Locale.getDefault()))

/** "Oct 29" in the phone's language. */
internal fun shortDate(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))

/** Picks any previous week (1–4 weeks back) to copy into the current week. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CopyPreviousWeekSheet(weekStart: LocalDate, onChoose: (Long) -> Unit, onDismiss: () -> Unit) {
    SpoilNotSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("sheet_copy_previous_week")) {
        Column(
            Modifier.padding(start = SheetMargin, end = SheetMargin, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTitle(stringResource(R.string.plan_copy_other_title))
            Column(verticalArrangement = Arrangement.spacedBy(ListGroupGap)) {
                val options = listOf(1L, 2L, 3L, 4L)
                options.forEachIndexed { idx, weeksAgo ->
                    val start = weekStart.minusWeeks(weeksAgo)
                    val end = MealWeek.end(start)
                    val subtitle = if (weeksAgo == 1L) {
                        stringResource(R.string.plan_copy_week_ago_1)
                    } else {
                        pluralStringResource(R.plurals.plan_copy_weeks_ago, weeksAgo.toInt(), weeksAgo.toInt())
                    }
                    ListSegment(
                        position = segmentPosition(idx, options.size),
                        onClick = { onChoose(weeksAgo) },
                        color = SpoilNotSurfaces.current.field,
                        modifier = Modifier.testTag("plan_copy_week_$weeksAgo"),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                stringResource(R.string.plan_week_range, shortDate(start), shortDate(end)),
                                style = SpoilNotText.RowTitle,
                            )
                            Text(
                                subtitle,
                                style = SpoilNotText.RowSupporting,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Prompts for a name to save the displayed week as a reusable household template. */
@Composable
private fun SaveTemplateDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plan_save_template), style = SpoilNotText.DialogTitle) },
        text = {
            FormTextField(
                value = name,
                onValueChange = { if (it.length <= MealPlanLimits.TEMPLATE_NAME) name = it },
                label = stringResource(R.string.plan_template_name_label),
                helper = stringResource(R.string.plan_template_name_hint),
                modifier = Modifier.testTag("plan_template_name_field"),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onSave(name.trim()) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("plan_template_save_confirm"),
            ) { Text(stringResource(R.string.plan_save), style = SpoilNotText.ButtonMedium) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), style = SpoilNotText.ButtonMedium)
            }
        },
    )
}

/** Lists saved household week templates to apply to the current week or delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeekTemplatesSheet(
    templates: List<MealTemplate>,
    onApply: (MealTemplate) -> Unit,
    onDelete: (MealTemplate) -> Unit,
    onDismiss: () -> Unit,
) {
    SpoilNotSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("sheet_week_templates")) {
        Column(
            Modifier.padding(start = SheetMargin, end = SheetMargin, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTitle(stringResource(R.string.plan_templates))
            if (templates.isEmpty()) {
                Text(
                    stringResource(R.string.plan_template_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(ListGroupGap)) {
                    templates.forEachIndexed { idx, tpl ->
                        ListSegment(
                            position = segmentPosition(idx, templates.size),
                            onClick = { onApply(tpl) },
                            color = SpoilNotSurfaces.current.field,
                            contentPadding = PaddingValues(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            modifier = Modifier.testTag("plan_template_${tpl.id}"),
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    tpl.name,
                                    style = SpoilNotText.RowTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    pluralStringResource(
                                        R.plurals.plan_template_meal_count,
                                        tpl.meals.size,
                                        tpl.meals.size,
                                    ),
                                    style = SpoilNotText.RowSupporting,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onApply(tpl) }) {
                                Text(stringResource(R.string.plan_template_apply), style = SpoilNotText.ButtonMedium)
                            }
                            IconButton(onClick = { onDelete(tpl) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.plan_template_delete, tpl.name),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
