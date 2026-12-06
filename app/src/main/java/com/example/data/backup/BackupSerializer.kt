package com.example.data.backup

import android.content.Context
import android.os.Build
import android.util.Base64
import com.example.BuildConfig
import com.example.data.local.Converters
import com.example.data.local.FolderEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NoteTemplateEntity
import com.example.data.local.NoteVersionEntity
import com.example.data.local.TagEntity
import com.example.data.repository.FullBackupData
import com.example.data.repository.SettingsRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.first
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BuiltBackupPackage(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
    val sha256: String,
    val noteCount: Int,
    val isZip: Boolean
)

object BackupSerializer {
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val envelopeAdapter = moshi.adapter(BackupEnvelope::class.java)
    private val payloadAdapter = moshi.adapter(BackupPayload::class.java)
    private val legacyAdapter = moshi.adapter(BackupDataDto::class.java)

    private const val ENCRYPTED_NOTE_PREFIX = "__ENC_V4__:"

    fun getLocalDateString(timeMs: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timeMs))
    }

    fun isAppBackupFileName(name: String): Boolean {
        return Regex("^MyNotes-Backup-\\d{4}-\\d{2}-\\d{2}\\.(json|zip)$").matches(name)
    }

    fun extractDateFromFileName(name: String): String? {
        val m = Regex("^MyNotes-Backup-(\\d{4}-\\d{2}-\\d{2})\\.(json|zip)$").find(name)
        return m?.groupValues?.getOrNull(1)
    }

    suspend fun buildBackupPackage(
        context: Context,
        notes: List<NoteEntity>,
        tags: List<TagEntity>,
        settingsRepo: SettingsRepository,
        passphrase: String? = null,
        folders: List<FolderEntity> = emptyList(),
        versions: List<NoteVersionEntity> = emptyList(),
        customTemplates: List<NoteTemplateEntity> = emptyList()
    ): BuiltBackupPackage {
        val masterPass = settingsRepo.protectedNotesPassword.first().ifBlank { "1234" }
        val viewMode = settingsRepo.viewMode.first()
        val themeMode = settingsRepo.themeMode.first()
        val fontSize = settingsRepo.fontSize.first()
        val autoLockMinutes = settingsRepo.autoLockMinutes.first()
        val pinnedOrder = settingsRepo.pinnedOrder.first()

        val binaryEntries = linkedMapOf<String, ByteArray>()
        var totalAttachments = 0

        val backupNotes = notes.map { note ->
            val attachmentPaths = Converters.jsonToStringList(note.attachmentsJson)
            val attachmentRefs = mutableListOf<BackupAttachmentRef>()
            attachmentPaths.forEachIndexed { idx, path ->
                val file = File(path)
                if (file.exists() && file.canRead()) {
                    val fileBytes = runCatching { file.readBytes() }.getOrNull()
                    if (fileBytes != null && fileBytes.isNotEmpty()) {
                        val safeName = "note_${note.id}_${idx}_${file.name}"
                        val zipPath = "attachments/$safeName"
                        binaryEntries[zipPath] = fileBytes
                        attachmentRefs.add(
                            BackupAttachmentRef(
                                fileName = safeName,
                                mimeType = "image/jpeg",
                                zipPath = zipPath
                            )
                        )
                        totalAttachments++
                    }
                }
            }

            var audioRef: BackupAttachmentRef? = null
            if (!note.audioPath.isNullOrBlank()) {
                val audioFile = File(note.audioPath)
                if (audioFile.exists() && audioFile.canRead()) {
                    val audioBytes = runCatching { audioFile.readBytes() }.getOrNull()
                    if (audioBytes != null && audioBytes.isNotEmpty()) {
                        val safeName = "audio_${note.id}_${audioFile.name}"
                        val zipPath = "attachments/$safeName"
                        binaryEntries[zipPath] = audioBytes
                        audioRef = BackupAttachmentRef(
                            fileName = safeName,
                            mimeType = "audio/mp4",
                            zipPath = zipPath
                        )
                        totalAttachments++
                    }
                }
            }

            if (note.isProtected) {
                val effectivePass = note.protectedPassword?.takeIf { it.isNotBlank() } ?: masterPass
                val sealed = BackupCrypto.encryptProtectedNote(
                    title = note.title,
                    content = note.content,
                    checklistJson = note.checklistJson,
                    password = effectivePass
                )
                BackupNoteDto(
                    id = note.id,
                    title = "",
                    content = "",
                    type = note.type,
                    checklistJson = "[]",
                    colorHex = note.colorHex,
                    tagsJson = note.tagsJson,
                    folderId = note.folderId,
                    sortOrder = note.sortOrder,
                    isPinned = note.isPinned,
                    isArchived = note.isArchived,
                    isTrashed = note.isTrashed,
                    trashedAt = note.trashedAt,
                    reminderAt = note.reminderAt,
                    reminderRepeat = note.reminderRepeat,
                    reminderCustomDays = note.reminderCustomDays,
                    attachmentsJson = note.attachmentsJson,
                    audioPath = note.audioPath,
                    audioDurationMs = note.audioDurationMs,
                    isProtected = true,
                    protectedPassword = null,
                    protectedPayload = sealed.cipherBase64,
                    protectedSalt = sealed.saltBase64,
                    protectedIv = sealed.ivBase64,
                    protectedPasswordHash = BackupCrypto.sha256Hex(effectivePass),
                    createdAt = note.createdAt,
                    updatedAt = note.updatedAt,
                    attachmentRefs = attachmentRefs,
                    audioRef = audioRef
                )
            } else {
                BackupNoteDto(
                    id = note.id,
                    title = note.title,
                    content = note.content,
                    type = note.type,
                    checklistJson = note.checklistJson,
                    colorHex = note.colorHex,
                    tagsJson = note.tagsJson,
                    folderId = note.folderId,
                    sortOrder = note.sortOrder,
                    isPinned = note.isPinned,
                    isArchived = note.isArchived,
                    isTrashed = note.isTrashed,
                    trashedAt = note.trashedAt,
                    reminderAt = note.reminderAt,
                    reminderRepeat = note.reminderRepeat,
                    reminderCustomDays = note.reminderCustomDays,
                    attachmentsJson = note.attachmentsJson,
                    audioPath = note.audioPath,
                    audioDurationMs = note.audioDurationMs,
                    isProtected = false,
                    protectedPassword = null,
                    createdAt = note.createdAt,
                    updatedAt = note.updatedAt,
                    attachmentRefs = attachmentRefs,
                    audioRef = audioRef
                )
            }
        }

        val reminders = notes.mapNotNull { n ->
            val remAt = n.reminderAt
            if (remAt != null && !n.isTrashed) {
                BackupReminderDto(
                    noteId = n.id,
                    noteTitle = if (n.isProtected) "Protected Note" else n.title,
                    reminderAt = remAt,
                    repeatRule = n.reminderRepeat,
                    customDays = n.reminderCustomDays
                )
            } else null
        }

        val protectedNoteIds = notes.filter { it.isProtected }.map { it.id }.toSet()
        val backupVersions = versions
            .filter { !protectedNoteIds.contains(it.noteId) }
            .groupBy { it.noteId }
            .values
            .flatMap { list -> list.sortedByDescending { it.createdAt }.take(10) }
            .map { v ->
                BackupVersionDto(
                    id = v.id,
                    noteId = v.noteId,
                    title = v.title,
                    content = v.content,
                    checklistJson = v.checklistJson,
                    createdAt = v.createdAt
                )
            }

        val backupFolders = folders.map { f ->
            BackupFolderDto(id = f.id, name = f.name, colorHex = f.colorHex, createdAt = f.createdAt)
        }

        val backupTemplates = customTemplates.filter { !it.isBuiltIn }.map { t ->
            BackupTemplateDto(
                id = t.id,
                name = t.name,
                description = t.description,
                title = t.title,
                content = t.content,
                type = t.type,
                checklistJson = t.checklistJson,
                createdAt = t.createdAt
            )
        }

        val payload = BackupPayload(
            notes = backupNotes,
            tags = tags,
            folders = backupFolders,
            settings = BackupSettingsDto(
                viewMode = viewMode,
                themeMode = themeMode,
                fontSize = fontSize,
                autoLockMinutes = autoLockMinutes,
                pinnedOrder = pinnedOrder
            ),
            reminders = reminders,
            noteVersions = backupVersions,
            templates = backupTemplates
        )

        val canonicalPayloadJson = payloadAdapter.toJson(payload)
        val payloadChecksum = computePayloadAndBinaryChecksum(canonicalPayloadJson, binaryEntries)

        val useEncryption = !passphrase.isNullOrBlank()
        val envelope = if (useEncryption) {
            val enc = BackupCrypto.encryptWithPassphrase(canonicalPayloadJson.toByteArray(Charsets.UTF_8), passphrase!!)
            BackupEnvelope(
                schemaVersion = BackupEnvelope.CURRENT_SCHEMA_VERSION,
                appVersion = BuildConfig.VERSION_NAME,
                createdAt = System.currentTimeMillis(),
                deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                counts = BackupCounts(
                    notes = notes.size,
                    tags = tags.size,
                    folders = backupFolders.size,
                    attachments = totalAttachments,
                    reminders = reminders.size
                ),
                checksumSha256 = payloadChecksum,
                encrypted = true,
                encryptionSalt = enc.saltBase64,
                encryptionIv = enc.ivBase64,
                encryptedPayloadBase64 = enc.cipherBase64,
                payload = null
            )
        } else {
            BackupEnvelope(
                schemaVersion = BackupEnvelope.CURRENT_SCHEMA_VERSION,
                appVersion = BuildConfig.VERSION_NAME,
                createdAt = System.currentTimeMillis(),
                deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                counts = BackupCounts(
                    notes = notes.size,
                    tags = tags.size,
                    folders = backupFolders.size,
                    attachments = totalAttachments,
                    reminders = reminders.size
                ),
                checksumSha256 = payloadChecksum,
                encrypted = false,
                payload = payload
            )
        }

        val envelopeJsonBytes = envelopeAdapter.toJson(envelope).toByteArray(Charsets.UTF_8)
        val today = getLocalDateString()

        return if (binaryEntries.isNotEmpty()) {
            val baos = ByteArrayOutputStream()
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("backup.json"))
                zos.write(envelopeJsonBytes)
                zos.closeEntry()

                binaryEntries.forEach { (zipPath, data) ->
                    val finalData = if (useEncryption) {
                        val enc = BackupCrypto.encryptWithPassphrase(data, passphrase!!)
                        "${enc.saltBase64}:${enc.ivBase64}:${enc.cipherBase64}".toByteArray(Charsets.UTF_8)
                    } else data
                    zos.putNextEntry(ZipEntry(zipPath))
                    zos.write(finalData)
                    zos.closeEntry()
                }
            }
            val zipBytes = baos.toByteArray()
            BuiltBackupPackage(
                fileName = "MyNotes-Backup-$today.zip",
                mimeType = "application/zip",
                bytes = zipBytes,
                sha256 = BackupCrypto.sha256Hex(zipBytes),
                noteCount = notes.size,
                isZip = true
            )
        } else {
            BuiltBackupPackage(
                fileName = "MyNotes-Backup-$today.json",
                mimeType = "application/json",
                bytes = envelopeJsonBytes,
                sha256 = BackupCrypto.sha256Hex(envelopeJsonBytes),
                noteCount = notes.size,
                isZip = false
            )
        }
    }

    private fun computePayloadAndBinaryChecksum(
        canonicalPayloadJson: String,
        binaryEntries: Map<String, ByteArray>
    ): String {
        val sb = StringBuilder(canonicalPayloadJson)
        binaryEntries.toSortedMap().forEach { (path, bytes) ->
            sb.append("|").append(path).append(":").append(BackupCrypto.sha256Hex(bytes))
        }
        return BackupCrypto.sha256Hex(sb.toString())
    }

    private fun isZipBytes(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()
    }

    fun inspectBackupBytes(
        fileName: String,
        bytes: ByteArray,
        passphrase: String? = null
    ): Result<RestorePreview> = runCatching {
        val binaryEntries = linkedMapOf<String, ByteArray>()
        val jsonText: String

        if (isZipBytes(bytes)) {
            var foundJson: String? = null
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val entryBytes = zis.readBytes()
                        if (entry.name == "backup.json") {
                            foundJson = entryBytes.toString(Charsets.UTF_8)
                        } else if (entry.name.startsWith("attachments/")) {
                            binaryEntries[entry.name] = entryBytes
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            jsonText = foundJson ?: throw IllegalArgumentException("ZIP backup is missing backup.json")
        } else {
            jsonText = bytes.toString(Charsets.UTF_8)
        }

        // Try current BackupEnvelope format first
        val envelope = runCatching { envelopeAdapter.fromJson(jsonText) }.getOrNull()
        if (envelope != null && (envelope.payload != null || envelope.encrypted)) {
            if (envelope.encrypted) {
                if (passphrase.isNullOrBlank()) {
                    return@runCatching RestorePreview(
                        fileName = fileName,
                        schemaVersion = envelope.schemaVersion,
                        createdAt = envelope.createdAt,
                        deviceLabel = envelope.deviceLabel,
                        noteCount = envelope.counts.notes,
                        tagCount = envelope.counts.tags,
                        folderCount = envelope.counts.folders,
                        attachmentCount = envelope.counts.attachments,
                        checksumValid = true,
                        needsPassphrase = true,
                        rawBytes = bytes
                    )
                }
                val decryptedBytes = BackupCrypto.decryptWithPassphrase(
                    saltBase64 = envelope.encryptionSalt ?: throw IllegalArgumentException("Missing encryption salt"),
                    ivBase64 = envelope.encryptionIv ?: throw IllegalArgumentException("Missing encryption IV"),
                    cipherBase64 = envelope.encryptedPayloadBase64 ?: throw IllegalArgumentException("Missing encrypted payload"),
                    passphrase = passphrase
                )
                val decryptedJson = decryptedBytes.toString(Charsets.UTF_8)
                val payload = payloadAdapter.fromJson(decryptedJson)
                    ?: throw IllegalArgumentException("Corrupted backup payload")

                // Decrypt encrypted ZIP attachments if any
                val decryptedBinaries = linkedMapOf<String, ByteArray>()
                binaryEntries.forEach { (k, v) ->
                    val rawStr = v.toString(Charsets.UTF_8)
                    val parts = rawStr.split(":")
                    decryptedBinaries[k] = if (parts.size == 3) {
                        BackupCrypto.decryptWithPassphrase(parts[0], parts[1], parts[2], passphrase)
                    } else v
                }

                val expectedChecksum = computePayloadAndBinaryChecksum(
                    payloadAdapter.toJson(payload),
                    decryptedBinaries
                )
                val checksumOk = envelope.checksumSha256.isBlank() ||
                    envelope.checksumSha256.equals(expectedChecksum, ignoreCase = true)

                val migrated = migratePayloadIfNeeded(envelope.schemaVersion, payload)
                return@runCatching RestorePreview(
                    fileName = fileName,
                    schemaVersion = BackupEnvelope.CURRENT_SCHEMA_VERSION,
                    createdAt = envelope.createdAt,
                    deviceLabel = envelope.deviceLabel,
                    noteCount = migrated.notes.size,
                    tagCount = migrated.tags.size,
                    folderCount = migrated.folders.size,
                    attachmentCount = envelope.counts.attachments,
                    checksumValid = checksumOk,
                    migratedFromVersion = if (envelope.schemaVersion < BackupEnvelope.CURRENT_SCHEMA_VERSION) envelope.schemaVersion else null,
                    needsPassphrase = false,
                    parsedResult = ParsedBackupResult(
                        schemaVersion = BackupEnvelope.CURRENT_SCHEMA_VERSION,
                        createdAt = envelope.createdAt,
                        deviceLabel = envelope.deviceLabel,
                        counts = envelope.counts,
                        payload = migrated,
                        rawZipBytes = packBinaryMapAsTemporaryResult(decryptedBinaries),
                        migratedFromVersion = if (envelope.schemaVersion < BackupEnvelope.CURRENT_SCHEMA_VERSION) envelope.schemaVersion else null
                    ),
                    rawBytes = bytes
                )
            } else {
                val payload = envelope.payload ?: throw IllegalArgumentException("Backup payload is empty")
                val expectedChecksum = computePayloadAndBinaryChecksum(
                    payloadAdapter.toJson(payload),
                    binaryEntries
                )
                val checksumOk = envelope.checksumSha256.isBlank() ||
                    envelope.checksumSha256.equals(expectedChecksum, ignoreCase = true)

                val migrated = migratePayloadIfNeeded(envelope.schemaVersion, payload)
                return@runCatching RestorePreview(
                    fileName = fileName,
                    schemaVersion = BackupEnvelope.CURRENT_SCHEMA_VERSION,
                    createdAt = envelope.createdAt,
                    deviceLabel = envelope.deviceLabel,
                    noteCount = migrated.notes.size,
                    tagCount = migrated.tags.size,
                    folderCount = migrated.folders.size,
                    attachmentCount = envelope.counts.attachments,
                    checksumValid = checksumOk,
                    migratedFromVersion = if (envelope.schemaVersion < BackupEnvelope.CURRENT_SCHEMA_VERSION) envelope.schemaVersion else null,
                    needsPassphrase = false,
                    parsedResult = ParsedBackupResult(
                        schemaVersion = BackupEnvelope.CURRENT_SCHEMA_VERSION,
                        createdAt = envelope.createdAt,
                        deviceLabel = envelope.deviceLabel,
                        counts = envelope.counts,
                        payload = migrated,
                        rawZipBytes = packBinaryMapAsTemporaryResult(binaryEntries),
                        migratedFromVersion = if (envelope.schemaVersion < BackupEnvelope.CURRENT_SCHEMA_VERSION) envelope.schemaVersion else null
                    ),
                    rawBytes = bytes
                )
            }
        }

        // Legacy fallback: migrate v1/v2 BackupDataDto automatically
        val legacy = runCatching { legacyAdapter.fromJson(jsonText) }.getOrNull()
            ?: throw IllegalArgumentException("Unrecognized or corrupted backup file")

        val migratedPayload = BackupPayload(
            notes = legacy.notes,
            tags = legacy.tags
        )
        val attachmentCount = legacy.notes.sumOf { it.imageBase64List.size }
        RestorePreview(
            fileName = fileName,
            schemaVersion = BackupEnvelope.CURRENT_SCHEMA_VERSION,
            createdAt = legacy.exportedAt,
            deviceLabel = "Legacy Backup (v${legacy.appVersion})",
            noteCount = migratedPayload.notes.size,
            tagCount = migratedPayload.tags.size,
            folderCount = 0,
            attachmentCount = attachmentCount,
            checksumValid = true,
            migratedFromVersion = 2,
            needsPassphrase = false,
            parsedResult = ParsedBackupResult(
                schemaVersion = BackupEnvelope.CURRENT_SCHEMA_VERSION,
                createdAt = legacy.exportedAt,
                deviceLabel = "Legacy Backup",
                counts = BackupCounts(
                    notes = migratedPayload.notes.size,
                    tags = migratedPayload.tags.size,
                    attachments = attachmentCount
                ),
                payload = migratedPayload,
                migratedFromVersion = 2
            ),
            rawBytes = bytes
        )
    }

    private fun migratePayloadIfNeeded(fromVersion: Int, payload: BackupPayload): BackupPayload {
        if (fromVersion >= BackupEnvelope.CURRENT_SCHEMA_VERSION) return payload
        // Forward-migrate older v3/v2 payloads cleanly
        return payload.copy(
            notes = payload.notes.map { note ->
                note.copy(
                    colorHex = note.colorHex.ifBlank { "default" },
                    reminderRepeat = note.reminderRepeat.ifBlank { "none" }
                )
            }
        )
    }

    private fun packBinaryMapAsTemporaryResult(entries: Map<String, ByteArray>): ByteArray? {
        if (entries.isEmpty()) return null
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            entries.forEach { (k, v) ->
                zos.putNextEntry(ZipEntry(k))
                zos.write(v)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun unpackBinaryMap(packed: ByteArray?): Map<String, ByteArray> {
        if (packed == null || packed.isEmpty()) return emptyMap()
        val map = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(packed)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    map[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return map
    }

    suspend fun materializeRestoredData(
        context: Context,
        parsed: ParsedBackupResult,
        settingsRepo: SettingsRepository
    ): Pair<List<NoteEntity>, List<TagEntity>> {
        val full = materializeRestoredFullData(context, parsed, settingsRepo)
        return Pair(full.notes, full.tags)
    }

    suspend fun materializeRestoredFullData(
        context: Context,
        parsed: ParsedBackupResult,
        settingsRepo: SettingsRepository
    ): FullBackupData {
        val imagesDir = File(context.filesDir, "note_images").apply { if (!exists()) mkdirs() }
        val voiceDir = File(context.filesDir, "voice_notes").apply { if (!exists()) mkdirs() }
        val binaryMap = unpackBinaryMap(parsed.rawZipBytes)
        val masterPass = settingsRepo.protectedNotesPassword.first().ifBlank { "1234" }

        val restoredNotes = parsed.payload.notes.map { dto ->
            val restoredPaths = mutableListOf<String>()

            // Restore from ZIP attachmentRefs first
            dto.attachmentRefs.forEachIndexed { idx, ref ->
                val bytes = ref.zipPath?.let { binaryMap[it] }
                    ?: ref.base64Data?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }
                if (bytes != null && bytes.isNotEmpty()) {
                    val outFile = File(imagesDir, "restored_${dto.id}_$idx.jpg")
                    outFile.writeBytes(bytes)
                    restoredPaths.add(outFile.absolutePath)
                }
            }

            // Fallback to legacy imageBase64List
            if (restoredPaths.isEmpty() && dto.imageBase64List.isNotEmpty()) {
                dto.imageBase64List.forEachIndexed { idx, b64 ->
                    runCatching {
                        val bytes = Base64.decode(b64, Base64.NO_WRAP)
                        val outFile = File(imagesDir, "restored_${dto.id}_$idx.jpg")
                        outFile.writeBytes(bytes)
                        restoredPaths.add(outFile.absolutePath)
                    }
                }
            }

            var restoredAudioPath = dto.audioPath
            dto.audioRef?.let { ref ->
                val bytes = ref.zipPath?.let { binaryMap[it] }
                if (bytes != null && bytes.isNotEmpty()) {
                    val audioFile = File(voiceDir, "restored_${dto.id}_${ref.fileName}")
                    audioFile.writeBytes(bytes)
                    restoredAudioPath = audioFile.absolutePath
                }
            }

            val finalAttachmentsJson = if (restoredPaths.isNotEmpty()) {
                Converters.stringListToJson(restoredPaths)
            } else {
                dto.attachmentsJson
            }

            // Decrypt protected note if possible using master password; otherwise keep sealed envelope
            var finalTitle = dto.title
            var finalContent = dto.content
            var finalChecklistJson = dto.checklistJson
            var finalProtectedPass = dto.protectedPassword

            if (dto.isProtected && !dto.protectedPayload.isNullOrBlank() &&
                !dto.protectedSalt.isNullOrBlank() && !dto.protectedIv.isNullOrBlank()
            ) {
                val decrypted = BackupCrypto.decryptProtectedNote(
                    saltBase64 = dto.protectedSalt,
                    ivBase64 = dto.protectedIv,
                    cipherBase64 = dto.protectedPayload,
                    password = masterPass
                )
                if (decrypted != null) {
                    finalTitle = decrypted.title
                    finalContent = decrypted.content
                    finalChecklistJson = decrypted.checklistJson
                } else {
                    finalTitle = "Protected Note"
                    finalContent = "$ENCRYPTED_NOTE_PREFIX${dto.protectedSalt}:${dto.protectedIv}:${dto.protectedPayload}"
                    finalChecklistJson = "[]"
                    finalProtectedPass = dto.protectedPasswordHash
                }
            }

            NoteEntity(
                id = dto.id,
                title = finalTitle,
                content = finalContent,
                type = dto.type,
                checklistJson = finalChecklistJson,
                colorHex = dto.colorHex,
                tagsJson = dto.tagsJson,
                folderId = dto.folderId,
                sortOrder = dto.sortOrder,
                isPinned = dto.isPinned,
                isArchived = dto.isArchived,
                isTrashed = dto.isTrashed,
                trashedAt = dto.trashedAt,
                reminderAt = dto.reminderAt,
                reminderRepeat = dto.reminderRepeat.ifBlank { "none" },
                reminderCustomDays = dto.reminderCustomDays,
                attachmentsJson = finalAttachmentsJson,
                audioPath = restoredAudioPath,
                audioDurationMs = dto.audioDurationMs,
                isProtected = dto.isProtected,
                protectedPassword = finalProtectedPass,
                createdAt = dto.createdAt,
                updatedAt = dto.updatedAt
            )
        }

        val restoredFolders = parsed.payload.folders.map { f ->
            FolderEntity(id = f.id, name = f.name, colorHex = f.colorHex, createdAt = f.createdAt)
        }
        val restoredVersions = parsed.payload.noteVersions.map { v ->
            NoteVersionEntity(
                id = v.id,
                noteId = v.noteId,
                title = v.title,
                content = v.content,
                checklistJson = v.checklistJson,
                createdAt = v.createdAt
            )
        }
        val restoredTemplates = parsed.payload.templates.map { t ->
            NoteTemplateEntity(
                id = t.id,
                name = t.name,
                description = t.description,
                title = t.title,
                content = t.content,
                type = t.type,
                checklistJson = t.checklistJson,
                isBuiltIn = false,
                createdAt = t.createdAt
            )
        }

        return FullBackupData(
            notes = restoredNotes,
            tags = parsed.payload.tags,
            folders = restoredFolders,
            versions = restoredVersions,
            templates = restoredTemplates
        )
    }

    fun tryDecryptSealedNoteContent(content: String, password: String): BackupCrypto.ProtectedNotePlaintext? {
        if (!content.startsWith(ENCRYPTED_NOTE_PREFIX)) return null
        val parts = content.removePrefix(ENCRYPTED_NOTE_PREFIX).split(":")
        if (parts.size != 3) return null
        return BackupCrypto.decryptProtectedNote(parts[0], parts[1], parts[2], password)
    }

    fun isSealedEncryptedNote(note: NoteEntity): Boolean {
        return note.isProtected && note.content.startsWith(ENCRYPTED_NOTE_PREFIX)
    }
}
