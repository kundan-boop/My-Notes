package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Patterns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.backup.DraftRecoveryData
import com.example.data.backup.DraftRecoveryManager
import com.example.data.local.ChecklistItem
import com.example.data.local.Converters
import com.example.data.local.NoteEntity
import com.example.data.local.NoteVersionEntity
import com.example.ui.components.ColorPicker
import com.example.ui.components.ImageViewerDialog
import com.example.ui.components.NativeRichTextEditor
import com.example.ui.components.ReminderPickerDialog
import com.example.ui.components.RichTextToolbar
import com.example.ui.components.SketchPadDialog
import com.example.ui.components.SpeechDictationDialog
import com.example.ui.components.TagPickerDialog
import com.example.ui.components.VoiceNotePlayerBar
import com.example.ui.components.rememberNativeRichTextEditorState
import com.example.ui.theme.NoteColors
import com.example.ui.viewmodel.NotesViewModel
import com.example.util.ExportFormat
import com.example.util.ImageUtils
import com.example.util.NoteExportHelper
import com.example.util.RichTextRenderer
import com.example.util.ShareNoteHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private data class DetectedLinkItem(
    val kind: String,
    val display: String,
    val uri: String
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteEditScreen(
    noteId: String,
    viewModel: NotesViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val darkTheme = isSystemInDarkTheme()

    val allTags by viewModel.allTags.collectAsState()
    val allFolders by viewModel.allFolders.collectAsState()

    val isNewNoteRequest = noteId == "new" || noteId.startsWith("new_")
    val initialNote = remember(noteId) {
        if (isNewNoteRequest) {
            val defaultType = when {
                noteId.contains("checklist") -> "checklist"
                noteId.contains("voice") -> "voice"
                else -> "text"
            }
            NoteEntity(
                id = UUID.randomUUID().toString(),
                type = defaultType
            )
        } else {
            viewModel.getCachedNote(noteId)
        }
    }
    val initialChecklist = remember(noteId, initialNote?.checklistJson) {
        initialNote?.let { Converters.jsonToChecklist(it.checklistJson) }.orEmpty()
    }
    val initialTags = remember(noteId, initialNote?.tagsJson) {
        initialNote?.let { Converters.jsonToStringList(it.tagsJson) }.orEmpty()
    }
    val initialAttachments = remember(noteId, initialNote?.attachmentsJson) {
        initialNote?.let { Converters.jsonToStringList(it.attachmentsJson) }.orEmpty()
    }

    var note by remember(noteId) { mutableStateOf(initialNote) }
    var title by remember(noteId) { mutableStateOf(initialNote?.title.orEmpty()) }
    val richEditorState = rememberNativeRichTextEditorState(initialNote?.content.orEmpty())
    var type by remember(noteId) { mutableStateOf(initialNote?.type ?: "text") } // "text", "checklist", "voice"
    var checklistItems by remember(noteId) { mutableStateOf(initialChecklist) }
    var showChecklistSection by remember(noteId) {
        mutableStateOf(initialChecklist.isNotEmpty() || initialNote?.type == "checklist")
    }
    var selectedImageIndexForViewer by remember { mutableStateOf<Int?>(null) }
    var colorHex by remember(noteId) { mutableStateOf(initialNote?.colorHex ?: "default") }
    var tagNames by remember(noteId) { mutableStateOf(initialTags) }
    var folderId by remember(noteId) { mutableStateOf(initialNote?.folderId) }
    var sortOrderValue by remember(noteId) { mutableStateOf(initialNote?.sortOrder ?: 0) }
    var isPinned by remember(noteId) { mutableStateOf(initialNote?.isPinned ?: false) }
    var isArchived by remember(noteId) { mutableStateOf(initialNote?.isArchived ?: false) }
    var isProtected by remember(noteId) { mutableStateOf(initialNote?.isProtected ?: false) }
    var protectedPassword by remember(noteId) { mutableStateOf(initialNote?.protectedPassword) }
    var reminderAt by remember(noteId) { mutableStateOf(initialNote?.reminderAt) }
    var reminderRepeat by remember(noteId) { mutableStateOf(initialNote?.reminderRepeat ?: "none") }
    var reminderCustomDays by remember(noteId) { mutableStateOf(initialNote?.reminderCustomDays ?: "") }
    var attachmentPaths by remember(noteId) { mutableStateOf(initialAttachments) }
    var audioPath by remember(noteId) { mutableStateOf(initialNote?.audioPath) }

    var showColorPicker by remember { mutableStateOf(false) }
    var showTagPicker by remember { mutableStateOf(false) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showVersionHistoryDialog by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showProtectDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showSketchDialog by remember { mutableStateOf(false) }
    var showDictationDialog by remember { mutableStateOf(false) }
    var pendingCameraTemp by remember { mutableStateOf<Pair<File, Uri>?>(null) }
    var newChecklistText by remember { mutableStateOf("") }

    var isRecordingAudio by remember(noteId) { mutableStateOf(false) }
    var hasExited by remember(noteId) { mutableStateOf(false) }

    // Unified Undo/Redo state across both rich text and checklists
    val undoTimeline = remember(noteId) { mutableStateListOf<String>() }
    val redoTimeline = remember(noteId) { mutableStateListOf<String>() }
    val checklistUndoStack = remember(noteId) { mutableStateListOf<List<ChecklistItem>>() }
    val checklistRedoStack = remember(noteId) { mutableStateListOf<List<ChecklistItem>>() }
    var isApplyingUnifiedHistory by remember(noteId) { mutableStateOf(false) }
    var lastObservedHtml by remember(noteId) { mutableStateOf(initialNote?.content.orEmpty()) }

    fun updateChecklist(newItems: List<ChecklistItem>) {
        if (newItems != checklistItems) {
            checklistUndoStack.add(checklistItems)
            if (checklistUndoStack.size > 50) checklistUndoStack.removeAt(0)
            checklistRedoStack.clear()
            undoTimeline.add("CHECKLIST")
            if (undoTimeline.size > 80) undoTimeline.removeAt(0)
            redoTimeline.clear()
            checklistItems = newItems
        }
    }

    LaunchedEffect(richEditorState.html) {
        if (note != null && !isApplyingUnifiedHistory && richEditorState.html != lastObservedHtml) {
            lastObservedHtml = richEditorState.html
            undoTimeline.add("TEXT")
            if (undoTimeline.size > 80) undoTimeline.removeAt(0)
            redoTimeline.clear()
        }
    }

    val unifiedCanUndo = richEditorState.canUndo || checklistUndoStack.isNotEmpty()
    val unifiedCanRedo = richEditorState.canRedo || checklistRedoStack.isNotEmpty()

    fun performUnifiedUndo() {
        val lastTarget = undoTimeline.lastOrNull()
        if (lastTarget == "CHECKLIST" && checklistUndoStack.isNotEmpty()) {
            undoTimeline.removeAt(undoTimeline.lastIndex)
            val prev = checklistUndoStack.removeAt(checklistUndoStack.lastIndex)
            checklistRedoStack.add(checklistItems)
            checklistItems = prev
            redoTimeline.add("CHECKLIST")
        } else if (richEditorState.canUndo) {
            if (lastTarget == "TEXT") undoTimeline.removeAt(undoTimeline.lastIndex)
            isApplyingUnifiedHistory = true
            richEditorState.undo()
            lastObservedHtml = richEditorState.html
            redoTimeline.add("TEXT")
            isApplyingUnifiedHistory = false
        } else if (checklistUndoStack.isNotEmpty()) {
            val prev = checklistUndoStack.removeAt(checklistUndoStack.lastIndex)
            checklistRedoStack.add(checklistItems)
            checklistItems = prev
            redoTimeline.add("CHECKLIST")
        }
    }

    fun performUnifiedRedo() {
        val nextTarget = redoTimeline.lastOrNull()
        if (nextTarget == "CHECKLIST" && checklistRedoStack.isNotEmpty()) {
            redoTimeline.removeAt(redoTimeline.lastIndex)
            val next = checklistRedoStack.removeAt(checklistRedoStack.lastIndex)
            checklistUndoStack.add(checklistItems)
            checklistItems = next
            undoTimeline.add("CHECKLIST")
        } else if (richEditorState.canRedo) {
            if (nextTarget == "TEXT") redoTimeline.removeAt(redoTimeline.lastIndex)
            isApplyingUnifiedHistory = true
            richEditorState.redo()
            lastObservedHtml = richEditorState.html
            undoTimeline.add("TEXT")
            isApplyingUnifiedHistory = false
        } else if (checklistRedoStack.isNotEmpty()) {
            val next = checklistRedoStack.removeAt(checklistRedoStack.lastIndex)
            checklistUndoStack.add(checklistItems)
            checklistItems = next
            undoTimeline.add("CHECKLIST")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showDictationDialog = true
        } else {
            Toast.makeText(context, "Microphone permission is required for voice dictation", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchVoiceDictation() {
        val perm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
        if (perm == PackageManager.PERMISSION_GRANTED) {
            showDictationDialog = true
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun promptReminderPicker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val perm = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            if (perm != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        showReminderDialog = true
    }

    // Load Note (instant if cached; DB fallback only for cold deep links)
    LaunchedEffect(noteId) {
        if (isNewNoteRequest) {
            if (type == "voice") {
                val voiceFile = viewModel.audioRecorder.startRecording()
                if (voiceFile != null) {
                    isRecordingAudio = true
                }
            }
        } else if (note == null) {
            isApplyingUnifiedHistory = true
            val existing = withContext(Dispatchers.IO) { viewModel.repository.getNoteByIdSync(noteId) }
            if (existing != null) {
                note = existing
                title = existing.title
                lastObservedHtml = existing.content
                richEditorState.setHtmlContent(existing.content)
                type = existing.type
                val items = Converters.jsonToChecklist(existing.checklistJson)
                checklistItems = items
                if (items.isNotEmpty() || existing.type == "checklist") {
                    showChecklistSection = true
                }
                colorHex = existing.colorHex
                tagNames = Converters.jsonToStringList(existing.tagsJson)
                folderId = existing.folderId
                sortOrderValue = existing.sortOrder
                isPinned = existing.isPinned
                isArchived = existing.isArchived
                isProtected = existing.isProtected
                protectedPassword = existing.protectedPassword
                reminderAt = existing.reminderAt
                reminderRepeat = existing.reminderRepeat
                reminderCustomDays = existing.reminderCustomDays
                attachmentPaths = Converters.jsonToStringList(existing.attachmentsJson)
                audioPath = existing.audioPath
            }
            isApplyingUnifiedHistory = false
        }
    }

    // Function to check if the note is completely blank
    fun isNoteBlank(): Boolean {
        if (title.isNotBlank() ||
            checklistItems.isNotEmpty() ||
            attachmentPaths.isNotEmpty() ||
            !audioPath.isNullOrBlank()
        ) {
            return false
        }
        return RichTextRenderer.stripHtml(richEditorState.html).isBlank()
    }

    // Double-tap safe, instant exit handler that flushes unsaved edits or removes blank drafts asynchronously
    fun handleSafeExit() {
        if (hasExited) return
        hasExited = true
        val currentNote = note
        DraftRecoveryManager.clearDraft(context)
        if (currentNote != null) {
            if (isNoteBlank()) {
                onBack()
                viewModel.deleteEmptyNoteAsync(currentNote.id)
                return
            }
            val updated = currentNote.copy(
                title = title,
                content = richEditorState.html,
                type = type,
                checklistJson = Converters.checklistToJson(checklistItems),
                colorHex = colorHex,
                tagsJson = Converters.stringListToJson(tagNames),
                folderId = folderId,
                sortOrder = sortOrderValue,
                isPinned = isPinned,
                isArchived = isArchived,
                isProtected = isProtected,
                protectedPassword = protectedPassword,
                reminderAt = reminderAt,
                reminderRepeat = reminderRepeat,
                reminderCustomDays = reminderCustomDays,
                attachmentsJson = Converters.stringListToJson(attachmentPaths),
                audioPath = audioPath,
                updatedAt = System.currentTimeMillis()
            )
            note = updated
            onBack()
            viewModel.saveNoteImmediateAsync(updated)
            return
        }
        onBack()
    }

    BackHandler { handleSafeExit() }

    // Crash-safe Draft & Debounced Autosave on changes (only if note has content)
    LaunchedEffect(
        title, richEditorState.html, checklistItems, colorHex, tagNames, folderId,
        isPinned, isArchived, isProtected, protectedPassword, reminderAt,
        reminderRepeat, reminderCustomDays, attachmentPaths, audioPath, type
    ) {
        if (hasExited) return@LaunchedEffect
        val currentNote = note ?: return@LaunchedEffect
        val checklistJson = Converters.checklistToJson(checklistItems)
        val tagsJson = Converters.stringListToJson(tagNames)
        if (!isNoteBlank()) {
            DraftRecoveryManager.saveDraft(
                context,
                DraftRecoveryData(
                    noteId = currentNote.id,
                    isNewNote = isNewNoteRequest,
                    title = title,
                    contentHtml = richEditorState.html,
                    type = type,
                    checklistJson = checklistJson,
                    colorHex = colorHex,
                    tagsJson = tagsJson,
                    savedAt = System.currentTimeMillis()
                )
            )
        } else {
            DraftRecoveryManager.clearDraft(context)
        }
        delay(400) // 400ms debounce
        if (hasExited || isNoteBlank()) {
            return@LaunchedEffect
        }
        val updated = currentNote.copy(
            title = title,
            content = richEditorState.html,
            type = type,
            checklistJson = checklistJson,
            colorHex = colorHex,
            tagsJson = tagsJson,
            folderId = folderId,
            sortOrder = sortOrderValue,
            isPinned = isPinned,
            isArchived = isArchived,
            isProtected = isProtected,
            protectedPassword = protectedPassword,
            reminderAt = reminderAt,
            reminderRepeat = reminderRepeat,
            reminderCustomDays = reminderCustomDays,
            attachmentsJson = Converters.stringListToJson(attachmentPaths),
            audioPath = audioPath,
            updatedAt = System.currentTimeMillis()
        )
        note = updated
        viewModel.saveNoteImmediateAsync(updated)
        DraftRecoveryManager.clearDraft(context)
    }

    // Zero-permission multi-image Photo Picker Launcher
    val multiImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val savedPaths = uris.mapNotNull { ImageUtils.saveAndCompressImage(context, it) }
            if (savedPaths.isNotEmpty()) {
                attachmentPaths = attachmentPaths + savedPaths
            }
        }
    }

    fun launchGalleryPicker() {
        multiImagePickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    // Zero-permission Camera Capture Launcher via FileProvider
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val temp = pendingCameraTemp
        pendingCameraTemp = null
        if (success && temp != null && temp.first.exists()) {
            val savedPath = ImageUtils.saveAndCompressImage(context, Uri.fromFile(temp.first))
            runCatching { temp.first.delete() }
            if (savedPath != null) {
                attachmentPaths = attachmentPaths + savedPath
            }
        } else if (temp != null) {
            runCatching { temp.first.delete() }
        }
    }

    fun launchCameraCapture() {
        val pair = ImageUtils.createCameraTempFile(context)
        if (pair != null) {
            pendingCameraTemp = pair
            cameraLauncher.launch(pair.second)
        } else {
            Toast.makeText(context, "Unable to open camera capture", Toast.LENGTH_SHORT).show()
        }
    }

    val preset = NoteColors.getPreset(colorHex)
    val pageBg = if (preset.id == "default") {
        MaterialTheme.colorScheme.background
    } else {
        if (darkTheme) preset.darkBg else preset.lightBg
    }

    val textColor = if (preset.id == "default") {
        MaterialTheme.colorScheme.onBackground
    } else {
        if (darkTheme) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    }

    Scaffold(
        containerColor = pageBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {},
                navigationIcon = {
                    IconButton(onClick = { handleSafeExit() }, modifier = Modifier.testTag("note_edit_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                actions = {
                    // Unified Undo Button
                    IconButton(
                        onClick = { performUnifiedUndo() },
                        enabled = unifiedCanUndo,
                        modifier = Modifier
                            .testTag("note_undo_button")
                            .size(36.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (unifiedCanUndo) textColor else textColor.copy(alpha = 0.38f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Unified Redo Button
                    IconButton(
                        onClick = { performUnifiedRedo() },
                        enabled = unifiedCanRedo,
                        modifier = Modifier
                            .testTag("note_redo_button")
                            .size(36.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo",
                            tint = if (unifiedCanRedo) textColor else textColor.copy(alpha = 0.38f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Lock / Protect Note toggle
                    IconButton(
                        onClick = { showProtectDialog = true },
                        modifier = Modifier
                            .testTag("note_protect_button")
                            .size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isProtected) Icons.Filled.Lock else Icons.Outlined.Lock,
                            contentDescription = if (isProtected) "Protected Note" else "Protect Note",
                            tint = if (isProtected) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Pin toggle
                    IconButton(
                        onClick = { isPinned = !isPinned },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (isPinned) "Unpin Note" else "Pin Note",
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Overflow Menu for Color, Tags, Archive, Delete
                    var showTopMenu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(
                            onClick = { showTopMenu = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "More options",
                                tint = textColor.copy(alpha = 0.7f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showTopMenu,
                            onDismissRequest = { showTopMenu = false }
                        ) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                text = { Text("Pick Color") },
                                onClick = {
                                    showTopMenu = false
                                    showColorPicker = !showColorPicker
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Tag, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                text = { Text("Manage Tags") },
                                onClick = {
                                    showTopMenu = false
                                    showTagPicker = true
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                text = { Text("Move to Folder") },
                                onClick = {
                                    showTopMenu = false
                                    showFolderPicker = true
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                text = { Text("Insert Images") },
                                onClick = {
                                    showTopMenu = false
                                    launchGalleryPicker()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                text = { Text("Take Photo") },
                                onClick = {
                                    showTopMenu = false
                                    launchCameraCapture()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Brush, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                text = { Text("Draw Sketch") },
                                onClick = {
                                    showTopMenu = false
                                    showSketchDialog = true
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                text = { Text("Set Reminder") },
                                onClick = {
                                    showTopMenu = false
                                    promptReminderPicker()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                text = { Text("Duplicate Note") },
                                onClick = {
                                    showTopMenu = false
                                    val cur = note
                                    if (cur != null && !isNoteBlank()) {
                                        viewModel.duplicateNote(cur.id)
                                    }
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                text = { Text("Version History") },
                                onClick = {
                                    showTopMenu = false
                                    showVersionHistoryDialog = true
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.LibraryAdd, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                text = { Text("Save as Template") },
                                onClick = {
                                    showTopMenu = false
                                    showSaveTemplateDialog = true
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                text = { Text("Export (PDF / MD / TXT / PNG)") },
                                onClick = {
                                    showTopMenu = false
                                    showExportDialog = true
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                text = { Text("Share Note") },
                                onClick = {
                                    showTopMenu = false
                                    val currentNote = note ?: return@DropdownMenuItem
                                    val updatedForShare = currentNote.copy(
                                        title = title,
                                        content = richEditorState.html,
                                        type = type,
                                        checklistJson = Converters.checklistToJson(checklistItems),
                                        colorHex = colorHex,
                                        tagsJson = Converters.stringListToJson(tagNames),
                                        folderId = folderId,
                                        attachmentsJson = Converters.stringListToJson(attachmentPaths),
                                        audioPath = audioPath
                                    )
                                    ShareNoteHelper.shareNote(context, updatedForShare)
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                text = { Text(if (isArchived) "Unarchive" else "Archive") },
                                onClick = {
                                    showTopMenu = false
                                    isArchived = !isArchived
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp)) },
                                text = { Text("Move to Trash", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showTopMenu = false
                                    showDeleteConfirmDialog = true
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(top = 4.dp, bottom = 12.dp)
                ) {
                    RichTextToolbar(
                        isChecklistMode = showChecklistSection,
                        activeFormats = richEditorState.activeFormats,
                        onInsertImage = { launchGalleryPicker() },
                        onToggleChecklistMode = { showChecklistSection = !showChecklistSection },
                        onOpenReminder = { promptReminderPicker() },
                        onToggleBold = { richEditorState.toggleBold() },
                        onToggleItalic = { richEditorState.toggleItalic() },
                        onToggleUnderline = { richEditorState.toggleUnderline() },
                        onToggleStrikethrough = { richEditorState.toggleStrikethrough() },
                        onApplyFontSize = { preset -> richEditorState.setFontSize(preset) },
                        onApplyAlignment = { alignment -> richEditorState.setAlignment(alignment) },
                        onApplyHighlight = { hex -> richEditorState.setHighlight(hex) },
                        onApplyTextColor = { hex -> richEditorState.setTextColor(hex) },
                        onInsertBulletList = { marker -> richEditorState.toggleBulletList(marker) },
                        onInsertNumberedList = { prefix -> richEditorState.toggleNumberedList(prefix) },
                        onApplyHeading = { level -> richEditorState.applyHeading(level) },
                        onToggleQuote = { richEditorState.toggleQuote() },
                        onToggleCode = { richEditorState.toggleCode() },
                        onInsertDivider = { richEditorState.insertDivider() },
                        onInsertLinkClick = { showLinkDialog = true },
                        onTakePhotoClick = { launchCameraCapture() },
                        onOpenSketchClick = { showSketchDialog = true },
                        onOpenDictationClick = { launchVoiceDictation() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rich_text_toolbar")
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Main Editor Scroll Area
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                // Color Picker Row Expandable
                if (showColorPicker) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .clip(RoundedCornerShape(16.dp)),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            ColorPicker(
                                selectedColorId = colorHex,
                                onColorSelected = {
                                    colorHex = it
                                    showColorPicker = false
                                }
                            )
                        }
                    }
                }

                // Tag Chips, Folder & Metadata Row (Compact Material 3 Layout)
                val activeFolderName = allFolders.find { it.id == folderId }?.name
                if (tagNames.isNotEmpty() || reminderAt != null || isProtected || activeFolderName != null) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = 2.dp)
                        ) {
                            if (activeFolderName != null) {
                                AssistChip(
                                    onClick = { showFolderPicker = true },
                                    label = {
                                        Text(
                                            text = activeFolderName,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Folder,
                                            contentDescription = "Folder",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    border = null,
                                    modifier = Modifier.height(28.dp)
                                )
                            }

                            if (isProtected) {
                                AssistChip(
                                    onClick = { showProtectDialog = true },
                                    label = {
                                        Text(
                                            text = "Protected",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Lock,
                                            contentDescription = "Protected note",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        leadingIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    border = null,
                                    modifier = Modifier.height(28.dp)
                                )
                            }

                            if (reminderAt != null) {
                                val remTime = reminderAt
                                val sdf = remember { SimpleDateFormat("EEE, MMM dd HH:mm", Locale.getDefault()) }
                                val timeStr = if (remTime != null) sdf.format(Date(remTime)) else ""
                                val repeatSuffix = if (reminderRepeat != "none") " • ${reminderRepeat.replaceFirstChar { it.uppercase() }}" else ""
                                InputChip(
                                    selected = true,
                                    onClick = { promptReminderPicker() },
                                    label = {
                                        Text(
                                            text = timeStr + repeatSuffix,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            if (reminderRepeat != "none") Icons.Default.Repeat else Icons.Default.Notifications,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove reminder",
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable {
                                                    val curNote = note
                                                    if (curNote != null) {
                                                        viewModel.setReminder(context, curNote, null)
                                                        reminderAt = null
                                                        reminderRepeat = "none"
                                                        reminderCustomDays = ""
                                                    }
                                                }
                                        )
                                    },
                                    colors = InputChipDefaults.inputChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        selectedTrailingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    border = null,
                                    modifier = Modifier.height(28.dp)
                                )
                            }

                            tagNames.forEach { tag ->
                                InputChip(
                                    selected = false,
                                    onClick = {
                                        tagNames = tagNames - tag
                                    },
                                    label = {
                                        Text(
                                            text = "#$tag",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove tag",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    colors = InputChipDefaults.inputChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        labelColor = MaterialTheme.colorScheme.onSurface,
                                        trailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    border = null,
                                    modifier = Modifier.height(28.dp)
                                )
                            }
                        }
                    }
                }

                // Title Input
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = {
                            Text(
                                "Title",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = textColor.copy(alpha = 0.4f)
                                )
                            )
                        },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_title_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent
                        )
                    )
                }
                item {
                    var wordCharStats by remember(noteId) { mutableStateOf(0 to 0) }
                    LaunchedEffect(richEditorState.html, checklistItems) {
                        delay(120)
                        val htmlSnapshot = richEditorState.html
                        val itemsSnapshot = checklistItems
                        wordCharStats = withContext(Dispatchers.Default) {
                            val bodyPlain = RichTextRenderer.stripHtml(htmlSnapshot).trim()
                            val checklistPlain = itemsSnapshot.joinToString(" ") { it.text }.trim()
                            val combined = listOf(bodyPlain, checklistPlain).filter { it.isNotBlank() }.joinToString(" ")
                            val words = if (combined.isBlank()) 0 else combined.split(Regex("\\s+")).count { it.isNotBlank() }
                            words to combined.length
                        }
                    }
                    Text(
                        text = "${wordCharStats.first} words • ${wordCharStats.second} chars",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.55f),
                        modifier = Modifier
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("note_word_char_count")
                    )
                }

                // Attachments Carousel (with single image share & full-screen viewer/OCR dialog)
                if (attachmentPaths.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(attachmentPaths) { path ->
                                val file = File(path)
                                if (file.exists()) {
                                    Box(
                                        modifier = Modifier
                                            .size(100.dp, 100.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                selectedImageIndexForViewer = attachmentPaths.indexOf(path).coerceAtLeast(0)
                                            }
                                    ) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(file)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = "Attachment. Tap for options or share.",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )

                                        // Delete Image Button (Top Right)
                                        IconButton(
                                            onClick = {
                                                attachmentPaths = attachmentPaths - path
                                                ImageUtils.deleteImageFile(path)
                                            },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Remove image",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }

                                        // Quick Single Image Share Button (Bottom Right)
                                        IconButton(
                                            onClick = {
                                                ImageUtils.shareSingleImage(context, path)
                                            },
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f))
                                        ) {
                                            Icon(
                                                Icons.Default.Share,
                                                contentDescription = "Share this image",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Recording Bar OR Voice Note Player Bar
                if (isRecordingAudio) {
                    item {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Mic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        "Recording audio...",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        val path = viewModel.audioRecorder.stopRecording()
                                        isRecordingAudio = false
                                        if (path != null) {
                                            audioPath = path
                                            type = "voice"
                                        }
                                    },
                                    modifier = Modifier.testTag("stop_recording_button")
                                ) {
                                    Icon(
                                        Icons.Default.Stop,
                                        contentDescription = "Stop Recording",
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }
                    }
                } else if (!audioPath.isNullOrBlank()) {
                    item {
                        Spacer(Modifier.height(8.dp))
                        VoiceNotePlayerBar(
                            audioPath = audioPath!!,
                            audioPlayer = viewModel.audioPlayer,
                            onDeleteAudio = {
                                runCatching { File(audioPath!!).delete() }
                                audioPath = null
                                if (type == "voice") type = "text"
                            }
                        )
                    }
                }

                // Regular Note Body Native Rich Text Editor (Always available for rich paragraphs, styling, bullet lists)
                item {
                    Spacer(Modifier.height(4.dp))
                    NativeRichTextEditor(
                        state = richEditorState,
                        textColor = textColor,
                        placeholder = "Note content...",
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_content_input")
                    )
                }

                // Auto-detected clickable URLs, Emails & Phone numbers bar
                item {
                    var detectedLinks by remember(noteId) { mutableStateOf<List<DetectedLinkItem>>(emptyList()) }
                    LaunchedEffect(richEditorState.html) {
                        delay(150)
                        val htmlSnapshot = richEditorState.html
                        detectedLinks = withContext(Dispatchers.Default) {
                            val plain = RichTextRenderer.stripHtml(htmlSnapshot)
                            if (plain.isBlank()) return@withContext emptyList()
                            val found = mutableListOf<DetectedLinkItem>()
                            val seen = mutableSetOf<String>()

                            val emailMatcher = Patterns.EMAIL_ADDRESS.matcher(plain)
                            while (emailMatcher.find() && found.size < 8) {
                                val email = emailMatcher.group().orEmpty()
                                val uri = "mailto:$email"
                                if (email.isNotBlank() && seen.add(uri)) {
                                    found.add(DetectedLinkItem("email", email, uri))
                                }
                            }

                            val urlMatcher = Patterns.WEB_URL.matcher(plain)
                            while (urlMatcher.find() && found.size < 8) {
                                val raw = urlMatcher.group().orEmpty()
                                val full = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
                                if (raw.isNotBlank() && !raw.contains("@") && seen.add(full)) {
                                    found.add(DetectedLinkItem("url", raw, full))
                                }
                            }

                            val phoneMatcher = Patterns.PHONE.matcher(plain)
                            while (phoneMatcher.find() && found.size < 8) {
                                val phone = phoneMatcher.group().orEmpty().trim()
                                val digits = phone.count { it.isDigit() }
                                val uri = "tel:$phone"
                                if (digits >= 7 && seen.add(uri)) {
                                    found.add(DetectedLinkItem("phone", phone, uri))
                                }
                            }
                            found
                        }
                    }

                    if (detectedLinks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            detectedLinks.forEach { link ->
                                val icon = when (link.kind) {
                                    "email" -> Icons.Default.Email
                                    "phone" -> Icons.Default.Phone
                                    else -> Icons.Default.Link
                                }
                                AssistChip(
                                    onClick = {
                                        runCatching {
                                            val action = when (link.kind) {
                                                "email" -> Intent.ACTION_SENDTO
                                                "phone" -> Intent.ACTION_DIAL
                                                else -> Intent.ACTION_VIEW
                                            }
                                            context.startActivity(Intent(action, Uri.parse(link.uri)))
                                        }
                                    },
                                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = {
                                        Text(
                                            link.display,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // Interactive Checklist Section (Coexists with rich text body seamlessly)
                if (showChecklistSection || checklistItems.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(16.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val completedCount = checklistItems.count { it.isChecked }
                                val totalCount = checklistItems.size
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.CheckBox,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (totalCount > 0) "Checklist ($completedCount/$totalCount)" else "Checklist",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = textColor
                                    )
                                }

                                if (completedCount > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                val unchecked = checklistItems.filter { !it.isChecked }
                                                val checked = checklistItems.filter { it.isChecked }
                                                updateChecklist(unchecked + checked)
                                            },
                                            modifier = Modifier.testTag("checklist_move_checked_bottom")
                                        ) {
                                            Icon(
                                                Icons.Default.VerticalAlignBottom,
                                                contentDescription = "Move checked items to bottom",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                updateChecklist(checklistItems.filter { !it.isChecked })
                                            }
                                        ) {
                                            Text("Clear Checked", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    items(checklistItems, key = { it.id }) { item ->
                        val itemIndex = checklistItems.indexOfFirst { it.id == item.id }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            Checkbox(
                                checked = item.isChecked,
                                onCheckedChange = { checked ->
                                    updateChecklist(checklistItems.map {
                                        if (it.id == item.id) it.copy(isChecked = checked) else it
                                    })
                                }
                            )

                            OutlinedTextField(
                                value = item.text,
                                onValueChange = { newTxt ->
                                    updateChecklist(checklistItems.map {
                                        if (it.id == item.id) it.copy(text = newTxt) else it
                                    })
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (item.isChecked) textColor.copy(alpha = 0.5f) else textColor
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent
                                )
                            )

                            if (checklistItems.size > 1) {
                                IconButton(
                                    onClick = {
                                        if (itemIndex > 0) {
                                            val mutable = checklistItems.toMutableList()
                                            val moved = mutable.removeAt(itemIndex)
                                            mutable.add(itemIndex - 1, moved)
                                            updateChecklist(mutable)
                                        }
                                    },
                                    enabled = itemIndex > 0,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ArrowUpward,
                                        contentDescription = "Move item up",
                                        tint = textColor.copy(alpha = if (itemIndex > 0) 0.6f else 0.25f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (itemIndex in 0 until checklistItems.lastIndex) {
                                            val mutable = checklistItems.toMutableList()
                                            val moved = mutable.removeAt(itemIndex)
                                            mutable.add(itemIndex + 1, moved)
                                            updateChecklist(mutable)
                                        }
                                    },
                                    enabled = itemIndex in 0 until checklistItems.lastIndex,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ArrowDownward,
                                        contentDescription = "Move item down",
                                        tint = textColor.copy(alpha = if (itemIndex < checklistItems.lastIndex) 0.6f else 0.25f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    updateChecklist(checklistItems.filter { it.id != item.id })
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Delete Item", tint = textColor.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            OutlinedTextField(
                                value = newChecklistText,
                                onValueChange = { newChecklistText = it },
                                placeholder = { Text("Add checklist item...", color = textColor.copy(alpha = 0.5f)) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_checklist_item_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent
                                )
                            )
                            if (newChecklistText.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        updateChecklist(checklistItems + ChecklistItem(
                                            id = UUID.randomUUID().toString(),
                                            text = newChecklistText.trim()
                                        ))
                                        newChecklistText = ""
                                    }
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = "Add Item", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }


        }

        // Tag Picker Dialog
        if (showTagPicker) {
            TagPickerDialog(
                availableTags = allTags,
                selectedTagNames = tagNames,
                onTagToggled = { tag ->
                    tagNames = if (tagNames.contains(tag)) tagNames - tag else tagNames + tag
                },
                onCreateTag = { newTag ->
                    viewModel.createNewTag(newTag)
                    tagNames = tagNames + newTag
                },
                onDismiss = { showTagPicker = false }
            )
        }

        // Note Protection Dialog (Requirement 9)
        if (showProtectDialog) {
            var customPasswordInput by remember { mutableStateOf(protectedPassword ?: "") }
            var setCustomPassword by remember { mutableStateOf(!protectedPassword.isNullOrBlank()) }

            AlertDialog(
                onDismissRequest = { showProtectDialog = false },
                title = { Text(if (isProtected) "Note Protection Settings" else "Protect Note") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Protect this note with password or biometrics so its contents stay private.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = isProtected,
                                onCheckedChange = { isProtected = it }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Enable Note Protection", fontWeight = FontWeight.SemiBold)
                        }

                        if (isProtected) {
                            OutlinedTextField(
                                value = customPasswordInput,
                                onValueChange = { customPasswordInput = it },
                                label = { Text("Specific Note Password (optional)") },
                                placeholder = { Text("Leave blank to use App Lock") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            protectedPassword = if (customPasswordInput.isNotBlank()) customPasswordInput else null
                            showProtectDialog = false
                        }
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showProtectDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        // Delete Confirmation Dialog (Requirement 7)
        if (showDeleteConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirmDialog = false },
                title = { Text("Move note to Trash?") },
                text = { Text("This note will be moved to the Trash. You can restore it anytime within 30 days.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (hasExited) return@TextButton
                            hasExited = true
                            showDeleteConfirmDialog = false
                            val noteToTrash = note
                            DraftRecoveryManager.clearDraft(context)
                            onBack()
                            if (noteToTrash != null) {
                                viewModel.moveToTrash(noteToTrash.id)
                            }
                        }
                    ) {
                        Text("Move to Trash", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirmDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
        // Full-Screen Zoomable Image Viewer + On-Device ML Kit OCR Dialog (Phase C)
        selectedImageIndexForViewer?.let { idx ->
            ImageViewerDialog(
                imagePaths = attachmentPaths,
                initialIndex = idx,
                onDeleteImage = { delPath ->
                    attachmentPaths = attachmentPaths - delPath
                    ImageUtils.deleteImageFile(delPath)
                },
                onInsertOcrText = { ocrText ->
                    richEditorState.insertText("\n$ocrText\n")
                },
                onDismiss = { selectedImageIndexForViewer = null }
            )
        }

        // Drawing & Sketch Pad Dialog (Phase C)
        if (showSketchDialog) {
            SketchPadDialog(
                onSaveSketch = { path ->
                    attachmentPaths = attachmentPaths + path
                },
                onDismiss = { showSketchDialog = false }
            )
        }

        // Live Voice Dictation Dialog (Phase C)
        if (showDictationDialog) {
            SpeechDictationDialog(
                onTextFinalized = { spoken ->
                    richEditorState.insertText(spoken)
                },
                onDismiss = { showDictationDialog = false }
            )
        }

        // Insert Hyperlink Dialog (Phase C)
        if (showLinkDialog) {
            var linkLabel by remember { mutableStateOf("") }
            var linkUrl by remember { mutableStateOf("https://") }
            AlertDialog(
                onDismissRequest = { showLinkDialog = false },
                icon = { Icon(Icons.Default.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                title = { Text("Insert Link") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = linkLabel,
                            onValueChange = { linkLabel = it },
                            label = { Text("Display Text (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = linkUrl,
                            onValueChange = { linkUrl = it },
                            label = { Text("URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (linkUrl.isNotBlank()) {
                                richEditorState.insertLink(linkLabel, linkUrl)
                            }
                            showLinkDialog = false
                        },
                        enabled = linkUrl.isNotBlank() && linkUrl != "https://"
                    ) { Text("Insert") }
                },
                dismissButton = {
                    TextButton(onClick = { showLinkDialog = false }) { Text("Cancel") }
                }
            )
        }

        // Repeating Reminder Picker Dialog (Phase B)
        if (showReminderDialog) {
            ReminderPickerDialog(
                initialTimeMs = reminderAt,
                initialRepeatRule = reminderRepeat,
                initialCustomDays = reminderCustomDays,
                onConfirm = { timeMs, repeatRule, customDays ->
                    reminderAt = timeMs
                    reminderRepeat = repeatRule
                    reminderCustomDays = customDays
                    val curNote = note
                    if (curNote != null) {
                        val updatedForReminder = curNote.copy(
                            title = title,
                            content = richEditorState.html,
                            type = type,
                            checklistJson = Converters.checklistToJson(checklistItems),
                            colorHex = colorHex,
                            tagsJson = Converters.stringListToJson(tagNames),
                            folderId = folderId,
                            reminderAt = timeMs,
                            reminderRepeat = repeatRule,
                            reminderCustomDays = customDays
                        )
                        viewModel.setReminder(context, updatedForReminder, timeMs, repeatRule, customDays)
                    }
                },
                onClearReminder = {
                    val curNote = note
                    if (curNote != null) {
                        viewModel.setReminder(context, curNote, null)
                    }
                    reminderAt = null
                    reminderRepeat = "none"
                    reminderCustomDays = ""
                },
                onDismiss = { showReminderDialog = false }
            )
        }

        // Folder Picker Dialog (Phase B)
        if (showFolderPicker) {
            var inlineNewFolder by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showFolderPicker = false },
                icon = { Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                title = { Text("Select Folder") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                folderId = null
                                showFolderPicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (folderId == null) "✓ Unfiled (No Folder)" else "Unfiled (No Folder)") }

                        allFolders.forEach { folder ->
                            TextButton(
                                onClick = {
                                    folderId = folder.id
                                    showFolderPicker = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (folderId == folder.id) "✓ ${folder.name}" else folder.name)
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = inlineNewFolder,
                                onValueChange = { inlineNewFolder = it },
                                label = { Text("New folder") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (inlineNewFolder.isNotBlank()) {
                                        viewModel.createFolder(inlineNewFolder)
                                        inlineNewFolder = ""
                                    }
                                },
                                enabled = inlineNewFolder.isNotBlank()
                            ) { Text("Add") }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showFolderPicker = false }) { Text("Done") }
                }
            )
        }

        // Save as Template Dialog (Phase B)
        if (showSaveTemplateDialog) {
            var templateName by remember { mutableStateOf(title.ifBlank { "My Template" }) }
            AlertDialog(
                onDismissRequest = { showSaveTemplateDialog = false },
                icon = { Icon(Icons.Default.LibraryAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                title = { Text("Save as Template") },
                text = {
                    OutlinedTextField(
                        value = templateName,
                        onValueChange = { templateName = it },
                        label = { Text("Template Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.saveNoteAsTemplate(
                                name = templateName,
                                title = title,
                                content = richEditorState.html,
                                type = if (checklistItems.isNotEmpty() && RichTextRenderer.stripHtml(richEditorState.html).isBlank()) "checklist" else type,
                                checklistJson = Converters.checklistToJson(checklistItems)
                            )
                            showSaveTemplateDialog = false
                        },
                        enabled = templateName.isNotBlank()
                    ) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { showSaveTemplateDialog = false }) { Text("Cancel") }
                }
            )
        }

        // Export Format Dialog (Phase B)
        if (showExportDialog) {
            val currentSnapshot = (note ?: NoteEntity(id = noteId)).copy(
                title = title,
                content = richEditorState.html,
                type = type,
                checklistJson = Converters.checklistToJson(checklistItems),
                tagsJson = Converters.stringListToJson(tagNames),
                attachmentsJson = Converters.stringListToJson(attachmentPaths),
                updatedAt = System.currentTimeMillis()
            )
            AlertDialog(
                onDismissRequest = { showExportDialog = false },
                icon = { Icon(Icons.Default.FileDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                title = { Text("Export Note") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportFormat.entries.forEach { format ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showExportDialog = false
                                        NoteExportHelper.exportAndShare(context, currentSnapshot, format)
                                    }
                                    .testTag("export_format_${format.extension}")
                            ) {
                                Text(
                                    text = format.label,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showExportDialog = false }) { Text("Close") }
                }
            )
        }

        // Version History & Diff Dialog (Phase B)
        if (showVersionHistoryDialog && note != null) {
            val versions by remember(note!!.id) {
                viewModel.getVersionsForNote(note!!.id)
            }.collectAsState(initial = emptyList())
            var selectedVersionForDiff by remember { mutableStateOf<NoteVersionEntity?>(null) }

            AlertDialog(
                onDismissRequest = { showVersionHistoryDialog = false },
                icon = { Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                title = {
                    Text(if (selectedVersionForDiff == null) "Version History (${versions.size})" else "Version Diff")
                },
                text = {
                    val diffVer = selectedVersionForDiff
                    if (diffVer == null) {
                        if (versions.isEmpty()) {
                            Text(
                                "No previous snapshots saved yet. Snapshots are recorded automatically as you edit.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.height(300.dp)
                            ) {
                                items(versions, key = { it.id }) { ver ->
                                    val timeStr = SimpleDateFormat("MMM dd, HH:mm:ss", Locale.getDefault())
                                        .format(Date(ver.createdAt))
                                    val preview = RichTextRenderer.stripHtml(ver.content).trim()
                                        .ifBlank { ver.title.ifBlank { "Snapshot" } }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { selectedVersionForDiff = ver }
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                timeStr,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                preview,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val oldLines = remember(diffVer.id) {
                            (listOf(diffVer.title) + RichTextRenderer.stripHtml(diffVer.content).lines())
                                .filter { it.isNotBlank() }
                        }
                        val currentLines = remember(title, richEditorState.html) {
                            (listOf(title) + RichTextRenderer.stripHtml(richEditorState.html).lines())
                                .filter { it.isNotBlank() }
                        }
                        val removed = oldLines.filter { it !in currentLines }
                        val added = currentLines.filter { it !in oldLines }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Comparing snapshot vs current note:",
                                style = MaterialTheme.typography.labelMedium
                            )
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.height(240.dp)
                            ) {
                                items(removed) { line ->
                                    Text(
                                        "- $line",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFB91C1C)
                                    )
                                }
                                items(added) { line ->
                                    Text(
                                        "+ $line",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF15803D)
                                    )
                                }
                                if (removed.isEmpty() && added.isEmpty()) {
                                    item {
                                        Text(
                                            RichTextRenderer.stripHtml(diffVer.content).ifBlank { "(Identical text)" },
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    val diffVer = selectedVersionForDiff
                    if (diffVer != null) {
                        Button(
                            onClick = {
                                viewModel.restoreVersion(note!!.id, diffVer) { restored ->
                                    note = restored
                                    title = restored.title
                                    richEditorState.setHtmlContent(restored.content)
                                    checklistItems = Converters.jsonToChecklist(restored.checklistJson)
                                    if (checklistItems.isNotEmpty()) showChecklistSection = true
                                    showVersionHistoryDialog = false
                                }
                            }
                        ) { Text("Restore Version") }
                    } else {
                        TextButton(onClick = { showVersionHistoryDialog = false }) { Text("Close") }
                    }
                },
                dismissButton = {
                    if (selectedVersionForDiff != null) {
                        TextButton(onClick = { selectedVersionForDiff = null }) { Text("Back") }
                    }
                }
            )
        }
    }
}

