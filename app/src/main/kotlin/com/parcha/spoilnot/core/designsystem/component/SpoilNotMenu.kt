package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText

/** The shape of every menu, also of the ones under a field (`ExposedDropdownMenu`). */
val MenuShape: Shape = RoundedCornerShape(SpoilNotCorners.Menu)

/** The app's menu (DESIGN 20.6): Material's, with 16 dp corners. Its items are [SpoilNotMenuItem]s. */
@Composable
fun SpoilNotMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(expanded, onDismissRequest, modifier, shape = MenuShape, content = content)
}

/** An item of a menu (DESIGN 20.6): 48 dp tall, its press shown with 12 dp corners, [SpoilNotText.ButtonMedium]. */
@Composable
fun SpoilNotMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    DropdownMenuItem(
        text = { ProvideTextStyle(SpoilNotText.ButtonMedium, text) },
        onClick = onClick,
        modifier = modifier.padding(horizontal = 4.dp).clip(RoundedCornerShape(SpoilNotCorners.MenuItem)),
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        enabled = enabled,
    )
}
