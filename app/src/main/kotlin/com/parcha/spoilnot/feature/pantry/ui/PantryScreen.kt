package com.parcha.spoilnot.feature.pantry.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.EmptyState
import com.parcha.spoilnot.core.designsystem.component.GroupHeading
import com.parcha.spoilnot.core.designsystem.component.ListGroupGap
import com.parcha.spoilnot.core.designsystem.component.LoadError
import com.parcha.spoilnot.core.designsystem.component.LocalIsExpanded
import com.parcha.spoilnot.core.designsystem.component.OfflineBanner
import com.parcha.spoilnot.core.designsystem.component.PrimaryButton
import com.parcha.spoilnot.core.designsystem.component.SearchField
import com.parcha.spoilnot.core.designsystem.component.SpoilNotFab
import com.parcha.spoilnot.core.designsystem.component.SpoilNotFilterChip
import com.parcha.spoilnot.core.designsystem.component.SpoilNotMenu
import com.parcha.spoilnot.core.designsystem.component.SpoilNotMenuItem
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSnackbarHost
import com.parcha.spoilnot.core.designsystem.component.TabScaffold
import com.parcha.spoilnot.core.designsystem.component.coachMark
import com.parcha.spoilnot.core.designsystem.component.hardwareShortcuts
import com.parcha.spoilnot.core.designsystem.component.listBottomPadding
import com.parcha.spoilnot.core.designsystem.component.segmentPosition
import com.parcha.spoilnot.core.designsystem.component.segmentShape
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.core.navigation.HideTabBar
import com.parcha.spoilnot.core.ui.MessageEffect
import com.parcha.spoilnot.core.ui.rememberHeldWhileScrolling
import com.parcha.spoilnot.core.ui.rememberRemoteChanges
import com.parcha.spoilnot.core.ui.remoteHighlight
import com.parcha.spoilnot.feature.grocery.domain.AddToPantryRules
import com.parcha.spoilnot.feature.grocery.ui.AddManySheet
import com.parcha.spoilnot.feature.pantry.domain.ExpiryStatus
import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.NeedsAttention
import com.parcha.spoilnot.feature.pantry.domain.PantryBlocks
import com.parcha.spoilnot.feature.pantry.domain.PantryFilter
import com.parcha.spoilnot.feature.pantry.domain.PantryGrouping
import com.parcha.spoilnot.feature.pantry.domain.PantryHeading
import com.parcha.spoilnot.feature.pantry.domain.PantryItem
import com.parcha.spoilnot.feature.pantry.domain.PantryItemGroup
import com.parcha.spoilnot.feature.pantry.domain.PantryLine
import com.parcha.spoilnot.feature.pantry.domain.PantryQuery
import com.parcha.spoilnot.feature.pantry.domain.PantrySort
import com.parcha.spoilnot.feature.pantry.domain.StockBatch
import com.parcha.spoilnot.feature.tutorial.domain.TourTarget
import java.time.LocalDate

