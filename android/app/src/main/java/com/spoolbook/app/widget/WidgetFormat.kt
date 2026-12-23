package com.spoolbook.app.widget

import com.spoolbook.app.domain.roundTo
import java.util.Locale
import kotlin.math.abs

/**
 * Formats a spool balance as rounded whole grams for glanceable widget rows,
 * using a true minus sign for negative values and US thousands grouping.
 */
internal fun formatWidgetGrams(value: Double): String {
    if (!value.isFinite()) return "—"
    val rounded = roundTo(value, 0).toLong()
    val grouped = "%,d g".format(Locale.US, abs(rounded))
    return if (rounded < 0L) "−$grouped" else grouped
}

/**
 * Returns true when an ARGB swatch color is dark enough to blend into the
 * widget's ink background and needs a subtle outer rim to remain visible.
 */
internal fun needsSwatchRim(argb: Long): Boolean {
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    val perceivedBrightness = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
    return perceivedBrightness < 0.22
}
