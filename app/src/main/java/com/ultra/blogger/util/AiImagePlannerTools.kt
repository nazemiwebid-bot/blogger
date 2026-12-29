package com.ultra.blogger.util

import org.json.JSONObject

enum class AiImageModule(val id: String, val label: String) {
    BOTH("both", "Featured + H2"),
    FEATURED("featured", "Featured saja"),
    H2("h2", "H2 saja")
}

data class AiImagePlacement(
    val h2Heading: String,
    val h2Index: Int,
    val altText: String,
    val caption: String,
    val imagePrompt: String
)

data class AiImagePlanResult(
    val featuredAlt: String = "",
    val featuredCaption: String = "",
    val featuredPrompt: String = "",
    val placements: List<AiImagePlacement> = emptyList(),
    val usedPrompt: String = ""
) {
    val hasFeatured: Boolean
        get() = featuredPrompt.isNotBlank() || featuredAlt.isNotBlank() || featuredCaption.isNotBlank()

    fun toCopyableText(): String = buildString {
        if (hasFeatured) {
            appendLine("=== GAMBAR UNGGULAN (FEATURED) ===")
            if (featuredPrompt.isNotBlank()) appendLine("Prompt AI: $featuredPrompt")
            if (featuredAlt.isNotBlank()) appendLine("Alt Text: $featuredAlt")
            if (featuredCaption.isNotBlank()) appendLine("Caption: $featuredCaption")
            appendLine()
        }
        placements.forEachIndexed { idx, p ->
            val num = if (p.h2Index > 0) p.h2Index else idx + 1
            appendLine("=== H2 #$num: ${p.h2Heading} ===")
            if (p.imagePrompt.isNotBlank()) appendLine("Prompt AI: ${p.imagePrompt}")
            if (p.altText.isNotBlank()) appendLine("Alt Text: ${p.altText}")
            if (p.caption.isNotBlank()) appendLine("Caption: ${p.caption}")
            appendLine()
        }
    }.trim()
}

object AiImagePlannerTools {
    val maxImageOptions: List<Int> = listOf(3, 5, 8, 10)

    fun buildPrompt(
        title: String,
        content: String,
        module: AiImageModule = AiImageModule.BOTH,
        maxImages: Int = 5,
        language: String = "Indonesia"
    ): String {
        val cleanTitle = title.trim()
        val cleanContent = content.trim()
        val lang = language.trim().ifBlank { "Indonesia" }
        val limit = maxImages.coerceIn(1, 15)

        val jsonParts = mutableListOf<String>()
        if (module == AiImageModule.FEATURED || module == AiImageModule.BOTH) {
            jsonParts.add(
                """  "featured_image_alt": "Alt text 5-8 kata dalam bahasa $lang yang memuat topik/kata kunci utama secara spesifik",
  "featured_image_caption": "Caption 1 kalimat dalam bahasa $lang yang menjelaskan konteks gambar unggulan terhadap artikel",
  "featured_image_prompt": "Deskripsi gambar fotorealistis 15-25 kata DALAM BAHASA INGGRIS untuk generator gambar AI: subjek spesifik, gaya visual, pencahayaan, latar belakang, kualitas tinggi${'"'}"""
            )
        }
        if (module == AiImageModule.H2 || module == AiImageModule.BOTH) {
            jsonParts.add(
                """  "image_placements": [
    {
      "h2_heading": "SALINAN PERSIS TEKS H2 dari artikel",
      "h2_index": 1,
      "alt_text": "Alt text 5-8 kata dalam bahasa $lang yang relevan dengan isi subjudul H2 ini",
      "caption": "Caption 1 kalimat dalam bahasa $lang yang menjelaskan konteks gambar dan kaitannya dengan H2 ini",
      "image_prompt": "Deskripsi gambar fotorealistis 15-25 kata DALAM BAHASA INGGRIS untuk generator gambar AI: subjek spesifik, gaya visual, pencahayaan, latar belakang"
    }
  ] /* Buat untuk SETIAP H2 di dalam artikel secara berurutan dari atas ke bawah, maksimal $limit item */"""
            )
        }

        return buildString {
            appendLine("Anda adalah spesialis konten visual & SEO kelas dunia.")
            appendLine("ATURAN MUTLAK:")
            appendLine("1. Output HARUS berupa 100% JSON murni yang valid.")
            appendLine("2. JANGAN gunakan format markdown (tanpa ```json atau semacamnya).")
            appendLine("3. JANGAN tambahkan teks penjelasan di luar tanda kurung kurawal { }.")
            appendLine("4. Tulis alt_text dan caption dalam bahasa $lang yang alami, fasih, dan idiomatis — bukan terjemahan kaku.")
            appendLine("5. Khusus field featured_image_prompt dan image_prompt, WAJIB ditulis DALAM BAHASA INGGRIS agar optimal untuk generator gambar AI (Imagen, Midjourney, Flux, dll.).")
            appendLine()
            appendLine("ARTIKEL:")
            appendLine("JUDUL: ${cleanTitle.ifBlank { "(Belum ada judul)" }}")
            appendLine("ISI:")
            appendLine(cleanContent.ifBlank { "(Belum ada isi artikel — buat berdasarkan judul saja)" })
            appendLine()
            appendLine("TUGAS: Hasilkan JSON valid dengan struktur berikut:")
            appendLine("{")
            appendLine(jsonParts.joinToString(",\n"))
            append("}")
        }
    }

