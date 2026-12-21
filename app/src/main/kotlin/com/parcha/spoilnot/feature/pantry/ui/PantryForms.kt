package com.parcha.spoilnot.feature.pantry.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.ConnectedButtonGroup
import com.parcha.spoilnot.core.designsystem.component.FieldBorderWidth
import com.parcha.spoilnot.core.designsystem.component.FieldBox
import com.parcha.spoilnot.core.designsystem.component.FieldLabel
import com.parcha.spoilnot.core.designsystem.component.FieldMessage
import com.parcha.spoilnot.core.designsystem.component.FieldMinHeight
import com.parcha.spoilnot.core.designsystem.component.FormTextField
import com.parcha.spoilnot.core.designsystem.component.ListGroupGap
import com.parcha.spoilnot.core.designsystem.component.PrimaryButton
import com.parcha.spoilnot.core.designsystem.component.SpoilNotFilterChip
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSheet
import com.parcha.spoilnot.core.designsystem.component.SpoilNotTextField
import com.parcha.spoilnot.core.designsystem.component.StepButton
import com.parcha.spoilnot.core.designsystem.component.errorSemantics
import com.parcha.spoilnot.core.designsystem.component.fieldLabelColor
import com.parcha.spoilnot.core.designsystem.component.isLargeText
import com.parcha.spoilnot.core.designsystem.component.rememberFormSheet
import com.parcha.spoilnot.core.designsystem.component.rememberSyncedTextFieldState
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.feature.grocery.domain.AisleGuess
import com.parcha.spoilnot.feature.grocery.domain.GroceryList
import com.parcha.spoilnot.feature.pantry.domain.Amounts
import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.DateType
import com.parcha.spoilnot.feature.pantry.domain.ItemEdit
import com.parcha.spoilnot.feature.pantry.domain.ItemEditBase
import com.parcha.spoilnot.feature.pantry.domain.ItemEditWatch
import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.NameKey
import com.parcha.spoilnot.feature.pantry.domain.PantryLimits
import com.parcha.spoilnot.feature.pantry.domain.Product
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import com.parcha.spoilnot.feature.pantry.domain.ShelfLife
import com.parcha.spoilnot.feature.pantry.domain.StockBatch
import com.parcha.spoilnot.feature.pantry.domain.StockDraft
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Parses a typed quantity; accepts "1,5" as well as "1.5", and the phone's own digits ([Amounts]). */
fun parseQuantity(text: String): Double? = Amounts.parse(text)

/** Seeds a fresh item in [AddItemSheet] (e.g. leftovers saved right after cooking). */
data class InitialItem(val name: String, val category: Category, val location: Location, val expiry: LocalDate?)

