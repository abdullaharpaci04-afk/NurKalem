package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM cached_notes ORDER BY pinned DESC, updatedAtMillis DESC")
    fun observeCachedNotes(): Flow<List<LocalNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotes(notes: List<LocalNoteEntity>)

    @Query("DELETE FROM cached_notes WHERE id = :noteId")
    suspend fun deleteCachedNote(noteId: String)

    @Query("DELETE FROM cached_notes")
    suspend fun clearNotes()

    @Query("SELECT * FROM cached_folders ORDER BY sortOrder ASC, name ASC")
    fun observeCachedFolders(): Flow<List<LocalFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolders(folders: List<LocalFolderEntity>)

    @Query("DELETE FROM cached_folders")
    suspend fun clearFolders()

    @Query("SELECT * FROM audio_attachments WHERE noteId = :noteId LIMIT 1")
    fun observeAudioForNote(noteId: String): Flow<LocalAudioAttachment?>

    @Query("SELECT * FROM audio_attachments WHERE noteId = :noteId LIMIT 1")
    suspend fun getAudioForNote(noteId: String): LocalAudioAttachment?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAudio(attachment: LocalAudioAttachment)

    @Query("DELETE FROM audio_attachments WHERE noteId = :noteId")
    suspend fun deleteAudio(noteId: String)
}
