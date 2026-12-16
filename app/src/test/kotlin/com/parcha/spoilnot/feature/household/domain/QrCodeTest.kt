package com.parcha.spoilnot.feature.household.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeTest {
    @Test
    fun `encodes short text as Version 1 with finder and timing patterns`() {
        val qr = QrCode.encode("HELLO")
        assertEquals(21, qr.size)
        assertTrue(qr.isDark(0, 0))
        assertTrue(qr.isDark(3, 3))
        assertFalse(qr.isDark(1, 1))
        assertFalse(qr.isDark(7, 0))
        assertTrue(qr.isDark(qr.size - 8, 8))
        assertTrue(qr.isDark(6, 8))
        assertFalse(qr.isDark(6, 9))
        assertTrue(qr.isDark(6, 10))
    }

    @Test
    fun `encodes full invite URL cleanly as Version 3`() {
        val qr = QrCode.encode("https://spoilnot-prod.web.app/?join=ABCDE23456")
        assertEquals(29, qr.size)
        assertTrue(qr.isDark(22, 22))
        assertFalse(qr.isDark(21, 22))
        assertTrue(qr.isDark(20, 22))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects text beyond Version 5 capacity`() {
        QrCode.encode("x".repeat(120))
    }
}
