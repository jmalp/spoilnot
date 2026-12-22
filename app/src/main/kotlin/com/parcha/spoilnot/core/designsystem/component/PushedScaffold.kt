package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TwoRowsTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText

/**
 * A round icon button that sits over a header or a picture (DESIGN 19.7, 19.9): 48 dp, on the `row` color, so it stands
 * out from whatever is under it. [contentDescription] names it.
 */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledIconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp),
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = SpoilNotSurfaces.current.row,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) { Icon(icon, contentDescription = contentDescription) }
}

/** A round Back over a picture or a header, as a recipe and cook mode have it (DESIGN 19.7). */
@Composable
fun BackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack, modifier)
}

/**
 * Scaffold for a pushed screen (DESIGN 20.6): a 64 dp bar with Back and the screen's [actions], then the [title] in
 * [SpoilNotText.PushedTitle] with an optional [eyebrow] line under it (Your kitchen's month). When the title has
 * scrolled away the bar shows the same words in [SpoilNotText.ScreenTitle], on `surfaceContainer`. Material's bar in
 * two rows, which reads only one of the two titles to screen readers.
 */
@Composable
fun PushedScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val page = SpoilNotSurfaces.current.page
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = page,
        snackbarHost = snackbarHost,
        bottomBar = bottomBar,
        topBar = {
            TwoRowsTopAppBar(
                title = { large ->
                    Text(
                        title,
                        style = if (large) SpoilNotText.PushedTitle else SpoilNotText.ScreenTitle,
                        // The page has just shown a long name whole, so in the bar it takes one line.
                        maxLines = if (large) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 4.dp).semantics { heading() },
                    )
                },
                subtitle = { large ->
                    if (large && eyebrow != null) {
                        Text(
                            eyebrow,
                            style = SpoilNotText.ScreenEyebrow,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp).testTag("screen_eyebrow"),
                        )
                    }
                },
                // Material keeps 4 dp beside its buttons: with these 12 they stand on the page's 16 dp margins.
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.padding(start = 12.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    actions()
                    Spacer(Modifier.width(12.dp))
                },
                collapsedHeight = 64.dp,
                expandedHeight = if (eyebrow == null) 108.dp else 128.dp,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = page,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding -> CenteredContent(padding, content) }
}

/**
 * The bar under a screen's content that holds its main button (DESIGN 19.9, 19.11), such as Start cooking or Save on
 * a recipe preview: `surfaceContainer`, so the content scrolls clear of it.
 */
@Composable
fun BottomActionBar(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier
                .windowInsetsPadding(
                    WindowInsets.systemBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                )
                .heightIn(min = 80.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) { content() }
    }
}
