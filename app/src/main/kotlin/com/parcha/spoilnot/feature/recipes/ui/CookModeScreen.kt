package com.parcha.spoilnot.feature.recipes.ui

import android.content.Context
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.BackButton
import com.parcha.spoilnot.core.designsystem.component.EmptyState
import com.parcha.spoilnot.core.designsystem.component.LocalIsExpanded
import com.parcha.spoilnot.core.designsystem.component.MaxContentWidth
import com.parcha.spoilnot.core.designsystem.component.MaxExpandedContentWidth
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSheet
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSnackbarHost
import com.parcha.spoilnot.core.designsystem.component.WavyProgressBar
import com.parcha.spoilnot.core.designsystem.component.isLargeText
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.core.ui.MessageEffect
import com.parcha.spoilnot.core.ui.rememberSaveableList
import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.ui.AddItemSheet
import com.parcha.spoilnot.feature.pantry.ui.InitialItem
import com.parcha.spoilnot.feature.recipes.domain.DetectedTimer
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

/** A running, paused or finished timer started from a recipe step in Cook Mode. */
private data class ActiveCookTimer(
    val id: String,
    val stepNumber: Int,
    val label: String,
    val totalSeconds: Int,
    val remainingSeconds: Int,
    val running: Boolean,
    val endAtMs: Long,
    val chimed: Boolean = false,
)

/**
 * Cook mode's page (DESIGN 19.12): Back and the recipe's name with "Step 1 of 2" as a chip, a bar per step, the step
 * on a card with its number in a leaf, and Back, Ingredients and Next joined at the bottom. Swiping turns the page too.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CookSteps(
    recipe: Recipe,
    servings: Int?,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onDoneCooked: (() -> Unit)? = null,
) {
    val steps = recipe.content.steps
    if (steps.isEmpty()) {
        Column(modifier.fillMaxSize()) {
            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BackButton(onBack)
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.cook_mode_awake),
                        style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                    Text(
                        recipe.title,
                        style = SpoilNotText.RowTitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                }
            }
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
    val timers = remember(recipe.id) { mutableStateListOf<ActiveCookTimer>() }
    val detectedPerStep = remember(steps) { steps.map { StepTimers.detect(it.text) } }

    // Tick every active running timer once per second against wall-clock endAtMs.
    val anyRunning = timers.any { it.running }
    LaunchedEffect(anyRunning) {
        while (timers.any { it.running }) {
            delay(500L)
            val now = System.currentTimeMillis()
            for (i in timers.indices) {
                val t = timers[i]
                if (!t.running) continue
                val rem = ((t.endAtMs - now + 999L) / 1000L).toInt().coerceAtLeast(0)
                if (rem <= 0) {
                    timers[i] = t.copy(remainingSeconds = 0, running = false, chimed = true)
                    if (!t.chimed) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        playTimerChime(context)
                    }
                } else if (rem != t.remainingSeconds) {
                    timers[i] = t.copy(remainingSeconds = rem)
                }
            }
        }
    }

    fun startTimer(stepNumber: Int, detected: DetectedTimer) {
        val id = "${stepNumber}_${detected.seconds}_${detected.label}"
        val now = System.currentTimeMillis()
        val existingIdx = timers.indexOfFirst { it.id == id }
        if (existingIdx >= 0) {
            val existing = timers[existingIdx]
            if (existing.remainingSeconds <= 0) {
                timers[existingIdx] = existing.copy(
                    remainingSeconds = detected.seconds,
                    running = true,
                    endAtMs = now + detected.seconds * 1000L,
                    chimed = false,
                )
            } else if (!existing.running) {
                timers[existingIdx] = existing.copy(
                    running = true,
                    endAtMs = now + existing.remainingSeconds * 1000L,
                )
            }
        } else {
            timers += ActiveCookTimer(
                id = id,
                stepNumber = stepNumber,
                label = detected.label,
                totalSeconds = detected.seconds,
                remainingSeconds = detected.seconds,
                running = true,
                endAtMs = now + detected.seconds * 1000L,
            )
        }
    }

    val current = pager.currentPage
    val progress = stringResource(R.string.recipe_step_of, current + 1, steps.size)
    Column(modifier.fillMaxSize()) {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BackButton(onBack)
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.cook_mode_awake),
                        style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                    Text(
                        recipe.title,
                        style = SpoilNotText.RowTitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                // Said again as the page turns (it was a line above the step).
                Text(
                    progress,
                    style = SpoilNotText.ButtonMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            StepBars(steps.size, current)
        }
        val expanded = LocalIsExpanded.current
        if (expanded && recipe.content.ingredients.isNotEmpty()) {
            val factor = Scaling.factor(recipe.content.servings, servings)
            val pinch = stringResource(R.string.recipe_scaled_pinch)
            Row(
                Modifier.weight(1f).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    Modifier.weight(0.38f).fillMaxSize(),
                    shape = RoundedCornerShape(SpoilNotCorners.Highlight),
                    color = SpoilNotSurfaces.current.row,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                ) {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(stringResource(R.string.recipe_ingredients), style = SpoilNotText.CardTitle)
                        IngredientChecklist(
                            recipe.content.ingredients.map { it.group to Scaling.line(it.raw, factor, pinch) },
                            checked,
                            color = SpoilNotSurfaces.current.field,
                        )
                    }
                }
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.weight(0.62f).fillMaxSize().testTag("cook_pager"),
                ) { page ->
                    CookStepCard(
                        stepNumber = page + 1,
                        group = steps[page].group,
                        text = steps[page].text,
                        detectedTimers = detectedPerStep[page],
                        onStartTimer = { startTimer(page + 1, it) },
                    )
                }
            }
        } else {
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).testTag("cook_pager")) { page ->
                CookStepCard(
                    stepNumber = page + 1,
                    group = steps[page].group,
                    text = steps[page].text,
                    detectedTimers = detectedPerStep[page],
                    onStartTimer = { startTimer(page + 1, it) },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                )
            }
        }
        if (timers.isNotEmpty()) {
            ActiveTimersBar(
                timers = timers,
                onTogglePause = { id ->
                    val idx = timers.indexOfFirst { it.id == id }
                    if (idx >= 0) {
                        val t = timers[idx]
                        if (t.running) {
                            timers[idx] = t.copy(running = false)
                        } else if (t.remainingSeconds > 0) {
                            timers[idx] = t.copy(
                                running = true,
                                endAtMs = System.currentTimeMillis() + t.remainingSeconds * 1000L,
                            )
                        }
                    }
                },
                onReset = { id ->
                    val idx = timers.indexOfFirst { it.id == id }
                    if (idx >= 0) {
                        val t = timers[idx]
                        timers[idx] = t.copy(
                            remainingSeconds = t.totalSeconds,
                            running = false,
                            chimed = false,
                        )
                    }
                },
                onDismiss = { id -> timers.removeAll { it.id == id } },
            )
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
        val factor = Scaling.factor(recipe.content.servings, servings)
        val pinch = stringResource(R.string.recipe_scaled_pinch)
        SpoilNotSheet(onDismissRequest = { showIngredients = false }) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Text(stringResource(R.string.recipe_ingredients), style = SpoilNotText.SheetTitle)
                IngredientChecklist(
                    recipe.content.ingredients.map { it.group to Scaling.line(it.raw, factor, pinch) },
                    checked,
                    color = SpoilNotSurfaces.current.field,
                )
            }
        }
    }
}

/** One bar per step, those done and the current one filled: a picture of where the cook is, which the chip says. */
@Composable
private fun StepBars(count: Int, current: Int) {
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(if (count <= MANY_STEPS) 4.dp else 2.dp),
    ) {
        repeat(count) { index ->
            Box(
                Modifier
                    .weight(1f)
                    .height(8.dp)
                    .background(
                        if (index <= current) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        CircleShape,
                    ),
            )
        }
    }
}

