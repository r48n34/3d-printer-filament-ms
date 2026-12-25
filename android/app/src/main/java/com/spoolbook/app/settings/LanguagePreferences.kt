package com.spoolbook.app.settings

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Device-local language, deliberately excluded from Spoolbook inventory backups. */
class LanguagePreferences(
    context: Context,
    private val onChanged: () -> Unit = {},
) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val _language = MutableStateFlow(AppLanguage.fromStorage(preferences.getString(KEY_LANGUAGE, null)))
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    fun setLanguage(value: AppLanguage) {
        if (_language.value == value) return
        preferences.edit { putString(KEY_LANGUAGE, value.storageValue) }
        _language.value = value
        onChanged()
    }

    companion object {
        const val PREFERENCES_NAME = "spoolbook_language"
        const val KEY_LANGUAGE = "language_mode"
    }
}
