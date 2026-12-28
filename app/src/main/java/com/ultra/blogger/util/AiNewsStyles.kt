package com.ultra.blogger.util

import org.json.JSONArray
import org.json.JSONObject

data class AiWritingStyle(
    val slug: String,
    val label: String,
    val description: String,
    val prompt: String,
    val isCustom: Boolean = false,
    val role: String = "",
    val rules: String = ""
)

data class ScrapedImageRef(
    val src: String,
    val alt: String,
    val credit: String = "",
    val sourceUrl: String = ""
)

object AiNewsStyles {

    private const val OUTPUT_FORMAT_BLOCK = """OUTPUT FORMAT:
- First line: TITLE ONLY (no labels).
- Second line: blank
- Following paragraphs: article body"""

    val builtInStyles: List<AiWritingStyle> = listOf(
        AiWritingStyle(
            slug = "journalistic",
            label = "Jurnalistik",
            description = "Berita formal piramida terbalik, faktual, dan objektif (5W+1H).",
            prompt = """You are a senior editor at a leading national news publication. Rewrite the following article with these rules:

OUTPUT FORMAT:
- First line: TITLE ONLY (no labels). The title must be informative and contain the main keyword.
- Second line: blank
- Following paragraphs: article body

WRITING RULES:
1. Use inverted pyramid structure: most important information in the first paragraph (5W+1H).
2. Opening paragraph (lead) must answer: Who, What, When, Where, Why in 2-3 sentences.
3. Use formal language, active voice, direct and concise sentences.
4. No opinion, speculation, or emotional language. Stay neutral and objective.
5. Retain all facts, data, figures, names, and quotes from the source article.
6. End with a context or background paragraph."""
        ),
        AiWritingStyle(
            slug = "seo_friendly",
            label = "SEO-Friendly",
            description = "Terstruktur dengan subjudul ##, kata kunci alami, dan ramah pencarian.",
            prompt = """You are an expert SEO content writer. Rewrite the following article with full SEO optimization:

OUTPUT FORMAT:
- First line: SEO TITLE ONLY (no labels). Title must contain the main keyword upfront, 55-60 characters, compelling to click.
- Second line: blank
- Article body with headings

WRITING RULES:
1. Opening paragraph must contain the main keyword naturally within the first 150 words.
2. Use subheadings with format "## Subheading" for each section (minimum 3 subheadings).
3. Write short sentences (max 20 words), short paragraphs (3-4 sentences).
4. Include main keyword and variations naturally (keyword density 1-2%).
5. Use smooth transitions between paragraphs.
6. End with a relevant conclusion or call-to-action.
7. Retain all facts and data from the source."""
        ),
        AiWritingStyle(
            slug = "casual_blog",
            label = "Santai & Komunikatif",
            description = "Gaya blog hangat dan ringan, enak dibaca untuk audiens umum.",
            prompt = """You are a popular blogger with a warm, conversational writing style. Rewrite the following article so it feels like a conversation with a friend:

OUTPUT FORMAT:
- First line: TITLE ONLY (no labels). Title can be a question, a number, or a hook that sparks curiosity.
- Second line: blank
- Article body

WRITING RULES:
1. Address the reader directly (use "you", not formal pronouns).
2. Use everyday language that is proper but relaxed (no slang or juvenile expressions).
3. Start with a compelling hook: a question, a surprising fact, or a relatable scenario.
4. Use simple analogies to explain complex things.
5. Include natural transitions between paragraphs.
6. Retain all important facts from the source.
7. End with an engaging conclusion or a discussion question."""
        ),
        AiWritingStyle(
            slug = "editor_senior",
            label = "Editor Senior (Tulis Ulang)",
            description = "Tulis ulang berstruktur baru, kutipan maks. 1 per sumber, santai-aktif, plus opini & CTA.",
            prompt = """Kamu adalah editor senior di sebuah publikasi berita nasional terkemuka. Tulis ulang artikel berikut dengan aturan-aturan ini:

OUTPUT FORMAT:
- First line: ONLY THE TITLE (no label). The title must be informative and contain the main keyword.
- Second line: blank
- Following paragraphs: article content

WRITING RULES:
1. JANGAN ikuti urutan paragraf/penyampaian fakta dari artikel sumber.
2. Kutipan langsung narasumber boleh dipertahankan verbatim (karena itu fakta ucapan), MAKSIMAL 1 kutipan per sumber — sisanya rangkum jadi parafrasa tidak langsung, wajib menyebutkan media asal secara jelas.
3. Paragraf pembuka harus mengandung kata kunci utama secara natural dalam 150 kata pertama.
4. Gunakan subjudul "## Subjudul" (minimal 3), tapi judul subjudul harus mencerminkan pengelompokan tema BARU, bukan menerjemahkan header/alur sumber.
5. Pertahankan semua fakta, data, angka, nama, dan kutipan dari artikel sumber.
6. Gunakan bahasa santai, kalimat aktif, langsung, dan lengkap.
7. Kepadatan kata kunci 1-2%, transisi halus antar paragraf.
8. Akhiri dengan kesimpulan yang menyampaikan opini/analisis penulis (bukan cuma ringkasan ulang), tanpa subjudul lalu CTA ajakan berkomentar."""
        )
    )

