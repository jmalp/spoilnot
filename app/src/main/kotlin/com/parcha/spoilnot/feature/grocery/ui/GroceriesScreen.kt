package com.parcha.spoilnot.feature.grocery.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.AccentCard
import com.parcha.spoilnot.core.designsystem.component.CircularCheckbox
import com.parcha.spoilnot.core.designsystem.component.EmptyState
import com.parcha.spoilnot.core.designsystem.component.FormTextField
import com.parcha.spoilnot.core.designsystem.component.GroupHeading
import com.parcha.spoilnot.core.designsystem.component.LabelChip
import com.parcha.spoilnot.core.designsystem.component.LabelChipKind
import com.parcha.spoilnot.core.designsystem.component.LeafBadge
import com.parcha.spoilnot.core.designsystem.component.ListGroupGap
import com.parcha.spoilnot.core.designsystem.component.ListSegment
import com.parcha.spoilnot.core.designsystem.component.LoadError
import com.parcha.spoilnot.core.designsystem.component.LocalIsExpanded
import com.parcha.spoilnot.core.designsystem.component.MenuShape
import com.parcha.spoilnot.core.designsystem.component.OfflineBanner
import com.parcha.spoilnot.core.designsystem.component.PillField
import com.parcha.spoilnot.core.designsystem.component.SegmentPosition
import com.parcha.spoilnot.core.designsystem.component.SnackbarAction
import com.parcha.spoilnot.core.designsystem.component.SpoilNotFab
import com.parcha.spoilnot.core.designsystem.component.SpoilNotFilterChip
import com.parcha.spoilnot.core.designsystem.component.SpoilNotMenu
import com.parcha.spoilnot.core.designsystem.component.SpoilNotMenuItem
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSnackbarHost
import com.parcha.spoilnot.core.designsystem.component.TabScaffold
import com.parcha.spoilnot.core.designsystem.component.WavyProgressBar
import com.parcha.spoilnot.core.designsystem.component.coachMark
import com.parcha.spoilnot.core.designsystem.component.hardwareShortcuts
import com.parcha.spoilnot.core.designsystem.component.isLargeText
import com.parcha.spoilnot.core.designsystem.component.listBottomPadding
import com.parcha.spoilnot.core.designsystem.component.segmentPosition
import com.parcha.spoilnot.core.designsystem.component.segmentShape
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.core.ui.MessageEffect
import com.parcha.spoilnot.core.ui.rememberHeldWhileScrolling
import com.parcha.spoilnot.core.ui.rememberRemoteChanges
import com.parcha.spoilnot.core.ui.remoteHighlight
import com.parcha.spoilnot.feature.grocery.domain.GroceryItem
import com.parcha.spoilnot.feature.grocery.domain.GroceryList
import com.parcha.spoilnot.feature.grocery.domain.GroceryRules
import com.parcha.spoilnot.feature.grocery.domain.ItemSource
import com.parcha.spoilnot.feature.grocery.domain.RestockEngine
import com.parcha.spoilnot.feature.pantry.ui.amountDescription
import com.parcha.spoilnot.feature.pantry.ui.amountText
import com.parcha.spoilnot.feature.pantry.ui.label
import com.parcha.spoilnot.feature.tutorial.domain.TourTarget
import kotlinx.coroutines.launch

