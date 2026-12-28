package com.example

import com.example.ui.components.RamotionMotionMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class RamotionMotionTest {

    @Test
    fun fluidValueSliderNormalizesMapsAndClampsProperly() {
        val range = 0f..50f
        assertEquals(0f, RamotionMotionMath.normalizeFluidValue(-5f, range), 0.001f)
        assertEquals(0.5f, RamotionMotionMath.normalizeFluidValue(25f, range), 0.001f)
        assertEquals(1f, RamotionMotionMath.normalizeFluidValue(80f, range), 0.001f)

        assertEquals(0f, RamotionMotionMath.mapFractionToValue(-0.2f, range, 1f), 0.001f)
        assertEquals(13f, RamotionMotionMath.mapFractionToValue(0.256f, range, 1f), 0.001f)
        assertEquals(50f, RamotionMotionMath.mapFractionToValue(1.3f, range, 5f), 0.001f)
    }

    @Test
    fun circularQuickMenuPlacesActionsAlongUpperLeftQuarterArc() {
        val radius = 100f
        val (x0, y0) = RamotionMotionMath.radialArcOffsetDp(0, 4, radius)
        val (x3, y3) = RamotionMotionMath.radialArcOffsetDp(3, 4, radius)

        // First action points straight up (x≈0, y≈-radius)
        assertEquals(0f, x0, 0.1f)
        assertEquals(-radius, y0, 0.1f)

        // Last action points straight left (x≈-radius, y≈0)
        assertEquals(-radius, x3, 0.1f)
        assertEquals(0f, y3, 0.1f)

        // All actions maintain uniform radius and stay in the upper-left quadrant
        for (i in 0 until 4) {
            val (dx, dy) = RamotionMotionMath.radialArcOffsetDp(i, 4, radius)
            assertEquals(radius, hypot(dx, dy), 0.2f)
            assertTrue(dx <= 0.1f)
            assertTrue(dy <= 0.1f)
        }
    }
}
