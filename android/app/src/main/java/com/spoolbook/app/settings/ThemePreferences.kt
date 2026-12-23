package com.spoolbook.app.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Small, process-local SharedPreferences store. Inventory backups deliberately
 * do not contain this device-local display choice.
 */
class ThemePreferences(
    context: Context,
    private val onChanged: () -> Unit = {},
) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val _theme = MutableStateFlow(AppTheme.fromStorage(preferences.getString(KEY_THEME, null)))
    val theme: StateFlow<AppTheme> = _theme.asStateFlow()

    fun setTheme(value: AppTheme) {
        if (_theme.value == value) return
        // Commit before requesting the worker: the widget renderer may start in
        // another process and must never read the previous theme from disk.
        preferences.edit().putString(KEY_THEME, value.storageValue).commit()
        _theme.value = value
        onChanged()
    }

    companion object {
        const val PREFERENCES_NAME = "spoolbook_appearance"
        const val KEY_THEME = "theme_mode"
    }
}