@Composable
fun PantryScreen(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PantryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val searchText by viewModel.searchText.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var adding by rememberSaveable { mutableStateOf(false) }
    var addingMany by rememberSaveable { mutableStateOf(false) }
    // IDs saved across rotation so dialogs and sheets stay open when the screen turns.
    var addingForId by rememberSaveable { mutableStateOf<String?>(null) }
    var throwingId by rememberSaveable { mutableStateOf<String?>(null) }
    var movingId by rememberSaveable { mutableStateOf<String?>(null) }
    var openingId by rememberSaveable { mutableStateOf<String?>(null) }
    var usingSomeId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var bulkThrowing by rememberSaveable { mutableStateOf(false) }
    val addingFor = addingForId?.let { id -> state.data.products.firstOrNull { it.id == id } }
    val throwing = throwingId?.let { id -> state.data.batches.firstOrNull { it.id == id } }
    val moving = movingId?.let { id -> state.data.batches.firstOrNull { it.id == id } }
    val opening = openingId?.let { id -> state.data.batches.firstOrNull { it.id == id } }
    val usingSome = usingSomeId?.let { id -> state.data.batches.firstOrNull { it.id == id } }
    val liveIds =
        remember(state.data.batches) { state.data.batches.filter { it.quantity > 0 }.mapTo(HashSet()) { it.id } }
    val activeSelected = remember(selectedIds, liveIds) { selectedIds.filter { it in liveIds } }
    val selectedBatches = remember(activeSelected, state.data.batches) {
        val set = activeSelected.toHashSet()
        state.data.batches.filter { it.id in set && it.quantity > 0 }
    }
    val freezerLabel = stringResource(R.string.location_freezer)
    BackHandler(enabled = selecting || activeSelected.isNotEmpty()) {
        selecting = false
        selectedIds = emptyList()
    }

    MessageEffect(viewModel.messages, snackbar, viewModel::undo)
    LaunchedEffect(Unit) {
        viewModel.openAddRequests.collect { adding = true }
    }

    PantryTab(
        state = state,
        searchText = searchText,
        snackbar = snackbar,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
        selectedIds = activeSelected.toSet(),
        selecting = selecting,
        handlers = PantryHandlers(
            onAdd = { adding = true },
            onSearch = viewModel::setSearch,
            onFilter = viewModel::setFilter,
            onCustomLocationFilter = viewModel::setCustomLocationFilter,
            onSort = viewModel::setSort,
            onGroup = viewModel::setGrouping,
            onRetry = viewModel::retryLoad,
            onOpen = { item ->
                when (item) {
                    is PantryItem.Purchase -> viewModel.openEdit(item.batch)

                    is PantryItem.Out -> {
                        addingForId = item.product.id
                        adding = true
                    }
                }
            },
            onStartSelecting = { selecting = true },
            onToggleSelect = { batch ->
                selecting = true
                selectedIds = if (batch.id in activeSelected) {
                    activeSelected - batch.id
                } else {
                    activeSelected + batch.id
                }
            },
            onClearSelection = {
                selecting = false
                selectedIds = emptyList()
            },
            onBulkStillGood = {
                viewModel.bulkStillGood(selectedBatches)
                selecting = false
                selectedIds = emptyList()
            },
            onBulkUsedUp = {
                viewModel.bulkUsedUp(selectedBatches)
                selecting = false
                selectedIds = emptyList()
            },
            onBulkThrowAway = { bulkThrowing = true },
            onBulkMoveToFreezer = {
                viewModel.bulkMoveToFreezer(selectedBatches, freezerLabel)
                selecting = false
                selectedIds = emptyList()
            },
            actions = BatchActions(
                onMinus = { viewModel.adjust(it, -it.unit.stepDelta()) },
                onPlus = { viewModel.adjust(it, it.unit.stepDelta()) },
                onUseSome = { usingSomeId = it.id },
                onUsedUp = viewModel::usedUp,
                onUsedUpAndAdd = viewModel::usedUpAndAdd,
                onThrowAway = { throwingId = it.id },
                onMove = { movingId = it.id },
                onOpened = { openingId = it.id },
                onStillGood = viewModel::snooze,
            ),
        ),
    )

    if (adding) {
        AddItemSheet(
            products = state.data.products,
            // Once per change of the pantry, not on every recomposition while the sheet is open (review PERF-08).
            productsWithStock = remember(state.data.batches) {
                state.data.batches.filter { it.quantity > 0 }.mapTo(HashSet()) { it.productId }
            },
            today = state.today,
            onSave = { draft ->
                viewModel.add(draft) {
                    adding = false
                    addingForId = null
                }
            },
            onSaveAndAddAnother = { draft -> viewModel.add(draft) {} },
            onAddMany = {
                adding = false
                addingMany = true
            },
            onDismiss = {
                adding = false
                addingForId = null
            },
            prefill = addingFor,
            groceryLists = state.groceryLists,
            customLocations = state.customLocations,
        )
    }
    if (addingMany) {
        AddManySheet(
            initial = emptyList(),
            products = state.data.products.map { it.name },
            onAdd = { texts -> viewModel.addMany(texts) { addingMany = false } },
            onDismiss = { addingMany = false },
            details = { text ->
                val entry = remember(text, state.data, state.today) {
                    AddToPantryRules.typed(text, state.data, state.today)
                }
                val date = entry.expiryDate?.let { formatDate(it, state.today) }
                stringResource(
                    R.string.grocery_entry_summary,
                    amountText(entry.quantity, entry.unit),
                    entry.location.displayName(),
                    when {
                        date == null -> stringResource(R.string.status_no_date)

                        entry.estimated -> stringResource(
                            R.string.grocery_entry_expires,
                            stringResource(R.string.chip_estimated, date),
                        )

                        else -> stringResource(R.string.grocery_entry_expires, date)
                    },
                )
            },
        )
    }
    if (bulkThrowing && selectedBatches.isNotEmpty()) {
        ThrowAwayDialog(
            name = "",
            showAddToGrocery = false,
            titleOverride = pluralStringResource(
                R.plurals.throw_away_bulk_title,
                selectedBatches.size,
                selectedBatches.size,
            ),
            onConfirm = { reason, _ ->
                viewModel.bulkThrowAway(selectedBatches, reason)
                selecting = false
                selectedIds = emptyList()
            },
            onDismiss = { bulkThrowing = false },
        )
    }
    throwing?.let { batch ->
        val isStaple = state.data.products.firstOrNull { it.id == batch.productId }?.autoAddToGrocery == true
        ThrowAwayDialog(
            name = batch.productName,
            showAddToGrocery = !isStaple,
            onConfirm = { reason, addToGrocery -> viewModel.throwAway(batch, reason, addToGrocery) },
            onDismiss = { throwingId = null },
        )
    }
    usingSome?.let { batch ->
        UseSomeDialog(
            batch = batch,
            onUse = { amount -> viewModel.adjust(batch, -amount) },
            onDismiss = { usingSomeId = null },
        )
    }
    moving?.let { batch ->
        val allLocs = Location.all(state.customLocations)
        val labels = allLocs.associateWith { it.displayName() }
        MoveDialog(
            batch = batch,
            today = state.today,
            onMove = { location, quantity, expiry ->
                viewModel.move(batch, location, quantity, expiry, labels[location] ?: location.wire)
            },
            onDismiss = { movingId = null },
            customLocations = state.customLocations,
            autoFreezeThawExpiry = state.autoFreezeThawExpiry,
        )
    }
    opening?.let { batch ->
        val product = state.data.products.firstOrNull { it.id == batch.productId }
        OpenedSheet(
            batch = batch,
            rememberedDays = product?.openedShelfLifeDays,
            today = state.today,
            onSave = { count, days ->
                viewModel.markOpened(batch, count, days, product)
                openingId = null
            },
            onDismiss = { openingId = null },
        )
    }
    // The Edit window watches its item while open (after v1, DESIGN 9.2); the view model closes it when the item goes.
    state.edit?.let { edit ->
        key(edit.base.batch.id) {
            EditItemSheet(
                batch = edit.base.batch,
                product = edit.base.product,
                canChangeUnit = edit.canChangeUnit,
                today = state.today,
                onSave = viewModel::saveEdit,
                onDismiss = viewModel::closeEdit,
                base = edit.base.edit,
                changed = edit.changed,
                changedBy = edit.changedBy,
                onReviewed = viewModel::reviewEdit,
                groceryLists = state.groceryLists,
                customLocations = state.customLocations,
            )
        }
    }
}

