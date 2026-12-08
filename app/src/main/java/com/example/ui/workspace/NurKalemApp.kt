package com.example.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppNotification
import com.example.data.model.AppPreferences
import com.example.data.model.DisplayNote
import com.example.data.model.FolderDocument
import com.example.integration.risale.IncomingBridgeEvent
import com.example.integration.risale.RisaleCatalog
import com.example.ui.editor.NoteEditorScreen
import com.example.ui.notifications.NotificationsScreen
import com.example.ui.risale.RisaleHubScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LoraSerifFamily
import com.example.ui.theme.OfflineAmber
import com.example.ui.theme.SyncGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MainTab(val label: String) {
    NOTES("Notlar"),
    RISALE("Risale"),
    NOTIFICATIONS("Bildirim"),
    SETTINGS("Ayarlar")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NurKalemWorkspace(
    viewModel: WorkspaceViewModel
) {
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val filteredNotes by viewModel.filteredNotes.collectAsStateWithLifecycle()
    val foldersState by viewModel.foldersState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val filterMode by viewModel.filterMode.collectAsStateWithLifecycle()
    val selectedFolderId by viewModel.selectedFolderId.collectAsStateWithLifecycle()
    val selectedTag by viewModel.selectedTag.collectAsStateWithLifecycle()
    val selectedRisaleBook by viewModel.selectedRisaleBook.collectAsStateWithLifecycle()
    val activeNoteId by viewModel.activeNoteId.collectAsStateWithLifecycle()
    val activeRevisions by viewModel.activeNoteRevisions.collectAsStateWithLifecycle()
    val activeAudio by viewModel.activeNoteAudio.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val ocrRunning by viewModel.ocrRunning.collectAsStateWithLifecycle()
    val vaultUnlocked by viewModel.vaultUnlocked.collectAsStateWithLifecycle()
    val pendingImport by viewModel.pendingImport.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.NOTES) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showJoinCodeDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val allNotes = (notesState as? UiState.Success)?.data.orEmpty()
    val folders = (foldersState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val unreadNotifCount = notifications.count { !it.read }
    val activeNote = allNotes.firstOrNull { it.doc.id == activeNoteId }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedTablet = maxWidth >= 840.dp

        if (!isExpandedTablet && activeNote != null) {
            // Compact Phone: Full-screen Note Editor with BackHandler
            NoteEditorScreen(
                displayNote = activeNote,
                folders = folders,
                revisions = activeRevisions,
                audioAttachment = activeAudio,
                preferences = preferences,
                ocrRunning = ocrRunning,
                isCompact = true,
                onBack = { viewModel.openNote(null) },
                onSave = { title, content, encrypted, folderId, tags, book, section, page, quote, hwJson, ocr, pdfUri, pdfAnn, audioDur, pinned, revSummary ->
                    viewModel.saveNoteEdits(
                        existing = activeNote.doc,
                        title = title,
                        plaintextContent = content,
                        encrypted = encrypted,
                        folderId = folderId,
                        tags = tags,
                        risaleBook = book,
                        risaleSection = section,
                        risalePage = page,
                        risaleQuote = quote,
                        handwritingJson = hwJson,
                        ocrText = ocr,
                        pdfUri = pdfUri,
                        pdfAnnotationsJson = pdfAnn,
                        audioDurationSec = audioDur,
                        pinned = pinned,
                        revisionSummary = revSummary
                    )
                },
                onDelete = { viewModel.deleteNote(activeNote.doc) },
                onEnableShareCode = { cb -> viewModel.enableCollaboration(activeNote.doc, cb) },
                onRunOcr = { bmp, hint, cb -> viewModel.runOcrOnBitmap(bmp, hint, cb) },
                onAudioSaved = { path, dur -> viewModel.saveAudioAttachment(activeNote.doc, path, dur) },
                onShowMessage = { viewModel.showBanner(it) }
            )
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!isExpandedTablet) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            MainTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                    icon = {
                                        TabIcon(tab = tab, unreadNotifCount = unreadNotifCount)
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (currentTab == MainTab.NOTES && (!isExpandedTablet || activeNote == null)) {
                        FloatingActionButton(
                            onClick = { viewModel.createNewNote() },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_new_note")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Yeni Not")
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .statusBarsPadding()
                ) {
                    if (isExpandedTablet) {
                        NavigationRail(
                            header = {
                                FloatingActionButton(
                                    onClick = {
                                        currentTab = MainTab.NOTES
                                        viewModel.createNewNote()
                                    },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("rail_new_note")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Yeni Not")
                                }
                            },
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(Modifier.height(12.dp))
                            MainTab.entries.forEach { tab ->
                                NavigationRailItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}"),
                                    icon = { TabIcon(tab = tab, unreadNotifCount = unreadNotifCount) },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                        VerticalDivider()
                    }

                    // Main Content Area
                    when (currentTab) {
                        MainTab.NOTES -> {
                            if (isExpandedTablet) {
                                // Huawei MatePad 12X Canonical Split List-Detail Layout
                                Row(modifier = Modifier.fillMaxSize()) {
                                    NotesListPane(
                                        notesState = notesState,
                                        filteredNotes = filteredNotes,
                                        allNotes = allNotes,
                                        folders = folders,
                                        preferences = preferences,
                                        searchQuery = searchQuery,
                                        filterMode = filterMode,
                                        selectedFolderId = selectedFolderId,
                                        selectedTag = selectedTag,
                                        selectedRisaleBook = selectedRisaleBook,
                                        activeNoteId = activeNoteId,
                                        onSearchChanged = viewModel::setSearchQuery,
                                        onSelectFilter = viewModel::selectFilter,
                                        onOpenNote = viewModel::openNote,
                                        onOpenNewFolder = { showNewFolderDialog = true },
                                        onOpenJoinCode = { showJoinCodeDialog = true },
                                        modifier = Modifier
                                            .width(380.dp)
                                            .fillMaxHeight()
                                    )
                                    VerticalDivider()
                                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                        if (activeNote != null) {
                                            NoteEditorScreen(
                                                displayNote = activeNote,
                                                folders = folders,
                                                revisions = activeRevisions,
                                                audioAttachment = activeAudio,
                                                preferences = preferences,
                                                ocrRunning = ocrRunning,
                                                isCompact = false,
                                                onBack = { viewModel.openNote(null) },
                                                onSave = { title, content, encrypted, folderId, tags, book, section, page, quote, hwJson, ocr, pdfUri, pdfAnn, audioDur, pinned, revSummary ->
                                                    viewModel.saveNoteEdits(
                                                        existing = activeNote.doc,
                                                        title = title,
                                                        plaintextContent = content,
                                                        encrypted = encrypted,
                                                        folderId = folderId,
                                                        tags = tags,
                                                        risaleBook = book,
                                                        risaleSection = section,
                                                        risalePage = page,
                                                        risaleQuote = quote,
                                                        handwritingJson = hwJson,
                                                        ocrText = ocr,
                                                        pdfUri = pdfUri,
                                                        pdfAnnotationsJson = pdfAnn,
                                                        audioDurationSec = audioDur,
                                                        pinned = pinned,
                                                        revisionSummary = revSummary
                                                    )
                                                },
                                                onDelete = { viewModel.deleteNote(activeNote.doc) },
                                                onEnableShareCode = { cb -> viewModel.enableCollaboration(activeNote.doc, cb) },
                                                onRunOcr = { bmp, hint, cb -> viewModel.runOcrOnBitmap(bmp, hint, cb) },
                                                onAudioSaved = { path, dur -> viewModel.saveAudioAttachment(activeNote.doc, path, dur) },
                                                onShowMessage = { viewModel.showBanner(it) }
                                            )
                                        } else {
                                            EmptyTabletDetailPane(onCreateNote = { viewModel.createNewNote() })
                                        }
                                    }
                                }
                            } else {
                                NotesListPane(
                                    notesState = notesState,
                                    filteredNotes = filteredNotes,
                                    allNotes = allNotes,
                                    folders = folders,
                                    preferences = preferences,
                                    searchQuery = searchQuery,
                                    filterMode = filterMode,
                                    selectedFolderId = selectedFolderId,
                                    selectedTag = selectedTag,
                                    selectedRisaleBook = selectedRisaleBook,
                                    activeNoteId = activeNoteId,
                                    onSearchChanged = viewModel::setSearchQuery,
                                    onSelectFilter = viewModel::selectFilter,
                                    onOpenNote = viewModel::openNote,
                                    onOpenNewFolder = { showNewFolderDialog = true },
                                    onOpenJoinCode = { showJoinCodeDialog = true },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        MainTab.RISALE -> {
                            RisaleHubScreen(
                                notes = allNotes,
                                preferences = preferences,
                                onUpdateReadingSettings = viewModel::updateReadingSettings,
                                onTestDeepLink = { event -> viewModel.handleIncomingBridgeEvent(event) },
                                onOpenNote = { noteId ->
                                    currentTab = MainTab.NOTES
                                    viewModel.openNote(noteId)
                                },
                                onCreateNoteForTreatise = { bookName ->
                                    currentTab = MainTab.NOTES
                                    viewModel.createNewNote(
                                        title = "$bookName Mütalaası",
                                        risaleBook = bookName,
                                        tags = listOf("Risale-i Nur", bookName)
                                    )
                                },
                                onFilterNotesByTreatise = { bookName ->
                                    viewModel.selectFilter(NoteFilterMode.RISALE, risaleBook = bookName)
                                    currentTab = MainTab.NOTES
                                },
                                onShowMessage = viewModel::showBanner
                            )
                        }

                        MainTab.NOTIFICATIONS -> {
                            NotificationsScreen(
                                notificationsState = notificationsState,
                                notes = allNotes,
                                onCreateReminder = viewModel::addNotificationReminder,
                                onMarkRead = viewModel::markNotificationRead,
                                onDelete = viewModel::deleteNotification,
                                onOpenNote = { noteId ->
                                    currentTab = MainTab.NOTES
                                    viewModel.openNote(noteId)
                                },
                                onShowMessage = viewModel::showBanner
                            )
                        }

                        MainTab.SETTINGS -> {
                            SettingsScreen(
                                preferences = preferences,
                                notes = allNotes,
                                vaultUnlocked = vaultUnlocked,
                                keyFingerprint = viewModel.cryptoManager.currentKeyFingerprint(),
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetOfflineMode = viewModel::setOfflineMode,
                                onSetDefaultE2ee = viewModel::setDefaultE2ee,
                                onUnlockVault = viewModel::unlockVaultPassphrase,
                                onLockVault = viewModel::lockVaultPassphrase,
                                onUpdateStylusSettings = viewModel::updateStylusSettings,
                                onShowMessage = viewModel::showBanner
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Dialog: Create Hierarchical Folder ---
    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        var parentId by remember { mutableStateOf("") }
        val colors = listOf("#125B50", "#8F2D3A", "#B87D2E", "#1D4E89", "#5D4037")
        var chosenColor by remember { mutableStateOf(colors.first()) }

        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Yeni Klasör Oluştur") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        label = { Text("Klasör Adı (örn: Külliyat Dersleri)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (folders.isNotEmpty()) {
                        Text("Üst Klasör (İsteğe Bağlı)", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = parentId.isEmpty(),
                                onClick = { parentId = "" },
                                label = { Text("Ana Dizin") }
                            )
                            folders.take(6).forEach { f ->
                                FilterChip(
                                    selected = parentId == f.id,
                                    onClick = { parentId = f.id },
                                    label = { Text(f.name) }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        colors.forEach { hex ->
                            val selected = chosenColor == hex
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 34.dp else 28.dp)
                                    .clip(CircleShape)
                                    .background(Color(android.graphics.Color.parseColor(hex)))
                                    .clickable { chosenColor = hex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (folderName.isNotBlank()) {
                            viewModel.createFolder(folderName, parentId, chosenColor)
                            showNewFolderDialog = false
                        }
                    }
                ) { Text("Oluştur") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("İptal") }
            }
        )
    }

    // --- Dialog: Join Shared Collaborative Note by Code ---
    if (showJoinCodeDialog) {
        var codeInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinCodeDialog = false },
            title = { Text("Ortak Belgeye Katıl") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Arkadaşınızın paylaştığı 8 haneli NurKalem paylaşım kodunu girin (örn: NK7X2M9P):",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it.uppercase() },
                        label = { Text("Paylaşım Kodu") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_share_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (codeInput.isNotBlank()) {
                            viewModel.joinSharedNote(codeInput)
                            showJoinCodeDialog = false
                        }
                    },
                    modifier = Modifier.testTag("join_share_code_confirm")
                ) { Text("Katıl") }
            },
            dismissButton = {
                TextButton(onClick = { showJoinCodeDialog = false }) { Text("İptal") }
            }
        )
    }

    // --- Global Risale-i Nur Import Confirmation Dialog ---
    val importPayload = pendingImport
    if (importPayload != null) {
        var impTitle by remember(importPayload) { mutableStateOf(importPayload.suggestedTitle) }
        var impBook by remember(importPayload) { mutableStateOf(importPayload.risaleBook) }
        var impSection by remember(importPayload) { mutableStateOf(importPayload.risaleSection) }
        var impPage by remember(importPayload) { mutableStateOf(importPayload.risalePage) }
        var impExcerpt by remember(importPayload) { mutableStateOf(importPayload.excerptText) }
        var impCommentary by remember(importPayload) { mutableStateOf("") }
        var impFolderId by remember(importPayload) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = viewModel::dismissPendingImport,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoStories, null, tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.width(8.dp))
                    Text("Risale-i Nur Metnini Aktar")
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Kaynak: ${importPayload.sourcePackage}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = impTitle,
                        onValueChange = { impTitle = it },
                        label = { Text("Not Başlığı") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RisaleCatalog.treatises.take(6).forEach { t ->
                            FilterChip(
                                selected = impBook == t.name,
                                onClick = { impBook = t.name },
                                label = { Text(t.name) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = impSection,
                            onValueChange = { impSection = it },
                            label = { Text("Bölüm") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = impPage,
                            onValueChange = { impPage = it },
                            label = { Text("Sayfa") },
                            singleLine = true,
                            modifier = Modifier.weight(0.45f)
                        )
                    }
                    OutlinedTextField(
                        value = impExcerpt,
                        onValueChange = { impExcerpt = it },
                        label = { Text("Aktarılan Risale Metni") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = impCommentary,
                        onValueChange = { impCommentary = it },
                        label = { Text("Kendi Mütalaa Notunuz (İsteğe Bağlı)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val combinedTags = (importPayload.tags + listOf("Risale-i Nur", impBook))
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                            .take(12)
                        viewModel.confirmRisaleImport(
                            title = impTitle,
                            excerpt = impExcerpt,
                            commentary = impCommentary,
                            risaleBook = impBook,
                            risaleSection = impSection,
                            risalePage = impPage,
                            tags = combinedTags,
                            folderId = impFolderId
                        )
                        currentTab = MainTab.NOTES
                    },
                    modifier = Modifier.testTag("confirm_risale_import_button")
                ) { Text("Nota Aktar") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissPendingImport) { Text("Vazgeç") }
            }
        )
    }
}

@Composable
private fun TabIcon(tab: MainTab, unreadNotifCount: Int) {
    when (tab) {
        MainTab.NOTES -> Icon(Icons.Rounded.Description, contentDescription = tab.label)
        MainTab.RISALE -> Icon(Icons.Rounded.AutoStories, contentDescription = tab.label)
        MainTab.NOTIFICATIONS -> {
            BadgedBox(
                badge = {
                    if (unreadNotifCount > 0) {
                        Badge { Text(unreadNotifCount.coerceAtMost(99).toString()) }
                    }
                }
            ) {
                Icon(Icons.Rounded.Notifications, contentDescription = tab.label)
            }
        }
        MainTab.SETTINGS -> Icon(Icons.Rounded.Settings, contentDescription = tab.label)
    }
}

@Composable
private fun NotesListPane(
    notesState: UiState<List<DisplayNote>>,
    filteredNotes: List<DisplayNote>,
    allNotes: List<DisplayNote>,
    folders: List<FolderDocument>,
    preferences: AppPreferences,
    searchQuery: String,
    filterMode: NoteFilterMode,
    selectedFolderId: String,
    selectedTag: String,
    selectedRisaleBook: String,
    activeNoteId: String?,
    onSearchChanged: (String) -> Unit,
    onSelectFilter: (NoteFilterMode, String, String, String) -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenNewFolder: () -> Unit,
    onOpenJoinCode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allTags = remember(allNotes) {
        allNotes.flatMap { it.doc.tags }.distinct().take(12)
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM", Locale("tr")) }

    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Row with Sync Indicator & Quick Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("NurKalem", style = MaterialTheme.typography.headlineMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (preferences.offlineMode) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
                        contentDescription = null,
                        tint = if (preferences.offlineMode) OfflineAmber else SyncGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (preferences.offlineMode) "Çevrimdışı Çalışma" else "Bulut Senkronize",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row {
                IconButton(
                    onClick = onOpenNewFolder,
                    modifier = Modifier.testTag("add_folder_button")
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Yeni Klasör")
                }
                IconButton(
                    onClick = onOpenJoinCode,
                    modifier = Modifier.testTag("join_shared_note_button")
                ) {
                    Icon(Icons.Rounded.GroupAdd, contentDescription = "Ortak Belgeye Katıl")
                }
            }
        }

        // Full-Text + OCR + Risale Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChanged,
            placeholder = { Text("Not, el yazısı OCR, etiket veya risale ara…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_notes_input")
        )

        // Category Filter Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filterMode == NoteFilterMode.ALL,
                onClick = { onSelectFilter(NoteFilterMode.ALL, "", "", "") },
                label = { Text("Tümü (${allNotes.size})") }
            )
            FilterChip(
                selected = filterMode == NoteFilterMode.RISALE,
                onClick = { onSelectFilter(NoteFilterMode.RISALE, "", "", "") },
                label = { Text(if (selectedRisaleBook.isNotBlank()) "Risale: $selectedRisaleBook" else "Risale-i Nur") },
                leadingIcon = { Icon(Icons.Rounded.AutoStories, null, Modifier.size(16.dp)) }
            )
            FilterChip(
                selected = filterMode == NoteFilterMode.SHARED,
                onClick = { onSelectFilter(NoteFilterMode.SHARED, "", "", "") },
                label = { Text("Ortak") },
                leadingIcon = { Icon(Icons.Rounded.Group, null, Modifier.size(16.dp)) }
            )
            FilterChip(
                selected = filterMode == NoteFilterMode.ENCRYPTED,
                onClick = { onSelectFilter(NoteFilterMode.ENCRYPTED, "", "", "") },
                label = { Text("Şifreli") },
                leadingIcon = { Icon(Icons.Rounded.EnhancedEncryption, null, Modifier.size(16.dp)) }
            )
        }

        // Folders Strip
        if (folders.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                folders.forEach { folder ->
                    val isChild = folder.parentFolderId.isNotBlank()
                    FilterChip(
                        selected = filterMode == NoteFilterMode.FOLDER && selectedFolderId == folder.id,
                        onClick = { onSelectFilter(NoteFilterMode.FOLDER, folder.id, "", "") },
                        label = { Text(if (isChild) "↳ ${folder.name}" else folder.name) },
                        leadingIcon = { Icon(Icons.Rounded.Folder, null, Modifier.size(16.dp)) }
                    )
                }
            }
        }

        // Tags Strip
        if (allTags.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                allTags.forEach { tag ->
                    FilterChip(
                        selected = filterMode == NoteFilterMode.TAG && selectedTag == tag,
                        onClick = { onSelectFilter(NoteFilterMode.TAG, "", tag, "") },
                        label = { Text("#$tag") }
                    )
                }
            }
        }

        // Notes List States
        when (notesState) {
            UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = notesState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            is UiState.Success -> {
                if (filteredNotes.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Draw,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text("Not bulunamadı", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Yeni bir not oluşturun, M-Pencil ile el yazısı alın veya Risale-i Nur Okuma'dan metin aktarın.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filteredNotes, key = { it.doc.id }) { item ->
                            val doc = item.doc
                            val selected = doc.id == activeNoteId
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenNote(doc.id) }
                                    .testTag("note_card_${doc.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = doc.title.ifBlank { "Başlıksız Not" },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (doc.pinned) {
                                                Icon(
                                                    Icons.Rounded.PushPin,
                                                    contentDescription = "Sabitli",
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            if (doc.encrypted) {
                                                Icon(
                                                    Icons.Rounded.EnhancedEncryption,
                                                    contentDescription = "Şifreli",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            if (doc.collaboratorIds.size > 1 || doc.shareCode.isNotBlank()) {
                                                Icon(
                                                    Icons.Rounded.Group,
                                                    contentDescription = "Ortak",
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }

                                    val preview = when {
                                        item.vaultLocked -> "🔒 Şifreli içerik — kilidi açmak için Ayarlar'a gidin."
                                        item.decryptedContent.isNotBlank() -> item.decryptedContent
                                        doc.risaleQuote.isNotBlank() -> "“${doc.risaleQuote}”"
                                        doc.ocrText.isNotBlank() -> "OCR: ${doc.ocrText}"
                                        doc.handwritingJson.isNotBlank() -> "✍️ M-Pencil el yazısı çizimi içerir"
                                        else -> "İçerik eklemek için dokunun…"
                                    }
                                    Text(
                                        text = preview,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = LoraSerifFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    // Rich capability badges row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (doc.risaleBook.isNotBlank()) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = doc.risaleBook,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (doc.handwritingJson.isNotBlank()) {
                                                Icon(Icons.Rounded.Draw, "El Yazısı", Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                            }
                                            if (doc.pdfUri.isNotBlank()) {
                                                Icon(Icons.Rounded.PictureAsPdf, "PDF", Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
                                            }
                                            if (doc.audioDurationSec > 0) {
                                                Icon(Icons.Rounded.Mic, "Sesli Not", Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                                            }
                                        }
                                        Text(
                                            text = dateFmt.format(doc.updatedAt?.toDate() ?: Date()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyTabletDetailPane(onCreateNote: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Rounded.Draw,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = "MatePad Çalışma Stüdyosu",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Sol listeden bir not seçin veya M-Pencil 3. Nesil ile yeni bir el yazısı, PDF işaretleme ya da ortak mütalaa belgesi başlatın.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Button(onClick = onCreateNote) {
                Icon(Icons.Rounded.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("Yeni Not Oluştur")
            }
        }
    }
}
