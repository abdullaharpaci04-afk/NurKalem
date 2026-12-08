package com.example.integration.risale

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * Payload produced when text or a deep link arrives from Risale-i Nur Okuma Programı
 * (com.yukselis.okuma) or any compatible caller via:
 * 1. Custom URL Scheme: `nurkalem://import?text=...&book=...&section=...&page=...&tags=...`
 * 2. Treatise Jump Link: `nurkalem://risale?book=...&section=...&page=...`
 * 3. Direct Note Link: `nurkalem://note/<noteId>`
 * 4. Android Share Sheet (`Intent.ACTION_SEND`, `text/plain`)
 * 5. Direct In-App Text Selection Menu (`Intent.ACTION_PROCESS_TEXT`, `text/plain`)
 */
sealed interface IncomingBridgeEvent {
    data class ImportPassage(
        val excerptText: String,
        val suggestedTitle: String,
        val risaleBook: String,
        val risaleSection: String,
        val risalePage: String,
        val tags: List<String>,
        val sourcePackage: String
    ) : IncomingBridgeEvent

    data class OpenNote(val noteId: String) : IncomingBridgeEvent

    data class OpenRisaleFilter(
        val risaleBook: String,
        val risaleSection: String
    ) : IncomingBridgeEvent
}

object RisaleDeepLinkContract {

    const val SCHEME = "nurkalem"
    const val HOST_IMPORT = "import"
    const val HOST_RISALE = "risale"
    const val HOST_NOTE = "note"

    const val PARAM_TEXT = "text"
    const val PARAM_TITLE = "title"
    const val PARAM_BOOK = "book"
    const val PARAM_SECTION = "section"
    const val PARAM_PAGE = "page"
    const val PARAM_TAGS = "tags"
    const val PARAM_SOURCE = "source"

    /**
     * Parses any incoming Android Intent into a typed bridge event.
     */
    fun parseIncomingIntent(intent: Intent?): IncomingBridgeEvent? {
        if (intent == null) return null

        // 1. Custom URL scheme: nurkalem://...
        val data: Uri? = intent.data
        if (intent.action == Intent.ACTION_VIEW && data != null && data.scheme == SCHEME) {
            return parseDeepLinkUri(data)
        }

        // 2. Android Share Target (ACTION_SEND from com.yukselis.okuma or other apps)
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
            val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
            if (sharedText.isBlank()) return null
            val detected = RisaleCatalog.detectReferenceFromSharedText("$subject\n$sharedText")
            val tags = buildAutoTags(detected.book, detected.section, emptyList())
            val title = subject.ifBlank {
                listOf(detected.book, detected.section)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                    .ifBlank { "Risale-i Nur Alıntısı" }
            }
            return IncomingBridgeEvent.ImportPassage(
                excerptText = sharedText.take(10_000),
                suggestedTitle = title.take(160),
                risaleBook = detected.book,
                risaleSection = detected.section,
                risalePage = detected.page,
                tags = tags,
                sourcePackage = RisaleCatalog.RISALE_OKUMA_PACKAGE
            )
        }

        // 3. Direct Text Selection Action (ACTION_PROCESS_TEXT -> "NurKalem'e Aktar")
        if (intent.action == Intent.ACTION_PROCESS_TEXT) {
            val selected = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim().orEmpty()
            if (selected.isBlank()) return null
            val detected = RisaleCatalog.detectReferenceFromSharedText(selected)
            val tags = buildAutoTags(detected.book, detected.section, emptyList())
            val title = listOf(detected.book, detected.section)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .ifBlank { "Okuma Alıntısı" }
            return IncomingBridgeEvent.ImportPassage(
                excerptText = selected.take(10_000),
                suggestedTitle = title.take(160),
                risaleBook = detected.book,
                risaleSection = detected.section,
                risalePage = detected.page,
                tags = tags,
                sourcePackage = RisaleCatalog.RISALE_OKUMA_PACKAGE
            )
        }

