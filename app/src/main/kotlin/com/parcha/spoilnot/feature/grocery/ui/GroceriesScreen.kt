package com.parcha.spoilnot.feature.grocery.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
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
import com.parcha.spoilnot.core.designsystem.component.OfflineBanner
import com.parcha.spoilnot.core.designsystem.component.PillField
import com.parcha.spoilnot.core.designsystem.component.SegmentPosition
import com.parcha.spoilnot.core.designsystem.component.SpoilNotFab
import com.parcha.spoilnot.core.designsystem.component.SpoilNotFilterChip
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
import com.parcha.spoilnot.core.navigation.BottomCardConfig
import com.parcha.spoilnot.core.navigation.TopLevelDestination
import com.parcha.spoilnot.core.navigation.rememberUsingBottomCard
import com.parcha.spoilnot.core.ui.MessageEffect
import com.parcha.spoilnot.core.ui.rememberHeldWhileScrolling
import com.parcha.spoilnot.core.ui.rememberRemoteChanges
import com.parcha.spoilnot.core.ui.remoteHighlight
import com.parcha.spoilnot.feature.grocery.domain.GroceryItem
import com.parcha.spoilnot.feature.grocery.domain.GroceryList
import com.parcha.spoilnot.feature.grocery.domain.GroceryRules
import com.parcha.spoilnot.feature.grocery.domain.GroceryView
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
 * The Groceries tab (DESIGN 5.3, 19.7): what is left to buy above the list's name, which switches lists, the
 * quick-add field, and the list in aisles, then In cart.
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
) {
    var cartOpen by rememberSaveable { mutableStateOf(true) }
    var addingInStore by rememberSaveable { mutableStateOf(false) }
    val checkedCount = state.view.inCart.size
    val totalCount = state.items.size
    val expanded = LocalIsExpanded.current
    val quickAddFocus = remember { FocusRequester() }
    var quickAddFocused by remember { mutableStateOf(false) }
    val inStoreDock: (@Composable () -> Unit)? = if (state.inStoreMode) {
        {
            InStoreFloatingDock(
                checkedCount = checkedCount,
                onCheckout = handlers.onShop,
                onLeave = handlers.onLeaveStore,
                onQuickAdd = { addingInStore = true },
            )
        }
    } else {
        null
    }
    val quickAddPlaceholder = state.list?.let {
        stringResource(R.string.grocery_quick_add_store, it.name)
    } ?: stringResource(R.string.grocery_quick_add)
    val usingBottomCard = rememberUsingBottomCard(
        tab = TopLevelDestination.Groceries,
        config = BottomCardConfig(
            query = text,
            onQueryChange = { handlers.onText(it.take(GroceryRules.MAX_NAME_LENGTH)) },
            placeholder = quickAddPlaceholder,
            clearLabel = stringResource(R.string.action_cancel),
            actionLabel = stringResource(R.string.grocery_add_to_list),
            onActionClick = { if (text.isNotBlank()) handlers.onAdd(text) },
            onSubmit = { if (text.isNotBlank()) handlers.onAdd(text) },
            isQuickAdd = true,
            actionEnabled = text.isNotBlank(),
            fieldTestTag = "grocery_quick_add",
            fieldCoachMark = TourTarget.QuickAdd.key,
            focusRequester = quickAddFocus,
            onFocusChange = { quickAddFocused = it },
            suggestions = suggestions,
            onSuggestionClick = handlers.onAdd,
            hidden = state.inStoreMode,
            replaceDock = inStoreDock,
        ),
    )
    val showCompactUnpackBar = !expanded && !state.inStoreMode && checkedCount > 0
    val eyebrow = when {
        state.loading -> null

        !expanded && state.list != null -> stringResource(
            R.string.grocery_eyebrow_left_store,
            state.toBuy,
            state.list.name,
        )

        else -> pluralStringResource(R.plurals.grocery_eyebrow_to_buy, state.toBuy, state.toBuy)
    }
    TabScaffold(
        title = state.list?.name ?: stringResource(R.string.tab_groceries),
        // What is left to buy + store name on mobile (DESIGN 19.7).
        eyebrow = eyebrow,
        eyebrowIcon = if (!state.loading && !expanded && state.list != null) Icons.Rounded.LocationOn else null,
        onOpenSettings = onOpenSettings,
        modifier = modifier
            .hardwareShortcuts(searchFocus = quickAddFocus, typingInField = { quickAddFocused })
            .testTag("screen_groceries"),
        // The list's name is the switcher (after v1; a bare list icon did not say which list this is).
        titleContent = {
            ListMenu(
                state = state,
                onSelect = handlers.onSelectList,
                onDialog = handlers.onListDialog,
                onResetAisles = handlers.onResetAisles,
                onStoreLocation = handlers.onOpenStoreLocation,
            )
        },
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
                            )
                            .then(
                                if (armed) {
                                    Modifier
                                } else {
                                    Modifier.border(1.dp, colors.outlineVariant.copy(alpha = 0.85f), CircleShape)
                                },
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
                    border = if (state.inStoreMode) {
                        null
                    } else {
                        BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.85f))
                    },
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
            if (showViewInPantry && onViewInPantry != null) {
                SnackbarHost(snackbar) { data ->
                    Snackbar(
                        modifier = Modifier.padding(12.dp),
                        action = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = onViewInPantry,
                                    modifier = Modifier.testTag("snackbar_view_in_pantry"),
                                ) {
                                    Text(
                                        stringResource(R.string.grocery_view_in_pantry),
                                        color = MaterialTheme.colorScheme.inversePrimary,
                                    )
                                }
                                data.visuals.actionLabel?.let { actionLabel ->
                                    TextButton(onClick = { data.performAction() }) {
                                        Text(actionLabel, color = MaterialTheme.colorScheme.inversePrimary)
                                    }
                                }
                            }
                        },
                    ) {
                        Text(data.visuals.message)
                    }
                }
            } else {
                SpoilNotSnackbarHost(snackbar)
            }
        },
        floatingActionButton = {
            if (checkedCount > 0 && !showCompactUnpackBar && !(state.inStoreMode && usingBottomCard)) {
                SpoilNotFab(
                    text = pluralStringResource(R.plurals.grocery_add_to_pantry, checkedCount, checkedCount),
                    icon = Icons.Rounded.Inventory2,
                    onClick = handlers.onShop,
                    modifier = Modifier.testTag("fab_add_to_pantry"),
                )
            }
        },
        bottomBar = {
            if (showCompactUnpackBar) {
                val colors = MaterialTheme.colorScheme
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Surface(
                        onClick = handlers.onShop,
                        shape = CircleShape,
                        color = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer,
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("fab_add_to_pantry"),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        ) {
                            Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                stringResource(R.string.grocery_unpack_smart, checkedCount),
                                style = SpoilNotText.ButtonMedium.copy(fontWeight = FontWeight.ExtraBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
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
                            icon = if (list.storeLocation?.autoInStore == true) Icons.Rounded.LocationOn else null,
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
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.85f)),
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
            if (!usingBottomCard && !state.inStoreMode) {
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
                    label = quickAddPlaceholder,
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

/** A row with a checkbox is at least 64 dp tall (DESIGN 19.5); 76 dp in In-Store Mode. */
private val CheckboxRowHeight = 64.dp
private val InStoreRowHeight = 76.dp

/** Floating pill checkout toolbar + detached square + button during mobile In-Store Mode (Tactile Expressive). */
@Composable
private fun InStoreFloatingDock(
    checkedCount: Int,
    onCheckout: () -> Unit,
    onLeave: () -> Unit,
    onQuickAdd: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.testTag("grocery_instore_dock"),
    ) {
        Surface(
            shape = CircleShape,
            color = SpoilNotSurfaces.current.row,
            contentColor = colors.onSurface,
            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.85f)),
            shadowElevation = 8.dp,
        ) {
            Row(
                Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    onClick = onCheckout,
                    enabled = checkedCount > 0,
                    shape = CircleShape,
                    color = if (checkedCount > 0) colors.primary else colors.surfaceContainerHigh,
                    contentColor = if (checkedCount > 0) colors.onPrimary else colors.onSurfaceVariant,
                    modifier = Modifier.testTag("fab_add_to_pantry"),
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            stringResource(R.string.grocery_in_store_checkout, checkedCount),
                            style = SpoilNotText.ButtonMedium,
                            maxLines = 1,
                        )
                    }
                }
                TextButton(
                    onClick = onLeave,
                    shape = CircleShape,
                    modifier = Modifier.testTag("grocery_in_store_leave"),
                ) {
                    Text(stringResource(R.string.grocery_in_store_leave), style = SpoilNotText.ButtonMedium)
                }
            }
        }
        if (onQuickAdd != null) {
            Surface(
                onClick = onQuickAdd,
                shape = RoundedCornerShape(16.dp),
                color = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
                shadowElevation = 6.dp,
                modifier = Modifier.size(52.dp).testTag("grocery_instore_quick_add"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.grocery_add_to_list),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun InStoreModeHeader(
    storeName: String,
    autoTriggered: Boolean,
    checkedCount: Int,
    totalCount: Int,
    onLeave: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(SpoilNotCorners.Card),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("grocery_in_store_banner"),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    if (autoTriggered) Icons.Rounded.LocationOn else Icons.Rounded.Storefront,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = if (autoTriggered) {
                        stringResource(R.string.grocery_in_store_arrived, storeName)
                    } else {
                        stringResource(R.string.grocery_in_store_on)
                    },
                    style = SpoilNotText.RowTitle,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(onClick = onLeave, modifier = Modifier.testTag("grocery_in_store_leave")) {
                    Text(
                        stringResource(R.string.grocery_in_store_leave),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = SpoilNotText.ButtonMedium,
                    )
                }
            }
            if (totalCount > 0) {
                WavyProgressBar(
                    progress = checkedCount.toFloat() / totalCount.coerceAtLeast(1).toFloat(),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f),
                )
                Text(
                    stringResource(R.string.grocery_in_store_progress, checkedCount, totalCount),
                    style = SpoilNotText.RowSupporting,
                )
            }
        }
    }
}

