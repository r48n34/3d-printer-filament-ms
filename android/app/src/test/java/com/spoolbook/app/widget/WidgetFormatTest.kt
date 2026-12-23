package com.spoolbook.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetFormatTest {
    @Test
    fun formatsWholeGramsWithRoundingAndGrouping() {
        assertEquals("483 g", formatWidgetGrams(482.80))
        assertEquals("810 g", formatWidgetGrams(810.10))
        assertEquals("1,000 g", formatWidgetGrams(999.6))
        assertEquals("0 g", formatWidgetGrams(-0.2))
        assertEquals("−13 g", formatWidgetGrams(-12.6))
    }

    @Test
    fun detectsDarkSwatchesThatNeedARim() {
        assertTrue(needsSwatchRim(0xFF202836L))
        assertTrue(needsSwatchRim(0xFF000000L))
        assertFalse(needsSwatchRim(0xFFF2F1EAL))
        assertFalse(needsSwatchRim(0xFFE0623AL))
        assertFalse(needsSwatchRim(0xFF0B8F6AL))
    }
}
