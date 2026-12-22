package com.parcha.spoilnot.core.designsystem.component

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText

/** One thing a [FabMenu] offers. */
class FabMenuAction(val text: String, val icon: ImageVector, val testTag: String, val onClick: () -> Unit)

/**
 * A tab's floating button that opens a short menu above it (DESIGN 20.6): 56 dp with 16 dp corners, fully round with
 * an X while [open]. Back, the X, a tap outside and choosing an action close it. [name] says what the closed button
 * is for. Give it to [TabScaffold] as `fabMenu`: it fills the tab, so a tap anywhere outside the menu reaches it.
 */
@Composable
fun FabMenu(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    name: String,
    actions: List<FabMenuAction>,
    modifier: Modifier = Modifier,
) {
    val container = MaterialTheme.colorScheme.primary
    BackHandler(enabled = open) { onOpenChange(false) }
    Box(Modifier.fillMaxSize()) {
        if (open) {
            // Named, so it also covers the screen behind the menu for TalkBack. Without a name, the slivers of that
            // screen's buttons between the menu's items stay reachable.
            val closeMenu = stringResource(R.string.fab_menu_close)
            Box(
                Modifier
                    .fillMaxSize()
                    .testTag("fab_menu_outside")
                    .pointerInput(Unit) { detectTapGestures { onOpenChange(false) } }
                    .semantics {
                        contentDescription = closeMenu
                        onClick {
                            onOpenChange(false)
                            true
                        }
                    },
            )
        }
        FloatingActionButtonMenu(
            expanded = open,
            modifier = Modifier.align(Alignment.BottomEnd),
            button = {
                val description = if (open) stringResource(R.string.action_close) else name
                ToggleFloatingActionButton(
                    checked = open,
                    onCheckedChange = onOpenChange,
                    containerColor = { container },
                    modifier = modifier.semantics {
                        isTraversalGroup = true
                        // Read before the actions it opens, which are drawn above it.
                        traversalIndex = -1f
                        contentDescription = description
                    },
                ) {
                    Icon(
                        if (checkedProgress > 0.5f) Icons.Rounded.Close else Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
        ) {
            actions.forEach { action ->
                FloatingActionButtonMenuItem(
                    onClick = {
                        onOpenChange(false)
                        action.onClick()
                    },
                    text = { Text(action.text, style = SpoilNotText.ButtonLarge) },
                    icon = { Icon(action.icon, contentDescription = null) },
                    modifier = Modifier.testTag(action.testTag),
                )
            }
        }
    }
}
