package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.FolderDocument
import com.example.data.model.NoteDocument
import com.example.data.model.NoteRevision
import com.example.data.model.NotificationCategory
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

/**
 * Cloud synchronization and real-time collaboration repository backed by Firestore.
 * Uses the provisioned named database ID exclusively and enforces 1:1 parity with firestore.rules.
 */
class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val secureRandom = SecureRandom()

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Devam etmek için Google ile giriş yapmalısınız.")
    }

    private fun currentUserDisplayName(): String {
        val user = auth.currentUser
        val candidate = user?.displayName?.trim().orEmpty()
            .ifBlank { user?.email?.substringBefore("@")?.trim().orEmpty() }
            .ifBlank { "Kullanıcı" }
        return candidate.take(80)
    }

    suspend fun setOfflineMode(offline: Boolean): Result<Unit> = try {
        if (offline) {
            db.disableNetwork().await()
        } else {
            db.enableNetwork().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "network_mode")
        Result.failure(e)
    }

    suspend fun ensureUserProfile(encryptionSalt: String, e2eeEnabled: Boolean): Result<UserProfile?> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to currentUserDisplayName(),
                    "encryptionSalt" to encryptionSalt.take(128),
                    "e2eeEnabled" to e2eeEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(
                    UserProfile(
                        id = uid,
                        userId = uid,
                        displayName = currentUserDisplayName(),
                        encryptionSalt = encryptionSalt,
                        e2eeEnabled = e2eeEnabled
                    )
                )
            } else {
                Result.success(
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserEncryptionMetadata(encryptionSalt: String, e2eeEnabled: Boolean): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "encryptionSalt" to encryptionSalt.take(128),
                    "e2eeEnabled" to e2eeEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Notes (Real-Time Collaborative & Private) ---

    fun observeUserNotes(userId: String): Flow<List<NoteDocument>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Oturum değişti." }
        val path = "notes"
        emitAll(
            db.collection("notes")
                .whereArrayContains("collaboratorIds", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        NoteDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<NoteDocument> { it.pinned }
                            .thenByDescending { it.updatedAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createNote(
        title: String,
        content: String,
        encrypted: Boolean = false,
        folderId: String = "",
        tags: List<String> = emptyList(),
        risaleBook: String = "",
        risaleSection: String = "",
        risalePage: String = "",
        risaleQuote: String = ""
    ): Result<String> {
        var path = "notes"
        return try {
            val uid = requireUserId()
            val displayName = currentUserDisplayName()
            val docRef = db.collection("notes").document()
            path = docRef.path
            val sanitizedTags = tags.map { it.trim().take(48) }.filter { it.isNotEmpty() }.distinct().take(12)
            val payload = mapOf(
                "ownerId" to uid,
                "ownerName" to displayName,
                "title" to title.trim().take(200),
                "content" to content.take(200_000),
                "encrypted" to encrypted,
                "folderId" to folderId.take(128),
                "tags" to sanitizedTags,
                "collaboratorIds" to listOf(uid),
                "collaboratorNames" to listOf(displayName),
                "shareCode" to "",
                "risaleBook" to risaleBook.trim().take(80),
                "risaleSection" to risaleSection.trim().take(120),
                "risalePage" to risalePage.trim().take(32),
                "risaleQuote" to risaleQuote.take(10_000),
                "handwritingJson" to "",
                "ocrText" to "",
                "pdfUri" to "",
                "pdfAnnotationsJson" to "",
                "audioDurationSec" to 0L,
                "pinned" to false,
                "reminderAtMillis" to 0L,
                "lastEditedBy" to displayName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateNote(
        existing: NoteDocument,
        title: String? = null,
        content: String? = null,
        encrypted: Boolean? = null,
        folderId: String? = null,
        tags: List<String>? = null,
        risaleBook: String? = null,
        risaleSection: String? = null,
        risalePage: String? = null,
        risaleQuote: String? = null,
        handwritingJson: String? = null,
        ocrText: String? = null,
        pdfUri: String? = null,
        pdfAnnotationsJson: String? = null,
        audioDurationSec: Long? = null,
        pinned: Boolean? = null,
        reminderAtMillis: Long? = null,
        revisionSummary: String? = null
    ): Result<Unit> {
        var path = "notes/${existing.id}"
        return try {
            val uid = requireUserId()
            require(existing.id.isNotBlank()) { "Not kimliği boş olamaz." }
            val isOwner = existing.ownerId == uid
            val displayName = currentUserDisplayName()
            val updates = mutableMapOf<String, Any>(
                "lastEditedBy" to displayName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            title?.let { updates["title"] = it.trim().take(200) }
            content?.let { updates["content"] = it.take(200_000) }
            tags?.let { list ->
                updates["tags"] = list.map { it.trim().take(48) }.filter { it.isNotEmpty() }.distinct().take(12)
            }
            risaleBook?.let { updates["risaleBook"] = it.trim().take(80) }
            risaleSection?.let { updates["risaleSection"] = it.trim().take(120) }
            risalePage?.let { updates["risalePage"] = it.trim().take(32) }
            risaleQuote?.let { updates["risaleQuote"] = it.take(10_000) }
            handwritingJson?.let { updates["handwritingJson"] = it.take(350_000) }
            ocrText?.let { updates["ocrText"] = it.take(100_000) }
            pdfAnnotationsJson?.let { updates["pdfAnnotationsJson"] = it.take(200_000) }

            // Owner-only fields per Tier 1 vs Tier 2 security rules
            if (isOwner) {
                encrypted?.let { updates["encrypted"] = it }
                folderId?.let { updates["folderId"] = it.take(128) }
                pdfUri?.let { updates["pdfUri"] = it.take(500) }
                audioDurationSec?.let { updates["audioDurationSec"] = it.coerceIn(0L, 86_400L) }
                pinned?.let { updates["pinned"] = it }
                reminderAtMillis?.let { updates["reminderAtMillis"] = it.coerceAtLeast(0L) }
            }

            val docRef = db.collection("notes").document(existing.id)
            path = docRef.path
            docRef.update(updates).await()

            if (!revisionSummary.isNullOrBlank()) {
                val revRef = docRef.collection("revisions").document()
                val revPayload = mapOf(
                    "authorId" to uid,
                    "authorName" to displayName,
                    "summary" to revisionSummary.trim().take(240),
                    "memberUids" to existing.collaboratorIds.ifEmpty { listOf(uid) }.take(10),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                revRef.set(revPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String, shareCode: String): Result<Unit> {
        val path = "notes/$noteId"
        return try {
            requireUserId()
            require(noteId.isNotBlank()) { "Not kimliği boş olamaz." }
            if (shareCode.isNotBlank()) {
                try {
                    db.collection("share_invites").document(shareCode).delete().await()
                } catch (_: Exception) {
                    // Best-effort cleanup if invite already removed
                }
            }
            db.collection("notes").document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeRevisions(noteId: String, userId: String): Flow<List<NoteRevision>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Oturum değişti." }
        val path = "notes/$noteId/revisions"
        emitAll(
            db.collection("notes").document(noteId).collection("revisions")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        NoteRevision::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- Real-Time Collaboration Share Codes ---

    suspend fun enableCollaborationShareCode(note: NoteDocument): Result<String> {
        var path = "notes/${note.id}"
        return try {
            val uid = requireUserId()
            check(note.ownerId == uid) { "Yalnızca not sahibi paylaşım kodu oluşturabilir." }
            val code = note.shareCode.ifBlank { generateShareCode() }
            val noteRef = db.collection("notes").document(note.id)
            noteRef.update(
                mapOf(
                    "shareCode" to code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val inviteRef = db.collection("share_invites").document(code)
            path = inviteRef.path
            inviteRef.set(
                mapOf(
                    "noteId" to note.id,
                    "ownerId" to uid,
                    "noteTitle" to note.title.ifBlank { "Paylaşılan Not" }.take(200),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun joinNoteByShareCode(rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase()
        var path = "share_invites/$code"
        return try {
            val uid = requireUserId()
            val displayName = currentUserDisplayName()
            require(code.matches(Regex("^[A-Z0-9]{6,16}$"))) { "Geçersiz paylaşım kodu biçimi." }

            val inviteSnap = db.collection("share_invites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Bu paylaşım kodu bulunamadı veya süresi dolmuş."))
            }
            val active = inviteSnap.getBoolean("active") ?: false
            val noteId = inviteSnap.getString("noteId").orEmpty()
            if (!active || noteId.isBlank()) {
                return Result.failure(IllegalStateException("Bu paylaşım daveti artık aktif değil."))
            }

            path = "notes/$noteId"
            val noteRef = db.collection("notes").document(noteId)
            val noteSnap = try {
                noteRef.get().await()
            } catch (_: Exception) {
                null
            }

            if (noteSnap != null && noteSnap.exists()) {
                val existingIds = (noteSnap.get("collaboratorIds") as? List<*>)
                    ?.filterIsInstance<String>().orEmpty()
                if (uid in existingIds) {
                    return Result.success(noteId)
                }
            }

            // Tier 3 join rule permits adding request.auth.uid via FieldValue.arrayUnion
            noteRef.update(
                mapOf(
                    "collaboratorIds" to FieldValue.arrayUnion(uid),
                    "collaboratorNames" to FieldValue.arrayUnion(displayName),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(noteId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Hierarchical Folders ---

    fun observeFolders(userId: String): Flow<List<FolderDocument>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Oturum değişti." }
        val path = "users/$uid/folders"
        emitAll(
            db.collection("users").document(uid).collection("folders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FolderDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<FolderDocument> { it.sortOrder }.thenBy { it.name.lowercase() })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createFolder(
        name: String,
        parentFolderId: String = "",
        colorHex: String = "#125B50",
        iconKey: String = "folder",
        sortOrder: Long = 0L
    ): Result<String> {
        var path = "users/unknown/folders"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Klasör adı boş olamaz." }
            val docRef = db.collection("users").document(uid).collection("folders").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "name" to cleanName,
                    "parentFolderId" to parentFolderId.take(128),
                    "colorHex" to colorHex.take(9),
                    "iconKey" to iconKey.take(32),
                    "sortOrder" to sortOrder.coerceIn(0L, 10_000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFolder(folderId: String): Result<Unit> {
        var path = "users/unknown/folders/$folderId"
        return try {
            val uid = requireUserId()
            require(folderId.isNotBlank()) { "Klasör kimliği boş olamaz." }
            val docRef = db.collection("users").document(uid).collection("folders").document(folderId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- In-App Notifications & Reminders ---

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Oturum değişti." }
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AppNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createNotification(
        title: String,
        message: String,
        category: NotificationCategory,
        noteId: String = "",
        scheduledAtMillis: Long = System.currentTimeMillis()
    ): Result<String> {
        var path = "users/unknown/notifications"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notifications").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "title" to title.trim().ifBlank { "Hatırlatma" }.take(120),
                    "message" to message.trim().ifBlank { "Notunuzu kontrol edin." }.take(500),
                    "category" to category.name,
                    "noteId" to noteId.take(128),
                    "scheduledAtMillis" to scheduledAtMillis.coerceAtLeast(0L),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String, read: Boolean = true): Result<Unit> {
        var path = "users/unknown/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("notifications").document(notificationId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "read" to read,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        var path = "users/unknown/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("notifications").document(notificationId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun generateShareCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            append("NK")
            repeat(6) {
                append(alphabet[secureRandom.nextInt(alphabet.length)])
            }
        }
    }
}