@Composable
internal fun ExitStoreUnpackBanner(storeName: String, checkedCount: Int, onUnpack: () -> Unit, onDismiss: () -> Unit) {
    AccentCard(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("grocery_exit_unpack_banner"),
    ) {
        LeafBadge(size = 40.dp) {
            Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                pluralStringResource(R.plurals.grocery_in_store_exit_prompt, checkedCount, storeName, checkedCount),
                style = SpoilNotText.RowTitle,
            )
            // In the card's own text color: the theme's primary only has to stand out on the page, and with the
            // wallpaper's colors in the dark it is as light as this card (review UI-02).
            val onCard = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onUnpack,
                    colors = onCard,
                    modifier = Modifier.testTag("grocery_exit_unpack_action"),
                ) {
                    Text(stringResource(R.string.grocery_in_store_unpack), style = SpoilNotText.ButtonMedium)
                }
                TextButton(onClick = onDismiss, colors = onCard) {
                    Text(stringResource(R.string.action_cancel), style = SpoilNotText.ButtonMedium)
                }
            }
        }
    }
}

/**
 * A tap checks the item off; it moves to the In cart section (DESIGN 5.3). After v1 (UX-10) a swipe right checks it
 * off too (or puts it back from the cart) and a swipe left deletes it with Undo, each shown under the row as it moves;
 * the tap and the ⋮ menu do the same (DESIGN 6.8). A row of its aisle's group (19.5), on a darker surface in the cart.
 * It takes only its own facts, [backInStock] and [addedBy], so it is drawn again only when they change (PERF-04).
 */
