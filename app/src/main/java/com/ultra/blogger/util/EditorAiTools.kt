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
    POLISH("polish", "Rapikan", "Perbaiki ejaan, tata bahasa, dan alur kalimat tanpa mengubah makna."),
    REWRITE("rewrite", "Tulis Ulang", "Susun ulang agar lebih segar, natural, dan enak dibaca."),
    EXPAND("expand", "Perpanjang", "Kembangkan poin atau draf singkat menjadi paragraf yang lebih lengkap."),
    SUMMARIZE("summarize", "Ringkas", "Padatkan tulisan menjadi versi singkat, padat, dan jelas."),
    SEO_OPTIMIZE("seo", "Optimasi SEO", "Rapikan struktur subjudul, paragraf pembuka, dan keterbacaan."),
    GENERATE_TITLES("titles", "Buat Judul", "Hasilkan 5 rekomendasi judul menarik dan ramah SEO.", isTitleList = true),
    TRANSLATE("translate", "Terjemahkan", "Terjemahkan tulisan secara natural ke bahasa pilihan."),
    TONE("tone", "Ubah Nada", "Sesuaikan gaya penyampaian tulisan dengan nada yang dipilih."),
    CUSTOM("custom", "Instruksi Bebas", "Jalankan perintah bebas sesuai kebutuhan Anda.")
}

object EditorAiTools {
    val translateLanguages = listOf("Indonesia", "Inggris", "Jepang", "Korea", "Arab", "Mandarin")
    val toneOptions = listOf("Santai", "Profesional", "Ramah", "Persuasif", "Informatif")

    private const val CLEAN_OUTPUT_RULE =
        "OUTPUT RULE: Return ONLY the final content directly. Do NOT add introductory remarks, explanations, or markdown code fences (```)."

    fun buildPrompt(
        action: EditorAiAction,
        sourceText: String,
        targetLanguage: String = "",
        targetTone: String = "",
        customInstruction: String = ""
    ): String {
        val cleanSource = sourceText.trim()
        val extra = customInstruction.trim()
        val extraBlock = if (extra.isNotEmpty() && action != EditorAiAction.CUSTOM) {
            "\n\nADDITIONAL INSTRUCTION:\n$extra"
        } else {
            ""
        }

        val instruction = when (action) {
            EditorAiAction.POLISH ->
                "You are a senior blog editor. Proofread and polish the text below in its original language. Fix spelling, grammar, punctuation, and sentence flow while preserving all facts, meaning, links, and formatting. $CLEAN_OUTPUT_RULE"

            EditorAiAction.REWRITE ->
                "You are a senior blog editor. Rewrite the text below in its original language so it reads fresh, natural, clear, and engaging while keeping every original fact intact. $CLEAN_OUTPUT_RULE"

            EditorAiAction.EXPAND ->
                "You are a senior blog editor. Expand the draft or outline below in its original language into clear, well-structured, informative blog paragraphs without inventing false statistics or fake quotes. $CLEAN_OUTPUT_RULE"

            EditorAiAction.SUMMARIZE ->
                "You are a senior blog editor. Summarize the text below in its original language into a concise, accurate, easy-to-read version preserving the key points. $CLEAN_OUTPUT_RULE"

            EditorAiAction.SEO_OPTIMIZE ->
                "You are an SEO-savvy blog editor. Improve the structure and readability of the text below in its original language: strengthen the opening paragraph, break long walls of text into concise paragraphs, and add clear markdown subheadings (##) where helpful. Preserve all original facts, meaning, and links. $CLEAN_OUTPUT_RULE"

            EditorAiAction.GENERATE_TITLES ->
                "You are a senior blog editor. Based on the text below, suggest exactly 5 compelling, clear, SEO-friendly titles in the same language as the text. Output ONLY the 5 titles, one per line, without numbering, bullets, or quotes."

            EditorAiAction.TRANSLATE -> {
                val lang = targetLanguage.trim().ifBlank { "Indonesia" }
                "You are a fluent native translator and blog editor. Translate the text below naturally into $lang. Keep all meaning, names, numbers, links, and HTML/formatting tags intact. $CLEAN_OUTPUT_RULE"
            }

            EditorAiAction.TONE -> {
                val tone = targetTone.trim().ifBlank { "Santai" }
                "You are a senior blog editor. Rewrite the text below in its original language using a $tone tone while preserving all facts, meaning, and links. $CLEAN_OUTPUT_RULE"
            }

            EditorAiAction.CUSTOM -> {
                val cmd = extra.ifBlank { "Improve the clarity and readability of the text below." }
                "You are a helpful, experienced blog editor assistant. Follow this instruction carefully: $cmd\n\n$CLEAN_OUTPUT_RULE"
            }
        }

        return if (cleanSource.isEmpty()) {
            instruction + extraBlock
        } else {
            "$instruction$extraBlock\n\n---\n\nTEXT:\n\n$cleanSource"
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
