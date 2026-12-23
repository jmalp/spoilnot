package com.parcha.spoilnot.feature.pantry.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.ConnectedButtonGroup
import com.parcha.spoilnot.core.designsystem.component.ControlLabel
import com.parcha.spoilnot.core.designsystem.component.FieldBox
import com.parcha.spoilnot.core.designsystem.component.FieldShape
import com.parcha.spoilnot.core.designsystem.component.FormTextField
import com.parcha.spoilnot.core.designsystem.component.MenuShape
import com.parcha.spoilnot.core.designsystem.component.PrimaryButton
import com.parcha.spoilnot.core.designsystem.component.QuantityStepper
import com.parcha.spoilnot.core.designsystem.component.SegmentPosition
import com.parcha.spoilnot.core.designsystem.component.SheetMargin
import com.parcha.spoilnot.core.designsystem.component.SheetTitle
import com.parcha.spoilnot.core.designsystem.component.SpoilNotChoiceChip
import com.parcha.spoilnot.core.designsystem.component.SpoilNotMenuItem
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSheet
import com.parcha.spoilnot.core.designsystem.component.SpoilNotTextField
import com.parcha.spoilnot.core.designsystem.component.SwitchRow
import com.parcha.spoilnot.core.designsystem.component.isLargeText
import com.parcha.spoilnot.core.designsystem.component.rememberFormSheet
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.feature.grocery.domain.AisleGuess
import com.parcha.spoilnot.feature.grocery.domain.FoodLife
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
    onAddMany: (() -> Unit)? = null,
    initial: InitialItem? = null,
    groceryLists: List<GroceryList> = emptyList(),
    customLocations: List<String> = emptyList(),
) {
    val sheet = rememberFormSheet()
    SpoilNotSheet(sheet, onDismissRequest = onDismiss, modifier = Modifier.testTag("sheet_add_item")) {
        AddItemForm(
            products = products,
            productsWithStock = productsWithStock,
            today = today,
            prefill = prefill,
            initial = initial,
            groceryLists = groceryLists,
            customLocations = customLocations,
            onSaveAndAddAnother = onSaveAndAddAnother,
            onAddMany = onAddMany,
            onSave = onSave,
        )
    }
}

