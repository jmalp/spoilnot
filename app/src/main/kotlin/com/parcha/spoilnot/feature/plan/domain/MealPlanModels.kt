package com.parcha.spoilnot.feature.plan.domain

import com.parcha.spoilnot.core.write.HouseholdChange
import com.parcha.spoilnot.feature.recipes.domain.RecipeLimits
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** The meal slots of a day (DESIGN 5.9), in the order they are shown. */
enum class MealSlot(val wire: String) {
    Breakfast("breakfast"),
    Lunch("lunch"),
    Dinner("dinner"),
    ;

    companion object {
        fun fromWire(value: String?) = entries.firstOrNull { it.wire == value }
    }
}

/**
 * households/{hid}/meals/{id} (DESIGN 5.9, 8.2): one planned meal. [recipeId] is null for a meal without a recipe
 * ("Leftovers"); [title] is the recipe's title when it was planned, so a deleted recipe still has a name. [cooks]
 * are member uids. [position] orders meals within a slot.
 */
data class PlannedMeal(
    val id: String,
    val date: LocalDate,
    val slot: MealSlot,
    val position: Long,
    val recipeId: String?,
    val title: String,
    val servings: Int?,
    val cooks: List<String>,
    val note: String?,
    val cookedAt: Instant? = null,
    val cookedBy: String? = null,
    val createdAt: Instant? = null,
    val createdBy: String? = null,
    val pendingSync: Boolean = false,
)

/** One meal entry stored inside a reusable [MealTemplate]. */
data class MealTemplateEntry(
    /** Day index within the week (0..6 from weekStart). */
    val dayOffset: Int,
    val slot: MealSlot,
    val recipeId: String?,
    val title: String,
    val servings: Int?,
    val cooks: List<String> = emptyList(),
    val note: String? = null,
)

/** households/{hid}/mealTemplates/{id}: a named reusable week of planned meals. */
data class MealTemplate(
    val id: String,
    val name: String,
    val meals: List<MealTemplateEntry>,
    val createdAt: Instant? = null,
    val createdBy: String? = null,
)

/** One write in a meal plan, applied by the HouseholdWriter. */
sealed interface MealPlanChange : HouseholdChange {
    data class Create(val meal: PlannedMeal) : MealPlanChange

    /** Puts a removed meal back under its old id (Undo). */
    data class Restore(val meal: PlannedMeal) : MealPlanChange

    data class Update(val mealId: String, val servings: Int?, val cooks: List<String>, val note: String?) :
        MealPlanChange

    /** A tombstone, so other phones' changes-only listeners see it go (DESIGN 9.8). */
    data class Delete(val mealId: String) : MealPlanChange

    /** To another day or slot, after the meals there (DESIGN 5.9). */
    data class Move(val mealId: String, val date: LocalDate, val slot: MealSlot, val position: Long) : MealPlanChange

    /** Marks a meal cooked by the actor now (server time), or not cooked again (DESIGN 5.9). */
    data class SetCooked(val mealId: String, val cooked: Boolean) : MealPlanChange

    /** Saves (or restores on Undo) a household meal week template. */
    data class SaveTemplate(val template: MealTemplate) : MealPlanChange

    /** Deletes a household meal week template. */
    data class DeleteTemplate(val templateId: String) : MealPlanChange
}

/** Meals in a date range, and whether the server has confirmed them yet. */
data class MealPlanData(val meals: List<PlannedMeal>, val fromCache: Boolean)

interface MealPlanRepository {
    /** Planned meals from [from] to [to] inclusive (changes-only, DESIGN 9.8). */
    fun observe(householdId: String, from: LocalDate, to: LocalDate): Flow<MealPlanData>

    /** Saved meal week templates for [householdId]; collected only while the Templates sheet is open. */
    fun observeTemplates(householdId: String): Flow<List<MealTemplate>> = flowOf(emptyList())
}

/** DESIGN 5.9 limits, also enforced by the security rules. */
object MealPlanLimits {
    const val TITLE = 120
    const val NOTE = 200
    const val MAX_COOKS = 20
    const val MIN_SERVINGS = 1
    const val TEMPLATE_NAME = 60
    const val MAX_TEMPLATE_MEALS = 40

    /**
     * As many as a recipe can make (after v1, LOGIC-13), so a recipe for 120 is planned at full size; the stepper
     * stops at `Scaling.maxServings`.
     */
    const val MAX_SERVINGS = RecipeLimits.MAX_SERVINGS

    /** Past meals are kept this long, then the daily job deletes them. */
    const val KEEP_DAYS = 28L
}
