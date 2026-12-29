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
        "OUTPUT FORMAT: Return ONLY clean, Blogger-ready HTML fragment (<p>, <h2>, <h3>, <ul>, <ol>, <li>, <strong>, <em>, <blockquote>, <a>, <img>, <figure>). " +
            "Preserve any existing <img>, <figure>, and <a href> elements intact. " +
            "Do NOT include <!DOCTYPE>, <html>, <head>, <body>, or <h1> tags. " +
            "Do NOT add introductory remarks, explanations, or markdown code fences (```html)."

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
            "\n\nADDITIONAL INSTRUCTION:\n$extra"
        } else {
            ""
        }

        val instruction = when (action) {
            EditorAiAction.POLISH ->
                "You are a senior blog editor. Proofread and polish the post content below in its original language. Fix spelling, grammar, punctuation, and sentence flow while preserving all facts, meaning, links, and images. $HTML_OUTPUT_RULE"

            EditorAiAction.REWRITE ->
                "You are a senior blog editor. Rewrite the post content below in its original language so it reads fresh, natural, clear, and engaging while keeping every original fact, link, and image intact. $HTML_OUTPUT_RULE"

            EditorAiAction.EXPAND ->
                "You are a senior blog editor. Expand the draft or outline below in its original language into clear, well-structured, informative blog sections with <h2>/<h3> subheadings and <p> paragraphs, without inventing false statistics or fake quotes. $HTML_OUTPUT_RULE"

            EditorAiAction.SUMMARIZE ->
                "You are a senior blog editor. Summarize the post content below in its original language into a concise, accurate, easy-to-read version preserving the key points. $HTML_OUTPUT_RULE"

            EditorAiAction.SEO_OPTIMIZE ->
                "You are an SEO-savvy blog editor. Improve the structure and readability of the post content below in its original language: strengthen the opening <p> paragraph, break long walls of text into concise paragraphs, and add clear <h2>/<h3> subheadings where helpful. Preserve all original facts, meaning, links, and images. $HTML_OUTPUT_RULE"

            EditorAiAction.GENERATE_TITLES ->
                "You are a senior blog editor. Based on the current title and post content below, suggest exactly 5 compelling, clear, SEO-friendly titles in the same language as the post. Output ONLY the 5 titles, one per line, without numbering, bullets, HTML tags, or quotes."

            EditorAiAction.TRANSLATE -> {
                val lang = targetLanguage.trim().ifBlank { "Indonesia" }
                "You are a fluent native translator and blog editor. Translate the post content below naturally into $lang. Keep all meaning, names, numbers, links, images, and HTML structure intact. $HTML_OUTPUT_RULE"
            }

            EditorAiAction.TONE -> {
                val tone = targetTone.trim().ifBlank { "Santai" }
                "You are a senior blog editor. Rewrite the post content below in its original language using a $tone tone while preserving all facts, meaning, links, and images. $HTML_OUTPUT_RULE"
            }

            EditorAiAction.CUSTOM -> {
                val cmd = extra.ifBlank { "Improve the clarity and readability of the post content below." }
                "You are a helpful, experienced blog editor assistant. Follow this instruction carefully: $cmd\n\n$HTML_OUTPUT_RULE"
            }
        }

        val inputParts = buildList {
            if (cleanTitle.isNotEmpty()) add("CURRENT TITLE:\n$cleanTitle")
            if (cleanSource.isNotEmpty()) add("CURRENT POST CONTENT:\n$cleanSource")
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
