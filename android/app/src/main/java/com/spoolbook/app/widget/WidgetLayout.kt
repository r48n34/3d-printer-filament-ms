package com.spoolbook.app.widget

/** The five responsive widget layouts, from the smallest strip to the two-column board. */
internal enum class WidgetLayoutKind {
    COMPACT,
    NARROW_TALL,
    WIDE,
    LARGE,
    WIDE_LARGE,
}

/**
 * Picks a layout from the width and height (in dp) reported by the launcher.
 *
 * Glance reports the closest of the five requested sizes. The thresholds also
 * handle launchers that pass raw cell dimensions, so narrow/tall and full-width
 * widgets land on the right layout even when their dimensions are not exact.
 */
internal fun widgetLayoutFor(
    widthDp: Float,
    heightDp: Float,
): WidgetLayoutKind =
    when {
        widthDp < 230f && heightDp >= 150f -> WidgetLayoutKind.NARROW_TALL
        widthDp < 230f -> WidgetLayoutKind.COMPACT
        heightDp >= 190f && widthDp >= 330f -> WidgetLayoutKind.WIDE_LARGE
        heightDp >= 190f -> WidgetLayoutKind.LARGE
        else -> WidgetLayoutKind.WIDE
    }
