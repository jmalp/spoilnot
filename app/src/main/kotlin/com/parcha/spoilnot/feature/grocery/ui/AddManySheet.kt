package com.parcha.spoilnot.feature.grocery.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.FormTextField
import com.parcha.spoilnot.core.designsystem.component.LabelChip
import com.parcha.spoilnot.core.designsystem.component.ListGroupGap
import com.parcha.spoilnot.core.designsystem.component.PillField
import com.parcha.spoilnot.core.designsystem.component.PrimaryButton
import com.parcha.spoilnot.core.designsystem.component.SegmentPosition
import com.parcha.spoilnot.core.designsystem.component.SheetMargin
import com.parcha.spoilnot.core.designsystem.component.SheetTitle
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSheet
import com.parcha.spoilnot.core.designsystem.component.rememberFormSheet
import com.parcha.spoilnot.core.designsystem.component.segmentPosition
import com.parcha.spoilnot.core.designsystem.component.segmentShape
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.feature.grocery.domain.AddMany
import com.parcha.spoilnot.feature.grocery.domain.BuyHint
import com.parcha.spoilnot.feature.grocery.domain.GroceryRules
import com.parcha.spoilnot.feature.grocery.domain.ManyLine
import com.parcha.spoilnot.feature.pantry.ui.amountText

/**
 * "Add several items" (DESIGN 5.3): say, type or paste them, check the list, and add them in one tap. Ones the
 * speaker wasn't sure about and ones [onList] start unchecked. [details] is the line under each item, if any.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddManySheet(
    initial: List<ManyLine>,
    products: List<String>,
    onAdd: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    onList: Set<String> = emptySet(),
    details: @Composable (String) -> String? = { null },
) {
    val sheet = rememberFormSheet()
    SpoilNotSheet(sheet, onDismissRequest = onDismiss) {
        AddManyForm(initial, products, onAdd, onList, details)
    }
}

/** The sheet's content, on its own for tests. */
@Composable
internal fun AddManyForm(
    initial: List<ManyLine>,
    products: List<String>,
    onAdd: (List<String>) -> Unit,
    onList: Set<String> = emptySet(),
    details: @Composable (String) -> String? = { null },
) {
    var lines by rememberSaveable { mutableStateOf(ArrayList(initial)) }
    // Ticked or not by hand, by name; the others follow their default.
    var choices by rememberSaveable { mutableStateOf(HashMap<String, Boolean>()) }
    var text by rememberSaveable { mutableStateOf("") }
    var nothing by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    fun selected(line: ManyLine) = choices[line.key] ?: (!line.unsure && line.key !in onList)
    fun take(more: List<ManyLine>) {
        nothing = more.isEmpty()
        lines = ArrayList(AddMany.merge(lines, more))
        if (more.isNotEmpty()) text = ""
    }
    fun read() {
        if (text.isNotBlank()) take(AddMany.typed(text, products))
    }
    val chosen = lines.filter(::selected)
    editing?.let { index ->
        lines.getOrNull(index)?.let { line ->
            ChangeLineDialog(
                line = line,
                onSave = { changed ->
                    val new = ManyLine(changed)
                    lines = ArrayList(lines.filterIndexed { i, l -> i == index || l.key != new.key })
                        .also { it[it.indexOf(line)] = new }
                    choices = HashMap(choices).also { it[new.key] = true }
                    editing = null
                },
                onDismiss = { editing = null },
            )
        }
    }
    Column(
        Modifier.imePadding().navigationBarsPadding().padding(horizontal = SheetMargin)
            .padding(top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SheetTitle(stringResource(R.string.add_many_title), supporting = stringResource(R.string.add_many_help))
        PillField(
            value = text,
            onValueChange = {
                text = it.take(AddMany.MAX_TEXT_LENGTH)
                nothing = false
            },
            placeholder = stringResource(if (lines.isEmpty()) R.string.add_many_field else R.string.add_many_more),
            containerColor = SpoilNotSurfaces.current.field,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { read() }),
            voice = true,
            onSpoken = { take(AddMany.spoken(it, products)) },
            keepLines = true,
            modifier = Modifier.testTag("add_many_field"),
        ) {
            if (text.isNotBlank()) {
                FilledIconButton(
                    onClick = ::read,
                    shape = CircleShape,
                    modifier = Modifier.size(48.dp).testTag("add_many_read"),
                ) { Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.add_many_read)) }
            }
        }
        if (nothing) {
            Text(
                stringResource(R.string.add_many_nothing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (lines.isNotEmpty()) {
            LazyColumn(
                Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(ListGroupGap),
            ) {
                itemsIndexed(lines, key = { _, line -> line.key }) { index, line ->
                    LineRow(
                        line = line,
                        selected = selected(line),
                        onList = line.key in onList,
                        details = details(line.text),
                        onChange = { on -> choices = HashMap(choices).also { it[line.key] = on } },
                        onEdit = { editing = index },
                        position = segmentPosition(index, lines.size),
                    )
                }
            }
        }
        PrimaryButton(
            text = if (chosen.isNotEmpty()) {
                pluralStringResource(R.plurals.recipe_add_items, chosen.size, chosen.size)
            } else {
                stringResource(R.string.recipe_add_none)
            },
            enabled = chosen.isNotEmpty(),
            onClick = { onAdd(chosen.map { it.text }) },
            modifier = Modifier.testTag("add_many_confirm"),
        )
    }
}

@Composable
private fun LineRow(
    line: ManyLine,
    selected: Boolean,
    onList: Boolean,
    details: String?,
    onChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    position: SegmentPosition,
) {
    val change = stringResource(R.string.recipe_change_item_description, line.text)
    Surface(
        shape = segmentShape(position),
        color = SpoilNotSurfaces.current.field,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .toggleable(selected, role = Role.Checkbox, onValueChange = onChange).testTag("many_line"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(horizontal = 12.dp))
            Column(
                Modifier.weight(1f).padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(line.text.replaceFirstChar(Char::uppercaseChar), style = SpoilNotText.RowTitle)
                details?.let {
                    Text(
                        it,
                        style = SpoilNotText.RowSupporting,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when {
                    onList -> LabelChip(stringResource(R.string.recipe_on_the_list))
                    line.unsure -> LabelChip(stringResource(R.string.add_many_not_sure))
                }
            }
            TextButton(
                onClick = onEdit,
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = change },
            ) { Text(stringResource(R.string.recipe_change_item), style = SpoilNotText.ButtonMedium) }
        }
    }
}

/** For what the phone misheard: the line as text, "2 lb chicken". */
@Composable
private fun ChangeLineDialog(line: ManyLine, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(line.text) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_many_change_title), style = SpoilNotText.DialogTitle) },
        text = {
            FormTextField(
                value = text,
                onValueChange = { text = it.take(GroceryRules.MAX_NAME_LENGTH) },
                label = stringResource(R.string.field_name),
                modifier = Modifier.testTag("many_line_field"),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.trim()) }, enabled = ManyLine(text).key.isNotEmpty()) {
                Text(stringResource(R.string.action_save), style = SpoilNotText.ButtonMedium)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), style = SpoilNotText.ButtonMedium)
            }
        },
    )
}

/** "You have 2 at home. Thrown away 3 times lately. Buy less?" */
@Composable
internal fun buyHintText(hint: BuyHint): String = listOfNotNull(
    hint.have?.let { stringResource(R.string.grocery_hint_have, amountText(it, hint.unit)) },
    hint.thrown?.let { stringResource(R.string.grocery_hint_thrown, it.toString()) },
).joinToString(" ")
