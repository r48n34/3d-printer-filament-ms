package com.spoolbook.app

import android.app.Application
import android.content.Context
import com.spoolbook.app.backup.BackupManager
import com.spoolbook.app.data.InventoryRepository
import com.spoolbook.app.data.local.SpoolbookDatabase
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.widget.WidgetRefresh

class SpoolbookApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: SpoolbookDatabase = SpoolbookDatabase.getInstance(appContext)
    val repository: InventoryRepository = InventoryRepository(
        database = database,
        onMutation = { WidgetRefresh.requestImmediate(appContext) },
    )
    val backupManager: BackupManager = BackupManager(appContext, repository)
    val viewModelFactory: InventoryViewModel.Factory = InventoryViewModel.Factory(repository, backupManager)

    init {
        WidgetRefresh.schedulePeriodic(appContext)
    }
}