/**
 * The Add item sheet (DESIGN 5.2, reworked from beta feedback). Choosing an existing product fills unit, category,
 * location, the expiry date from its typical shelf life, and its grocery settings. [prefill] opens it for a product,
 * for example an Out staple; [initial] seeds a fresh item such as leftovers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddItemSheet(
    products: List<Product>,
    productsWithStock: Set<String>,
    today: LocalDate,
    onSave: (StockDraft) -> Unit,
    onDismiss: () -> Unit,
    prefill: Product? = null,
    onSaveAndAddAnother: ((StockDraft) -> Unit)? = null,
    initial: InitialItem? = null,
    groceryLists: List<GroceryList> = emptyList(),
    customLocations: List<String> = emptyList(),
) {
    val sheet = rememberFormSheet()
    SpoilNotSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet.state,
        contentWindowInsets = sheet.contentWindowInsets,
        modifier = sheet.modifier.testTag("sheet_add_item"),
    ) {
        AddItemForm(
            products = products,
            productsWithStock = productsWithStock,
            today = today,
            prefill = prefill,
            initial = initial,
            groceryLists = groceryLists,
            customLocations = customLocations,
            onSaveAndAddAnother = onSaveAndAddAnother,
            onSave = onSave,
        )
    }
}

/** What the Add and Edit windows hold while typing. Saveable, so rotation keeps it. */
private class ItemFormState(
    name: String,
    quantity: String,
    unit: QuantityUnit,
    category: Category,
    expiry: LocalDate?,
    location: Location,
    autoAdd: Boolean,
    keepAtLeast: String,
    buyQuantity: String,
    note: String = "",
    preferredListId: String? = null,
) {
    var name by mutableStateOf(name)
    var quantity by mutableStateOf(quantity)
    var unit by mutableStateOf(unit)
    var category by mutableStateOf(category)
    var expiry by mutableStateOf(expiry)
    var location by mutableStateOf(location)
    var note by mutableStateOf(note)
    var autoAdd by mutableStateOf(autoAdd)
    var keepAtLeast by mutableStateOf(keepAtLeast)
    var buyQuantity by mutableStateOf(buyQuantity)
    var preferredListId by mutableStateOf(preferredListId)
    var submitted by mutableStateOf(false)

    /** Category was picked by hand, so the aisle guess no longer changes it (after v1, UX-09). */
    var categoryChosen by mutableStateOf(false)

    /** Location was picked by hand (or filled from an existing product), so category changes no longer move it. */
    var locationChosen by mutableStateOf(false)

    /** Expiry was set or cleared by hand, so changing location no longer overwrites it with a shelf-life suggestion. */
    var expiryEdited by mutableStateOf(false)

    fun fillFrom(product: Product, today: LocalDate) {
        name = product.name
        unit = product.unit
        location = product.defaultLocation
        category = product.category
        categoryChosen = true
        locationChosen = true
        expiryEdited = false
        ShelfLife.suggestDays(product, product.defaultLocation)?.let { expiry = today.plusDays(it.toLong()) }
        autoAdd = product.autoAddToGrocery
        keepAtLeast = product.minQuantity?.let(::formatQuantity).orEmpty()
        buyQuantity = product.buyQuantity?.let(::formatQuantity).orEmpty()
        preferredListId = product.preferredListId
    }

    fun reset() {
        name = ""
        quantity = "1"
        unit = QuantityUnit.Pieces
        category = Category.Other
        expiry = null
        location = Location.Fridge
        note = ""
        autoAdd = false
        keepAtLeast = ""
        buyQuantity = ""
        preferredListId = null
        submitted = false
        categoryChosen = false
        locationChosen = false
        expiryEdited = false
    }

    val cleanName get() = NameKey.clean(name)
    val cleanNote get() = note.trim().takeIf { it.isNotEmpty() }
    val qty get() = parseQuantity(quantity)
    val min get() = keepAtLeast.takeIf { it.isNotBlank() }?.let(::parseQuantity)
    val buy get() = buyQuantity.takeIf { it.isNotBlank() }?.let(::parseQuantity)

    fun nameOk() = cleanName.isNotEmpty() && cleanName.length <= PantryLimits.MAX_NAME_LENGTH

    fun noteOk() = note.trim().length <= PantryLimits.MAX_NOTE_LENGTH

    /** With auto-add on, Keep at least is required and above 0. */
    fun minOk() = !autoAdd || (min?.let { it > 0 } == true)

    fun buyOk() = !autoAdd || buyQuantity.isBlank() || (buy?.let { it > 0 } == true)

    companion object {
        val Saver = listSaver<ItemFormState, Any?>(
            save = {
                listOf(
                    it.name, it.quantity, it.unit.name, it.category.name, it.expiry?.toString(), it.location.wire,
                    it.autoAdd, it.keepAtLeast, it.buyQuantity, it.submitted, it.categoryChosen, it.locationChosen,
                    it.note, it.expiryEdited, it.preferredListId,
                )
            },
            restore = { v ->
                ItemFormState(
                    v[0] as String, v[1] as String, QuantityUnit.valueOf(v[2] as String),
                    Category.valueOf(v[3] as String), (v[4] as String?)?.let(LocalDate::parse),
                    Location.fromWire(v[5] as String), v[6] as Boolean, v[7] as String, v[8] as String,
                    note = v.getOrNull(12) as? String ?: "",
                    preferredListId = v.getOrNull(14) as? String,
                ).also {
                    it.submitted = v[9] as Boolean
                    it.categoryChosen = v[10] as Boolean
                    it.locationChosen = v.getOrNull(11) as? Boolean ?: false
                    it.expiryEdited = v.getOrNull(13) as? Boolean ?: false
                }
            },
        )
    }
}

