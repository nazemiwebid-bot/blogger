package com.ultra.blogger.util

enum class ThinkingLevel(val apiValue: String, val label: String) {
    LOW("low", "Low"),
    MEDIUM("medium", "Medium"),
    HIGH("high", "High");

    companion object {
        fun fromRaw(raw: String?): ThinkingLevel {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.apiValue == clean } ?: MEDIUM
        }

        fun fromLegacyReasoning(enabled: Boolean): ThinkingLevel {
            return if (enabled) HIGH else MEDIUM
        }
    }
}

enum class EditorAiAction(
    val id: String,
    val label: String,
    val shortHint: String,
    val isTitleList: Boolean = false
) {
    POLISH("polish", "Rapikan", "Perbaiki ejaan, tata bahasa, dan alur kalimat dalam format HTML rapi."),
    REWRITE("rewrite", "Tulis Ulang", "Susun ulang agar lebih segar, natural, dan enak dibaca (HTML)."),
    EXPAND("expand", "Perpanjang", "Kembangkan poin atau draf singkat menjadi artikel HTML lengkap."),
    SUMMARIZE("summarize", "Ringkas", "Padatkan tulisan menjadi versi singkat dan jelas (HTML)."),
    SEO_OPTIMIZE("seo", "Optimasi SEO", "Rapikan struktur <h2>/<h3>, paragraf pembuka, dan keterbacaan HTML."),
    GENERATE_TITLES("titles", "Buat Judul", "Hasilkan 5 rekomendasi judul menarik dan ramah SEO.", isTitleList = true),
    TRANSLATE("translate", "Terjemahkan", "Terjemahkan judul & isi postingan secara natural dengan tag HTML utuh."),
    TONE("tone", "Ubah Nada", "Sesuaikan gaya penyampaian tulisan dengan nada yang dipilih (HTML)."),
    CUSTOM("custom", "Instruksi Bebas", "Jalankan perintah bebas terhadap isi editor dan hasilkan HTML.")
}

object EditorAiTools {
    val translateLanguages = listOf("Indonesia", "Inggris", "Jepang", "Korea", "Arab", "Mandarin")
    val toneOptions = listOf("Santai", "Profesional", "Ramah", "Persuasif", "Informatif")

    private const val HTML_OUTPUT_RULE =
        "FORMAT OUTPUT: Kembalikan HANYA potongan HTML bersih yang siap ditempel ke Blogger (<p>, <h2>, <h3>, <ul>, <ol>, <li>, <strong>, <em>, <blockquote>, <a>, <img>, <figure>). " +
            "Pertahankan semua elemen <img>, <figure>, dan <a href> yang sudah ada secara utuh. " +
            "Jangan sertakan tag <!DOCTYPE>, <html>, <head>, <body>, atau <h1>. " +
            "Jangan tambahkan kalimat pengantar, penjelasan, atau blok kode markdown (```html)."

