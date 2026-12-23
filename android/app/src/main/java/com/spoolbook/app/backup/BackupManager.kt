package com.spoolbook.app.backup

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.spoolbook.app.data.InventoryRepository
import com.spoolbook.app.domain.timestampForFilename
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Reader
import java.time.ZoneId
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
                Result.success("spoolbook-backup-${timestampForFilename(exportedAt, ZoneId.systemDefault())}.json")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }

    suspend fun readAndValidate(uri: Uri): BackupReadResult =
        withContext(Dispatchers.IO) {
            try {
                val filename = displayName(uri)
                val tooLarge = "This backup is too large to import."
                resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst() && !cursor.isNull(0) && cursor.getLong(0) > MAX_BACKUP_CHARACTERS) {
                        return@withContext BackupReadResult.Failed(tooLarge)
                    }
                }
                val stream =
                    resolver.openInputStream(uri)
                        ?: return@withContext BackupReadResult.Failed("The selected file could not be opened.")
                val text =
                    stream.bufferedReader(Charsets.UTF_8).use { reader -> readLimited(reader) }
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

    private fun displayName(uri: Uri): String {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) {
                cursor.getString(0)?.takeIf { it.isNotBlank() }?.let { return it }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "backup.json"
    }

    private fun readLimited(reader: Reader): String? {
        val builder = StringBuilder()
        val buffer = CharArray(16_384)
        var total = 0
        while (true) {
            val count = reader.read(buffer)
            if (count < 0) break
            total += count
            if (total > MAX_BACKUP_CHARACTERS) return null
            builder.append(buffer, 0, count)
        }
        return builder.toString()
    }
}
