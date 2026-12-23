package com.spoolbook.app.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppThemeTest {
    @Test
    fun explicitModesIgnoreSystemAndSystemFollowsIt() {
        listOf(false, true).forEach { systemDark ->
            assertFalse(AppTheme.LIGHT.resolve(systemDark))
            assertTrue(AppTheme.DARK.resolve(systemDark))
            assertEquals(systemDark, AppTheme.SYSTEM.resolve(systemDark))
        }
    }

    @Test
    fun storageRoundTripsAndUnknownValuesDefaultToSystem() {
        AppTheme.entries.forEach { theme ->
            assertEquals(theme, AppTheme.fromStorage(theme.storageValue))
        }
        assertEquals(AppTheme.SYSTEM, AppTheme.fromStorage(null))
        assertEquals(AppTheme.SYSTEM, AppTheme.fromStorage(""))
        assertEquals(AppTheme.SYSTEM, AppTheme.fromStorage("AMOLED"))
    }
}