    fun buildPrompt(
        action: EditorAiAction,
        currentTitle: String = "",
        sourceText: String,
        targetLanguage: String = "",
        targetTone: String = "",
        customInstruction: String = ""
    ): String {
        val cleanTitle = currentTitle.trim()
        val cleanSource = sourceText.trim()
        val extra = customInstruction.trim()
        val extraBlock = if (extra.isNotEmpty() && action != EditorAiAction.CUSTOM) {
            "\n\nINSTRUKSI TAMBAHAN:\n$extra"
        } else {
            ""
        }

        val instruction = when (action) {
            EditorAiAction.POLISH ->
                "Anda adalah editor blog senior. Koreksi dan rapikan isi postingan di bawah ini dalam bahasa aslinya. Perbaiki ejaan, tata bahasa, tanda baca, dan alur kalimat dengan tetap menjaga seluruh fakta, makna, tautan, dan gambar. $HTML_OUTPUT_RULE"

            EditorAiAction.REWRITE ->
                "Anda adalah editor blog senior. Tulis ulang isi postingan di bawah ini dalam bahasa aslinya agar terdengar segar, natural, jelas, dan menarik dengan tetap mempertahankan semua fakta asli, tautan, dan gambar secara utuh. $HTML_OUTPUT_RULE"

            EditorAiAction.EXPAND ->
                "Anda adalah editor blog senior. Kembangkan draf atau kerangka di bawah ini dalam bahasa aslinya menjadi bagian artikel blog yang jelas, terstruktur rapi, dan informatif dengan subjudul <h2>/<h3> serta paragraf <p>, tanpa mengarang statistik atau kutipan palsu. $HTML_OUTPUT_RULE"

            EditorAiAction.SUMMARIZE ->
                "Anda adalah editor blog senior. Ringkas isi postingan di bawah ini dalam bahasa aslinya menjadi versi yang singkat, akurat, dan mudah dibaca dengan mempertahankan poin-poin utamanya. $HTML_OUTPUT_RULE"

            EditorAiAction.SEO_OPTIMIZE ->
                "Anda adalah editor blog yang paham SEO. Tingkatkan struktur dan keterbacaan isi postingan di bawah ini dalam bahasa aslinya: perkuat paragraf pembuka <p>, pecah paragraf yang terlalu panjang menjadi lebih ringkas, dan tambahkan subjudul <h2>/<h3> yang jelas bila membantu. Pertahankan seluruh fakta asli, makna, tautan, dan gambar. $HTML_OUTPUT_RULE"

            EditorAiAction.GENERATE_TITLES ->
                "Anda adalah editor blog senior. Berdasarkan judul dan isi postingan di bawah ini, berikan tepat 5 rekomendasi judul yang menarik, jelas, dan ramah SEO dalam bahasa yang sama dengan postingan. Keluarkan HANYA 5 judul tersebut, satu per baris, tanpa penomoran, bullet, tag HTML, atau tanda kutip."

            EditorAiAction.TRANSLATE -> {
                val lang = targetLanguage.trim().ifBlank { "Indonesia" }
                "Anda adalah penerjemah asli yang fasih sekaligus editor blog. Terjemahkan isi postingan di bawah ini secara alami ke dalam bahasa $lang. Pertahankan seluruh makna, nama, angka, tautan, gambar, dan struktur HTML secara utuh. $HTML_OUTPUT_RULE"
            }

            EditorAiAction.TONE -> {
                val tone = targetTone.trim().ifBlank { "Santai" }
                "Anda adalah editor blog senior. Tulis ulang isi postingan di bawah ini dalam bahasa aslinya dengan nada $tone sambil mempertahankan seluruh fakta, makna, tautan, dan gambar. $HTML_OUTPUT_RULE"
            }

            EditorAiAction.CUSTOM -> {
                val cmd = extra.ifBlank { "Tingkatkan kejelasan dan keterbacaan isi postingan di bawah ini." }
                "Anda adalah asisten editor blog yang berpengalaman. Ikuti instruksi ini dengan cermat: $cmd\n\n$HTML_OUTPUT_RULE"
            }
        }

        val inputParts = buildList {
            if (cleanTitle.isNotEmpty()) add("JUDUL SAAT INI:\n$cleanTitle")
            if (cleanSource.isNotEmpty()) add("ISI POSTINGAN SAAT INI:\n$cleanSource")
        }
        return if (inputParts.isEmpty()) {
            instruction + extraBlock
        } else {
            "$instruction$extraBlock\n\n---\n\n${inputParts.joinToString("\n\n")}"
        }
    }

    fun parseTitleSuggestions(rawText: String): List<String> {
        return rawText
            .lineSequence()
            .map { line ->
                line.trim()
                    .replace(Regex("""^\d+[.)]\s*"""), "")
                    .replace(Regex("""^[-*•]\s*"""), "")
                    .trim(' ', '\t', '"', '\'', '*', '_')
            }
            .filter { it.isNotBlank() }
            .distinct()
            .take(5)
            .toList()
    }
}
