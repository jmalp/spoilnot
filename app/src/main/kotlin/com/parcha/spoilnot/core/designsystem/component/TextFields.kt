package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText

/** The least height of a text field's box, and of a picker that looks like one. */
val FieldMinHeight = 56.dp

/** How thick a focused or wrong field's border is. */
val FieldBorderWidth = 2.dp

/**
 * Bridges a value/onValueChange caller to Compose 1.13's [TextFieldState]-based fields without dropping fast typing.
 * [pending] records edits already dispatched from the field so stale recompositions never overwrite newer keystrokes,
 * while genuine external updates (clear, autocomplete, transformations) and rejected edits still sync back cleanly.
 */
@Composable
internal fun rememberSyncedTextFieldState(
    value: String,
    onValueChange: (String) -> Unit,
): Pair<TextFieldState, InputTransformation> {
    val state = rememberTextFieldState(initialText = value)
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val pending = remember { ArrayDeque<String>() }
    val syncInput = remember {
        InputTransformation {
            val next = asCharSequence().toString()
            if (next != latestValue) {
                if (pending.size >= 32) pending.removeFirst()
                pending.addLast(next)
                latestOnChange(next)
            }
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (text != latestValue) {
                if (pending.lastOrNull() != text) {
                    if (pending.size >= 32) pending.removeFirst()
                    pending.addLast(text)
                    latestOnChange(text)
                }
                // Wait a full frame so any recomposition from latestOnChange delivers the updated value; only revert
                // if the caller genuinely rejected the edit and no newer keystrokes have arrived since.
                withFrameNanos {}
                if (state.text.toString() == text && text != latestValue) {
                    pending.clear()
                    state.setTextAndPlaceCursorAtEnd(latestValue)
                }
            }
        }
    }
    LaunchedEffect(value) {
        val idx = pending.indexOf(value)
        if (idx >= 0) {
            repeat(idx + 1) { pending.removeFirst() }
        } else {
            pending.clear()
            if (state.text.toString() != value) {
                state.setTextAndPlaceCursorAtEnd(value)
            }
        }
    }
    return state to syncInput
}

/** Converts [KeyboardActions] to a [KeyboardActionHandler] for state-based [BasicTextField]. */
internal fun KeyboardActions.toActionHandler(imeAction: ImeAction): KeyboardActionHandler? {
    val action = when (imeAction) {
        ImeAction.Done -> onDone
        ImeAction.Go -> onGo
        ImeAction.Next -> onNext
        ImeAction.Previous -> onPrevious
        ImeAction.Search -> onSearch
        ImeAction.Send -> onSend
        else -> onDone ?: onSearch ?: onGo ?: onSend ?: onNext ?: onPrevious
    } ?: return null
    return KeyboardActionHandler { performDefault ->
        action.invoke(
            object : androidx.compose.foundation.text.KeyboardActionScope {
                override fun defaultKeyboardAction(imeAction: ImeAction) = performDefault()
            },
        )
    }
}

/** A field's label, in [FieldLabel]'s color for its state: `error`, `primary` while focused, else `onSurfaceVariant`. */
@Composable
fun fieldLabelColor(focused: Boolean, isError: Boolean): Color = when {
    isError -> MaterialTheme.colorScheme.error
    focused -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** The label above a field or a picker (DESIGN 19.10). */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = SpoilNotText.FieldLabel, color = color, modifier = modifier)
}

/**
 * A text field of the 2026-11 look (DESIGN 19.10): [label] above a box at least 56 dp tall with 16 dp corners on the
 * `field` color, no outline at rest, a 2 dp `primary` border while focused and a 2 dp `error` border with an icon and
 * the message under it when [error] is set; otherwise [helper] goes under it.
 */
