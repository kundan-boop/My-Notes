package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.backup.BackupDestinationSource
import com.example.data.backup.BackupEngineState
import com.example.data.backup.BackupHistoryEntry
import com.example.data.backup.BackupSerializer
import com.example.data.backup.DriveAuthResult
import com.example.data.backup.RestoreMode
import com.example.data.backup.RestorePreview
import com.example.ui.viewmodel.NotesViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.util.NoteExportHelper
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BackupScreen(
    notesViewModel: NotesViewModel,
    settingsViewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val status by notesViewModel.backupStatus.collectAsState()
    val backupService = notesViewModel.backupService

    var showDriveFolderDialog by remember { mutableStateOf(false) }
    var driveFolderInput by remember(status.driveFolderName) {
        mutableStateOf(status.driveFolderName.ifBlank { "MyNotesBackups" })
    }
    var isAuthorizingDrive by remember { mutableStateOf(false) }

    var showPassphraseDialog by remember { mutableStateOf(false) }
    var passphraseInput by remember { mutableStateOf("") }
    var passphraseConfirmInput by remember { mutableStateOf("") }
    var passphraseError by remember { mutableStateOf<String?>(null) }

    var pendingRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingRestoreFileName by remember { mutableStateOf("") }
    var pendingRestorePreview by remember { mutableStateOf<RestorePreview?>(null) }
    var restorePassphrasePrompt by remember { mutableStateOf(false) }
    var restorePassphraseInput by remember { mutableStateOf("") }
    var restorePassphraseError by remember { mutableStateOf<String?>(null) }
    var isInspectingBackup by remember { mutableStateOf(false) }

    var entryToDelete by remember { mutableStateOf<BackupHistoryEntry?>(null) }

    LaunchedEffect(Unit) {
        backupService.syncSnapshotFromPrefs()
        backupService.refreshHistory()
    }

    // Google Drive OAuth resolution launcher
    val driveAuthResolutionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        isAuthorizingDrive = false
        if (result.resultCode == Activity.RESULT_OK) {
            val token = backupService.driveClient.extractTokenFromIntent(context, result.data)
            if (!token.isNullOrBlank()) {
                scope.launch {
                    backupService.completeDriveSetupWithToken(token, driveFolderInput)
                        .onSuccess { folder ->
                            Toast.makeText(context, "Google Drive connected ($folder)", Toast.LENGTH_SHORT).show()
                        }
                        .onFailure {
                            Toast.makeText(context, it.localizedMessage ?: "Drive setup failed", Toast.LENGTH_LONG).show()
                        }
                }
            } else {
                Toast.makeText(context, "Google Drive authorization did not complete", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Google Drive authorization cancelled", Toast.LENGTH_SHORT).show()
        }
    }

    fun startDriveAuthorization(folderName: String) {
        driveFolderInput = folderName.trim().ifBlank { "MyNotesBackups" }
        isAuthorizingDrive = true
        scope.launch {
            when (val res = backupService.driveClient.authorizeDrive(context)) {
                is DriveAuthResult.Authorized -> {
                    isAuthorizingDrive = false
                    backupService.completeDriveSetupWithToken(res.accessToken, driveFolderInput)
                        .onSuccess { folder ->
                            Toast.makeText(context, "Google Drive connected ($folder)", Toast.LENGTH_SHORT).show()
                        }
                        .onFailure {
                            Toast.makeText(context, it.localizedMessage ?: "Drive setup failed", Toast.LENGTH_LONG).show()
                        }
                }
                is DriveAuthResult.NeedsResolution -> {
                    val req = IntentSenderRequest.Builder(res.pendingIntent.intentSender).build()
                    driveAuthResolutionLauncher.launch(req)
                }
                is DriveAuthResult.Error -> {
                    isAuthorizingDrive = false
                    Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // SAF Local folder picker
    val localFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            notesViewModel.setLocalFolderUri(uri)
        }
    }

    // Manual Save Copy launcher
    val saveCopyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val pkg = backupService.exportUnencryptedSharePackage()
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(pkg.bytes)
                        os.flush()
                    } ?: throw IllegalStateException("Could not write to selected location")
                    Toast.makeText(context, "Saved ${pkg.fileName}", Toast.LENGTH_LONG).show()
                }.onFailure {
                    Toast.makeText(context, it.localizedMessage ?: "Export failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Manual Import file launcher (.json or .zip)
    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isInspectingBackup = true
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Unable to read selected file")
                    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "backup.json"
                    pendingRestoreBytes = bytes
                    pendingRestoreFileName = name
                    val preview = BackupSerializer.inspectBackupBytes(name, bytes).getOrThrow()
                    if (preview.needsPassphrase) {
                        restorePassphraseInput = ""
                        restorePassphraseError = null
                        restorePassphrasePrompt = true
                    } else {
                        pendingRestorePreview = preview
                    }
                }.onFailure {
                    Toast.makeText(context, it.localizedMessage ?: "Invalid backup file", Toast.LENGTH_LONG).show()
                }
                isInspectingBackup = false
            }
        }
    }

    fun inspectHistoryEntry(entry: BackupHistoryEntry) {
        scope.launch {
            isInspectingBackup = true
            backupService.loadHistoryEntryBytes(entry)
                .onSuccess { bytes ->
                    pendingRestoreBytes = bytes
                    pendingRestoreFileName = entry.fileName
                    BackupSerializer.inspectBackupBytes(entry.fileName, bytes)
                        .onSuccess { preview ->
                            if (preview.needsPassphrase) {
                                restorePassphraseInput = ""
                                restorePassphraseError = null
                                restorePassphrasePrompt = true
                            } else {
                                pendingRestorePreview = preview
                            }
                        }
                        .onFailure {
                            Toast.makeText(context, it.localizedMessage ?: "Failed to inspect backup", Toast.LENGTH_LONG).show()
                        }
                }
                .onFailure {
                    Toast.makeText(context, it.localizedMessage ?: "Failed to load backup", Toast.LENGTH_LONG).show()
                }
            isInspectingBackup = false
        }
    }

    var hasNavigatedBack by remember { mutableStateOf(false) }
    val safeBack: () -> Unit = {
        if (!hasNavigatedBack) {
            hasNavigatedBack = true
            onBack()
        }
    }
    BackHandler(onBack = safeBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Backup & Restore",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = safeBack, modifier = Modifier.testTag("backup_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { scope.launch { backupService.refreshHistory() } },
                        modifier = Modifier.testTag("backup_refresh_history")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh backup history")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Reconnect Google Drive Banner (A5)
            if (status.driveNeedsReauth) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "Reconnect Google Drive",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        "Your Drive session expired. Reconnect to resume cloud sync.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { startDriveAuthorization(status.driveFolderName) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier.testTag("reconnect_drive_button")
                            ) {
                                Text("Reconnect")
                            }
                        }
                    }
                }
            }

            // 24-Hour Undo Restore Banner (A8)
            if (status.undoRestoreExpiresAt > System.currentTimeMillis()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Recent Restore Available to Undo",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    status.undoRestoreLabel.ifBlank { "Safety snapshot expires within 24 hours" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = { notesViewModel.undoLastRestore() },
                                modifier = Modifier.testTag("undo_restore_button")
                            ) {
                                Text("Undo Restore")
                            }
                        }
                    }
                }
            }

            // A7: Backup Status Card
            item {
                val (badgeColor, badgeContentColor, badgeIcon, badgeLabel) = when (status.state) {
                    BackupEngineState.SYNCING -> Quad(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.onPrimaryContainer,
                        Icons.Default.CloudUpload,
                        "Syncing"
                    )
                    BackupEngineState.SUCCESS -> Quad(
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.colorScheme.onSecondaryContainer,
                        Icons.Default.CloudDone,
                        if (status.isDirty) "Pending Save" else "Success"
                    )
                    BackupEngineState.PENDING -> Quad(
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer,
                        Icons.Default.Schedule,
                        "Pending (Offline)"
                    )
                    BackupEngineState.FAILED -> Quad(
                        MaterialTheme.colorScheme.errorContainer,
                        MaterialTheme.colorScheme.onErrorContainer,
                        Icons.Default.Error,
                        "Failed"
                    )
                    BackupEngineState.IDLE -> Quad(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        Icons.Default.Storage,
                        if (status.isDirty) "Pending Changes" else "Ready"
                    )
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "Backup Status",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = badgeColor
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (status.state == BackupEngineState.SYNCING) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = badgeContentColor
                                        )
                                    } else {
                                        Icon(
                                            badgeIcon,
                                            contentDescription = null,
                                            tint = badgeContentColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        badgeLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = badgeContentColor
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusRow(
                                    label = "Last Verified",
                                    value = if (status.lastSuccessTime > 0L) {
                                        SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
                                            .format(Date(status.lastSuccessTime))
                                    } else "Never"
                                )
                                StatusRow(
                                    label = "Destinations",
                                    value = status.lastDestinations.ifBlank {
                                        buildList {
                                            if (status.localEnabled) add("Local")
                                            if (status.driveEnabled) add("Google Drive")
                                        }.joinToString(" & ").ifBlank { "None enabled" }
                                    }
                                )
                                StatusRow(
                                    label = "Status Detail",
                                    value = status.statusReason
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Button(
                            onClick = { notesViewModel.backupNow() },
                            enabled = status.state != BackupEngineState.SYNCING,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("trigger_backup_now_button")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (status.state == BackupEngineState.SYNCING) "Backing Up..." else "Backup Now")
                        }
                    }
                }
            }

            // A3: Destinations Card (Local SAF + Google Drive)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Backup Destinations",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )

                        // Local Storage / SAF Folder
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Local Folder Backup",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = status.localFolderName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = status.localEnabled,
                                onCheckedChange = { notesViewModel.toggleLocalBackup(it) },
                                modifier = Modifier.testTag("local_backup_switch")
                            )
                        }

                        OutlinedButton(
                            onClick = { localFolderPicker.launch(null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_local_folder_button")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (status.localTreeUri.isBlank()) "Choose Local Folder" else "Change Local Folder")
                        }

                        HorizontalDivider()

                        // Google Drive
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Google Drive Backup",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = if (status.driveFolderId.isNotBlank()) {
                                        val acct = status.driveAccountEmail.ifBlank { "Connected" }
                                        "$acct • Folder: ${status.driveFolderName}"
                                    } else {
                                        "Not connected yet"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = status.driveEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && status.driveFolderId.isBlank()) {
                                        showDriveFolderDialog = true
                                    } else {
                                        notesViewModel.toggleDriveBackup(enabled)
                                    }
                                },
                                modifier = Modifier.testTag("drive_backup_switch")
                            )
                        }

                        FilledTonalButton(
                            onClick = { showDriveFolderDialog = true },
                            enabled = !isAuthorizingDrive,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backup_choose_drive_folder_button")
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (isAuthorizingDrive) "Authorizing Google Drive..."
                                else if (status.driveFolderId.isBlank()) "Connect & Select Drive Folder"
                                else "Change Google Drive Folder"
                            )
                        }
                    }
                }
            }

            // A9: Backup Encryption Passphrase Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "Encrypt Backups with Passphrase",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        if (status.encryptEnabled) "AES-256-GCM encryption active" else "Protected notes always stay encrypted",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = status.encryptEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        passphraseInput = ""
                                        passphraseConfirmInput = ""
                                        passphraseError = null
                                        showPassphraseDialog = true
                                    } else {
                                        notesViewModel.configureBackupPassphrase(false)
                                    }
                                },
                                modifier = Modifier.testTag("backup_encrypt_switch")
                            )
                        }
                        if (status.encryptEnabled) {
                            TextButton(
                                onClick = {
                                    passphraseInput = ""
                                    passphraseConfirmInput = ""
                                    passphraseError = null
                                    showPassphraseDialog = true
                                }
                            ) {
                                Text("Change Backup Passphrase")
                            }
                        }
                    }
                }
            }

            // A7: Retained Backups History (7-day rolling rotation)
            item {
                Text(
                    "7-Day Rolling Backups (${status.history.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    "Same-day updates overwrite today's single file. Up to 7 daily backups are kept per destination.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (status.history.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "No daily backups recorded yet",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(status.history, key = { it.id }) { entry ->
                    BackupHistoryRow(
                        entry = entry,
                        onRestore = { inspectHistoryEntry(entry) },
                        onDelete = { entryToDelete = entry }
                    )
                }
            }

            // Manual Export, Share & Import Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Portable Export & File Restore",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            "Export a single verifiable JSON/ZIP archive or inspect & restore any My Notes backup file.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    val today = BackupSerializer.getLocalDateString()
                                    saveCopyLauncher.launch("MyNotes-Backup-$today.zip")
                                },
                                modifier = Modifier.testTag("save_downloads_button")
                            ) {
                                Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Copy")
                            }

                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        runCatching {
                                            val pkg = backupService.exportUnencryptedSharePackage()
                                            val outFile = File(context.cacheDir, pkg.fileName)
                                            outFile.writeBytes(pkg.bytes)
                                            val uri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.provider",
                                                outFile
                                            )
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = pkg.mimeType
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                putExtra(Intent.EXTRA_SUBJECT, pkg.fileName)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share Notes Backup"))
                                        }.onFailure {
                                            Toast.makeText(context, "Error sharing: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("export_backup_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share")
                            }

                            FilledTonalButton(
                                onClick = { importFileLauncher.launch(arrayOf("application/json", "application/zip", "*/*")) },
                                modifier = Modifier.testTag("restore_backup_button")
                            ) {
                                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import File")
                            }

                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val allNotes = notesViewModel.repository.getAllDataFullForBackup().notes
                                        NoteExportHelper.exportAllNotesAsZip(context, allNotes)
                                    }
                                },
                                modifier = Modifier.testTag("export_all_zip_button")
                            ) {
                                Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export All (ZIP)")
                            }
                        }

                        if (isInspectingBackup) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Verifying backup checksum...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Google Drive Folder Dialog
    if (showDriveFolderDialog) {
        AlertDialog(
            onDismissRequest = { showDriveFolderDialog = false },
            icon = { Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Google Drive Backup Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Specify the folder name to use or create in your Google Drive (drive.file permission only accesses files created by My Notes):",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = driveFolderInput,
                        onValueChange = { driveFolderInput = it },
                        label = { Text("Folder Name") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_custom_folder_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDriveFolderDialog = false
                        startDriveAuthorization(driveFolderInput)
                    },
                    modifier = Modifier.testTag("backup_save_drive_folder_button")
                ) {
                    Text("Authorize & Connect")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDriveFolderDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Passphrase Configuration Dialog (A9)
    if (showPassphraseDialog) {
        AlertDialog(
            onDismissRequest = { showPassphraseDialog = false },
            icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Backup Passphrase") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            "Warning: If you forget this passphrase, encrypted backups cannot be recovered.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = passphraseInput,
                        onValueChange = {
                            passphraseInput = it
                            passphraseError = null
                        },
                        label = { Text("Passphrase (min 6 chars)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = passphraseConfirmInput,
                        onValueChange = {
                            passphraseConfirmInput = it
                            passphraseError = null
                        },
                        label = { Text("Confirm Passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        isError = passphraseError != null,
                        supportingText = passphraseError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            passphraseInput.length < 6 -> passphraseError = "Use at least 6 characters"
                            passphraseInput != passphraseConfirmInput -> passphraseError = "Passphrases do not match"
                            else -> {
                                notesViewModel.configureBackupPassphrase(true, passphraseInput)
                                showPassphraseDialog = false
                            }
                        }
                    }
                ) {
                    Text("Save Passphrase")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPassphraseDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Passphrase Unlock Dialog when restoring an encrypted backup
    if (restorePassphrasePrompt) {
        AlertDialog(
            onDismissRequest = { restorePassphrasePrompt = false },
            icon = { Icon(Icons.Default.Lock, contentDescription = null) },
            title = { Text("Encrypted Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter the passphrase used to encrypt \"$pendingRestoreFileName\":")
                    OutlinedTextField(
                        value = restorePassphraseInput,
                        onValueChange = {
                            restorePassphraseInput = it
                            restorePassphraseError = null
                        },
                        label = { Text("Backup Passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        isError = restorePassphraseError != null,
                        supportingText = restorePassphraseError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val bytes = pendingRestoreBytes ?: return@Button
                        BackupSerializer.inspectBackupBytes(
                            pendingRestoreFileName,
                            bytes,
                            restorePassphraseInput
                        ).onSuccess { preview ->
                            restorePassphrasePrompt = false
                            pendingRestorePreview = preview
                        }.onFailure {
                            restorePassphraseError = "Incorrect passphrase or corrupted file"
                        }
                    }
                ) {
                    Text("Decrypt")
                }
            },
            dismissButton = {
                TextButton(onClick = { restorePassphrasePrompt = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // A8: Restore Preview Dialog with Merge vs Replace
    pendingRestorePreview?.let { preview ->
        AlertDialog(
            onDismissRequest = { pendingRestorePreview = null },
            icon = { Icon(Icons.Default.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Restore Preview") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        preview.fileName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        "From: ${preview.deviceLabel.ifBlank { "Unknown device" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Created: ${SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(Date(preview.createdAt))}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Notes: ${preview.noteCount}  •  Tags: ${preview.tagCount}  •  Attachments: ${preview.attachmentCount}")
                    Text(
                        text = if (preview.checksumValid) "SHA-256 checksum verified" else "Checksum mismatch — cannot restore safely",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (preview.checksumValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    if (preview.migratedFromVersion != null) {
                        Text(
                            "Auto-migrated from schema v${preview.migratedFromVersion} to v${preview.schemaVersion}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "A 24-hour safety snapshot of your current notes will be saved automatically before restoring.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = preview.checksumValid,
                        onClick = {
                            notesViewModel.restoreFromPreview(preview, RestoreMode.REPLACE)
                            pendingRestorePreview = null
                        }
                    ) {
                        Text("Replace All")
                    }
                    Button(
                        enabled = preview.checksumValid,
                        onClick = {
                            notesViewModel.restoreFromPreview(preview, RestoreMode.MERGE)
                            pendingRestorePreview = null
                        }
                    ) {
                        Text("Merge")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestorePreview = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete History Entry Confirmation Dialog
    entryToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { entryToDelete = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Backup File?") },
            text = { Text("Permanently remove ${target.fileName} from ${target.source.name.replace('_', ' ').lowercase()}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        notesViewModel.deleteBackupHistory(target)
                        entryToDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { entryToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun BackupHistoryRow(
    entry: BackupHistoryEntry,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val sourceLabel = when (entry.source) {
        BackupDestinationSource.LOCAL_PRIVATE -> "Local"
        BackupDestinationSource.LOCAL_SAF -> "Folder"
        BackupDestinationSource.GOOGLE_DRIVE -> "Drive"
    }
    val sizeKb = (entry.sizeBytes / 1024L).coerceAtLeast(1L)
    val metaParts = buildList {
        add(sourceLabel)
        add("${sizeKb} KB")
        entry.noteCount?.let { add("$it notes") }
        if (entry.isEncrypted) add("Encrypted")
    }.joinToString(" • ")

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    entry.fileName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    metaParts,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onRestore) {
                Text("Restore")
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete backup ${entry.fileName}",
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