    private fun stripCodeFences(raw: String): String {
        return raw.trim()
            .replace(Regex("""^```(?:json)?\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*```$"""), "")
            .trim()
    }

    fun parseResult(raw: String, usedPrompt: String): AiImagePlanResult? {
        val cleaned = stripCodeFences(raw)
        val jsonText = cleaned.indexOf('{').takeIf { it >= 0 }?.let { start ->
            val end = cleaned.lastIndexOf('}')
            if (end > start) cleaned.substring(start, end + 1) else cleaned
        } ?: cleaned

        val obj = try {
            JSONObject(jsonText)
        } catch (_: Exception) {
            return null
        }

        val featuredAlt = obj.optString("featured_image_alt").trim()
        val featuredCaption = obj.optString("featured_image_caption").trim()
        val featuredPrompt = obj.optString("featured_image_prompt").trim()

        val placements = buildList {
            val arr = obj.optJSONArray("image_placements")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val heading = item.optString("h2_heading").trim()
                    val prompt = item.optString("image_prompt").trim()
                    val alt = item.optString("alt_text").trim()
                    val caption = item.optString("caption").trim()
                    if (heading.isEmpty() && prompt.isEmpty() && alt.isEmpty()) continue
                    add(
                        AiImagePlacement(
                            h2Heading = heading,
                            h2Index = item.optInt("h2_index", i + 1),
                            altText = alt,
                            caption = caption,
                            imagePrompt = prompt
                        )
                    )
                }
            }
        }

        if (featuredAlt.isEmpty() && featuredCaption.isEmpty() && featuredPrompt.isEmpty() && placements.isEmpty()) {
            return null
        }

        return AiImagePlanResult(
            featuredAlt = featuredAlt,
            featuredCaption = featuredCaption,
            featuredPrompt = featuredPrompt,
            placements = placements,
            usedPrompt = usedPrompt
        )
    }

    /**
     * Menghasilkan blok HTML gambar standar Blogger:
     * - Menggunakan class="separator" agar Blogger otomatis mengenali gambar pertama
     *   sebagai thumbnail postingan / OpenGraph image.
     * - Menggunakan class="tr-caption" + <figure>/<figcaption> untuk caption rapi
     *   yang responsif di semua tema Blogger modern.
     */
    fun buildBloggerImageHtml(
        imageUrl: String,
        altText: String = "",
        caption: String = ""
    ): String {
        val safeUrl = HtmlFormatter.sanitizeUrl(imageUrl.trim()) ?: return ""
        val escapedUrl = HtmlFormatter.escapeAttribute(safeUrl)
        val cleanAlt = HtmlFormatter.escapeAttribute(altText.trim())
        val cleanCaption = caption.trim()
        val imgTag = """<img src="$escapedUrl" alt="$cleanAlt" title="$cleanAlt" loading="lazy" border="0" style="max-width: 100%; height: auto; border-radius: 8px;" />"""
        val linkTag = """<a href="$escapedUrl" style="display: inline-block; max-width: 100%;">$imgTag</a>"""

        return if (cleanCaption.isNotEmpty()) {
            val escapedCaption = HtmlFormatter.escapeHtml(cleanCaption)
            """<div class="separator" style="clear: both; text-align: center;">
  <figure style="margin: 16px auto; max-width: 100%;">
    $linkTag
    <figcaption class="tr-caption" style="font-size: 0.9em; color: #5f6368; margin-top: 6px; font-style: italic; text-align: center;">$escapedCaption</figcaption>
  </figure>
</div>"""
        } else {
            """<div class="separator" style="clear: both; text-align: center;">
  $linkTag
</div>"""
        }
    }

    /**
     * Menyisipkan gambar unggulan di awal postingan dan gambar per-H2 tepat setelah
     * tag </h2> yang cocok. Jika H2 tidak ditemukan, gambar diletakkan di bagian akhir
     * agar tidak hilang.
     */
    fun insertImagesIntoContent(
        content: String,
        isHtmlMode: Boolean,
        featuredUrl: String?,
        featuredAlt: String,
        featuredCaption: String,
        placements: List<AiImagePlacement>,
        placementUrls: Map<Int, String>
    ): String {
        var html = if (content.isBlank()) {
            ""
        } else if (!isHtmlMode && !HtmlFormatter.containsHtmlTags(content)) {
            HtmlFormatter.plainTextToHtml(content)
        } else {
            content
        }

        val h2Regex = Regex("""<h2\b[^>]*>(.*?)</h2>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val tagStripRegex = Regex("""<[^>]+>""")
        val wsRegex = Regex("""\s+""")
        fun normalizeHeading(raw: String): String =
            tagStripRegex.replace(raw, " ")
                .replace(wsRegex, " ")
                .trim()
                .lowercase()

        // Sisipkan gambar H2 dari belakang ke depan atau via pencocokan teks unik
        val unmatchedBlocks = mutableListOf<String>()
        placements.forEachIndexed { idx, p ->
            val url = placementUrls[idx]?.trim().orEmpty()
            if (url.isEmpty()) return@forEachIndexed
            val block = buildBloggerImageHtml(url, p.altText, p.caption)
            if (block.isEmpty()) return@forEachIndexed

            val targetNorm = normalizeHeading(p.h2Heading)
            val allMatches = h2Regex.findAll(html).toList()
            val chosen = allMatches.firstOrNull { m ->
                targetNorm.isNotEmpty() && normalizeHeading(m.groupValues[1]) == targetNorm
            } ?: allMatches.firstOrNull { m ->
                val norm = normalizeHeading(m.groupValues[1])
                targetNorm.isNotEmpty() && (norm.contains(targetNorm) || targetNorm.contains(norm))
            } ?: if (p.h2Index in 1..allMatches.size) {
                allMatches[p.h2Index - 1]
            } else {
                null
            }

            if (chosen != null) {
                val insertPos = chosen.range.last + 1
                html = html.substring(0, insertPos) + "\n" + block + "\n" + html.substring(insertPos)
            } else {
                unmatchedBlocks.add(block)
            }
        }

        if (unmatchedBlocks.isNotEmpty()) {
            val extra = unmatchedBlocks.joinToString("\n\n")
            html = if (html.isBlank()) extra else "$html\n\n$extra"
        }

        val cleanFeaturedUrl = featuredUrl?.trim().orEmpty()
        if (cleanFeaturedUrl.isNotEmpty()) {
            val featuredBlock = buildBloggerImageHtml(cleanFeaturedUrl, featuredAlt, featuredCaption)
            if (featuredBlock.isNotEmpty()) {
                html = if (html.isBlank()) featuredBlock else "$featuredBlock\n\n$html"
            }
        }

        return html
    }
}