/** The fields of the Add item sheet, separate from the sheet so they can be tested and previewed on their own. */
@Composable
fun AddItemForm(
    products: List<Product>,
    productsWithStock: Set<String>,
    today: LocalDate,
    prefill: Product? = null,
    onSaveAndAddAnother: ((StockDraft) -> Unit)? = null,
    initial: InitialItem? = null,
    groceryLists: List<GroceryList> = emptyList(),
    customLocations: List<String> = emptyList(),
    onSave: (StockDraft) -> Unit,
) {
    val form = rememberSaveable(saver = ItemFormState.Saver) {
        ItemFormState("", "1", QuantityUnit.Pieces, Category.Other, null, Location.Fridge, false, "", "")
            .also { state ->
                when {
                    prefill != null -> state.fillFrom(prefill, today)

                    initial != null -> {
                        state.name = initial.name
                        state.category = initial.category
                        state.location = initial.location
                        state.expiry = initial.expiry
                        state.categoryChosen = true
                        state.locationChosen = true
                        state.expiryEdited = initial.expiry != null
                    }
                }
            }
    }
    var focusTrigger by remember { mutableStateOf(0) }
    val match = products.firstOrNull { it.nameKey == NameKey.of(form.name) }
    val unitLocked = match != null && match.id in productsWithStock
    // A new name takes the aisle Groceries would guess (after v1, UX-09) and its default storage location, until
    // either is picked by hand; a product chosen from the suggestions brings its own.
    LaunchedEffect(form.name, match == null) {
        if (match == null && !form.categoryChosen) {
            val guessed = AisleGuess.forNewProduct(form.name, products)
            form.category = guessed
            if (!form.locationChosen) form.location = guessed.defaultLocation()
        }
    }
    fun buildDraft(): StockDraft? {
        form.submitted = true
        val qty = form.qty
        if (!form.nameOk() || !form.noteOk() || qty == null || qty <= 0 || !form.minOk() || !form.buyOk()) return null
        return StockDraft(
            name = form.cleanName,
            quantity = qty,
            unit = if (unitLocked) match.unit else form.unit,
            expiryDate = form.expiry,
            dateType = DateType.UseBy,
            location = form.location,
            category = form.category,
            note = form.cleanNote,
            minQuantity = form.min.takeIf { form.autoAdd },
            autoAddToGrocery = form.autoAdd,
            buyQuantity = form.buy.takeIf { form.autoAdd },
            preferredListId = form.preferredListId,
        )
    }
    FormSheetColumn(
        stringResource(R.string.add_item_title),
        button = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PrimaryButton(
                    text = stringResource(R.string.action_add_item),
                    onClick = { buildDraft()?.let(onSave) },
                    modifier = Modifier.testTag("button_save_item"),
                )
                if (prefill == null && onSaveAndAddAnother != null) {
                    TextButton(
                        onClick = {
                            buildDraft()?.let { draft ->
                                onSaveAndAddAnother(draft)
                                form.reset()
                                focusTrigger++
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("button_save_and_add_another"),
                    ) { Text(stringResource(R.string.action_save_and_add_another), style = SpoilNotText.ButtonMedium) }
                }
            }
        },
    ) {
        ItemFields(
            form = form,
            products = products,
            today = today,
            unitLockedTo = if (unitLocked) match.unit else null,
            onChooseProduct = { form.fillFrom(it, today) },
            allowZero = false,
            // The keyboard opens on Name (after v1, UX-09), except for a product chosen beforehand (an Out row).
            focusName = prefill == null,
            focusTrigger = focusTrigger,
            smartLocation = match == null,
            matchedProduct = match,
            groceryLists = groceryLists,
            customLocations = customLocations,
        )
    }
}

