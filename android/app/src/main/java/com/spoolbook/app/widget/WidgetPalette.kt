package com.spoolbook.app.widget

import androidx.compose.ui.graphics.Color
import com.spoolbook.app.R

/** Every color and glass surface used by a widget for one resolved appearance. */
internal data class WidgetPalette(
    val dark: Boolean,
    val ink: Color,
    val accent: Color,
    val onAccent: Color,
    val muted: Color,
    val line: Color,
    val warning: Color,
    val swatchRim: Color,
    val compactSurface: Int,
    val boardSurface: Int,
    val actionSurface: Int,
)

internal val LightWidgetPalette =
    WidgetPalette(
        dark = false,
        ink = Color(0xFF17202A),
        accent = Color(0xFF1C46BE),
        onAccent = Color(0xFFFFFFFF),
        muted = Color(0xFF4E5B6F),
        line = Color(0xFFBEC8D6),
        warning = Color(0xFF844402),
        swatchRim = Color(0xFFBEC8D6),
        compactSurface = R.drawable.widget_glass_compact,
        boardSurface = R.drawable.widget_glass_board,
        actionSurface = R.drawable.widget_glass_action,
    )

internal val DarkWidgetPalette =
    WidgetPalette(
        dark = true,
        ink = Color(0xFFEDF3FC),
        accent = Color(0xFFA8C4FF),
        onAccent = Color(0xFFFFFFFF),
        muted = Color(0xFFB5C5D8),
        line = Color(0xFF7088A0),
        warning = Color(0xFFF3BE7D),
        swatchRim = Color(0xFF7890A8),
        compactSurface = R.drawable.widget_glass_compact_dark,
        boardSurface = R.drawable.widget_glass_board_dark,
        actionSurface = R.drawable.widget_glass_action_dark,
    )

internal fun widgetPalette(darkTheme: Boolean): WidgetPalette = if (darkTheme) DarkWidgetPalette else LightWidgetPalette
