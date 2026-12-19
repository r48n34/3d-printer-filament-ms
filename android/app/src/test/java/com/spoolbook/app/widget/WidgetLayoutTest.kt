package com.spoolbook.app.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetLayoutTest {
    @Test
    fun fiveRequestedSizesMapToFiveDistinctLayouts() {
        assertEquals(WidgetLayoutKind.COMPACT, widgetLayoutFor(180f, 90f))
        assertEquals(WidgetLayoutKind.NARROW_TALL, widgetLayoutFor(180f, 220f))
        assertEquals(WidgetLayoutKind.WIDE, widgetLayoutFor(280f, 130f))
        assertEquals(WidgetLayoutKind.LARGE, widgetLayoutFor(300f, 250f))
        assertEquals(WidgetLayoutKind.WIDE_LARGE, widgetLayoutFor(360f, 250f))
    }

    @Test
    fun rawLauncherCellDimensionsStillChooseTheRightLayout() {
        // 2 x 2 cells, 2 x 5 cells, 4 x 2 cells, 4 x 4 cells, 5 x 2 cells on a 5-column launcher.
        assertEquals(WidgetLayoutKind.NARROW_TALL, widgetLayoutFor(155f, 240f))
        assertEquals(WidgetLayoutKind.NARROW_TALL, widgetLayoutFor(165f, 480f))
        assertEquals(WidgetLayoutKind.WIDE, widgetLayoutFor(264f, 125f))
        assertEquals(WidgetLayoutKind.LARGE, widgetLayoutFor(304f, 250f))
        assertEquals(WidgetLayoutKind.WIDE_LARGE, widgetLayoutFor(365f, 250f))
        assertEquals(WidgetLayoutKind.COMPACT, widgetLayoutFor(150f, 92f))
    }

    @Test
    fun thresholdEdgesAreStable() {
        assertEquals(WidgetLayoutKind.WIDE, widgetLayoutFor(230f, 189f))
        assertEquals(WidgetLayoutKind.LARGE, widgetLayoutFor(230f, 190f))
        assertEquals(WidgetLayoutKind.LARGE, widgetLayoutFor(329f, 250f))
        assertEquals(WidgetLayoutKind.WIDE_LARGE, widgetLayoutFor(330f, 250f))
        assertEquals(WidgetLayoutKind.COMPACT, widgetLayoutFor(229f, 149f))
        assertEquals(WidgetLayoutKind.NARROW_TALL, widgetLayoutFor(229f, 150f))
    }
}