/**
 * The Edit window, the same form as Add: the purchase's quantity, date and location, and its product's name, unit,
 * category and grocery settings. The unit can change only when this is the product's only purchase.
 *
 * It compares with [base] (what it opened with, DESIGN 9.4). When someone else changed the item ([changed], the item
 * as it is now), it keeps the draft and says so (9.2); Review shows the item as it is now with this person's changes
 * kept, and hands [changed] to [onReviewed].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditItemSheet(
    batch: StockBatch,
    product: Product?,
    canChangeUnit: Boolean,
    today: LocalDate,
    onSave: (ItemEdit) -> Unit,
    onDismiss: () -> Unit,
    base: ItemEdit = ItemEdit.of(batch, product),
    changed: ItemEditBase? = null,
    changedBy: String? = null,
    onReviewed: (ItemEditBase) -> Unit = {},
    groceryLists: List<GroceryList> = emptyList(),
    customLocations: List<String> = emptyList(),
) {
    val sheet = rememberFormSheet()
    val form = rememberSaveable(saver = ItemFormState.Saver) {
        ItemFormState(
            name = product?.name ?: batch.productName,
            quantity = formatQuantity(batch.quantity),
            unit = product?.unit ?: batch.unit,
            category = product?.category ?: batch.category,
            expiry = batch.expiryDate,
            location = batch.location,
            autoAdd = product?.autoAddToGrocery == true,
            keepAtLeast = product?.minQuantity?.let(::formatQuantity).orEmpty(),
            buyQuantity = product?.buyQuantity?.let(::formatQuantity).orEmpty(),
            note = batch.note.orEmpty(),
            preferredListId = product?.preferredListId,
        ).also {
            it.categoryChosen = true
            it.locationChosen = true
        }
    }
    SpoilNotSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet.state,
        contentWindowInsets = sheet.contentWindowInsets,
        modifier = sheet.modifier.testTag("sheet_edit_item"),
    ) {
        FormSheetColumn(
            title = stringResource(R.string.edit_item_title),
            button = {
                PrimaryButton(
                    stringResource(R.string.action_save),
                    onClick = {
                        form.submitted = true
                        val qty = form.qty
                        if (form.nameOk() && form.noteOk() && qty != null && qty >= 0 && form.minOk() && form.buyOk()) {
                            onSave(
                                ItemEdit(
                                    name = form.cleanName,
                                    quantity = qty,
                                    unit = form.unit,
                                    category = form.category,
                                    expiryDate = form.expiry,
                                    location = form.location,
                                    note = form.cleanNote,
                                    autoAddToGrocery = form.autoAdd,
                                    minQuantity = form.min.takeIf { form.autoAdd },
                                    buyQuantity = form.buy.takeIf { form.autoAdd },
                                    preferredListId = form.preferredListId,
                                ),
                            )
                        }
                    },
                    modifier = Modifier.testTag("button_save_item"),
                )
            },
        ) {
            if (changed != null) {
                ChangedNotice(
                    text = changedBy?.let { stringResource(R.string.edit_changed_by, it) }
                        ?: stringResource(R.string.edit_changed),
                    onReview = {
                        form.review(base, changed)
                        onReviewed(changed)
                    },
                )
            }
            ItemFields(
                form = form,
                products = emptyList(),
                today = today,
                unitLockedTo = if (canChangeUnit) null else (product?.unit ?: batch.unit),
                onChooseProduct = {},
                allowZero = true,
                groceryLists = groceryLists,
                customLocations = customLocations,
            )
        }
    }
}

/** "Sam changed this item." with Review (DESIGN 9.2); the words say it, not a color (6.8). */
@Composable
internal fun ChangedNotice(text: String, onReview: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("notice_item_changed"),
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onReview, modifier = Modifier.testTag("button_review_changes")) {
                Text(stringResource(R.string.action_review))
            }
        }
    }
}

/**
 * Review: the fields the person didn't touch take the item's values as they are now ([live]); the ones they changed
 * keep theirs, and a changed quantity keeps its difference (ItemEditWatch.rebase).
 */
private fun ItemFormState.review(base: ItemEdit, live: ItemEditBase) {
    val now = live.edit
    val draft = ItemEdit(
        name = name,
        quantity = qty ?: base.quantity,
        unit = unit,
        category = category,
        expiryDate = expiry,
        location = location,
        note = cleanNote,
        autoAddToGrocery = autoAdd,
        minQuantity = min.takeIf { autoAdd },
        buyQuantity = buy.takeIf { autoAdd },
        preferredListId = preferredListId,
    )
    val rebased = ItemEditWatch.rebase(draft, base, now)
    if (rebased.name != draft.name) name = rebased.name
    if (qty != null) quantity = formatQuantity(rebased.quantity)
    unit = rebased.unit
    category = rebased.category
    expiry = rebased.expiryDate
    location = rebased.location
    note = rebased.note.orEmpty()
    preferredListId = rebased.preferredListId
    val keepUntouched = draft.autoAddToGrocery == base.autoAddToGrocery && draft.minQuantity == base.minQuantity &&
        draft.buyQuantity == base.buyQuantity
    if (keepUntouched) {
        autoAdd = now.autoAddToGrocery
        keepAtLeast = live.product?.minQuantity?.let(::formatQuantity).orEmpty()
        buyQuantity = live.product?.buyQuantity?.let(::formatQuantity).orEmpty()
    }
}