@Composable
fun GroceriesScreen(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPantry: () -> Unit = {},
    startAdding: Boolean = false,
    onStartedAdding: () -> Unit = {},
    viewModel: GroceriesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val duplicate by viewModel.duplicate.collectAsStateWithLifecycle()
    val otherListDuplicate by viewModel.otherListDuplicate.collectAsStateWithLifecycle()
    val canViewInPantry by viewModel.canViewInPantry.collectAsStateWithLifecycle()
    val aisleHint by viewModel.aisleHint.collectAsStateWithLifecycle()
    val text by viewModel.quickAddText.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var shopping by rememberSaveable { mutableStateOf(false) }
    var editingStoreLocation by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var movingId by rememberSaveable { mutableStateOf<String?>(null) }
    var listDialog by rememberSaveable { mutableStateOf<ListDialog?>(null) }
    val editing = editingId?.let { id -> state.items.firstOrNull { it.id == id } }
    val moving = movingId?.let { id -> state.items.firstOrNull { it.id == id } }
    val listState = rememberLazyListState()
    val clearText = { viewModel.setQuickAddText("") }

    MessageEffect(viewModel.messages, snackbar, viewModel::undo)
    LaunchedEffect(Unit) {
        viewModel.openCheckoutRequests.collect { shopping = true }
    }
    LaunchedEffect(state.ready) {
        if (state.ready) viewModel.checkForegroundStoreArrival()
    }
    LaunchedEffect(snackbar.currentSnackbarData) {
        if (snackbar.currentSnackbarData == null && canViewInPantry) viewModel.clearViewInPantry()
    }

    GroceriesTab(
        state = state,
        text = text,
        suggestions = suggestions,
        aisleHint = aisleHint,
        snackbar = snackbar,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
        listState = listState,
        startAdding = startAdding,
        onStartedAdding = onStartedAdding,
        showViewInPantry = canViewInPantry,
        onViewInPantry = {
            viewModel.clearViewInPantry()
            snackbar.currentSnackbarData?.dismiss()
            onOpenPantry()
        },
        handlers = GroceriesHandlers(
            onSelectList = viewModel::selectList,
            onListDialog = { listDialog = it },
            onShop = { shopping = true },
            onRetry = viewModel::retryLoad,
            onText = viewModel::setQuickAddText,
            onAdd = { value -> if (value.isNotBlank()) viewModel.quickAdd(value, onAdded = clearText) },
            onClearCart = viewModel::clearChecked,
            onDismissHint = viewModel::dismissAisleHint,
            onToggle = viewModel::toggle,
            onDelete = viewModel::delete,
            onEdit = { editingId = it.id },
            onMove = { movingId = it.id },
            onResetAisles = viewModel::resetAisleOrder,
            onToggleInStore = viewModel::toggleInStoreMode,
            onLeaveStore = viewModel::leaveStore,
            onDismissExitPrompt = viewModel::dismissExitPrompt,
            onOpenStoreLocation = { editingStoreLocation = true },
        ),
    )

    duplicate?.let { pending ->
        val canIncrease = pending.request.canIncrease(pending.existing)
        AlertDialog(
            onDismissRequest = viewModel::dismissDuplicate,
            title = { Text(stringResource(R.string.grocery_already_title), style = SpoilNotText.DialogTitle) },
            text = {
                // Amounts in another unit aren't added together (no conversion, DESIGN 2; after v1, LOGIC-08).
                val existing = pending.existing
                val body = if (canIncrease) {
                    stringResource(
                        R.string.grocery_already_more,
                        amountText(pending.request.quantity ?: 1.0, pending.request.unit ?: existing.unit),
                        existingAmount(existing),
                    )
                } else {
                    val unit = checkNotNull(existing.unit)
                    val amount = existing.quantity?.let { amountText(it, unit) } ?: stringResource(unit.label())
                    stringResource(R.string.grocery_already_other_unit, existing.name, amount)
                }
                Text(body)
            },
            confirmButton = {
                if (canIncrease) {
                    TextButton(
                        onClick = { viewModel.increaseDuplicate(clearText) },
                    ) { Text(stringResource(R.string.grocery_increase)) }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = viewModel::dismissDuplicate) { Text(stringResource(R.string.action_cancel)) }
                    TextButton(
                        onClick = { viewModel.addDuplicateAnyway(clearText) },
                    ) { Text(stringResource(R.string.grocery_add_anyway)) }
                }
            },
        )
    }
    otherListDuplicate?.let { match ->
        AlertDialog(
            onDismissRequest = viewModel::dismissCrossListDuplicate,
            title = { Text(stringResource(R.string.grocery_other_list_title), style = SpoilNotText.DialogTitle) },
            text = {
                Text(stringResource(R.string.grocery_other_list_body, match.existing.name, match.otherList.name))
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.moveCrossListDuplicateHere(clearText) },
                    modifier = Modifier.testTag("grocery_other_list_move"),
                ) { Text(stringResource(R.string.grocery_move_here)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = viewModel::dismissCrossListDuplicate) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    TextButton(
                        onClick = { viewModel.addCrossListDuplicateAnyway(clearText) },
                        modifier = Modifier.testTag("grocery_other_list_add_anyway"),
                    ) { Text(stringResource(R.string.grocery_add_here_anyway)) }
                }
            },
        )
    }
    if (shopping) {
        AddToPantrySheet(
            items = state.view.inCart,
            pantry = state.pantry,
            today = state.today,
            drafts = viewModel.pantryDrafts,
            onConfirm = { entries, skipped -> viewModel.addToPantry(entries, skipped) { shopping = false } },
            onDismiss = {
                shopping = false
                viewModel.closeAddToPantry()
            },
            rememberedSkipped = state.skippedKeys,
            customLocations = state.customLocations,
        )
    }
    editing?.let { item ->
        EditItemSheet(
            item,
            onSave = { name, q, u, n, c ->
                viewModel.edit(item, q, u, n, c, name)
                editingId = null
            },
            onDismiss = { editingId = null },
            reason = RestockEngine.reason(item, state.pantry),
        )
    }
    moving?.let { item ->
        val targets = state.lists.filter { it.id != state.list?.id }
        AlertDialog(
            onDismissRequest = { movingId = null },
            title = {
                Text(stringResource(R.string.grocery_move_dialog_title, item.name), style = SpoilNotText.DialogTitle)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    targets.forEach { target ->
                        TextButton(
                            onClick = {
                                viewModel.moveItem(item, target)
                                movingId = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(target.name, style = SpoilNotText.ButtonMedium)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { movingId = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    listDialog?.let { dialog ->
        ListDialogs(
            dialog,
            state.list?.name.orEmpty(),
            onDismiss = { listDialog = null },
            onCreate = viewModel::createList,
            onRename = viewModel::renameList,
            onDelete = viewModel::deleteList,
        )
    }
    if (editingStoreLocation && state.list != null) {
        StoreLocationSheet(
            listName = state.list!!.name,
            existing = state.list!!.storeLocation,
            onCaptureCurrentLocation = viewModel::captureCurrentLocation,
            onGeocodeAddress = viewModel::geocodeAddress,
            hasLocationPermission = viewModel::hasLocationPermission,
            onSave = { loc ->
                viewModel.saveStoreLocation(loc)
                editingStoreLocation = false
            },
            onRemove = {
                viewModel.saveStoreLocation(null)
                editingStoreLocation = false
            },
            onDismiss = { editingStoreLocation = false },
        )
    }
}

/** What the Groceries tab does with a tap, so [GroceriesTab] can be drawn without its view model. */
internal data class GroceriesHandlers(
    val onSelectList: (GroceryList) -> Unit,
    val onListDialog: (ListDialog) -> Unit,
    val onShop: () -> Unit,
    val onRetry: () -> Unit,
    val onText: (String) -> Unit,
    val onAdd: (String) -> Unit,
    val onClearCart: () -> Unit,
    val onDismissHint: () -> Unit,
    val onToggle: (GroceryItem) -> Unit,
    val onDelete: (GroceryItem) -> Unit,
    val onEdit: (GroceryItem) -> Unit,
    val onMove: (GroceryItem) -> Unit = {},
    val onResetAisles: () -> Unit = {},
    val onToggleInStore: () -> Unit = {},
    val onLeaveStore: () -> Unit = {},
    val onDismissExitPrompt: () -> Unit = {},
    val onOpenStoreLocation: () -> Unit = {},
)

/**
 * The Shop tab (DESIGN 5.3, 20.14): the list's name, which switches lists, and what is left to buy; the quick-add
 * field; and the list in aisles, then In cart, with Add to pantry floating over it once something is there.
 */
@Composable
internal fun GroceriesTab(
    state: GroceriesViewModel.UiState,
    text: String,
    suggestions: List<String>,
    aisleHint: Boolean,
    snackbar: SnackbarHostState,
    onOpenSettings: () -> Unit,
    handlers: GroceriesHandlers,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    showViewInPantry: Boolean = false,
    onViewInPantry: (() -> Unit)? = null,
    startAdding: Boolean = false,
    onStartedAdding: () -> Unit = {},
) {
    var cartOpen by rememberSaveable { mutableStateOf(true) }
    var addingInStore by rememberSaveable { mutableStateOf(false) }
    val checkedCount = state.view.inCart.size
    val totalCount = state.items.size
    val expanded = LocalIsExpanded.current
    val quickAddFocus = remember { FocusRequester() }
    var quickAddFocused by remember { mutableStateOf(false) }
    // Grocery item in Home's add menu puts the cursor in Add an item, or opens its dialog in the store (DESIGN 20.8).
    LaunchedEffect(startAdding) {
        if (startAdding) {
            if (state.inStoreMode) addingInStore = true else quickAddFocus.requestFocus()
            onStartedAdding()
        }
    }
    val toBuy = pluralStringResource(R.plurals.grocery_eyebrow_to_buy, state.toBuy, state.toBuy)
    val listMenu = @Composable {
        ListMenu(
            state = state,
            asTitle = expanded,
            onSelect = handlers.onSelectList,
            onDialog = handlers.onListDialog,
            onResetAisles = handlers.onResetAisles,
            onStoreLocation = handlers.onOpenStoreLocation,
        )
    }
    TabScaffold(
        title = stringResource(R.string.tab_shop),
        eyebrow = toBuy.takeIf { !state.loading },
        onOpenSettings = onOpenSettings,
        modifier = modifier
            .hardwareShortcuts(searchFocus = quickAddFocus, typingInField = { quickAddFocused })
            .testTag("screen_groceries"),
        // A wide window's title is the list switcher; a phone has it in the row under the title (DESIGN 20.14, 20.19).
        titleContent = listMenu,
        actions = {
            val colors = MaterialTheme.colorScheme
            val large = isLargeText()
            if (state.list != null) {
                val armed = state.list.storeLocation?.autoInStore == true
                IconButton(
                    onClick = handlers.onOpenStoreLocation,
                    modifier = Modifier.testTag("grocery_store_location"),
                ) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .background(
                                if (armed) colors.primaryContainer else SpoilNotSurfaces.current.row,
                                CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.LocationOn,
                            contentDescription = stringResource(R.string.grocery_store_location),
                            tint = if (armed) colors.onPrimaryContainer else colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            if (large) {
                IconButton(
                    onClick = handlers.onToggleInStore,
                    modifier = Modifier.testTag("grocery_in_store_toggle"),
                ) {
                    Icon(
                        Icons.Rounded.Storefront,
                        contentDescription = stringResource(
                            if (state.inStoreMode) R.string.grocery_in_store_on else R.string.grocery_in_store_mode,
                        ),
                        tint = if (state.inStoreMode) colors.primary else colors.onSurfaceVariant,
                    )
                }
            } else {
                Surface(
                    onClick = handlers.onToggleInStore,
                    shape = CircleShape,
                    color = if (state.inStoreMode) colors.primary else SpoilNotSurfaces.current.row,
                    contentColor = if (state.inStoreMode) colors.onPrimary else colors.onSurfaceVariant,
                    modifier = Modifier.padding(end = 4.dp).testTag("grocery_in_store_toggle"),
                ) {
                    Text(
                        stringResource(
                            if (state.inStoreMode) R.string.grocery_in_store_on else R.string.grocery_instore_short,
                        ),
                        style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        },
        snackbarHost = {
            SpoilNotSnackbarHost(
                snackbar,
                extraAction = if (showViewInPantry && onViewInPantry != null) {
                    {
                        SnackbarAction(
                            stringResource(R.string.grocery_view_in_pantry),
                            onViewInPantry,
                            Modifier.testTag("snackbar_view_in_pantry"),
                        )
                    }
                } else {
                    null
                },
            )
        },
        floatingActionButton = {
            // In the store a phone has Checkout in the dock.
            if (checkedCount > 0 && (expanded || !state.inStoreMode)) {
                SpoilNotFab(
                    text = pluralStringResource(R.plurals.grocery_add_to_pantry, checkedCount, checkedCount),
                    icon = Icons.Rounded.Inventory2,
                    onClick = handlers.onShop,
                    modifier = Modifier.testTag("fab_add_to_pantry"),
                )
            }
        },
        bottomBar = {
            // Until store mode's own screen replaces it, the dock stands where the floating button does.
            if (state.inStoreMode && !expanded) {
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    InStoreFloatingDock(
                        checkedCount = checkedCount,
                        onCheckout = handlers.onShop,
                        onLeave = handlers.onLeaveStore,
                        onQuickAdd = { addingInStore = true },
                    )
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (state.loadFailed) {
                LoadError(onRetry = handlers.onRetry)
            } else {
                OfflineBanner(offline = state.offline)
            }
            if (!expanded) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.weight(1f)) { listMenu() }
                    if (!state.loading) {
                        Text(
                            toBuy,
                            style = SpoilNotText.RowSupporting,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (state.lists.size > 1 && !state.inStoreMode) {
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 6.dp)
                        .testTag("grocery_list_chips"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.lists.forEach { list ->
                        SpoilNotFilterChip(
                            text = list.name,
                            selected = list.id == state.list?.id,
                            onClick = { handlers.onSelectList(list) },
                            modifier = Modifier.testTag("grocery_list_chip_${list.id}"),
                        )
                    }
                }
            }
            if (!state.inStoreMode && state.list?.storeLocation != null) {
                val loc = state.list.storeLocation
                val placeLabel = loc.address.takeIf { it.isNotBlank() } ?: state.list.name
                val colors = MaterialTheme.colorScheme
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        onClick = handlers.onOpenStoreLocation,
                        shape = CircleShape,
                        color = if (loc.autoInStore) {
                            colors.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            SpoilNotSurfaces.current.row
                        },
                        contentColor = if (loc.autoInStore) colors.onPrimaryContainer else colors.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .testTag("grocery_geofence_status"),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                            val geofenceRes = if (loc.autoInStore) {
                                R.string.grocery_geofence_armed
                            } else {
                                R.string.grocery_geofence_off
                            }
                            Text(
                                stringResource(geofenceRes, placeLabel),
                                style = SpoilNotText.ChipLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Surface(
                        onClick = handlers.onToggleInStore,
                        shape = CircleShape,
                        color = colors.surfaceContainerHigh,
                        contentColor = colors.onSurface,
                        modifier = Modifier.testTag("grocery_test_arrival"),
                    ) {
                        Text(
                            stringResource(R.string.grocery_test_arrival),
                            style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
            if (state.inStoreMode) {
                InStoreModeHeader(
                    storeName = state.autoTriggeredStore ?: state.list?.name.orEmpty(),
                    autoTriggered = state.autoTriggeredStore != null,
                    checkedCount = checkedCount,
                    totalCount = totalCount,
                    onLeave = handlers.onLeaveStore,
                )
            } else if (state.exitPromptStore != null && checkedCount > 0) {
                ExitStoreUnpackBanner(
                    storeName = state.exitPromptStore,
                    checkedCount = checkedCount,
                    onUnpack = handlers.onShop,
                    onDismiss = handlers.onDismissExitPrompt,
                )
            }
            if (!state.inStoreMode) {
                QuickAddField(
                    text = text,
                    onText = handlers.onText,
                    suggestions = suggestions,
                    onAdd = handlers.onAdd,
                    focusRequester = quickAddFocus,
                    onFocusChange = { quickAddFocused = it },
                )
            }
            when {
                state.loading -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) { if (!state.loadFailed) CircularProgressIndicator() }

                state.items.isEmpty() -> EmptyState(Icons.Outlined.ShoppingCart, stringResource(R.string.grocery_empty))

                else -> GroceryList(
                    state = state,
                    listState = listState,
                    aisleHint = aisleHint,
                    cartOpen = cartOpen,
                    onToggleCart = { cartOpen = !cartOpen },
                    onClearCart = handlers.onClearCart,
                    onDismissHint = handlers.onDismissHint,
                    onToggle = handlers.onToggle,
                    onDelete = handlers.onDelete,
                    onEdit = handlers.onEdit,
                    onMove = if (state.lists.size > 1) handlers.onMove else null,
                )
            }
        }
    }
    if (addingInStore) {
        var draft by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addingInStore = false },
            title = { Text(stringResource(R.string.grocery_add_to_list), style = SpoilNotText.DialogTitle) },
            text = {
                FormTextField(
                    value = draft,
                    onValueChange = { draft = it.take(GroceryRules.MAX_NAME_LENGTH) },
                    label = stringResource(R.string.grocery_quick_add),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = {
                        if (draft.isNotBlank()) {
                            handlers.onAdd(draft)
                            addingInStore = false
                        }
                    }),
                    modifier = Modifier.testTag("grocery_instore_quick_add_field"),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = draft.isNotBlank(),
                    onClick = {
                        handlers.onAdd(draft)
                        addingInStore = false
                    },
                ) { Text(stringResource(R.string.grocery_add_to_list), style = SpoilNotText.ButtonMedium) }
            },
            dismissButton = {
                TextButton(onClick = { addingInStore = false }) {
                    Text(stringResource(R.string.action_cancel), style = SpoilNotText.ButtonMedium)
                }
            },
        )
    }
}

/**
 * The list in aisles, then In cart (DESIGN 5.3, 19.5): each aisle a group of rows under its heading, pinned while its
 * rows scroll. Another phone's change waits while the list moves (DESIGN 6.4, review CODE-09), and each row gets only
 * its own facts, so a change redraws only the rows it touches (PERF-04).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroceryList(
    state: GroceriesViewModel.UiState,
    listState: LazyListState,
    aisleHint: Boolean,
    cartOpen: Boolean,
    onToggleCart: () -> Unit,
    onClearCart: () -> Unit,
    onDismissHint: () -> Unit,
    onToggle: (GroceryItem) -> Unit,
    onDelete: (GroceryItem) -> Unit,
    onEdit: (GroceryItem) -> Unit,
    onMove: ((GroceryItem) -> Unit)? = null,
) {
    // Held with the list the rows belong to, so both change in the same frame.
    val (view, viewListId) = rememberHeldWhileScrolling(state.view to state.itemsListId, listState)
    // Rows another phone changed get a short highlight (DESIGN 6.4), told one list at a time: another list's rows
    // aren't new (after v1, 2026-11-18; switching lists highlighted every row of the new one).
    val shown = remember(view) { view.aisles.flatMap { it.second } + view.inCart }
    val remote = rememberRemoteChanges(
        shown,
        scope = viewListId,
        id = { it.id },
        pending = { it.pendingSync },
        content = { it.copy(pendingSync = false) },
    )
    val page = SpoilNotSurfaces.current.page
    val youLabel = stringResource(R.string.activity_you)
    val row = @Composable { item: GroceryItem, index: Int, count: Int, modifier: Modifier ->
        val position = segmentPosition(index, count)
        val checkedByName = if (item.checked && item.checkedBy != null) {
            if (item.checkedBy == state.myUid) youLabel else state.memberNames[item.checkedBy]
        } else {
            null
        }
        GroceryRow(
            item = item,
            backInStock = item.id in state.backInStock,
            addedBy = state.addedBy[item.id],
            checkedBy = checkedByName,
            onToggle = onToggle,
            onDelete = onDelete,
            onEdit = onEdit,
            onMove = onMove,
            inStoreMode = state.inStoreMode,
            modifier = modifier
                .padding(top = if (index > 0) ListGroupGap else 0.dp)
                .remoteHighlight(item.id in remote, segmentShape(position)),
            position = position,
        )
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = listBottomPadding()),
        modifier = Modifier.testTag("grocery_list"),
    ) {
        view.aisles.forEachIndexed { index, (category, items) ->
            // Sentence case, as everywhere else (DESIGN 6.9). TalkBack's headings navigation jumps from aisle to
            // aisle in the shop (review A11Y-09).
            stickyHeader(key = "aisle-$category", contentType = "heading") {
                GroupHeading(
                    stringResource(category.label()),
                    Modifier
                        .fillMaxWidth()
                        .background(page)
                        .padding(top = if (index == 0) 0.dp else AisleGap, bottom = 6.dp),
                )
            }
            // Under the first aisle's heading, once: why the aisles move (after v1, UX-08).
            if (index == 0 && aisleHint) {
                item(key = "aisle-hint", contentType = "hint") {
                    AisleHint(onDismissHint, Modifier.animateItem().padding(bottom = 8.dp))
                }
            }
            itemsIndexed(items, key = { _, item -> item.id }, contentType = { _, _ -> "item" }) { i, item ->
                row(item, i, items.size, Modifier.animateItem())
            }
        }
        if (view.inCart.isNotEmpty()) {
            item(key = "cart-header", contentType = "cart-header") {
                CartHeader(
                    view.inCart.size,
                    cartOpen,
                    onToggle = onToggleCart,
                    onClear = onClearCart,
                    modifier = Modifier.animateItem().padding(top = if (view.aisles.isEmpty()) 0.dp else AisleGap),
                )
            }
            if (cartOpen) {
                itemsIndexed(view.inCart, key = { _, item -> item.id }, contentType = { _, _ -> "item" }) { i, item ->
                    row(item, i, view.inCart.size, Modifier.animateItem())
                }
            }
        }
    }
}

/** The space between two aisles, and above In cart. */
private val AisleGap = 12.dp

/** "Aisles follow the order you shop in…" with Got it, shown once per phone (after v1, UX-08). */
@Composable
private fun AisleHint(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth().testTag("grocery_aisle_hint"),
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                stringResource(R.string.grocery_aisle_hint),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("grocery_aisle_hint_ok")) {
                Text(stringResource(R.string.grocery_aisle_hint_ok))
            }
        }
    }
}

/** "6", "500 g": what is on the list now; an item without an amount counts as 1. */
@Composable
private fun existingAmount(existing: GroceryItem): String = amountText(existing.quantity ?: 1.0, existing.unit)

/**
 * "In cart (1)" with Clear cart (DESIGN 5.3, 19.5): a heading in `onSurfaceVariant`, the cart being done; a tap
 * folds the cart away or shows it.
 */
@Composable
private fun CartHeader(
    count: Int,
    open: Boolean,
    onToggle: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = stringResource(if (open) R.string.state_expanded else R.string.state_collapsed)
    Row(
        modifier.fillMaxWidth().padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggle)
                .semantics {
                    heading()
                    stateDescription = state
                }
                .heightIn(min = 48.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                pluralStringResource(R.plurals.grocery_in_cart, count, count),
                style = SpoilNotText.GroupHeading,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onClear, modifier = Modifier.heightIn(min = 44.dp)) {
            Text(stringResource(R.string.grocery_clear_checked), style = SpoilNotText.ButtonMedium)
        }
    }
}

/**
 * The quick-add field stays at the top (DESIGN 5.3, 19.10): the page's round field with a filled + at its end;
 * typing suggests pantry products and names already used, which the view model works out (review PERF-04).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickAddField(
    text: String,
    onText: (String) -> Unit,
    suggestions: List<String>,
    onAdd: (String) -> Unit,
    focusRequester: FocusRequester = remember { FocusRequester() },
    onFocusChange: (Boolean) -> Unit = {},
) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open && suggestions.isNotEmpty(), onExpandedChange = { open = it }) {
        PillField(
            value = text,
            onValueChange = {
                onText(it.take(GroceryRules.MAX_NAME_LENGTH))
                open = true
            },
            placeholder = stringResource(R.string.grocery_quick_add),
            leadingIcon = Icons.Rounded.Add,
            voice = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onAdd(text) }),
            modifier = Modifier
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { onFocusChange(it.hasFocus) }
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
                .testTag("grocery_quick_add")
                .coachMark(TourTarget.QuickAdd.key),
        ) {
            if (text.isNotBlank()) {
                FilledIconButton(onClick = { onAdd(text) }, shape = CircleShape, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.grocery_add_to_list))
                }
            }
        }
        ExposedDropdownMenu(
            expanded = open && suggestions.isNotEmpty(),
            onDismissRequest = { open = false },
            shape = MenuShape,
        ) {
            suggestions.forEach { name ->
                SpoilNotMenuItem(text = { Text(name) }, onClick = {
                    open = false
                    onAdd(name)
                })
            }
        }
    }
}