/** What the Pantry tab does with a tap, so [PantryTab] can be drawn without its view model. */
internal data class PantryHandlers(
    val onAdd: () -> Unit,
    val onSearch: (String) -> Unit,
    val onFilter: (PantryFilter) -> Unit,
    val onSort: (PantrySort) -> Unit,
    val onGroup: (PantryGrouping) -> Unit,
    val onRetry: () -> Unit,
    val onOpen: (PantryItem) -> Unit,
    val actions: BatchActions,
    val onCustomLocationFilter: (String?) -> Unit = {},
    val onStartSelecting: () -> Unit = {},
    val onToggleSelect: (StockBatch) -> Unit = {},
    val onClearSelection: () -> Unit = {},
    val onBulkStillGood: () -> Unit = {},
    val onBulkUsedUp: () -> Unit = {},
    val onBulkThrowAway: () -> Unit = {},
    val onBulkMoveToFreezer: () -> Unit = {},
)

/**
 * The Pantry tab (DESIGN 5.2, 20.9): the search field, the filter chips and the list, in two groups in the default
 * view, with Add item floating over it. Selecting items counts them in the header, hides the tab bar and shows the
 * selection toolbar.
 */
@Composable
internal fun PantryTab(
    state: PantryViewModel.UiState,
    snackbar: SnackbarHostState,
    onOpenSettings: () -> Unit,
    handlers: PantryHandlers,
    modifier: Modifier = Modifier,
    // The view model's own copy, never `state`'s, which comes back later (PantryViewModel.searchText).
    searchText: String = state.query.search,
    listState: LazyListState = rememberLazyListState(),
    selectedIds: Set<String> = emptySet(),
    selecting: Boolean = false,
) {
    val searchFocus = remember { FocusRequester() }
    var searchFocused by remember { mutableStateOf(false) }
    val selectionMode = selecting || selectedIds.isNotEmpty()
    val autoRestockCount = remember(state.data.products) { state.data.products.count { it.autoAddToGrocery } }
    HideTabBar(selectionMode)
    val baseEyebrow = pluralStringResource(R.plurals.pantry_eyebrow_items, state.itemCount, state.itemCount)
    val eyebrow = when {
        state.loading || selectionMode -> null
        autoRestockCount > 0 -> stringResource(R.string.pantry_eyebrow_auto, baseEyebrow, autoRestockCount)
        else -> baseEyebrow
    }
    TabScaffold(
        title = if (selectionMode) {
            pluralStringResource(R.plurals.pantry_selected_count, selectedIds.size, selectedIds.size)
        } else {
            stringResource(R.string.tab_pantry)
        },
        eyebrow = eyebrow,
        onOpenSettings = onOpenSettings,
        modifier = modifier
            .hardwareShortcuts(
                searchFocus = searchFocus.takeIf { !state.pantryEmpty },
                onNew = handlers.onAdd,
                typingInField = { searchFocused },
            )
            .testTag("screen_pantry"),
        onClearSelection = handlers.onClearSelection.takeIf { selectionMode },
        actions = {
            // A phone starts a selection with a long press or the row's menu (DESIGN 20.19).
            if (LocalIsExpanded.current && !state.loading && !state.pantryEmpty && !selectionMode) {
                Surface(
                    onClick = handlers.onStartSelecting,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.testTag("button_select_items"),
                ) {
                    Text(
                        stringResource(R.string.pantry_select),
                        style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        },
        snackbarHost = { SpoilNotSnackbarHost(snackbar) },
        floatingActionButton = {
            if (!state.pantryEmpty && !selectionMode) {
                SpoilNotFab(
                    text = stringResource(R.string.action_add_item),
                    icon = Icons.Rounded.Add,
                    onClick = handlers.onAdd,
                    modifier = Modifier.testTag("fab_add_item").coachMark(TourTarget.AddItem.key),
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                val offlineBanner = @Composable {
                    if (!state.loadFailed) OfflineBanner(offline = state.offline && !state.loading)
                }
                if (state.loadFailed) LoadError(onRetry = handlers.onRetry)
                when {
                    state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (!state.loadFailed) CircularProgressIndicator()
                    }

                    state.pantryEmpty -> {
                        offlineBanner()
                        EmptyPantry(handlers.onAdd)
                    }

                    else -> {
                        SearchField(
                            value = searchText,
                            onValueChange = handlers.onSearch,
                            placeholder = stringResource(R.string.pantry_search),
                            clearLabel = stringResource(R.string.action_cancel),
                            voice = true,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .focusRequester(searchFocus)
                                .onFocusChanged { searchFocused = it.hasFocus }
                                .testTag("pantry_search"),
                        )
                        offlineBanner()
                        FilterRow(
                            selected = state.query.filter,
                            selectedCustom = state.query.customLocation,
                            customLocations = state.customLocations,
                            onSelect = handlers.onFilter,
                            onSelectCustom = handlers.onCustomLocationFilter,
                        )
                        PantryList(
                            groups = state.groups,
                            query = state.query,
                            batches = state.data.batches,
                            today = state.today,
                            listState = listState,
                            actions = handlers.actions,
                            onOpen = handlers.onOpen,
                            selectedIds = selectedIds,
                            selectionMode = selectionMode,
                            onToggleSelect = handlers.onToggleSelect,
                            quietBestBefore = state.quietBestBefore,
                            onSort = handlers.onSort,
                            onGroup = handlers.onGroup,
                        )
                    }
                }
            }
            if (selectionMode) {
                val stillGood = remember(selectedIds, state.data.batches, state.today) {
                    state.data.batches.any {
                        it.id in selectedIds && NeedsAttention.includes(ExpiryStatus.of(it.expiryDate, state.today))
                    }
                }
                SelectionToolbar(
                    enabled = selectedIds.isNotEmpty(),
                    stillGoodEnabled = stillGood,
                    autoFreezeThawExpiry = state.autoFreezeThawExpiry,
                    handlers = handlers,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}

/** What to do with the selected items (DESIGN 20.9): floating, fully round, with Used up as its main button. */
@Composable
private fun SelectionToolbar(
    enabled: Boolean,
    stillGoodEnabled: Boolean,
    autoFreezeThawExpiry: Boolean,
    handlers: PantryHandlers,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        shadowElevation = 6.dp,
        modifier = modifier.widthIn(max = SelectionToolbarMaxWidth).fillMaxWidth().testTag("pantry_selection_bar"),
    ) {
        Row(
            Modifier.heightIn(min = 64.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ToolbarIcon(
                Icons.Rounded.Schedule,
                stringResource(R.string.action_still_good),
                handlers.onBulkStillGood,
                enabled && stillGoodEnabled,
                Modifier.testTag("bulk_still_good"),
            )
            ToolbarIcon(
                Icons.Outlined.AcUnit,
                stringResource(
                    if (autoFreezeThawExpiry) R.string.pantry_bulk_freeze_short else R.string.action_move_to_freezer,
                ),
                handlers.onBulkMoveToFreezer,
                enabled,
                Modifier.testTag("bulk_move_freezer"),
            )
            ToolbarIcon(
                Icons.Rounded.DeleteOutline,
                stringResource(R.string.action_throw_away),
                handlers.onBulkThrowAway,
                enabled,
                Modifier.testTag("bulk_throw_away"),
            )
            Button(
                onClick = handlers.onBulkUsedUp,
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp).testTag("bulk_used_up"),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_used_up), style = SpoilNotText.ButtonMedium)
            }
        }
    }
}

@Composable
private fun ToolbarIcon(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Icon(icon, contentDescription = label)
    }
}

/** A phone's width; a wide window centers the toolbar under the list. */
private val SelectionToolbarMaxWidth = 480.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PantryList(
    groups: List<PantryItemGroup>,
    query: PantryQuery,
    batches: List<StockBatch>,
    today: LocalDate,
    listState: LazyListState,
    actions: BatchActions,
    onOpen: (PantryItem) -> Unit,
    selectedIds: Set<String> = emptySet(),
    selectionMode: Boolean = selectedIds.isNotEmpty(),
    onToggleSelect: (StockBatch) -> Unit = {},
    quietBestBefore: Boolean = false,
    onSort: (PantrySort) -> Unit,
    onGroup: (PantryGrouping) -> Unit,
) {
    // A remote change must not move the list under the user's finger (DESIGN 6.4): hold updates while scrolling. The
    // rows are held with the query that picked them and every batch, so all of them change in the same frame.
    val (shown, shownQuery, allBatches) = rememberHeldWhileScrolling(ShownRows(groups, query, batches), listState)
    // Rows another phone changed get a short highlight (DESIGN 6.4). Told from every batch, not the rows shown: a row
    // that a wider search or filter brings back isn't new (after v1, 2026-11-17; it was highlighted as if another
    // phone had added it).
    val remote = rememberRemoteChanges(
        allBatches,
        id = { it.id },
        pending = { it.pendingSync },
        content = { it.copy(pendingSync = false) },
    )
    // A new search, filter, sort or grouping starts the list at the top (owner, 2026-11-21). The list otherwise keeps
    // the row that was first in view, so taking a filter off left the default view scrolled past Use first. Asked for
    // after the composition is applied and before the frame's layout, so the list never shows the old place.
    val listQuery = remember { LastQuery(shownQuery) }
    SideEffect {
        if (listQuery.value != shownQuery) {
            listQuery.value = shownQuery
            listState.requestScrollToItem(0)
        }
    }

    // The first heading has the sort button (DESIGN 20.9). Where the first rows have no heading of their own, the order
    // they are in is the heading.
    val sortHeading = @Composable { heading: PantryHeading?, modifier: Modifier ->
        Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            GroupHeading(heading?.text() ?: stringResource(shownQuery.sort.label()), Modifier.weight(1f))
            SortGroupMenu(shownQuery.sort, shownQuery.grouping, onSort, onGroup)
        }
    }
    if (shown.isEmpty()) {
        sortHeading(null, Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp))
        EmptyState(icon = Icons.Rounded.Search, message = stringResource(R.string.pantry_no_matches))
        return
    }
    // A backlog of expired food folds into one row (after v1); its rows show on request.
    var showExpired by rememberSaveable { mutableStateOf(false) }
    var expandedQtyId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(selectionMode) { if (selectionMode) expandedQtyId = null }
    val blocks = remember(shown, shownQuery, showExpired) { PantryBlocks.of(shown, shownQuery, showExpired) }
    val page = SpoilNotSurfaces.current.page
    // A new search, filter, sort or grouping replaces the rows at once: the list is composed afresh for it, so no row
    // fades or slides; only changes to the food itself animate (DESIGN 6.4). A row keeps the animation it was last
    // composed with, so a row leaving can't be told not to fade any other way. Animating the rows on screen at each
    // key typed kept the list drawing all through the typing (after v1, 2026-11-17, JankBenchmark). The scroll
    // position is the screen's [listState], so it stays.
    key(shownQuery) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = listBottomPadding()),
            modifier = Modifier.fillMaxSize().testTag("pantry_list").coachMark(TourTarget.PantryList.key),
        ) {
            blocks.forEachIndexed { blockIndex, block ->
                // Groups sit 12 dp apart; a heading carries the gap above its group.
                val gap = if (blockIndex == 0) 0.dp else BlockGap
                if (blockIndex == 0 || block.heading != null) {
                    stickyHeader(key = "heading-${block.key}", contentType = "heading") {
                        // On the page's color, so rows scrolling under it don't show through. TalkBack's headings
                        // navigation jumps from group to group (review A11Y-09).
                        val onPage = Modifier.fillMaxWidth().background(page)
                        if (blockIndex == 0) {
                            sortHeading(block.heading, onPage)
                        } else {
                            block.heading?.let { GroupHeading(it.text(), onPage.padding(top = gap, bottom = 6.dp)) }
                        }
                    }
                }
                // A scrolled-off slot is reused only for the same kind of row (review PERF-08). The key is the row's
                // alone, not its block's: a row that changes block (Use first to Everything else, or the sections to
                // one list) slides there instead of fading out while a copy fades in (review UI-04).
                itemsIndexed(
                    block.lines,
                    key = { _, line -> line.key },
                    contentType = { _, line -> line.contentType() },
                ) { index, line ->
                    val position = segmentPosition(index, block.lines.size)
                    val top = when {
                        index > 0 -> ListGroupGap
                        block.heading == null && blockIndex > 0 -> gap
                        else -> 0.dp
                    }
                    val rowModifier = Modifier.animateItem().padding(top = top)
                    when (line) {
                        is PantryLine.Folded -> ExpiredFoldRow(
                            count = line.count,
                            shown = showExpired,
                            onToggle = { showExpired = !showExpired },
                            modifier = rowModifier,
                            position = position,
                        )

                        is PantryLine.Item -> PantryItemRow(
                            item = line.item,
                            today = today,
                            actions = actions,
                            onOpen = onOpen,
                            modifier = rowModifier.remoteHighlight(line.item.key in remote, segmentShape(position)),
                            position = position,
                            selectionMode = selectionMode,
                            selected = line.item is PantryItem.Purchase && line.item.batch.id in selectedIds,
                            onToggleSelect = onToggleSelect,
                            onStartSelect = onToggleSelect,
                            qtyExpanded = line.item is PantryItem.Purchase && expandedQtyId == line.item.batch.id,
                            onToggleQty = { expandedQtyId = it },
                            quietBestBefore = quietBestBefore,
                        )
                    }
                }
            }
        }
    }
}

