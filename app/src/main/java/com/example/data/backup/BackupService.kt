package com.example.data.backup

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.local.AppDatabase
import com.example.data.repository.NotesRepository
import com.example.data.repository.SettingsRepository
import com.example.util.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Single Backup Engine (A1-A9):
 * Owns all backup creation, verification, local SAF & Google Drive sync, 7-day rolling rotation,
 * offline retry queue, restore preview/merge/replace, 24h undo snapshot, and passphrase encryption.
 */
class BackupService private constructor(private val appContext: Context) {

    companion object {
        @Volatile
        private var INSTANCE: BackupService? = null

        private const val PRIVATE_BACKUP_DIR = "mynotes_backups"
        private const val PRE_RESTORE_SNAPSHOT_FILE = "pre_restore_snapshot.json"
        private const val RETRY_WORK_NAME = "mynotes_backup_retry"
        private const val DEBOUNCE_DELAY_MS = 10_000L
        private const val MAX_RETAINED_DAYS = 7

        private val BACKOFF_DELAYS_SEC = longArrayOf(30L, 120L, 600L, 3600L)

        fun getInstance(context: Context): BackupService {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: BackupService(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val backupMutex = Mutex()
    private val db = AppDatabase.getDatabase(appContext)
    val settingsRepo = SettingsRepository(appContext)
    private val notesRepo = NotesRepository(
        noteDao = db.noteDao(),
        tagDao = db.tagDao(),
        settingsRepository = settingsRepo,
        folderDao = db.folderDao(),
        noteVersionDao = db.noteVersionDao(),
        noteTemplateDao = db.noteTemplateDao()
    )
    val driveClient = GoogleDriveClient()

    private val _status = MutableStateFlow(BackupStatusSnapshot())
    val status: StateFlow<BackupStatusSnapshot> = _status.asStateFlow()

    private var debounceJob: Job? = null
    private var lastAccessToken: String? = null
    private var networkCallbackRegistered = false

    init {
        registerNetworkMonitor()
        scope.launch {
            syncSnapshotFromPrefs()
            refreshHistory()
        }
    }

    private fun isNetworkOnline(): Boolean {
        return runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    private fun registerNetworkMonitor() {
        if (networkCallbackRegistered) return
        runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val wasOffline = MutableStateFlow(!isNetworkOnline())
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val becameOnline = wasOffline.getAndSetFalse()
                    updateStatus { it.copy(isOnline = true) }
                    if (becameOnline) {
                        scope.launch {
                            val dirty = settingsRepo.isDataDirty.first() || SettingsRepository.isDirtyInMemory
                            val state = settingsRepo.backupState.first()
                            if (dirty || state == "PENDING") {
                                performBackup(force = false, trigger = "network_online")
                            }
                        }
                    }
                }

                override fun onLost(network: Network) {
                    wasOffline.value = true
                    updateStatus { it.copy(isOnline = isNetworkOnline()) }
                }
            })
            networkCallbackRegistered = true
        }
    }

    private fun MutableStateFlow<Boolean>.getAndSetFalse(): Boolean {
        val prev = value
        value = false
        return prev
    }

    private inline fun updateStatus(transform: (BackupStatusSnapshot) -> BackupStatusSnapshot) {
        _status.value = transform(_status.value)
    }

