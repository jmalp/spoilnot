package com.parcha.spoilnot.feature.pantry.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.FormTextField
import com.parcha.spoilnot.core.designsystem.component.LabelChip
import com.parcha.spoilnot.core.designsystem.component.LabelChipKind
import com.parcha.spoilnot.core.designsystem.component.ListGroupGap
import com.parcha.spoilnot.core.designsystem.component.ListSegment
import com.parcha.spoilnot.core.designsystem.component.ListSegmentMinHeightOneLine
import com.parcha.spoilnot.core.designsystem.component.SegmentPosition
import com.parcha.spoilnot.core.designsystem.component.SpoilNotChoiceChip
import com.parcha.spoilnot.core.designsystem.component.SpoilNotMenu
import com.parcha.spoilnot.core.designsystem.component.SpoilNotMenuItem
import com.parcha.spoilnot.core.designsystem.component.StatusTile
import com.parcha.spoilnot.core.designsystem.component.isLargeText
import com.parcha.spoilnot.core.designsystem.component.segmentPosition
import com.parcha.spoilnot.core.designsystem.component.segmentShape
import com.parcha.spoilnot.core.designsystem.theme.STATUS_TINT_ALPHA
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotStatus
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.core.designsystem.theme.StatusTone
import com.parcha.spoilnot.feature.pantry.domain.AutoExpiry
import com.parcha.spoilnot.feature.pantry.domain.DateType
import com.parcha.spoilnot.feature.pantry.domain.DiscardReason
import com.parcha.spoilnot.feature.pantry.domain.ExpiryStatus
import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.NeedsAttention
import com.parcha.spoilnot.feature.pantry.domain.PantryItem
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import com.parcha.spoilnot.feature.pantry.domain.ShelfLife
import com.parcha.spoilnot.feature.pantry.domain.StockBatch
import java.time.LocalDate
import kotlinx.coroutines.launch

/** What can be done to one batch. Every swipe has a menu equivalent (DESIGN 5.2, 6.8). */
data class BatchActions(
    val onMinus: (StockBatch) -> Unit,
    val onPlus: (StockBatch) -> Unit,
    val onUsedUp: (StockBatch) -> Unit,
    val onThrowAway: (StockBatch) -> Unit,
    val onMove: (StockBatch) -> Unit,
    /** Mark opened (after v1, DESIGN 5.2); offered only while the batch is sealed. */
    val onOpened: (StockBatch) -> Unit = {},
    val onUseSome: (StockBatch) -> Unit = {},
    val onUsedUpAndAdd: (StockBatch) -> Unit = {},
    /** Quick snooze (+3 days) for expired or soon-expiring batches. */
    val onStillGood: (StockBatch) -> Unit = {},
)

/**
 * One purchase (beta feedback) as a row of its group (DESIGN 19.5, 19.6): the status tile, the name, the status in
 * words and the location, the amount. Tap to edit; long-press to multi-select; tap the quantity pill for inline -1/+1;
 * swipe right to use up, left to throw away; the menu has the same actions plus one less, one more, Still good and Move.
 */
@Composable
fun PantryItemRow(
    item: PantryItem,
    today: LocalDate,
    actions: BatchActions,
    onOpen: (PantryItem) -> Unit,
    modifier: Modifier = Modifier,
    position: SegmentPosition = SegmentPosition.Only,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: (StockBatch) -> Unit = {},
    onStartSelect: (StockBatch) -> Unit = {},
    qtyExpanded: Boolean = false,
    onToggleQty: (String?) -> Unit = {},
    quietBestBefore: Boolean = false,
) {
    when (item) {
        is PantryItem.Purchase -> PurchaseRow(
            item = item,
            today = today,
            actions = actions,
            onOpen = onOpen,
            modifier = modifier,
            position = position,
            selectionMode = selectionMode,
            selected = selected,
            onToggleSelect = onToggleSelect,
            onStartSelect = onStartSelect,
            qtyExpanded = qtyExpanded,
            onToggleQty = onToggleQty,
            quietBestBefore = quietBestBefore,
        )

        is PantryItem.Out -> OutRow(item, onOpen, modifier, position)
    }
}