@Composable
internal fun GroceryRow(
    item: GroceryItem,
    backInStock: Boolean,
    addedBy: String?,
    onToggle: (GroceryItem) -> Unit,
    onDelete: (GroceryItem) -> Unit,
    onEdit: (GroceryItem) -> Unit,
    modifier: Modifier = Modifier,
    position: SegmentPosition = SegmentPosition.Only,
    checkedBy: String? = null,
    onMove: ((GroceryItem) -> Unit)? = null,
    inStoreMode: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val swipe = rememberSwipeToDismissBoxState()
    LaunchedEffect(item.id, item.checked) { swipe.reset() }
    val toggle = {
        // Light haptic on check-off (DESIGN 6.4).
        haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
        onToggle(item)
    }
    // One sentence for TalkBack, as Pantry's rows (review A11Y-07): "Bananas, 6 pieces, added automatically, added by
    // Sam, ripe ones". The checkbox state is read with it; Remove and ⋮ stay their own stops.
    val description = listOfNotNull(
        item.name,
        item.quantity?.let { amountDescription(it, item.unit) },
        when (item.source) {
            ItemSource.LowStock -> if (backInStock) null else stringResource(R.string.grocery_source_low_stock)
            ItemSource.Recipe -> stringResource(R.string.grocery_source_recipe_description)
            ItemSource.MealPlan -> stringResource(R.string.grocery_source_meal_plan_description)
            ItemSource.Manual -> null
        },
        if (backInStock) stringResource(R.string.grocery_back_in_stock) else null,
        addedBy?.let { stringResource(R.string.grocery_added_by, it) },
        checkedBy?.let { stringResource(R.string.grocery_checked_by, it) },
        item.note,
    ).joinToString(", ")
    val shape = segmentShape(position)
    SwipeToDismissBox(
        state = swipe,
        modifier = modifier.testTag("grocery_item_${item.id}"),
        backgroundContent = { GrocerySwipeBackground(swipe.dismissDirection, item.checked, shape) },
        onDismiss = { direction ->
            when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> toggle()

                SwipeToDismissBoxValue.EndToStart -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDelete(item)
                }

                SwipeToDismissBoxValue.Settled -> Unit
            }
            scope.launch { swipe.reset() }
        },
    ) {
        ListSegment(
            position = position,
            modifier = Modifier
                .clip(shape)
                .toggleable(value = item.checked, role = Role.Checkbox, onValueChange = { toggle() })
                .semantics { contentDescription = description },
            // The cart is the shop's done pile: a step darker, its names struck through (DESIGN 19.5).
            color = if (item.checked) MaterialTheme.colorScheme.surfaceContainerHigh else SpoilNotSurfaces.current.row,
            minHeight = if (inStoreMode) InStoreRowHeight else CheckboxRowHeight,
            contentPadding = PaddingValues(
                start = if (inStoreMode) 12.dp else 8.dp,
                end = 4.dp,
                top = if (inStoreMode) 4.dp else 0.dp,
                bottom = if (inStoreMode) 4.dp else 0.dp,
            ),
        ) {
            CircularCheckbox(checked = item.checked, onCheckedChange = null, modifier = Modifier.padding(4.dp))
            Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                NameLine(item)
                SecondLine(item, backInStock, addedBy, checkedBy, onRemove = { onDelete(item) })
            }
            ItemMenu(item, onEdit, onDelete, onMove)
        }
    }
}

