package com.spoolbook.app.domain

/** One active spool as shown in the widget's compact shelf list. */
data class WidgetSpool(
    val id: String,
    val name: String,
    val remainingG: Double,
    val percent: Double,
    val lowStock: Boolean,
    val colorHex: String?,
)

/** A compact, display-ready summary shared by the home-screen widget and its tests. */
data class WidgetSummary(
    val remainingG: Double,
    val activeCount: Int,
    val lowStockCount: Int,
    val stockPercent: Double,
    val lowStockLabel: String,
    val spools: List<WidgetSpool> = emptyList(),
)

fun buildWidgetSummary(
    spools: List<Spool>,
    ledgers: Map<String, SpoolLedger>,
): WidgetSummary {
    val summary = summarizeInventory(spools, ledgers)
    val rows =
        spools
            .filter { it.archivedAt == null }
            .map { spool ->
                val balance = ledgers[spool.id]?.balanceG ?: spool.initialWeightG
                val status = spool.stockStatus(balance)
                WidgetSpool(
                    id = spool.id,
                    name = spool.name.ifBlank { spool.material?.label ?: "Untitled spool" },
                    remainingG = balance,
                    percent = stockPercent(spool.initialWeightG, balance),
                    lowStock = status == StockStatus.RUNNING_LOW || status == StockStatus.BELOW_ZERO,
                    colorHex = spool.color,
                )
            }.sortedWith(compareByDescending<WidgetSpool> { it.lowStock }.thenBy { it.remainingG })
    val lowStock = rows.count { it.lowStock }
    return WidgetSummary(
        remainingG = summary.totalRemainingG,
        activeCount = summary.activeCount,
        lowStockCount = lowStock,
        stockPercent = summary.stockPercent,
        lowStockLabel =
            when {
                lowStock == 0 -> "Stock healthy"
                lowStock == 1 -> "1 low stock"
                else -> "$lowStock low stock"
            },
        spools = rows,
    )
}
