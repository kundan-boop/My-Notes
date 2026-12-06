package com.example.data.backup

import com.example.data.local.TagEntity

data class BackupCounts(
    val notes: Int = 0,
    val tags: Int = 0,
    val folders: Int = 0,
    val attachments: Int = 0,
    val reminders: Int = 0
)

data class BackupAttachmentRef(
    val fileName: String,
    val mimeType: String = "image/jpeg",
    val zipPath: String? = null,
    val base64Data: String? = null
)

data class BackupNoteDto(
    val id: String,
    val title: String = "",
    val content: String = "",
    val type: String = "text",
    val checklistJson: String = "[]",
    val colorHex: String = "",
    val tagsJson: String = "[]",
    val folderId: String? = null,
    val sortOrder: Int = 0,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val reminderAt: Long? = null,
    val reminderRepeat: String = "none",
    val reminderCustomDays: String = "",
    val attachmentsJson: String = "[]",
    val audioPath: String? = null,
    val audioDurationMs: Long = 0L,
    val isProtected: Boolean = false,
    // Never written in plain text for protected notes:
    val protectedPassword: String? = null,
    val protectedPayload: String? = null,
    val protectedSalt: String? = null,
    val protectedIv: String? = null,
    val protectedPasswordHash: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    // Legacy & ZIP/JSON attachment refs:
    val imageBase64List: List<String> = emptyList(),
    val attachmentRefs: List<BackupAttachmentRef> = emptyList(),
    val audioRef: BackupAttachmentRef? = null
)

data class BackupFolderDto(
    val id: String,
    val name: String,
    val colorHex: String = "#4F46E5",
    val createdAt: Long = System.currentTimeMillis()
)

data class BackupReminderDto(
    val noteId: String,
    val noteTitle: String,
    val reminderAt: Long,
    val repeatRule: String = "none",
    val customDays: String = ""
)

data class BackupVersionDto(
    val id: String,
    val noteId: String,
    val title: String = "",
    val content: String = "",
    val checklistJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis()
)

data class BackupTemplateDto(
    val id: String,
    val name: String,
    val description: String = "",
    val title: String = "",
    val content: String = "",
    val type: String = "text",
    val checklistJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis()
)

data class BackupSettingsDto(
    val viewMode: String = "grid",
    val themeMode: String = "system",
    val fontSize: String = "medium",
    val autoLockMinutes: Int = 5,
    val pinnedOrder: List<String> = emptyList()
    // Explicitly omits PIN, PIN hash, securityAnswer, protectedNotesPassword, and biometric flags
)

data class BackupPayload(
    val notes: List<BackupNoteDto> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val folders: List<BackupFolderDto> = emptyList(),
    val settings: BackupSettingsDto = BackupSettingsDto(),
    val reminders: List<BackupReminderDto> = emptyList(),
    val noteVersions: List<BackupVersionDto> = emptyList(),
    val templates: List<BackupTemplateDto> = emptyList()
)

data class BackupEnvelope(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appVersion: String = "2.0.0",
    val createdAt: Long = System.currentTimeMillis(),
    val deviceLabel: String = "",
    val counts: BackupCounts = BackupCounts(),
    val checksumSha256: String = "",
    val encrypted: Boolean = false,
    val encryptionSalt: String? = null,
    val encryptionIv: String? = null,
    val encryptedPayloadBase64: String? = null,
    val payload: BackupPayload? = null
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 4
    }
}

enum class BackupEngineState {
    IDLE,
    SYNCING,
    SUCCESS,
    PENDING,
    FAILED
}

data class BackupHistoryEntry(
    val id: String,
    val fileName: String,
    val dateStr: String,
    val lastModified: Long,
    val sizeBytes: Long,
    val noteCount: Int? = null,
    val source: BackupDestinationSource,
    val localPathOrUri: String? = null,
    val driveFileId: String? = null,
    val isEncrypted: Boolean = false
)

enum class BackupDestinationSource {
    LOCAL_PRIVATE,
    LOCAL_SAF,
    GOOGLE_DRIVE
}

data class BackupStatusSnapshot(
    val state: BackupEngineState = BackupEngineState.IDLE,
    val statusReason: String = "Ready",
    val lastSuccessTime: Long = 0L,
    val lastDestinations: String = "",
    val isDirty: Boolean = false,
    val isOnline: Boolean = true,
    val localEnabled: Boolean = true,
    val localFolderName: String = "App Private Backup Folder",
    val localTreeUri: String = "",
    val driveEnabled: Boolean = false,
    val driveAccountEmail: String = "",
    val driveFolderName: String = "MyNotesBackups",
    val driveFolderId: String = "",
    val driveNeedsReauth: Boolean = false,
    val encryptEnabled: Boolean = false,
    val retryAttempt: Int = 0,
    val history: List<BackupHistoryEntry> = emptyList(),
    val undoRestoreExpiresAt: Long = 0L,
    val undoRestoreLabel: String = ""
)

enum class RestoreMode {
    MERGE,
    REPLACE
}

data class ParsedBackupResult(
    val schemaVersion: Int,
    val createdAt: Long,
    val deviceLabel: String,
    val counts: BackupCounts,
    val payload: BackupPayload,
    val rawZipBytes: ByteArray? = null,
    val migratedFromVersion: Int? = null
)

data class RestorePreview(
    val fileName: String,
    val schemaVersion: Int,
    val createdAt: Long,
    val deviceLabel: String,
    val noteCount: Int,
    val tagCount: Int,
    val folderCount: Int,
    val attachmentCount: Int,
    val checksumValid: Boolean,
    val migratedFromVersion: Int? = null,
    val needsPassphrase: Boolean = false,
    val parsedResult: ParsedBackupResult? = null,
    val rawBytes: ByteArray? = null
)

data class BackupDataDto(
    val appVersion: String = "2.0",
    val exportedAt: Long = System.currentTimeMillis(),
    val notes: List<BackupNoteDto>,
    val tags: List<TagEntity>
)

data class DraftRecoveryData(
    val noteId: String,
    val isNewNote: Boolean,
    val title: String,
    val contentHtml: String,
    val type: String,
    val checklistJson: String,
    val colorHex: String,
    val tagsJson: String,
    val savedAt: Long
)
