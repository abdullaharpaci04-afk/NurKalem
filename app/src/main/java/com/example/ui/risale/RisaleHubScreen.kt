package com.example.ui.risale

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.AppPreferences
import com.example.data.model.DisplayNote
import com.example.data.model.ReadingPaperTheme
import com.example.integration.risale.IncomingBridgeEvent
import com.example.integration.risale.RisaleCatalog
import com.example.integration.risale.RisaleDeepLinkContract
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LoraSerifFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PaperCreamBg
import com.example.ui.theme.SepiaBg
import com.example.ui.theme.SepiaInk

/**
 * Dedicated Risale-i Nur Reading Studio and Integration Bridge for com.yukselis.okuma.
 *
 * Includes:
 * 1. Direct launcher & Play Store fallback for Risale-i Nur Okuma Programı (com.yukselis.okuma)
 * 2. Customizable reading canvas (Font size, line spacing, Lora serif / Sans, Krem / Sepya / Gece themes)
 * 3. Formal URL Scheme (`nurkalem://import`, `nurkalem://risale`, `nurkalem://note/{id}`) &
 *    Data Sharing Interface (`ACTION_SEND` + `ACTION_PROCESS_TEXT`) builder & live tester
 * 4. Risale-i Nur Külliyat treatise taxonomy directory linked to tagged notes
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RisaleHubScreen(
    notes: List<DisplayNote>,
    preferences: AppPreferences,
    onUpdateReadingSettings: (Float, Float, Boolean, ReadingPaperTheme) -> Unit,
    onTestDeepLink: (IncomingBridgeEvent) -> Unit,
    onOpenNote: (String) -> Unit,
    onCreateNoteForTreatise: (String) -> Unit,
    onFilterNotesByTreatise: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val isInstalled = remember(context) { RisaleDeepLinkContract.isRisaleOkumaInstalled(context) }

    val risaleNotes = remember(notes) { notes.filter { it.doc.risaleBook.isNotBlank() || it.doc.risaleQuote.isNotBlank() } }
    var selectedPreviewNoteId by remember(risaleNotes) { mutableStateOf(risaleNotes.firstOrNull()?.doc?.id ?: "") }
    val previewNote = risaleNotes.firstOrNull { it.doc.id == selectedPreviewNoteId } ?: risaleNotes.firstOrNull()

    // Interactive URL Scheme Builder states
    var builderBook by remember { mutableStateOf("Sözler") }
    var builderSection by remember { mutableStateOf("Birinci Söz") }
    var builderPage by remember { mutableStateOf("11") }
    var builderExcerpt by remember {
        mutableStateOf("Bismillah her hayrın başıdır. Biz dahi başta ona başlarız.")
    }
    var builderTags by remember { mutableStateOf("iman,tefekkür") }

    val generatedUri = remember(builderBook, builderSection, builderPage, builderExcerpt, builderTags) {
        RisaleDeepLinkContract.buildImportUri(
            book = builderBook,
            section = builderSection,
            page = builderPage,
            text = builderExcerpt,
            tags = builderTags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. Companion Hero Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(22.dp))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(R.drawable.img_risale_companion_1796689962919)
                    .crossfade(true)
                    .build(),
                contentDescription = "Risale-i Nur okuma ve mütalaa masası",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xCC3B1018))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Risale-i Nur Okuma & Mütalaa Stüdyosu",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
                Text(
                    text = if (isInstalled) {
                        "com.yukselis.okuma cihazınızda kurulu — doğrudan paylaşım ve metin aktarımı hazır."
                    } else {
                        "com.yukselis.okuma uygulaması ile URL şeması ve Paylaş menüsü üzerinden tam uyumlu."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
                Button(
                    onClick = { RisaleDeepLinkContract.launchRisaleOkumaApp(context) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("launch_risale_okuma_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Launch, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isInstalled) "Risale-i Nur Okuma'yı Aç" else "Play Store'da Görüntüle")
                }
            }
        }

        // 2. Customizable Reading Experience Studio
        val (paperBg, paperTextColor) = when (preferences.readingPaperTheme) {
            ReadingPaperTheme.CREAM -> PaperCreamBg to Color(0xFF1C211E)
            ReadingPaperTheme.SEPIA -> SepiaBg to SepiaInk
            ReadingPaperTheme.NIGHT -> ObsidianSurface to Color(0xFFE8ECE9)
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.FormatSize, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Özelleştirilebilir Okuma Deneyimi", style = MaterialTheme.typography.titleMedium)
                }

                // Theme & Font Controls
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReadingPaperTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = preferences.readingPaperTheme == theme,
                            onClick = {
                                onUpdateReadingSettings(
                                    preferences.readingFontSizeSp,
                                    preferences.readingLineHeightMultiplier,
                                    preferences.readingSerifFont,
                                    theme
                                )
                            },
                            label = { Text(theme.labelTr) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Klasik Kitap Yazı Tipi (Lora Serif)", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = preferences.readingSerifFont,
                        onCheckedChange = { serif ->
                            onUpdateReadingSettings(
                                preferences.readingFontSizeSp,
                                preferences.readingLineHeightMultiplier,
                                serif,
                                preferences.readingPaperTheme
                            )
                        }
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Punto: ${preferences.readingFontSizeSp.toInt()}sp", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.width(10.dp))
                    Slider(
                        value = preferences.readingFontSizeSp,
                        onValueChange = { size ->
                            onUpdateReadingSettings(
                                size,
                                preferences.readingLineHeightMultiplier,
                                preferences.readingSerifFont,
                                preferences.readingPaperTheme
                            )
                        },
                        valueRange = 14f..28f,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Live Reading Canvas displaying the selected Risale-tagged note/excerpt
                Surface(
                    color = paperBg,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (previewNote != null) {
                            Text(
                                text = listOf(
                                    previewNote.doc.risaleBook,
                                    previewNote.doc.risaleSection,
                                    previewNote.doc.risalePage.takeIf { it.isNotBlank() }?.let { "s. $it" }
                                ).filterNotNull().filter { it.isNotBlank() }.joinToString(" • ")
                                    .ifBlank { previewNote.doc.title },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            val readingText = previewNote.doc.risaleQuote
                                .ifBlank { previewNote.decryptedContent }
                                .ifBlank { "Bu risale notu henüz metin içermiyor." }
                            Text(
                                text = readingText,
                                fontSize = preferences.readingFontSizeSp.sp,
                                lineHeight = (preferences.readingFontSizeSp * preferences.readingLineHeightMultiplier).sp,
                                fontFamily = if (preferences.readingSerifFont) LoraSerifFamily else MaterialTheme.typography.bodyLarge.fontFamily,
                                color = paperTextColor
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                OutlinedButton(onClick = { onOpenNote(previewNote.doc.id) }) {
                                    Text("Notu Düzenle & M-Pencil ile İşaretle")
                                }
                            }
                        } else {
                            Text(
                                text = "Okuma Stüdyosu Hazır",
                                style = MaterialTheme.typography.titleMedium,
                                color = paperTextColor
                            )
                            Text(
                                text = "Risale-i Nur Okuma Programı'ndan herhangi bir pasajı seçip \"Paylaş -> NurKalem\" veya \"NurKalem'e Aktar\" dediğinizde, alıntılar burada seçtiğiniz sepya/gece okuma biçimiyle görüntülenecektir.",
                                fontSize = preferences.readingFontSizeSp.sp,
                                lineHeight = (preferences.readingFontSizeSp * preferences.readingLineHeightMultiplier).sp,
                                fontFamily = if (preferences.readingSerifFont) LoraSerifFamily else MaterialTheme.typography.bodyLarge.fontFamily,
                                color = paperTextColor
                            )
                        }
                    }
                }

                if (risaleNotes.size > 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        risaleNotes.take(6).forEach { item ->
                            FilterChip(
                                selected = previewNote?.doc?.id == item.doc.id,
                                onClick = { selectedPreviewNoteId = item.doc.id },
                                label = { Text(item.doc.title.ifBlank { item.doc.risaleBook }.take(24)) }
                            )
                        }
                    }
                }
            }
        }

        // 3. URL Scheme & Data Sharing Interface Architecture Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Link, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "URL Şeması ve Veri Paylaşım Arayüzü",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Text(
                    text = "NurKalem, Risale-i Nur Okuma Programı (com.yukselis.okuma) ile 3 standart köprü üzerinden doğrudan entegre çalışır:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "1. Özel URL Şeması (Deep Link)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "nurkalem://import?book=<Eser>&section=<Bölüm>&page=<Sayfa>&text=<Alıntı>&tags=<Etiketler>&source=com.yukselis.okuma\n" +
                                "nurkalem://risale?book=<Eser>&section=<Bölüm>\n" +
                                "nurkalem://note/<noteId>",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "2. Metin Seçim Menüsü (ACTION_PROCESS_TEXT)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "Okuma uygulamasında metin seçildiğinde açılan menüde doğrudan \"NurKalem'e Aktar\" seçeneği görünür ve eser/sayfa bilgisini otomatik ayrıştırır.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "3. Android Paylaşım Hedefi (ACTION_SEND)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "Okuma uygulamasındaki \"Paylaş\" düğmesinden NurKalem seçildiğinde alıntı, kitap ve bölüm etiketleriyle yeni bir mütalaa notuna dönüştürülür.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                // Interactive Deep Link Builder & Live Simulator
                Text(
                    text = "Canlı URL Oluşturucu ve Aktarım Testi",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = builderBook,
                        onValueChange = { builderBook = it },
                        label = { Text("Risale Eseri") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = builderSection,
                        onValueChange = { builderSection = it },
                        label = { Text("Bölüm") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = builderPage,
                        onValueChange = { builderPage = it },
                        label = { Text("Sayfa") },
                        singleLine = true,
                        modifier = Modifier.weight(0.4f)
                    )
                    OutlinedTextField(
                        value = builderTags,
                        onValueChange = { builderTags = it },
                        label = { Text("Etiketler (virgüllü)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = builderExcerpt,
                    onValueChange = { builderExcerpt = it },
                    label = { Text("Aktarılacak Risale Metni") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = generatedUri.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(generatedUri.toString()))
                                onShowMessage("URL şeması panoya kopyalandı.")
                            },
                            modifier = Modifier.testTag("copy_risale_url_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "URL Kopyala")
                        }
                    }
                }

                Button(
                    onClick = {
                        val parsed = RisaleDeepLinkContract.parseDeepLinkUri(generatedUri)
                        if (parsed != null) {
                            onTestDeepLink(parsed)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_risale_import_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(8.dp))
                    Text("URL Köprüsünü Test Et ve Not Olarak Aktar")
                }
            }
        }

        // 4. Risale-i Nur Külliyatı Treatise Tag Directory
        Text(
            text = "Külliyat Risalelerine Göre Notlar",
            style = MaterialTheme.typography.titleLarge
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RisaleCatalog.treatises.forEach { treatise ->
                val count = notes.count { it.doc.risaleBook.equals(treatise.name, ignoreCase = true) }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onFilterNotesByTreatise(treatise.name) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(treatise.accentHex)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.AutoStories,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(treatise.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "$count not • ${treatise.sampleSections.take(2).joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = { onCreateNoteForTreatise(treatise.name) },
                            modifier = Modifier.testTag("new_note_treatise_${treatise.id}")
                        ) {
                            Icon(
                                Icons.Rounded.NoteAdd,
                                contentDescription = "${treatise.name} için yeni not",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}
