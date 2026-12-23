package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.motion.Motion
import com.parcha.spoilnot.core.designsystem.motion.rememberReduceMotion
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.navigation.LocalJoinRequestCount

/** Content never grows wider than this on compact screens (DESIGN 6.2). */
val MaxContentWidth = 640.dp

/** Material 3 expanded window width threshold (tablets, foldables, desktop). */
val ExpandedMinWidth = 840.dp

/** Content column cap on expanded screens (aligned with Web wide layout). */
val MaxExpandedContentWidth = 1280.dp

/** True when the shell width is at least [ExpandedMinWidth] (840 dp); compact screens stay false. */
val LocalIsExpanded = compositionLocalOf { false }

/** Extracts 1–2 uppercase initials from a member display name ("Sam Rivera" -> "SR", "Sam" -> "SA"). */
fun userInitials(name: String?): String? {
    val trimmed = name?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val parts = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
    val raw = if (parts.size >= 2) {
        "${parts.first().first()}${parts.last().first()}"
    } else {
        trimmed.take(2)
    }
    return raw.uppercase()
}

/** The least room under a list's last row: a floating button at 1.0× text with its margins. */
private val MinListBottomPadding = 96.dp

/** How tall a floating button is at 1.0× text, and a [FabMenu]'s button at any size (DESIGN 20.6). */
private val FabHeight = 56.dp

/** Space left above a floating button beyond its own height and Material's 16 dp margin under it. */
private val FloatingButtonGap = 24.dp

/** How far the join-request badge's number grows with the phone's text size; the badge itself doesn't grow. */
private const val BADGE_MAX_FONT_SCALE = 1.2f

/**
 * Tells the shell how much room a tab's floating button takes, so that the shell's own snackbar goes above it
 * (DESIGN 20.6). Called with a key for the tab and 0 dp when it leaves.
 */
val LocalFloatingButtonRoom = staticCompositionLocalOf<(Any, Dp) -> Unit> { { _, _ -> } }

/** The bottom padding a screen's list needs, provided by [TabScaffold]; see [listBottomPadding]. */
val LocalListBottomPadding = compositionLocalOf { MinListBottomPadding }

/**
 * Bottom padding for a list on a tab (DESIGN 6.8, after v1, review UX-14): the floating button's measured height
 * plus its margins, at least 96 dp, so the last row (and its ⋮) can scroll clear of the button at any text size.
 */
@Composable
@ReadOnlyComposable
fun listBottomPadding(): Dp = LocalListBottomPadding.current

/**
 * Scaffold for a main tab (DESIGN 20.6, 20.7): the tinted page, and a pinned [ScreenHeader] with the [title], the
 * screen's [actions] and the button that opens Settings, 64 dp tall at 1.0× text. The header takes `surfaceContainer`
 * while content is [scrolled] under it. The main action is a [floatingActionButton] or a [fabMenu] (a [FabMenu]). Only
 * a wide window, where the rail has Settings, shows the [eyebrow] line above the title and [titleContent] in its
 * place (DESIGN 20.19).
 *
 * While items are selected pass [onClearSelection]: the header then starts with an X that calls it, the [title] says
 * how many, and the button that opens Settings makes room (DESIGN 20.9).
 *
 * [header] replaces the whole header, the status bar's room included, as store mode's does (DESIGN 20.15).
 */
