package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "note_templates")
data class NoteTemplateEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val title: String = "",
    val content: String = "",
    val type: String = "text",
    val checklistJson: String = "[]",
    val isBuiltIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