/** More steps than this draw their bars closer together. */
private const val MANY_STEPS = 12

/** Cook mode's buttons are 60 dp tall (DESIGN 19.9), the joined ones 2 dp apart. */
private val CookButtonHeight = 60.dp

/**
 * Back, Ingredients and Next joined (DESIGN 19.9): Back and Ingredients tonal, Next filled. From 1.5× text
 * Ingredients has its own line, over Back and Next; between them it broke mid-word.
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
    val round = CornerSize(percent = 50)
    val joined = CornerSize(SpoilNotCorners.Connected)
    val start = RoundedCornerShape(topStart = round, bottomStart = round, topEnd = joined, bottomEnd = joined)
    val end = RoundedCornerShape(topStart = joined, bottomStart = joined, topEnd = round, bottomEnd = round)
    // "Back" on screen, as before; TalkBack says which back, since the top has one too (review A11Y-08).
    val previous = stringResource(R.string.recipe_step_previous_description)
    val back = @Composable { buttonModifier: Modifier, shape: Shape ->
        CookButton(
            text = stringResource(R.string.recipe_step_previous),
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            onClick = onBack,
            enabled = canGoBack,
            shape = shape,
            filled = false,
            modifier = buttonModifier.semantics { contentDescription = previous },
        )
    }
    val next = @Composable { buttonModifier: Modifier, shape: Shape ->
        if (!canGoNext && onDoneCooked != null) {
            CookButton(
                text = stringResource(R.string.cook_done_cooked),
                icon = Icons.Rounded.Done,
                iconAfter = true,
                onClick = onDoneCooked,
                enabled = true,
                shape = shape,
                filled = true,
                modifier = buttonModifier.testTag("cook_done"),
            )
        } else {
            CookButton(
                text = stringResource(R.string.recipe_step_next),
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                iconAfter = true,
                onClick = onNext,
                enabled = canGoNext,
                shape = shape,
                filled = true,
                modifier = buttonModifier.testTag("cook_next"),
            )
        }
    }
    val ingredients = @Composable { buttonModifier: Modifier, shape: Shape ->
        CookButton(
            text = stringResource(R.string.recipe_ingredients),
            icon = Icons.AutoMirrored.Rounded.List,
            onClick = onIngredients,
            shape = shape,
            filled = false,
            modifier = buttonModifier,
        )
    }
    if (isLargeText()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ingredients(Modifier.fillMaxWidth(), CircleShape)
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                back(Modifier.weight(1f), start)
                next(Modifier.weight(1f), end)
            }
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            back(Modifier.widthIn(min = 92.dp), start)
            ingredients(Modifier.weight(1f), RoundedCornerShape(joined))
            next(Modifier.widthIn(min = 116.dp), end)
        }
    }
}

/** One of cook mode's buttons: tonal, or [filled] `primary`; greyed while it can't be used. */
@Composable
private fun CookButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    shape: Shape,
    filled: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconAfter: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when {
        !enabled -> colors.onSurface.copy(alpha = 0.12f) to colors.onSurface.copy(alpha = 0.38f)
        filled -> colors.primary to colors.onPrimary
        else -> colors.secondaryContainer to colors.onSecondaryContainer
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = container,
        contentColor = content,
        modifier = modifier.heightIn(min = CookButtonHeight),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!iconAfter) Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text,
                style = if (filled) SpoilNotText.ButtonLarge else SpoilNotText.ButtonMedium,
                textAlign = TextAlign.Center,
            )
            if (iconAfter) Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CookStepCard(
    stepNumber: Int,
    group: String?,
    text: String,
    detectedTimers: List<DetectedTimer>,
    onStartTimer: (DetectedTimer) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier.fillMaxSize(),
        shape = RoundedCornerShape(SpoilNotCorners.Highlight),
        color = SpoilNotSurfaces.current.row,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            StepLeaf(stepNumber, 64.dp, Modifier.clearAndSetSemantics { })
            group?.let {
                Text(it, style = SpoilNotText.GroupHeading, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                text,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("cook_step"),
            )
            if (detectedTimers.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    detectedTimers.forEach { timer ->
                        val startDesc = stringResource(R.string.cook_timer_start, timer.label)
                        Surface(
                            onClick = { onStartTimer(timer) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .semantics { contentDescription = startDesc }
                                .testTag("cook_timer_pill_${timer.seconds}"),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(timer.label, style = SpoilNotText.ButtonMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveTimersBar(
    timers: List<ActiveCookTimer>,
    onTogglePause: (String) -> Unit,
    onReset: (String) -> Unit,
    onDismiss: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp)
            .testTag("cook_active_timers"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        timers.forEach { timer ->
            val finished = timer.remainingSeconds <= 0
            val container = if (finished) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            }
            val content = if (finished) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            }
            val stepLabel = stringResource(R.string.cook_timer_step_label, timer.stepNumber, timer.label)
            val doneAnnounce = stringResource(R.string.cook_timer_done_announce, stepLabel)
            Surface(
                shape = RoundedCornerShape(SpoilNotCorners.Card),
                color = container,
                contentColor = content,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (finished) {
                            Modifier.semantics {
                                liveRegion = LiveRegionMode.Assertive
                                contentDescription = doneAnnounce
                            }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            if (finished) Icons.Rounded.NotificationsActive else Icons.Rounded.Timer,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                stepLabel,
                                style = SpoilNotText.RowSupporting,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (finished) {
                                    stringResource(R.string.cook_timer_done)
                                } else {
                                    StepTimers.formatCountdown(timer.remainingSeconds)
                                },
                                style = SpoilNotText.SectionTitle,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        if (!finished) {
                            IconButton(onClick = { onTogglePause(timer.id) }) {
                                Icon(
                                    if (timer.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(
                                        if (timer.running) R.string.cook_timer_pause else R.string.cook_timer_resume,
                                    ),
                                )
                            }
                        }
                        IconButton(onClick = { onReset(timer.id) }) {
                            Icon(
                                Icons.Rounded.Replay,
                                contentDescription = stringResource(R.string.cook_timer_reset),
                            )
                        }
                        IconButton(onClick = { onDismiss(timer.id) }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cook_timer_dismiss),
                            )
                        }
                    }
                    val elapsed = (timer.totalSeconds - timer.remainingSeconds).coerceAtLeast(0)
                    val progress = elapsed.toFloat() / timer.totalSeconds.coerceAtLeast(1).toFloat()
                    WavyProgressBar(
                        progress = if (finished) 1f else progress,
                        color = content,
                        trackColor = content.copy(alpha = 0.22f),
                        animate = timer.running && !finished,
                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
                    )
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