/** The query the list was last composed for, compared without making the list recompose. */
private class LastQuery(var value: PantryQuery)

/**
 * The rows the list shows, the query that picked them and every batch in the pantry (for telling another phone's
 * changes), held together while the list scrolls.
 */
private data class ShownRows(val groups: List<PantryItemGroup>, val query: PantryQuery, val batches: List<StockBatch>)

private fun PantryLine.contentType(): String = when (this) {
    is PantryLine.Folded -> "folded"
    is PantryLine.Item -> if (item is PantryItem.Out) "out" else "purchase"
}

/** The space between two groups of the list. */
private val BlockGap = 12.dp

@Composable
private fun PantryHeading.text(): String = when (this) {
    PantryHeading.UseFirst -> stringResource(R.string.pantry_use_first)
    PantryHeading.EverythingElse -> stringResource(R.string.pantry_everything_else)
    is PantryHeading.At -> location.displayName()
    is PantryHeading.Kind -> stringResource(category.label())
}

/** One row of filters (DESIGN 20.9). None chosen means everything; a tap on the chosen one clears it. */
@Composable
private fun FilterRow(
    selected: PantryFilter,
    selectedCustom: String?,
    customLocations: List<String>,
    onSelect: (PantryFilter) -> Unit,
    onSelectCustom: (String?) -> Unit,
) {
    val scroll = rememberScrollState()
    // Where each chip starts, so a filter chosen elsewhere (a digest, a Home card) scrolls into view.
    val starts = remember { mutableStateMapOf<String, Int>() }
    val activeKey = selectedCustom?.let { "custom_$it" } ?: selected.name
    LaunchedEffect(activeKey, starts[activeKey]) {
        starts[activeKey]?.let { scroll.animateScrollTo((it - scroll.viewportSize / 3).coerceAtLeast(0)) }
    }
    Row(
        Modifier.horizontalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val chip = @Composable { filter: PantryFilter ->
            val isSelected = selectedCustom == null && filter == selected
            SpoilNotFilterChip(
                text = stringResource(filter.label()),
                selected = isSelected,
                onClick = { onSelect(if (isSelected) PantryFilter.All else filter) },
                modifier = Modifier
                    .onPlaced { starts[filter.name] = it.positionInParent().x.toInt() }
                    .testTag("pantry_filter_${filter.name}"),
            )
        }
        listOf(
            PantryFilter.NeedsAttention,
            PantryFilter.AutoRestock,
            PantryFilter.Fridge,
            PantryFilter.Freezer,
            PantryFilter.Pantry,
            PantryFilter.Other,
        ).forEach { chip(it) }
        customLocations.forEach { loc ->
            val isSelected = selectedCustom == loc
            SpoilNotFilterChip(
                text = loc,
                selected = isSelected,
                onClick = { onSelectCustom(if (isSelected) null else loc) },
                modifier = Modifier
                    .onPlaced { starts["custom_$loc"] = it.positionInParent().x.toInt() }
                    .testTag("pantry_filter_custom_$loc"),
            )
        }
        // Home's expired line opens the first of these, so its chip has to be here to clear it.
        listOf(PantryFilter.Expired, PantryFilter.LowStock).forEach { chip(it) }
    }
}

