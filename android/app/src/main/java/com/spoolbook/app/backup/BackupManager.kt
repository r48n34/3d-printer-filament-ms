package com.spoolbook.app.backup

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.spoolbook.app.data.InventoryRepository
import com.spoolbook.app.domain.Spool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

sealed interface BackupReadResult {
    data class Ready(
        val backup: ValidatedBackup,
        val preview: BackupPreview,
        val filename: String,
    ) : BackupReadResult

    data class Failed(
        val message: String,
    ) : BackupReadResult
}

sealed interface CsvReadResult {
    data class Ready(
        val preview: CsvImportPreview,
        val filename: String,
    ) : CsvReadResult

    data class Failed(
        val message: String,
    ) : CsvReadResult
}

class BackupManager(
    context: Context,
    private val repository: InventoryRepository,
) {
    private val resolver: ContentResolver = context.applicationContext.contentResolver

    /** Writes the user-facing JSON document. Data is never modified by an export. */
    suspend fun export(uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val exportedAt = repository.now()
                val snapshot = repository.snapshot()
                val contents = BackupCodec.encode(snapshot, exportedAt)
                val stream =
                    resolver.openOutputStream(uri, "wt")
                        ?: return@withContext Result.failure(IllegalStateException("The selected document could not be opened."))
                stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(contents)
                    writer.flush()
                }
                Result.success(displayName(uri, "backup.json"))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }

    suspend fun exportCsv(uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val snapshot = repository.snapshot()
                val contents = CsvCodec.encode(snapshot)
                val stream =
                    resolver.openOutputStream(uri, "wt")
                        ?: return@withContext Result.failure(IllegalStateException("The selected document could not be opened."))
                stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(contents)
                    writer.flush()
                }
                Result.success(displayName(uri, "spools.csv"))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }

    suspend fun readAndValidate(uri: Uri): BackupReadResult =
        withContext(Dispatchers.IO) {
            try {
                val filename = displayName(uri, "backup.json")
                val tooLarge = "This backup is too large to import."
                // Provider metadata counts bytes. Enforce the character limit while decoding UTF-8.
                val stream =
                    resolver.openInputStream(uri)
                        ?: return@withContext BackupReadResult.Failed("The selected file could not be opened.")
                val text =
                    stream.bufferedReader(Charsets.UTF_8).use { reader -> reader.readBackupText() }
                        ?: return@withContext BackupReadResult.Failed(tooLarge)
                when (val parsed = BackupCodec.parse(text)) {
                    is BackupParseResult.Invalid -> BackupReadResult.Failed(parsed.message)
                    is BackupParseResult.Valid -> BackupReadResult.Ready(parsed.backup, parsed.backup.preview(), filename)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                BackupReadResult.Failed("This backup could not be read. Check that the file is accessible and try again.")
            }
        }

    suspend fun readAndValidateCsv(uri: Uri): CsvReadResult =
        withContext(Dispatchers.IO) {
            try {
                val filename = displayName(uri, "spools.csv")
                val stream =
                    resolver.openInputStream(uri)
                        ?: return@withContext CsvReadResult.Failed("The selected file could not be opened.")
                val text =
                    stream.bufferedReader(Charsets.UTF_8).use { reader -> reader.readBackupText() }
                        ?: return@withContext CsvReadResult.Failed("This CSV file is too large to import.")
                when (val parsed = CsvCodec.parse(text, now = repository.now(), newId = repository::newId)) {
                    is CsvParseResult.Invalid -> CsvReadResult.Failed(parsed.message)
                    is CsvParseResult.Valid -> {
                        val existingIds =
                            repository
                                .snapshot()
                                .spools
                                .map { it.id }
                                .toSet()
                        val updateCount = parsed.spools.count { it.id in existingIds }
                        val newCount = parsed.spools.size - updateCount
                        CsvReadResult.Ready(
                            preview = CsvImportPreview(spools = parsed.spools, newCount = newCount, updateCount = updateCount),
                            filename = filename,
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                CsvReadResult.Failed("This CSV file could not be read. Check that the file is accessible and try again.")
            }
        }

    suspend fun restore(backup: ValidatedBackup): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                repository.replaceAll(backup.snapshot)
                Result.success(Unit)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }

    suspend fun importCsv(spools: List<Spool>): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                repository.importSpools(spools)
                Result.success(Unit)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }

    private fun displayName(
        uri: Uri,
        fallback: String,
    ): String {
        try {
            val cursor = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            try {
                if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() }?.let { return it }
                }
            } finally {
                cursor?.close()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Some document providers allow stream access without metadata access.
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: fallback
    }
}
