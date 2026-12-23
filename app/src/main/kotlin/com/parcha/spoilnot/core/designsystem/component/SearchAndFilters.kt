package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText

/**
 * A search field on a page (DESIGN 20.6): 56 dp, fully round, on the `row` color without an outline, a search icon
 * at the start and a clear button ([clearLabel]) once something is typed; with [voice], the microphone until then.
 * [placeholder] names it for screen readers too, as Material's placeholder does. On a sheet pass the `field` color as
 * [containerColor].
 */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    clearLabel: String,
    modifier: Modifier = Modifier,
    containerColor: Color = SpoilNotSurfaces.current.row,
    voice: Boolean = false,
) {
    PillField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        leadingIcon = Icons.Rounded.Search,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = modifier,
        containerColor = containerColor,
        voice = voice,
    ) {
        if (value.isNotEmpty()) {
            IconButton(onClick = { onValueChange("") }) {
                Icon(
                    Icons.Rounded.Clear,
                    contentDescription = clearLabel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (!voice) {
            // Keeps the height the clear button gives, so the field doesn't move when it appears.
            Box(Modifier.size(48.dp))
        }
    }
}

/** Hardware keyboard shortcuts: "/" focuses search and optional "N" opens Add, when not typing in a field. */
fun Modifier.hardwareShortcuts(
    searchFocus: FocusRequester?,
    onNew: (() -> Unit)? = null,
    typingInField: () -> Boolean = { false },
): Modifier = onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown || event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) {
        return@onPreviewKeyEvent false
    }
    if (typingInField()) return@onPreviewKeyEvent false
    when {
        event.key == Key.Slash && searchFocus != null -> {
            runCatching { searchFocus.requestFocus() }
            true
        }

        event.key == Key.N && onNew != null -> {
            onNew()
            true
        }

        else -> false
    }
}

/**
 * The round field of a page (DESIGN 20.6), under the search field and the quick-add field: 56 dp, fully round, on the
 * `row` color without an outline, a 2 dp `primary` border while it has the keyboard, an optional [leadingIcon], and
 * [trailing] at the end; with [voice], a microphone too while the field is empty, which gives [onSpoken] what was said.
 * [keepLines] keeps the lines of pasted text. [placeholder] names it for screen
 * readers too, as Material's placeholder does.
 */
@Composable
fun PillField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    containerColor: Color = SpoilNotSurfaces.current.row,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    voice: Boolean = false,
    onSpoken: (String) -> Unit = onValueChange,
    keepLines: Boolean = false,
    trailing: @Composable () -> Unit = {},
) {
    val (state, syncInput) = rememberSyncedTextFieldState(value, onValueChange)
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyLarge.merge(TextStyle(fontWeight = FontWeight.Medium))
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    BasicTextField(
        state = state,
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        inputTransformation = syncInput,
        lineLimits = if (keepLines) TextFieldLineLimits.MultiLine(1, 4) else TextFieldLineLimits.SingleLine,
        textStyle = style.merge(TextStyle(color = colors.onSurface)),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = keyboardOptions,
        onKeyboardAction = keyboardActions.toActionHandler(keyboardOptions.imeAction),
        interactionSource = interactions,
        decorator = { inner ->
            Row(
                Modifier
                    .heightIn(min = FieldMinHeight)
                    .background(containerColor, CircleShape)
                    .border(
                        width = FieldBorderWidth,
                        color = if (focused) colors.primary else Color.Transparent,
                        shape = CircleShape,
                    )
                    .padding(start = 20.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leadingIcon?.let { Icon(it, contentDescription = null, tint = colors.onSurfaceVariant) }
                Box(
                    Modifier
                        .weight(1f)
                        .padding(start = if (leadingIcon != null) 12.dp else 0.dp, end = 12.dp)
                        .padding(vertical = 14.dp),
                ) {
                    if (state.text.isEmpty()) {
                        Text(
                            placeholder,
                            style = style,
                            color = colors.onSurfaceVariant,
                            // Large text gets a second line, so the hint can still be read whole.
                            maxLines = if (isLargeText()) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                }
                if (voice && state.text.isEmpty()) VoiceButton(onSpoken)
                trailing()
            }
        },
    )
}

/**
 * A filter of a list (DESIGN 20.6): 32 dp in a 48 dp touch target, on the `row` color with 12 dp corners; chosen, it is
 * `primary` and fully round, without a check mark **(owner)**. Material's chip underneath, so screen readers hear
 * "selected" or "not selected". On a sheet pass the `field` [color]. For choices on a sheet or a dialog use
 * [SpoilNotChoiceChip].
 */
@Composable
fun SpoilNotFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = SpoilNotSurfaces.current.row,
) {
    BaseChip(text, selected, onClick, modifier, color, checkMark = false)
}

/**
 * A choice on a sheet or a dialog (DESIGN 20.6), such as who is cooking: a filter chip that keeps its check mark,
 * because several can be chosen. It is on the sheet's `field` color; in a dialog pass `dialogRow` as [color].
 */
@Composable
fun SpoilNotChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = SpoilNotSurfaces.current.field,
) {
    BaseChip(text, selected, onClick, modifier, color, checkMark = true)
}

@Composable
private fun BaseChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    color: Color,
    checkMark: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text, style = SpoilNotText.ButtonMedium, maxLines = 1) },
        leadingIcon = if (checkMark && selected) {
            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
        } else {
            null
        },
        modifier = modifier,
        shape = RoundedCornerShape(roundingCorner(selected, SpoilNotCorners.FilterChip)),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = color,
            labelColor = colors.onSurfaceVariant,
            selectedContainerColor = colors.primary,
            selectedLabelColor = colors.onPrimary,
            selectedLeadingIconColor = colors.onPrimary,
        ),
        border = null,
    )
}