/** What the Add and Edit windows hold while typing. Saveable, so rotation keeps it. */
internal class ItemFormState(
    name: String,
    quantity: String,
    unit: QuantityUnit,
    category: Category,
    expiry: LocalDate?,
    location: Location,
    autoAdd: Boolean,
    keepAtLeast: String,
    buyQuantity: String,
    preferredListId: String? = null,
    alwaysHave: Boolean = false,
) {
    var name by mutableStateOf(name)
    var quantity by mutableStateOf(quantity)
    var unit by mutableStateOf(unit)
    var category by mutableStateOf(category)
    var expiry by mutableStateOf(expiry)
    var location by mutableStateOf(location)
    var autoAdd by mutableStateOf(autoAdd)
    var keepAtLeast by mutableStateOf(keepAtLeast)
    var buyQuantity by mutableStateOf(buyQuantity)
    var preferredListId by mutableStateOf(preferredListId)
    var alwaysHave by mutableStateOf(alwaysHave)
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
    val qty get() = parseQuantity(quantity)
    val min get() = keepAtLeast.takeIf { it.isNotBlank() }?.let(::parseQuantity)
    val buy get() = buyQuantity.takeIf { it.isNotBlank() }?.let(::parseQuantity)

    fun nameOk() = cleanName.isNotEmpty() && cleanName.length <= PantryLimits.MAX_NAME_LENGTH

    /** With auto-add on, Keep at least is required and above 0. */
    fun minOk() = !autoAdd || (min?.let { it > 0 } == true)

    fun buyOk() = !autoAdd || buyQuantity.isBlank() || (buy?.let { it > 0 } == true)

    companion object {
        /** Which fields [Saver] keeps, and in what order. A draft kept by a version with others starts afresh. */
        private const val SHAPE = 3

        val Saver = listSaver<ItemFormState, Any?>(
            save = {
                listOf(
                    SHAPE, it.name, it.quantity, it.unit.name, it.category.name, it.expiry?.toString(),
                    it.location.wire, it.autoAdd, it.keepAtLeast, it.buyQuantity, it.preferredListId, it.submitted,
                    it.categoryChosen, it.locationChosen, it.expiryEdited, it.alwaysHave,
                )
            },
            restore = { v ->
                if (v.firstOrNull() != SHAPE) return@listSaver null
                ItemFormState(
                    name = v[1] as String,
                    quantity = v[2] as String,
                    unit = QuantityUnit.valueOf(v[3] as String),
                    category = Category.valueOf(v[4] as String),
                    expiry = (v[5] as String?)?.let(LocalDate::parse),
                    location = Location.fromWire(v[6] as String),
                    autoAdd = v[7] as Boolean,
                    keepAtLeast = v[8] as String,
                    buyQuantity = v[9] as String,
                    preferredListId = v[10] as String?,
                ).also {
                    it.submitted = v[11] as Boolean
                    it.categoryChosen = v[12] as Boolean
                    it.locationChosen = v[13] as Boolean
                    it.expiryEdited = v[14] as Boolean
                    it.alwaysHave = v[15] as Boolean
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
    onAddMany: (() -> Unit)? = null,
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
        if (!form.nameOk() || qty == null || qty <= 0 || !form.minOk() || !form.buyOk()) return null
        return StockDraft(
            name = form.cleanName,
            quantity = qty,
            unit = if (unitLocked) match.unit else form.unit,
            expiryDate = form.expiry,
            dateType = DateType.UseBy,
            location = form.location,
            category = form.category,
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
        if (prefill == null && onAddMany != null) {
            TextButton(onClick = onAddMany, modifier = Modifier.heightIn(min = 48.dp).testTag("button_add_many")) {
                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.add_many_title), style = SpoilNotText.ButtonMedium)
            }
        }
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
            preferredListId = product?.preferredListId,
            alwaysHave = product?.alwaysHave == true,
        ).also {
            it.categoryChosen = true
            it.locationChosen = true
        }
    }
    SpoilNotSheet(sheet, onDismissRequest = onDismiss, modifier = Modifier.testTag("sheet_edit_item")) {
        FormSheetColumn(
            title = stringResource(R.string.edit_item_title, product?.name ?: batch.productName),
            button = {
                PrimaryButton(
                    stringResource(R.string.action_save),
                    onClick = {
                        form.submitted = true
                        val qty = form.qty
                        if (form.nameOk() && qty != null && qty >= 0 && form.minOk() && form.buyOk()) {
                            onSave(
                                ItemEdit(
                                    name = form.cleanName,
                                    quantity = qty,
                                    unit = form.unit,
                                    category = form.category,
                                    expiryDate = form.expiry,
                                    location = form.location,
                                    autoAddToGrocery = form.autoAdd,
                                    minQuantity = form.min.takeIf { form.autoAdd },
                                    buyQuantity = form.buy.takeIf { form.autoAdd },
                                    preferredListId = form.preferredListId,
                                    alwaysHave = form.alwaysHave,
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
            SwitchRow(
                position = SegmentPosition.Only,
                icon = null,
                title = stringResource(R.string.field_always_have),
                summary = stringResource(R.string.field_always_have_help),
                checked = form.alwaysHave,
                onCheckedChange = { form.alwaysHave = it },
                modifier = Modifier.testTag("switch_always_have"),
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
        autoAddToGrocery = autoAdd,
        minQuantity = min.takeIf { autoAdd },
        buyQuantity = buy.takeIf { autoAdd },
        preferredListId = preferredListId,
        alwaysHave = alwaysHave,
    )
    val rebased = ItemEditWatch.rebase(draft, base, now)
    if (rebased.name != draft.name) name = rebased.name
    if (qty != null) quantity = formatQuantity(rebased.quantity)
    unit = rebased.unit
    category = rebased.category
    expiry = rebased.expiryDate
    location = rebased.location
    preferredListId = rebased.preferredListId
    alwaysHave = rebased.alwaysHave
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
    val nameError = when {
        !form.submitted -> null
        form.cleanName.isEmpty() -> stringResource(R.string.error_name_required)
        form.cleanName.length > PantryLimits.MAX_NAME_LENGTH -> stringResource(R.string.error_name_80)
        else -> null
    }
    val qty = form.qty
    val qtyBad = qty == null || if (allowZero) qty < 0 else qty <= 0
    val qtyError = if (form.submitted && qtyBad) stringResource(R.string.error_quantity) else null
    val effectiveUnit = unitLockedTo ?: form.unit
    val suggestedDays = if (form.expiry == null && !allowZero) {
        FoodLife.days(form.name, form.category, form.location)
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
    Halves(
        { modifier ->
            AmountStepper(
                form.quantity,
                { form.quantity = it },
                qtyError,
                modifier,
                fill = true,
                step = effectiveUnit.stepDelta(),
            )
        },
        { modifier ->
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
        },
    )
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
    // Usually filled in from the product or the name, so they come after what changes every time.
    Halves(
        { modifier ->
            Box(modifier) {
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
            }
        },
        { modifier ->
            Box(modifier) { DefaultListField(form.preferredListId, groceryLists) { form.preferredListId = it } }
        },
    )
    KeepInStockFields(form, step = effectiveUnit.stepDelta())
}

/**
 * Two controls that belong together, each half of the row (DESIGN 20.10). Stacked from 1.5x text, and where half the
 * row is too narrow for a stepper.
 */
@Composable
internal fun Halves(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    val large = isLargeText()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (large || maxWidth < HalvesMinWidth) {
            Column(verticalArrangement = Arrangement.spacedBy(FormFieldGap)) {
                first(Modifier.fillMaxWidth())
                second(Modifier.fillMaxWidth())
            }
        } else {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                first(Modifier.weight(1f))
                second(Modifier.weight(1f))
            }
        }
    }
}

/** Two steppers side by side, each with room for a few digits. */
private val HalvesMinWidth = 312.dp

/**
 * The list Keep some in stock and Low stock add the product to (DESIGN 20.10), shown also with one list. The
 * household's default list is stored as null, so the product follows the default when it changes.
 */
@Composable
private fun DefaultListField(preferredListId: String?, groceryLists: List<GroceryList>, onPick: (String?) -> Unit) {
    val default = groceryLists.firstOrNull { it.isDefault }
    val others = groceryLists.filter { !it.isDefault }
    EnumDropdown(
        label = stringResource(R.string.field_preferred_list),
        value = preferredListId?.takeIf { id -> others.any { it.id == id } },
        options = listOf(null) + others.map { it.id },
        optionLabel = { id ->
            (if (id == null) default else others.firstOrNull { it.id == id })?.name
                ?: stringResource(R.string.tab_groceries)
        },
        onPick = onPick,
    )
}

/**
 * Keep some in stock (DESIGN 20.10): a switch row, and while it is on Keep at least and Buy, which scroll into view
 * when it is turned on. An empty Buy means "not set" (the restock rule then works the amount out).
 */
@Composable
private fun KeepInStockFields(form: ItemFormState, step: Double) {
    val steppers = remember { BringIntoViewRequester() }
    var turnedOn by remember { mutableStateOf(false) }
    Column {
        SwitchRow(
            position = SegmentPosition.Only,
            icon = null,
            title = stringResource(R.string.field_auto_add),
            summary = stringResource(R.string.field_auto_add_help),
            checked = form.autoAdd,
            onCheckedChange = {
                form.autoAdd = it
                turnedOn = it
            },
            modifier = Modifier.testTag("switch_auto_add"),
        )
        AnimatedVisibility(form.autoAdd) {
            Box(Modifier.padding(top = FormFieldGap).bringIntoViewRequester(steppers)) {
                Halves(
                    { modifier ->
                        AmountStepper(
                            form.keepAtLeast,
                            { form.keepAtLeast = it },
                            if (form.submitted && !form.minOk()) stringResource(R.string.error_keep_at_least) else null,
                            modifier,
                            fill = true,
                            step = step,
                            // It has to be above 0, so − stops at the last amount that is.
                            belowStep = form.keepAtLeast,
                            tag = "field_keep_at_least",
                            name = stringResource(R.string.field_keep_at_least),
                            showName = true,
                        )
                    },
                    { modifier ->
                        AmountStepper(
                            form.buyQuantity,
                            { form.buyQuantity = it },
                            if (form.submitted && !form.buyOk()) stringResource(R.string.error_number) else null,
                            modifier,
                            fill = true,
                            step = step,
                            belowStep = "",
                            tag = "field_buy_quantity",
                            name = stringResource(R.string.field_buy_quantity),
                            showName = true,
                        )
                    },
                )
            }
            // Once they have their full height, or the sheet would scroll only part of the way.
            if (turnedOn && transition.currentState == transition.targetState) {
                LaunchedEffect(Unit) {
                    steppers.bringIntoView()
                    turnedOn = false
                }
            }
        }
    }
}

/** The space between two fields of a form sheet (DESIGN 19.10). */
private val FormFieldGap = 18.dp

/**
 * Scrollable fields with the save button pinned below them, so saving never needs a scroll. The title in
 * [SpoilNotText.SheetTitle], [SheetMargin] from the sheet's sides (DESIGN 20.6).
 */
@Composable
private fun FormSheetColumn(title: String, button: @Composable () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding()) {
        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SheetMargin, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(FormFieldGap),
        ) {
            SheetTitle(title)
            content()
        }
        Column(Modifier.padding(start = SheetMargin, end = SheetMargin, top = 12.dp, bottom = 16.dp)) { button() }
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
        ExposedDropdownMenu(
            expanded = open && suggestions.isNotEmpty(),
            onDismissRequest = { open = false },
            shape = MenuShape,
        ) {
            suggestions.forEach { product ->
                SpoilNotMenuItem(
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
 * A quantity as a stepper (DESIGN 20.6), one [step] at a time and never below 0; it can also be typed. [fill] stretches
 * the amount across the space it has; Add to pantry gives each line's stepper its own [tag]. [name] says what it is,
 * and [showName] writes it above. [belowStep] is what − leaves when nothing would be left.
 */
@Composable
internal fun AmountStepper(
    value: String,
    onChange: (String) -> Unit,
    error: String?,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
    step: Double = 1.0,
    belowStep: String = "0",
    tag: String = "field_quantity",
    name: String = stringResource(R.string.field_quantity),
    showName: Boolean = false,
) {
    fun roundStep(n: Double) = kotlin.math.round(n * 1000.0) / 1000.0
    QuantityStepper(
        value = value,
        onValueChange = onChange,
        name = name,
        onMinus = {
            parseQuantity(value)?.let {
                val less = roundStep(it - step)
                onChange(if (less > 0) formatQuantity(less) else belowStep)
            }
        },
        onPlus = { onChange(formatQuantity(roundStep((parseQuantity(value) ?: 0.0) + step))) },
        error = error,
        fill = fill,
        showName = showName,
        modifier = modifier.testTag(tag),
    )
}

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
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldBox(
            label = stringResource(R.string.field_expiry),
            focused = false,
            isError = false,
            modifier = Modifier
                .clip(FieldShape)
                .clickable(role = Role.Button) { picking = true }
                .testTag(tag),
            leadingIcon = {
                Icon(
                    Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            trailingIcon = {
                Box(Modifier.padding(end = 12.dp)) { Icon(Icons.Rounded.ExpandMore, contentDescription = null) }
            },
        ) {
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
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        DateChips(value, today, location = location, category = category, onChange = onChange)
        if (value == null && suggestedDays != null) {
            val suggested = today.plusDays(suggestedDays.toLong())
            SpoilNotChoiceChip(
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
                // One row: the dialog stacks what it gets here on the same spot.
                Row {
                    TextButton(
                        onClick = {
                            onChange(null)
                            picking = false
                        },
                        modifier = Modifier.testTag("date_none"),
                    ) { Text(stringResource(R.string.action_no_date)) }
                    TextButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel)) }
                }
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
 * Location as a connected group of the four built-in places (DESIGN 20.10); the household's own places wrap under it as
 * chips.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LocationChoice(
    selected: Location,
    customLocations: List<String> = emptyList(),
    onPick: (Location) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ControlLabel(stringResource(R.string.field_location))
        ConnectedButtonGroup(
            options = Location.entries,
            selected = selected,
            optionLabel = { it.displayName() },
            onPick = onPick,
            optionTag = { "location_${it.name}" },
        )
        val extras = buildList {
            customLocations.forEach { add(Location.custom(it)) }
            if (!selected.isBuiltIn && selected.wire !in customLocations) add(selected)
        }.distinct()
        if (extras.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                extras.forEach { location ->
                    SpoilNotChoiceChip(
                        text = location.displayName(),
                        selected = location == selected,
                        onClick = { onPick(location) },
                        modifier = Modifier.testTag("location_${location.name}"),
                    )
                }
            }
        }
    }
}

/** A choice from a list, as a field that opens a menu (DESIGN 20.6). */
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
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MenuShape) {
            options.forEach { option ->
                SpoilNotMenuItem(text = { Text(optionLabel(option)) }, onClick = {
                    onPick(option)
                    open = false
                })
            }
        }
    }
}