/** "Eggs × 12" and the pending icon; the amount wraps under a long name instead of being squeezed out (A11Y-04). */
@Composable
private fun NameLine(item: GroceryItem) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            item.name,
            style = SpoilNotText.RowTitle,
            textDecoration = if (item.checked) TextDecoration.LineThrough else null,
            color = nameColor(item.checked),
        )
        item.quantity?.let {
            Text(
                "× ${amountText(it, item.unit)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (item.pendingSync) {
            Icon(
                Icons.Rounded.CloudOff,
                stringResource(R.string.pending_sync),
                Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Where the item came from as a label chip, Back in stock, who added it and its note (DESIGN 19.10). */
@Composable
private fun SecondLine(
    item: GroceryItem,
    backInStock: Boolean,
    addedBy: String?,
    checkedBy: String? = null,
    onRemove: () -> Unit,
) {
    val source = when (item.source) {
        // What the app did by itself says so (after v1, UX-08; it said "Low stock", which read as a status). Back
        // in stock replaces it: one line, "Back in stock · Remove".
        ItemSource.LowStock -> if (backInStock) {
            null
        } else {
            stringResource(R.string.grocery_source_low_stock) to Icons.AutoMirrored.Rounded.TrendingDown
        }

        ItemSource.Recipe -> stringResource(R.string.grocery_source_recipe) to Icons.Rounded.RestaurantMenu

        // The recipe icon with its own word (DESIGN 5.9): it comes from planned recipes.
        ItemSource.MealPlan -> stringResource(R.string.grocery_source_meal_plan) to Icons.Rounded.RestaurantMenu

        ItemSource.Manual -> null
    }
    if (source == null && !backInStock && addedBy == null && checkedBy == null && item.note == null) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // Each source has its own icon and word, so the chips differ without relying on color.
        source?.let { (text, icon) -> LabelChip(text, icon = icon) }
        if (backInStock) BackInStockLine(item.name, onRemove)
        addedBy?.let {
            Text(
                stringResource(R.string.grocery_added_by, it),
                style = SpoilNotText.RowSupporting,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        checkedBy?.let {
            Text(
                stringResource(R.string.grocery_checked_by, it),
                style = SpoilNotText.RowSupporting,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item.note?.let {
            Text(it, style = SpoilNotText.RowSupporting, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "Back in stock · Remove" (after v1, UX-08): one line instead of a Low stock badge beside a Back in stock one. */
@Composable
private fun BackInStockLine(name: String, onRemove: () -> Unit) {
    // Wraps as whole words at large text sizes instead of breaking Remove mid-word.
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // Good news in the person chip's colors, with its own icon.
        LabelChip(
            stringResource(R.string.grocery_back_in_stock),
            icon = Icons.Rounded.CheckCircle,
            kind = LabelChipKind.Person,
        )
        Text("·", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val description = stringResource(R.string.grocery_back_in_stock_remove, name)
        Text(
            stringResource(R.string.grocery_remove),
            style = SpoilNotText.ButtonMedium,
            color = MaterialTheme.colorScheme.primary,
            softWrap = false,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button) { onRemove() }
                .semantics { contentDescription = description }
                .heightIn(min = 48.dp)
                .wrapContentHeight()
                .padding(horizontal = 8.dp),
        )
    }
}

/**
 * What a swipe does, under the row as it moves (after v1, UX-10): right checks off (or puts back), left deletes, in
 * the row's [shape]. Icon and word, never color alone (DESIGN 6.1).
 */
@Composable
private fun GrocerySwipeBackground(direction: SwipeToDismissBoxValue, checked: Boolean, shape: Shape) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (direction) {
        SwipeToDismissBoxValue.StartToEnd -> colors.primaryContainer to colors.onPrimaryContainer
        SwipeToDismissBoxValue.EndToStart -> colors.errorContainer to colors.onErrorContainer
        SwipeToDismissBoxValue.Settled -> return
    }
    val (icon, label) = when {
        direction == SwipeToDismissBoxValue.EndToStart -> Icons.Rounded.DeleteOutline to R.string.action_delete
        checked -> Icons.AutoMirrored.Rounded.Undo to R.string.grocery_swipe_uncheck
        else -> Icons.Rounded.Check to R.string.grocery_swipe_check
    }
    Box(
        Modifier.fillMaxSize().background(container, shape).padding(horizontal = 20.dp),
        contentAlignment = swipeAlignment(direction),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = content)
            Text(
                stringResource(label),
                color = content,
                style = SpoilNotText.ButtonMedium,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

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

@Composable
private fun nameColor(checked: Boolean) =
    if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface

private fun swipeAlignment(direction: SwipeToDismissBoxValue) =
    if (direction == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd

/** "6", "500 g": what is on the list now; an item without an amount counts as 1. */
@Composable
private fun existingAmount(existing: GroceryItem): String = amountText(existing.quantity ?: 1.0, existing.unit)

@Composable
private fun ItemMenu(
    item: GroceryItem,
    onEdit: (GroceryItem) -> Unit,
    onDelete: (GroceryItem) -> Unit,
    onMove: ((GroceryItem) -> Unit)? = null,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.grocery_item_options, item.name),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.action_edit)) }, onClick = {
                open = false
                onEdit(item)
            })
            if (onMove != null) {
                DropdownMenuItem(text = { Text(stringResource(R.string.grocery_move_to_list)) }, onClick = {
                    open = false
                    onMove(item)
                })
            }
            DropdownMenuItem(text = { Text(stringResource(R.string.action_delete)) }, onClick = {
                open = false
                onDelete(item)
            })
        }
    }
}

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
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onAdd(text) }),
            modifier = Modifier
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { onFocusChange(it.hasFocus) }
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
                .testTag("grocery_quick_add")
                .coachMark(TourTarget.QuickAdd.key),
        ) {
            FilledIconButton(
                onClick = { onAdd(text) },
                enabled = text.isNotBlank(),
                shape = CircleShape,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.grocery_add_to_list))
            }
        }
        ExposedDropdownMenu(expanded = open && suggestions.isNotEmpty(), onDismissRequest = { open = false }) {
            suggestions.forEach { name ->
                DropdownMenuItem(text = { Text(name) }, onClick = {
                    open = false
                    onAdd(name)
                })
            }
        }
    }
}

