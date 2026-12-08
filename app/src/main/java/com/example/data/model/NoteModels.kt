package com.example.data.model

import androidx.annotation.Keep
import com.example.ui.theme.AppThemeMode
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val encryptionSalt: String = "",
    val e2eeEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FolderDocument(
    @DocumentId val id: String = "",
    val name: String = "",
    val parentFolderId: String = "",
    val colorHex: String = "#125B50",
    val iconKey: String = "folder",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NoteDocument(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val title: String = "",
    val content: String = "",
    val encrypted: Boolean = false,
    val folderId: String = "",
    val tags: List<String> = emptyList(),
    val collaboratorIds: List<String> = emptyList(),
    val collaboratorNames: List<String> = emptyList(),
    val shareCode: String = "",
    val risaleBook: String = "",
    val risaleSection: String = "",
    val risalePage: String = "",
    val risaleQuote: String = "",
    val handwritingJson: String = "",
    val ocrText: String = "",
    val pdfUri: String = "",
    val pdfAnnotationsJson: String = "",
    val audioDurationSec: Long = 0L,
    val pinned: Boolean = false,
    val reminderAtMillis: Long = 0L,
    val lastEditedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NoteRevision(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val summary: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShareInvite(
    @DocumentId val shareCode: String = "",
    val noteId: String = "",
    val ownerId: String = "",
    val noteTitle: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class NotificationCategory(val labelTr: String) {
    REMINDER("Hatırlatıcı"),
    COLLABORATION("Ortak Çalışma"),
    SYNC("Senkronizasyon"),
    RISALE("Risale Okuma");

    companion object {
        fun fromRaw(raw: String): NotificationCategory =
            entries.firstOrNull { it.name == raw } ?: REMINDER
    }
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = NotificationCategory.REMINDER.name,
    val noteId: String = "",
    val scheduledAtMillis: Long = 0L,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * UI-ready decrypted representation of a NoteDocument.
 */
data class DisplayNote(
    val doc: NoteDocument,
    val decryptedContent: String,
    val vaultLocked: Boolean = false,
    val decryptError: String? = null
)

enum class ReadingPaperTheme(val labelTr: String) {
    CREAM("Krem Kağıt"),
    SEPIA("Klasik Sepya"),
    NIGHT("Gece Okuma")
}

data class AppPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val offlineMode: Boolean = false,
    val defaultE2ee: Boolean = false,
    val vaultSalt: String = "",
    // Huawei MatePad 12X & M-Pencil 3rd Gen settings
    val stylusPressureSensitivity: Float = 1.15f,
    val stylusPalmRejection: Boolean = true,
    val stylusTiltShading: Boolean = true,
    val stylusSmoothing: Float = 0.65f,
    // Risale-i Nur reading experience settings
    val readingFontSizeSp: Float = 19f,
    val readingLineHeightMultiplier: Float = 1.65f,
    val readingSerifFont: Boolean = true,
    val readingPaperTheme: ReadingPaperTheme = ReadingPaperTheme.SEPIA
)
