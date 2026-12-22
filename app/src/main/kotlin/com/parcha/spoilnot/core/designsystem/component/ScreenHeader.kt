package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText

/**
 * A tab's header (DESIGN 20.6): the [title], with an optional [subtitle] under it (Plan's week) and the tab's
 * [actions] at the end, 64 dp tall. A wide window keeps its [eyebrow] line above the title and may put its own
 * [titleContent] in the title's place (DESIGN 20.19).
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    eyebrow: String? = null,
    titleContent: (@Composable () -> Unit)? = null,
    onClearSelection: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = if (onClearSelection == null) 20.dp else 14.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onClearSelection != null) {
            IconButton(onClick = onClearSelection, modifier = Modifier.testTag("selection_clear")) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear_selection))
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            if (eyebrow != null) {
                Text(
                    eyebrow,
                    style = SpoilNotText.ScreenEyebrow.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (titleContent != null) {
                titleContent()
            } else {
                Text(title, style = SpoilNotText.ScreenTitle, modifier = Modifier.semantics { heading() })
            }
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = SpoilNotText.ScreenEyebrow,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}
