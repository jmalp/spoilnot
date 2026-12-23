package com.parcha.spoilnot.feature.settings.domain

import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class ExportFormatTest {
    private val created = Instant.parse("2026-10-17T12:00:00Z")

    @Test
    fun `products, stock, lists with their items, recipes and stats, with times as ISO strings`() {
        val data = ExportData(
            household = ExportDoc("h1", mapOf("name" to "Home", "createdAt" to created)),
            members = listOf(ExportDoc("u1", mapOf("displayName" to "Sam", "role" to "owner"))),
            products = listOf(
                ExportDoc("p1", mapOf("name" to "Milk", "minQuantity" to 2.0, "recentShelfLifeDays" to listOf(5L, 7L))),
            ),
            stock = listOf(
                ExportDoc(
                    "s1",
                    mapOf(
                        "productId" to "p1",
                        "quantity" to 1.5,
                        "expiryDate" to "2026-10-20",
                        "note" to null,
                    ),
                ),
            ),
            groceryLists = listOf(
                ExportDoc("g1", mapOf("name" to "Groceries")) to
                    listOf(ExportDoc("i1", mapOf("name" to "Eggs", "checked" to false))),
            ),
            recipes = listOf(
                ExportDoc(
                    "r1",
                    mapOf(
                        "title" to "Pie",
                        "ingredients" to listOf(mapOf("raw" to "1 cup flour", "qty" to 1.0)),
                    ),
                ),
            ),
            stats = listOf(ExportDoc("2026-10", mapOf("used" to 4L, "thrownByDay" to mapOf("3" to 1L)))),
            meals = listOf(ExportDoc("m1", mapOf("date" to "2026-10-29", "slot" to "dinner", "cooks" to listOf("u1")))),
        )
        val json = Json.parseToJsonElement(ExportFormat.write(data, created, "1.0.0 (5)")).jsonObject
        assertEquals("spoilnot-export", json["format"]!!.jsonPrimitive.content)
        assertEquals("2026-10-17T12:00:00Z", json["exportedAt"]!!.jsonPrimitive.content)
        assertEquals("2026-10-17T12:00:00Z", json["household"]!!.jsonObject["createdAt"]!!.jsonPrimitive.content)
        assertEquals("Milk", json["products"]!!.jsonArray[0].jsonObject["name"]!!.jsonPrimitive.content)
        assertEquals("1.5", json["stock"]!!.jsonArray[0].jsonObject["quantity"]!!.jsonPrimitive.content)
        assertEquals("null", json["stock"]!!.jsonArray[0].jsonObject["note"].toString())
        val list = json["groceryLists"]!!.jsonArray[0].jsonObject
        assertEquals("Eggs", list["items"]!!.jsonArray[0].jsonObject["name"]!!.jsonPrimitive.content)
        val ingredient = json["recipes"]!!.jsonArray[0].jsonObject["ingredients"]!!.jsonArray[0].jsonObject
        assertEquals("1 cup flour", ingredient["raw"]!!.jsonPrimitive.content)
        val month = json["stats"]!!.jsonArray[0].jsonObject
        assertEquals("2026-10", month["id"]!!.jsonPrimitive.content)
        assertEquals("4", month["used"]!!.jsonPrimitive.content)
        val meal = json["meals"]!!.jsonArray[0].jsonObject
        assertEquals("dinner", meal["slot"]!!.jsonPrimitive.content)
        assertEquals("u1", meal["cooks"]!!.jsonArray[0].jsonPrimitive.content)
    }

    @Test
    fun `the person's profile and the activity log, when read`() {
        val empty = ExportData(null, emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        val none = Json.parseToJsonElement(ExportFormat.write(empty, created, "1.0.0 (5)")).jsonObject
        assertEquals("null", none["profile"].toString())
        assertEquals(0, none["activity"]!!.jsonArray.size)

        val data = empty.copy(
            profile = ExportDoc("u1", mapOf("displayName" to "Sam", "units" to "metric", "createdAt" to created)),
            activity = listOf(
                ExportDoc(
                    "a1",
                    mapOf(
                        "type" to "stock_added",
                        "params" to mapOf("name" to "Milk"),
                        "createdAt" to created,
                    ),
                ),
            ),
        )
        val json = Json.parseToJsonElement(ExportFormat.write(data, created, "1.0.0 (5)")).jsonObject
        val profile = json["profile"]!!.jsonObject
        assertEquals("u1", profile["id"]!!.jsonPrimitive.content)
        assertEquals("metric", profile["units"]!!.jsonPrimitive.content)
        assertEquals("2026-10-17T12:00:00Z", profile["createdAt"]!!.jsonPrimitive.content)
        val event = json["activity"]!!.jsonArray[0].jsonObject
        assertEquals("stock_added", event["type"]!!.jsonPrimitive.content)
        assertEquals("Milk", event["params"]!!.jsonObject["name"]!!.jsonPrimitive.content)
    }

    @Test
    fun `the store someone is at is left out`() {
        val visit = mapOf("listId" to "g1", "since" to created)
        val member = ExportDoc("u1", mapOf("displayName" to "Sam", "role" to "owner", "atStore" to visit))
        val data = ExportData(null, listOf(member), emptyList(), emptyList(), emptyList(), emptyList())
        val json = Json.parseToJsonElement(ExportFormat.write(data, created, "1.0.0 (5)")).jsonObject
        assertEquals(setOf("id", "displayName", "role"), json["members"]!!.jsonArray[0].jsonObject.keys)
    }

    @Test
    fun `file name carries the date`() {
        assertEquals("spoilnot-export-2026-10-17.json", ExportFormat.fileName(LocalDate.of(2026, 10, 17)))
    }
}
