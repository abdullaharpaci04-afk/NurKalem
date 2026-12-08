package com.example.ui.workspace

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalAudioAttachment
import com.example.data.local.LocalFolderEntity
import com.example.data.local.LocalNoteEntity
import com.example.data.local.NoteDao
import com.example.data.local.PreferencesRepository
import com.example.data.model.AppNotification
import com.example.data.model.AppPreferences
import com.example.data.model.DisplayNote
import com.example.data.model.FolderDocument
import com.example.data.model.NoteDocument
import com.example.data.model.NoteRevision
import com.example.data.model.NotificationCategory
import com.example.data.model.ReadingPaperTheme
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.OcrAiService
import com.example.integration.risale.IncomingBridgeEvent
import com.example.security.E2eeCryptoManager
import com.example.ui.theme.AppThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class NoteFilterMode {
    ALL, SHARED, ENCRYPTED, RISALE, FOLDER, TAG
}

@OptIn(ExperimentalCoroutinesApi::class)
class WorkspaceViewModel(
    private val currentUserId: String,
    private val cloudRepo: CloudSyncRepository,
    private val noteDao: NoteDao,
    private val prefsRepo: PreferencesRepository,
    val cryptoManager: E2eeCryptoManager,
    private val ocrService: OcrAiService
) : ViewModel() {

    private val _vaultGeneration = MutableStateFlow(0)
    val vaultUnlocked: StateFlow<Boolean> = _vaultGeneration
        .map { cryptoManager.hasActivePassphrase() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), cryptoManager.hasActivePassphrase())

    val preferences: StateFlow<AppPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppPreferences())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _filterMode = MutableStateFlow(NoteFilterMode.ALL)
    val filterMode: StateFlow<NoteFilterMode> = _filterMode.asStateFlow()

    private val _selectedFolderId = MutableStateFlow("")
    val selectedFolderId: StateFlow<String> = _selectedFolderId.asStateFlow()

    private val _selectedTag = MutableStateFlow("")
    val selectedTag: StateFlow<String> = _selectedTag.asStateFlow()

    private val _selectedRisaleBook = MutableStateFlow("")
    val selectedRisaleBook: StateFlow<String> = _selectedRisaleBook.asStateFlow()

    private val _activeNoteId = MutableStateFlow<String?>(null)
    val activeNoteId: StateFlow<String?> = _activeNoteId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _ocrRunning = MutableStateFlow(false)
    val ocrRunning: StateFlow<Boolean> = _ocrRunning.asStateFlow()

    private val _pendingImport = MutableStateFlow<IncomingBridgeEvent.ImportPassage?>(null)
    val pendingImport: StateFlow<IncomingBridgeEvent.ImportPassage?> = _pendingImport.asStateFlow()

    // Real-time Firestore notes with Room offline mirror & two-tier CancellationException handling
    val notesState: StateFlow<UiState<List<DisplayNote>>> = combine(
        cloudRepo.observeUserNotes(currentUserId)
            .onEach { mirrorNotesToRoom(it) },
        _vaultGeneration
    ) { docs, _ ->
        docs.map { doc -> decryptNoteForDisplay(doc) }
    }
        .flowOn(Dispatchers.Default)
        .map<List<DisplayNote>, UiState<List<DisplayNote>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing notes", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Notlar senkronize edilemedi."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val foldersState: StateFlow<UiState<List<FolderDocument>>> = cloudRepo.observeFolders(currentUserId)
        .onEach { mirrorFoldersToRoom(it) }
        .map<List<FolderDocument>, UiState<List<FolderDocument>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing folders", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Klasörler yüklenemedi."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<AppNotification>>> = cloudRepo.observeNotifications(currentUserId)
        .map<List<AppNotification>, UiState<List<AppNotification>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing notifications", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Bildirimler yüklenemedi."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activeNoteRevisions: StateFlow<List<NoteRevision>> = _activeNoteId
        .flatMapLatest { noteId ->
            if (noteId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                cloudRepo.observeRevisions(noteId, currentUserId).catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing revisions", firestoreError ?: error)
                    emit(emptyList())
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeNoteAudio: StateFlow<LocalAudioAttachment?> = _activeNoteId
        .flatMapLatest { noteId ->
            if (noteId.isNullOrBlank()) flowOf(null) else noteDao.observeAudioForNote(noteId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val filteredNotes: StateFlow<List<DisplayNote>> = combine(
        notesState,
        _searchQuery,
        _filterMode,
        _selectedFolderId,
        _selectedTag,
        _selectedRisaleBook
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val state = values[0] as UiState<List<DisplayNote>>
        val query = (values[1] as String).trim().lowercase()
        val mode = values[2] as NoteFilterMode
        val folderId = values[3] as String
        val tag = values[4] as String
        val risaleBook = values[5] as String

        val all = (state as? UiState.Success)?.data.orEmpty()
        all.filter { item ->
            val matchesFilter = when (mode) {
                NoteFilterMode.ALL -> true
                NoteFilterMode.SHARED -> item.doc.collaboratorIds.size > 1 || item.doc.shareCode.isNotBlank()
                NoteFilterMode.ENCRYPTED -> item.doc.encrypted
                NoteFilterMode.RISALE -> if (risaleBook.isBlank()) item.doc.risaleBook.isNotBlank()
                else item.doc.risaleBook.equals(risaleBook, ignoreCase = true)
                NoteFilterMode.FOLDER -> item.doc.folderId == folderId
                NoteFilterMode.TAG -> item.doc.tags.any { it.equals(tag, ignoreCase = true) }
            }
            val matchesQuery = if (query.isEmpty()) true else {
                item.doc.title.lowercase().contains(query) ||
                    item.decryptedContent.lowercase().contains(query) ||
                    item.doc.ocrText.lowercase().contains(query) ||
                    item.doc.risaleBook.lowercase().contains(query) ||
                    item.doc.risaleSection.lowercase().contains(query) ||
                    item.doc.risaleQuote.lowercase().contains(query) ||
                    item.doc.tags.any { it.lowercase().contains(query) }
            }
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = preferences.value
            val localSalt = prefs.vaultSalt.ifBlank { cryptoManager.generateSaltBase64() }
            if (prefs.vaultSalt.isBlank()) {
                prefsRepo.setVaultSalt(localSalt)
            }
            val profileResult = cloudRepo.ensureUserProfile(localSalt, prefs.defaultE2ee)
            profileResult.getOrNull()?.let { profile ->
                if (profile.encryptionSalt.isNotBlank() && profile.encryptionSalt != prefs.vaultSalt) {
                    prefsRepo.setVaultSalt(profile.encryptionSalt)
                }
            }
            if (prefs.offlineMode) {
                cloudRepo.setOfflineMode(true)
            }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showBanner(message: String) {
        _statusBanner.value = message
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(
        mode: NoteFilterMode,
        folderId: String = "",
        tag: String = "",
        risaleBook: String = ""
    ) {
        _filterMode.value = mode
        _selectedFolderId.value = folderId
        _selectedTag.value = tag
        _selectedRisaleBook.value = risaleBook
    }

    fun openNote(noteId: String?) {
        _activeNoteId.value = noteId
    }

    fun handleIncomingBridgeEvent(event: IncomingBridgeEvent) {
        when (event) {
            is IncomingBridgeEvent.ImportPassage -> {
                _pendingImport.value = event
            }
            is IncomingBridgeEvent.OpenNote -> {
                _activeNoteId.value = event.noteId
            }
            is IncomingBridgeEvent.OpenRisaleFilter -> {
                selectFilter(NoteFilterMode.RISALE, risaleBook = event.risaleBook)
                _statusBanner.value = "${event.risaleBook} risalesine ait notlar filtrelendi."
            }
        }
    }

    fun dismissPendingImport() {
        _pendingImport.value = null
    }

    fun confirmRisaleImport(
        title: String,
        excerpt: String,
        commentary: String,
        risaleBook: String,
        risaleSection: String,
        risalePage: String,
        tags: List<String>,
        folderId: String
    ) {
        viewModelScope.launch {
            val encrypted = preferences.value.defaultE2ee
            val storedContent = if (encrypted && commentary.isNotEmpty()) {
                withContext(Dispatchers.Default) { cryptoManager.encrypt(commentary) }
            } else {
                commentary
            }
            val result = cloudRepo.createNote(
                title = title.ifBlank { "Risale-i Nur Mütalaası" },
                content = storedContent,
                encrypted = encrypted,
                folderId = folderId,
                tags = tags,
                risaleBook = risaleBook,
                risaleSection = risaleSection,
                risalePage = risalePage,
                risaleQuote = excerpt
            )
            result.onSuccess { newId ->
                _pendingImport.value = null
                _activeNoteId.value = newId
                _statusBanner.value = "Risale alıntısı başarıyla nota aktarıldı."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Alıntı aktarılamadı."
            }
        }
    }

    fun createNewNote(
        title: String = "Yeni Not",
        folderId: String = _selectedFolderId.value,
        risaleBook: String = _selectedRisaleBook.value,
        risaleSection: String = "",
        tags: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            val useE2ee = preferences.value.defaultE2ee
            val result = cloudRepo.createNote(
                title = title,
                content = "",
                encrypted = useE2ee,
                folderId = folderId,
                tags = tags,
                risaleBook = risaleBook,
                risaleSection = risaleSection
            )
            result.onSuccess { newId ->
                _activeNoteId.value = newId
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Not oluşturulamadı."
            }
        }
    }

    fun saveNoteEdits(
        existing: NoteDocument,
        title: String,
        plaintextContent: String,
        encrypted: Boolean,
        folderId: String,
        tags: List<String>,
        risaleBook: String,
        risaleSection: String,
        risalePage: String,
        risaleQuote: String,
        handwritingJson: String,
        ocrText: String,
        pdfUri: String,
        pdfAnnotationsJson: String,
        audioDurationSec: Long,
        pinned: Boolean,
        revisionSummary: String? = null
    ) {
        viewModelScope.launch {
            val encodedContent = if (encrypted && plaintextContent.isNotEmpty()) {
                withContext(Dispatchers.Default) { cryptoManager.encrypt(plaintextContent) }
            } else {
                plaintextContent
            }
            val result = cloudRepo.updateNote(
                existing = existing,
                title = title,
                content = encodedContent,
                encrypted = encrypted,
                folderId = folderId,
                tags = tags,
                risaleBook = risaleBook,
                risaleSection = risaleSection,
                risalePage = risalePage,
                risaleQuote = risaleQuote,
                handwritingJson = handwritingJson,
                ocrText = ocrText,
                pdfUri = pdfUri,
                pdfAnnotationsJson = pdfAnnotationsJson,
                audioDurationSec = audioDurationSec,
                pinned = pinned,
                revisionSummary = revisionSummary
            )
            result.onSuccess {
                _statusBanner.value = if (preferences.value.offlineMode) {
                    "Çevrimdışı kaydedildi (bağlantıda senkronize edilecek)."
                } else {
                    "Not kaydedildi ve buluta senkronize edildi."
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Not kaydedilemedi."
            }
        }
    }

    fun deleteNote(note: NoteDocument) {
        viewModelScope.launch {
            val result = cloudRepo.deleteNote(note.id, note.shareCode)
            result.onSuccess {
                noteDao.deleteCachedNote(note.id)
                noteDao.deleteAudio(note.id)
                if (_activeNoteId.value == note.id) _activeNoteId.value = null
                _statusBanner.value = "Not silindi."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Not silinemedi."
            }
        }
    }

    fun enableCollaboration(note: NoteDocument, onCodeReady: (String) -> Unit) {
        viewModelScope.launch {
            val result = cloudRepo.enableCollaborationShareCode(note)
            result.onSuccess { code ->
                onCodeReady(code)
                cloudRepo.createNotification(
                    title = "Ortak Çalışma Aktif",
                    message = "“${note.title.ifBlank { "Not" }}” için paylaşım kodu: $code",
                    category = NotificationCategory.COLLABORATION,
                    noteId = note.id
                )
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Paylaşım kodu oluşturulamadı."
            }
        }
    }

    fun joinSharedNote(code: String) {
        viewModelScope.launch {
            val result = cloudRepo.joinNoteByShareCode(code)
            result.onSuccess { noteId ->
                _activeNoteId.value = noteId
                _statusBanner.value = "Ortak belgeye başarıyla katıldınız!"
                cloudRepo.createNotification(
                    title = "Ortak Belgeye Katıldınız",
                    message = "$code kodlu belge çalışma alanınıza eklendi.",
                    category = NotificationCategory.COLLABORATION,
                    noteId = noteId
                )
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Paylaşım koduna katılınamadı."
            }
        }
    }

    fun runOcrOnBitmap(bitmap: Bitmap, sourceHint: String, onExtracted: (String) -> Unit) {
        viewModelScope.launch {
            _ocrRunning.value = true
            val result = ocrService.extractTextFromBitmap(bitmap, sourceHint)
            _ocrRunning.value = false
            result.onSuccess { text ->
                onExtracted(text)
                _statusBanner.value = "OCR tamamlandı (${text.length} karakter metne dönüştürüldü)."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "OCR işlemi başarısız oldu."
            }
        }
    }

    fun saveAudioAttachment(note: NoteDocument, filePath: String, durationSec: Long) {
        viewModelScope.launch {
            noteDao.upsertAudio(
                LocalAudioAttachment(
                    noteId = note.id,
                    filePath = filePath,
                    durationSec = durationSec,
                    recordedAtMillis = System.currentTimeMillis()
                )
            )
            cloudRepo.updateNote(
                existing = note,
                audioDurationSec = durationSec,
                revisionSummary = "Sesli not eklendi (${durationSec} sn)"
            )
            _statusBanner.value = "Sesli not kaydedildi (${durationSec} sn)."
        }
    }

    // --- Folders ---

    fun createFolder(name: String, parentFolderId: String, colorHex: String) {
        viewModelScope.launch {
            val currentCount = (foldersState.value as? UiState.Success)?.data?.size?.toLong() ?: 0L
            val result = cloudRepo.createFolder(
                name = name,
                parentFolderId = parentFolderId,
                colorHex = colorHex,
                iconKey = "folder",
                sortOrder = currentCount
            )
            result.onSuccess {
                _statusBanner.value = "“$name” klasörü oluşturuldu."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Klasör oluşturulamadı."
            }
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            cloudRepo.deleteFolder(folderId).onSuccess {
                if (_selectedFolderId.value == folderId) {
                    selectFilter(NoteFilterMode.ALL)
                }
                _statusBanner.value = "Klasör silindi."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Klasör silinemedi."
            }
        }
    }

    // --- Notifications & Reminders ---

    fun addNotificationReminder(
        title: String,
        message: String,
        category: NotificationCategory,
        noteId: String,
        scheduledAtMillis: Long
    ) {
        viewModelScope.launch {
            cloudRepo.createNotification(title, message, category, noteId, scheduledAtMillis)
                .onSuccess {
                    _statusBanner.value = "Hatırlatıcı oluşturuldu."
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Hatırlatıcı kaydedilemedi."
                }
        }
    }

    fun markNotificationRead(id: String, read: Boolean = true) {
        viewModelScope.launch {
            cloudRepo.markNotificationRead(id, read)
        }
    }

    fun deleteNotification(id: String) {
        viewModelScope.launch {
            cloudRepo.deleteNotification(id)
        }
    }

    // --- Preferences, Offline Mode & E2EE Vault ---

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setOfflineMode(offline: Boolean) {
        viewModelScope.launch {
            prefsRepo.setOfflineMode(offline)
            cloudRepo.setOfflineMode(offline)
            _statusBanner.value = if (offline) {
                "Çevrimdışı mod etkin: tüm değişiklikler cihazda tutulacak."
            } else {
                "Bulut senkronizasyonu aktif edildi."
            }
        }
    }

    fun setDefaultE2ee(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setDefaultE2ee(enabled)
            val salt = preferences.value.vaultSalt.ifBlank { cryptoManager.generateSaltBase64() }
            cloudRepo.updateUserEncryptionMetadata(salt, enabled)
        }
    }

    fun unlockVaultPassphrase(passphrase: String, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.Default) {
                runCatching {
                    val salt = preferences.value.vaultSalt.ifBlank {
                        val generated = cryptoManager.generateSaltBase64()
                        prefsRepo.setVaultSalt(generated)
                        cloudRepo.updateUserEncryptionMetadata(generated, preferences.value.defaultE2ee)
                        generated
                    }
                    cryptoManager.unlockWithPassphrase(passphrase, salt)
                }
            }
            outcome.onSuccess { fp ->
                _vaultGeneration.value += 1
                _statusBanner.value = "Uçtan uca şifreli kasa açıldı ($fp)."
            }
            onResult(outcome)
        }
    }

    fun lockVaultPassphrase() {
        cryptoManager.lockPassphraseVault()
        _vaultGeneration.value += 1
        _statusBanner.value = "Şifreli kasa kilitlendi."
    }

    fun updateStylusSettings(
        pressureSensitivity: Float,
        palmRejection: Boolean,
        tiltShading: Boolean,
        smoothing: Float
    ) {
        viewModelScope.launch {
            prefsRepo.updateStylusSettings(pressureSensitivity, palmRejection, tiltShading, smoothing)
        }
    }

    fun updateReadingSettings(
        fontSizeSp: Float,
        lineHeightMultiplier: Float,
        serifFont: Boolean,
        paperTheme: ReadingPaperTheme
    ) {
        viewModelScope.launch {
            prefsRepo.updateReadingSettings(fontSizeSp, lineHeightMultiplier, serifFont, paperTheme)
        }
    }

    private fun decryptNoteForDisplay(doc: NoteDocument): DisplayNote {
        if (!doc.encrypted || !cryptoManager.isEncryptedPayload(doc.content)) {
            return DisplayNote(doc = doc, decryptedContent = doc.content)
        }
        return when (val res = cryptoManager.decrypt(doc.content)) {
            is E2eeCryptoManager.DecryptResult.Plaintext ->
                DisplayNote(doc = doc, decryptedContent = res.text)
            E2eeCryptoManager.DecryptResult.VaultLocked ->
                DisplayNote(
                    doc = doc,
                    decryptedContent = "",
                    vaultLocked = true
                )
            is E2eeCryptoManager.DecryptResult.Error ->
                DisplayNote(
                    doc = doc,
                    decryptedContent = "",
                    vaultLocked = true,
                    decryptError = res.message
                )
        }
    }

    private suspend fun mirrorNotesToRoom(notes: List<NoteDocument>) {
        val entities = notes.map { n ->
            LocalNoteEntity(
                id = n.id,
                ownerId = n.ownerId,
                ownerName = n.ownerName,
                title = n.title,
                content = n.content,
                encrypted = n.encrypted,
                folderId = n.folderId,
                tagsCsv = n.tags.joinToString(","),
                collaboratorIdsCsv = n.collaboratorIds.joinToString(","),
                collaboratorNamesCsv = n.collaboratorNames.joinToString(","),
                shareCode = n.shareCode,
                risaleBook = n.risaleBook,
                risaleSection = n.risaleSection,
                risalePage = n.risalePage,
                risaleQuote = n.risaleQuote,
                handwritingJson = n.handwritingJson,
                ocrText = n.ocrText,
                pdfUri = n.pdfUri,
                pdfAnnotationsJson = n.pdfAnnotationsJson,
                audioDurationSec = n.audioDurationSec,
                pinned = n.pinned,
                reminderAtMillis = n.reminderAtMillis,
                lastEditedBy = n.lastEditedBy,
                updatedAtMillis = n.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
            )
        }
        noteDao.upsertNotes(entities)
    }

    private suspend fun mirrorFoldersToRoom(folders: List<FolderDocument>) {
        val entities = folders.map { f ->
            LocalFolderEntity(
                id = f.id,
                name = f.name,
                parentFolderId = f.parentFolderId,
                colorHex = f.colorHex,
                iconKey = f.iconKey,
                sortOrder = f.sortOrder
            )
        }
        noteDao.upsertFolders(entities)
    }

    private companion object {
        const val TAG = "WorkspaceViewModel"
    }
}
