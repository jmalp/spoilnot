package com.parcha.spoilnot.core.designsystem.motion

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.material3.MotionScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The springs of DESIGN 20.5: Material's expressive ones, and none of them with Remove animations on. */
class MotionTest {
    private val material = MotionScheme.expressive()

    private fun FiniteAnimationSpec<Float>.damping() = (this as SpringSpec<Float>).let {
        it.dampingRatio to it.stiffness
    }

    @Test
    fun `the springs are Material's expressive ones`() {
        assertEquals(material.fastSpatialSpec<Float>().damping(), Motion.fastSpatial<Float>(false).damping())
        assertEquals(material.defaultSpatialSpec<Float>().damping(), Motion.defaultSpatial<Float>(false).damping())
        assertEquals(material.fastEffectsSpec<Float>().damping(), Motion.fastEffects<Float>(false).damping())
    }

    @Test
    fun `Remove animations goes straight to the end`() {
        listOf(Motion.fastSpatial<Float>(true), Motion.defaultSpatial(true), Motion.fastEffects(true))
            .forEach { assertTrue("$it", it is SnapSpec<Float>) }
    }
}
