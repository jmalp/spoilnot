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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText

/**
 * − or + of a stepper (DESIGN 20.6): 56 dp, `secondaryContainer`, fully round on the outside and 8 dp where it
 * joins the value. [label] names it for screen readers.
 */
@Composable
fun StepButton(
    icon: ImageVector,
    label: String,
    start: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = FieldMinHeight,
    onClick: () -> Unit,
) {
    val round = CornerSize(percent = 50)
    val joined = CornerSize(SpoilNotCorners.Connected)
    val shape = if (start) {
        RoundedCornerShape(topStart = round, topEnd = joined, bottomEnd = joined, bottomStart = round)
    } else {
        RoundedCornerShape(topStart = joined, topEnd = round, bottomEnd = round, bottomStart = joined)
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = MaterialTheme.colorScheme.secondaryContainer.let { if (enabled) it else it.copy(alpha = 0.5f) },
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer.let {
            if (enabled) it else it.copy(alpha = 0.38f)
        },
        modifier = modifier.size(size).semantics { role = Role.Button },
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label) }
    }
}

/** The value's width between − and +: room for a few digits. */
private val StepperValueWidth = 72.dp

private val StepperValueShape = RoundedCornerShape(SpoilNotCorners.Connected)

/**
 * A stepper for a count that isn't typed (DESIGN 20.6): − and + joined to the [value] shown between them on the field
 * color, such as how many pieces to open or a meal's servings. [valueTag] tags the value for tests. [size] is the
 * buttons' and the value's height: 56 dp on a sheet, 48 dp beside a recipe's Ingredients heading, with [valueStyle].
 * The value is announced when it changes ([announce]), where nothing else on screen says it.
 */
@Composable
fun CountStepper(
    value: String,
    minusLabel: String,
    plusLabel: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    minusEnabled: Boolean = true,
    plusEnabled: Boolean = true,
    valueTag: String? = null,
    size: Dp = FieldMinHeight,
    valueStyle: TextStyle = SpoilNotText.FieldText,
    announce: Boolean = false,
) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(ListGroupGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton(
            Icons.Rounded.Remove,
            minusLabel,
            start = true,
            enabled = minusEnabled,
            size = size,
            onClick = onMinus,
        )
        Box(
            Modifier
                .heightIn(min = size)
                .widthIn(min = StepperValueWidth)
                .background(SpoilNotSurfaces.current.field, StepperValueShape)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                value,
                style = valueStyle,
                modifier = Modifier
                    .then(if (announce) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier)
                    .then(if (valueTag != null) Modifier.testTag(valueTag) else Modifier),
            )
        }
        StepButton(Icons.Rounded.Add, plusLabel, start = false, enabled = plusEnabled, size = size, onClick = onPlus)
    }
}

/**
 * A stepper for an amount that can also be typed (DESIGN 20.6), such as Add item's quantity: − and + joined to the
 * amount, decimals allowed (5.2). One text field for screen readers, named by [name], with − and + as their own
 * buttons; [showName] also writes the name centered above. [fill] stretches the amount across the space it has. The
 * caller works out the next amount in [onMinus] and [onPlus].
 */
@Composable
fun QuantityStepper(
    value: String,
    onValueChange: (String) -> Unit,
    name: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    showName: Boolean = false,
    fill: Boolean = false,
) {
    val (state, syncInput) = rememberSyncedTextFieldState(value, onValueChange)
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        state = state,
        modifier = modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .semantics(mergeDescendants = true) {}
            .errorSemantics(error),
        inputTransformation = syncInput,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = SpoilNotText.FieldText.merge(TextStyle(color = colors.onSurface, textAlign = TextAlign.Center)),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        interactionSource = interactions,
        cursorBrush = SolidColor(if (error != null) colors.error else colors.primary),
        decorator = { inner ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (showName) {
                    Text(
                        name,
                        style = SpoilNotText.ButtonMedium,
                        color = fieldLabelColor(focused, error != null),
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
                Row(
                    if (fill) Modifier.fillMaxWidth() else Modifier,
                    horizontalArrangement = Arrangement.spacedBy(ListGroupGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StepButton(
                        Icons.Rounded.Remove,
                        stringResource(R.string.action_minus_one),
                        start = true,
                        onClick = onMinus,
                    )
                    Box(
                        (if (fill) Modifier.weight(1f) else Modifier.width(StepperValueWidth))
                            // Not drawn, the name still names the field for screen readers.
                            .then(if (showName) Modifier else Modifier.semantics { text = AnnotatedString(name) })
                            .heightIn(min = FieldMinHeight)
                            .background(SpoilNotSurfaces.current.field, StepperValueShape)
                            .border(
                                FieldBorderWidth,
                                when {
                                    error != null -> colors.error
                                    focused -> colors.primary
                                    else -> Color.Transparent
                                },
                                StepperValueShape,
                            )
                            // Room for four digits in half a row of a card (Add to pantry).
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) { inner() }
                    StepButton(
                        Icons.Rounded.Add,
                        stringResource(R.string.action_plus_one),
                        start = false,
                        onClick = onPlus,
                    )
                }
                FieldMessage(error = error, helper = null, inset = 8.dp)
            }
        },
    )
}