/** Name, quantity, unit and category, date, location, and Add to grocery list automatically (beta feedback). */
@Composable
private fun ItemFields(
    form: ItemFormState,
    products: List<Product>,
    today: LocalDate,
    unitLockedTo: QuantityUnit?,
    onChooseProduct: (Product) -> Unit,
    allowZero: Boolean,
    focusName: Boolean = false,
    focusTrigger: Int = 0,
    smartLocation: Boolean = false,
    matchedProduct: Product? = null,
    groceryLists: List<GroceryList> = emptyList(),
    customLocations: List<String> = emptyList(),
) {
    var noteOpen by rememberSaveable { mutableStateOf(form.note.isNotEmpty()) }
    val nameError = when {
        !form.submitted -> null
        form.cleanName.isEmpty() -> stringResource(R.string.error_name_required)
        form.cleanName.length > PantryLimits.MAX_NAME_LENGTH -> stringResource(R.string.error_name_80)
        else -> null
    }
    val noteError = if (form.submitted && !form.noteOk()) stringResource(R.string.error_note_200) else null
    val qty = form.qty
    val qtyBad = qty == null || if (allowZero) qty < 0 else qty <= 0
    val qtyError = if (form.submitted && qtyBad) stringResource(R.string.error_quantity) else null
    val effectiveUnit = unitLockedTo ?: form.unit
    val suggestedDays = if (form.expiry == null && !allowZero) {
        ShelfLife.defaultDays(form.category, form.location)
    } else {
        null
    }
    NameField(
        form.name,
        { form.name = it },
        products,
        nameError,
        onChoose = onChooseProduct,
        focus = focusName,
        focusTrigger = focusTrigger,
    )
    // A compact stepper beside the unit (after v1): the amount needs a few digits, not the full width.
    val unitField = @Composable { modifier: Modifier ->
        Box(modifier) {
            EnumDropdown(
                label = stringResource(R.string.field_unit),
                value = effectiveUnit,
                options = unitMenu(),
                optionLabel = { stringResource(it.label()) },
                onPick = { form.unit = it },
                enabled = unitLockedTo == null,
                helper = if (unitLockedTo != null) stringResource(R.string.unit_locked_short) else null,
            )
        }
    }
    if (isLargeText()) {
        QuantityStepper(form.quantity, { form.quantity = it }, qtyError, fill = true, step = effectiveUnit.stepDelta())
        unitField(Modifier.fillMaxWidth())
    } else {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuantityStepper(form.quantity, { form.quantity = it }, qtyError, step = effectiveUnit.stepDelta())
            unitField(Modifier.weight(1f))
        }
    }
    ExpiryField(
        value = form.expiry,
        today = today,
        location = form.location,
        category = form.category,
        suggestedDays = suggestedDays,
        onChange = {
            form.expiry = it
            form.expiryEdited = true
        },
    )
    LocationChoice(form.location, customLocations) {
        form.location = it
        form.locationChosen = true
        if (matchedProduct != null && !form.expiryEdited) {
            ShelfLife.suggestDays(matchedProduct, it)?.let { days -> form.expiry = today.plusDays(days.toLong()) }
        }
    }
    // Usually filled in from the product or the name, so it comes after what changes every time.
    EnumDropdown(
        label = stringResource(R.string.field_category),
        value = form.category,
        options = Category.entries,
        optionLabel = { stringResource(it.label()) },
        onPick = {
            form.category = it
            form.categoryChosen = true
            if (smartLocation && !form.locationChosen) form.location = it.defaultLocation()
        },
    )
    AutoAddFields(form, groceryLists)
    if (noteOpen || form.note.isNotEmpty()) {
        FormTextField(
            value = form.note,
            onValueChange = { form.note = it },
            label = stringResource(R.string.field_notes),
            helper = stringResource(R.string.optional),
            error = noteError,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier.testTag("field_note"),
        )
    } else {
        TextButton(
            onClick = { noteOpen = true },
            modifier = Modifier.testTag("button_add_note"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                stringResource(R.string.action_add_note),
                style = SpoilNotText.ButtonMedium,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

/**
 * Keep some in stock (after v1, UX-07; "Add to grocery list automatically" before): the switch says what it does
 * while off, then Keep at least and Buy quantity while it is on.
 */
@Composable
private fun AutoAddFields(form: ItemFormState, groceryLists: List<GroceryList> = emptyList()) {
    // The whole row toggles, so the label is a touch target too (DESIGN 6.8).
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = form.autoAdd, role = Role.Switch, onValueChange = { form.autoAdd = it })
            .testTag("switch_auto_add"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.field_auto_add), style = SpoilNotText.RowTitle)
            if (!form.autoAdd) {
                Text(
                    stringResource(R.string.field_auto_add_help),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = form.autoAdd, onCheckedChange = null)
    }
    AnimatedVisibility(form.autoAdd) {
        Column(verticalArrangement = Arrangement.spacedBy(FormFieldGap)) {
            FormTextField(
                value = form.keepAtLeast,
                onValueChange = { form.keepAtLeast = it },
                label = stringResource(R.string.field_keep_at_least),
                helper = stringResource(R.string.keep_at_least_help),
                error = if (form.submitted && !form.minOk()) stringResource(R.string.error_keep_at_least) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                modifier = Modifier.testTag("field_keep_at_least"),
            )
            FormTextField(
                value = form.buyQuantity,
                onValueChange = { form.buyQuantity = it },
                label = stringResource(R.string.field_buy_quantity),
                helper = stringResource(R.string.optional),
                error = if (form.submitted && !form.buyOk()) stringResource(R.string.error_number) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            )
            if (groceryLists.size > 1) {
                val defaultList = groceryLists.firstOrNull { it.isDefault }
                val options: List<String?> = listOf(null) + groceryLists.filter { !it.isDefault }.map { it.id }
                val current = form.preferredListId?.takeIf { id -> groceryLists.any { it.id == id } }
                EnumDropdown(
                    label = stringResource(R.string.field_preferred_list),
                    value = current,
                    options = options,
                    optionLabel = { id ->
                        if (id == null) {
                            stringResource(
                                R.string.preferred_list_default,
                                defaultList?.name ?: stringResource(R.string.tab_groceries),
                            )
                        } else {
                            groceryLists.firstOrNull { it.id == id }?.name ?: id
                        }
                    },
                    onPick = { form.preferredListId = it },
                )
            }
        }
    }
}

/** The space between two fields of a form sheet (DESIGN 19.10). */
private val FormFieldGap = 18.dp

/**
 * Scrollable fields with the save button pinned below them, so saving never needs a scroll. The title in
 * [SpoilNotText.SheetTitle], 20 dp from the sheet's sides (DESIGN 19.11).
 */
@Composable
private fun FormSheetColumn(title: String, button: @Composable () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding()) {
        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(FormFieldGap),
        ) {
            Text(title, style = SpoilNotText.SheetTitle)
            content()
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp)) { button() }
    }
}

