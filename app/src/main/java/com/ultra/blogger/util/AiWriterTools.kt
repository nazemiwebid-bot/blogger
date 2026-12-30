package com.ultra.blogger.util

import org.json.JSONObject

data class AiTopicSuggestion(
    val title: String,
    val hook: String = ""
)

data class AiKeywordSuggestion(
    val keyword: String,
    val intent: String = ""
)

data class AiWriterRequest(
    val topic: String,
    val keyword: String = "",
    val audience: String = "",
    val tone: String = "Edukatif dan jelas",
    val goal: String = "Mengedukasi pembaca",
    val pov: String = "Orang pertama jamak: kita",
    val formality: String = "Santai",
    val length: String = "1000-1400 kata",
    val language: String = "Indonesia",
    val structure: String = "Artikel lengkap dengan pembuka, pembahasan inti, dan penutup",
    val cta: String = "Sertakan ajakan bertindak (CTA) yang halus dan relevan",
    val examples: String = "Ya, sertakan contoh nyata",
    val instruction: String = ""
)

object AiWriterTools {

    const val DEFAULT_TONE = "Edukatif dan jelas"
    const val DEFAULT_GOAL = "Mengedukasi pembaca"
    const val DEFAULT_POV = "Orang pertama jamak: kita"
    const val DEFAULT_FORMALITY = "Santai"
    const val DEFAULT_LENGTH = "1000-1400 kata"
    const val DEFAULT_STRUCTURE = "Artikel lengkap dengan pembuka, pembahasan inti, dan penutup"
    const val DEFAULT_CTA = "Sertakan ajakan bertindak (CTA) yang halus dan relevan"
    const val DEFAULT_EXAMPLES = "Ya, sertakan contoh nyata"

    val tones: List<Pair<String, String>> = listOf(
        "Edukatif dan jelas" to "Edukatif dan jelas",
        "Netral dan objektif" to "Netral dan objektif",
        "Ringkas dan langsung ke inti" to "Ringkas dan to the point",
        "Naratif dan imersi" to "Naratif dan imersi",
        "Santai, akrab, dan ringan" to "Santai, akrab, dan ringan",
        "Hangat dan personal" to "Hangat dan personal",
        "Empatik dan suportif" to "Empatik dan suportif",
        "Profesional dan tepercaya" to "Profesional dan tepercaya",
        "Formal dan korporat" to "Formal dan korporat",
        "Akademik dan ilmiah" to "Akademik dan ilmiah",
        "Jurnalistik dan faktual" to "Jurnalistik dan faktual",
        "Persuasif dan meyakinkan" to "Persuasif dan meyakinkan",
        "Hard-selling dan agresif" to "Hard-selling dan agresif",
        "Soft-selling dan natural" to "Soft-selling dan natural",
        "FOMO dan urgensi tinggi" to "FOMO dan urgensi tinggi",
        "Enerjik dan dinamis" to "Enerjik dan dinamis",
        "Inspiratif dan motivatif" to "Inspiratif dan motivatif",
        "Optimistis dan uplifting" to "Optimistis dan uplifting",
        "Lucu, cerdas, dan playful" to "Lucu, cerdas, dan playful",
        "Sarkastik dan witty" to "Sarkastik dan witty",
        "Santai ala Gen-Z" to "Santai ala Gen-Z",
        "Elegan dan premium" to "Elegan dan premium",
        "Teknikal dan presisi" to "Teknikal dan presisi",
        "SEO-friendly dan natural" to "SEO-friendly dan natural"
    )

    val goals: List<String> = listOf(
        "Mengedukasi pembaca",
        "Menyampaikan berita atau fakta terkini",
        "Menjawab pertanyaan umum pembaca",
        "Memberi panduan langkah demi langkah",
        "Membandingkan produk, layanan, atau konsep",
        "Meningkatkan minat baca dan durasi kunjungan",
        "Menghibur pembaca",
        "Memancing diskusi dan komentar",
        "Menginspirasi dan memotivasi pembaca",
        "Membangun kesadaran merek dan kepercayaan",
        "Mendorong tindakan (klik, daftar, beli)",
        "Membantu keputusan pembelian",
        "Meningkatkan peringkat SEO dan traffic organik",
        "Membangun otoritas dan thought leadership"
    )

    val povOptions: List<String> = listOf(
        "Orang pertama jamak: kita",
        "Orang pertama tunggal: saya",
        "Orang kedua: Anda",
        "Orang ketiga netral"
    )

