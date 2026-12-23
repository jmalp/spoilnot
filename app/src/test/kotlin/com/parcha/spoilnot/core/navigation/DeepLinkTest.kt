package com.parcha.spoilnot.core.navigation

import com.parcha.spoilnot.feature.pantry.domain.PantryFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeepLinkTest {
    @Test
    fun `digest, shortcut, and invite routes parse cleanly`() {
        // The path keeps its old name, which released builds still read as Expiring soon (after v1, R8).
        assertEquals(DeepLink.Pantry(PantryFilter.NeedsAttention), DeepLink.parse("/pantry?filter=expiring"))
        assertEquals(DeepLink.Pantry(PantryFilter.All, openAdd = true), DeepLink.parse("/pantry/add"))
        assertEquals(DeepLink.Groceries(), DeepLink.parse("/groceries"))
        assertEquals(
            DeepLink.Groceries(listId = "costco", inStore = true),
            DeepLink.parse("/groceries?store=costco&inStore=1"),
        )
        assertEquals(
            DeepLink.Groceries(listId = "costco", openCheckout = true),
            DeepLink.parse("/groceries?store=costco&checkout=1"),
        )
        // What the arrival notification opens, which starts store mode there.
        assertEquals(
            DeepLink.Groceries(listId = "costco", inStore = true),
            DeepLink.parse(DeepLink.groceriesRoute("costco", inStore = true)),
        )
        assertEquals(
            DeepLink.Groceries(quickAddItems = listOf("milk", "eggs")),
            DeepLink.parse("/groceries?add=milk%2C+eggs"),
        )
        assertEquals(DeepLink.Plan, DeepLink.parse("/plan"))
        assertEquals(DeepLink.JoinHousehold("ABCDE23456"), DeepLink.parse("/?join=ABCDE23456"))
        assertNull(DeepLink.parse("/somewhere-else"))
        assertNull(DeepLink.parse(null))
    }
}