@Composable
fun SpoilNotTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    helper: String? = null,
    error: String? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    /** The least lines a multi-line field shows ([singleLine] false), such as the recipe editor's ingredients. */
    minLines: Int = 1,
    textStyle: TextStyle = SpoilNotText.FieldText,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    outputTransformation: OutputTransformation? = null,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    val (state, syncInput) = rememberSyncedTextFieldState(value, onValueChange)
    val interactions = interactionSource ?: remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val isError = error != null
    val textColor = if (enabled) colors.onSurface else colors.onSurface.copy(alpha = DISABLED_ALPHA)
    val fieldModifier = modifier
        .fillMaxWidth()
        .semantics(mergeDescendants = true) {}
        .errorSemantics(error)
    val mergedStyle = textStyle.merge(TextStyle(color = textColor))
    val cursorBrush = SolidColor(if (isError) colors.error else colors.primary)
    val actionHandler = keyboardActions.toActionHandler(keyboardOptions.imeAction)
    val decorator = TextFieldDecorator { inner ->
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FieldLabel(label, color = fieldLabelColor(focused, isError))
            FieldBox(
                focused = focused,
                isError = isError,
                enabled = enabled,
                startPadding = if (leadingIcon != null) 12.dp else 16.dp,
                endPadding = if (trailingIcon != null) 4.dp else 16.dp,
            ) {
                CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) {
                    leadingIcon?.invoke()
                    // A multi-line field starts at the top, as typing grows it downwards.
                    Box(
                        Modifier.weight(1f).padding(vertical = 14.dp),
                        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
                    ) {
                        if (state.text.isEmpty() && placeholder != null) {
                            Text(placeholder, style = textStyle, color = colors.onSurfaceVariant, maxLines = 1)
                        }
                        inner()
                    }
                    trailingIcon?.invoke()
                }
            }
            FieldMessage(error = error, helper = helper)
        }
    }
    if (isPassword) {
        BasicSecureTextField(
            state = state,
            modifier = fieldModifier,
            enabled = enabled,
            inputTransformation = syncInput,
            textStyle = mergedStyle,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = actionHandler,
            interactionSource = interactions,
            cursorBrush = cursorBrush,
            textObfuscationMode = if (passwordVisible) {
                TextObfuscationMode.Visible
            } else {
                TextObfuscationMode.Hidden
            },
            decorator = decorator,
        )
    } else {
        BasicTextField(
            state = state,
            modifier = fieldModifier,
            enabled = enabled,
            readOnly = readOnly,
            inputTransformation = syncInput,
            textStyle = mergedStyle,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = actionHandler,
            lineLimits = if (singleLine) {
                TextFieldLineLimits.SingleLine
            } else {
                TextFieldLineLimits.MultiLine(minHeightInLines = minLines)
            },
            outputTransformation = outputTransformation,
            interactionSource = interactions,
            cursorBrush = cursorBrush,
            decorator = decorator,
        )
    }
}

/**
 * The box of a field or of a picker that looks like one: the `field` color, 16 dp corners ([shape]), at least 56 dp
 * tall, and the 2 dp border while [focused] or in error.
 */
@Composable
fun FieldBox(
    focused: Boolean,
    isError: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(SpoilNotCorners.Field),
    startPadding: Dp = 16.dp,
    endPadding: Dp = 16.dp,
    containerColor: Color = SpoilNotSurfaces.current.field,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val border = when {
        isError -> colors.error
        focused -> colors.primary
        else -> Color.Transparent
    }
    val background = containerColor.let { if (enabled) it else it.copy(alpha = DISABLED_FIELD_ALPHA) }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = FieldMinHeight)
            .background(background, shape)
            .border(FieldBorderWidth, border, shape)
            .padding(start = startPadding, end = endPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** The line under a field: the error with an icon, in `error` (so it never relies on color), or the helper. */
@Composable
fun FieldMessage(error: String?, helper: String?, modifier: Modifier = Modifier) {
    when {
        error != null -> Row(
            modifier.padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 1.dp).size(16.dp),
            )
            Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        helper != null -> Text(
            helper,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(horizontal = 4.dp),
        )
    }
}

/** Says a field is wrong, with [message], as Material's fields do; nothing when [message] is null. */
fun Modifier.errorSemantics(message: String?): Modifier = if (message == null) this else semantics { error(message) }

/** Text and icons of a field that can't be changed, as Material dims them. */
private const val DISABLED_ALPHA = 0.38f

/** A field that can't be changed keeps a hint of its box. */
private const val DISABLED_FIELD_ALPHA = 0.5f
