package com.spoolbook.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.spoolbook.app.backup.BackupManager
import com.spoolbook.app.backup.BackupReadResult
import com.spoolbook.app.backup.CsvImportPreview
import com.spoolbook.app.backup.CsvReadResult
import com.spoolbook.app.backup.ValidatedBackup
import com.spoolbook.app.data.InventoryRepository
import com.spoolbook.app.domain.ActivityItem
import com.spoolbook.app.domain.AdjustmentRecord
import com.spoolbook.app.domain.AmsGroup
import com.spoolbook.app.domain.EntryType
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.ui.forms.AdjustmentDraft
import com.spoolbook.app.ui.forms.PrintDraft
import com.spoolbook.app.ui.forms.SpoolDraft
import com.spoolbook.app.ui.forms.toAdjustment
import com.spoolbook.app.ui.forms.toPrint
import com.spoolbook.app.ui.forms.toSpool
import com.spoolbook.app.ui.forms.validate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Coordinates the screens. Reads are exposed as one reactive snapshot so totals,
 * filters, history and detail always update together after a write.
 */
class InventoryViewModel(
    private val repository: InventoryRepository,
    private val backupManager: BackupManager,
) : ViewModel() {
    data class BackupUiState(
        val exporting: Boolean = false,
        val reading: Boolean = false,
        val restoring: Boolean = false,
        val successMessage: String? = null,
        val exportError: String? = null,
        val importError: String? = null,
        val pendingBackup: ValidatedBackup? = null,
        val pendingFilename: String = "",
        val pendingCsvImport: CsvImportPreview? = null,
        val pendingCsvFilename: String = "",
    )

    private val _backupUiState = MutableStateFlow(BackupUiState())
    val backupUiState: StateFlow<BackupUiState> = _backupUiState.asStateFlow()

    val inventory: StateFlow<PreparedInventory?> =
        repository.inventory.map(::PreparedInventory).flowOn(Dispatchers.Default).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    suspend fun saveSpool(
        draft: SpoolDraft,
        existingId: String?,
    ): Result<String> =
        attempt {
            draft.validate().firstError()?.let { error(it) }
            val now = repository.now()
            val existing =
                existingId?.let { id ->
                    repository.findSpool(id) ?: error("This spool is no longer available.")
                }
            val saved = draft.toSpool(existing, now, repository.newId())
            repository.saveSpool(saved, expectNew = existingId == null)
            saved.id
        }

    suspend fun setArchived(
        spoolId: String,
        archived: Boolean,
        expectedRevision: Long,
    ): Result<Unit> =
        attempt {
            repository.setArchived(spoolId, archived, expectedRevision)
        }

    suspend fun deleteSpool(
        spoolId: String,
        expectedRevision: Long,
    ): Result<Unit> =
        attempt {
            repository.deleteSpool(spoolId, expectedRevision)
        }

    suspend fun savePrint(
        draft: PrintDraft,
        existingId: String?,
    ): Result<String> =
        attempt {
            draft.validate().firstError()?.let { error(it) }
            val existing =
                existingId?.let { id ->
                    repository.findPrint(id) ?: error("This print record is no longer available.")
                }
            val target =
                repository.findSpool(draft.spoolId) ?: error("Choose an available filament spool.")
            if (target.archivedAt != null && existing?.spoolId != target.id) {
                error("Restore this archived spool before logging to it.")
            }
            val now = repository.now()
            val saved = draft.toPrint(existing, now, repository.newId())
            repository.savePrint(saved, expectNew = existingId == null)
            saved.id
        }

    suspend fun saveAdjustment(
        draft: AdjustmentDraft,
        existingId: String?,
    ): Result<String> =
        attempt {
            draft.validate().firstError()?.let { error(it) }
            val existing =
                existingId?.let { id ->
                    repository.findAdjustment(id) ?: error("This adjustment is no longer available.")
                }
            val target =
                repository.findSpool(draft.spoolId) ?: error("Choose an available filament spool.")
            if (target.archivedAt != null && existing?.spoolId != target.id) {
                error("Restore this archived spool before adjusting it.")
            }
            val now = repository.now()
            val saved = draft.toAdjustment(existing, now, repository.newId())
            repository.saveAdjustment(saved, expectNew = existingId == null)
            saved.id
        }

    suspend fun deletePrintRecord(
        record: PrintRecord,
        expectedRevision: Long = record.revision,
    ): Result<Unit> =
        attempt {
            repository.deletePrint(record.id, expectedRevision, record.createdAt)
        }

    suspend fun deleteAdjustmentRecord(
        record: AdjustmentRecord,
        expectedRevision: Long = record.revision,
    ): Result<Unit> =
        attempt {
            repository.deleteAdjustment(record.id, expectedRevision, record.createdAt)
        }

    suspend fun deleteHistoryEntry(item: ActivityItem): Result<Unit> =
        attempt {
            when (item.type) {
                EntryType.PRINT -> repository.deletePrint(item.id, item.revision, item.createdAt)
                EntryType.ADJUSTMENT -> repository.deleteAdjustment(item.id, item.revision, item.createdAt)
            }
        }

    suspend fun saveAmsGroup(
        id: String?,
        name: String,
        spoolIds: List<String>,
        notes: String?,
    ): Result<String> =
        attempt {
            val cleanName = name.trim()
            if (cleanName.isEmpty()) error("Enter an AMS group name.")
            val cleanSpoolIds = spoolIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (cleanSpoolIds.isEmpty()) error("Add at least one spool to this AMS group.")
            val now = repository.now()
            val existing = id?.let { repository.findAmsGroup(it) }
            val group =
                AmsGroup(
                    id = existing?.id ?: id?.takeIf { it.isNotBlank() } ?: repository.newId(),
                    name = cleanName,
                    spoolIds = cleanSpoolIds,
                    notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                    revision = existing?.revision ?: 1L,
                )
            repository.saveAmsGroup(group)
            group.id
        }

    suspend fun deleteAmsGroup(groupId: String): Result<Unit> =
        attempt {
            repository.deleteAmsGroup(groupId)
        }

    data class AmsPrintSpoolInput(
        val recordId: String? = null,
        val spoolId: String,
        val gramsPerItem: Double,
    )

    suspend fun saveAmsPrint(
        existingAmsPrintId: String?,
        projectName: String,
        quantity: Int,
        printedAt: java.time.Instant,
        notes: String?,
        spools: List<AmsPrintSpoolInput>,
    ): Result<String> =
        attempt {
            val cleanProject = projectName.trim()
            if (cleanProject.isEmpty()) error("Enter what you printed.")
            if (quantity <= 0) error("Quantity must be at least 1.")
            if (spools.isEmpty()) error("Add at least one spool to this AMS print.")
            if (spools.map { it.spoolId }.distinct().size != spools.size) {
                error("Each spool can only appear once in the same AMS print.")
            }
            val now = repository.now()
            val amsId = existingAmsPrintId?.takeIf { it.isNotBlank() } ?: repository.newId()
            val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
            val records =
                spools.map { item ->
                    PrintRecord(
                        id = item.recordId?.takeIf { it.isNotBlank() } ?: repository.newId(),
                        spoolId = item.spoolId,
                        projectName = cleanProject,
                        quantity = quantity,
                        gramsPerItem = item.gramsPerItem,
                        printedAt = printedAt,
                        notes = cleanNotes,
                        createdAt = now,
                        updatedAt = now,
                        amsPrintId = amsId,
                    )
                }
            repository.saveAmsPrint(amsId, records)
            amsId
        }

    suspend fun deleteAmsPrint(amsPrintId: String): Result<Unit> =
        attempt {
            repository.deleteAmsPrint(amsPrintId)
        }

    /** The dashboard shortcut always stamps "now" and records the selected spool. */
    suspend fun logQuickPrint(draft: PrintDraft): Result<PrintRecord> =
        attempt {
            draft.validate().firstError()?.let { error(it) }
            val target =
                repository.findSpool(draft.spoolId) ?: error("Choose an available filament spool.")
            if (target.archivedAt != null) error("Restore this archived spool before logging to it.")
            val now = repository.now()
            val saved = draft.toPrint(existing = null, now = now, newId = repository.newId())
            repository.savePrint(saved, expectNew = true)
            saved
        }

    suspend fun exportBackup(uri: Uri): Result<String> = backupManager.export(uri)

    suspend fun readBackup(uri: Uri): BackupReadResult = backupManager.readAndValidate(uri)

    suspend fun restoreBackup(backup: ValidatedBackup): Result<Unit> = backupManager.restore(backup)

    /** Starts work in the ViewModel so rotation cannot cancel an export or restore. */
    fun startExport(uri: Uri) {
        if (_backupUiState.value.run { exporting || reading || restoring }) return
        _backupUiState.update {
            it.copy(exporting = true, successMessage = null, exportError = null, importError = null)
        }
        viewModelScope.launch {
            val result = backupManager.export(uri)
            _backupUiState.update {
                result.fold(
                    onSuccess = { filename -> it.copy(exporting = false, successMessage = "Backup saved as $filename.") },
                    onFailure = { error -> it.copy(exporting = false, exportError = error.message ?: "Couldn't save the backup.") },
                )
            }
        }
    }

    fun startReadBackup(uri: Uri) {
        if (_backupUiState.value.run { exporting || reading || restoring }) return
        _backupUiState.update {
            it.copy(reading = true, successMessage = null, importError = null, exportError = null)
        }
        viewModelScope.launch {
            val result = backupManager.readAndValidate(uri)
            _backupUiState.update {
                when (result) {
                    is BackupReadResult.Ready ->
                        it.copy(
                            reading = false,
                            pendingBackup = result.backup,
                            pendingFilename = result.filename,
                        )
                    is BackupReadResult.Failed -> it.copy(reading = false, importError = result.message)
                }
            }
        }
    }

    fun restorePendingBackup() {
        val current = _backupUiState.value
        val backup = current.pendingBackup ?: return
        if (current.exporting || current.reading || current.restoring) return
        _backupUiState.update { it.copy(restoring = true, importError = null) }
        viewModelScope.launch {
            val result = backupManager.restore(backup)
            _backupUiState.update { state ->
                result.fold(
                    onSuccess = { state.copy(restoring = false, pendingBackup = null, successMessage = "Backup restored.") },
                    onFailure = { error ->
                        state.copy(
                            restoring = false,
                            pendingBackup = backup,
                            importError = error.message ?: "Couldn't restore the backup. Existing data was not changed.",
                        )
                    },
                )
            }
        }
    }

    fun dismissPendingBackup() {
        if (!_backupUiState.value.restoring) _backupUiState.update { it.copy(pendingBackup = null) }
    }

    fun startExportCsv(uri: Uri) {
        if (_backupUiState.value.run { exporting || reading || restoring }) return
        _backupUiState.update {
            it.copy(exporting = true, successMessage = null, exportError = null, importError = null)
        }
        viewModelScope.launch {
            val result = backupManager.exportCsv(uri)
            _backupUiState.update {
                result.fold(
                    onSuccess = { filename -> it.copy(exporting = false, successMessage = "CSV exported as $filename.") },
                    onFailure = { error -> it.copy(exporting = false, exportError = error.message ?: "Couldn't export CSV.") },
                )
            }
        }
    }

    fun startReadCsv(uri: Uri) {
        if (_backupUiState.value.run { exporting || reading || restoring }) return
        _backupUiState.update {
            it.copy(reading = true, successMessage = null, importError = null, exportError = null)
        }
        viewModelScope.launch {
            val result = backupManager.readAndValidateCsv(uri)
            _backupUiState.update {
                when (result) {
                    is CsvReadResult.Ready ->
                        it.copy(
                            reading = false,
                            pendingCsvImport = result.preview,
                            pendingCsvFilename = result.filename,
                        )
                    is CsvReadResult.Failed -> it.copy(reading = false, importError = result.message)
                }
            }
        }
    }

    fun confirmCsvImport() {
        val current = _backupUiState.value
        val preview = current.pendingCsvImport ?: return
        if (current.exporting || current.reading || current.restoring) return
        _backupUiState.update { it.copy(restoring = true, importError = null) }
        viewModelScope.launch {
            val result = backupManager.importCsv(preview.spools)
            _backupUiState.update { state ->
                result.fold(
                    onSuccess = {
                        state.copy(
                            restoring = false,
                            pendingCsvImport = null,
                            successMessage = "Imported ${preview.spools.size} spools from CSV.",
                        )
                    },
                    onFailure = { error ->
                        state.copy(
                            restoring = false,
                            pendingCsvImport = preview,
                            importError = error.message ?: "Couldn't import CSV.",
                        )
                    },
                )
            }
        }
    }

    fun dismissPendingCsvImport() {
        if (!_backupUiState.value.restoring) _backupUiState.update { it.copy(pendingCsvImport = null) }
    }

    fun clearBackupMessages() {
        _backupUiState.update { it.copy(successMessage = null, exportError = null, importError = null) }
    }

    private suspend fun <T> attempt(block: suspend () -> T): Result<T> =
        try {
            Result.success(withContext(Dispatchers.IO) { block() })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }

    class Factory(
        private val repository: InventoryRepository,
        private val backupManager: BackupManager,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(InventoryViewModel::class.java)) {
                return InventoryViewModel(repository, backupManager) as T
            }
            throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
    }
}

private fun com.spoolbook.app.ui.forms.SpoolErrors.firstError(): String? =
    name ?: initialWeightG ?: customMaterial ?: color ?: purchasePrice

private fun com.spoolbook.app.ui.forms.PrintErrors.firstError(): String? = spoolId ?: projectName ?: quantity ?: gramsPerItem

private fun com.spoolbook.app.ui.forms.AdjustmentErrors.firstError(): String? = spoolId ?: amountG ?: reason
