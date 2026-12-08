package com.example.integration.risale

data class RisaleTreatise(
    val id: String,
    val name: String,
    val accentHex: Long,
    val sampleSections: List<String>,
    val matchAliases: List<String>
)

/**
 * Structured taxonomy of the Risale-i Nur Külliyatı used for automatic tagging,
 * URL scheme parsing, filtering, and reading companion organization.
 */
object RisaleCatalog {

    const val RISALE_OKUMA_PACKAGE = "com.yukselis.okuma"
    const val RISALE_OKUMA_PLAY_URL =
        "https://play.google.com/store/apps/details?id=com.yukselis.okuma"

    val treatises: List<RisaleTreatise> = listOf(
        RisaleTreatise(
            id = "sozler",
            name = "Sözler",
            accentHex = 0xFF8F2D3A,
            sampleSections = listOf(
                "Birinci Söz", "İkinci Söz", "Üçüncü Söz", "Dördüncü Söz", "Onuncu Söz (Haşir)",
                "Yirmi Üçüncü Söz", "Yirmi Dördüncü Söz", "Yirmi Beşinci Söz (Mu'cizat-ı Kur'aniye)",
                "Otuz İkinci Söz", "Lemaat"
            ),
            matchAliases = listOf("sözler", "sozler", "söz", "soz", "haşir", "lemaat")
        ),
        RisaleTreatise(
            id = "mektubat",
            name = "Mektubat",
            accentHex = 0xFF7A2633,
            sampleSections = listOf(
                "Birinci Mektup", "On Dokuzuncu Mektup (Mu'cizat-ı Ahmediye)",
                "Yirminci Mektup", "Yirmi İkinci Mektup (Uhuvvet)", "Yirmi Altıncı Mektup",
                "Yirmi Dokuzuncu Mektup", "Hakikat Çekirdekleri"
            ),
            matchAliases = listOf("mektubat", "mektup", "uhuvvet", "mu'cizat-ı ahmediye")
        ),
        RisaleTreatise(
            id = "lemalar",
            name = "Lem'alar",
            accentHex = 0xFF9C3542,
            sampleSections = listOf(
                "Birinci Lem'a", "İkinci Lem'a", "On Yedinci Lem'a", "On Dokuzuncu Lem'a (İktisat)",
                "Yirminci Lem'a (İhlas)", "Yirmi Birinci Lem'a (İhlas)",
                "Yirmi Beşinci Lem'a (Hastalar Risalesi)", "Yirmi Altıncı Lem'a (İhtiyarlar)",
                "Otuzuncu Lem'a"
            ),
            matchAliases = listOf("lem'alar", "lemalar", "lem'a", "lema", "ihlas", "iktisat", "hastalar")
        ),
        RisaleTreatise(
            id = "sualar",
            name = "Şualar",
            accentHex = 0xFF6B202C,
            sampleSections = listOf(
                "İkinci Şua", "Dördüncü Şua (Ayet-i Hasbiye)", "Yedinci Şua (Âyetü'l-Kübra)",
                "On Birinci Şua (Meyve Risalesi)", "On Dördüncü Şua", "On Beşinci Şua"
            ),
            matchAliases = listOf("şualar", "sualar", "şua", "sua", "âyetü'l-kübra", "meyve")
        ),
        RisaleTreatise(
            id = "mesnevi",
            name = "Mesnevî-i Nuriye",
            accentHex = 0xFF125B50,
            sampleSections = listOf("Katre", "Habbe", "Zerre", "Şemme", "Hubab", "Zühre", "Şule", "Nokta"),
            matchAliases = listOf("mesnevi", "mesnevî", "katre", "habbe", "hubab", "zühre")
        ),
        RisaleTreatise(
            id = "isaratul_icaz",
            name = "İşârâtü'l-İ'câz",
            accentHex = 0xFF165347,
            sampleSections = listOf("Fatiha Sûresi", "Bakara Sûresi 1-7", "Bakara Sûresi 8-20", "Bakara Sûresi 21-33"),
            matchAliases = listOf("işarat", "isarat", "işârât", "i'caz", "icaz")
        ),
        RisaleTreatise(
            id = "asa_yi_musa",
            name = "Asâ-yı Musa",
            accentHex = 0xFFB87D2E,
            sampleSections = listOf("Birinci Kısım (Meyve)", "İkinci Kısım (Hüccetullah-il Baliğa)"),
            matchAliases = listOf("asâ-yı musa", "asa-yı musa", "asayı musa", "asayi musa")
        ),
        RisaleTreatise(
            id = "barla",
            name = "Barla Lahikası",
            accentHex = 0xFF5D4037,
            sampleSections = listOf("Barla Mektupları", "Hulusi Bey Mektupları", "Sabri Efendi Mektupları"),
            matchAliases = listOf("barla lahikası", "barla")
        ),
        RisaleTreatise(
            id = "kastamonu",
            name = "Kastamonu Lahikası",
            accentHex = 0xFF4E342E,
            sampleSections = listOf("Kastamonu Mektupları", "Gençlik Rehberi Hatıraları"),
            matchAliases = listOf("kastamonu lahikası", "kastamonu")
        ),
        RisaleTreatise(
            id = "emirdag",
            name = "Emirdağ Lahikası",
            accentHex = 0xFF3E2723,
            sampleSections = listOf("Emirdağ Lahikası I", "Emirdağ Lahikası II"),
            matchAliases = listOf("emirdağ lahikası", "emirdag")
        ),
        RisaleTreatise(
            id = "tarihce",
            name = "Tarihçe-i Hayat",
            accentHex = 0xFF2E4057,
            sampleSections = listOf("İlk Hayatı", "Barla Hayatı", "Eskişehir Hayatı", "Kastamonu Hayatı", "Isparta Hayatı"),
            matchAliases = listOf("tarihçe", "tarihce")
        ),
        RisaleTreatise(
            id = "sikke",
            name = "Sikke-i Tasdik-i Gaybi",
            accentHex = 0xFF3A4F41,
            sampleSections = listOf("Birinci Şua", "Sekizinci Şua", "On Sekizinci Lem'a"),
            matchAliases = listOf("sikke", "tasdik-i gaybi")
        ),
        RisaleTreatise(
            id = "muhakemat",
            name = "Muhakemat",
            accentHex = 0xFF4A3B5C,
            sampleSections = listOf("Unsuru'l-Hakikat", "Unsuru'l-Belagat", "Unsuru'l-Akide"),
            matchAliases = listOf("muhakemat", "unsuru'l")
        ),
        RisaleTreatise(
            id = "hutbe",
            name = "Hutbe-i Şamiye",
            accentHex = 0xFF1F5E5B,
            sampleSections = listOf("Birinci Kelime", "İkinci Kelime", "Üçüncü Kelime", "Altıncı Kelime"),
            matchAliases = listOf("hutbe-i şamiye", "hutbe-i samiye", "şamiye")
        )
    )

