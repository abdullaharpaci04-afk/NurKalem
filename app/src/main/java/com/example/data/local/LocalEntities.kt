package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_notes")
data class LocalNoteEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val ownerName: String,
    val title: String,
    val content: String,
    val encrypted: Boolean,
    val folderId: String,
    val tagsCsv: String,
    val collaboratorIdsCsv: String,
    val collaboratorNamesCsv: String,
    val shareCode: String,
    val risaleBook: String,
    val risaleSection: String,
    val risalePage: String,
    val risaleQuote: String,
    val handwritingJson: String,
    val ocrText: String,
    val pdfUri: String,
    val pdfAnnotationsJson: String,
    val audioDurationSec: Long,
    val pinned: Boolean,
    val reminderAtMillis: Long,
    val lastEditedBy: String,
    val updatedAtMillis: Long
)

@Entity(tableName = "cached_folders")
data class LocalFolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val parentFolderId: String,
    val colorHex: String,
    val iconKey: String,
    val sortOrder: Long
)

@Entity(tableName = "audio_attachments")
data class LocalAudioAttachment(
    @PrimaryKey val noteId: String,
    val filePath: String,
    val durationSec: Long,
    val recordedAtMillis: Long
)
