package com.spoolbook.app.widget

/** Intent contract shared by the home-screen widget and MainActivity. */
object WidgetIntents {
    const val EXTRA_WIDGET_ACTION = "com.spoolbook.app.extra.WIDGET_ACTION"
    const val EXTRA_WIDGET_SPOOL_ID = "com.spoolbook.app.extra.WIDGET_SPOOL_ID"

    /** Opens the log-print form. With a spool id, that spool is preselected. */
    const val ACTION_LOG_PRINT = "com.spoolbook.app.action.LOG_PRINT"

    /** Opens a specific spool's detail and ledger page. */
    const val ACTION_OPEN_SPOOL = "com.spoolbook.app.action.OPEN_SPOOL"

    /** Returns to the inventory shelf, closing screens above it. */
    const val ACTION_OPEN_INVENTORY = "com.spoolbook.app.action.OPEN_INVENTORY"
}

/** A validated navigation request delivered by a widget tap. */
sealed interface WidgetRequest {
    data object LogPrintAny : WidgetRequest

    data object OpenInventory : WidgetRequest

    data class LogPrint(
        val spoolId: String,
    ) : WidgetRequest

    data class OpenSpool(
        val spoolId: String,
    ) : WidgetRequest
}

fun parseWidgetRequest(
    action: String?,
    spoolId: String?,
): WidgetRequest? {
    val id = spoolId?.takeIf { it.isNotBlank() }
    return when (action) {
        WidgetIntents.ACTION_LOG_PRINT -> id?.let(WidgetRequest::LogPrint) ?: WidgetRequest.LogPrintAny
        WidgetIntents.ACTION_OPEN_SPOOL -> id?.let(WidgetRequest::OpenSpool)
        WidgetIntents.ACTION_OPEN_INVENTORY -> WidgetRequest.OpenInventory
        else -> null
    }
}
