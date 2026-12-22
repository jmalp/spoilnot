package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** A group's rows take their corners from where they sit in it (DESIGN 20.3). */
class ListGroupTest {
    @Test
    fun `a single row is rounded all round`() {
        assertEquals(SegmentPosition.Only, segmentPosition(index = 0, count = 1))
        assertEquals(RoundedCornerShape(16.dp), segmentShape(SegmentPosition.Only))
    }

    @Test
    fun `two rows are a first and a last`() {
        assertEquals(SegmentPosition.First, segmentPosition(index = 0, count = 2))
        assertEquals(SegmentPosition.Last, segmentPosition(index = 1, count = 2))
    }

    @Test
    fun `rows between the first and the last are middles`() {
        val positions = (0 until 5).map { segmentPosition(it, count = 5) }
        assertEquals(
            listOf(
                SegmentPosition.First,
                SegmentPosition.Middle,
                SegmentPosition.Middle,
                SegmentPosition.Middle,
                SegmentPosition.Last,
            ),
            positions,
        )
    }

    @Test
    fun `the group's outside corners are large and the joins small`() {
        assertEquals(
            RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 4.dp, bottomStart = 4.dp),
            segmentShape(SegmentPosition.First),
        )
        assertEquals(RoundedCornerShape(4.dp), segmentShape(SegmentPosition.Middle))
        assertEquals(
            RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp),
            segmentShape(SegmentPosition.Last),
        )
    }

    @Test
    fun `rows inside a highlight card have the same corners as rows on the page`() {
        assertEquals(
            segmentShape(SegmentPosition.First),
            segmentShape(SegmentPosition.First, outer = SpoilNotCorners.NestedOuter),
        )
    }

    @Test
    fun `rows are 56 dp with one line and 72 dp with two`() {
        assertEquals(56.dp, ListSegmentMinHeightOneLine)
        assertEquals(72.dp, ListSegmentMinHeight)
        assertEquals(2.dp, ListGroupGap)
    }

    @Test
    fun `a row outside its group is refused`() {
        assertThrows(IllegalArgumentException::class.java) { segmentPosition(index = 0, count = 0) }
        assertThrows(IllegalArgumentException::class.java) { segmentPosition(index = 3, count = 3) }
        assertThrows(IllegalArgumentException::class.java) { segmentPosition(index = -1, count = 3) }
    }
}
