package com.parcha.spoilnot.feature.plan.data

import com.google.firebase.firestore.DocumentSnapshot
import com.parcha.spoilnot.core.firebase.FirestoreProvider
import com.parcha.spoilnot.core.firebase.SyncLog
import com.parcha.spoilnot.core.firebase.instant
import com.parcha.spoilnot.core.firebase.liveDocuments
import com.parcha.spoilnot.core.firebase.long
import com.parcha.spoilnot.core.firebase.mapEach
import com.parcha.spoilnot.core.firebase.retryAfterOwnWrites
import com.parcha.spoilnot.core.firebase.snapshotFlow
import com.parcha.spoilnot.core.firebase.string
import com.parcha.spoilnot.core.firebase.strings
import com.parcha.spoilnot.core.write.ReadCaps
import com.parcha.spoilnot.core.write.capTo
import com.parcha.spoilnot.feature.pantry.domain.NaturalOrder
import com.parcha.spoilnot.feature.plan.domain.MealPlanData
import com.parcha.spoilnot.feature.plan.domain.MealPlanLimits
import com.parcha.spoilnot.feature.plan.domain.MealPlanRepository
import com.parcha.spoilnot.feature.plan.domain.MealSlot
import com.parcha.spoilnot.feature.plan.domain.MealTemplate
import com.parcha.spoilnot.feature.plan.domain.MealTemplateEntry
import com.parcha.spoilnot.feature.plan.domain.PlannedMeal
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreMealPlanRepository @Inject constructor(
    private val firestore: FirestoreProvider,
    private val syncLog: SyncLog,
) : MealPlanRepository {
    // Changes-only, limited to the dates on screen (DESIGN 9.8): a week seen for the first time is read in full,
    // then only what changed. Dates are 'YYYY-MM-DD' strings, so a string range is a date range.
    override fun observe(householdId: String, from: LocalDate, to: LocalDate): Flow<MealPlanData> = firestore.instance
        .flatMapLatest { db ->
            val meals = db.collection(meals(householdId))
            val window = meals.whereGreaterThanOrEqualTo("date", from.toString())
                .whereLessThanOrEqualTo("date", to.toString())
            meals.liveDocuments(db, syncLog, scope = window, key = "${meals.path}?date=$from..$to")
        }
        .map { live -> MealPlanData(live.documents.mapEach { it.toMeal() }, live.fromCache) }
        .distinctUntilChanged()

    override fun observeTemplates(householdId: String): Flow<List<MealTemplate>> = firestore.instance
        .flatMapLatest { db -> db.collection(templates(householdId)).snapshotFlow().retryAfterOwnWrites(db) }
        .map { snap ->
            snap.documents.mapEach { it.toTemplate() }.sortedWith(compareBy(NaturalOrder) { it.name })
        }
        .distinctUntilChanged()

    internal companion object {
        fun meals(hid: String) = "households/$hid/meals"

        fun templates(hid: String) = "households/$hid/mealTemplates"

        fun DocumentSnapshot.toTemplate(): MealTemplate? {
            val name = string("name")?.trim()?.takeIf { it.isNotEmpty() }?.capTo(MealPlanLimits.TEMPLATE_NAME)
                ?: return null
            val rawMeals = (get("meals") as? List<*>)?.mapNotNull { entry ->
                val map = entry as? Map<*, *> ?: return@mapNotNull null
                val offset = (map["dayOffset"] as? Number)?.toInt()?.takeIf { it in 0..6 } ?: return@mapNotNull null
                val slot = MealSlot.fromWire(map["slot"] as? String) ?: return@mapNotNull null
                val title = (map["title"] as? String)?.trim()?.takeIf { it.isNotEmpty() }?.capTo(ReadCaps.MEAL_TITLE)
                    ?: return@mapNotNull null
                val recipeId = (map["recipeId"] as? String)?.takeIf { it.isNotBlank() }
                val servings = (map["servings"] as? Number)?.toInt()
                    ?.takeIf { it in MealPlanLimits.MIN_SERVINGS..MealPlanLimits.MAX_SERVINGS }
                val cooks = (map["cooks"] as? List<*>)?.filterIsInstance<String>().orEmpty()
                    .take(MealPlanLimits.MAX_COOKS)
                val note = (map["note"] as? String)?.trim()?.take(MealPlanLimits.NOTE)?.ifEmpty { null }
                MealTemplateEntry(offset, slot, recipeId, title, servings, cooks, note)
            }.orEmpty()
            if (rawMeals.isEmpty()) return null
            return MealTemplate(
                id = id,
                name = name,
                meals = rawMeals,
                createdAt = instant("createdAt"),
                createdBy = string("createdBy"),
            )
        }

        // New fields are optional on read with defaults (DESIGN 8.1); a meal with no valid date or slot is skipped.
        fun DocumentSnapshot.toMeal(): PlannedMeal? {
            val date = string("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
            val slot = MealSlot.fromWire(string("slot")) ?: return null
            return PlannedMeal(
                id = id,
                date = date,
                slot = slot,
                position = long("position") ?: 0L,
                recipeId = string("recipeId"),
                title = string("title").orEmpty().capTo(ReadCaps.MEAL_TITLE),
                servings = long("servings")?.toInt(),
                cooks = strings("cooks"),
                note = string("note"),
                // A Cooked made offline (a pending server time) counts at once (DESIGN 5.9), so it can't be pressed twice.
                cookedAt = instant("cookedAt"),
                cookedBy = string("cookedBy"),
                createdAt = instant("createdAt"),
                createdBy = string("createdBy"),
                pendingSync = metadata.hasPendingWrites(),
            )
        }
    }
}