/** Name with autocomplete from existing products, case-insensitive (DESIGN 5.2). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NameField(
    name: String,
    onChange: (String) -> Unit,
    products: List<Product>,
    error: String?,
    onChoose: (Product) -> Unit,
    focus: Boolean = false,
    focusTrigger: Int = 0,
) {
    var open by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    // Once per sheet, not again after rotation (the field keeps its own focus then); re-focuses on Save & add another.
    var focused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(focus, focusTrigger) {
        if (focus && (!focused || focusTrigger > 0)) {
            focusRequester.requestFocus()
            focused = true
        }
    }
    val key = NameKey.of(name)
    val suggestions = if (key.isEmpty()) {
        emptyList()
    } else {
        products.filter {
            it.nameKey.contains(key) && it.nameKey != key
        }.sortedBy { !it.nameKey.startsWith(key) }.take(5)
    }
    ExposedDropdownMenuBox(expanded = open && suggestions.isNotEmpty(), onExpandedChange = { open = it }) {
        SpoilNotTextField(
            value = name,
            onValueChange = {
                onChange(it)
                open = true
            },
            label = stringResource(R.string.field_name),
            error = error,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
                .focusRequester(focusRequester)
                .testTag("field_name"),
        )
        ExposedDropdownMenu(expanded = open && suggestions.isNotEmpty(), onDismissRequest = { open = false }) {
            suggestions.forEach { product ->
                DropdownMenuItem(
                    text = { Text(product.name) },
                    onClick = {
                        onChoose(product)
                        open = false
                    },
                )
            }
        }
    }
}

/**
 * Quantity as a stepper (DESIGN 19.9): − and + joined to the typed amount, its label above; decimals allowed (5.2).
 * One text field for screen readers, named by its label, with − and + as their own buttons. [fill] stretches the
 * amount across the row, at large text sizes; Add to pantry gives each line's stepper its own [tag].
 */