@Composable
private fun PurchaseRow(
    item: PantryItem.Purchase,
    today: LocalDate,
    actions: BatchActions,
    onOpen: (PantryItem) -> Unit,
    modifier: Modifier,
    position: SegmentPosition,
    selectionMode: Boolean,
    selected: Boolean,
    onToggleSelect: (StockBatch) -> Unit,
    onStartSelect: (StockBatch) -> Unit,
    qtyExpanded: Boolean,
    onToggleQty: (String?) -> Unit,
    quietBestBefore: Boolean = false,
) {
    val batch = item.batch
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val swipe = rememberSwipeToDismissBoxState()
    LaunchedEffect(batch.id, batch.quantity) { swipe.reset() }
    val amount = rowAmount(batch.quantity, batch.unit)
    val location = batch.location.displayName()
    val status = ExpiryStatus.of(batch.expiryDate, today)
    val isQuiet = quietBestBefore && batch.dateType == DateType.BestBefore && status == ExpiryStatus.Expired
    val displayTone = if (isQuiet) StatusTone.NoDate else status.tone()
    val displayIcon = if (isQuiet) Icons.Rounded.CheckCircle else status.icon()
    val isAutoRestock = item.product?.autoAddToGrocery == true
    val needsAttention = NeedsAttention.includes(status) && !isQuiet
    val opened = if (batch.openedOn != null) stringResource(R.string.row_opened_suffix) else ""
    val description = stringResource(
        R.string.row_description,
        item.name,
        amountDescription(batch.quantity, batch.unit),
        statusText(batch.expiryDate, batch.dateType, today, batch.estimated),
        location,
    ) + opened
    val shape = segmentShape(position)
    // From 1.5× text the amount joins the second line, so the name keeps the row's width (review A11Y-04).
    val large = isLargeText()
    val secondLine = statusLine(
        status = chipText(batch.expiryDate, batch.dateType, today, batch.estimated),
        tone = displayTone,
        rest = listOfNotNull(
            location,
            stringResource(R.string.pantry_opened).takeIf { batch.openedOn != null },
            amount.takeIf { large },
        ),
        selected = selected,
    )

    Box(modifier.fillMaxWidth().testTag("pantry_item_${batch.id}")) {
        SwipeToDismissBox(
            state = swipe,
            enableDismissFromStartToEnd = !selectionMode,
            enableDismissFromEndToStart = !selectionMode,
            backgroundContent = { SwipeBackground(swipe.dismissDirection, shape) },
            onDismiss = { direction ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> actions.onUsedUp(batch)
                    SwipeToDismissBoxValue.EndToStart -> actions.onThrowAway(batch)
                    SwipeToDismissBoxValue.Settled -> Unit
                }
                scope.launch { swipe.reset() }
            },
        ) {
            val usedUpLabel = stringResource(R.string.action_used_up)
            val throwAwayLabel = stringResource(R.string.action_throw_away)
            val moveLabel = stringResource(R.string.action_move)
            val selectLabel = stringResource(R.string.action_select)
            ListSegment(
                position = position,
                selected = selected,
                onClick = {
                    if (selectionMode) {
                        onToggleSelect(batch)
                    } else {
                        onToggleQty(null)
                        onOpen(item)
                    }
                },
                onClickLabel = stringResource(if (selectionMode) R.string.action_select else R.string.action_edit),
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (selectionMode) onToggleSelect(batch) else onStartSelect(batch)
                },
                onLongClickLabel = selectLabel,
                modifier = Modifier.semantics {
                    contentDescription = description
                    if (selectionMode) this.selected = selected
                    customActions = listOf(
                        CustomAccessibilityAction(usedUpLabel) {
                            actions.onUsedUp(batch)
                            true
                        },
                        CustomAccessibilityAction(throwAwayLabel) {
                            actions.onThrowAway(batch)
                            true
                        },
                        CustomAccessibilityAction(moveLabel) {
                            actions.onMove(batch)
                            true
                        },
                        CustomAccessibilityAction(selectLabel) {
                            onStartSelect(batch)
                            true
                        },
                    )
                },
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = 10.dp,
                    bottom = 10.dp,
                    end = if (selectionMode) 16.dp else 0.dp,
                ),
            ) {
                StatusTile(
                    displayTone,
                    if (selected) Icons.Rounded.Check else displayIcon,
                    // On the row's own color, so the status color stays readable on a selected row.
                    Modifier.background(SpoilNotSurfaces.current.row, CircleShape),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    NameLine(
                        name = item.name,
                        low = item.isLow,
                        pending = batch.pendingSync,
                    )
                    SubtitleLine(
                        secondLine = secondLine,
                        autoRestock = isAutoRestock,
                        quiet = isQuiet,
                    )
                }
                // One of something shows its "× 1" here, where a tap changes it, and not in the line of large text.
                val shownAmount = if (large) null else amount ?: "× ${formatQuantity(batch.quantity)}"
                if (selectionMode) {
                    shownAmount?.let { AmountText(it) }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        shownAmount?.let {
                            QuantityPill(
                                batch = batch,
                                amount = it,
                                expanded = qtyExpanded,
                                onToggle = { onToggleQty(if (qtyExpanded) null else batch.id) },
                                onMinus = { actions.onMinus(batch) },
                                onPlus = { actions.onPlus(batch) },
                            )
                        }
                        PurchaseMenu(
                            batch = batch,
                            isStaple = isAutoRestock,
                            needsAttention = needsAttention,
                            actions = actions,
                            onSelect = { onStartSelect(batch) },
                        )
                    }
                }
            }
        }
    }
}

