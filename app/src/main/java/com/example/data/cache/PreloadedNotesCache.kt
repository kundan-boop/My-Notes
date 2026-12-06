package com.example.data.cache

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import com.example.data.local.AppDatabase
import com.example.data.local.ChecklistItem
import com.example.data.local.Converters
import com.example.data.local.FolderEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NoteTemplateEntity
import com.example.data.local.TagEntity
import com.example.data.repository.SettingsRepository
import com.example.util.RichTextRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class PreloadedNotePreview(
    val noteId: String,
    val updatedAt: Long,
    val plainBody: String,
    val richBody: AnnotatedString,
    val checklistItems: List<ChecklistItem>,
    val tagNames: List<String>,
    val attachmentPaths: List<String>
)

/**
 * In-memory startup & runtime cache so notes, folders, tags, and parsed note text previews
 * are preloaded in the background on app launch and available synchronously on frame 1.
 */
object PreloadedNotesCache {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var isStarted: Boolean = false
        private set

    @Volatile
    var isLoaded: Boolean = false
        private set

    @Volatile
    var activeNotesSnapshot: List<NoteEntity> = emptyList()
        private set

    @Volatile
    var archivedNotesSnapshot: List<NoteEntity> = emptyList()
        private set

    @Volatile
    var trashedNotesSnapshot: List<NoteEntity> = emptyList()
        private set

    @Volatile
    var foldersSnapshot: List<FolderEntity> = emptyList()
        private set

    @Volatile
    var tagsSnapshot: List<TagEntity> = emptyList()
        private set

    @Volatile
    var templatesSnapshot: List<NoteTemplateEntity> = emptyList()
        private set

    private val noteById = ConcurrentHashMap<String, NoteEntity>()
    private val _previews = MutableStateFlow<Map<String, PreloadedNotePreview>>(emptyMap())
    val previews: StateFlow<Map<String, PreloadedNotePreview>> = _previews.asStateFlow()

    fun preloadAsync(context: Context) {
        if (isStarted) return
        synchronized(this) {
            if (isStarted) return
            isStarted = true
        }
        val appContext = context.applicationContext
        scope.launch {
            runCatching {
                SettingsRepository(appContext).warmUpIfNeeded()
            }
            runCatching {
                val db = AppDatabase.getDatabase(appContext)
                val active = db.noteDao().getActiveNotesSync()
                val archived = db.noteDao().getArchivedNotesSync()
                val trashed = db.noteDao().getTrashedNotesSync()
                val folders = db.folderDao().getAllFoldersSync()
                val tags = db.tagDao().getAllTagsSync()
                val templates = db.noteTemplateDao().getAllTemplatesSync()

                activeNotesSnapshot = active
                archivedNotesSnapshot = archived
                trashedNotesSnapshot = trashed
                foldersSnapshot = folders
                tagsSnapshot = tags
                templatesSnapshot = templates

                active.forEach { noteById[it.id] = it }
                archived.forEach { noteById[it.id] = it }
                trashed.forEach { noteById[it.id] = it }
                isLoaded = true

                precomputePreviews(active + archived)
            }
        }
    }

    fun getNote(noteId: String): NoteEntity? = noteById[noteId]

    fun putNote(note: NoteEntity) {
        noteById[note.id] = note
        if (!note.isProtected) {
            val current = _previews.value[note.id]
            if (current == null || current.updatedAt != note.updatedAt) {
                val updatedPreview = buildPreview(note)
                _previews.value = _previews.value + (note.id to updatedPreview)
            }
        }
    }

    fun removeNote(noteId: String) {
        noteById.remove(noteId)
        if (_previews.value.containsKey(noteId)) {
            _previews.value = _previews.value - noteId
        }
    }

    fun updateSnapshotsAndPrecompute(notes: List<NoteEntity>) {
        notes.forEach { noteById[it.id] = it }
        precomputePreviews(notes)
    }

    private fun precomputePreviews(notes: List<NoteEntity>) {
        val currentMap = _previews.value
        var changed = false
        val nextMap = LinkedHashMap<String, PreloadedNotePreview>(maxOf(currentMap.size, notes.size))
        nextMap.putAll(currentMap)

        for (note in notes) {
            val existing = currentMap[note.id]
            if (existing == null || existing.updatedAt != note.updatedAt) {
                nextMap[note.id] = buildPreview(note)
                changed = true
            }
        }
        if (changed) {
            _previews.value = nextMap
        }
    }

    fun buildPreview(note: NoteEntity): PreloadedNotePreview {
        val checklist = Converters.jsonToChecklist(note.checklistJson)
        val tags = Converters.jsonToStringList(note.tagsJson)
        val attachments = Converters.jsonToStringList(note.attachmentsJson)
        val plainBody = if (note.isProtected || note.content.isBlank()) {
            ""
        } else {
            RichTextRenderer.stripHtmlPreview(note.content)
        }
        val richBody = if (note.isProtected || note.content.isBlank()) {
            AnnotatedString("")
        } else {
            RichTextRenderer.parseRichText(note.content, Color.Unspecified)
        }
        return PreloadedNotePreview(
            noteId = note.id,
            updatedAt = note.updatedAt,
            plainBody = plainBody,
            richBody = richBody,
            checklistItems = checklist,
            tagNames = tags,
            attachmentPaths = attachments
        )
    }
}
