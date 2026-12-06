package com.example.data.repository

import com.example.data.backup.BackupSerializer
import com.example.data.local.ChecklistItem
import com.example.data.local.Converters
import com.example.data.local.FolderDao
import com.example.data.local.FolderEntity
import com.example.data.local.NoteDao
import com.example.data.local.NoteEntity
import com.example.data.local.NoteTemplateDao
import com.example.data.local.NoteTemplateEntity
import com.example.data.local.NoteVersionDao
import com.example.data.local.NoteVersionEntity
import com.example.data.local.TagDao
import com.example.data.local.TagEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import java.util.UUID
import java.util.concurrent.TimeUnit

data class FullBackupData(
    val notes: List<NoteEntity>,
    val tags: List<TagEntity>,
    val folders: List<FolderEntity>,
    val versions: List<NoteVersionEntity>,
    val templates: List<NoteTemplateEntity>
)

class NotesRepository(
    private val noteDao: NoteDao,
    private val tagDao: TagDao,
    private val settingsRepository: SettingsRepository? = null,
    private val onDataChanged: (() -> Unit)? = null,
    private val folderDao: FolderDao? = null,
    private val noteVersionDao: NoteVersionDao? = null,
    private val noteTemplateDao: NoteTemplateDao? = null
) {
    val activeNotes: Flow<List<NoteEntity>> = noteDao.getActiveNotes()
    val archivedNotes: Flow<List<NoteEntity>> = noteDao.getArchivedNotes()
    val trashedNotes: Flow<List<NoteEntity>> = noteDao.getTrashedNotes()
    val upcomingReminders: Flow<List<NoteEntity>> = noteDao.getUpcomingReminders()
    val allRemindersFlow: Flow<List<NoteEntity>> = noteDao.getAllRemindersFlow()
    val allTags: Flow<List<TagEntity>> = tagDao.getAllTags()
    val allFolders: Flow<List<FolderEntity>> = folderDao?.getAllFolders() ?: emptyFlow()
    val allTemplates: Flow<List<NoteTemplateEntity>> = noteTemplateDao?.getAllTemplates() ?: emptyFlow()

    private suspend fun notifyDataDirty() {
        SettingsRepository.isDirtyInMemory = true
        settingsRepository?.setDataDirty(true)
        onDataChanged?.invoke()
    }

    fun getNoteById(id: String): Flow<NoteEntity?> = noteDao.getNoteById(id)

    suspend fun getNoteByIdSync(id: String): NoteEntity? = noteDao.getNoteByIdSync(id)

    fun getVersionsForNote(noteId: String): Flow<List<NoteVersionEntity>> {
        return noteVersionDao?.getVersionsForNote(noteId) ?: emptyFlow()
    }

    suspend fun createNote(note: NoteEntity) {
        val now = System.currentTimeMillis()
        val newNote = note.copy(
            createdAt = if (note.createdAt == 0L) now else note.createdAt,
            updatedAt = now
        )
        noteDao.insertNote(newNote)
        recordVersionSnapshotIfNeeded(newNote, force = true)
        notifyDataDirty()
    }

    suspend fun updateNote(note: NoteEntity) {
        val updatedNote = note.copy(updatedAt = System.currentTimeMillis())
        noteDao.updateNote(updatedNote)
        recordVersionSnapshotIfNeeded(updatedNote, force = false)
        notifyDataDirty()
    }

    suspend fun saveNote(note: NoteEntity) {
        val updatedNote = note.copy(updatedAt = System.currentTimeMillis())
        noteDao.insertNote(updatedNote)
        recordVersionSnapshotIfNeeded(updatedNote, force = false)
        notifyDataDirty()
    }

    suspend fun recordVersionSnapshotIfNeeded(note: NoteEntity, force: Boolean = false) {
        val vDao = noteVersionDao ?: return
        if (note.isProtected || BackupSerializer.isSealedEncryptedNote(note)) return
        if (note.title.isBlank() && note.content.isBlank() && note.checklistJson == "[]") return

        val now = System.currentTimeMillis()
        val latest = vDao.getLatestVersionSync(note.id)
        val contentChanged = latest == null ||
            latest.title != note.title ||
            latest.content != note.content ||
            latest.checklistJson != note.checklistJson
        if (!contentChanged) return

        val minIntervalPassed = latest == null || (now - latest.createdAt) >= 60_000L
        if (force || minIntervalPassed) {
            vDao.insertVersion(
                NoteVersionEntity(
                    noteId = note.id,
                    title = note.title,
                    content = note.content,
                    checklistJson = note.checklistJson,
                    createdAt = now
                )
            )
            vDao.trimVersions(note.id, 20)
        }
    }

    suspend fun restoreNoteVersion(noteId: String, version: NoteVersionEntity): NoteEntity? {
        val existing = noteDao.getNoteByIdSync(noteId) ?: return null
        // Save current state as a snapshot before overwriting
        recordVersionSnapshotIfNeeded(existing, force = true)
        val restored = existing.copy(
            title = version.title,
            content = version.content,
            checklistJson = version.checklistJson,
            updatedAt = System.currentTimeMillis()
        )
        noteDao.insertNote(restored)
        notifyDataDirty()
        return restored
    }

    suspend fun duplicateNote(noteId: String): NoteEntity? {
        val src = noteDao.getNoteByIdSync(noteId) ?: return null
        val now = System.currentTimeMillis()
        val copyTitle = if (src.title.isBlank()) "Untitled (Copy)" else "${src.title} (Copy)"
        val duplicated = src.copy(
            id = UUID.randomUUID().toString(),
            title = copyTitle,
            isPinned = false,
            reminderAt = null,
            reminderRepeat = "none",
            reminderCustomDays = "",
            createdAt = now,
            updatedAt = now
        )
        noteDao.insertNote(duplicated)
        recordVersionSnapshotIfNeeded(duplicated, force = true)
        notifyDataDirty()
        return duplicated
    }

    suspend fun mergeNotes(noteIds: List<String>): NoteEntity? {
        val notes = noteIds.mapNotNull { noteDao.getNoteByIdSync(it) }
            .filter { !it.isProtected && !BackupSerializer.isSealedEncryptedNote(it) }
        if (notes.size < 2) return null

        val sorted = notes.sortedByDescending { it.updatedAt }
        val primary = sorted.first()
        val combinedTitle = sorted.mapNotNull { it.title.takeIf { t -> t.isNotBlank() } }
            .distinct()
            .joinToString(" + ")
            .ifBlank { "Merged Note" }

        val combinedHtml = sorted.mapNotNull { n ->
            if (n.content.isBlank()) null
            else if (n.title.isNotBlank()) "<h3>${n.title}</h3>${n.content}" else n.content
        }.joinToString("<br><hr><br>")

        val combinedChecklist = sorted.flatMap { Converters.jsonToChecklist(it.checklistJson) }
        val combinedTags = sorted.flatMap { Converters.jsonToStringList(it.tagsJson) }.distinct()
        val combinedAttachments = sorted.flatMap { Converters.jsonToStringList(it.attachmentsJson) }.distinct()

        val now = System.currentTimeMillis()
        val merged = NoteEntity(
            id = UUID.randomUUID().toString(),
            title = combinedTitle,
            content = combinedHtml,
            type = if (combinedChecklist.isNotEmpty() && combinedHtml.isBlank()) "checklist" else "text",
            checklistJson = Converters.checklistToJson(combinedChecklist),
            colorHex = primary.colorHex,
            tagsJson = Converters.stringListToJson(combinedTags),
            folderId = primary.folderId,
            attachmentsJson = Converters.stringListToJson(combinedAttachments),
            createdAt = now,
            updatedAt = now
        )
        noteDao.insertNote(merged)
        recordVersionSnapshotIfNeeded(merged, force = true)

        // Move originals to trash safely so user can recover if needed
        sorted.forEach { n ->
            noteDao.insertNote(n.copy(isTrashed = true, trashedAt = now, isPinned = false))
        }
        notifyDataDirty()
        return merged
    }

    suspend fun setNoteColor(id: String, colorHex: String) {
        val note = noteDao.getNoteByIdSync(id) ?: return
        saveNote(note.copy(colorHex = colorHex))
    }

    suspend fun setNoteFolder(id: String, folderId: String?) {
        val note = noteDao.getNoteByIdSync(id) ?: return
        saveNote(note.copy(folderId = folderId))
    }

    suspend fun setNoteProtected(id: String, isProtected: Boolean, password: String?) {
        val note = noteDao.getNoteByIdSync(id) ?: return
        saveNote(note.copy(isProtected = isProtected, protectedPassword = password))
    }

    suspend fun setNoteReminder(
        id: String,
        reminderAt: Long?,
        repeat: String = "none",
        customDays: String = ""
    ) {
        val note = noteDao.getNoteByIdSync(id) ?: return
        saveNote(note.copy(reminderAt = reminderAt, reminderRepeat = repeat, reminderCustomDays = customDays))
    }

    suspend fun togglePin(id: String) {
        val note = noteDao.getNoteByIdSync(id) ?: return
        saveNote(note.copy(isPinned = !note.isPinned))
    }

    suspend fun toggleArchive(id: String) {
        val note = noteDao.getNoteByIdSync(id) ?: return
        saveNote(note.copy(isArchived = !note.isArchived, isPinned = false))
    }

    suspend fun moveToTrash(id: String) {
        val note = noteDao.getNoteByIdSync(id) ?: return
        saveNote(note.copy(isTrashed = true, trashedAt = System.currentTimeMillis(), isPinned = false))
    }

    suspend fun restoreFromTrash(id: String) {
        val note = noteDao.getNoteByIdSync(id) ?: return
        saveNote(note.copy(isTrashed = false, trashedAt = null))
    }

    suspend fun deletePermanently(id: String) {
        val note = noteDao.getNoteByIdSync(id) ?: return
        noteDao.deleteNote(note)
        noteVersionDao?.deleteVersionsForNote(id)
        notifyDataDirty()
    }

    suspend fun emptyTrash() {
        noteDao.emptyTrash()
        notifyDataDirty()
    }

    suspend fun purgeOldTrashedNotes() {
        val thirtyDaysAgo = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(30)
        noteDao.purgeOldTrashedNotes(thirtyDaysAgo)
    }

    fun searchNotes(query: String): Flow<List<NoteEntity>> = noteDao.searchNotes(query)

    suspend fun createTag(name: String, colorHex: String = "#4F46E5"): TagEntity {
        val tag = TagEntity(id = UUID.randomUUID().toString(), name = name.trim(), colorHex = colorHex)
        tagDao.insertTag(tag)
        notifyDataDirty()
        return tag
    }

    suspend fun insertTag(tag: TagEntity) {
        tagDao.insertTag(tag)
        notifyDataDirty()
    }

    suspend fun deleteTag(id: String) {
        tagDao.deleteTagById(id)
        notifyDataDirty()
    }

    // Folders CRUD
    suspend fun createFolder(name: String, colorHex: String = "#4F46E5"): FolderEntity? {
        val fDao = folderDao ?: return null
        val clean = name.trim()
        if (clean.isBlank()) return null
        val folder = FolderEntity(name = clean, colorHex = colorHex)
        fDao.insertFolder(folder)
        notifyDataDirty()
        return folder
    }

    suspend fun renameFolder(folder: FolderEntity, newName: String) {
        val fDao = folderDao ?: return
        val clean = newName.trim()
        if (clean.isBlank()) return
        fDao.updateFolder(folder.copy(name = clean))
        notifyDataDirty()
    }

    suspend fun deleteFolder(folderId: String) {
        val fDao = folderDao ?: return
        noteDao.clearFolderFromNotes(folderId)
        fDao.deleteFolderById(folderId)
        notifyDataDirty()
    }

    // Templates CRUD
    suspend fun seedBuiltInTemplatesIfEmpty() {
        val tDao = noteTemplateDao ?: return
        val existing = tDao.getAllTemplatesSync()
        if (existing.any { it.isBuiltIn }) return
        val now = System.currentTimeMillis()
        val builtIns = listOf(
            NoteTemplateEntity(
                id = "tpl_meeting",
                name = "Meeting Notes",
                description = "Agenda, attendees, notes & action items",
                title = "Meeting: ",
                content = "<h3>Attendees</h3><p>• </p><h3>Agenda</h3><p>• </p><h3>Discussion Notes</h3><p></p>",
                type = "text",
                checklistJson = Converters.checklistToJson(
                    listOf(
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Follow up on key action items"),
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Share meeting summary")
                    )
                ),
                isBuiltIn = true,
                createdAt = now
            ),
            NoteTemplateEntity(
                id = "tpl_daily_todo",
                name = "Daily To-Do",
                description = "Top priorities, tasks, and evening wrap-up",
                title = "Today's Focus",
                content = "<h3>Top Priority</h3><p></p>",
                type = "checklist",
                checklistJson = Converters.checklistToJson(
                    listOf(
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Most important task #1"),
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Review messages & calendar"),
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Evening wrap-up")
                    )
                ),
                isBuiltIn = true,
                createdAt = now - 1000
            ),
            NoteTemplateEntity(
                id = "tpl_shopping",
                name = "Shopping List",
                description = "Groceries & household items checklist",
                title = "Shopping List",
                content = "",
                type = "checklist",
                checklistJson = Converters.checklistToJson(
                    listOf(
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Fresh produce"),
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Milk & dairy"),
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Bread & pantry staples")
                    )
                ),
                isBuiltIn = true,
                createdAt = now - 2000
            ),
            NoteTemplateEntity(
                id = "tpl_journal",
                name = "Daily Journal",
                description = "Gratitude, highlights & reflection",
                title = "Daily Reflection",
                content = "<h3>Grateful For</h3><p>1. </p><h3>Today's Highlight</h3><p></p><h3>Thoughts & Takeaways</h3><p></p>",
                type = "text",
                checklistJson = "[]",
                isBuiltIn = true,
                createdAt = now - 3000
            ),
            NoteTemplateEntity(
                id = "tpl_project",
                name = "Project Plan",
                description = "Goals, milestones & deliverables",
                title = "Project: ",
                content = "<h3>Objective</h3><p></p><h3>Key Milestones</h3><p></p><h3>Notes & Links</h3><p></p>",
                type = "text",
                checklistJson = Converters.checklistToJson(
                    listOf(
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Define scope and requirements"),
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Assign timeline and deliverables"),
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Final review")
                    )
                ),
                isBuiltIn = true,
                createdAt = now - 4000
            ),
            NoteTemplateEntity(
                id = "tpl_travel",
                name = "Travel Checklist",
                description = "Documents, packing & pre-trip prep",
                title = "Trip Packing & Prep",
                content = "<h3>Flight & Stay Details</h3><p></p>",
                type = "checklist",
                checklistJson = Converters.checklistToJson(
                    listOf(
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Passport / ID & tickets"),
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Chargers & power bank"),
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Toiletries & medications"),
                        ChecklistItem(id = UUID.randomUUID().toString(), text = "Outfits & shoes")
                    )
                ),
                isBuiltIn = true,
                createdAt = now - 5000
            )
        )
        tDao.insertAllTemplates(builtIns)
    }

    suspend fun saveCustomTemplate(
        name: String,
        title: String,
        content: String,
        type: String,
        checklistJson: String
    ): NoteTemplateEntity? {
        val tDao = noteTemplateDao ?: return null
        val tpl = NoteTemplateEntity(
            name = name.trim().ifBlank { "Custom Template" },
            description = "Saved from note",
            title = title,
            content = content,
            type = type,
            checklistJson = checklistJson,
            isBuiltIn = false
        )
        tDao.insertTemplate(tpl)
        notifyDataDirty()
        return tpl
    }

    suspend fun deleteCustomTemplate(id: String) {
        noteTemplateDao?.deleteCustomTemplate(id)
        notifyDataDirty()
    }

    // Manual sort order updates
    suspend fun updateNotesOrder(orderedNotes: List<NoteEntity>) {
        val updated = orderedNotes.mapIndexed { idx, note ->
            note.copy(sortOrder = idx)
        }
        noteDao.insertAllNotes(updated)
        notifyDataDirty()
    }

    // Backup & Restore helpers
    suspend fun getAllDataForBackup(): Pair<List<NoteEntity>, List<TagEntity>> {
        val notes = noteDao.getAllNotesForBackup()
        val tags = tagDao.getAllTagsSync()
        return Pair(notes, tags)
    }

    suspend fun getAllDataFullForBackup(): FullBackupData {
        return FullBackupData(
            notes = noteDao.getAllNotesForBackup(),
            tags = tagDao.getAllTagsSync(),
            folders = folderDao?.getAllFoldersSync().orEmpty(),
            versions = noteVersionDao?.getAllVersionsSync().orEmpty(),
            templates = noteTemplateDao?.getAllTemplatesSync()?.filter { !it.isBuiltIn }.orEmpty()
        )
    }

    suspend fun restoreDataFromBackup(notes: List<NoteEntity>, tags: List<TagEntity>) {
        mergeDataFromBackup(notes, tags)
    }

    suspend fun mergeDataFromBackup(
        incomingNotes: List<NoteEntity>,
        incomingTags: List<TagEntity>,
        incomingFolders: List<FolderEntity> = emptyList(),
        incomingVersions: List<NoteVersionEntity> = emptyList(),
        incomingCustomTemplates: List<NoteTemplateEntity> = emptyList()
    ) {
        val existingNotesById = noteDao.getAllNotesForBackup().associateBy { it.id }
        val mergedNotes = incomingNotes.map { incoming ->
            val current = existingNotesById[incoming.id]
            if (current != null && current.updatedAt > incoming.updatedAt) current else incoming
        }
        val existingTagsByName = tagDao.getAllTagsSync().associateBy { it.name.lowercase() }
        val tagsToInsert = incomingTags.filter { !existingTagsByName.containsKey(it.name.lowercase()) }

        noteDao.insertAllNotes(mergedNotes)
        if (tagsToInsert.isNotEmpty()) tagDao.insertAllTags(tagsToInsert)

        if (incomingFolders.isNotEmpty() && folderDao != null) {
            val existingByName = folderDao.getAllFoldersSync().associateBy { it.name.lowercase() }
            val toInsert = incomingFolders.filter { !existingByName.containsKey(it.name.lowercase()) }
            if (toInsert.isNotEmpty()) folderDao.insertAllFolders(toInsert)
        }
        if (incomingVersions.isNotEmpty() && noteVersionDao != null) {
            noteVersionDao.insertAllVersions(incomingVersions)
        }
        if (incomingCustomTemplates.isNotEmpty() && noteTemplateDao != null) {
            noteTemplateDao.insertAllTemplates(incomingCustomTemplates.map { it.copy(isBuiltIn = false) })
        }
        notifyDataDirty()
    }

    suspend fun replaceDataFromBackup(
        notes: List<NoteEntity>,
        tags: List<TagEntity>,
        folders: List<FolderEntity> = emptyList(),
        versions: List<NoteVersionEntity> = emptyList(),
        customTemplates: List<NoteTemplateEntity> = emptyList()
    ) {
        noteDao.deleteAllNotes()
        tagDao.deleteAllTags()
        folderDao?.deleteAllFolders()
        noteVersionDao?.deleteAllVersions()
        noteTemplateDao?.deleteAllCustomTemplates()

        noteDao.insertAllNotes(notes)
        tagDao.insertAllTags(tags)
        if (folders.isNotEmpty()) folderDao?.insertAllFolders(folders)
        if (versions.isNotEmpty()) noteVersionDao?.insertAllVersions(versions)
        if (customTemplates.isNotEmpty()) {
            noteTemplateDao?.insertAllTemplates(customTemplates.map { it.copy(isBuiltIn = false) })
        }
        notifyDataDirty()
    }
}
