package com.parcha.spoilnot.core.navigation

import com.parcha.spoilnot.feature.grocery.domain.SharedGroceryText
import com.parcha.spoilnot.feature.pantry.domain.PantryFilter
import java.net.URLDecoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where a notification tap or a share from another app should land (DESIGN 10.2, 11.1). */
sealed interface DeepLink {
    /**
     * The Pantry tab with a filter: a digest opens Needs attention, Home's card too. The path keeps its old name
     * (`/pantry?filter=expiring`), so released builds, which open Expiring soon, still understand it (after v1, R8).
     */
    data class Pantry(val filter: PantryFilter, val batchId: String? = null, val openAdd: Boolean = false) : DeepLink

    /**
     * The Groceries tab: launcher shortcut `/groceries`, geofence store arrival (`/groceries?store=<id>&inStore=1`),
     * exit-store unpack (`/groceries?store=<id>&checkout=1`), or shared/quick-add items (`/groceries?add=milk,eggs`).
     */
    data class Groceries(
        val listId: String? = null,
        val inStore: Boolean = false,
        val openCheckout: Boolean = false,
        val quickAddItems: List<String> = emptyList(),
    ) : DeepLink

    /** The Plan tab: a digest with only today's meals (`/plan`, after v1, DESIGN 5.9). */
    data object Plan : DeepLink

    /** A link shared from another app; null when the shared text had none. */
    data class ImportRecipe(val url: String?) : DeepLink

    /** An invite link (`?join=CODE`) tapped to join a household. */
    data class JoinHousehold(val code: String) : DeepLink

    companion object {
        const val EXTRA_ROUTE = "route"
        const val PANTRY_EXPIRING = "/pantry?filter=expiring"
        const val PANTRY_ADD = "/pantry/add"
        const val GROCERIES = "/groceries"
        const val PLAN = "/plan"

        fun groceriesRoute(listId: String, inStore: Boolean = false, openCheckout: Boolean = false): String {
            val params = buildList {
                add("store=$listId")
                if (inStore) add("inStore=1")
                if (openCheckout) add("checkout=1")
            }
            return "$GROCERIES?${params.joinToString("&")}"
        }

        fun parse(route: String?): DeepLink? = when {
            route == PANTRY_EXPIRING -> Pantry(PantryFilter.NeedsAttention)

            route == PANTRY_ADD -> Pantry(PantryFilter.All, openAdd = true)

            route == GROCERIES -> Groceries()

            route != null && route.startsWith("$GROCERIES?") -> parseGroceriesQuery(route.substringAfter('?'))

            route == PLAN -> Plan

            route != null && route.contains("join=") -> {
                val code = route.substringAfter("join=").substringBefore('&').trim()
                if (code.isNotEmpty()) JoinHousehold(code) else null
            }

            else -> null
        }

        private fun parseGroceriesQuery(query: String): Groceries {
            val params = query.split('&')
                .mapNotNull { part ->
                    val eq = part.indexOf('=')
                    if (eq <= 0) {
                        null
                    } else {
                        part.substring(0, eq) to decode(part.substring(eq + 1))
                    }
                }
                .toMap()
            val listId = params["store"]?.trim()?.takeIf { it.isNotEmpty() }
            val inStore = params["inStore"] == "1" || params["inStore"].equals("true", ignoreCase = true)
            val openCheckout = params["checkout"] == "1" || params["checkout"].equals("true", ignoreCase = true)
            val addRaw = params["add"]
            val items = if (addRaw.isNullOrBlank()) emptyList() else SharedGroceryText.parse(addRaw)
            return Groceries(listId = listId, inStore = inStore, openCheckout = openCheckout, quickAddItems = items)
        }

        private fun decode(value: String): String =
            runCatching { URLDecoder.decode(value, Charsets.UTF_8.name()) }.getOrDefault(value)
    }
}

/**
 * Holds a deep link for its two consumers: the app shell, which shows the right tab ([navigation]), and the screen
 * that applies it, such as the Pantry filter ([pending]). Each consumes its own copy, so neither can miss it.
 */
@Singleton
class DeepLinkRouter @Inject constructor() {
    private val _pending = MutableStateFlow<DeepLink?>(null)
    val pending: StateFlow<DeepLink?> = _pending.asStateFlow()

    private val _navigation = MutableStateFlow<DeepLink?>(null)
    val navigation: StateFlow<DeepLink?> = _navigation.asStateFlow()

    fun open(link: DeepLink?) {
        if (link == null) return
        _pending.value = link
        _navigation.value = link
    }

    fun consume(link: DeepLink) {
        _pending.compareAndSet(link, null)
    }

    fun consumeNavigation(link: DeepLink) {
        _navigation.compareAndSet(link, null)
    }
}