@Composable
internal fun QuantityStepper(
    value: String,
    onChange: (String) -> Unit,
    error: String?,
    fill: Boolean = false,
    step: Double = 1.0,
    tag: String = "field_quantity",
) {
    val (state, syncInput) = rememberSyncedTextFieldState(value, onChange)
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val boxShape = RoundedCornerShape(SpoilNotCorners.Connected)
    fun roundStep(n: Double) = kotlin.math.round(n * 1000.0) / 1000.0
    BasicTextField(
        state = state,
        modifier = Modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .semantics(mergeDescendants = true) {}
            .errorSemantics(error)
            .testTag(tag),
        inputTransformation = syncInput,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = StepperValue.merge(TextStyle(color = colors.onSurface, textAlign = TextAlign.Center)),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        interactionSource = interactions,
        cursorBrush = SolidColor(if (error != null) colors.error else colors.primary),
        decorator = { inner ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldLabel(stringResource(R.string.field_quantity), color = fieldLabelColor(focused, error != null))
                Row(
                    if (fill) Modifier.fillMaxWidth() else Modifier,
                    horizontalArrangement = Arrangement.spacedBy(ListGroupGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StepButton(Icons.Rounded.Remove, stringResource(R.string.action_minus_one), start = true) {
                        parseQuantity(value)?.let { onChange(formatQuantity(roundStep(it - step).coerceAtLeast(0.0))) }
                    }
                    Box(
                        (if (fill) Modifier.weight(1f) else Modifier.width(StepperValueWidth))
                            .heightIn(min = FieldMinHeight)
                            .background(SpoilNotSurfaces.current.field, boxShape)
                            .border(
                                FieldBorderWidth,
                                when {
                                    error != null -> colors.error
                                    focused -> colors.primary
                                    else -> Color.Transparent
                                },
                                boxShape,
                            )
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) { inner() }
                    StepButton(Icons.Rounded.Add, stringResource(R.string.action_plus_one), start = false) {
                        onChange(formatQuantity(roundStep((parseQuantity(value) ?: 0.0) + step)))
                    }
                }
                FieldMessage(error = error, helper = null)
            }
        },
    )
}

/** The typed amount of a stepper: larger and heavier than a field's text. */
private val StepperValue = SpoilNotText.FieldText.copy(
    fontSize = 20.sp,
    lineHeight = 28.sp,
    fontWeight = FontWeight.ExtraBold,
)

/** The amount's width between − and +: room for a few digits. */
private val StepperValueWidth = 72.dp

/**
 * The expiration date (DESIGN 5.2, 19.10): a picker that looks like a field, with the date and its status, then the
 * quick dates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExpiryField(
    value: LocalDate?,
    today: LocalDate,
    onChange: (LocalDate?) -> Unit,
    location: Location = Location.Fridge,
    category: Category = Category.Other,
    suggestedDays: Int? = null,
    tag: String = "field_expiry",
    containerColor: Color = SpoilNotSurfaces.current.field,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(SpoilNotCorners.Field)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(stringResource(R.string.field_expiry))
        FieldBox(
            focused = false,
            isError = false,
            endPadding = 12.dp,
            containerColor = containerColor,
            modifier = Modifier
                .clip(shape)
                .clickable(role = Role.Button) { picking = true }
                .testTag(tag),
        ) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                // The date in full; far-off dates' status is the date itself, so it shows once ("Jan 4, 2027", not
                // "Jan 4, 2027 · Jan 4"), and the day stays readable for a date next year (review UI-01).
                value?.let {
                    val status = statusText(it, DateType.UseBy, today)
                    val full = formatFullDate(it)
                    if (status == formatDate(it, today)) full else "$full · $status"
                }
                    ?: stringResource(R.string.status_no_date),
                style = SpoilNotText.FieldText,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).padding(vertical = 14.dp),
            )
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        DateChips(value, today, location = location, category = category, onChange = onChange)
        if (value == null && suggestedDays != null) {
            val suggested = today.plusDays(suggestedDays.toLong())
            SpoilNotFilterChip(
                text = stringResource(R.string.shelf_life_typical, suggestedDays, formatDate(suggested, today)),
                selected = false,
                onClick = { onChange(suggested) },
                modifier = Modifier.testTag("chip_typical_shelf_life"),
            )
        }
    }
    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (value ?: today).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    picking = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) { DatePicker(state = state) }
    }
}

/** Quick-date chip horizons adapted to where and what the food is (after v1). */
internal fun quickDateOptions(location: Location, category: Category, today: LocalDate): List<Pair<Int, LocalDate>> =
    when {
        location == Location.Freezer -> listOf(
            R.string.chip_plus_1_month to today.plusMonths(1),
            R.string.chip_plus_3_months to today.plusMonths(3),
            R.string.chip_plus_6_months to today.plusMonths(6),
            R.string.chip_plus_1_year to today.plusYears(1),
        )

        location == Location.Pantry -> listOf(
            R.string.chip_plus_2_weeks to today.plusWeeks(2),
            R.string.chip_plus_1_month to today.plusMonths(1),
            R.string.chip_plus_3_months to today.plusMonths(3),
            R.string.chip_plus_6_months to today.plusMonths(6),
        )

        category == Category.Cooked -> listOf(
            R.string.chip_plus_2_days to today.plusDays(2),
            R.string.chip_plus_4_days to today.plusDays(4),
            R.string.chip_plus_1_week to today.plusWeeks(1),
            R.string.chip_plus_2_weeks to today.plusWeeks(2),
        )

        else -> listOf(
            R.string.chip_plus_3_days to today.plusDays(3),
            R.string.chip_plus_1_week to today.plusWeeks(1),
            R.string.chip_plus_2_weeks to today.plusWeeks(2),
            R.string.chip_plus_1_month to today.plusMonths(1),
        )
    }