    val formalityOptions: List<String> = listOf(
        "Santai",
        "Santai dan ramah",
        "Seimbang antara santai dan profesional",
        "Formal dan profesional",
        "Korporat dan rapi"
    )

    val structureOptions: List<String> = listOf(
        "Artikel lengkap dengan pembuka, pembahasan inti, dan penutup",
        "Panduan langkah demi langkah",
        "Daftar poin (listicle) yang ringkas dan tajam",
        "Artikel dengan hook cepat dan gaya dinamis",
        "Artikel feature naratif yang mengalir"
    )

    val ctaOptions: List<String> = listOf(
        "Sertakan ajakan bertindak (CTA) yang halus dan relevan",
        "Sertakan ajakan bertindak (CTA) yang kuat dan persuasif",
        "Ajak pembaca membaca artikel relevan lainnya (cross-link)",
        "Tidak perlu CTA"
    )

    val exampleOptions: List<String> = listOf(
        "Ya, sertakan contoh nyata",
        "Tidak perlu contoh"
    )

    val lengths: List<String> = listOf(
        "150-300 kata",
        "500-700 kata",
        "700-900 kata",
        "800-1200 kata",
        "1000-1400 kata",
        "1500-2000 kata",
        "2000-2500 kata",
        "2500-3000 kata"
    )

    val DEFAULT_PROMPT_TEMPLATE: String = """Tulis konten HTML yang siap ditempel ke Blogger.
Anda adalah orang asli {bahasa} dan penutur asli bahasa {bahasa} sekaligus penulis profesional senior yang menguasai bahasa {bahasa} secara fasih dan alami. Tulis SELURUH artikel sepenuhnya dalam bahasa {bahasa} dengan gaya yang luwes, natural, dan idiomatis — jangan kaku, terasa seperti robot, atau terdengar seperti terjemahan harfiah.
Topik utama: {topik}
Kata kunci utama: {kata_kunci}
Target pembaca: {audiens}
Tujuan konten: {tujuan}
Nada tulisan: {nada}
Sudut pandang: {sudut_pandang}
Tingkat formalitas: {formalitas}
Target panjang: {panjang}
Bahasa output: {bahasa}
Format penulisan: {format}
CTA (ajakan bertindak): {cta}
Contoh praktis: {contoh}

Tugas: tulis artikel lengkap dengan panjang sekitar {panjang}.
Struktur wajib:
  • Pembuka (hook kuat 2-3 kalimat + gambaran singkat isi artikel)
  • Minimal 4 bagian utama H2, gunakan sub-topik H3 sesuai kebutuhan
  • Bagian penutup berisi rangkuman dan CTA yang natural
Kepadatan kata kunci: sekitar 1-2% dari total kata, tersebar secara alami di H2, paragraf pertama, dan penutup.

Aturan penting:
- kembalikan HANYA HTML, tanpa markdown, tanpa blok kode (```html), dan tanpa penjelasan tambahan
- gunakan tag berikut: <h2>, <h3>, <p>, <ul>, <ol>, <li>, <strong>, <em>, <blockquote>, <br>
- jangan buat tag H1 — judul artikel dikelola oleh Blogger
- hindari pengulangan dan kalimat yang terasa seperti robot
- jangan sertakan tag <html>, <head>, atau <body>
- jangan beri judul H2 generik seperti "Pendahuluan", "Kesimpulan", atau "Ringkasan" — gunakan subjudul bernomor dan deskriptif"""

    fun buildPrompt(req: AiWriterRequest, customTemplate: String = ""): String {
        val lang = req.language.trim().ifBlank { "Indonesia" }
        val topic = req.topic.trim()
        val keyword = req.keyword.trim().ifBlank { "tidak ditentukan" }
        val audience = req.audience.trim().ifBlank { "umum" }
        val tone = req.tone.trim().ifBlank { "Edukatif dan jelas" }
        val length = req.length.trim().ifBlank { "1000-1400 kata" }
        val template = customTemplate.trim().ifBlank { DEFAULT_PROMPT_TEMPLATE }

        return template
            .replace("{bahasa}", lang)
            .replace("{topik}", topic)
            .replace("{kata_kunci}", keyword)
            .replace("{audiens}", audience)
            .replace("{tujuan}", req.goal)
            .replace("{nada}", tone)
            .replace("{sudut_pandang}", req.pov)
            .replace("{formalitas}", req.formality)
            .replace("{panjang}", length)
            .replace("{format}", req.structure)
            .replace("{cta}", req.cta)
            .replace("{contoh}", req.examples)
    }

