package com.spoolbook.app.widget

import androidx.compose.ui.graphics.Color
import com.spoolbook.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class WidgetPaletteTest {
    @Test
    fun bothAppearancesUseTheirOwnGlacierGlassSurfaces() {
        assertFalse(widgetPalette(darkTheme = false).dark)
        assertTrue(widgetPalette(darkTheme = true).dark)
        assertEquals(R.drawable.widget_glass_board, widgetPalette(false).boardSurface)
        assertEquals(R.drawable.widget_glass_compact, widgetPalette(false).compactSurface)
        assertEquals(R.drawable.widget_glass_action, widgetPalette(false).actionSurface)
        assertEquals(R.drawable.widget_glass_board_dark, widgetPalette(true).boardSurface)
        assertEquals(R.drawable.widget_glass_compact_dark, widgetPalette(true).compactSurface)
        assertEquals(R.drawable.widget_glass_action_dark, widgetPalette(true).actionSurface)
        assertNotEquals(widgetPalette(false).ink, widgetPalette(true).ink)
    }

    @Test
    fun widgetTextAndLinksMeetAaContrastOnTheirFrost() {
        // Worst case for light: dark wallpaper shows through the cooled lower lip.
        val lightGlass = Color(0xFFCAD6E2)
        // Worst case for dark: a bright wallpaper shows through the blue upper wash.
        val darkGlass = Color(0xFF2C4265)
        listOf(LightWidgetPalette to lightGlass, DarkWidgetPalette to darkGlass).forEach { (palette, glass) ->
            listOf(palette.ink, palette.muted, palette.accent, palette.warning).forEach { text ->
                assertTrue(
                    "Expected AA contrast for $text in ${if (palette.dark) "dark" else "light"} theme",
                    contrast(text, glass) >= 4.5,
                )
            }
        }
    }

    private fun contrast(
        a: Color,
        b: Color,
    ): Double {
        val bright = max(luminance(a), luminance(b))
        val dark = min(luminance(a), luminance(b))
        return (bright + 0.05) / (dark + 0.05)
    }

    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double {
            val normalized = value.toDouble()
            return if (normalized <= 0.04045) normalized / 12.92 else ((normalized + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }
}