    suspend fun syncSnapshotFromPrefs() {
        val stateStr = settingsRepo.backupState.first()
        val parsedState = runCatching { BackupEngineState.valueOf(stateStr) }.getOrDefault(BackupEngineState.IDLE)
        val reason = settingsRepo.backupStateReason.first()
        val lastTime = settingsRepo.lastBackupTime.first()
        val lastDest = settingsRepo.backupLastDestinations.first()
        val dirty = settingsRepo.isDataDirty.first() || SettingsRepository.isDirtyInMemory
        val localEnabled = settingsRepo.localBackupEnabled.first()
        val localTreeUri = settingsRepo.localBackupTreeUri.first()
        val localFolderName = settingsRepo.localBackupFolderName.first()
        val driveEnabled = settingsRepo.driveBackupEnabled.first()
        val driveEmail = settingsRepo.driveAccountEmail.first()
        val driveFolderName = settingsRepo.driveFolderName.first()
        val driveFolderId = settingsRepo.driveFolderId.first()
        val driveNeedsReauth = settingsRepo.driveNeedsReauth.first()
        val encryptEnabled = settingsRepo.backupEncryptEnabled.first()
        val retryAttempt = settingsRepo.backupRetryAttempt.first()
        val undoExpires = settingsRepo.undoRestoreExpiresAt.first()
        val undoLabel = settingsRepo.undoRestoreLabel.first()

        val validUndoExpires = if (undoExpires > System.currentTimeMillis() &&
            File(appContext.filesDir, PRE_RESTORE_SNAPSHOT_FILE).exists()
        ) undoExpires else 0L

        updateStatus {
            it.copy(
                state = parsedState,
                statusReason = reason.ifBlank { if (lastTime > 0) "Backed up" else "No backup yet" },
                lastSuccessTime = lastTime,
                lastDestinations = lastDest,
                isDirty = dirty,
                isOnline = isNetworkOnline(),
                localEnabled = localEnabled,
                localFolderName = localFolderName,
                localTreeUri = localTreeUri,
                driveEnabled = driveEnabled,
                driveAccountEmail = driveEmail,
                driveFolderName = driveFolderName,
                driveFolderId = driveFolderId,
                driveNeedsReauth = driveNeedsReauth,
                encryptEnabled = encryptEnabled,
                retryAttempt = retryAttempt,
                undoRestoreExpiresAt = validUndoExpires,
                undoRestoreLabel = if (validUndoExpires > 0L) undoLabel else ""
            )
        }
    }

