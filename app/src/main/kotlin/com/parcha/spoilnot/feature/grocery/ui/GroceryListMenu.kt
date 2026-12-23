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
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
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
import androidx.compose.ui.semantics.selected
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

internal enum class ListDialog { Create, Rename, Delete }

/** The switcher's arrow, Material's icon size. */
private val ArrowSize = 24.dp

/**
 * The list picker (DESIGN 5.3, 20.14): every list with what is left to buy on it, then what can be done with the open
 * one.
 */
@Composable
internal fun ListMenu(
    state: GroceriesViewModel.UiState,
    asTitle: Boolean,
    onSelect: (GroceryList) -> Unit,
    onDialog: (ListDialog) -> Unit,
    onResetAisles: () -> Unit = {},
    onCheckUnpack: (() -> Unit)? = null,
    onAddMany: () -> Unit = {},
    onStoreLocation: () -> Unit = {},
    onOpenChange: (Boolean) -> Unit = {},
) {
    var open by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(open) { onOpenChange(open) }
    val name = state.list?.name ?: stringResource(R.string.tab_groceries)
    val description = stringResource(R.string.grocery_list_switcher, name)
    // As a wide window's title, the switcher keeps its 48 dp touch target but takes only the title's line in the header, as every other tab's
    // title does, so the title and the profile button sit where they do on the other tabs (owner, 2026-11-21: the
    // taller row put the title 4 dp and the profile button 8 dp lower). The overflow is split above and below. The
    // title's own height comes from its text layout, which runs while the row is measured: large text scales
    // non-linearly, so the style's line height doesn't say how tall the line is.
    val titleHeight = remember { IntArray(1) }
    Box(
        if (asTitle) {
            Modifier.layout { measurable, constraints ->
                val row = measurable.measure(constraints.copy(minHeight = 0))
                val height = minOf(row.height, maxOf(titleHeight[0], ArrowSize.roundToPx()))
                layout(row.width, height) { row.place(0, -(row.height - height) / 2) }
            }
        } else {
            Modifier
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
                style = if (asTitle) SpoilNotText.ScreenTitle else SpoilNotText.RowTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { titleHeight[0] = it.size.height },
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(ArrowSize))
        }
        SpoilNotMenu(expanded = open, onDismissRequest = { open = false }) {
            fun pick(action: () -> Unit) {
                open = false
                action()
            }
            state.lists.forEach { list ->
                val current = list.id == state.list?.id
                val count = if (current) state.toBuy.takeIf { !state.loading } else state.otherCounts[list.id]
                SpoilNotMenuItem(
                    text = {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(count?.let { stringResource(R.string.grocery_list_count, list.name, it) } ?: list.name)
                            state.shoppers.firstOrNull { it.listId == list.id && it.others.isNotEmpty() }
                                ?.let { LabelChip(shoppersTag(it.others)) }
                        }
                    },
                    // The check mark says which list is open, so it is read too.
                    modifier = Modifier.semantics { selected = current },
                    leadingIcon = { Icon(if (current) Icons.Rounded.Check else Icons.Outlined.ShoppingCart, null) },
                    onClick = { pick { onSelect(list) } },
                )
            }
            SpoilNotMenuItem(
                text = { Text(stringResource(R.string.grocery_new_list)) },
                leadingIcon = { Icon(Icons.Rounded.Add, null) },
                onClick = { pick { onDialog(ListDialog.Create) } },
            )
            SpoilNotMenuItem(
                text = { Text(stringResource(R.string.grocery_rename_list)) },
                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                onClick = { pick { onDialog(ListDialog.Rename) } },
            )
            SpoilNotMenuItem(
                text = { Text(stringResource(R.string.grocery_store_location)) },
                leadingIcon = { Icon(Icons.Rounded.LocationOn, null) },
                onClick = { pick(onStoreLocation) },
                modifier = Modifier.testTag("grocery_store_location"),
            )
            if (state.list?.aisleOrder.orEmpty().isNotEmpty()) {
                SpoilNotMenuItem(
                    text = { Text(stringResource(R.string.grocery_reset_aisles)) },
                    leadingIcon = { Icon(Icons.Rounded.SwapVert, null) },
                    onClick = { pick(onResetAisles) },
                )
            }
            SpoilNotMenuItem(
                text = { Text(stringResource(R.string.add_many_title)) },
                leadingIcon = { Icon(Icons.Rounded.Mic, null) },
                onClick = { pick(onAddMany) },
                modifier = Modifier.testTag("menu_add_many"),
            )
            if (onCheckUnpack != null) {
                SpoilNotMenuItem(
                    text = { Text(stringResource(R.string.grocery_check_unpack)) },
                    leadingIcon = { Icon(Icons.Outlined.Kitchen, null) },
                    onClick = { pick(onCheckUnpack) },
                    modifier = Modifier.testTag("menu_check_unpack"),
                )
            }
            if (state.list?.isDefault == false) {
                val error = MaterialTheme.colorScheme.error
                SpoilNotMenuItem(
                    text = { Text(stringResource(R.string.grocery_delete_list), color = error) },
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = error) },
                    onClick = { pick { onDialog(ListDialog.Delete) } },
                )
            }
        }
    }
}

@Composable
internal fun ListDialogs(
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