internal enum class ListDialog { Create, Rename, Delete }

/** The switcher's arrow, Material's icon size. */
private val ArrowSize = 24.dp

/** List switcher and list management (DESIGN 5.3: users can add, rename and delete lists). */
@Composable
private fun ListMenu(
    state: GroceriesViewModel.UiState,
    onSelect: (GroceryList) -> Unit,
    onDialog: (ListDialog) -> Unit,
    onResetAisles: () -> Unit = {},
    onStoreLocation: () -> Unit = {},
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val name = state.list?.name ?: stringResource(R.string.tab_groceries)
    val description = stringResource(R.string.grocery_list_switcher, name)
    // The switcher keeps its 48 dp touch target but takes only the title's line in the header, as every other tab's
    // title does, so the title and the profile button sit where they do on the other tabs (owner, 2026-11-21: the
    // taller row put the title 4 dp and the profile button 8 dp lower). The overflow is split above and below. The
    // title's own height comes from its text layout, which runs while the row is measured: large text scales
    // non-linearly, so the style's line height doesn't say how tall the line is.
    val titleHeight = remember { IntArray(1) }
    Box(
        Modifier.layout { measurable, constraints ->
            val row = measurable.measure(constraints.copy(minHeight = 0))
            val height = minOf(row.height, maxOf(titleHeight[0], ArrowSize.roundToPx()))
            layout(row.width, height) { row.place(0, -(row.height - height) / 2) }
        },
    ) {
        Row(
            Modifier
                .clip(MaterialTheme.shapes.small)
                .clickable(onClickLabel = stringResource(R.string.grocery_lists)) { open = true }
                .heightIn(min = 48.dp)
                .padding(end = 4.dp)
                .semantics(mergeDescendants = true) { contentDescription = description }
                .testTag("grocery_list_switcher"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                name,
                // The header's title (DESIGN 19.7): the list's name is the screen's title.
                style = SpoilNotText.ScreenTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { titleHeight[0] = it.size.height },
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(ArrowSize))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            state.lists.forEach { list ->
                val label = if (list.id == state.list?.id && !state.loading) {
                    "${list.name} (${state.toBuy})"
                } else {
                    list.name
                }
                DropdownMenuItem(
                    text = { Text(label) },
                    leadingIcon = {
                        if (list.id == state.list?.id) Icon(Icons.Rounded.Check, null) else Box(Modifier.size(24.dp))
                    },
                    onClick = {
                        open = false
                        onSelect(list)
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(text = { Text(stringResource(R.string.grocery_new_list)) }, onClick = {
                open = false
                onDialog(ListDialog.Create)
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.grocery_rename_list)) }, onClick = {
                open = false
                onDialog(ListDialog.Rename)
            })
            DropdownMenuItem(
                text = { Text(stringResource(R.string.grocery_store_location)) },
                leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                onClick = {
                    open = false
                    onStoreLocation()
                },
            )
            if (state.list?.aisleOrder.orEmpty().isNotEmpty()) {
                DropdownMenuItem(text = { Text(stringResource(R.string.grocery_reset_aisles)) }, onClick = {
                    open = false
                    onResetAisles()
                })
            }
            if (state.list?.isDefault == false) {
                DropdownMenuItem(text = { Text(stringResource(R.string.grocery_delete_list)) }, onClick = {
                    open = false
                    onDialog(ListDialog.Delete)
                })
            }
        }
    }
}

@Composable
private fun ListDialogs(
    dialog: ListDialog,
    currentName: String,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
) {
    if (dialog == ListDialog.Delete) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text(stringResource(R.string.grocery_delete_list_title, currentName), style = SpoilNotText.DialogTitle)
            },
            text = { Text(stringResource(R.string.grocery_delete_list_body)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    onDismiss()
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        )
        return
    }
    var name by rememberSaveable { mutableStateOf(if (dialog == ListDialog.Rename) currentName else "") }
    val valid = name.isNotBlank() && name.trim().length <= GroceryRules.MAX_LIST_NAME_LENGTH
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (dialog ==
                        ListDialog.Create
                    ) {
                        R.string.grocery_new_list
                    } else {
                        R.string.grocery_rename_list
                    },
                ),
                style = SpoilNotText.DialogTitle,
            )
        },
        text = {
            FormTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.grocery_list_name),
            )
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                if (dialog == ListDialog.Create) onCreate(name) else onRename(name)
                onDismiss()
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
