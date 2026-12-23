package com.spoolbook.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetRequestTest {
    @Test
    fun logPrintWithoutSpoolOpensUntargetedForm() {
        assertEquals(
            WidgetRequest.LogPrintAny,
            parseWidgetRequest(WidgetIntents.ACTION_LOG_PRINT, null),
        )
        assertEquals(
            WidgetRequest.LogPrintAny,
            parseWidgetRequest(WidgetIntents.ACTION_LOG_PRINT, "   "),
        )
    }

    @Test
    fun logPrintWithSpoolKeepsTheTargetedSpool() {
        assertEquals(
            WidgetRequest.LogPrint("spool-jade"),
            parseWidgetRequest(WidgetIntents.ACTION_LOG_PRINT, "spool-jade"),
        )
    }

    @Test
    fun openSpoolRequiresASpoolId() {
        assertEquals(
            WidgetRequest.OpenSpool("spool-jade"),
            parseWidgetRequest(WidgetIntents.ACTION_OPEN_SPOOL, "spool-jade"),
        )
        assertNull(parseWidgetRequest(WidgetIntents.ACTION_OPEN_SPOOL, null))
        assertNull(parseWidgetRequest(WidgetIntents.ACTION_OPEN_SPOOL, ""))
    }

    @Test
    fun unknownOrMissingActionsAreIgnored() {
        assertNull(parseWidgetRequest(null, "spool-jade"))
        assertNull(parseWidgetRequest("com.spoolbook.app.action.UNKNOWN", "spool-jade"))
    }

    @Test
    fun openInventoryDoesNotRequireOrUseASpoolId() {
        assertEquals(
            WidgetRequest.OpenInventory,
            parseWidgetRequest(WidgetIntents.ACTION_OPEN_INVENTORY, null),
        )
        assertEquals(
            WidgetRequest.OpenInventory,
            parseWidgetRequest(WidgetIntents.ACTION_OPEN_INVENTORY, "ignored-spool"),
        )
    }
}