private fun PantryFilter.label(): Int = when (this) {
    PantryFilter.All -> error("No chip: nothing chosen means everything")
    PantryFilter.Fridge -> R.string.location_fridge
    PantryFilter.Freezer -> R.string.location_freezer
    PantryFilter.Pantry -> R.string.location_pantry
    PantryFilter.Other -> R.string.location_other
    PantryFilter.NeedsAttention -> R.string.filter_needs_attention
    PantryFilter.Expired -> R.string.filter_expired
    PantryFilter.LowStock -> R.string.filter_low_stock
    PantryFilter.AutoRestock -> R.string.pantry_filter_auto_restock
}

private fun PantrySort.label(): Int = when (this) {
    PantrySort.SoonestExpiry -> R.string.sort_soonest
    PantrySort.Name -> R.string.sort_name
    PantrySort.RecentlyAdded -> R.string.sort_recent
}

@Composable
private fun SortGroupMenu(
    sort: PantrySort,
    grouping: PantryGrouping,
    onSort: (PantrySort) -> Unit,
    onGroup: (PantryGrouping) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = stringResource(R.string.sort_and_group))
        }
        SpoilNotMenu(expanded = open, onDismissRequest = { open = false }) {
            MenuHeader(R.string.sort_title)
            PantrySort.entries.forEach { value -> CheckItem(value.label(), value == sort) { onSort(value) } }
            MenuHeader(R.string.group_title)
            listOf(
                PantryGrouping.None to R.string.group_none,
                PantryGrouping.Location to R.string.group_location,
                PantryGrouping.Category to R.string.group_category,
            )
                .forEach { (value, label) -> CheckItem(label, value == grouping) { onGroup(value) } }
        }
    }
}

