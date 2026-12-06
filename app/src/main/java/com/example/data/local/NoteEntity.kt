package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "notes",
    indices = [
        Index(value = ["updatedAt"]),
        Index(value = ["isTrashed"]),
        Index(value = ["isArchived"]),
        Index(value = ["isPinned"]),
        Index(value = ["reminderAt"]),
        Index(value = ["trashedAt"]),
        Index(value = ["type"]),
        Index(value = ["colorHex"]),
        Index(value = ["folderId"])
    ]
)
data class NoteEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val content: String = "",
    val type: String = "text", // "text", "checklist", "voice"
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
    val reminderRepeat: String = "none", // "none", "daily", "weekly", "monthly", "custom"
    val reminderCustomDays: String = "", // comma-separated Calendar.DAY_OF_WEEK values (e.g. "2,4,6")
    val attachmentsJson: String = "[]",
    val audioPath: String? = null,
    val audioDurationMs: Long = 0L,
    val isProtected: Boolean = false,
    val protectedPassword: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