    // A2 Trigger 1: Debounced 10s after last create/edit/delete/restore event
    fun notifyDataChanged() {
        val wasDirty = SettingsRepository.isDirtyInMemory || _status.value.isDirty
        SettingsRepository.isDirtyInMemory = true
        if (!_status.value.isDirty) {
            updateStatus { it.copy(isDirty = true) }
        }
        if (!wasDirty) {
            scope.launch {
                settingsRepo.setDataDirty(true)
            }
        }
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(DEBOUNCE_DELAY_MS)
            performBackup(force = false, trigger = "debounce_10s")
        }
    }

    // A2 Trigger 2: On app background / close if dirty
    fun backupOnBackgroundIfDirty() {
        if (SettingsRepository.isDirtyInMemory || _status.value.isDirty) {
            debounceJob?.cancel()
            scope.launch {
                performBackup(force = false, trigger = "background")
            }
        }
    }

    // A2 Trigger 3: Daily safety backup on first open of a new day + pending retry
    fun checkDailySafetyBackup() {
        scope.launch {
            syncSnapshotFromPrefs()
            val today = BackupSerializer.getLocalDateString()
            val lastDate = settingsRepo.lastBackupDateString.first()
            val dirty = settingsRepo.isDataDirty.first() || SettingsRepository.isDirtyInMemory
            val state = settingsRepo.backupState.first()
            if (lastDate != today || dirty || state == "PENDING") {
                performBackup(force = false, trigger = "daily_or_pending")
            }
        }
    }

    // A2 Trigger 4: Manual Backup Now
    suspend fun backupNow(): Boolean {
        debounceJob?.cancel()
        return performBackup(force = true, trigger = "manual")
    }

    suspend fun performBackup(force: Boolean = false, trigger: String = "auto"): Boolean = backupMutex.withLock {
        val localEnabled = settingsRepo.localBackupEnabled.first()
        val driveEnabled = settingsRepo.driveBackupEnabled.first()
        if (!force && !localEnabled && !driveEnabled) {
            return@withLock false
        }

        updateStatus { it.copy(state = BackupEngineState.SYNCING, statusReason = "Backing up ($trigger)...") }

        val fullData = notesRepo.getAllDataFullForBackup()
        val encryptEnabled = settingsRepo.backupEncryptEnabled.first()
        val passphrase = if (encryptEnabled) {
            BackupCrypto.unwrapPassphraseFromStorage(settingsRepo.backupEncryptedPassphrase.first())
                .takeIf { it.isNotBlank() }
        } else null

        val pkg = BackupSerializer.buildBackupPackage(
            context = appContext,
            notes = fullData.notes,
            tags = fullData.tags,
            settingsRepo = settingsRepo,
            passphrase = passphrase,
            folders = fullData.folders,
            versions = fullData.versions,
            customTemplates = fullData.templates
        )

        val completedDestinations = mutableListOf<String>()
        var failureReason: String? = null
        var isPendingOffline = false

        // Always maintain verified internal rolling snapshot + optional user-selected SAF folder
        val internalRes = writePrivateRollingBackup(pkg)
        if (internalRes.isFailure) {
            failureReason = internalRes.exceptionOrNull()?.localizedMessage ?: "Internal backup write failed"
        } else if (localEnabled) {
            val treeUriStr = settingsRepo.localBackupTreeUri.first()
            if (treeUriStr.isNotBlank()) {
                val safRes = writeSafRollingBackup(Uri.parse(treeUriStr), pkg)
                if (safRes.isSuccess) {
                    completedDestinations.add("Local Folder")
                } else {
                    failureReason = safRes.exceptionOrNull()?.localizedMessage ?: "Local folder write failed"
                }
            } else {
                completedDestinations.add("Local Storage")
            }
        }

        // Google Drive destination
        if (driveEnabled) {
            val driveFolderId = settingsRepo.driveFolderId.first()
            if (!isNetworkOnline()) {
                isPendingOffline = true
                failureReason = "Offline — queued for automatic retry when online"
            } else if (driveFolderId.isBlank()) {
                failureReason = "Select a Google Drive backup folder first"
            } else {
                val driveRes = uploadToDriveWithVerification(driveFolderId, pkg)
                if (driveRes.isSuccess) {
                    completedDestinations.add("Google Drive")
                    settingsRepo.setDriveBackupConfig(needsReauth = false)
                } else {
                    val ex = driveRes.exceptionOrNull()
                    if (ex is UnauthorizedDriveException) {
                        settingsRepo.setDriveBackupConfig(needsReauth = true)
                        failureReason = "Google Drive session expired — reconnect required"
                    } else if (!isNetworkOnline()) {
                        isPendingOffline = true
                        failureReason = "Offline — queued for automatic retry"
                    } else {
                        failureReason = ex?.localizedMessage ?: "Google Drive upload failed"
                    }
                }
            }
        }

        val success = failureReason == null && (completedDestinations.isNotEmpty() || internalRes.isSuccess)
        if (success) {
            val now = System.currentTimeMillis()
            val today = BackupSerializer.getLocalDateString(now)
            val destLabel = completedDestinations.ifEmpty { listOf("Local Storage") }.joinToString(" & ")
            settingsRepo.updateLastBackupTime(now)
            settingsRepo.setLastBackupDateString(today)
            settingsRepo.setDataDirty(false)
            SettingsRepository.isDirtyInMemory = false
            settingsRepo.setBackupStatus(
                state = BackupEngineState.SUCCESS.name,
                reason = "Verified ($destLabel)",
                destinations = destLabel,
                retryAttempt = 0
            )
            WorkManager.getInstance(appContext).cancelUniqueWork(RETRY_WORK_NAME)
            syncSnapshotFromPrefs()
            refreshHistory()
            return@withLock true
        } else {
            val prevAttempt = settingsRepo.backupRetryAttempt.first()
            val nextAttempt = (prevAttempt + 1).coerceAtMost(BACKOFF_DELAYS_SEC.size)
            val newState = if (isPendingOffline) BackupEngineState.PENDING else BackupEngineState.FAILED
            settingsRepo.setDataDirty(true)
            SettingsRepository.isDirtyInMemory = true
            settingsRepo.setBackupStatus(
                state = newState.name,
                reason = failureReason ?: "Backup failed",
                retryAttempt = nextAttempt
            )
            scheduleExponentialRetry(nextAttempt)
            syncSnapshotFromPrefs()
            refreshHistory()
            return@withLock false
        }
    }

    private fun scheduleExponentialRetry(attempt: Int) {
        val delaySec = BACKOFF_DELAYS_SEC[(attempt - 1).coerceIn(0, BACKOFF_DELAYS_SEC.lastIndex)]
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val req = OneTimeWorkRequestBuilder<BackupRetryWorker>()
            .setInitialDelay(delaySec, TimeUnit.SECONDS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            RETRY_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            req
        )
    }

    private fun getPrivateBackupDir(): File {
        return File(appContext.filesDir, PRIVATE_BACKUP_DIR).apply { if (!exists()) mkdirs() }
    }

    // A3 & A4 & A6: Atomic temp-file write + rename + SHA-256 verification + 7-day rotation
    private fun writePrivateRollingBackup(pkg: BuiltBackupPackage): Result<File> = runCatching {
        val dir = getPrivateBackupDir()
        val tmpFile = File(dir, "${pkg.fileName}.tmp")
        tmpFile.writeBytes(pkg.bytes)

        val readBack = tmpFile.readBytes()
        if (readBack.size != pkg.bytes.size || BackupCrypto.sha256Hex(readBack) != pkg.sha256) {
            tmpFile.delete()
            throw IllegalStateException("Local backup checksum verification failed")
        }

        // Same-day overwrite (remove older same-day .json or .zip before renaming)
        val today = BackupSerializer.extractDateFromFileName(pkg.fileName)
        if (today != null) {
            dir.listFiles()?.forEach { existing ->
                if (BackupSerializer.isAppBackupFileName(existing.name) &&
                    BackupSerializer.extractDateFromFileName(existing.name) == today &&
                    existing.name != pkg.fileName
                ) {
                    existing.delete()
                }
            }
        }

        val target = File(dir, pkg.fileName)
        if (target.exists()) target.delete()
        if (!tmpFile.renameTo(target)) {
            target.writeBytes(readBack)
            tmpFile.delete()
        }

        enforce7DayLocalFileRotation(dir)
        target
    }

    private fun enforce7DayLocalFileRotation(dir: File) {
        val appFiles = dir.listFiles()
            ?.filter { BackupSerializer.isAppBackupFileName(it.name) }
            ?.sortedByDescending { BackupSerializer.extractDateFromFileName(it.name) ?: "" }
            ?: return
        if (appFiles.size > MAX_RETAINED_DAYS) {
            appFiles.drop(MAX_RETAINED_DAYS).forEach { it.delete() }
        }
    }

    private fun writeSafRollingBackup(treeUri: Uri, pkg: BuiltBackupPackage): Result<Unit> = runCatching {
        val root = DocumentFile.fromTreeUri(appContext, treeUri)
            ?: throw IllegalStateException("Local backup folder is no longer accessible")
        if (!root.canWrite()) {
            throw IllegalStateException("Write permission lost for selected local folder")
        }

        val tmpName = "${pkg.fileName}.tmp"
        root.findFile(tmpName)?.delete()
        val tmpDoc = root.createFile("application/octet-stream", tmpName)
            ?: throw IllegalStateException("Could not create temporary backup file")

        appContext.contentResolver.openOutputStream(tmpDoc.uri, "wt")?.use { os ->
            os.write(pkg.bytes)
            os.flush()
        } ?: throw IllegalStateException("Unable to open output stream for local backup")

        // Verification: re-read and verify size & SHA-256
        val readBack = appContext.contentResolver.openInputStream(tmpDoc.uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Unable to re-read local backup for verification")
        if (readBack.size != pkg.bytes.size || BackupCrypto.sha256Hex(readBack) != pkg.sha256) {
            tmpDoc.delete()
            throw IllegalStateException("Local folder backup verification mismatch")
        }

        val today = BackupSerializer.extractDateFromFileName(pkg.fileName)
        root.listFiles().forEach { existing ->
            val name = existing.name ?: return@forEach
            if (BackupSerializer.isAppBackupFileName(name)) {
                val dateStr = BackupSerializer.extractDateFromFileName(name)
                if (dateStr == today) {
                    existing.delete()
                }
            }
        }

        val renamed = tmpDoc.renameTo(pkg.fileName)
        if (!renamed) {
            // Fallback: copy verified bytes into final document and remove temp
            val finalDoc = root.createFile(pkg.mimeType, pkg.fileName)
                ?: throw IllegalStateException("Unable to create final local backup file")
            appContext.contentResolver.openOutputStream(finalDoc.uri, "wt")?.use { os ->
                os.write(readBack)
                os.flush()
            }
            val verifyFinal = appContext.contentResolver.openInputStream(finalDoc.uri)?.use { it.readBytes() }
            if (verifyFinal == null || verifyFinal.size != pkg.bytes.size) {
                throw IllegalStateException("Local backup final verification failed")
            }
            tmpDoc.delete()
        }

        // Enforce 7-day rolling rotation (only files created by this app)
        val retained = root.listFiles()
            .filter { it.name != null && BackupSerializer.isAppBackupFileName(it.name!!) }
            .sortedByDescending { BackupSerializer.extractDateFromFileName(it.name!!) ?: "" }
        if (retained.size > MAX_RETAINED_DAYS) {
            retained.drop(MAX_RETAINED_DAYS).forEach { it.delete() }
        }
    }

    private suspend fun getValidDriveToken(): String {
        val authRes = driveClient.authorizeDrive(appContext)
        return when (authRes) {
            is DriveAuthResult.Authorized -> {
                lastAccessToken = authRes.accessToken
                authRes.accessToken
            }
            is DriveAuthResult.NeedsResolution -> throw UnauthorizedDriveException()
            is DriveAuthResult.Error -> throw IllegalStateException(authRes.message)
        }
    }

    private suspend fun uploadToDriveWithVerification(folderId: String, pkg: BuiltBackupPackage): Result<Unit> {
        suspend fun attempt(token: String): DriveFileMeta {
            val today = BackupSerializer.extractDateFromFileName(pkg.fileName)
            val existingFiles = driveClient.listBackupFilesInFolder(token, folderId).getOrThrow()
            val sameDayExact = existingFiles.firstOrNull { it.name == pkg.fileName }
            // If today previously had .json and now has .zip (or vice versa), remove alternate same-day file
            if (today != null) {
                existingFiles.filter {
                    BackupSerializer.isAppBackupFileName(it.name) &&
                        BackupSerializer.extractDateFromFileName(it.name) == today &&
                        it.name != pkg.fileName
                }.forEach { alt ->
                    driveClient.deleteFile(token, alt.id)
                }
            }

            val uploaded = driveClient.uploadOrUpdateFile(
                accessToken = token,
                folderId = folderId,
                fileName = pkg.fileName,
                mimeType = pkg.mimeType,
                bytes = pkg.bytes,
                existingFileId = sameDayExact?.id
            ).getOrThrow()

            // A6 Verification: re-check file size from Drive metadata
            val remoteSize = uploaded.size?.toLongOrNull() ?: -1L
            if (remoteSize != pkg.bytes.size.toLong()) {
                throw IllegalStateException("Google Drive upload size verification failed ($remoteSize vs ${pkg.bytes.size})")
            }

            // A4 7-day rolling rotation on Drive (only app-created MyNotes-Backup-* files)
            val updatedList = driveClient.listBackupFilesInFolder(token, folderId).getOrNull().orEmpty()
                .filter { BackupSerializer.isAppBackupFileName(it.name) }
                .sortedByDescending { BackupSerializer.extractDateFromFileName(it.name) ?: "" }
            if (updatedList.size > MAX_RETAINED_DAYS) {
                updatedList.drop(MAX_RETAINED_DAYS).forEach { oldFile ->
                    driveClient.deleteFile(token, oldFile.id)
                }
            }
            return uploaded
        }

        return runCatching {
            val token = lastAccessToken ?: getValidDriveToken()
            try {
                attempt(token)
            } catch (_: UnauthorizedDriveException) {
                lastAccessToken = null
                val refreshed = getValidDriveToken()
                attempt(refreshed)
            }
        }
    }

    suspend fun refreshHistory() = withContext(Dispatchers.IO) {
        val entries = mutableListOf<BackupHistoryEntry>()

        // 1. Local SAF or Private backups
        val treeUriStr = settingsRepo.localBackupTreeUri.first()
        if (treeUriStr.isNotBlank()) {
            runCatching {
                val root = DocumentFile.fromTreeUri(appContext, Uri.parse(treeUriStr))
                root?.listFiles()
                    ?.filter { it.name != null && BackupSerializer.isAppBackupFileName(it.name!!) }
                    ?.sortedByDescending { BackupSerializer.extractDateFromFileName(it.name!!) ?: "" }
                    ?.take(MAX_RETAINED_DAYS)
                    ?.forEach { doc ->
                        val name = doc.name!!
                        val bytes = appContext.contentResolver.openInputStream(doc.uri)?.use { it.readBytes() }
                        val preview = bytes?.let { BackupSerializer.inspectBackupBytes(name, it).getOrNull() }
                        entries.add(
                            BackupHistoryEntry(
                                id = "saf_$name",
                                fileName = name,
                                dateStr = BackupSerializer.extractDateFromFileName(name) ?: "",
                                lastModified = doc.lastModified(),
                                sizeBytes = doc.length(),
                                noteCount = preview?.noteCount,
                                source = BackupDestinationSource.LOCAL_SAF,
                                localPathOrUri = doc.uri.toString(),
                                isEncrypted = preview?.needsPassphrase == true
                            )
                        )
                    }
            }
        }

        if (entries.isEmpty()) {
            val dir = getPrivateBackupDir()
            dir.listFiles()
                ?.filter { BackupSerializer.isAppBackupFileName(it.name) }
                ?.sortedByDescending { BackupSerializer.extractDateFromFileName(it.name) ?: "" }
                ?.take(MAX_RETAINED_DAYS)
                ?.forEach { file ->
                    val preview = runCatching {
                        BackupSerializer.inspectBackupBytes(file.name, file.readBytes()).getOrNull()
                    }.getOrNull()
                    entries.add(
                        BackupHistoryEntry(
                            id = "priv_${file.name}",
                            fileName = file.name,
                            dateStr = BackupSerializer.extractDateFromFileName(file.name) ?: "",
                            lastModified = file.lastModified(),
                            sizeBytes = file.length(),
                            noteCount = preview?.noteCount,
                            source = BackupDestinationSource.LOCAL_PRIVATE,
                            localPathOrUri = file.absolutePath,
                            isEncrypted = preview?.needsPassphrase == true
                        )
                    )
                }
        }

        // 2. Google Drive backups if enabled & connected
        val driveEnabled = settingsRepo.driveBackupEnabled.first()
        val folderId = settingsRepo.driveFolderId.first()
        if (driveEnabled && folderId.isNotBlank() && isNetworkOnline()) {
            runCatching {
                val token = lastAccessToken ?: getValidDriveToken()
                val files = driveClient.listBackupFilesInFolder(token, folderId).getOrThrow()
                files.filter { BackupSerializer.isAppBackupFileName(it.name) }
                    .sortedByDescending { BackupSerializer.extractDateFromFileName(it.name) ?: "" }
                    .take(MAX_RETAINED_DAYS)
                    .forEach { df ->
                        entries.add(
                            BackupHistoryEntry(
                                id = "drive_${df.id}",
                                fileName = df.name,
                                dateStr = BackupSerializer.extractDateFromFileName(df.name) ?: "",
                                lastModified = System.currentTimeMillis(),
                                sizeBytes = df.size?.toLongOrNull() ?: 0L,
                                noteCount = null,
                                source = BackupDestinationSource.GOOGLE_DRIVE,
                                driveFileId = df.id
                            )
                        )
                    }
            }
        }

        updateStatus { it.copy(history = entries.sortedByDescending { e -> e.dateStr }) }
    }

    suspend fun deleteHistoryEntry(entry: BackupHistoryEntry): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!BackupSerializer.isAppBackupFileName(entry.fileName)) {
                throw IllegalArgumentException("Refusing to delete non-app file")
            }
            when (entry.source) {
                BackupDestinationSource.LOCAL_PRIVATE -> {
                    entry.localPathOrUri?.let { File(it).delete() }
                    Unit
                }
                BackupDestinationSource.LOCAL_SAF -> {
                    val uri = Uri.parse(entry.localPathOrUri)
                    DocumentFile.fromSingleUri(appContext, uri)?.delete()
                    Unit
                }
                BackupDestinationSource.GOOGLE_DRIVE -> {
                    val fileId = entry.driveFileId ?: return@runCatching
                    val token = lastAccessToken ?: getValidDriveToken()
                    driveClient.deleteFile(token, fileId).getOrThrow()
                }
            }
            refreshHistory()
        }
    }

    suspend fun setLocalFolderUri(uri: Uri) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        val folderName = DocumentFile.fromTreeUri(appContext, uri)?.name ?: "Selected Local Folder"
        settingsRepo.setLocalBackupConfig(enabled = true, treeUri = uri.toString(), folderName = folderName)
        syncSnapshotFromPrefs()
        refreshHistory()
    }

    suspend fun toggleLocalBackup(enabled: Boolean) {
        settingsRepo.setLocalBackupConfig(enabled = enabled)
        syncSnapshotFromPrefs()
    }

    suspend fun toggleDriveBackup(enabled: Boolean) {
        settingsRepo.setDriveBackupConfig(enabled = enabled)
        syncSnapshotFromPrefs()
    }

    suspend fun completeDriveSetupWithToken(accessToken: String, folderName: String = "MyNotesBackups"): Result<String> {
        return runCatching {
            lastAccessToken = accessToken
            val email = driveClient.fetchUserEmail(accessToken) ?: ""
            val folder = driveClient.findOrCreateFolder(accessToken, folderName).getOrThrow()
            settingsRepo.setDriveBackupConfig(
                enabled = true,
                folderId = folder.id,
                folderName = folder.name,
                accountEmail = email,
                needsReauth = false
            )
            syncSnapshotFromPrefs()
            refreshHistory()
            folder.name
        }
    }

    suspend fun configureBackupPassphrase(enabled: Boolean, passphrase: String = "") {
        val wrapped = if (enabled && passphrase.isNotBlank()) {
            BackupCrypto.wrapPassphraseForStorage(passphrase)
        } else ""
        settingsRepo.setBackupEncryption(enabled, wrapped)
        syncSnapshotFromPrefs()
    }

    suspend fun loadHistoryEntryBytes(entry: BackupHistoryEntry): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            when (entry.source) {
                BackupDestinationSource.LOCAL_PRIVATE -> {
                    File(entry.localPathOrUri!!).readBytes()
                }
                BackupDestinationSource.LOCAL_SAF -> {
                    val uri = Uri.parse(entry.localPathOrUri!!)
                    appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Cannot read selected local backup")
                }
                BackupDestinationSource.GOOGLE_DRIVE -> {
                    val token = lastAccessToken ?: getValidDriveToken()
                    driveClient.downloadFile(token, entry.driveFileId!!).getOrThrow()
                }
            }
        }
    }

    suspend fun inspectUri(uri: Uri, passphrase: String? = null): Result<RestorePreview> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = queryFileName(uri) ?: "backup.json"
            val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Unable to read selected file")
            BackupSerializer.inspectBackupBytes(fileName, bytes, passphrase).getOrThrow()
        }
    }

    private fun queryFileName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        }.getOrNull()
    }

    // A8: Create 24-hour safety snapshot before applying Merge/Replace restore
    suspend fun restoreFromPreview(preview: RestorePreview, mode: RestoreMode): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val parsed = preview.parsedResult
                ?: throw IllegalArgumentException("Backup must be decrypted before restoring")
            if (!preview.checksumValid) {
                throw IllegalStateException("Backup checksum verification failed — file may be corrupted")
            }

            // 1. Save safety snapshot of current data for 24h Undo Restore
            val currentFull = notesRepo.getAllDataFullForBackup()
            val safetyPkg = BackupSerializer.buildBackupPackage(
                context = appContext,
                notes = currentFull.notes,
                tags = currentFull.tags,
                settingsRepo = settingsRepo,
                passphrase = null,
                folders = currentFull.folders,
                versions = currentFull.versions,
                customTemplates = currentFull.templates
            )
            File(appContext.filesDir, PRE_RESTORE_SNAPSHOT_FILE).writeBytes(safetyPkg.bytes)
            val expiresAt = System.currentTimeMillis() + TimeUnit.HOURS.toMillis(24)
            settingsRepo.setUndoRestoreSnapshot(
                expiresAt = expiresAt,
                label = "Snapshot before restoring ${preview.fileName} (${currentFull.notes.size} notes)"
            )

            // 2. Materialize and apply Merge or Replace
            val restored = BackupSerializer.materializeRestoredFullData(appContext, parsed, settingsRepo)
            when (mode) {
                RestoreMode.MERGE -> notesRepo.mergeDataFromBackup(
                    restored.notes,
                    restored.tags,
                    restored.folders,
                    restored.versions,
                    restored.templates
                )
                RestoreMode.REPLACE -> notesRepo.replaceDataFromBackup(
                    restored.notes,
                    restored.tags,
                    restored.folders,
                    restored.versions,
                    restored.templates
                )
            }

            // 3. Reschedule all upcoming reminders
            val activeReminders = db.noteDao().getUpcomingRemindersSync()
            activeReminders.forEach { n ->
                val time = n.reminderAt
                if (time != null && time > System.currentTimeMillis()) {
                    ReminderScheduler.scheduleReminder(appContext, n, time)
                }
            }

            syncSnapshotFromPrefs()
            restored.notes.size
        }
    }

    suspend fun undoLastRestore(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val snapshotFile = File(appContext.filesDir, PRE_RESTORE_SNAPSHOT_FILE)
            if (!snapshotFile.exists()) throw IllegalStateException("No pre-restore safety snapshot found")
            val bytes = snapshotFile.readBytes()
            val preview = BackupSerializer.inspectBackupBytes(PRE_RESTORE_SNAPSHOT_FILE, bytes).getOrThrow()
            val parsed = preview.parsedResult ?: throw IllegalStateException("Snapshot corrupted")
            val restored = BackupSerializer.materializeRestoredFullData(appContext, parsed, settingsRepo)
            notesRepo.replaceDataFromBackup(
                restored.notes,
                restored.tags,
                restored.folders,
                restored.versions,
                restored.templates
            )
            snapshotFile.delete()
            settingsRepo.setUndoRestoreSnapshot(0L, "")
            syncSnapshotFromPrefs()
            restored.notes.size
        }
    }

    suspend fun exportUnencryptedSharePackage(): BuiltBackupPackage {
        val full = notesRepo.getAllDataFullForBackup()
        return BackupSerializer.buildBackupPackage(
            context = appContext,
            notes = full.notes,
            tags = full.tags,
            settingsRepo = settingsRepo,
            passphrase = null,
            folders = full.folders,
            versions = full.versions,
            customTemplates = full.templates
        )
    }
}
