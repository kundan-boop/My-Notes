package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteVersionDao {
    @Query("SELECT * FROM note_versions WHERE noteId = :noteId ORDER BY createdAt DESC")
    fun getVersionsForNote(noteId: String): Flow<List<NoteVersionEntity>>

    @Query("SELECT * FROM note_versions WHERE noteId = :noteId ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatestVersionSync(noteId: String): NoteVersionEntity?

    @Query("SELECT * FROM note_versions WHERE noteId = :noteId ORDER BY createdAt DESC")
    suspend fun getVersionsForNoteSync(noteId: String): List<NoteVersionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVersion(version: NoteVersionEntity)

    @Query("DELETE FROM note_versions WHERE noteId = :noteId AND id NOT IN (SELECT id FROM note_versions WHERE noteId = :noteId ORDER BY createdAt DESC LIMIT :keepCount)")
    suspend fun trimVersions(noteId: String, keepCount: Int = 20)

    @Query("DELETE FROM note_versions WHERE noteId = :noteId")
    suspend fun deleteVersionsForNote(noteId: String)

    @Query("SELECT * FROM note_versions ORDER BY createdAt DESC")
    suspend fun getAllVersionsSync(): List<NoteVersionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllVersions(versions: List<NoteVersionEntity>)

    @Query("DELETE FROM note_versions")
    suspend fun deleteAllVersions()
}
