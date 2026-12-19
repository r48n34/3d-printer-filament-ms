package com.spoolbook.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.spoolbook.app.backup.BackupManager
import com.spoolbook.app.backup.BackupReadResult
import com.spoolbook.app.backup.ValidatedBackup
import com.spoolbook.app.data.InventoryRepository
import com.spoolbook.app.data.InventorySnapshot
import com.spoolbook.app.domain.AdjustmentRecord
import com.spoolbook.app.domain.PrintRecord
import com.spoolbook.app.domain.Spool
import com.spoolbook.app.ui.forms.AdjustmentDraft
import com.spoolbook.app.ui.forms.PrintDraft
import com.spoolbook.app.ui.forms.SpoolDraft
import com.spoolbook.app.ui.forms.toAdjustment
import com.spoolbook.app.ui.forms.toPrint
import com.spoolbook.app.ui.forms.toSpool
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

/**
 * Coordinates the screens. Reads are exposed as one reactive snapshot so totals,
 * filters, history and detail always update together after a write.
 */
class InventoryViewModel(
    private val repository: InventoryRepository,
    private val backupManager: BackupManager,
) : ViewModel() {

    val inventory: StateFlow<InventorySnapshot?> = repository.inventory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    suspend fun saveSpool(draft: SpoolDraft, existingId: String?): Result<String> = attempt {
        val now = repository.now()
        val existing = existingId?.let { id ->
            repository.snapshot().spools.firstOrNull { it.id == id }
                ?: error("This spool is no longer available.")
        }
        val saved = draft.toSpool(existing, now, repository.newId())
        repository.saveSpool(saved)
        saved.id
    }

    suspend fun setArchived(spoolId: String, archived: Boolean): Result<Unit> = attempt {
        repository.setArchived(spoolId, archived)
    }

    suspend fun deleteSpool(spoolId: String): Result<Unit> = attempt {
        repository.deleteSpool(spoolId)
    }

    suspend fun savePrint(draft: PrintDraft, existingId: String?): Result<String> = attempt {
        val snapshot = repository.snapshot()
        val existing = existingId?.let { id ->
            snapshot.prints.firstOrNull { it.id == id }
                ?: error("This print record is no longer available.")
        }
        val target = snapshot.spools.firstOrNull { it.id == draft.spoolId }
            ?: error("Choose an available filament spool.")
        if (target.archivedAt != null && existing?.spoolId != target.id) {
            error("Restore this archived spool before logging to it.")
        }
        val now = repository.now()
        val saved = draft.toPrint(existing, now, repository.newId())
        repository.savePrint(saved)
        saved.id
    }

    suspend fun saveAdjustment(draft: AdjustmentDraft, existingId: String?): Result<String> = attempt {
        val snapshot = repository.snapshot()
        val existing = existingId?.let { id ->
            snapshot.adjustments.firstOrNull { it.id == id }
                ?: error("This adjustment is no longer available.")
        }
        val target = snapshot.spools.firstOrNull { it.id == draft.spoolId }
            ?: error("Choose an available filament spool.")
        if (target.archivedAt != null && existing?.spoolId != target.id) {
            error("Restore this archived spool before adjusting it.")
        }
        val now = repository.now()
        val saved = draft.toAdjustment(existing, now, repository.newId())
        repository.saveAdjustment(saved)
        saved.id
    }

    suspend fun deletePrint(printId: String): Result<Unit> = attempt {
        repository.deletePrint(printId)
    }

    suspend fun deleteAdjustment(adjustmentId: String): Result<Unit> = attempt {
        repository.deleteAdjustment(adjustmentId)
    }

    suspend fun deletePrintRecord(record: PrintRecord): Result<Unit> = deletePrint(record.id)

    suspend fun deleteAdjustmentRecord(record: AdjustmentRecord): Result<Unit> = deleteAdjustment(record.id)

    /** The dashboard shortcut always stamps "now" and records the selected spool. */
    suspend fun logQuickPrint(draft: PrintDraft): Result<PrintRecord> = attempt {
        val target = repository.snapshot().spools.firstOrNull { it.id == draft.spoolId }
            ?: error("Choose an available filament spool.")
        if (target.archivedAt != null) error("Restore this archived spool before logging to it.")
        val now = repository.now()
        val saved = draft.toPrint(existing = null, now = now, newId = repository.newId())
        repository.savePrint(saved)
        saved
    }

    suspend fun exportBackup(uri: Uri): Result<String> = backupManager.export(uri)

    suspend fun readBackup(uri: Uri): BackupReadResult = backupManager.readAndValidate(uri)

    suspend fun restoreBackup(backup: ValidatedBackup): Result<Unit> = backupManager.restore(backup)

    private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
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
