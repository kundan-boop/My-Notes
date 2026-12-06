package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteTemplateDao {
    @Query("SELECT * FROM note_templates ORDER BY isBuiltIn DESC, createdAt DESC")
    fun getAllTemplates(): Flow<List<NoteTemplateEntity>>

    @Query("SELECT * FROM note_templates")
    suspend fun getAllTemplatesSync(): List<NoteTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: NoteTemplateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllTemplates(templates: List<NoteTemplateEntity>)

    @Query("DELETE FROM note_templates WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomTemplate(id: String)

    @Query("DELETE FROM note_templates WHERE isBuiltIn = 0")
    suspend fun deleteAllCustomTemplates()
}
