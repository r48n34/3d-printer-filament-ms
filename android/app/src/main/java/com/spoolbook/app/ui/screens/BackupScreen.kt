package com.spoolbook.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.spoolbook.app.backup.BackupReadResult
import com.spoolbook.app.backup.ValidatedBackup
import com.spoolbook.app.backup.preview
import com.spoolbook.app.ui.InventoryViewModel
import com.spoolbook.app.ui.components.ConfirmDialog
import com.spoolbook.app.ui.components.LoadingScreen
import com.spoolbook.app.ui.components.MessageBanner
import com.spoolbook.app.ui.components.PrimaryActionButton
import com.spoolbook.app.ui.components.ScreenTopBar
import com.spoolbook.app.ui.components.SectionLabel
import com.spoolbook.app.ui.components.SurfaceCard
import com.spoolbook.app.ui.components.countLabel
import com.spoolbook.app.ui.theme.BrandInk
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BackupHeroMuted = Color(0xFFB9C9BD)

@Composable
fun BackupScreen(
    viewModel: InventoryViewModel,
    onBack: () -> Unit,
) {
    val snapshot by viewModel.inventory.collectAsState()
    val scope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var exportError by remember { mutableStateOf<String?>(null) }
    var importError by remember { mutableStateOf<String?>(null) }
    var pendingBackup by remember { mutableStateOf<Pair<ValidatedBackup, String>?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                exporting = true
                exportError = null
                successMessage = null
                viewModel.exportBackup(uri)
                    .onSuccess { filename -> successMessage = "Backup saved as $filename." }
                    .onFailure { exportError = it.message ?: "Couldn't save the backup. Check the storage location and try again." }
                exporting = false
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                reading = true
                importError = null
                successMessage = null
                when (val result = viewModel.readBackup(uri)) {
                    is BackupReadResult.Ready -> pendingBackup = result.backup to result.filename
                    is BackupReadResult.Failed -> importError = result.message
                }
                reading = false
            }
        }
    }

    val current = snapshot
    if (current == null) {
        LoadingScreen()
        return
    }
    val busy = exporting || reading || restoring
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.getDefault()).withZone(ZoneId.systemDefault()) }
    val pending = pendingBackup
    val pendingPreview = pending?.first?.let { it.preview() }
    val pendingDate = pending?.first?.exportedAt?.let { dateFormatter.format(it) } ?: "Unknown date"

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ScreenTopBar(title = "Backup & restore", onBack = { if (!busy) onBack() }) },
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = "Your data, in your hands.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "Export your whole workshop to one portable JSON file, or restore a previous backup on this or another device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (successMessage != null) {
                item { MessageBanner(successMessage.orEmpty()) }
            }
            if (exportError != null) {
                item { MessageBanner(exportError.orEmpty(), isError = true) }
            }
            if (importError != null) {
                item { MessageBanner(importError.orEmpty(), isError = true) }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(BrandInk)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Current workshop",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFFFBFCF8),
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                        BackupMetric("Spools", current.spools.size.toString(), Modifier.weight(1f))
                        BackupMetric("Prints", current.prints.size.toString(), Modifier.weight(1f))
                        BackupMetric("Adjustments", current.adjustments.size.toString(), Modifier.weight(1f))
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Save a copy")
                    SurfaceCard {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.FileDownload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Export backup", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        "JSON file · Spools, prints, adjustments",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Saves every spool, print record, and adjustment as a single JSON file. Exporting never changes your inventory, and you choose where the file goes.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(16.dp))
                            PrimaryActionButton(
                                text = if (exporting) "Exporting…" else "Export backup",
                                onClick = {
                                    successMessage = null
                                    exportError = null
                                    exportLauncher.launch("spoolbook-backup-${LocalDate.now()}.json")
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !busy,
                                icon = Icons.Outlined.FileDownload,
                            )
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Bring your data back")
                    SurfaceCard {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.FileUpload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(26.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Restore from backup", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        "Choose a Spoolbook JSON backup",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "We'll check the file before changing anything. After you confirm, the backup replaces everything currently in this app on this device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(16.dp))
                            PrimaryActionButton(
                                text = if (reading) "Checking backup…" else "Choose backup file",
                                onClick = {
                                    successMessage = null
                                    importError = null
                                    importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*"))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !busy,
                                icon = Icons.Outlined.FileUpload,
                            )
                        }
                    }
                }
            }
            item {
                SurfaceCard {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Backups are portable JSON files. Keep them somewhere safe; anyone with the file can read your workshop data. Restoring is the only action here that replaces your current data.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (pending != null && pendingPreview != null) {
        ConfirmDialog(
            title = "Replace all local data?",
            message = buildString {
                append("Restore “${pending.second}”?\n\n")
                append("Exported $pendingDate\n")
                append(
                    "${countLabel(pendingPreview.spoolCount, "spool")} " +
                        "(${pendingPreview.activeSpoolCount} active, ${pendingPreview.archivedSpoolCount} archived) · " +
                        "${countLabel(pendingPreview.printCount, "print")} · " +
                        "${countLabel(pendingPreview.adjustmentCount, "adjustment")}\n\n",
                )
                append("Everything currently in Spoolbook will be replaced by the backup. This can't be undone.")
            },
            confirmLabel = if (restoring) "Restoring…" else "Restore backup",
            destructive = false,
            onConfirm = {
                if (!restoring) {
                    scope.launch {
                        restoring = true
                        importError = null
                        viewModel.restoreBackup(pending.first)
                            .onSuccess {
                                pendingBackup = null
                                successMessage = "Backup restored. Your local data now matches this file."
                            }
                            .onFailure {
                                pendingBackup = null
                                importError = it.message ?: "Couldn't restore the backup. Your existing data was left unchanged. Please try again."
                            }
                        restoring = false
                    }
                }
            },
            onDismiss = { if (!restoring) pendingBackup = null },
        )
    }
}

@Composable
private fun BackupMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = Color(0xFFFBFCF8),
        )
        Text(label, style = MaterialTheme.typography.bodySmall, color = BackupHeroMuted)
    }
}