    fun findByNameOrAlias(query: String): RisaleTreatise? {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return null
        return treatises.firstOrNull { treatise ->
            treatise.name.lowercase() == normalized ||
                treatise.id == normalized ||
                treatise.matchAliases.any { alias -> normalized.contains(alias) }
        }
    }

    /**
     * Heuristic extractor that inspects shared text coming from com.yukselis.okuma
     * (e.g., "... — Sözler, Birinci Söz, s. 14") to auto-suggest book, section, and page tags.
     */
    fun detectReferenceFromSharedText(sharedText: String): DetectedRisaleReference {
        val lower = sharedText.lowercase()
        val matchedBook = treatises.firstOrNull { treatise ->
            treatise.matchAliases.any { alias -> lower.contains(alias) }
        }

        val sectionRegex = Regex(
            pattern = """((?:birinci|ikinci|üçüncü|dördüncü|beşinci|altıncı|yedinci|sekizinci|dokuzuncu|onuncu|yirmi\s+\w+|otuz\s+\w+|\d+\.?)\s+(?:söz|mektup|lem'a|lema|şua|sua|kelime|mesele|nükte|makam))""",
            option = RegexOption.IGNORE_CASE
        )
        val detectedSection = sectionRegex.find(sharedText)?.value?.trim().orEmpty()

        val pageRegex = Regex("""(?:sayfa|sf\.|s\.)\s*(\d{1,4})""", RegexOption.IGNORE_CASE)
        val detectedPage = pageRegex.find(sharedText)?.groupValues?.getOrNull(1).orEmpty()

        return DetectedRisaleReference(
            book = matchedBook?.name.orEmpty(),
            section = detectedSection,
            page = detectedPage
        )
    }
}

data class DetectedRisaleReference(
    val book: String,
    val section: String,
    val page: String
)
