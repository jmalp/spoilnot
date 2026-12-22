package com.parcha.spoilnot.feature.plan.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.ListGroupGap
import com.parcha.spoilnot.core.designsystem.component.PrimaryButton
import com.parcha.spoilnot.core.designsystem.component.SheetMargin
import com.parcha.spoilnot.core.designsystem.component.SheetTitle
import com.parcha.spoilnot.core.designsystem.component.SpoilNotChoiceChip
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSheet
import com.parcha.spoilnot.core.designsystem.component.rememberFormSheet
import com.parcha.spoilnot.core.designsystem.component.segmentPosition
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.feature.plan.domain.MealSlot
import com.parcha.spoilnot.feature.plan.ui.PlanViewModel.WeekGroceryState
import com.parcha.spoilnot.feature.recipes.domain.GroceryCandidate
import com.parcha.spoilnot.feature.recipes.domain.RecipeGrocery
import com.parcha.spoilnot.feature.recipes.ui.CandidateRow
import com.parcha.spoilnot.feature.recipes.ui.ListChips
import com.parcha.spoilnot.feature.recipes.ui.RenameDialog
import com.parcha.spoilnot.feature.recipes.ui.SelectAllRow
import java.time.LocalDate

/**
 * "Add to grocery list" for the week (DESIGN 5.9): the ingredients of each recipe still to cook, under the meal they
 * are for, chosen the same way as from one recipe (DESIGN 5.5), each meal's a group of rows (DESIGN 19.5). Items
 * land with the badge Meal plan.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeekGrocerySheet(
    state: WeekGroceryState,
    onChooseList: (String) -> Unit,
    onAdd: (List<GroceryCandidate>) -> Unit,
    onDismiss: () -> Unit,
) {
    // Choices and renames by "mealId/line"; saved across rotation, untouched lines follow their default.
    val choices = rememberSaveable(saver = booleanMapSaver) { mutableStateMapOf<String, Boolean>() }
    val renames = rememberSaveable(saver = stringMapSaver) { mutableStateMapOf<String, String>() }
    val excludedDays = rememberSaveable(saver = stringListSaver) { mutableStateListOf<String>() }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val products = state.pantry.products
    val availableDays = state.sections.map { it.meal.date }.distinct().sorted()
    val filteredSections = state.sections.filter { it.meal.date.toString() !in excludedDays }
    val sections = filteredSections.map { section ->
        section to section.candidates.mapIndexed { i, c ->
            val key = "${section.meal.id}/$i"
            key to (renames[key]?.let { RecipeGrocery.rename(c, it, products) } ?: c)
        }
    }
    val all = sections.flatMap { it.second }
    fun selected(key: String, c: GroceryCandidate) = choices[key] ?: c.selectedByDefault
    val chosen = all.filter { (key, c) -> selected(key, c) }.map { it.second }
    val count = RecipeGrocery.merge(chosen).size
    val sheet = rememberFormSheet()
    editing?.let { key ->
        all.firstOrNull { it.first == key }?.second?.let { candidate ->
            RenameDialog(
                candidate = candidate,
                products = products,
                onSave = { name ->
                    renames[key] = name
                    choices[key] = true
                    editing = null
                },
                onDismiss = { editing = null },
            )
        }
    }
    SpoilNotSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet.state,
        contentWindowInsets = sheet.contentWindowInsets,
        modifier = sheet.modifier.testTag("sheet_week_grocery"),
    ) {
        Column(Modifier.padding(horizontal = SheetMargin).padding(top = 4.dp, bottom = 16.dp)) {
            SheetTitle(stringResource(R.string.plan_shop_title))
            ListChips(state.lists, state.listId, onChooseList)
            if (!state.loading && availableDays.size > 1) {
                Text(
                    stringResource(R.string.plan_shop_days_label),
                    style = SpoilNotText.RowSupporting,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    availableDays.forEach { day ->
                        val iso = day.toString()
                        val included = iso !in excludedDays
                        SpoilNotChoiceChip(
                            text = "${shortWeekday(day)} ${day.dayOfMonth}",
                            selected = included,
                            onClick = {
                                if (included) excludedDays += iso else excludedDays -= iso
                            },
                            modifier = Modifier.testTag("plan_shop_day_$iso"),
                        )
                    }
                }
            }
            when {
                state.loading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                state.sections.isEmpty() -> Text(
                    stringResource(R.string.plan_shop_none),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 16.dp),
                )

                sections.isEmpty() -> Text(
                    stringResource(R.string.plan_shop_no_days),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 16.dp),
                )

                else -> {
                    SelectAllRow(
                        all = all.all { (key, c) -> selected(key, c) },
                        onAll = { chosenAll -> all.forEach { (key, _) -> choices[key] = chosenAll } },
                    )
                    LazyColumn(
                        Modifier.weight(1f, fill = false).heightIn(max = 480.dp),
                        verticalArrangement = Arrangement.spacedBy(ListGroupGap),
                    ) {
                        sections.forEach { (section, lines) ->
                            // Each meal's lines are a group under its recipe and when (DESIGN 19.5).
                            item(key = section.meal.id) {
                                Column(
                                    Modifier.padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        section.recipe.content.title,
                                        style = SpoilNotText.GroupHeading,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.semantics { heading() },
                                    )
                                    Text(
                                        mealWhen(section.meal.slot, section.meal.date, section.meal.servings),
                                        style = SpoilNotText.RowSupporting,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            itemsIndexed(lines, key = { _, (key, _) -> key }) { index, (key, candidate) ->
                                CandidateRow(
                                    candidate,
                                    selected(key, candidate),
                                    onChange = { choices[key] = it },
                                    onEdit = { editing = key },
                                    position = segmentPosition(index, lines.size),
                                )
                            }
                        }
                    }
                }
            }
            PrimaryButton(
                // A button for nothing says what to do instead (after v1, UX-18: it read "Add 0 items").
                text = if (count > 0) {
                    pluralStringResource(R.plurals.recipe_add_items, count, count)
                } else {
                    stringResource(R.string.recipe_add_none)
                },
                enabled = count > 0,
                onClick = { if (count > 0) onAdd(chosen) },
                modifier = Modifier.padding(top = 16.dp).testTag("plan_add_items"),
            )
        }
    }
}

/** "Dinner · Thursday, Oct 29 · 4 servings". */
@Composable
private fun mealWhen(slot: MealSlot, date: LocalDate, servings: Int?) = listOfNotNull(
    stringResource(R.string.plan_add_title, slotLabel(slot), dayTitle(date)),
    servings?.let { pluralStringResource(R.plurals.plan_servings, it, it) },
).joinToString(" · ")

private val booleanMapSaver = listSaver<SnapshotStateMap<String, Boolean>, Any>(
    save = { map -> map.entries.flatMap { listOf(it.key, it.value) } },
    restore = { flat ->
        mutableStateMapOf<String, Boolean>().apply {
            for (i in flat.indices step 2) put(flat[i] as String, flat[i + 1] as Boolean)
        }
    },
)

private val stringMapSaver = listSaver<SnapshotStateMap<String, String>, String>(
    save = { map -> map.entries.flatMap { listOf(it.key, it.value) } },
    restore = { flat ->
        mutableStateMapOf<String, String>().apply {
            for (i in flat.indices step 2) put(flat[i], flat[i + 1])
        }
    },
)

private val stringListSaver = listSaver<SnapshotStateList<String>, String>(
    save = { it.toList() },
    restore = { list -> mutableStateListOf<String>().apply { addAll(list) } },
)