@Composable
fun TabScaffold(
    title: String,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    eyebrow: String? = null,
    scrolled: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    fabMenu: (@Composable () -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    titleContent: (@Composable () -> Unit)? = null,
    onClearSelection: (() -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    // The floating button grows with the text; lists leave room for what it measures (review UX-14).
    var fabHeight by remember { mutableIntStateOf(0) }
    val reportRoomKey = remember { Any() }
    val density = LocalDensity.current
    val listPadding = max(MinListBottomPadding, with(density) { fabHeight.toDp() } + 16.dp + FloatingButtonGap)
    val reportRoom = LocalFloatingButtonRoom.current
    DisposableEffect(fabHeight, density) {
        val room = if (fabHeight == 0) 0.dp else with(density) { fabHeight.toDp() } + 16.dp
        reportRoom(reportRoomKey, room)
        onDispose { reportRoom(reportRoomKey, 0.dp) }
    }
    val page = SpoilNotSurfaces.current.page
    val expanded = LocalIsExpanded.current
    val headerColor by animateColorAsState(
        if (scrolled) MaterialTheme.colorScheme.surfaceContainer else page,
        Motion.fastEffects(rememberReduceMotion()),
        label = "header",
    )
    Box(modifier) {
        Scaffold(
            containerColor = page,
            floatingActionButton = {
                Box(Modifier.onSizeChanged { fabHeight = it.height }) {
                    // The menu is drawn over the whole tab; its button's place is kept free here, for the snackbar too.
                    if (fabMenu != null) Spacer(Modifier.size(FabHeight)) else floatingActionButton()
                }
            },
            bottomBar = bottomBar,
            snackbarHost = snackbarHost,
            topBar = {
                if (header != null) {
                    header()
                } else if (expanded) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(headerColor)
                            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top)),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        ScreenHeader(
                            title = title,
                            subtitle = subtitle,
                            eyebrow = eyebrow,
                            titleContent = titleContent,
                            onClearSelection = onClearSelection,
                            modifier = Modifier.widthIn(max = MaxExpandedContentWidth),
                        ) {
                            actions()
                        }
                    }
                } else {
                    ScreenHeader(
                        title = title,
                        subtitle = subtitle,
                        onClearSelection = onClearSelection,
                        modifier = Modifier
                            .background(headerColor)
                            .windowInsetsPadding(
                                WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                            ),
                    ) {
                        actions()
                        if (onClearSelection == null) SettingsButton(onOpenSettings)
                    }
                }
            },
        ) { padding ->
            CompositionLocalProvider(LocalListBottomPadding provides listPadding) { CenteredContent(padding, content) }
        }
        fabMenu?.invoke()
    }
}

/**
 * The button that opens Settings (DESIGN 6.2, 19.7): a tonal circle with a person, and a badge with the number of
 * waiting join requests for the owner. The description says how many; the badge's number isn't read again (review
 * A11Y-08).
 */
@Composable
internal fun SettingsButton(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val requests = LocalJoinRequestCount.current
    val description = if (requests > 0) {
        pluralStringResource(R.plurals.open_settings_with_requests, requests, requests)
    } else {
        stringResource(R.string.open_settings)
    }
    // The tour's last step points here (DESIGN 5.8); the key matches TourTarget.Settings.
    FilledTonalIconButton(
        onClick = onOpenSettings,
        modifier = modifier
            .size(48.dp)
            .coachMark("tour_settings")
            .semantics { contentDescription = description },
    ) {
        BadgedBox(
            badge = {
                if (requests > 0) {
                    // Material's badge has a fixed size, so its number grows only to 1.2× text, like tab labels.
                    val density = LocalDensity.current
                    val capped = Density(density.density, density.fontScale.coerceAtMost(BADGE_MAX_FONT_SCALE))
                    CompositionLocalProvider(LocalDensity provides capped) {
                        Badge { Text(requests.toString(), Modifier.clearAndSetSemantics { }) }
                    }
                }
            },
        ) {
            Icon(Icons.Rounded.Person, contentDescription = null)
        }
    }
}

/** Scaffold for a pushed screen: small top app bar with a back button, on the page's color (DESIGN 19.2). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val page = SpoilNotSurfaces.current.page
    Scaffold(
        modifier = modifier,
        containerColor = page,
        snackbarHost = snackbarHost,
        floatingActionButton = floatingActionButton,
        bottomBar = bottomBar,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = page, scrolledContainerColor = page),
            )
        },
    ) { padding -> CenteredContent(padding, content) }
}

@Composable
internal fun CenteredContent(padding: PaddingValues, content: @Composable (PaddingValues) -> Unit) {
    val maxWidth = if (LocalIsExpanded.current) MaxExpandedContentWidth else MaxContentWidth
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = maxWidth).fillMaxSize()) { content(padding) }
    }
}
