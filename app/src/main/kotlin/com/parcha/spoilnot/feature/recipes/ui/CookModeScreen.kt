package com.parcha.spoilnot.feature.recipes.ui

import android.Manifest
import android.content.Context
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.BackButton
import com.parcha.spoilnot.core.designsystem.component.EmptyState
import com.parcha.spoilnot.core.designsystem.component.LocalIsExpanded
import com.parcha.spoilnot.core.designsystem.component.MaxContentWidth
import com.parcha.spoilnot.core.designsystem.component.MaxExpandedContentWidth
import com.parcha.spoilnot.core.designsystem.component.SheetMargin
import com.parcha.spoilnot.core.designsystem.component.SheetTitle
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSheet
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSnackbarHost
import com.parcha.spoilnot.core.designsystem.component.TonalButton
import com.parcha.spoilnot.core.designsystem.component.WavyProgressBar
import com.parcha.spoilnot.core.designsystem.component.isLargeText
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.core.ui.MessageEffect
import com.parcha.spoilnot.core.ui.rememberSaveableList
import com.parcha.spoilnot.feature.notifications.ui.Notifications
import com.parcha.spoilnot.feature.recipes.domain.CookTimer
import com.parcha.spoilnot.feature.recipes.domain.CookTimers
import com.parcha.spoilnot.feature.recipes.domain.DetectedTimer
import com.parcha.spoilnot.feature.recipes.domain.IngredientPlace
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.Scaling
import com.parcha.spoilnot.feature.recipes.domain.StepTimers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Cook mode (DESIGN 5.5, 19.12): the screen stays awake, large type, one step at a time, ingredients in a sheet. */
@Composable
fun CookModeScreen(
    recipeId: String,
    servings: Int?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecipeDetailViewModel = hiltViewModel<RecipeDetailViewModel, RecipeDetailViewModel.Factory>(
        key = "cook_$recipeId",
        creationCallback = { it.create(recipeId) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val cook by viewModel.cook.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val view = LocalView.current
    val context = LocalContext.current
    // Once a timer runs, a notification has a clear use; the system itself stops asking after two refusals.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val askToNotify = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifications.permissionGranted(context)) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    MessageEffect(viewModel.messages, snackbar, viewModel::undo)
    val recipe = state.recipe
    Box(
        modifier
            .fillMaxSize()
            .background(SpoilNotSurfaces.current.page)
            .windowInsetsPadding(WindowInsets.systemBars)
            .testTag("screen_cook_mode"),
        contentAlignment = Alignment.TopCenter,
    ) {
        val maxWidth = if (LocalIsExpanded.current) MaxExpandedContentWidth else MaxContentWidth
        Box(Modifier.widthIn(max = maxWidth).fillMaxSize()) {
            if (recipe == null) {
                BackButton(onBack, Modifier.padding(start = 16.dp, top = 8.dp))
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (state.loading) CircularProgressIndicator() else Text(stringResource(R.string.recipe_gone))
                }
            } else {
                CookSteps(
                    recipe = recipe,
                    servings = servings,
                    onBack = onBack,
                    places = state.places,
                    listName = state.listName,
                    addedStores = state.addedStores,
                    onAddSingle = { index ->
                        viewModel.addSingleIngredient(index, Scaling.factor(recipe.content.servings, servings))
                    },
                    timers = viewModel.timers,
                    onTimerStarted = askToNotify,
                    onDoneCooked = { viewModel.openCookSheet(Scaling.factor(recipe.content.servings, servings)) },
                )
            }
            SpoilNotSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
    if (!cook.loading && recipe != null) {
        val leftoverLabel = stringResource(R.string.leftover_name, recipe.title)
        CookedSheet(
            lines = cook.lines,
            onUse = viewModel::cooked,
            offerLeftovers = true,
            onUseWithLeftovers = { amounts, leftovers ->
                viewModel.cooked(
                    amounts = amounts,
                    saveLeftoversName = if (leftovers) leftoverLabel else null,
                ) {
                    onBack()
                }
            },
            onDismiss = { viewModel.openCookSheet(null) },
        )
    }
}

/**
 * Cook mode's page (DESIGN 20.13): Back and the recipe's name over "Step 1 of 4 · screen stays on", a wavy bar of how
 * far along it is, the step in large type with its timers, and a floating toolbar with Back, Ingredients and Next.
 * Swiping turns the page too.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CookSteps(
    recipe: Recipe,
    servings: Int?,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    places: List<IngredientPlace> = emptyList(),
    listName: String? = null,
    addedStores: Map<Int, String> = emptyMap(),
    onAddSingle: ((Int) -> Unit)? = null,
    onDoneCooked: (() -> Unit)? = null,
    nowMs: () -> Long = System::currentTimeMillis,
    timers: CookTimers = remember { CookTimers(nowMs = nowMs) },
    onTimerStarted: () -> Unit = {},
) {
    val steps = recipe.content.steps
    if (steps.isEmpty()) {
        Column(modifier.fillMaxSize()) {
            CookHeader(recipe.title, stepLine = null, onBack)
            EmptyState(
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                message = stringResource(R.string.cook_no_steps),
            )
        }
        return
    }
    val pager = rememberPagerState { steps.size }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showIngredients by rememberSaveable { mutableStateOf(false) }
    val checked = rememberSaveableList<Int>()
    val all by timers.timers.collectAsState()
    val shown = all.filter { it.recipeId == recipe.id }
    val detectedPerStep = remember(steps) { steps.map { StepTimers.detect(it.text) } }

    // On screen it counts down and sounds here; otherwise the timer's alarm does it.
    LifecycleResumeEffect(recipe.id) {
        timers.onScreen = recipe.id
        onPauseOrDispose { timers.onScreen = null }
    }
    val onScreen = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value == Lifecycle.State.RESUMED
    val counting = onScreen && shown.any { it.running }
    LaunchedEffect(counting) {
        while (counting) {
            if (timers.tick(recipe.id)) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                playTimerChime(context)
            }
            delay(500L)
        }
    }

    fun startTimer(stepNumber: Int, detected: DetectedTimer) {
        timers.start(recipe.id, recipe.title, stepNumber, detected)
        onTimerStarted()
    }

    val current = pager.currentPage
    val factor = Scaling.factor(recipe.content.servings, servings)
    val pinch = stringResource(R.string.recipe_scaled_pinch)
    val ingredients = @Composable {
        IngredientChecklist(
            recipe.content.ingredients.map { it.group to Scaling.line(it.raw, factor, pinch) },
            checked,
            color = SpoilNotSurfaces.current.field,
            places = places,
            listName = listName,
            addedStores = addedStores,
            onAddSingle = onAddSingle,
        )
    }
    // Under the step of every page, so a timer stays in sight as the steps turn.
    val timerCards = @Composable {
        TimerCards(
            timers = shown,
            onTogglePause = timers::togglePause,
            onAddMinute = timers::addMinute,
            onReset = timers::reset,
            onDismiss = timers::dismiss,
        )
    }
    Column(modifier.fillMaxSize()) {
        CookHeader(recipe.title, stringResource(R.string.cook_step_awake, current + 1, steps.size), onBack)
        WavyProgressBar(
            progress = (current + 1f) / steps.size,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).clearAndSetSemantics { },
            animate = false,
        )
        val expanded = LocalIsExpanded.current
        if (expanded && recipe.content.ingredients.isNotEmpty()) {
            Row(
                Modifier.weight(1f).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    Modifier.weight(0.38f).fillMaxSize(),
                    shape = RoundedCornerShape(SpoilNotCorners.Card),
                    color = SpoilNotSurfaces.current.row,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(stringResource(R.string.recipe_ingredients), style = SpoilNotText.CardTitle)
                        ingredients()
                    }
                }
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.weight(0.62f).fillMaxSize().testTag("cook_pager"),
                ) { page ->
                    CookStepCard(
                        group = steps[page].group,
                        text = steps[page].text,
                        detectedTimers = detectedPerStep[page],
                        onStartTimer = { startTimer(page + 1, it) },
                        timerCards = timerCards,
                    )
                }
            }
        } else {
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).testTag("cook_pager")) { page ->
                CookStepCard(
                    group = steps[page].group,
                    text = steps[page].text,
                    detectedTimers = detectedPerStep[page],
                    onStartTimer = { startTimer(page + 1, it) },
                    timerCards = timerCards,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                )
            }
        }
        CookControls(
            canGoBack = current > 0,
            canGoNext = current < steps.lastIndex,
            onBack = { scope.launch { pager.animateScrollToPage(current - 1) } },
            onIngredients = { showIngredients = true },
            onNext = { scope.launch { pager.animateScrollToPage(current + 1) } },
            onDoneCooked = onDoneCooked,
        )
    }
    if (showIngredients) {
        SpoilNotSheet(onDismissRequest = { showIngredients = false }) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = SheetMargin, end = SheetMargin, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                SheetTitle(
                    stringResource(R.string.recipe_ingredients),
                    supporting = servingsLabel(servings ?: recipe.content.servings, recipe.content.servingsText),
                )
                ingredients()
            }
        }
    }
}

/** Back, the recipe's name and, under it, the step it is on, announced as it changes. */
@Composable
private fun CookHeader(title: String, stepLine: String?, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BackButton(onBack)
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = SpoilNotText.RowTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (stepLine != null) {
                Text(
                    stepLine,
                    style = SpoilNotText.RowSupporting,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("cook_progress").semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

private val CookToolbarMaxWidth = 400.dp

/**
 * Cook mode's floating toolbar (DESIGN 20.13), 64 dp and fully round: Back, Ingredients and Next, which is Finish on
 * the last step. It has its own space under the step, so it never covers a line. From 1.5× text Back and Next are their
 * icons alone, so the three still fit side by side.
 */
@Composable
private fun CookControls(
    canGoBack: Boolean,
    canGoNext: Boolean,
    onBack: () -> Unit,
    onIngredients: () -> Unit,
    onNext: () -> Unit,
    onDoneCooked: (() -> Unit)? = null,
) {
    val finish = !canGoNext && onDoneCooked != null
    val nextLabel = stringResource(if (finish) R.string.cook_finish_short else R.string.recipe_step_next)
    val nextIcon = if (finish) Icons.Rounded.Done else Icons.AutoMirrored.Rounded.ArrowForward
    val onNextOrFinish = if (finish) onDoneCooked else onNext
    val nextTag = if (finish) "cook_done" else "cook_next"
    val previous = stringResource(R.string.recipe_step_previous_description)
    val button = Modifier.heightIn(min = 48.dp)
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            shadowElevation = 6.dp,
            modifier = Modifier.widthIn(max = CookToolbarMaxWidth).fillMaxWidth(),
        ) {
            Row(
                Modifier.heightIn(min = 64.dp).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isLargeText()) {
                    IconButton(onClick = onBack, enabled = canGoBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = previous)
                    }
                } else {
                    TextButton(
                        onClick = onBack,
                        enabled = canGoBack,
                        modifier = button.semantics { contentDescription = previous },
                    ) { Text(stringResource(R.string.recipe_step_previous), style = SpoilNotText.ButtonMedium) }
                }
                FilledTonalButton(onClick = onIngredients, modifier = button) {
                    if (!isLargeText()) {
                        Icon(Icons.AutoMirrored.Rounded.List, contentDescription = null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(stringResource(R.string.recipe_ingredients), style = SpoilNotText.ButtonMedium, maxLines = 1)
                }
                if (isLargeText()) {
                    FilledIconButton(
                        onClick = onNextOrFinish,
                        enabled = canGoNext || finish,
                        modifier = Modifier.size(48.dp).testTag(nextTag),
                    ) { Icon(nextIcon, contentDescription = nextLabel) }
                } else {
                    Button(
                        onClick = onNextOrFinish,
                        enabled = canGoNext || finish,
                        modifier = button.testTag(nextTag),
                    ) { Text(nextLabel, style = SpoilNotText.ButtonMedium) }
                }
            }
        }
    }
}

/** Highlights inline ingredient measurements and temperatures in soft mint pills inside a step sentence. */
@Composable
private fun highlightStepText(text: String): AnnotatedString {
    val colors = MaterialTheme.colorScheme
    val highlightStyle = SpanStyle(
        background = colors.primaryContainer,
        color = colors.onPrimaryContainer,
        fontWeight = FontWeight.ExtraBold,
    )
    return remember(text, colors.primaryContainer, colors.onPrimaryContainer) {
        buildAnnotatedString {
            var cursor = 0
            for (match in STEP_HIGHLIGHT_REGEX.findAll(text)) {
                if (match.range.first > cursor) append(text.substring(cursor, match.range.first))
                withStyle(highlightStyle) { append(match.value) }
                cursor = match.range.last + 1
            }
            if (cursor < text.length) append(text.substring(cursor))
        }
    }
}

private val STEP_HIGHLIGHT_REGEX = Regex(
    """\b\d+(?:[./]\d+)?\s*(?:cups?|tbsp|tsp|tablespoons?|teaspoons?|oz|lbs?|pounds?|g|kg|ml|l|liters?|cloves?|cans?|slices?|pinch(?:es)?|minutes?|mins?|hours?|hrs?|seconds?|secs?|°\s*[FC]|degrees?\s*[FC]?)\b""",
    RegexOption.IGNORE_CASE,
)

/** One step, scrolling when it is long: its section, the text, the timers the text has and those already running. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CookStepCard(
    group: String?,
    text: String,
    detectedTimers: List<DetectedTimer>,
    onStartTimer: (DetectedTimer) -> Unit,
    timerCards: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    // A timer just started can land under the fold on a small phone: the page scrolls to it once it has grown.
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(scroll.maxValue) {
        if (started) {
            started = false
            scroll.animateScrollTo(scroll.maxValue)
        }
    }
    Column(
        modifier.fillMaxSize().verticalScroll(scroll).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        group?.let {
            Text(it, style = SpoilNotText.GroupHeading, color = MaterialTheme.colorScheme.primary)
        }
        Text(highlightStepText(text), style = SpoilNotText.StepText, modifier = Modifier.testTag("cook_step"))
        if (detectedTimers.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                detectedTimers.forEach { timer ->
                    TonalButton(
                        text = stringResource(R.string.cook_timer_start, timer.label),
                        onClick = {
                            started = true
                            onStartTimer(timer)
                        },
                        icon = Icons.Rounded.Timer,
                        modifier = Modifier.testTag("cook_timer_pill_${timer.seconds}"),
                    )
                }
            }
        }
        timerCards()
    }
}

@Composable
private fun TimerCards(
    timers: List<CookTimer>,
    onTogglePause: (String) -> Unit,
    onAddMinute: (String) -> Unit,
    onReset: (String) -> Unit,
    onDismiss: (String) -> Unit,
) {
    if (timers.isEmpty()) return
    Column(Modifier.testTag("cook_active_timers"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        timers.forEach { timer ->
            TimerCard(
                timer,
                onTogglePause = { onTogglePause(timer.id) },
                onAddMinute = { onAddMinute(timer.id) },
                onReset = { onReset(timer.id) },
                onDismiss = { onDismiss(timer.id) },
            )
        }
    }
}

/** A timer started from a step (DESIGN 20.13): what it is for, the time left, and Pause, +1 min and reset. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimerCard(
    timer: CookTimer,
    onTogglePause: () -> Unit,
    onAddMinute: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val finished = timer.remainingSeconds <= 0
    val stepLabel = stringResource(R.string.cook_timer_step_label, timer.stepNumber, timer.label)
    val doneAnnounce = stringResource(R.string.cook_timer_done_announce, stepLabel)
    Surface(
        shape = RoundedCornerShape(SpoilNotCorners.Card),
        color = colors.tertiaryContainer,
        contentColor = colors.onTertiaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stepLabel, style = SpoilNotText.RowSupporting)
                    Text(
                        if (finished) {
                            stringResource(R.string.cook_timer_done)
                        } else {
                            StepTimers.formatCountdown(timer.remainingSeconds)
                        },
                        style = SpoilNotText.StepText,
                        modifier = if (finished) {
                            Modifier.semantics {
                                liveRegion = LiveRegionMode.Assertive
                                contentDescription = doneAnnounce
                            }
                        } else {
                            Modifier
                        },
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cook_timer_dismiss))
                }
            }
            WavyProgressBar(
                progress = 1f - timer.remainingSeconds.coerceAtLeast(0) / timer.totalSeconds.coerceAtLeast(1).toFloat(),
                color = colors.onTertiaryContainer,
                trackColor = colors.onTertiaryContainer.copy(alpha = 0.22f),
                animate = timer.running,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (!finished) {
                    val action =
                        stringResource(if (timer.running) R.string.cook_timer_pause else R.string.cook_timer_resume)
                    Button(
                        onClick = onTogglePause,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SpoilNotSurfaces.current.row,
                            contentColor = colors.onSurface,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = action },
                    ) {
                        Icon(
                            if (timer.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(if (timer.running) R.string.cook_pause else R.string.cook_resume),
                            style = SpoilNotText.ButtonMedium,
                        )
                    }
                }
                TextButton(
                    onClick = onAddMinute,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.onTertiaryContainer),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("cook_timer_plus_1m"),
                ) { Text(stringResource(R.string.cook_timer_plus_1m), style = SpoilNotText.ButtonMedium) }
                IconButton(onClick = onReset) {
                    Icon(Icons.Rounded.Replay, contentDescription = stringResource(R.string.cook_timer_reset))
                }
            }
        }
    }
}

/** Plays a short notification chime when a Cook Mode timer finishes; fails silently if unavailable. */
private fun playTimerChime(context: Context) {
    val played = runCatching {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        if (uri != null) {
            RingtoneManager.getRingtone(context, uri)?.play()
            true
        } else {
            false
        }
    }.getOrDefault(false)
    if (!played) {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
        }
    }
}