    fun buildTopicSuggestionsPrompt(
        keyword: String,
        language: String = "Indonesia",
        goal: String = ""
    ): String {
        val kw = keyword.trim()
        val lang = language.trim().ifBlank { "Indonesia" }
        val lines = mutableListOf(
            "Anda adalah ahli strategi konten berpengalaman. Buat tepat 10 saran topik artikel yang menarik.",
            "",
            "Kata kunci utama: $kw",
            "Bahasa output: $lang"
        )
        if (goal.trim().isNotEmpty()) {
            lines.add("Tujuan konten: ${goal.trim()}")
        }
        lines.add("")
        lines.add("Aturan:")
        lines.add("- Setiap topik harus memuat kata kunci secara alami")
        lines.add("- Variasikan format: panduan/cara, daftar (listicle), pertanyaan, perbandingan, tips, dan ulasan")
        lines.add("- Judul harus spesifik dan menarik diklik, bukan clickbait murahan")
        lines.add("- Sertakan hook singkat (maksimal 15 kata) untuk setiap topik")
        lines.add("- Kembalikan HANYA JSON yang valid, tanpa pengantar dan tanpa blok kode (```json):")
        lines.add("{\"topics\":[{\"title\":\"...\",\"hook\":\"...\"}]}")
        lines.add("- Array topics harus berisi tepat 10 objek.")
        return lines.joinToString("\n")
    }

    fun buildKeywordSuggestionsPrompt(
        keyword: String,
        language: String = "Indonesia"
    ): String {
        val kw = keyword.trim()
        val lang = language.trim().ifBlank { "Indonesia" }
        val lines = listOf(
            "Anda adalah peneliti kata kunci SEO berpengalaman. Buat tepat 10 saran kata kunci ekor panjang (long-tail keyword).",
            "",
            "Kata kunci utama: $kw",
            "Bahasa output: $lang",
            "",
            "Aturan:",
            "- Setiap kata kunci ekor panjang terdiri dari 3-7 kata yang diturunkan dari kata kunci utama",
            "- Mencerminkan cara pengguna asli mengetik di mesin pencari (gaya percakapan atau pertanyaan spesifik)",
            "- Variasikan niat pencarian (search intent): informasional, panduan/cara, transaksional, perbandingan, lokal",
            "- Sertakan label intent singkat untuk setiap kata kunci",
            "- Kembalikan HANYA JSON yang valid, tanpa pengantar dan tanpa blok kode (```json):",
            "{\"longtail\":[{\"keyword\":\"...\",\"intent\":\"...\"}]}",
            "- Array longtail harus berisi tepat 10 objek."
        )
        return lines.joinToString("\n")
    }

    private fun stripCodeFences(raw: String): String {
        return raw.trim()
            .replace(Regex("""^```(?:json)?\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*```$"""), "")
            .trim()
    }

    fun parseTopicSuggestions(raw: String): List<AiTopicSuggestion> {
        val cleaned = stripCodeFences(raw)
        val jsonText = cleaned.indexOf('{').takeIf { it >= 0 }?.let { start ->
            val end = cleaned.lastIndexOf('}')
            if (end > start) cleaned.substring(start, end + 1) else cleaned
        } ?: cleaned
        val arr = try {
            JSONObject(jsonText).optJSONArray("topics")
        } catch (_: Exception) {
            null
        } ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                if (title.isEmpty()) continue
                add(AiTopicSuggestion(title = title, hook = obj.optString("hook").trim()))
            }
        }
    }

    fun parseKeywordSuggestions(raw: String): List<AiKeywordSuggestion> {
        val cleaned = stripCodeFences(raw)
        val jsonText = cleaned.indexOf('{').takeIf { it >= 0 }?.let { start ->
            val end = cleaned.lastIndexOf('}')
            if (end > start) cleaned.substring(start, end + 1) else cleaned
        } ?: cleaned
        val arr = try {
            JSONObject(jsonText).optJSONArray("longtail")
        } catch (_: Exception) {
            null
        } ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val kw = obj.optString("keyword").trim()
                if (kw.isEmpty()) continue
                add(AiKeywordSuggestion(keyword = kw, intent = obj.optString("intent").trim()))
            }
        }
    }
}