/**
 * The quick dates, shared by Add item and Add to pantry: a connected group of four (DESIGN 19.9), a list of radio
 * buttons from 1.5× text. One date at a time, radio buttons for screen readers (review A11Y-08). Tapping the chosen
 * one again clears the date; there is no "No expiry" choice because no date is the default and the date picker
 * already says so (beta feedback).
 */
@Composable
internal fun DateChips(
    value: LocalDate?,
    today: LocalDate,
    location: Location = Location.Fridge,
    category: Category = Category.Other,
    onChange: (LocalDate?) -> Unit,
) {
    val options = quickDateOptions(location, category, today)
    ConnectedButtonGroup(
        options = options,
        selected = options.firstOrNull { it.second == value },
        optionLabel = { stringResource(it.first) },
        onPick = { (_, date) -> onChange(if (date == value) null else date) },
        optionTag = { "date_chip_${it.second}" },
    )
}

/**
 * Location as four equal tiles, icon over label, in one row (a 2 by 2 grid at large text sizes; after v1, replacing
 * chips that wrapped "Other" onto a line of its own). The chosen one is filled `primaryContainer`, rounder and
 * heavier (DESIGN 19.10), so it never depends on color alone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LocationChoice(
    selected: Location,
    customLocations: List<String> = emptyList(),
    onPick: (Location) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel(stringResource(R.string.field_location))
        val rows = if (isLargeText()) 2 else 1
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Location.entries.chunked(Location.entries.size / rows).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    line.forEach { location ->
                        LocationTile(location, location == selected, { onPick(location) }, Modifier.weight(1f))
                    }
                }
            }
            val extras = buildList {
                customLocations.forEach { add(Location.custom(it)) }
                if (!selected.isBuiltIn && selected.wire !in customLocations) add(selected)
            }.distinct()
            if (extras.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    extras.forEach { location ->
                        SpoilNotFilterChip(
                            text = location.displayName(),
                            selected = location == selected,
                            onClick = { onPick(location) },
                            icon = location.icon(),
                            modifier = Modifier.testTag("location_${location.name}"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationTile(location: Location, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(if (selected) SpoilNotCorners.Highlight else SpoilNotCorners.Field)
    val colors = MaterialTheme.colorScheme
    val content = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
    Column(
        modifier
            .clip(shape)
            .background(if (selected) colors.primaryContainer else SpoilNotSurfaces.current.field)
            .then(
                if (selected) Modifier else Modifier.border(1.dp, colors.outlineVariant, shape),
            )
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = LocationTileHeight)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag("location_${location.name}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Icon(location.icon(), contentDescription = null, tint = content)
        Text(
            location.displayName(),
            style = SpoilNotText.ButtonMedium,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A location tile's height: icon over label. */
private val LocationTileHeight = 76.dp

/** A choice from a list, as a field that opens a menu (DESIGN 19.10): its label above, the choice in the box. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> EnumDropdown(
    label: String,
    value: T,
    options: List<T>,
    optionLabel: @Composable (T) -> String,
    onPick: (T) -> Unit,
    enabled: Boolean = true,
    helper: String? = null,
) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { if (enabled) open = it }) {
        SpoilNotTextField(
            value = optionLabel(value),
            onValueChange = {},
            label = label,
            readOnly = true,
            enabled = enabled,
            helper = helper,
            trailingIcon = {
                Box(Modifier.padding(end = 12.dp)) { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) }
            },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(optionLabel(option)) }, onClick = {
                    onPick(option)
                    open = false
                })
            }
        }
    }
}
