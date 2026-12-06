package com.example.data.backup

import android.content.Context
import com.example.data.local.NoteEntity
import com.example.data.local.TagEntity

data class BackupDataDto(
    val appVersion: String = "2.0",
    val exportedAt: Long = System.currentTimeMillis(),
    val notes: List<BackupNoteDto>,
    val tags: List<TagEntity>
)

/**
 * Legacy compatibility shim: all backup/restore operations delegate to BackupService (single engine).
 */
object BackupManager {
    fun getTodayDateString(): String = BackupSerializer.getLocalDateString()

    suspend fun exportPackage(context: Context): BuiltBackupPackage {
        return BackupService.getInstance(context).exportUnencryptedSharePackage()
    }

    suspend fun parseBackupBytes(context: Context, fileName: String, bytes: ByteArray, passphrase: String? = null): Result<RestorePreview> {
        return BackupSerializer.inspectBackupBytes(fileName, bytes, passphrase)
    }
}
