package com.parcha.spoilnot.feature.home.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.LabelChip
import com.parcha.spoilnot.core.designsystem.component.ListGroupGap
import com.parcha.spoilnot.core.designsystem.component.ListSegment
import com.parcha.spoilnot.core.designsystem.component.ListSegmentMinHeightOneLine
import com.parcha.spoilnot.core.designsystem.component.LocalIsExpanded
import com.parcha.spoilnot.core.designsystem.component.NameWithTrailing
import com.parcha.spoilnot.core.designsystem.component.SegmentPosition
import com.parcha.spoilnot.core.designsystem.component.isLargeText
import com.parcha.spoilnot.core.designsystem.component.segmentPosition
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.feature.household.domain.Member
import com.parcha.spoilnot.feature.pantry.domain.StockBatch
import com.parcha.spoilnot.feature.plan.domain.MealSlot
import com.parcha.spoilnot.feature.plan.domain.PlannedMeal
import com.parcha.spoilnot.feature.plan.domain.ThawHint
import com.parcha.spoilnot.feature.plan.ui.cookNames
import com.parcha.spoilnot.feature.plan.ui.slotLabel
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.RecipeStockMatch
import com.parcha.spoilnot.feature.recipes.ui.durationText

/** Tonight's recipe, when the planned meal has one, and what the card says about it. */
data class TonightRecipe(val recipe: Recipe, val match: RecipeStockMatch?, val expiringName: String?)

/**
 * Tonight (DESIGN 5.9, 20.8): today's dinner, or its last other meal, with who cooks, *Cook now* and *View recipe*.
 * With nothing planned it offers to plan. What to thaw for tomorrow is here too, and in a wide window the day's other
 * meals.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TonightCard(
    meals: List<PlannedMeal>,
    recipe: TonightRecipe?,
    thawHints: List<ThawHint>,
    members: List<Member>,
    myUid: String,
    navigation: HomeNavigation,
    onMoveToFridge: (StockBatch) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val featured = meals.firstOrNull { it.slot == MealSlot.Dinner } ?: meals.lastOrNull()
    ColorCard(colors.tertiaryContainer, colors.onTertiaryContainer, Modifier.testTag("card_home_today")) {
        Eyebrow(featured?.slot ?: MealSlot.Dinner, featured?.let { cookNames(it.cooks, members, myUid) }.orEmpty())
        if (featured == null) {
            NothingPlanned(onPlan = navigation.addMeal)
        } else {
            FeaturedMeal(featured, recipe, navigation)
        }
        val others = if (LocalIsExpanded.current) meals.filter { it.id != featured?.id } else emptyList()
        if (others.isNotEmpty()) {
            Column(
                Modifier.padding(top = 8.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(ListGroupGap),
            ) {
                others.forEachIndexed { index, meal ->
                    OtherMealRow(meal, cookNames(meal.cooks, members, myUid), segmentPosition(index, others.size)) {
                        meal.recipeId?.let(navigation.openRecipe) ?: navigation.openPlan()
                    }
                }
            }
        }
        if (thawHints.isNotEmpty()) {
            Column(
                Modifier.padding(top = 8.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(ListGroupGap),
            ) {
                thawHints.forEachIndexed { index, hint ->
                    ThawRow(hint, segmentPosition(index, thawHints.size)) { onMoveToFridge(hint.batch) }
                }
            }
        }
    }
}

/** "Tonight · Dinner" with the cooks as chips at the end, or under it when they don't fit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Eyebrow(slot: MealSlot, cooks: List<String>) {
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.heightIn(min = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Restaurant, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                if (slot == MealSlot.Dinner) {
                    stringResource(R.string.home_tonight_dinner)
                } else {
                    stringResource(R.string.home_today_featured, slotLabel(slot))
                },
                style = SpoilNotText.RowSupporting,
                modifier = Modifier.semantics { heading() },
            )
        }
        if (cooks.isNotEmpty()) {
            val description = stringResource(R.string.home_today_cooking, cooks.joinToString())
            FlowRow(
                Modifier.clearAndSetSemantics { contentDescription = description },
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) { cooks.forEach { CookChip(it) } }
        }
    }
}

/** A cook's name on the row color, which stands out from the card as a [LabelChip]'s own color doesn't. */
@Composable
private fun CookChip(name: String) {
    Box(
        Modifier
            .heightIn(min = 24.dp)
            .background(SpoilNotSurfaces.current.nestedRow, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) { Text(name, style = SpoilNotText.ChipLabel, color = MaterialTheme.colorScheme.onSurface) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeaturedMeal(meal: PlannedMeal, tonight: TonightRecipe?, navigation: HomeNavigation) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(SpoilNotCorners.GroupInner))
            .clickable { meal.recipeId?.let(navigation.openRecipe) ?: navigation.openPlan() }
            .padding(vertical = 4.dp)
            .testTag("home_today_meal"),
    ) {
        Text(meal.title, style = SpoilNotText.SectionTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val about = tonight?.let { tonightAbout(it) }.orEmpty()
        when {
            meal.cookedAt != null -> CookedLine(meal.slot)
            about.isNotEmpty() -> Text(about, style = SpoilNotText.RowSupporting)
        }
    }
    val recipeId = meal.recipeId ?: return
    // Large text makes the buttons fill their 48 dp targets, so one under the other needs a gap of its own.
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(if (isLargeText()) 8.dp else 0.dp),
    ) {
        if (meal.cookedAt == null) {
            Button(
                onClick = { navigation.openCookMode(recipeId) },
                contentPadding = PaddingValues(start = 16.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.home_cook_now), style = SpoilNotText.ButtonMedium)
            }
        }
        Button(
            onClick = { navigation.openRecipe(recipeId) },
            colors = ButtonDefaults.buttonColors(
                containerColor = SpoilNotSurfaces.current.nestedRow,
                contentColor = MaterialTheme.colorScheme.primary,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        ) { Text(stringResource(R.string.home_view_recipe), style = SpoilNotText.ButtonMedium) }
    }
}