/** The amount ("× 3", "500 g") as plain text with a 48 dp target (DESIGN 20.9), which expands inline into − and +. */
@Composable
private fun QuantityPill(
    batch: StockBatch,
    amount: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    val pillShape = RoundedCornerShape(999.dp)
    if (expanded) {
        Surface(
            shape = pillShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.testTag("qty_stepper_${batch.id}"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onMinus,
                    modifier = Modifier.size(40.dp).testTag("qty_minus_${batch.id}"),
                ) {
                    Icon(
                        Icons.Rounded.Remove,
                        contentDescription = stringResource(R.string.action_minus_one),
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    amount,
                    style = AmountStyle,
                    modifier = Modifier
                        .clickable(onClick = onToggle)
                        .padding(horizontal = 4.dp),
                )
                IconButton(
                    onClick = onPlus,
                    modifier = Modifier.size(40.dp).testTag("qty_plus_${batch.id}"),
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.action_plus_one),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    } else {
        val adjustDesc = stringResource(R.string.pantry_adjust_quantity, batch.productName)
        Box(
            Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clip(pillShape)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics { contentDescription = "$amount, $adjustDesc" }
                .padding(horizontal = 4.dp)
                .testTag("qty_pill_${batch.id}"),
            contentAlignment = Alignment.CenterEnd,
        ) {
            AmountText(amount)
        }
    }
}

@Composable
private fun AmountText(amount: String) =
    Text(amount, style = SpoilNotText.RowSupporting, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** A staple with nothing left (Keep at least set): "Out" in the Expired color, words and tile (DESIGN 19.6). */
@Composable
private fun OutRow(item: PantryItem.Out, onOpen: (PantryItem) -> Unit, modifier: Modifier, position: SegmentPosition) {
    val product = item.product
    val description = stringResource(R.string.row_description_out, product.name)
    val secondLine = statusLine(
        status = stringResource(R.string.badge_out),
        tone = StatusTone.Expired,
        rest = listOf(product.defaultLocation.displayName()),
    )
    ListSegment(
        position = position,
        onClick = { onOpen(item) },
        onClickLabel = stringResource(R.string.action_add_stock),
        modifier = modifier.semantics { contentDescription = description }.testTag("pantry_item_out_${product.id}"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
    ) {
        StatusTile(StatusTone.Expired, Icons.Rounded.RemoveCircleOutline)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            NameLine(product.name, low = false, pending = false)
            Text(secondLine, style = SpoilNotText.RowSupporting, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * "Tomorrow · Fridge · Opened": the status in its color and heavier, then the rest (DESIGN 19.6). At large text it
 * wraps only after a "·", never inside a part ("× 2", "500 g"). On a [selected] row the status keeps the line's own
 * color: the status colors are too close to `secondaryContainer` in most themes (DESIGN 20.3).
 */
@Composable
internal fun statusLine(
    status: String,
    tone: StatusTone,
    rest: List<String>,
    selected: Boolean = false,
): AnnotatedString {
    val color = if (selected) Color.Unspecified else SpoilNotStatus.colors.forTone(tone)
    return buildAnnotatedString {
        // No date isn't a status to notice: it reads like the rest of the line.
        if (tone == StatusTone.NoDate) {
            append(status)
        } else {
            withStyle(SpanStyle(color = color, fontWeight = FontWeight.ExtraBold)) { append(status) }
        }
        rest.forEach {
            append(NO_BREAK_SPACE)
            append("· ")
            append(it.replace(' ', NO_BREAK_SPACE))
        }
    }
}

private const val NO_BREAK_SPACE = ' '

/** The amount between the stepper's − and +. */
private val AmountStyle = SpoilNotText.RowTitle.copy(fontWeight = FontWeight.ExtraBold)

/** Supporting subtitle ("Tomorrow · Fridge") with inline Auto-restock and Quiet chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubtitleLine(secondLine: AnnotatedString, autoRestock: Boolean, quiet: Boolean) {
    if (!autoRestock && !quiet) {
        Text(
            secondLine,
            style = SpoilNotText.RowSupporting,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            secondLine,
            style = SpoilNotText.RowSupporting,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (autoRestock) {
            LabelChip(
                text = stringResource(R.string.pantry_badge_auto_restock),
                icon = Icons.Rounded.Autorenew,
                kind = LabelChipKind.Person,
            )
        }
        if (quiet) {
            LabelChip(text = stringResource(R.string.pantry_badge_quiet))
        }
    }
}

/** The name with its Low badge and the pending icon beside it, or under it from 1.5× text (review A11Y-04). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameLine(name: String, low: Boolean, pending: Boolean) {
    val hasMarks = low || pending
    val marks = @Composable {
        if (low) Badge(stringResource(R.string.badge_low))
        if (pending) {
            Icon(
                Icons.Rounded.CloudOff,
                contentDescription = stringResource(R.string.pending_sync),
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    val nameText = @Composable { modifier: Modifier ->
        Text(name, style = SpoilNotText.RowTitle, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = modifier)
    }
    if (isLargeText() && hasMarks) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            nameText(Modifier)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                marks()
            }
        }
    } else {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            nameText(Modifier)
            if (hasMarks) marks()
        }
    }
}

/**
 * "65 expired items" with Show or Hide (after v1): the expired backlog folded into one row of its group, the first
 * of Use first in the default view (DESIGN 19.12).
 */
@Composable
internal fun ExpiredFoldRow(
    count: Int,
    shown: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    position: SegmentPosition = SegmentPosition.Only,
) {
    val large = isLargeText()
    val toggle = @Composable {
        TextButton(onClick = onToggle, modifier = Modifier.testTag("pantry_expired_toggle")) {
            Text(
                stringResource(if (shown) R.string.pantry_expired_hide else R.string.pantry_expired_show),
                style = SpoilNotText.ButtonMedium,
            )
        }
    }
    ListSegment(
        position = position,
        modifier = modifier.testTag("pantry_expired_header"),
        contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        minHeight = 56.dp,
    ) {
        StatusTile(StatusTone.Expired, Icons.Rounded.DeleteOutline)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(pluralStringResource(R.plurals.pantry_expired_count, count, count), style = SpoilNotText.RowTitle)
            if (large) Box(Modifier.align(Alignment.End)) { toggle() }
        }
        if (!large) toggle()
    }
}

/** Every swipe has a menu equivalent (DESIGN 6.8), plus unit-aware step, Use some, and Move. */
@Composable
private fun PurchaseMenu(
    batch: StockBatch,
    isStaple: Boolean,
    needsAttention: Boolean,
    actions: BatchActions,
    onSelect: () -> Unit,
) {
    var menu by rememberSaveable { mutableStateOf(false) }
    val delta = batch.unit.stepDelta()
    val useLabel = if (batch.unit == QuantityUnit.Pieces) {
        stringResource(R.string.action_use_one)
    } else {
        stringResource(R.string.action_use_amount, amountText(delta, batch.unit))
    }
    val addLabel = if (batch.unit == QuantityUnit.Pieces) {
        stringResource(R.string.action_add_one)
    } else {
        stringResource(R.string.action_add_amount, amountText(delta, batch.unit))
    }
    Box {
        IconButton(onClick = { menu = true }, modifier = Modifier.testTag("menu_${batch.id}")) {
            Icon(
                Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.pantry_more_for, batch.productName),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SpoilNotMenu(expanded = menu, onDismissRequest = { menu = false }) {
            val choose = { action: (StockBatch) -> Unit ->
                menu = false
                action(batch)
            }
            MenuAction(useLabel, Icons.Rounded.Remove) { choose(actions.onMinus) }
            MenuAction(addLabel, Icons.Rounded.Add) { choose(actions.onPlus) }
            MenuAction(stringResource(R.string.action_use_some), Icons.Rounded.DonutLarge) { choose(actions.onUseSome) }
            if (needsAttention) {
                MenuAction(stringResource(R.string.action_still_good), Icons.Rounded.Schedule) {
                    choose(actions.onStillGood)
                }
            }
            if (batch.openedOn == null) {
                MenuAction(stringResource(R.string.action_mark_opened), Icons.Outlined.Kitchen) {
                    choose(actions.onOpened)
                }
            }
            MenuAction(stringResource(R.string.action_used_up), Icons.Rounded.Check) { choose(actions.onUsedUp) }
            if (!isStaple) {
                MenuAction(stringResource(R.string.action_used_up_and_add), Icons.Rounded.AddShoppingCart) {
                    choose(actions.onUsedUpAndAdd)
                }
            }
            MenuAction(
                stringResource(R.string.action_throw_away),
                Icons.Rounded.DeleteOutline,
                MaterialTheme.colorScheme.error,
            ) { choose(actions.onThrowAway) }
            MenuAction(stringResource(R.string.action_move), Icons.AutoMirrored.Rounded.ArrowForward) {
                choose(actions.onMove)
            }
            MenuAction(stringResource(R.string.action_select), Icons.Rounded.Checklist) { choose { onSelect() } }
        }
    }
}

@Composable
private fun MenuAction(label: String, icon: ImageVector, color: Color = Color.Unspecified, onClick: () -> Unit) {
    SpoilNotMenuItem(
        text = { Text(label, color = color) },
        onClick = onClick,
        leadingIcon = {
            Icon(icon, contentDescription = null, tint = color.takeOrElse { LocalContentColor.current })
        },
    )
}

/** The swipe's tint, icon and words, in the row's [shape] (DESIGN 19.6): right is Used up, left is Throw away. */
@Composable
private fun SwipeBackground(direction: SwipeToDismissBoxValue, shape: Shape) {
    val (color, icon, label, alignment) = when (direction) {
        SwipeToDismissBoxValue.StartToEnd ->
            Quad(SpoilNotStatus.colors.fresh, Icons.Rounded.Done, R.string.action_used_up, Alignment.CenterStart)

        SwipeToDismissBoxValue.EndToStart ->
            Quad(
                SpoilNotStatus.colors.expired,
                Icons.Rounded.DeleteOutline,
                R.string.action_throw_away,
                Alignment.CenterEnd,
            )

        SwipeToDismissBoxValue.Settled -> return
    }
    Box(
        Modifier.fillMaxSize().background(color.copy(alpha = STATUS_TINT_ALPHA), shape).padding(horizontal = 20.dp),
        contentAlignment = alignment,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = color)
            Text(
                stringResource(label),
                color = color,
                style = SpoilNotText.ButtonMedium,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

/** Throw away asks for a reason (DESIGN 5.2), with an optional toggle to add the item to the grocery list. */
@Composable
fun ThrowAwayDialog(
    name: String,
    showAddToGrocery: Boolean,
    onConfirm: (DiscardReason, Boolean) -> Unit,
    onDismiss: () -> Unit,
    titleOverride: String? = null,
) {
    var addToGrocery by rememberSaveable { mutableStateOf(false) }
    val rowColor = SpoilNotSurfaces.current.dialogRow
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(titleOverride ?: stringResource(R.string.throw_away_title, name), style = SpoilNotText.DialogTitle)
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(ListGroupGap)) {
                    DiscardReason.entries.forEachIndexed { index, reason ->
                        val shape = segmentShape(
                            segmentPosition(index, DiscardReason.entries.size),
                            outer = SpoilNotCorners.NestedOuter,
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(rowColor)
                                .selectable(selected = false, role = Role.RadioButton, onClick = {
                                    onConfirm(reason, addToGrocery)
                                    onDismiss()
                                })
                                .heightIn(min = ListSegmentMinHeightOneLine)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            RadioButton(selected = false, onClick = null)
                            Text(
                                stringResource(reason.label()),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                if (showAddToGrocery) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(value = addToGrocery, role = Role.Switch, onValueChange = { addToGrocery = it })
                            .testTag("throw_away_add_to_list"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            stringResource(R.string.throw_away_add_to_list),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = addToGrocery, onCheckedChange = null)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), style = SpoilNotText.ButtonMedium)
            }
        },
    )
}

/** Use a custom amount of a batch (e.g. 150 g of a 500 g bag), with quick ¼ and ½ chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UseSomeDialog(batch: StockBatch, onUse: (Double) -> Unit, onDismiss: () -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val parsed = parseQuantity(input)
    val bad = parsed == null || parsed <= 0.0 || parsed > batch.quantity + 1e-6
    fun roundAmt(n: Double) = kotlin.math.round(n * 1000.0) / 1000.0
    val quarter = roundAmt(batch.quantity / 4.0)
    val half = roundAmt(batch.quantity / 2.0)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.use_some_title, batch.productName), style = SpoilNotText.DialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FormTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = stringResource(R.string.use_some_field),
                    helper = stringResource(R.string.move_amount_of, amountText(batch.quantity, batch.unit)),
                    error = if (submitted && bad) stringResource(R.string.error_quantity) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    modifier = Modifier.testTag("field_use_some"),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SpoilNotChoiceChip(
                        text = "¼ (${amountText(quarter, batch.unit)})",
                        selected = parsed == quarter,
                        onClick = { input = formatQuantity(quarter) },
                        modifier = Modifier.testTag("chip_use_quarter"),
                    )
                    SpoilNotChoiceChip(
                        text = "½ (${amountText(half, batch.unit)})",
                        selected = parsed == half,
                        onClick = { input = formatQuantity(half) },
                        modifier = Modifier.testTag("chip_use_half"),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    submitted = true
                    if (!bad) {
                        onUse(parsed)
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("button_use_some_confirm"),
            ) {
                Text(stringResource(R.string.use_some_confirm), style = SpoilNotText.ButtonMedium)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), style = SpoilNotText.ButtonMedium)
            }
        },
    )
}

/**
 * Move all or part of [batch] to another location; freezing or thawing offers to update the expiration date
 * (default +3 months when freezing, +3 days when thawing).
 */
@Composable
fun MoveDialog(
    batch: StockBatch,
    today: LocalDate,
    onMove: (Location, Double, LocalDate?) -> Unit,
    onDismiss: () -> Unit,
    customLocations: List<String> = emptyList(),
    autoFreezeThawExpiry: Boolean = true,
) {
    val options = Location.all(customLocations).filter { it != batch.location }
    var targetWire by rememberSaveable { mutableStateOf(options.first().wire) }
    val target = Location.fromWire(targetWire)
    var amountInput by rememberSaveable { mutableStateOf(formatQuantity(batch.quantity)) }
    var updateExpiry by rememberSaveable { mutableStateOf(autoFreezeThawExpiry) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val autoRes = AutoExpiry.forMove(batch, target, today, enabled = true)
    val suggested: LocalDate? = autoRes.expiryDate?.takeIf { autoRes.adjustment != AutoExpiry.Adjustment.Unchanged }
        ?: ShelfLife.moveSuggestedExpiry(batch.location, target, today)
    val parsedAmount = parseQuantity(amountInput)
    val amountBad = parsedAmount == null || parsedAmount <= 0.0 || parsedAmount > batch.quantity + 1e-6
    val rowColor = SpoilNotSurfaces.current.dialogRow
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.move_title), style = SpoilNotText.DialogTitle) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(ListGroupGap)) {
                    options.forEachIndexed { index, option ->
                        val shape = segmentShape(
                            segmentPosition(index, options.size),
                            outer = SpoilNotCorners.NestedOuter,
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(rowColor)
                                .selectable(selected = option == target, role = Role.RadioButton, onClick = {
                                    targetWire = option.wire
                                })
                                .heightIn(min = ListSegmentMinHeightOneLine)
                                .padding(horizontal = 16.dp)
                                .testTag("move_to_${option.name}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            RadioButton(selected = option == target, onClick = null)
                            Text(
                                option.displayName(),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                FormTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = stringResource(R.string.move_amount_field),
                    helper = stringResource(R.string.move_amount_of, amountText(batch.quantity, batch.unit)),
                    error = if (submitted && amountBad) stringResource(R.string.error_quantity) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    modifier = Modifier.testTag("move_amount"),
                )
                if (suggested != null) {
                    val hint = when {
                        updateExpiry && target == Location.Freezer ->
                            stringResource(R.string.move_freeze_hint, formatDate(suggested, today))

                        updateExpiry ->
                            stringResource(R.string.move_thaw_hint, formatDate(suggested, today))

                        batch.expiryDate != null ->
                            stringResource(R.string.move_keeps_expiry, formatDate(batch.expiryDate, today))

                        else -> stringResource(R.string.move_keeps_no_expiry)
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(value = updateExpiry, role = Role.Switch, onValueChange = { updateExpiry = it })
                            .testTag("move_update_expiry"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                stringResource(R.string.move_update_expiry),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                hint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = updateExpiry, onCheckedChange = null)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    submitted = true
                    if (!amountBad) {
                        val expiry = if (suggested != null && updateExpiry) suggested else batch.expiryDate
                        onMove(target, parsedAmount, expiry)
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("button_move_confirm"),
            ) {
                Text(stringResource(R.string.action_move), style = SpoilNotText.ButtonMedium)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), style = SpoilNotText.ButtonMedium)
            }
        },
    )
}
