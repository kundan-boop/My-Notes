package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "note_versions",
    indices = [
        Index(value = ["noteId"]),
        Index(value = ["createdAt"])
    ]
)
data class NoteVersionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val noteId: String,
    val title: String = "",
    val content: String = "",
    val checklistJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis()
)