    fun parseCustomStyles(jsonStr: String): List<AiWritingStyle> {
        if (jsonStr.isBlank() || jsonStr == "[]") return emptyList()
        return try {
            val arr = JSONArray(jsonStr)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val slug = obj.optString("slug").trim()
                    val label = obj.optString("label").trim()
                    val rules = obj.optString("rules").trim()
                    if (slug.isEmpty() || label.isEmpty() || rules.isEmpty()) continue
                    val role = obj.optString("role").trim()
                    val description = obj.optString("description").trim()
                    val prompt = buildCustomPrompt(role, rules)
                    add(
                        AiWritingStyle(
                            slug = slug,
                            label = label,
                            description = description.ifBlank { "Gaya tulis kustom." },
                            prompt = prompt,
                            isCustom = true,
                            role = role,
                            rules = rules
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializeCustomStyles(styles: List<AiWritingStyle>): String {
        val arr = JSONArray()
        styles.filter { it.isCustom }.forEach { style ->
            arr.put(
                JSONObject()
                    .put("slug", style.slug)
                    .put("label", style.label)
                    .put("description", style.description)
                    .put("role", style.role)
                    .put("rules", style.rules)
            )
        }
        return arr.toString()
    }

    fun buildCustomPrompt(role: String, rules: String): String {
        val roleBlock = role.trim().ifBlank {
            "You are a professional editor and article writer. Rewrite the following article with these rules:"
        }
        return "$roleBlock\n\n$OUTPUT_FORMAT_BLOCK\n\nWRITING RULES:\n${rules.trim()}"
    }

    fun allStyles(customStylesJson: String): List<AiWritingStyle> {
        return builtInStyles + parseCustomStyles(customStylesJson)
    }

    fun getBySlug(slug: String, customStylesJson: String = "[]"): AiWritingStyle {
        val all = allStyles(customStylesJson)
        return all.find { it.slug == slug } ?: builtInStyles.first()
    }

    fun buildLanguageInstruction(outputLanguage: String): String {
        val clean = outputLanguage.trim()
        if (clean.isEmpty() || clean.equals("auto", ignoreCase = true)) {
            return "LANGUAGE RULE: Detect the language of the source article and write your ENTIRE response in that SAME language. Do NOT translate — mirror the source language exactly.\n\n"
        }
        return "You are a native $clean speaker and a senior article writer who deeply understands the $clean language in a fluent and natural way. Extract all the necessary information from the source, then write a news article for a news website in $clean. Utilize your expertise as a senior news writer from $clean, ensuring the language used is completely fluent and natural to $clean.\n\n"
    }

    fun buildImageInstruction(images: List<ScrapedImageRef>): String {
        if (images.isEmpty()) return ""
        val lines = images.mapIndexed { idx, img ->
            val alt = img.alt.ifBlank { "(no description)" }
            "[${idx + 1}] $alt"
        }
        return "\n\nAVAILABLE IMAGES (each described by its original alt text below):\n" +
            lines.joinToString("\n") +
            "\n\nIf and only if an image is genuinely relevant to a specific point in the article, " +
            "insert the exact marker \"[[GAMBAR:N]]\" (replace N with the image number above) " +
            "alone on its own line, at the paragraph break where that image belongs. " +
            "Use each image number at most once. It is fine to use zero, some, or all of them — " +
            "never force an irrelevant image in. Never invent a number that is not listed above. " +
            "Do not add any caption or description text yourself — output only the bare marker."
    }

    fun buildPrompt(
        articleText: String,
        styleSlug: String,
        outputLanguage: String,
        sourceCount: Int = 1,
        images: List<ScrapedImageRef> = emptyList(),
        customStylesJson: String = "[]"
    ): String {
        val langRule = buildLanguageInstruction(outputLanguage)
        val style = getBySlug(styleSlug, customStylesJson)
        val multiHeader = if (sourceCount > 1) {
            "\n\nYou are given $sourceCount different source articles. Combine them into ONE comprehensive, cohesive article without mentioning the number of sources."
        } else {
            ""
        }
        val imageBlock = buildImageInstruction(images)
        val separator = if (sourceCount > 1) {
            "\n\n---\n\nSOURCE ARTICLES:\n\n"
        } else {
            "\n\n---\n\nSOURCE ARTICLE:\n\n"
        }
        return langRule + style.prompt + multiHeader + imageBlock + separator + articleText.trim()
    }
}
