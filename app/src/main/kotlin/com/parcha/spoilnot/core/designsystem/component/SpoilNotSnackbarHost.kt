package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners

/**
 * The app's snackbars (DESIGN 20.6): Material's colors (`inverseSurface`, with Undo in `inversePrimary`), 4 dp corners,
 * 16 dp from the sides, with a close button that does what waiting does. Every screen and the shell use it, so Undo
 * looks the same everywhere. [extraAction] goes before Undo, such as View in Pantry. From 1.5× text the buttons go
 * under the message.
 */
@Composable
fun SpoilNotSnackbarHost(
    state: SnackbarHostState,
    modifier: Modifier = Modifier,
    extraAction: (@Composable () -> Unit)? = null,
) {
    SnackbarHost(state, modifier) { data ->
        val label = data.visuals.actionLabel
        Snackbar(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            shape = RoundedCornerShape(SpoilNotCorners.Snackbar),
            actionOnNewLine = isLargeText() && (label != null || extraAction != null),
            action = if (label == null && extraAction == null) {
                null
            } else {
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        extraAction?.invoke()
                        if (label != null) SnackbarAction(label, data::performAction)
                    }
                }
            },
            dismissAction = {
                IconButton(onClick = data::dismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_dismiss))
                }
            },
        ) { Text(data.visuals.message) }
    }
}

/** A text button on a snackbar, in `inversePrimary`. */
@Composable
fun SnackbarAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.inversePrimary),
    ) { Text(text) }
}
