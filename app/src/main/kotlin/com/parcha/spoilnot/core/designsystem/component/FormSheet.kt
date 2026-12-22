package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText

/**
 * A form's bottom sheet state, the modifier that measures the sheet for it, and the sheet's content insets, for the
 * [SpoilNotSheet] that takes a form.
 */
@OptIn(ExperimentalMaterial3Api::class)
class FormSheet(val state: SheetState, val modifier: Modifier, val contentWindowInsets: @Composable () -> WindowInsets)

private val contentWindowInsets: @Composable () -> WindowInsets =
    { WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom) }

/**
 * How far a form sheet must be dragged down before it closes, as a share of its height. Material uses half for a drag
 * that ends without speed, whatever this says, so another value needs more than a change here.
 */
const val FORM_SHEET_DISMISS_FRACTION = 0.5f

/** A form sheet is open or closed, never half open. */
@OptIn(ExperimentalMaterial3Api::class)
private val FORM_SHEET_VALUES = setOf(SheetValue.Expanded, SheetValue.Hidden)

/**
 * For sheets holding a form (Add item, Edit, Add to pantry): only a drag past half the sheet's height closes it, and
 * a quick flick never does, so scrolling back up inside the form cannot throw away what was typed (beta feedback).
 * Material 3 1.5 ignores the state's velocity threshold, so the sheet drops the speed itself ([dragWithoutSpeed]).
 *
 * The sheet stops below the status bar instead of padding its content by the status bar. Material's padding shrinks
 * as the sheet moves down, so a form taller than the screen changed height while it settled, which moved its resting
 * place and made it shake without end after a flick down (beta feedback, Add to pantry with two items).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberFormSheet(): FormSheet {
    val height = remember { mutableFloatStateOf(0f) }
    val positional = { height.floatValue * FORM_SHEET_DISMISS_FRACTION }
    val velocity = { Float.MAX_VALUE }
    val state = rememberSaveable(
        saver = SheetState.Saver(
            enabledValues = FORM_SHEET_VALUES,
            positionalThreshold = positional,
            velocityThreshold = velocity,
            confirmValueChange = { true },
        ),
    ) {
        SheetState(
            enabledValues = FORM_SHEET_VALUES,
            positionalThreshold = positional,
            velocityThreshold = velocity,
            initialValue = SheetValue.Hidden,
            confirmValueChange = { true },
        )
    }
    val statusBars = WindowInsets.statusBars
    val modifier = remember(statusBars) {
        Modifier.windowInsetsPadding(statusBars).onSizeChanged { height.floatValue = it.height.toFloat() }
    }
    return remember(state) { FormSheet(state, modifier, contentWindowInsets) }
}

/**
 * Every bottom sheet in the app (DESIGN 6.5, 6.8): Material's `ModalBottomSheet` with [SheetDragHandle], whose touch
 * target is 48 dp wide instead of Material's 32 dp (after v1, review A11Y-06). The keyboard leaves with the sheet
 * (after v1, [DropFocusWhenClosing]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpoilNotSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden),
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.modalWindowInsets },
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        contentWindowInsets = contentWindowInsets,
        dragHandle = { SheetDragHandle() },
    ) {
        DropFocusWhenClosing(sheetState)
        content()
    }
}

/** The [SpoilNotSheet] of a form: a quick flick down never closes it ([rememberFormSheet], DESIGN 6.5). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpoilNotSheet(
    sheet: FormSheet,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = sheet.modifier.then(modifier),
        sheetState = sheet.state,
        contentWindowInsets = sheet.contentWindowInsets,
        dragHandle = { SheetDragHandle(Modifier.acrossTheSheet().dragWithoutSpeed()) },
    ) {
        DropFocusWhenClosing(sheet.state)
        Column(Modifier.fillMaxWidth().dragWithoutSpeed()) { content() }
    }
}

/**
 * Lets a drag down move the sheet but not throw it: Material then settles the sheet by where it was let go. Material 3
 * 1.5 closes a sheet on any flick down over 125 dp a second, whatever its state's velocity threshold says.
 *
 * A form that scrolls already moves the sheet by nested scroll. The parts that don't (the title, the buttons, the drag
 * handle) would reach Material's own drag, speed included, so their drags go the same way here.
 */
@Composable
private fun Modifier.dragWithoutSpeed(): Modifier {
    val sheet = remember { NestedScrollDispatcher() }
    val drag = rememberDraggableState { delta ->
        sheet.dispatchPostScroll(Offset.Zero, Offset(0f, delta), NestedScrollSource.UserInput)
    }
    return nestedScroll(DropSpeedDown, sheet).draggable(
        state = drag,
        orientation = Orientation.Vertical,
        onDragStopped = { velocity -> sheet.dispatchPostFling(Velocity.Zero, Velocity(0f, minOf(velocity, 0f))) },
    )
}

/** Takes the speed a form's scroll leaves over when it flings down, before it reaches the sheet. */
private object DropSpeedDown : NestedScrollConnection {
    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = Velocity(0f, maxOf(available.y, 0f))
}

/**
 * Takes touches on the whole row of the drag handle, while Material still measures the handle at 48 dp: Material closes
 * the sheet on a tap of what it measures.
 */
private fun Modifier.acrossTheSheet() = layout { measurable, constraints ->
    val row = measurable.measure(constraints.copy(minWidth = constraints.maxWidth))
    val width = 48.dp.roundToPx()
    // The reverse of Material's centering, by the same rounding: half a pixel off would show at the bar's ends.
    layout(width, row.height) { row.place(-Alignment.CenterHorizontally.align(width, row.width, layoutDirection), 0) }
}

/** The space between a sheet's sides and what is in it (DESIGN 20.6). */
val SheetMargin = 16.dp

/**
 * A sheet's title (DESIGN 20.6) with an optional [supporting] line right under it, 4 dp further in than the fields and
 * rows below. [supportingTag] is the line's test tag.
 */
@Composable
fun SheetTitle(
    text: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    supportingTag: String = "sheet_supporting",
) {
    Column(modifier.padding(horizontal = 4.dp)) {
        Text(text, style = SpoilNotText.SheetTitle)
        if (supporting != null) {
            Text(
                supporting,
                style = SpoilNotText.RowSupporting,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag(supportingTag),
            )
        }
    }
}

/**
 * Takes the focus out of the sheet's fields, and so hides the keyboard, as soon as the sheet starts to close (back, a
 * tap outside, a drag past the threshold or `hide()`). A focused field otherwise keeps the keyboard up until the sheet
 * has slid away and left the screen, about a third of a second after the sheet started closing (owner, 2026-12-05).
 * The focus manager and keyboard are read inside the sheet, which is its own window.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DropFocusWhenClosing(sheetState: SheetState) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(sheetState) {
        snapshotFlow { sheetState.currentValue != SheetValue.Hidden && sheetState.targetValue == SheetValue.Hidden }
            .collect { closing ->
                if (closing) {
                    keyboard?.hide()
                    focusManager.clearFocus(force = true)
                }
            }
    }
}

/**
 * Material's drag handle in a 48 × 48 dp box: the handle looks the same, and the part that takes a tap or a drag (and
 * TalkBack's expand and collapse actions) is the 48 dp touch target DESIGN 6.8 asks for.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetDragHandle(modifier: Modifier = Modifier) {
    Box(modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp), contentAlignment = Alignment.Center) {
        BottomSheetDefaults.DragHandle()
    }
}
