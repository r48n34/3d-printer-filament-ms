package com.spoolbook.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Window
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.spoolbook.app.settings.AppLanguage
import com.spoolbook.app.settings.AppTheme
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.AmbientCanvas
import com.spoolbook.app.ui.screens.AdjustmentFormScreen
import com.spoolbook.app.ui.screens.AmsGroupFormScreen
import com.spoolbook.app.ui.screens.AmsPrintFormScreen
import com.spoolbook.app.ui.screens.AmsScreen
import com.spoolbook.app.ui.screens.AnalysisScreen
import com.spoolbook.app.ui.screens.DataBackupScreen
import com.spoolbook.app.ui.screens.HistoryScreen
import com.spoolbook.app.ui.screens.HomeScreen
import com.spoolbook.app.ui.screens.PrintFormScreen
import com.spoolbook.app.ui.screens.SettingsScreen
import com.spoolbook.app.ui.screens.SpoolDetailScreen
import com.spoolbook.app.ui.screens.SpoolFormScreen
import com.spoolbook.app.ui.theme.SpoolbookTheme
import com.spoolbook.app.widget.WidgetIntents
import com.spoolbook.app.widget.WidgetRequest
import com.spoolbook.app.widget.parseWidgetRequest

class MainActivity : AppCompatActivity() {
    private var pendingWidgetRequest by mutableStateOf<WidgetRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = applicationContext as SpoolbookApp
        applyWindowAppearance(
            window,
            app.container.themePreferences.theme.value.resolve(
                resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
                    android.content.res.Configuration.UI_MODE_NIGHT_YES,
            ),
        )
        if (savedInstanceState == null) captureWidgetRequest(intent)
        setContent {
            val systemDark = isSystemInDarkTheme()
            val themeMode by app.container.themePreferences.theme
                .collectAsState()
            val languageMode by app.container.languagePreferences.language
                .collectAsState()
            val darkTheme = themeMode.resolve(systemDark)
            SideEffect { applyWindowAppearance(window, darkTheme) }
            val inventoryViewModel: InventoryViewModel = viewModel(factory = app.container.viewModelFactory)
            SpoolbookTheme(darkTheme = darkTheme) {
                AmbientCanvas(modifier = Modifier.fillMaxSize()) {
                    SpoolbookRoot(
                        viewModel = inventoryViewModel,
                        themeMode = themeMode,
                        onThemeSelected = app.container.themePreferences::setTheme,
                        languageMode = languageMode,
                        onLanguageSelected = app.container::setLanguage,
                        widgetRequest = pendingWidgetRequest,
                        onWidgetRequestHandled = { pendingWidgetRequest = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureWidgetRequest(intent)
    }

    private fun captureWidgetRequest(intent: Intent?) {
        val request =
            parseWidgetRequest(
                action = intent?.getStringExtra(EXTRA_WIDGET_ACTION),
                spoolId = intent?.getStringExtra(EXTRA_WIDGET_SPOOL_ID),
            ) ?: return
        pendingWidgetRequest = request
        // One tap is one navigation, even if the activity is recreated.
        intent?.removeExtra(EXTRA_WIDGET_ACTION)
        intent?.removeExtra(EXTRA_WIDGET_SPOOL_ID)
    }

    companion object {
        const val EXTRA_WIDGET_ACTION = WidgetIntents.EXTRA_WIDGET_ACTION
        const val EXTRA_WIDGET_SPOOL_ID = WidgetIntents.EXTRA_WIDGET_SPOOL_ID
        const val ACTION_LOG_PRINT = WidgetIntents.ACTION_LOG_PRINT
        const val ACTION_OPEN_SPOOL = WidgetIntents.ACTION_OPEN_SPOOL
    }
}

private fun applyWindowAppearance(
    window: Window,
    darkTheme: Boolean,
) {
    window.setBackgroundDrawable((if (darkTheme) 0xFF0A1320.toInt() else 0xFFF5F6F8.toInt()).toDrawable())
    WindowCompat.getInsetsController(window, window.decorView).run {
        isAppearanceLightStatusBars = !darkTheme
        isAppearanceLightNavigationBars = !darkTheme
    }
}

private object Routes {
    const val HOME = "home"
    const val AMS = "ams"
    const val AMS_GROUP_ADD = "ams/groups/add"
    const val AMS_GROUP_EDIT = "ams/groups/edit/{groupId}"
    const val AMS_PRINT_ADD = "ams/prints/add?groupId={groupId}"
    const val AMS_PRINT_EDIT = "ams/prints/edit/{amsPrintId}"
    const val HISTORY = "history"
    const val ANALYSIS = "analysis"
    const val SETTINGS = "settings"
    const val DATA_BACKUP = "settings/data"
    const val SPOOL_ADD = "spools/add"
    const val SPOOL_VIEW = "spools/view/{spoolId}"
    const val SPOOL_EDIT = "spools/edit/{spoolId}"
    const val PRINT_ADD = "prints/add?spoolId={spoolId}"
    const val PRINT_EDIT = "prints/edit/{printId}"
    const val ADJUSTMENT_ADD = "adjustments/add?spoolId={spoolId}"
    const val ADJUSTMENT_EDIT = "adjustments/edit/{adjustmentId}"

    fun amsGroupEdit(id: String) = "ams/groups/edit/${Uri.encode(id)}"

    fun amsPrintAdd(groupId: String?) = "ams/prints/add" + groupId?.let { "?groupId=${Uri.encode(it)}" }.orEmpty()

    fun amsPrintEdit(id: String) = "ams/prints/edit/${Uri.encode(id)}"

    fun spoolView(id: String) = "spools/view/${Uri.encode(id)}"

    fun spoolEdit(id: String) = "spools/edit/${Uri.encode(id)}"

    fun printAdd(spoolId: String?) = "prints/add" + spoolId?.let { "?spoolId=${Uri.encode(it)}" }.orEmpty()

    fun printEdit(id: String) = "prints/edit/${Uri.encode(id)}"

    fun adjustmentAdd(spoolId: String?) = "adjustments/add" + spoolId?.let { "?spoolId=${Uri.encode(it)}" }.orEmpty()

    fun adjustmentEdit(id: String) = "adjustments/edit/${Uri.encode(id)}"
}

@Composable
private fun SpoolbookRoot(
    viewModel: InventoryViewModel,
    themeMode: AppTheme,
    onThemeSelected: (AppTheme) -> Unit,
    languageMode: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    widgetRequest: WidgetRequest?,
    onWidgetRequestHandled: () -> Unit,
) {
    val navController = rememberNavController()
    LaunchedEffect(widgetRequest) {
        when (widgetRequest) {
            null -> return@LaunchedEffect
            WidgetRequest.OpenInventory -> navController.goHome()
            WidgetRequest.LogPrintAny ->
                navController.navigate(Routes.printAdd(null)) {
                    launchSingleTop = true
                }
            is WidgetRequest.LogPrint ->
                navController.navigate(Routes.printAdd(widgetRequest.spoolId)) {
                    launchSingleTop = true
                }
            is WidgetRequest.OpenSpool ->
                navController.navigate(Routes.spoolView(widgetRequest.spoolId)) {
                    launchSingleTop = true
                }
        }
        onWidgetRequestHandled()
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                viewModel = viewModel,
                onOpenSpool = { id -> navController.navigate(Routes.spoolView(id)) },
                onAddSpool = { navController.navigate(Routes.SPOOL_ADD) },
                onLogPrint = { navController.navigate(Routes.printAdd(null)) },
                onOpenAms = { navController.navigateTab(Routes.AMS) },
                onOpenHistory = { navController.navigateTab(Routes.HISTORY) },
                onOpenAnalysis = { navController.navigateTab(Routes.ANALYSIS) },
                onOpenSettings = { navController.navigateTab(Routes.SETTINGS) },
            )
        }
        composable(Routes.AMS) {
            AmsScreen(
                viewModel = viewModel,
                onOpenInventory = { navController.goHome() },
                onOpenHistory = { navController.navigateTab(Routes.HISTORY) },
                onOpenAnalysis = { navController.navigateTab(Routes.ANALYSIS) },
                onOpenSettings = { navController.navigateTab(Routes.SETTINGS) },
                onCreateGroup = { navController.navigate(Routes.AMS_GROUP_ADD) },
                onEditGroup = { id -> navController.navigate(Routes.amsGroupEdit(id)) },
                onLogAmsPrint = { groupId -> navController.navigate(Routes.amsPrintAdd(groupId)) },
                onEditAmsPrint = { id -> navController.navigate(Routes.amsPrintEdit(id)) },
            )
        }
        composable(Routes.AMS_GROUP_ADD) {
            AmsGroupFormScreen(
                viewModel = viewModel,
                groupId = null,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.AMS_GROUP_EDIT,
            arguments = listOf(navArgument("groupId") { type = NavType.StringType }),
        ) { entry ->
            AmsGroupFormScreen(
                viewModel = viewModel,
                groupId = entry.arguments?.getString("groupId"),
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.AMS_PRINT_ADD,
            arguments =
                listOf(
                    navArgument("groupId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
        ) { entry ->
            AmsPrintFormScreen(
                viewModel = viewModel,
                amsPrintId = null,
                initialGroupId = entry.arguments?.getString("groupId"),
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.AMS_PRINT_EDIT,
            arguments = listOf(navArgument("amsPrintId") { type = NavType.StringType }),
        ) { entry ->
            AmsPrintFormScreen(
                viewModel = viewModel,
                amsPrintId = entry.arguments?.getString("amsPrintId"),
                initialGroupId = null,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                viewModel = viewModel,
                onOpenInventory = { navController.goHome() },
                onOpenAms = { navController.navigateTab(Routes.AMS) },
                onOpenAnalysis = { navController.navigateTab(Routes.ANALYSIS) },
                onEditPrint = { id -> navController.navigate(Routes.printEdit(id)) },
                onEditAmsPrint = { id -> navController.navigate(Routes.amsPrintEdit(id)) },
                onEditAdjustment = { id -> navController.navigate(Routes.adjustmentEdit(id)) },
                onOpenSettings = { navController.navigateTab(Routes.SETTINGS) },
            )
        }
        composable(Routes.ANALYSIS) {
            AnalysisScreen(
                viewModel = viewModel,
                onOpenInventory = { navController.goHome() },
                onOpenAms = { navController.navigateTab(Routes.AMS) },
                onOpenHistory = { navController.navigateTab(Routes.HISTORY) },
                onOpenSettings = { navController.navigateTab(Routes.SETTINGS) },
                onOpenSpool = { id -> navController.navigate(Routes.spoolView(id)) },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                viewModel = viewModel,
                themeMode = themeMode,
                onThemeSelected = onThemeSelected,
                languageMode = languageMode,
                onLanguageSelected = onLanguageSelected,
                onOpenInventory = { navController.goHome() },
                onOpenAms = { navController.navigateTab(Routes.AMS) },
                onOpenHistory = { navController.navigateTab(Routes.HISTORY) },
                onOpenAnalysis = { navController.navigateTab(Routes.ANALYSIS) },
                onOpenDataBackup = { navController.navigate(Routes.DATA_BACKUP) },
            )
        }
        composable(Routes.DATA_BACKUP) {
            DataBackupScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.SPOOL_ADD) {
            SpoolFormScreen(
                viewModel = viewModel,
                spoolId = null,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
                onDeleted = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.SPOOL_VIEW,
            arguments = listOf(navArgument("spoolId") { type = NavType.StringType }),
        ) { entry ->
            val spoolId = entry.arguments?.getString("spoolId").orEmpty()
            SpoolDetailScreen(
                viewModel = viewModel,
                spoolId = spoolId,
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate(Routes.spoolEdit(id)) },
                onLogPrint = { id -> navController.navigate(Routes.printAdd(id)) },
                onAdjust = { id -> navController.navigate(Routes.adjustmentAdd(id)) },
                onEditPrint = { id -> navController.navigate(Routes.printEdit(id)) },
                onEditAmsPrint = { id -> navController.navigate(Routes.amsPrintEdit(id)) },
                onEditAdjustment = { id -> navController.navigate(Routes.adjustmentEdit(id)) },
            )
        }
        composable(
            route = Routes.SPOOL_EDIT,
            arguments = listOf(navArgument("spoolId") { type = NavType.StringType }),
        ) { entry ->
            SpoolFormScreen(
                viewModel = viewModel,
                spoolId = entry.arguments?.getString("spoolId"),
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
                onDeleted = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.PRINT_ADD,
            arguments =
                listOf(
                    navArgument("spoolId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
        ) { entry ->
            PrintFormScreen(
                viewModel = viewModel,
                printId = null,
                initialSpoolId = entry.arguments?.getString("spoolId"),
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.PRINT_EDIT,
            arguments = listOf(navArgument("printId") { type = NavType.StringType }),
        ) { entry ->
            PrintFormScreen(
                viewModel = viewModel,
                printId = entry.arguments?.getString("printId"),
                initialSpoolId = null,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.ADJUSTMENT_ADD,
            arguments =
                listOf(
                    navArgument("spoolId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
        ) { entry ->
            AdjustmentFormScreen(
                viewModel = viewModel,
                adjustmentId = null,
                initialSpoolId = entry.arguments?.getString("spoolId"),
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.ADJUSTMENT_EDIT,
            arguments = listOf(navArgument("adjustmentId") { type = NavType.StringType }),
        ) { entry ->
            AdjustmentFormScreen(
                viewModel = viewModel,
                adjustmentId = entry.arguments?.getString("adjustmentId"),
                initialSpoolId = null,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
    }
}

private fun NavHostController.goHome() {
    if (!popBackStack(Routes.HOME, inclusive = false)) {
        navigate(Routes.HOME) { launchSingleTop = true }
    }
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(Routes.HOME) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
