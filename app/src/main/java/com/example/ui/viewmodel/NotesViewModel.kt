package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.backup.BackupHistoryEntry
import com.example.data.backup.BackupSerializer
import com.example.data.backup.BackupService
import com.example.data.backup.BackupStatusSnapshot
import com.example.data.backup.DraftRecoveryData
import com.example.data.backup.DraftRecoveryManager
import com.example.data.backup.RestoreMode
import com.example.data.backup.RestorePreview
import com.example.data.cache.PreloadedNotePreview
import com.example.data.cache.PreloadedNotesCache
import com.example.data.local.AppDatabase
import com.example.data.local.Converters
import com.example.data.local.FolderEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NoteTemplateEntity
import com.example.data.local.NoteVersionEntity
import com.example.data.local.TagEntity
import com.example.data.repository.NotesRepository
import com.example.data.repository.SettingsRepository
import com.example.util.AudioPlayer
import com.example.util.AudioRecorder
import com.example.util.ImageUtils
import com.example.util.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class NotesViewModel(application: Application) : AndroidViewModel(application) {

    init {
        PreloadedNotesCache.preloadAsync(application)
    }

    private val db = AppDatabase.getDatabase(application)
    val settingsRepository = SettingsRepository(application)
    val backupService = BackupService.getInstance(application)
    val repository = NotesRepository(
        noteDao = db.noteDao(),
        tagDao = db.tagDao(),
        settingsRepository = settingsRepository,
        onDataChanged = { backupService.notifyDataChanged() },
        folderDao = db.folderDao(),
        noteVersionDao = db.noteVersionDao(),
        noteTemplateDao = db.noteTemplateDao()
    )

    private val noteLookupCache = ConcurrentHashMap<String, NoteEntity>()
    val preloadedPreviews: StateFlow<Map<String, PreloadedNotePreview>> = PreloadedNotesCache.previews

    private val _hasLoadedNotes = MutableStateFlow(PreloadedNotesCache.isLoaded)
    val hasLoadedNotes: StateFlow<Boolean> = _hasLoadedNotes.asStateFlow()

    val backupStatus: StateFlow<BackupStatusSnapshot> = backupService.status

    val isDataDirty: StateFlow<Boolean> = settingsRepository.isDataDirty.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = settingsRepository.getFastIsDataDirty()
    )

    val driveFolderSelected: StateFlow<Boolean> = settingsRepository.driveFolderSelected.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = false
    )

    val lastBackupDateString: StateFlow<String> = settingsRepository.lastBackupDateString.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ""
    )

    val audioRecorder = AudioRecorder(application)
    val audioPlayer = AudioPlayer(application)

    // Search & Filters
    val searchQuery = MutableStateFlow("")
    val selectedTagFilter = MutableStateFlow<String?>(null)
    val selectedColorFilter = MutableStateFlow<String?>(null)
    val selectedTypeFilter = MutableStateFlow<String?>(null)
    val selectedFolderFilter = MutableStateFlow<String?>(null)
    val hasImageFilter = MutableStateFlow(false)
    val hasReminderFilter = MutableStateFlow(false)
    val dateRangeFilter = MutableStateFlow("all") // "all", "today", "week", "month"

    val sortOrder: StateFlow<String> = settingsRepository.sortOrder.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = settingsRepository.getFastSortOrder()
    )

    val recentSearches: StateFlow<List<String>> = settingsRepository.recentSearches.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val savedSearches: StateFlow<List<String>> = settingsRepository.savedSearches.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val viewMode: StateFlow<String> = settingsRepository.viewMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = settingsRepository.getFastViewMode()
    )

    val allTags: StateFlow<List<TagEntity>> = repository.allTags.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PreloadedNotesCache.tagsSnapshot
    )

    val allFolders: StateFlow<List<FolderEntity>> = repository.allFolders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PreloadedNotesCache.foldersSnapshot
    )

    val allTemplates: StateFlow<List<NoteTemplateEntity>> = repository.allTemplates.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PreloadedNotesCache.templatesSnapshot
    )

    val pinnedOrder: StateFlow<List<List<String>>> = settingsRepository.pinnedOrder.map { listOf(it) }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    // Multi-select state
    val selectedNoteIds = MutableStateFlow<Set<String>>(emptySet())

    // Crash-safe draft recovery state (A10)
    private val _pendingDraftRecovery = MutableStateFlow<DraftRecoveryData?>(null)
    val pendingDraftRecovery: StateFlow<DraftRecoveryData?> = _pendingDraftRecovery.asStateFlow()

    @OptIn(FlowPreview::class)
    private val filterStage1 = combine(
        selectedTagFilter,
        selectedColorFilter,
        selectedTypeFilter,
        selectedFolderFilter,
        hasImageFilter
    ) { tag, color, type, folder, hasImg ->
        FilterPartA(tag, color, type, folder, hasImg)
    }

    private val filterStage2 = combine(
        hasReminderFilter,
        dateRangeFilter,
        sortOrder,
        settingsRepository.pinnedOrder
    ) { hasRem, dateRange, sort, po ->
        FilterPartB(hasRem, dateRange, sort, po)
    }

    @OptIn(FlowPreview::class)
    val activeNotes: StateFlow<List<NoteEntity>> = searchQuery
        .debounce { if (it.isBlank()) 0L else 60L }
        .distinctUntilChanged()
        .flatMapLatest { query ->
            if (query.isNotBlank()) repository.searchNotes(query) else repository.activeNotes
        }
        .onEach { list ->
            list.forEach { noteLookupCache[it.id] = it }
            _hasLoadedNotes.value = true
        }
        .combine(combine(filterStage1, filterStage2) { a, b -> Pair(a, b) }) { notes, (fa, fb) ->
            val now = System.currentTimeMillis()
            val minTimestamp = when (fb.dateRange) {
                "today" -> now - TimeUnit.DAYS.toMillis(1)
                "week" -> now - TimeUnit.DAYS.toMillis(7)
                "month" -> now - TimeUnit.DAYS.toMillis(30)
                else -> 0L
            }

            val filtered = notes.filter { note ->
                val matchesTag = fa.tag == null || Converters.jsonToStringList(note.tagsJson).contains(fa.tag)
                val matchesColor = fa.color == null || note.colorHex == fa.color
                val matchesType = fa.type == null || note.type == fa.type
                val matchesFolder = when (fa.folder) {
                    null -> true
                    "__unfiled__" -> note.folderId.isNullOrBlank()
                    else -> note.folderId == fa.folder
                }
                val matchesImg = !fa.hasImage || Converters.jsonToStringList(note.attachmentsJson).isNotEmpty()
                val matchesRem = !fb.hasReminder || note.reminderAt != null
                val matchesDate = minTimestamp == 0L || note.updatedAt >= minTimestamp

                matchesTag && matchesColor && matchesType && matchesFolder && matchesImg && matchesRem && matchesDate
            }

            val pinnedIds = fb.pinnedOrder
            val pinned = filtered.filter { it.isPinned }.sortedWith { a, b ->
                val idxA = pinnedIds.indexOf(a.id)
                val idxB = pinnedIds.indexOf(b.id)
                val posA = if (idxA != -1) idxA else Int.MAX_VALUE
                val posB = if (idxB != -1) idxB else Int.MAX_VALUE
                if (posA != posB) posA.compareTo(posB) else b.updatedAt.compareTo(a.updatedAt)
            }

            val others = filtered.filter { !it.isPinned }.let { unpinnedList ->
                when (fb.sort) {
                    "created" -> unpinnedList.sortedByDescending { it.createdAt }
                    "alphabetical" -> unpinnedList.sortedBy { it.title.ifBlank { "\uFFFF" }.lowercase() }
                    "manual" -> unpinnedList.sortedWith(compareBy<NoteEntity> { it.sortOrder }.thenByDescending { it.updatedAt })
                    else -> unpinnedList.sortedByDescending { it.updatedAt }
                }
            }

            pinned + others
        }
        .flowOn(Dispatchers.Default)
        .onEach { filtered ->
            viewModelScope.launch(Dispatchers.Default) {
                PreloadedNotesCache.updateSnapshotsAndPrecompute(filtered)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = PreloadedNotesCache.activeNotesSnapshot
        )

    val archivedNotes: StateFlow<List<NoteEntity>> = repository.archivedNotes
        .onEach { list ->
            list.forEach { noteLookupCache[it.id] = it }
            viewModelScope.launch(Dispatchers.Default) {
                PreloadedNotesCache.updateSnapshotsAndPrecompute(list)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = PreloadedNotesCache.archivedNotesSnapshot
        )

    val trashedNotes: StateFlow<List<NoteEntity>> = repository.trashedNotes
        .onEach { list ->
            list.forEach { noteLookupCache[it.id] = it }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = PreloadedNotesCache.trashedNotesSnapshot
        )

    val upcomingReminders: StateFlow<List<NoteEntity>> = repository.upcomingReminders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val allReminders: StateFlow<List<NoteEntity>> = repository.allRemindersFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    private val _userMessage = MutableSharedFlow<String>()
    val userMessage: SharedFlow<String> = _userMessage.asSharedFlow()

    val unlockedNoteIds = MutableStateFlow<Set<String>>(emptySet())

    fun getCachedNote(noteId: String): NoteEntity? {
        return noteLookupCache[noteId]
            ?: PreloadedNotesCache.getNote(noteId)
            ?: activeNotes.value.find { it.id == noteId }
            ?: archivedNotes.value.find { it.id == noteId }
            ?: trashedNotes.value.find { it.id == noteId }
    }

    fun saveNoteImmediateAsync(note: NoteEntity) {
        noteLookupCache[note.id] = note
        PreloadedNotesCache.putNote(note)
        viewModelScope.launch(NonCancellable + Dispatchers.IO) {
            repository.saveNote(note)
        }
    }

    fun deleteEmptyNoteAsync(noteId: String) {
        noteLookupCache.remove(noteId)
        PreloadedNotesCache.removeNote(noteId)
        viewModelScope.launch(NonCancellable + Dispatchers.IO) {
            repository.deletePermanently(noteId)
        }
    }

    fun updateNoteColorFast(note: NoteEntity, colorId: String) {
        val updated = note.copy(colorHex = colorId, updatedAt = System.currentTimeMillis())
        saveNoteImmediateAsync(updated)
    }

    fun unlockNote(noteId: String) {
        unlockedNoteIds.value = unlockedNoteIds.value + noteId
    }

    fun lockAllProtectedNotes() {
        unlockedNoteIds.value = emptySet()
    }

    fun isNoteUnlocked(noteId: String): Boolean = unlockedNoteIds.value.contains(noteId)

    suspend fun tryUnlockAndUnsealNote(note: NoteEntity, enteredPassword: String): Boolean {
        if (BackupSerializer.isSealedEncryptedNote(note)) {
            val decrypted = BackupSerializer.tryDecryptSealedNoteContent(note.content, enteredPassword)
                ?: return false
            val unsealed = note.copy(
                title = decrypted.title,
                content = decrypted.content,
                checklistJson = decrypted.checklistJson,
                protectedPassword = enteredPassword
            )
            repository.saveNote(unsealed)
            unlockNote(note.id)
            return true
        }
        return false
    }

    private val _isRecordingVoice = MutableStateFlow(false)
    val isRecordingVoice: StateFlow<Boolean> = _isRecordingVoice.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.purgeOldTrashedNotes()
            repository.seedBuiltInTemplatesIfEmpty()
            checkPendingDraftRecovery()
            backupService.checkDailySafetyBackup()
        }
    }

    private suspend fun checkPendingDraftRecovery() {
        val draft = DraftRecoveryManager.loadDraft(getApplication()) ?: return
        val hasContent = draft.title.isNotBlank() ||
            draft.contentHtml.isNotBlank() ||
            Converters.jsonToChecklist(draft.checklistJson).isNotEmpty()
        if (!hasContent) {
            DraftRecoveryManager.clearDraft(getApplication())
            return
        }
        val savedNote = if (!draft.isNewNote) repository.getNoteByIdSync(draft.noteId) else null
        if (savedNote == null || draft.savedAt > savedNote.updatedAt) {
            _pendingDraftRecovery.value = draft
        } else {
            DraftRecoveryManager.clearDraft(getApplication())
        }
    }

    fun recoverUnsavedDraft(onReadyToOpen: (String) -> Unit) {
        val draft = _pendingDraftRecovery.value ?: return
        viewModelScope.launch {
            val existing = repository.getNoteByIdSync(draft.noteId)
            val restored = (existing ?: NoteEntity(id = draft.noteId, type = draft.type)).copy(
                title = draft.title,
                content = draft.contentHtml,
                type = draft.type,
                checklistJson = draft.checklistJson,
                colorHex = draft.colorHex,
                tagsJson = draft.tagsJson,
                updatedAt = System.currentTimeMillis()
            )
            repository.saveNote(restored)
            DraftRecoveryManager.clearDraft(getApplication())
            _pendingDraftRecovery.value = null
            _userMessage.emit("Recovered unsaved draft")
            onReadyToOpen(restored.id)
        }
    }

    fun discardUnsavedDraft() {
        DraftRecoveryManager.clearDraft(getApplication())
        _pendingDraftRecovery.value = null
    }

    fun performAutoBackupIfDirty() = backupService.backupOnBackgroundIfDirty()

    fun backupNow() {
        viewModelScope.launch {
            val ok = backupService.backupNow()
            _userMessage.emit(if (ok) "Backup verified and saved" else backupService.status.value.statusReason)
        }
    }

    fun toggleLocalBackup(enabled: Boolean) {
        viewModelScope.launch { backupService.toggleLocalBackup(enabled) }
    }

    fun setLocalFolderUri(uri: Uri) {
        viewModelScope.launch {
            backupService.setLocalFolderUri(uri)
            _userMessage.emit("Local backup folder saved")
        }
    }

    fun toggleDriveBackup(enabled: Boolean) {
        viewModelScope.launch { backupService.toggleDriveBackup(enabled) }
    }

    fun configureBackupPassphrase(enabled: Boolean, passphrase: String = "") {
        viewModelScope.launch {
            backupService.configureBackupPassphrase(enabled, passphrase)
            _userMessage.emit(if (enabled) "Backup encryption enabled" else "Backup encryption disabled")
        }
    }

    fun deleteBackupHistory(entry: BackupHistoryEntry) {
        viewModelScope.launch {
            backupService.deleteHistoryEntry(entry)
                .onSuccess { _userMessage.emit("Deleted ${entry.fileName}") }
                .onFailure { _userMessage.emit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun restoreFromPreview(preview: RestorePreview, mode: RestoreMode) {
        viewModelScope.launch {
            backupService.restoreFromPreview(preview, mode)
                .onSuccess { count -> _userMessage.emit("Restored $count notes (${mode.name.lowercase()})") }
                .onFailure { _userMessage.emit(it.localizedMessage ?: "Restore failed") }
        }
    }

    fun undoLastRestore() {
        viewModelScope.launch {
            backupService.undoLastRestore()
                .onSuccess { count -> _userMessage.emit("Restore undone ($count notes restored)") }
                .onFailure { _userMessage.emit(it.localizedMessage ?: "Undo failed") }
        }
    }

    // Search & Filters actions
    fun setSearchQuery(query: String) { searchQuery.value = query }

    fun submitSearchQuery(query: String) {
        searchQuery.value = query
        if (query.isNotBlank()) {
            viewModelScope.launch { settingsRepository.addRecentSearch(query) }
        }
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch { settingsRepository.removeRecentSearch(query) }
    }

    fun toggleSavedSearch(query: String) {
        viewModelScope.launch {
            settingsRepository.toggleSavedSearch(query)
            _userMessage.emit("Updated saved searches")
        }
    }

    fun setSelectedTagFilter(tag: String?) {
        selectedTagFilter.value = if (selectedTagFilter.value == tag) null else tag
    }

    fun setSelectedColorFilter(colorId: String?) {
        selectedColorFilter.value = if (selectedColorFilter.value == colorId) null else colorId
    }

    fun setSelectedTypeFilter(type: String?) {
        selectedTypeFilter.value = if (selectedTypeFilter.value == type) null else type
    }

    fun setSelectedFolderFilter(folderId: String?) {
        selectedFolderFilter.value = if (selectedFolderFilter.value == folderId) null else folderId
    }

    fun clearAllFilters() {
        selectedTagFilter.value = null
        selectedColorFilter.value = null
        selectedTypeFilter.value = null
        selectedFolderFilter.value = null
        hasImageFilter.value = false
        hasReminderFilter.value = false
        dateRangeFilter.value = "all"
    }

    fun setSortOrder(order: String) {
        viewModelScope.launch { settingsRepository.setSortOrder(order) }
    }

    fun toggleViewMode() {
        viewModelScope.launch {
            val newMode = if (viewMode.value == "grid") "list" else "grid"
            settingsRepository.setViewMode(newMode)
        }
    }

    // Multi-Select & Bulk Operations
    fun toggleNoteSelection(noteId: String) {
        val current = selectedNoteIds.value.toMutableSet()
        if (!current.add(noteId)) current.remove(noteId)
        selectedNoteIds.value = current
    }

    fun selectAllVisibleNotes() {
        selectedNoteIds.value = activeNotes.value.map { it.id }.toSet()
    }

    fun clearSelection() {
        selectedNoteIds.value = emptySet()
    }

    fun bulkTogglePin() {
        val ids = selectedNoteIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val notes = ids.mapNotNull { repository.getNoteByIdSync(it) }
            val pinTarget = notes.any { !it.isPinned }
            notes.forEach { n -> repository.saveNote(n.copy(isPinned = pinTarget)) }
            clearSelection()
            _userMessage.emit(if (pinTarget) "Pinned ${notes.size} notes" else "Unpinned ${notes.size} notes")
        }
    }

    fun bulkArchive() {
        val ids = selectedNoteIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { id ->
                val n = repository.getNoteByIdSync(id)
                if (n != null) repository.saveNote(n.copy(isArchived = true, isPinned = false))
            }
            clearSelection()
            _userMessage.emit("Archived ${ids.size} notes")
        }
    }

    fun bulkMoveToFolder(folderId: String?) {
        val ids = selectedNoteIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { repository.setNoteFolder(it, folderId) }
            clearSelection()
            _userMessage.emit("Moved ${ids.size} notes")
        }
    }

    fun bulkChangeColor(colorId: String) {
        val ids = selectedNoteIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { repository.setNoteColor(it, colorId) }
            clearSelection()
            _userMessage.emit("Updated color for ${ids.size} notes")
        }
    }

    fun bulkAddTag(tagName: String) {
        val ids = selectedNoteIds.value.toList()
        if (ids.isEmpty() || tagName.isBlank()) return
        viewModelScope.launch {
            ids.forEach { id ->
                val note = repository.getNoteByIdSync(id)
                if (note != null) {
                    val existing = Converters.jsonToStringList(note.tagsJson)
                    if (!existing.contains(tagName)) {
                        repository.saveNote(note.copy(tagsJson = Converters.stringListToJson(existing + tagName)))
                    }
                }
            }
            clearSelection()
            _userMessage.emit("Tagged ${ids.size} notes with #$tagName")
        }
    }

    fun bulkMoveToTrash() {
        val ids = selectedNoteIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { id ->
                repository.moveToTrash(id)
                ReminderScheduler.cancelReminder(getApplication(), id)
            }
            clearSelection()
            _userMessage.emit("Moved ${ids.size} notes to Trash")
        }
    }

    fun mergeSelectedNotes(onMergedOpen: (String) -> Unit) {
        val ids = selectedNoteIds.value.toList()
        if (ids.size < 2) return
        viewModelScope.launch {
            val merged = repository.mergeNotes(ids)
            clearSelection()
            if (merged != null) {
                _userMessage.emit("Merged into \"${merged.title}\"")
                onMergedOpen(merged.id)
            } else {
                _userMessage.emit("Select at least 2 unlocked notes to merge")
            }
        }
    }

    fun duplicateNote(noteId: String, onDuplicated: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            val copy = repository.duplicateNote(noteId)
            if (copy != null) {
                _userMessage.emit("Duplicated note")
                onDuplicated?.invoke(copy.id)
            }
        }
    }

    fun togglePin(noteId: String) {
        viewModelScope.launch {
            val note = activeNotes.value.find { it.id == noteId }
            val currentOrder = settingsRepository.pinnedOrder.first().toMutableList()
            if (note != null && !note.isPinned) {
                if (!currentOrder.contains(noteId)) {
                    currentOrder.add(noteId)
                    settingsRepository.setPinnedOrder(currentOrder)
                }
            } else if (note != null && note.isPinned) {
                currentOrder.remove(noteId)
                settingsRepository.setPinnedOrder(currentOrder)
            }
            repository.togglePin(noteId)
        }
    }

    fun movePinnedNote(noteId: String, delta: Int) {
        viewModelScope.launch {
            val pinnedList = activeNotes.value.filter { it.isPinned }.map { it.id }.toMutableList()
            val index = pinnedList.indexOf(noteId)
            if (index != -1) {
                val newIndex = index + delta
                if (newIndex in 0 until pinnedList.size) {
                    val item = pinnedList.removeAt(index)
                    pinnedList.add(newIndex, item)
                    settingsRepository.setPinnedOrder(pinnedList)
                }
            }
        }
    }

    fun moveManualNote(noteId: String, delta: Int) {
        viewModelScope.launch {
            val unpinned = activeNotes.value.filter { !it.isPinned }.toMutableList()
            val index = unpinned.indexOfFirst { it.id == noteId }
            if (index != -1) {
                val newIndex = index + delta
                if (newIndex in 0 until unpinned.size) {
                    val moved = unpinned.removeAt(index)
                    unpinned.add(newIndex, moved)
                    repository.updateNotesOrder(unpinned)
                }
            }
        }
    }

    fun toggleArchive(noteId: String) {
        viewModelScope.launch {
            repository.toggleArchive(noteId)
            _userMessage.emit("Note archive status updated")
        }
    }

    fun moveToTrash(noteId: String) {
        viewModelScope.launch {
            repository.moveToTrash(noteId)
            ReminderScheduler.cancelReminder(getApplication(), noteId)
            _userMessage.emit("Note moved to Trash")
        }
    }

    fun restoreFromTrash(noteId: String) {
        viewModelScope.launch {
            repository.restoreFromTrash(noteId)
            _userMessage.emit("Note restored from Trash")
        }
    }

    fun deletePermanently(noteId: String) {
        viewModelScope.launch {
            val note = repository.getNoteByIdSync(noteId)
            if (note != null) {
                Converters.jsonToStringList(note.attachmentsJson).forEach { path ->
                    ImageUtils.deleteImageFile(path)
                }
                if (!note.audioPath.isNullOrBlank()) {
                    runCatching { java.io.File(note.audioPath).delete() }
                }
                repository.deletePermanently(noteId)
                ReminderScheduler.cancelReminder(getApplication(), noteId)
                _userMessage.emit("Note permanently deleted")
            }
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash()
            _userMessage.emit("Trash emptied")
        }
    }

    // Tags & Folders
    fun createNewTag(name: String, colorHex: String = "#4F46E5") {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.insertTag(TagEntity(name = name.trim(), colorHex = colorHex))
            _userMessage.emit("Tag '${name.trim()}' created")
        }
    }

    fun deleteTag(id: String) {
        viewModelScope.launch { repository.deleteTag(id) }
    }

    fun createFolder(name: String, colorHex: String = "#4F46E5") {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createFolder(name, colorHex)
            _userMessage.emit("Folder '${name.trim()}' created")
        }
    }

    fun renameFolder(folder: FolderEntity, newName: String) {
        viewModelScope.launch {
            repository.renameFolder(folder, newName)
            _userMessage.emit("Folder renamed")
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            if (selectedFolderFilter.value == folderId) selectedFolderFilter.value = null
            repository.deleteFolder(folderId)
            _userMessage.emit("Folder deleted (notes moved to Unfiled)")
        }
    }

    // Version History & Templates
    fun getVersionsForNote(noteId: String): Flow<List<NoteVersionEntity>> = repository.getVersionsForNote(noteId)

    fun restoreVersion(noteId: String, version: NoteVersionEntity, onRestored: (NoteEntity) -> Unit) {
        viewModelScope.launch {
            val restored = repository.restoreNoteVersion(noteId, version)
            if (restored != null) {
                _userMessage.emit("Restored previous note version")
                onRestored(restored)
            }
        }
    }

    fun createNoteFromTemplate(
        template: NoteTemplateEntity,
        folderId: String? = selectedFolderFilter.value.takeIf { it != "__unfiled__" },
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val newNote = NoteEntity(
                id = UUID.randomUUID().toString(),
                title = template.title,
                content = template.content,
                type = template.type,
                checklistJson = template.checklistJson,
                folderId = folderId,
                createdAt = now,
                updatedAt = now
            )
            repository.createNote(newNote)
            onCreated(newNote.id)
        }
    }

    fun saveNoteAsTemplate(
        name: String,
        title: String,
        content: String,
        type: String,
        checklistJson: String
    ) {
        viewModelScope.launch {
            repository.saveCustomTemplate(name, title, content, type, checklistJson)
            _userMessage.emit("Saved template '$name'")
        }
    }

    fun deleteCustomTemplate(id: String) {
        viewModelScope.launch {
            repository.deleteCustomTemplate(id)
            _userMessage.emit("Template deleted")
        }
    }

    fun createNoteFromSharedContent(
        title: String,
        bodyText: String,
        imageUris: List<Uri>,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val savedPaths = imageUris.mapNotNull { uri -> ImageUtils.saveAndCompressImage(context, uri) }
            val html = if (bodyText.isNotBlank()) {
                "<p>${android.text.TextUtils.htmlEncode(bodyText).replace("\n", "<br>")}</p>"
            } else ""
            val now = System.currentTimeMillis()
            val note = NoteEntity(
                id = UUID.randomUUID().toString(),
                title = title,
                content = html,
                type = "text",
                attachmentsJson = Converters.stringListToJson(savedPaths),
                createdAt = now,
                updatedAt = now
            )
            repository.createNote(note)
            _userMessage.emit("Saved shared item to My Notes")
            onCreated(note.id)
        }
    }

    // Voice recording
    fun startVoiceRecording() {
        val file = audioRecorder.startRecording()
        if (file != null) _isRecordingVoice.value = true
    }

    fun stopVoiceRecordingAndCreateNote() {
        val path = audioRecorder.stopRecording()
        _isRecordingVoice.value = false
        if (path != null) {
            viewModelScope.launch {
                val newNote = NoteEntity(
                    title = "Voice Note ${java.text.SimpleDateFormat("MMM dd, HH:mm", java.util.Locale.getDefault()).format(java.util.Date())}",
                    type = "voice",
                    audioPath = path
                )
                repository.saveNote(newNote)
                _userMessage.emit("Voice note saved")
            }
        }
    }

    fun cancelVoiceRecording() {
        audioRecorder.cancelRecording()
        _isRecordingVoice.value = false
    }

    // Reminders
    fun setReminder(
        context: Context,
        note: NoteEntity,
        timeMs: Long?,
        repeatRule: String = "none",
        customDays: String = ""
    ) {
        viewModelScope.launch {
            val updated = note.copy(
                reminderAt = timeMs,
                reminderRepeat = if (timeMs != null) repeatRule else "none",
                reminderCustomDays = if (timeMs != null) customDays else ""
            )
            repository.saveNote(updated)
            if (timeMs != null && timeMs > System.currentTimeMillis()) {
                ReminderScheduler.scheduleReminder(context, updated, timeMs)
                _userMessage.emit(if (repeatRule == "none") "Reminder set" else "Repeating ($repeatRule) reminder set")
            } else {
                ReminderScheduler.cancelReminder(context, note.id)
                _userMessage.emit("Reminder removed")
            }
        }
    }

    fun markReminderDone(context: Context, note: NoteEntity) {
        viewModelScope.launch {
            val nextTime = if (note.reminderRepeat != "none") {
                ReminderScheduler.computeNextOccurrence(
                    baseTimeMs = note.reminderAt ?: System.currentTimeMillis(),
                    repeatRule = note.reminderRepeat,
                    customDays = note.reminderCustomDays
                )
            } else null

            val updated = note.copy(reminderAt = nextTime)
            repository.saveNote(updated)
            if (nextTime != null) {
                ReminderScheduler.scheduleReminder(context, updated, nextTime)
                _userMessage.emit("Completed • Next occurrence scheduled")
            } else {
                ReminderScheduler.cancelReminder(context, note.id)
                _userMessage.emit("Reminder marked done")
            }
        }
    }

    fun snoozeReminder(context: Context, note: NoteEntity, newTimeMs: Long) {
        viewModelScope.launch {
            val updated = note.copy(reminderAt = newTimeMs)
            repository.saveNote(updated)
            ReminderScheduler.scheduleReminder(context, updated, newTimeMs)
            _userMessage.emit("Reminder snoozed")
        }
    }
}

private data class FilterPartA(
    val tag: String?,
    val color: String?,
    val type: String?,
    val folder: String?,
    val hasImage: Boolean
)

private data class FilterPartB(
    val hasReminder: Boolean,
    val dateRange: String,
    val sort: String,
    val pinnedOrder: List<String>
)
