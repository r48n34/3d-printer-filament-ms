package com.spoolbook.app.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.spoolbook.app.SpoolbookApp
import com.spoolbook.app.settings.AppLanguage
import com.spoolbook.app.settings.AppTheme

/** Refreshes System-default widgets when Android changes its night mode. */
class WidgetThemeReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != ACTION_UI_MODE_CHANGED && intent.action != Intent.ACTION_LOCALE_CHANGED) return
        val app = context.applicationContext as? SpoolbookApp ?: return
        val themeFollowsSystem =
            intent.action == ACTION_UI_MODE_CHANGED && app.container.themePreferences.theme.value == AppTheme.SYSTEM
        val languageFollowsSystem =
            intent.action == Intent.ACTION_LOCALE_CHANGED && app.container.languagePreferences.language.value == AppLanguage.SYSTEM
        if (themeFollowsSystem || languageFollowsSystem) {
            WidgetRefresh.requestImmediate(context)
        }
    }

    private companion object {
        const val ACTION_UI_MODE_CHANGED = "android.intent.action.UI_MODE_CHANGED"
    }
}
