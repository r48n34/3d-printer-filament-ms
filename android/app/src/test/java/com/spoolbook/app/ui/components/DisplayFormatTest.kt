package com.spoolbook.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayFormatTest {
    @Test
    fun printDetailsDescribeGramsPerItem() {
        assertEquals("2 × 13.50 g per item", formatPrintDetail(2, 13.5))
    }

    @Test
    fun countsUseSingularOnlyForOne() {
        assertEquals("0 spools", countLabel(0, "spool"))
        assertEquals("1 spool", countLabel(1, "spool"))
        assertEquals("2 spools", countLabel(2, "spool"))
        assertEquals("1 print", countLabel(1, "print"))
        assertEquals("3 prints", countLabel(3, "print"))
        assertEquals("1 adjustment", countLabel(1, "adjustment"))
        assertEquals("0 adjustments", countLabel(0, "adjustment"))
    }
}
