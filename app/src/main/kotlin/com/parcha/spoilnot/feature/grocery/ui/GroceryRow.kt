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
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import com.parcha.spoilnot.feature.pantry.ui.amountDescription
import com.parcha.spoilnot.feature.pantry.ui.amountText
import com.parcha.spoilnot.feature.pantry.ui.formatQuantity
import com.parcha.spoilnot.feature.pantry.ui.label
import com.parcha.spoilnot.feature.tutorial.domain.TourTarget
import kotlinx.coroutines.launch

/** A row to buy is at least 72 dp tall, 88 dp in store mode, and one in the cart 56 dp (DESIGN 20.14, 20.15). */
private val RowHeight = 72.dp
private val CartRowHeight = 56.dp
private val InStoreRowHeight = 88.dp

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
        addedBy?.let { stringResource(R.string.grocery_added_by_description, it) },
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
            minHeight = when {
                item.checked -> CartRowHeight
                inStoreMode -> InStoreRowHeight
                else -> RowHeight
            },
            contentPadding = PaddingValues(start = if (inStoreMode) 12.dp else 8.dp, end = 4.dp),
        ) {
            // What is still to get is larger in the store, to read and hit with a cart in the other hand.
            val large = inStoreMode && !item.checked
            CircularCheckbox(
                checked = item.checked,
                onCheckedChange = null,
                modifier = Modifier.padding(4.dp),
                size = if (large) 32.dp else 22.dp,
            )
            Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                NameLine(item, large)
                SecondLine(item, backInStock, addedBy, checkedBy, onRemove = { onDelete(item) })
            }
            ItemMenu(item, onEdit, onDelete, onMove)
        }
    }
}

/** "× 12" for pieces, "1 kg" for the rest (DESIGN 20.14): on a list one piece is counted too. */
@Composable
private fun groceryAmount(quantity: Double, unit: QuantityUnit?): String =
    if (unit == null || unit == QuantityUnit.Pieces) "× ${formatQuantity(quantity)}" else amountText(quantity, unit)

/** "Eggs × 12" and the pending icon; the amount wraps under a long name instead of being squeezed out (A11Y-04). */
@Composable
private fun NameLine(item: GroceryItem, large: Boolean) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            item.name,
            style = if (large) SpoilNotText.StoreRowTitle else SpoilNotText.RowTitle,
            textDecoration = if (item.checked) TextDecoration.LineThrough else null,
            color = nameColor(item.checked),
        )
        item.quantity?.let {
            Text(
                groceryAmount(it, item.unit),
                style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium,
                textDecoration = if (item.checked) TextDecoration.LineThrough else null,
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
        ItemSource.LowStock -> if (backInStock) null else stringResource(R.string.grocery_source_low_stock)

        ItemSource.Recipe -> stringResource(R.string.grocery_source_recipe)

        ItemSource.MealPlan -> stringResource(R.string.grocery_source_meal_plan)

        ItemSource.Manual -> null
    }
    if (source == null && !backInStock && addedBy == null && checkedBy == null && item.note == null) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // Each source has its own word, so the chips differ without relying on color.
        source?.let { LabelChip(it) }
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
                stringResource(R.string.grocery_got_it, it),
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

@Composable
private fun nameColor(checked: Boolean) =
    if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface

private fun swipeAlignment(direction: SwipeToDismissBoxValue) =
    if (direction == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd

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
        SpoilNotMenu(expanded = open, onDismissRequest = { open = false }) {
            SpoilNotMenuItem(text = { Text(stringResource(R.string.action_edit)) }, onClick = {
                open = false
                onEdit(item)
            })
            if (onMove != null) {
                SpoilNotMenuItem(text = { Text(stringResource(R.string.grocery_move_to_list)) }, onClick = {
                    open = false
                    onMove(item)
                })
            }
            SpoilNotMenuItem(text = { Text(stringResource(R.string.action_delete)) }, onClick = {
                open = false
                onDelete(item)
            })
        }
    }
}
