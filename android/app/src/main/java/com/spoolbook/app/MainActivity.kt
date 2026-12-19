package com.spoolbook.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.screens.AdjustmentFormScreen
import com.spoolbook.app.ui.screens.BackupScreen
import com.spoolbook.app.ui.screens.HistoryScreen
import com.spoolbook.app.ui.screens.HomeScreen
import com.spoolbook.app.ui.screens.PrintFormScreen
import com.spoolbook.app.ui.screens.SpoolDetailScreen
import com.spoolbook.app.ui.screens.SpoolFormScreen
import com.spoolbook.app.ui.theme.SpoolbookTheme
import com.spoolbook.app.widget.WidgetIntents
import com.spoolbook.app.widget.WidgetRequest
import com.spoolbook.app.widget.parseWidgetRequest

class MainActivity : ComponentActivity() {
    private var pendingWidgetRequest by mutableStateOf<WidgetRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) captureWidgetRequest(intent)
        setContent {
            val app = applicationContext as SpoolbookApp
            val inventoryViewModel: InventoryViewModel = viewModel(factory = app.container.viewModelFactory)
            SpoolbookTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    SpoolbookRoot(
                        viewModel = inventoryViewModel,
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
        val request = parseWidgetRequest(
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

private object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val BACKUP = "backup"
    const val SPOOL_ADD = "spools/add"
    const val SPOOL_VIEW = "spools/view/{spoolId}"
    const val SPOOL_EDIT = "spools/edit/{spoolId}"
    const val PRINT_ADD = "prints/add?spoolId={spoolId}"
    const val PRINT_EDIT = "prints/edit/{printId}"
    const val ADJUSTMENT_ADD = "adjustments/add?spoolId={spoolId}"
    const val ADJUSTMENT_EDIT = "adjustments/edit/{adjustmentId}"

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
    widgetRequest: WidgetRequest?,
    onWidgetRequestHandled: () -> Unit,
) {
    val navController = rememberNavController()
    LaunchedEffect(widgetRequest) {
        when (widgetRequest) {
            null -> return@LaunchedEffect
            WidgetRequest.LogPrintAny -> navController.navigate(Routes.printAdd(null)) {
                launchSingleTop = true
            }
            is WidgetRequest.LogPrint -> navController.navigate(Routes.printAdd(widgetRequest.spoolId)) {
                launchSingleTop = true
            }
            is WidgetRequest.OpenSpool -> navController.navigate(Routes.spoolView(widgetRequest.spoolId)) {
                launchSingleTop = true
            }
        }
        onWidgetRequestHandled()
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                viewModel = viewModel,
                onOpenSpool = { id -> navController.navigate(Routes.spoolView(id)) },
                onAddSpool = { navController.navigate(Routes.SPOOL_ADD) },
                onOpenHistory = { navController.navigate(Routes.HISTORY) { launchSingleTop = true } },
                onOpenBackup = { navController.navigate(Routes.BACKUP) },
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                viewModel = viewModel,
                onOpenInventory = { navController.goHome() },
                onEditPrint = { id -> navController.navigate(Routes.printEdit(id)) },
                onEditAdjustment = { id -> navController.navigate(Routes.adjustmentEdit(id)) },
            )
        }
        composable(Routes.BACKUP) {
            BackupScreen(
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
            arguments = listOf(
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
            arguments = listOf(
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
