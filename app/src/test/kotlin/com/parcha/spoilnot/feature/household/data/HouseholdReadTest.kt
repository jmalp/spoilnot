package com.parcha.spoilnot.feature.household.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.parcha.spoilnot.core.firebase.fakeSnapshot
import com.parcha.spoilnot.feature.household.data.FirestoreHouseholdRepository.Companion.toHousehold
import com.parcha.spoilnot.feature.household.data.FirestoreHouseholdRepository.Companion.toInviteCode
import com.parcha.spoilnot.feature.household.data.FirestoreHouseholdRepository.Companion.toJoinRequest
import com.parcha.spoilnot.feature.household.data.FirestoreHouseholdRepository.Companion.toMember
import com.parcha.spoilnot.feature.household.domain.StoreVisit
import io.mockk.every
import io.mockk.mockk
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HouseholdReadTest {
    private val long = "N".repeat(10_000)

    private val since = Timestamp(Instant.parse("2026-12-23T10:00:00Z"))

    private fun atStore(value: Any?) =
        fakeSnapshot("u1", mapOf("displayName" to "Sam", "role" to "member", "atStore" to value)).toMember().atStore

    @Test
    fun `a member's store is the list and since when`() {
        assertEquals(StoreVisit("g1", since.toInstant()), atStore(mapOf("listId" to "g1", "since" to since)))
        assertNull(atStore(null))
        assertNull(fakeSnapshot("u1", mapOf("displayName" to "Sam")).toMember().atStore)
    }

    @Test
    fun `this phone's own visit reads at once, before the server has set its time`() {
        val pending = mapOf("atStore" to mapOf("listId" to "g1", "since" to null))
        val estimated = mockk<DocumentSnapshot>(relaxed = true) {
            every { this@mockk.id } returns "u1"
            every { this@mockk.get(any<String>()) } answers { pending[firstArg<String>()] }
            every { this@mockk.get("atStore", ServerTimestampBehavior.ESTIMATE) } returns
                mapOf("listId" to "g1", "since" to since)
        }
        assertEquals(StoreVisit("g1", since.toInstant()), estimated.toMember().atStore)
    }

    @Test
    fun `people's names are cut to 40 characters and household names to 60`() {
        assertEquals(
            "N".repeat(40),
            fakeSnapshot("u1", mapOf("displayName" to long, "role" to "member")).toMember().displayName,
        )
        assertEquals(
            "N".repeat(40),
            fakeSnapshot("u2", mapOf("displayName" to long, "status" to "pending")).toJoinRequest()?.displayName,
        )
        assertEquals("N".repeat(60), fakeSnapshot("h1", mapOf("name" to long)).toHousehold().name)
        assertEquals(
            "N".repeat(60),
            fakeSnapshot("ABCDE23456", mapOf("householdName" to long)).toInviteCode().householdName,
        )
    }
}
