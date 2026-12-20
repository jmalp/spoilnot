package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText

/**
 * A search field on a page (DESIGN 19.10): 56 dp, fully round, on the `row` color without an outline, a search icon
 * at the start and a clear button ([clearLabel]) once something is typed. [placeholder] names it for screen readers
 * too, as Material's placeholder does.
 */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    clearLabel: String,
    modifier: Modifier = Modifier,
) {
    PillField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        leadingIcon = Icons.Rounded.Search,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = modifier,
    ) {
        if (value.isNotEmpty()) {
            IconButton(onClick = { onValueChange("") }) {
                Icon(
                    Icons.Rounded.Clear,
                    contentDescription = clearLabel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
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
 * The round field of a page (DESIGN 19.10), under the search field and the quick-add field: 56 dp, fully round, on the
 * `row` color without an outline, a 2 dp `primary` border while it has the keyboard, an optional [leadingIcon], and
 * [trailing] at the end. [placeholder] names it for screen readers too, as Material's placeholder does.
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
        lineLimits = TextFieldLineLimits.SingleLine,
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
                        width = if (focused) FieldBorderWidth else 1.dp,
                        color = if (focused) colors.primary else colors.outlineVariant.copy(alpha = 0.85f),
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
                            maxLines = 1,
                        )
                    }
                    inner()
                }
                trailing()
            }
        },
    )
}

/**
 * A filter chip of the 2026-11 look (DESIGN 19.10): 44 dp, on the `row` color with 12 dp corners and an optional
 * [icon]; chosen, it is fully round, `primary` with a check. Material's chip underneath, so screen readers hear it as
 * a checkbox that is selected or not. In a dialog pass the `dialogRow` [color], as its choices use.
 */
@Composable
fun SpoilNotFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = SpoilNotSurfaces.current.row,
) {
    val colors = MaterialTheme.colorScheme
    val leading = if (selected) Icons.Rounded.Check else icon
    val corner by animateDpAsState(
        targetValue = if (selected) 24.dp else SpoilNotCorners.FilterChip,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "chip_corner",
    )
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text,
                style = SpoilNotText.ButtonMedium,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                maxLines = 1,
            )
        },
        leadingIcon = leading?.let { { Icon(it, contentDescription = null, modifier = Modifier.size(18.dp)) } },
        modifier = modifier.heightIn(min = 44.dp),
        shape = RoundedCornerShape(corner),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = color,
            labelColor = colors.onSurfaceVariant,
            iconColor = colors.onSurfaceVariant,
            selectedContainerColor = colors.primary,
            selectedLabelColor = colors.onPrimary,
            selectedLeadingIconColor = colors.onPrimary,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colors.outlineVariant,
            selectedBorderColor = Color.Transparent,
        ),
    )
}
