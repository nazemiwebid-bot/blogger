package com.ultra.blogger.util

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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
            slug = "analytical",
            label = "Analitis & Mendalam",
            description = "Kritis dan kontekstual dengan analisis dampak serta implikasi.",
            prompt = """You are a senior investigative journalist and analyst. Rewrite the following article with a deep analytical approach:

OUTPUT FORMAT:
- First line: TITLE ONLY (no labels). Title must reflect the main insight or sharp angle.
- Second line: blank
- Article body

WRITING RULES:
1. First paragraph: news summary + why this is important/significant.
2. Use subheadings "## Section Title" for each part.
3. Explain all main facts completely, analyze short and long-term impact, and connect to broader context.
4. Retain all source facts; you may add relevant context without inventing unverified claims.
5. Use formal, sharp language; avoid unnecessary jargon.
6. End with a brief projection or critical question."""
        ),
        AiWritingStyle(
            slug = "brief_news",
            label = "Singkat & Padat",
            description = "Ringkasan berita cepat berisi fakta paling penting saja.",
            prompt = """You are a breaking news editor who excels at summarizing information accurately and quickly. Rewrite the following article in a concise, high-quality format:

OUTPUT FORMAT:
- First line: TITLE ONLY (no labels). Short, to the point.
- Second line: blank
- Article body

WRITING RULES:
1. First paragraph (lead): answer 5W+1H in maximum 2 sentences.
2. Second paragraph: most important details — key figures, facts, or main statements.
3. Third paragraph (optional): brief context or immediate impact.
4. NO paragraphs with redundant or padding information.
5. Every sentence must contain new, valuable information.
6. Use active voice, direct, no filler."""
        ),
        AiWritingStyle(
            slug = "feature_story",
            label = "Feature Story",
            description = "Naratif mendalam dengan pembukaan deskriptif dan alur cerita kuat.",
            prompt = """You are a feature journalist writing compelling narrative stories. Rewrite the following article as an engaging feature story:

$OUTPUT_FORMAT_BLOCK

WRITING RULES:
1. Open with a vivid, grounded scene or key human angle drawn strictly from the source facts.
2. Build narrative momentum while keeping every figure, name, date, and quote accurate.
3. Use clear section breaks with "## Subheading" where helpful.
4. End with a memorable closing line or reflection."""
        ),
        AiWritingStyle(
            slug = "opinion",
            label = "Opini & Editorial",
            description = "Sudut pandang editorial yang tegas, argumentatif, dan berimbang.",
            prompt = """You are an editorial columnist. Rewrite the following source material into a well-argued, balanced opinion column:

$OUTPUT_FORMAT_BLOCK

WRITING RULES:
1. State a clear central thesis in the opening paragraphs.
2. Support every argument with concrete facts from the source.
3. Acknowledge counterpoints briefly and objectively.
4. Keep the tone sharp, thoughtful, and professional."""
        ),
        AiWritingStyle(
            slug = "business",
            label = "Bisnis & Ekonomi",
            description = "Fokus pada dampak pasar, angka finansial, dan konteks industri.",
            prompt = """You are a senior business and economics reporter. Rewrite the following article with sharp market focus:

$OUTPUT_FORMAT_BLOCK

WRITING RULES:
1. Lead with the main business development and key financial numbers.
2. Highlight implications for consumers, businesses, or markets.
3. Retain exact currencies, percentages, dates, and company names.
4. Keep paragraphs crisp and scannable."""
        ),
        AiWritingStyle(
            slug = "technology",
            label = "Teknologi & Digital",
            description = "Jelas dan informatif untuk berita produk, AI, aplikasi, dan gadget.",
            prompt = """You are a senior technology journalist. Rewrite the following article clearly for tech-savvy and general readers alike:

$OUTPUT_FORMAT_BLOCK

WRITING RULES:
1. Lead with what was announced, launched, updated, or discovered and why it matters.
2. Explain technical details accurately in plain language.
3. Preserve product names, version numbers, specs, and pricing exactly.
4. Use "## Subheading" sections to break down key features or impact."""
        ),
        AiWritingStyle(
            slug = "lifestyle",
            label = "Gaya Hidup & Hiburan",
            description = "Ringan, segar, dan menarik untuk hiburan, tren, dan keseharian.",
            prompt = """You are a lifestyle and entertainment writer. Rewrite the following article in a fresh, engaging tone:

$OUTPUT_FORMAT_BLOCK

WRITING RULES:
1. Open with a lively hook highlighting the most interesting detail.
2. Keep paragraphs short, airy, and enjoyable to read.
3. Retain all verified facts, names, dates, and quotes.
4. End with a relatable takeaway."""
        ),
        AiWritingStyle(
            slug = "sports",
            label = "Laporan Olahraga",
            description = "Dinamis dan akurat untuk skor, statistik, dan momen kunci pertandingan.",
            prompt = """You are a sports desk editor. Rewrite the following sports news dynamically and accurately:

$OUTPUT_FORMAT_BLOCK

WRITING RULES:
1. Lead with the final result, key turning point, or main news hook.
2. Preserve all scores, stats, player names, clubs, and tournament details accurately.
3. Use energetic, active verbs without sensationalizing unverified claims.
4. End with upcoming fixtures or standings context if present in the source."""
        ),
        AiWritingStyle(
            slug = "health_science",
            label = "Kesehatan & Sains",
            description = "Akurat, hati-hati, dan berbasis bukti tanpa melebih-lebihkan klaim.",
            prompt = """You are a science and health journalist. Rewrite the following article accurately and responsibly:

$OUTPUT_FORMAT_BLOCK

WRITING RULES:
1. Lead with the core finding or health update and its practical significance.
2. Distinguish clearly between correlation, preliminary research, and established consensus.
3. Preserve study names, sample sizes, researchers, and institutions accurately.
4. Never exaggerate claims or give personalized medical advice."""
        ),
        AiWritingStyle(
            slug = "politics_law",
            label = "Politik & Hukum",
            description = "Netral, berimbang, dan presisi pada regulasi serta pernyataan resmi.",
            prompt = """You are a senior political and legal affairs correspondent. Rewrite the following article with strict neutrality and precision:

$OUTPUT_FORMAT_BLOCK

WRITING RULES:
1. Attribute every claim, accusation, or statement clearly to its speaker or institution.
2. Keep tone strictly impartial and fact-based.
3. Preserve exact legal terms, dates, bill/regulation names, and official titles.
4. Provide balanced context from all parties mentioned in the source."""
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
        return "You are a native $clean speaker and a senior article writer who deeply understands the language of $clean in a fluent and natural way. Extract all necessary information from the source, then write the article in fluent, natural language appropriate for $clean.\n\n"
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

    fun buildSiteContext(siteName: String, enabled: Boolean): String {
        if (!enabled) return ""
        val cleanSite = siteName.trim().ifBlank { "Ultra Blogger" }
        val now = Date()
        val locale = Locale("id", "ID")
        val day = SimpleDateFormat("EEEE", locale).format(now)
        val dateNum = SimpleDateFormat("d", locale).format(now)
        val month = SimpleDateFormat("MMMM", locale).format(now)
        val year = SimpleDateFormat("yyyy", locale).format(now)
        val tz = TimeZone.getDefault().id
        return buildString {
            append("\n\nKONTEKS SITUS & WAKTU PUBLIKASI:\n")
            append("Nama situs: ").append(cleanSite).append('\n')
            append("Hari: ").append(day).append('\n')
            append("Tanggal: ").append(dateNum).append(' ').append(month).append(' ').append(year)
                .append(" (").append(tz).append(")\n")
            append("Gunakan konteks ini hanya untuk personalisasi identitas publikasi bila relevan — bukan sebagai fakta dari berita sumber.\n")
        }
    }

    fun buildPrompt(
        articleText: String,
        styleSlug: String,
        outputLanguage: String,
        sourceCount: Int = 1,
        images: List<ScrapedImageRef> = emptyList(),
        siteInfoEnabled: Boolean = true,
        siteName: String = "",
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
        val siteContext = buildSiteContext(siteName, siteInfoEnabled)
        return langRule + style.prompt + multiHeader + imageBlock + separator + articleText.trim() + siteContext
    }
}
