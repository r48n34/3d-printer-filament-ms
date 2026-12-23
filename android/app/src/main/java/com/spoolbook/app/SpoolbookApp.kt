package com.spoolbook.app

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.spoolbook.app.backup.BackupManager
import com.spoolbook.app.data.InventoryRepository
import com.spoolbook.app.data.local.SpoolbookDatabase
import com.spoolbook.app.settings.AppLanguage
import com.spoolbook.app.settings.AppTheme
import com.spoolbook.app.settings.LanguagePreferences
import com.spoolbook.app.settings.ThemePreferences
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.widget.WidgetRefresh
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SpoolbookApp : Application() {
    lateinit var container: AppContainer
        private set
    private val _systemDark = MutableStateFlow(false)
    val systemDark: StateFlow<Boolean> = _systemDark.asStateFlow()
    private val _systemLanguage = MutableStateFlow(AppLanguage.ENGLISH)
    val systemLanguage: StateFlow<AppLanguage> = _systemLanguage.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        _systemDark.value = resources.configuration.isNightMode()
        _systemLanguage.value = AppLanguage.SYSTEM.resolve(resources.configuration.locales.toTags())
        container = AppContainer(this)
        container.applyStoredLanguage()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val dark = newConfig.isNightMode()
        val changed = _systemDark.value != dark
        val language = AppLanguage.SYSTEM.resolve(newConfig.locales.toTags())
        val languageChanged = _systemLanguage.value != language
        _systemDark.value = dark
        _systemLanguage.value = language
        if ((changed && container.themePreferences.theme.value == AppTheme.SYSTEM) ||
            (languageChanged && container.languagePreferences.language.value == AppLanguage.SYSTEM)
        ) {
            WidgetRefresh.requestImmediate(this)
        }
    }

    private fun android.content.res.Configuration.isNightMode(): Boolean =
        uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES

    private fun android.os.LocaleList.toTags(): List<String> = (0 until size()).map { get(it).toLanguageTag() }
}

class AppContainer(
    context: Context,
) {
    private val appContext = context.applicationContext
    val database: SpoolbookDatabase = SpoolbookDatabase.getInstance(appContext)
    val themePreferences: ThemePreferences =
        ThemePreferences(appContext) { WidgetRefresh.requestImmediate(appContext) }
    val languagePreferences: LanguagePreferences =
        LanguagePreferences(appContext) { WidgetRefresh.requestImmediate(appContext) }
    val repository: InventoryRepository =
        InventoryRepository(
            database = database,
            onMutation = { WidgetRefresh.requestImmediate(appContext) },
        )
    val backupManager: BackupManager = BackupManager(appContext, repository)
    val viewModelFactory: InventoryViewModel.Factory = InventoryViewModel.Factory(repository, backupManager)

    init {
        WidgetRefresh.schedulePeriodic(appContext)
        // Reconcile widgets after process restarts or a system-mode change while asleep.
        WidgetRefresh.requestImmediate(appContext)
    }

    fun setLanguage(value: AppLanguage) {
        languagePreferences.setLanguage(value)
        applyLanguage(value)
    }

    fun applyStoredLanguage() {
        applyLanguage(languagePreferences.language.value)
    }

    private fun applyLanguage(value: AppLanguage) {
        val tag = value.languageTag
        AppCompatDelegate.setApplicationLocales(
            if (tag == null) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag),
        )
    }
}
