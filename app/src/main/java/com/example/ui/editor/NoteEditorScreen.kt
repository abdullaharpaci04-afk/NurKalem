package com.example.ui.editor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.LocalAudioAttachment
import com.example.data.model.AppPreferences
import com.example.data.model.DisplayNote
import com.example.data.model.FolderDocument
import com.example.data.model.NoteDocument
import com.example.data.model.NoteRevision
import com.example.features.audio.AudioRecorderManager
import com.example.features.handwriting.CuratedInkPalettes
import com.example.features.handwriting.HandwritingSerializer
import com.example.features.handwriting.HandwritingStroke
import com.example.features.handwriting.PaperTemplate
import com.example.features.handwriting.PenNibType
import com.example.features.handwriting.StylusHandwritingCanvas
import com.example.features.handwriting.renderHandwritingToBitmap
import com.example.features.pdf.PdfAnnotationManager
import com.example.features.pdf.PdfExportManager
import com.example.features.pdf.PdfMarkupSerializer
import com.example.features.pdf.PdfPageMarkup
import com.example.integration.risale.RisaleCatalog
import com.example.ui.theme.EncryptedIndigo
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LoraSerifFamily
import com.example.ui.theme.RecordingRed
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

private enum class EditorTab(val label: String) {
    TEXT("Metin"),
    HANDWRITING("El Yazısı"),
    PDF("PDF"),
    AUDIO("Ses")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    displayNote: DisplayNote,
    folders: List<FolderDocument>,
    revisions: List<NoteRevision>,
    audioAttachment: LocalAudioAttachment?,
    preferences: AppPreferences,
    ocrRunning: Boolean,
    isCompact: Boolean,
    onBack: () -> Unit,
    onSave: (
        title: String,
        content: String,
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
        revisionSummary: String?
    ) -> Unit,
    onDelete: () -> Unit,
    onEnableShareCode: ((String) -> Unit) -> Unit,
    onRunOcr: (Bitmap, String, (String) -> Unit) -> Unit,
    onAudioSaved: (String, Long) -> Unit,
    onShowMessage: (String) -> Unit
) {
    if (isCompact) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val doc = displayNote.doc

    var activeTab by remember(doc.id) { mutableStateOf(EditorTab.TEXT) }
    var title by remember(doc.id) { mutableStateOf(doc.title) }
    var content by remember(doc.id, displayNote.decryptedContent) { mutableStateOf(displayNote.decryptedContent) }
    var encrypted by remember(doc.id) { mutableStateOf(doc.encrypted) }
    var folderId by remember(doc.id) { mutableStateOf(doc.folderId) }
    var tags by remember(doc.id) { mutableStateOf(doc.tags) }
    var risaleBook by remember(doc.id) { mutableStateOf(doc.risaleBook) }
    var risaleSection by remember(doc.id) { mutableStateOf(doc.risaleSection) }
    var risalePage by remember(doc.id) { mutableStateOf(doc.risalePage) }
    var risaleQuote by remember(doc.id) { mutableStateOf(doc.risaleQuote) }
    var strokes by remember(doc.id) { mutableStateOf(HandwritingSerializer.decode(doc.handwritingJson)) }
    var ocrText by remember(doc.id) { mutableStateOf(doc.ocrText) }
    var pdfUriString by remember(doc.id) { mutableStateOf(doc.pdfUri) }
    var pdfMarkups by remember(doc.id) { mutableStateOf(PdfMarkupSerializer.decode(doc.pdfAnnotationsJson)) }
    var pinned by remember(doc.id) { mutableStateOf(doc.pinned) }

    // Dialog states
    var showTagDialog by remember { mutableStateOf(false) }
    var showRisaleDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showRevisionsDialog by remember { mutableStateOf(false) }
    var showFolderMenu by remember { mutableStateOf(false) }
    var shareCodeDisplay by remember(doc.id, doc.shareCode) { mutableStateOf(doc.shareCode) }

    // PDF Export via SAF (zero storage permissions!)
    val pdfExportManager = remember(context) { PdfExportManager(context) }
    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val snapshotNote = DisplayNote(
                    doc = doc.copy(
                        title = title,
                        encrypted = encrypted,
                        tags = tags,
                        risaleBook = risaleBook,
                        risaleSection = risaleSection,
                        risalePage = risalePage,
                        risaleQuote = risaleQuote,
                        handwritingJson = HandwritingSerializer.encode(strokes),
                        ocrText = ocrText
                    ),
                    decryptedContent = content
                )
                pdfExportManager.exportNoteToPdfUri(snapshotNote, uri)
                    .onSuccess { onShowMessage("Not PDF olarak dışa aktarıldı.") }
                    .onFailure { onShowMessage(it.localizedMessage ?: "PDF dışa aktarılamadı.") }
            }
        }
    }

    fun triggerSave(summary: String? = "Not güncellendi") {
        onSave(
            title,
            content,
            encrypted,
            folderId,
            tags,
            risaleBook,
            risaleSection,
            risalePage,
            risaleQuote,
            HandwritingSerializer.encode(strokes),
            ocrText,
            pdfUriString,
            PdfMarkupSerializer.encode(pdfMarkups),
            audioAttachment?.durationSec ?: doc.audioDurationSec,
            pinned,
            summary
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (isCompact) {
                        IconButton(
                            onClick = {
                                triggerSave(null)
                                onBack()
                            },
                            modifier = Modifier.testTag("editor_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                        }
                    }
                },
                title = {
                    Column {
                        Text(
                            text = title.ifBlank { "Başlıksız Not" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                        val subtitle = buildList {
                            if (doc.collaboratorIds.size > 1) add("${doc.collaboratorIds.size} kişi ortak")
                            if (encrypted) add("AES-256 Şifreli")
                            if (risaleBook.isNotBlank()) add(risaleBook)
                            if (doc.lastEditedBy.isNotBlank()) add("Son: ${doc.lastEditedBy}")
                        }.joinToString(" • ")
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { pinned = !pinned },
                        modifier = Modifier.testTag("editor_pin_button")
                    ) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Sabitle",
                            tint = if (pinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { showShareDialog = true },
                        modifier = Modifier.testTag("editor_share_button")
                    ) {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = "Ortak Çalışma")
                    }
                    IconButton(
                        onClick = { showRevisionsDialog = true },
                        modifier = Modifier.testTag("editor_revisions_button")
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = "Sürüm Geçmişi")
                    }
                    IconButton(
                        onClick = {
                            val safeName = title.ifBlank { "NurKalem_Not" }
                                .replace(Regex("[^a-zA-Z0-9_\\-ğüşıöçĞÜŞİÖÇ ]"), "")
                                .take(40)
                            exportPdfLauncher.launch("$safeName.pdf")
                        },
                        modifier = Modifier.testTag("editor_export_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "PDF Olarak Dışa Aktar")
                    }
                    IconButton(
                        onClick = { triggerSave("İçerik kaydedildi") },
                        modifier = Modifier.testTag("editor_save_button")
                    ) {
                        Icon(
                            Icons.Rounded.Save,
                            contentDescription = "Kaydet",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = activeTab.ordinal) {
                EditorTab.entries.forEach { tab ->
                    Tab(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        modifier = Modifier.testTag("editor_tab_${tab.name.lowercase()}"),
                        text = { Text(tab.label, style = MaterialTheme.typography.labelLarge) },
                        icon = {
                            Icon(
                                imageVector = when (tab) {
                                    EditorTab.TEXT -> Icons.Rounded.Description
                                    EditorTab.HANDWRITING -> Icons.Rounded.Draw
                                    EditorTab.PDF -> Icons.Rounded.PictureAsPdf
                                    EditorTab.AUDIO -> Icons.Rounded.Mic
                                },
                                contentDescription = tab.label,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }

            when (activeTab) {
                EditorTab.TEXT -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Metadata & Quick Action Row
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Folder selector
                            Box {
                                val currentFolderName = folders.firstOrNull { it.id == folderId }?.name ?: "Klasör Yok"
                                AssistChip(
                                    onClick = { showFolderMenu = true },
                                    label = { Text(currentFolderName) },
                                    leadingIcon = { Icon(Icons.Rounded.Folder, null, Modifier.size(16.dp)) }
                                )
                                DropdownMenu(
                                    expanded = showFolderMenu,
                                    onDismissRequest = { showFolderMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Klasör Yok") },
                                        onClick = {
                                            folderId = ""
                                            showFolderMenu = false
                                        }
                                    )
                                    folders.forEach { folder ->
                                        DropdownMenuItem(
                                            text = { Text(folder.name) },
                                            onClick = {
                                                folderId = folder.id
                                                showFolderMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            // E2EE Toggle chip
                            FilterChip(
                                selected = encrypted,
                                onClick = { encrypted = !encrypted },
                                label = { Text(if (encrypted) "E2EE Şifreli" else "Şifresiz") },
                                leadingIcon = {
                                    Icon(
                                        if (encrypted) Icons.Rounded.EnhancedEncryption else Icons.Rounded.LockOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )

                            // Risale treatise citation chip
                            AssistChip(
                                onClick = { showRisaleDialog = true },
                                label = {
                                    Text(
                                        if (risaleBook.isNotBlank()) {
                                            listOf(risaleBook, risaleSection, risalePage.takeIf { it.isNotBlank() }?.let { "s.$it" })
                                                .filterNotNull()
                                                .filter { it.isNotBlank() }
                                                .joinToString(" • ")
                                        } else {
                                            "Risale Etiketle"
                                        }
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.AutoStories,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("editor_risale_tag_chip")
                            )

                            // Add tag button
                            AssistChip(
                                onClick = { showTagDialog = true },
                                label = { Text("Etiket Ekle") },
                                leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("editor_add_tag_chip")
                            )
                        }

                        if (tags.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                tags.forEach { tag ->
                                    InputChip(
                                        selected = false,
                                        onClick = { tags = tags - tag },
                                        label = { Text("#$tag") },
                                        trailingIcon = { Icon(Icons.Rounded.Close, "Kaldır", Modifier.size(14.dp)) }
                                    )
                                }
                            }
                        }

                        // Imported Risale-i Nur Excerpt Card
                        if (risaleQuote.isNotBlank()) {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = listOf(risaleBook.ifBlank { "Risale-i Nur Alıntısı" }, risaleSection, risalePage.takeIf { it.isNotBlank() }?.let { "s. $it" })
                                            .filterNotNull()
                                            .filter { it.isNotBlank() }
                                            .joinToString(" — "),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "“$risaleQuote”",
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontFamily = LoraSerifFamily,
                                            fontStyle = FontStyle.Italic
                                        ),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }

                        if (displayNote.vaultLocked) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = displayNote.decryptError
                                        ?: "Bu not şifreli kasada kilitli. İçeriği görmek için Ayarlar > Şifreleme Kasası üzerinden parolanızı girin.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Başlık") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_title_input")
                        )

                        OutlinedTextField(
                            value = content,
                            onValueChange = { content = it },
                            label = { Text("Mütalaa ve Notlarınız (Ortak Düzenleme Destekli)") },
                            minLines = 10,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = if (preferences.readingSerifFont) LoraSerifFamily else MaterialTheme.typography.bodyLarge.fontFamily
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_content_input")
                        )

                        if (ocrText.isNotBlank()) {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Aranabilir OCR Metni (El Yazısı / PDF)",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        TextButton(
                                            onClick = {
                                                content = if (content.isBlank()) ocrText else "$content\n\n$ocrText"
                                                onShowMessage("OCR metni not içeriğine eklendi.")
                                            }
                                        ) {
                                            Text("Metne Ekle")
                                        }
                                    }
                                    Text(
                                        text = ocrText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            OutlinedButton(
                                onClick = onDelete,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.testTag("editor_delete_button")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Notu Sil")
                            }
                            Button(
                                onClick = { triggerSave("Metin düzenlendi") },
                                modifier = Modifier.testTag("editor_save_bottom_button")
                            ) {
                                Icon(Icons.Rounded.Save, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Kaydet & Senkronize Et")
                            }
                        }
                    }
                }

                EditorTab.HANDWRITING -> {
                    HandwritingStudioPane(
                        strokes = strokes,
                        preferences = preferences,
                        ocrRunning = ocrRunning,
                        onStrokesChanged = { strokes = it },
                        onRunOcr = {
                            if (strokes.isEmpty()) {
                                onShowMessage("Önce M-Pencil veya parmağınızla el yazısı yazın.")
                            } else {
                                val bmp = renderHandwritingToBitmap(strokes)
                                onRunOcr(bmp, "el yazısı") { extracted ->
                                    ocrText = extracted
                                    triggerSave("El yazısı OCR ile metne dönüştürüldü")
                                }
                            }
                        },
                        onSaveCanvas = { triggerSave("El yazısı güncellendi") }
                    )
                }

                EditorTab.PDF -> {
                    PdfMarkupPane(
                        pdfUriString = pdfUriString,
                        pdfMarkups = pdfMarkups,
                        preferences = preferences,
                        ocrRunning = ocrRunning,
                        onPdfSelected = { uriStr ->
                            pdfUriString = uriStr
                            triggerSave("PDF dosyası bağlandı")
                        },
                        onMarkupsChanged = { updated ->
                            pdfMarkups = updated
                        },
                        onSavePdfMarkups = { triggerSave("PDF işaretlemeleri kaydedildi") },
                        onRunPageOcr = { bitmap ->
                            onRunOcr(bitmap, "PDF sayfası") { extracted ->
                                ocrText = if (ocrText.isBlank()) extracted else "$ocrText\n\n$extracted"
                                triggerSave("PDF sayfasından OCR metni çıkarıldı")
                            }
                        },
                        onShowMessage = onShowMessage
                    )
                }

                EditorTab.AUDIO -> {
                    AudioMemoPane(
                        noteId = doc.id,
                        audioAttachment = audioAttachment,
                        onAudioSaved = onAudioSaved,
                        onShowMessage = onShowMessage
                    )
                }
            }
        }
    }

    // --- Dialogs ---
    if (showTagDialog) {
        var newTag by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text("Etiket Ekle") },
            text = {
                OutlinedTextField(
                    value = newTag,
                    onValueChange = { newTag = it },
                    label = { Text("Etiket (örn: İhlas, Mütalaa, Ders)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = newTag.trim().removePrefix("#")
                        if (cleaned.isNotEmpty() && cleaned !in tags && tags.size < 12) {
                            tags = tags + cleaned
                        }
                        showTagDialog = false
                    }
                ) { Text("Ekle") }
            },
            dismissButton = {
                TextButton(onClick = { showTagDialog = false }) { Text("İptal") }
            }
        )
    }

    if (showRisaleDialog) {
        var selBook by remember { mutableStateOf(risaleBook) }
        var selSection by remember { mutableStateOf(risaleSection) }
        var selPage by remember { mutableStateOf(risalePage) }
        var selQuote by remember { mutableStateOf(risaleQuote) }

        AlertDialog(
            onDismissRequest = { showRisaleDialog = false },
            title = { Text("Risale-i Nur Etiketleme") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Külliyat Eseri Seçin", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RisaleCatalog.treatises.take(8).forEach { treatise ->
                            FilterChip(
                                selected = selBook == treatise.name,
                                onClick = { selBook = treatise.name },
                                label = { Text(treatise.name) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = selBook,
                        onValueChange = { selBook = it },
                        label = { Text("Eser Adı") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = selSection,
                        onValueChange = { selSection = it },
                        label = { Text("Bölüm / Risale (örn: Birinci Söz)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = selPage,
                        onValueChange = { selPage = it },
                        label = { Text("Sayfa No") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = selQuote,
                        onValueChange = { selQuote = it },
                        label = { Text("Alıntı Metni (İsteğe Bağlı)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        risaleBook = selBook.trim()
                        risaleSection = selSection.trim()
                        risalePage = selPage.trim()
                        risaleQuote = selQuote.trim()
                        if (risaleBook.isNotBlank() && risaleBook !in tags && tags.size < 12) {
                            tags = (tags + listOf("Risale-i Nur", risaleBook)).distinct().take(12)
                        }
                        showRisaleDialog = false
                        triggerSave("Risale-i Nur etiketi güncellendi")
                    }
                ) { Text("Uygula") }
            },
            dismissButton = {
                TextButton(onClick = { showRisaleDialog = false }) { Text("İptal") }
            }
        )
    }

    if (showShareDialog) {
        AlertDialog(
            onDismissRequest = { showShareDialog = false },
            title = { Text("Gerçek Zamanlı Ortak Çalışma") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Google Dokümanlar gibi birden fazla kullanıcı aynı anda bu notu düzenleyebilir. Paylaşım kodunu arkadaşlarınızla paylaşın:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (shareCodeDisplay.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = shareCodeDisplay,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = JetBrainsMonoFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(shareCodeDisplay))
                                        onShowMessage("Paylaşım kodu kopyalandı: $shareCodeDisplay")
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Kopyala")
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                onEnableShareCode { code -> shareCodeDisplay = code }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.GroupAdd, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Paylaşım Kodu Oluştur")
                        }
                    }
                    if (doc.collaboratorNames.isNotEmpty()) {
                        Text(
                            text = "Katılımcılar (${doc.collaboratorNames.size}): ${doc.collaboratorNames.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showShareDialog = false }) { Text("Kapat") }
            }
        )
    }

    if (showRevisionsDialog) {
        val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale("tr")) }
        AlertDialog(
            onDismissRequest = { showRevisionsDialog = false },
            title = { Text("Sürüm ve Düzenleme Geçmişi") },
            text = {
                if (revisions.isEmpty()) {
                    Text("Henüz kaydedilmiş sürüm geçmişi yok.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        revisions.take(20).forEach { rev ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(rev.summary, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${rev.authorName} • ${rev.createdAt?.toDate()?.let { fmt.format(it) } ?: "Şimdi"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRevisionsDialog = false }) { Text("Kapat") }
            }
        )
    }
}

@Composable
private fun HandwritingStudioPane(
    strokes: List<HandwritingStroke>,
    preferences: AppPreferences,
    ocrRunning: Boolean,
    onStrokesChanged: (List<HandwritingStroke>) -> Unit,
    onRunOcr: () -> Unit,
    onSaveCanvas: () -> Unit
) {
    var activeNib by remember { mutableStateOf(PenNibType.FOUNTAIN) }
    var paletteIndex by remember { mutableIntStateOf(0) }
    var activeColorArgb by remember { mutableStateOf(CuratedInkPalettes.first().colors.first()) }
    var strokeWidth by remember { mutableFloatStateOf(activeNib.defaultWidthDp) }
    var paperTemplate by remember { mutableStateOf(PaperTemplate.RISALE_MARGIN) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Nib selector row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PenNibType.entries.forEach { nib ->
                FilterChip(
                    selected = activeNib == nib,
                    onClick = {
                        activeNib = nib
                        strokeWidth = nib.defaultWidthDp
                    },
                    label = { Text(nib.labelTr) }
                )
            }
        }

        // Ink color palette & paper template bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val palette = CuratedInkPalettes[paletteIndex]
            AssistChip(
                onClick = { paletteIndex = (paletteIndex + 1) % CuratedInkPalettes.size },
                label = { Text(palette.nameTr) }
            )
            palette.colors.forEach { argb ->
                val selected = activeColorArgb == argb
                Box(
                    modifier = Modifier
                        .size(if (selected) 34.dp else 28.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                            shape = CircleShape
                        )
                        .clickable { activeColorArgb = argb }
                )
            }
            Spacer(Modifier.width(8.dp))
            PaperTemplate.entries.forEach { tpl ->
                FilterChip(
                    selected = paperTemplate == tpl,
                    onClick = { paperTemplate = tpl },
                    label = { Text(tpl.labelTr) }
                )
            }
        }

        // Stroke width & actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Uç: ${strokeWidth.toInt()}px", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = strokeWidth,
                onValueChange = { strokeWidth = it },
                valueRange = 1.5f..26f,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { if (strokes.isNotEmpty()) onStrokesChanged(strokes.dropLast(1)) },
                modifier = Modifier.testTag("handwriting_undo_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Geri Al")
            }
            IconButton(
                onClick = { onStrokesChanged(emptyList()) },
                modifier = Modifier.testTag("handwriting_clear_button")
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = "Temizle")
            }
        }

        // Stylus Canvas (fills remaining vertical space)
        StylusHandwritingCanvas(
            strokes = strokes,
            activeNib = activeNib,
            activeColorArgb = activeColorArgb,
            strokeWidth = strokeWidth,
            pressureSensitivity = preferences.stylusPressureSensitivity,
            palmRejection = preferences.stylusPalmRejection,
            smoothing = preferences.stylusSmoothing,
            paperTemplate = paperTemplate,
            paperBackgroundColor = MaterialTheme.colorScheme.surface,
            guideLineColor = MaterialTheme.colorScheme.outlineVariant,
            onStrokesChanged = onStrokesChanged,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        // Bottom OCR + Save action bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onRunOcr,
                enabled = !ocrRunning,
                modifier = Modifier
                    .weight(1f)
                    .testTag("handwriting_ocr_button")
            ) {
                if (ocrRunning) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(if (ocrRunning) "OCR Taranıyor…" else "OCR ile Metne Çevir")
            }
            Button(
                onClick = onSaveCanvas,
                modifier = Modifier
                    .weight(1f)
                    .testTag("handwriting_save_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Çizimi Kaydet")
            }
        }
    }
}

@Composable
private fun PdfMarkupPane(
    pdfUriString: String,
    pdfMarkups: Map<Int, PdfPageMarkup>,
    preferences: AppPreferences,
    ocrRunning: Boolean,
    onPdfSelected: (String) -> Unit,
    onMarkupsChanged: (Map<Int, PdfPageMarkup>) -> Unit,
    onSavePdfMarkups: () -> Unit,
    onRunPageOcr: (Bitmap) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val pdfManager = remember(context) { PdfAnnotationManager(context) }

    var pageIndex by remember(pdfUriString) { mutableIntStateOf(0) }
    var pageCount by remember(pdfUriString) { mutableIntStateOf(0) }
    var renderedBitmap by remember(pdfUriString) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(pdfUriString) { mutableStateOf<String?>(null) }
    var activeNib by remember { mutableStateOf(PenNibType.HIGHLIGHTER) }
    var stickyNoteInput by remember { mutableStateOf("") }

    val openPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
                // Best effort if provider does not support persistable permissions
            }
            onPdfSelected(uri.toString())
        }
    }

    LaunchedEffect(pdfUriString, pageIndex) {
        if (pdfUriString.isBlank()) {
            renderedBitmap = null
            pageCount = 0
            loadError = null
            return@LaunchedEffect
        }
        val res = pdfManager.renderPage(Uri.parse(pdfUriString), pageIndex)
        res.onSuccess { rendered ->
            renderedBitmap = rendered.bitmap
            pageCount = rendered.pageCount
            loadError = null
        }.onFailure { err ->
            loadError = err.localizedMessage ?: "PDF sayfası yüklenemedi."
        }
    }

    val currentPageMarkup = pdfMarkups[pageIndex] ?: PdfPageMarkup(pageIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                modifier = Modifier.testTag("pdf_open_button")
            ) {
                Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (pdfUriString.isBlank()) "PDF Dosyası Seç" else "PDF Değiştir")
            }

            if (pageCount > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { if (pageIndex > 0) pageIndex-- },
                        enabled = pageIndex > 0
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, "Önceki Sayfa")
                    }
                    Text("${pageIndex + 1} / $pageCount", style = MaterialTheme.typography.labelLarge)
                    IconButton(
                        onClick = { if (pageIndex < pageCount - 1) pageIndex++ },
                        enabled = pageIndex < pageCount - 1
                    ) {
                        Icon(Icons.Rounded.ChevronRight, "Sonraki Sayfa")
                    }
                }
            }
        }

        if (loadError != null) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(
                    text = loadError.orEmpty(),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (renderedBitmap == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "PDF İşaretleme ve Altı Çizme",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Cihazınızdan herhangi bir PDF seçin, M-Pencil ile vurgulayın, kenar notu ekleyin ve sayfaları OCR ile aranabilir hale getirin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Tool bar for PDF markup
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = activeNib == PenNibType.HIGHLIGHTER,
                    onClick = { activeNib = PenNibType.HIGHLIGHTER },
                    label = { Text("Fosforlu") }
                )
                FilterChip(
                    selected = activeNib == PenNibType.FOUNTAIN,
                    onClick = { activeNib = PenNibType.FOUNTAIN },
                    label = { Text("Kalem") }
                )
                FilterChip(
                    selected = activeNib == PenNibType.ERASER,
                    onClick = { activeNib = PenNibType.ERASER },
                    label = { Text("Silgi") }
                )
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = { renderedBitmap?.let(onRunPageOcr) },
                    enabled = !ocrRunning
                ) {
                    Text(if (ocrRunning) "OCR…" else "Sayfa OCR")
                }
            }

            // Layered PDF Page + Interactive Stylus Overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            ) {
                Image(
                    bitmap = renderedBitmap!!.asImageBitmap(),
                    contentDescription = "PDF Sayfa ${pageIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White)
                )
                StylusHandwritingCanvas(
                    strokes = currentPageMarkup.strokes,
                    activeNib = activeNib,
                    activeColorArgb = if (activeNib == PenNibType.HIGHLIGHTER) 0xFFFACC15 else 0xFF8F2D3A,
                    strokeWidth = if (activeNib == PenNibType.HIGHLIGHTER) 16f else 4f,
                    pressureSensitivity = preferences.stylusPressureSensitivity,
                    palmRejection = preferences.stylusPalmRejection,
                    smoothing = preferences.stylusSmoothing,
                    paperTemplate = PaperTemplate.BLANK,
                    paperBackgroundColor = Color.Transparent,
                    guideLineColor = Color.Transparent,
                    onStrokesChanged = { newStrokes ->
                        val updated = pdfMarkups.toMutableMap()
                        updated[pageIndex] = currentPageMarkup.copy(strokes = newStrokes)
                        onMarkupsChanged(updated)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Sticky note row for this PDF page
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = stickyNoteInput,
                    onValueChange = { stickyNoteInput = it },
                    label = { Text("Sayfa ${pageIndex + 1} kenar notu") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val cleaned = stickyNoteInput.trim()
                        if (cleaned.isNotEmpty()) {
                            val updated = pdfMarkups.toMutableMap()
                            updated[pageIndex] = currentPageMarkup.copy(
                                stickyNotes = currentPageMarkup.stickyNotes + cleaned
                            )
                            onMarkupsChanged(updated)
                            stickyNoteInput = ""
                            onSavePdfMarkups()
                        } else {
                            onSavePdfMarkups()
                            onShowMessage("PDF işaretlemeleri kaydedildi.")
                        }
                    }
                ) {
                    Text("Kaydet")
                }
            }

            if (currentPageMarkup.stickyNotes.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    currentPageMarkup.stickyNotes.forEach { sticky ->
                        AssistChip(onClick = {}, label = { Text("📌 $sticky") })
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioMemoPane(
    noteId: String,
    audioAttachment: LocalAudioAttachment?,
    onAudioSaved: (String, Long) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val recorderManager = remember(context) { AudioRecorderManager(context) }

    var isRecording by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var amplitude by remember { mutableFloatStateOf(0.1f) }

    DisposableEffect(Unit) {
        onDispose { recorderManager.releaseAll() }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            elapsedSec = 0
            while (isRecording) {
                delay(250L)
                amplitude = recorderManager.getMaxAmplitudeNormalized()
                elapsedSec++
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            recorderManager.startRecording(noteId)
                .onSuccess { isRecording = true }
                .onFailure { onShowMessage(it.localizedMessage ?: "Ses kaydı başlatılamadı.") }
        } else {
            onShowMessage("Ses kaydı için mikrofon izni gereklidir.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (isRecording) "Kayıt Yapılıyor…" else "Sesli Ders ve Mütalaa Kaydı",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = if (isRecording) {
                        val secs = elapsedSec / 4
                        "%02d:%02d".format(secs / 60, secs % 60)
                    } else if (audioAttachment != null) {
                        "Mevcut kayıt: ${audioAttachment.durationSec} saniye"
                    } else {
                        "Bu not için henüz sesli kayıt yok"
                    },
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = if (isRecording) RecordingRed else MaterialTheme.colorScheme.primary
                )

                // Live audio amplitude visual bars
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(44.dp)
                ) {
                    repeat(12) { idx ->
                        val factor = if (isRecording) {
                            ((amplitude * (0.4f + ((idx * 37) % 10) / 14f))).coerceIn(0.15f, 1f)
                        } else {
                            0.18f
                        }
                        Box(
                            modifier = Modifier
                                .width(8.dp)
                                .height((40 * factor).dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (isRecording) RecordingRed else MaterialTheme.colorScheme.outline
                                )
                        )
                    }
                }

                Button(
                    onClick = {
                        if (isRecording) {
                            isRecording = false
                            val (file, durSec) = recorderManager.stopRecording()
                            if (file != null) {
                                onAudioSaved(file.absolutePath, durSec)
                            }
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                recorderManager.startRecording(noteId)
                                    .onSuccess { isRecording = true }
                                    .onFailure { onShowMessage(it.localizedMessage ?: "Kayıt başlatılamadı.") }
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecording) RecordingRed else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("audio_record_toggle_button")
                ) {
                    Icon(if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isRecording) "Kaydı Durdur ve Nota Ekle" else "Ses Kaydını Başlat")
                }

                if (audioAttachment != null && !isRecording) {
                    OutlinedButton(
                        onClick = {
                            if (isPlaying) {
                                recorderManager.stopPlayback()
                                isPlaying = false
                            } else {
                                recorderManager.startPlayback(audioAttachment.filePath) {
                                    isPlaying = false
                                }.onSuccess {
                                    isPlaying = true
                                }.onFailure {
                                    onShowMessage(it.localizedMessage ?: "Ses kaydı oynatılamadı.")
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("audio_play_button")
                    ) {
                        Icon(if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isPlaying) "Oynatmayı Durdur" else "Sesli Notu Dinle (${audioAttachment.durationSec} sn)")
                    }
                }
            }
        }
    }
}