        return null
    }

    fun parseDeepLinkUri(uri: Uri): IncomingBridgeEvent? {
        if (uri.scheme != SCHEME) return null
        return when (uri.host) {
            HOST_NOTE -> {
                val noteId = uri.pathSegments.firstOrNull().orEmpty()
                if (noteId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
                    IncomingBridgeEvent.OpenNote(noteId)
                } else {
                    null
                }
            }
            HOST_RISALE -> {
                val rawBook = uri.getQueryParameter(PARAM_BOOK).orEmpty()
                val canonicalBook = RisaleCatalog.findByNameOrAlias(rawBook)?.name ?: rawBook
                val section = uri.getQueryParameter(PARAM_SECTION).orEmpty()
                IncomingBridgeEvent.OpenRisaleFilter(canonicalBook, section)
            }
            HOST_IMPORT -> {
                val text = uri.getQueryParameter(PARAM_TEXT)?.trim().orEmpty()
                val rawBook = uri.getQueryParameter(PARAM_BOOK)?.trim().orEmpty()
                val rawSection = uri.getQueryParameter(PARAM_SECTION)?.trim().orEmpty()
                val rawPage = uri.getQueryParameter(PARAM_PAGE)?.trim().orEmpty()
                val rawTitle = uri.getQueryParameter(PARAM_TITLE)?.trim().orEmpty()
                val rawTags = uri.getQueryParameter(PARAM_TAGS)
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    .orEmpty()
                val source = uri.getQueryParameter(PARAM_SOURCE)?.trim().orEmpty()
                    .ifBlank { RisaleCatalog.RISALE_OKUMA_PACKAGE }

                val fallbackDetected = RisaleCatalog.detectReferenceFromSharedText(text)
                val canonicalBook = RisaleCatalog.findByNameOrAlias(rawBook)?.name
                    ?: rawBook.ifBlank { fallbackDetected.book }
                val finalSection = rawSection.ifBlank { fallbackDetected.section }
                val finalPage = rawPage.ifBlank { fallbackDetected.page }
                val title = rawTitle.ifBlank {
                    listOf(canonicalBook, finalSection)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                        .ifBlank { "Risale-i Nur Notu" }
                }

                IncomingBridgeEvent.ImportPassage(
                    excerptText = text.take(10_000),
                    suggestedTitle = title.take(160),
                    risaleBook = canonicalBook,
                    risaleSection = finalSection,
                    risalePage = finalPage,
                    tags = buildAutoTags(canonicalBook, finalSection, rawTags),
                    sourcePackage = source
                )
            }
            else -> null
        }
    }

    /**
     * Builds a canonical RFC-3986 encoded `nurkalem://import?...` deep link URI
     * that Risale-i Nur Okuma Programı or user shortcuts can invoke directly.
     */
    fun buildImportUri(
        book: String,
        section: String = "",
        page: String = "",
        text: String = "",
        tags: List<String> = emptyList(),
        source: String = RisaleCatalog.RISALE_OKUMA_PACKAGE
    ): Uri {
        val builder = Uri.Builder()
            .scheme(SCHEME)
            .authority(HOST_IMPORT)
            .appendQueryParameter(PARAM_SOURCE, source)
        if (book.isNotBlank()) builder.appendQueryParameter(PARAM_BOOK, book)
        if (section.isNotBlank()) builder.appendQueryParameter(PARAM_SECTION, section)
        if (page.isNotBlank()) builder.appendQueryParameter(PARAM_PAGE, page)
        if (text.isNotBlank()) builder.appendQueryParameter(PARAM_TEXT, text)
        if (tags.isNotEmpty()) builder.appendQueryParameter(PARAM_TAGS, tags.joinToString(","))
        return builder.build()
    }

    fun isRisaleOkumaInstalled(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    RisaleCatalog.RISALE_OKUMA_PACKAGE,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(RisaleCatalog.RISALE_OKUMA_PACKAGE, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Opens Risale-i Nur Okuma Programı (com.yukselis.okuma) directly if installed,
     * otherwise opens its official Google Play listing.
     */
    fun launchRisaleOkumaApp(context: Context) {
        val launchIntent = context.packageManager
            .getLaunchIntentForPackage(RisaleCatalog.RISALE_OKUMA_PACKAGE)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
        } else {
            val playIntent = Intent(Intent.ACTION_VIEW, Uri.parse(RisaleCatalog.RISALE_OKUMA_PLAY_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(playIntent)
        }
    }

    private fun buildAutoTags(book: String, section: String, extraTags: List<String>): List<String> {
        return buildList {
            add("Risale-i Nur")
            if (book.isNotBlank()) add(book)
            if (section.isNotBlank() && section.length <= 40) add(section)
            addAll(extraTags)
        }.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(12)
    }
}