@Composable
private fun MenuHeader(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
private fun CheckItem(label: Int, checked: Boolean, onClick: () -> Unit) {
    SpoilNotMenuItem(
        text = { Text(stringResource(label)) },
        onClick = onClick,
        leadingIcon = {
            if (checked) Icon(Icons.Rounded.Check, contentDescription = null) else Box(Modifier.size(24.dp))
        },
    )
}

/** An empty pantry: the kitchen in a leaf (DESIGN 19.3), one sentence, and the main button. */
@Composable
private fun EmptyPantry(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 40.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.size(EmptyLeafSize).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Kitchen,
                contentDescription = null,
                modifier = Modifier.size(60.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Text(
            stringResource(R.string.pantry_empty_body),
            style = EmptySentence,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        PrimaryButton(
            stringResource(R.string.action_add_first_item),
            onClick = onAdd,
            modifier = Modifier.width(
                IntrinsicSize.Max,
            ).testTag("button_add_first_item").coachMark(TourTarget.AddItem.key),
        )
    }
}

/** The empty pantry's sentence, 18 / 26 (the mockup's). */
private val EmptySentence = SpoilNotText.FieldText.copy(fontSize = 18.sp, lineHeight = 26.sp)

/** The leaf of an empty pantry. */
private val EmptyLeafSize = 132.dp