/** "30 min · Uses Milk · 5/8 stocked". */
@Composable
private fun tonightAbout(tonight: TonightRecipe): String {
    val content = tonight.recipe.content
    val minutes = content.totalMinutes
        ?: ((content.prepMinutes ?: 0) + (content.cookMinutes ?: 0)).takeIf { it > 0 }
    return listOfNotNull(
        durationText(minutes),
        tonight.expiringName?.let { stringResource(R.string.home_tonight_uses, it) },
        tonight.match?.takeIf { it.total > 0 }?.let {
            stringResource(R.string.home_tonight_stocked, it.matched, it.total)
        },
    ).joinToString(" · ")
}

@Composable
private fun CookedLine(slot: MealSlot) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(
            stringResource(if (slot == MealSlot.Dinner) R.string.home_tonight_cooked else R.string.plan_cooked),
            style = SpoilNotText.RowSupporting,
        )
    }
}

@Composable
private fun NothingPlanned(onPlan: () -> Unit) {
    Text(
        stringResource(R.string.home_tonight_none),
        style = SpoilNotText.SectionTitle,
        modifier = Modifier.padding(top = 4.dp),
    )
    Text(
        stringResource(R.string.home_tonight_none_body),
        style = SpoilNotText.RowSupporting,
        modifier = Modifier.padding(bottom = if (isLargeText()) 8.dp else 4.dp),
    )
    Button(onClick = onPlan, modifier = Modifier.testTag("home_plan_tonight")) {
        Text(stringResource(R.string.tab_plan), style = SpoilNotText.ButtonMedium)
    }
}

/** Another meal of today, in a wide window: "Breakfast: Porridge, cooking: You, Cooked". */
@Composable
private fun OtherMealRow(meal: PlannedMeal, cooks: List<String>, position: SegmentPosition, onClick: () -> Unit) {
    val details = listOfNotNull(
        cooks.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.home_today_cooking, it.joinToString()) },
        meal.cookedAt?.let { stringResource(R.string.plan_cooked) },
    )
    val name = stringResource(R.string.home_today_meal_description, slotLabel(meal.slot), meal.title)
    ListSegment(
        position = position,
        onClick = onClick,
        color = SpoilNotSurfaces.current.nestedRow,
        outerCorner = SpoilNotCorners.NestedOuter,
        minHeight = ListSegmentMinHeightOneLine,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = SpoilNotText.RowTitle)
            if (details.isNotEmpty()) {
                Text(
                    details.joinToString(" · "),
                    style = SpoilNotText.RowSupporting,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** "Thaw Chicken for tomorrow's Curry", with Move to Fridge under it at large text. */
@Composable
private fun ThawRow(hint: ThawHint, position: SegmentPosition, onMoveToFridge: () -> Unit) {
    ListSegment(
        position = position,
        color = SpoilNotSurfaces.current.nestedRow,
        outerCorner = SpoilNotCorners.NestedOuter,
        minHeight = ListSegmentMinHeightOneLine,
        contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        modifier = Modifier.testTag("home_thaw_${hint.product.id}"),
    ) {
        Icon(Icons.Rounded.AcUnit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        NameWithTrailing(
            name = {
                Text(
                    stringResource(R.string.home_thaw_hint, hint.product.name, hint.mealTitle),
                    style = SpoilNotText.RowSupporting,
                    modifier = it,
                )
            },
            trailing = {
                TextButton(
                    onClick = onMoveToFridge,
                    modifier = Modifier.testTag("home_thaw_move_${hint.product.id}"),
                ) { Text(stringResource(R.string.home_thaw_move_fridge), style = SpoilNotText.ButtonMedium) }
            },
        )
    }
}
