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

enum class AiWriterOutputType(val id: String, val label: String) {
    ARTICLE("article", "Artikel"),
    OUTLINE("outline", "Outline")
}

data class AiWriterPreset(
    val key: String,
    val label: String,
    val tone: String,
    val goal: String,
    val pov: String,
    val formality: String,
    val length: String,
    val structure: String,
    val cta: String,
    val examples: String,
    val contentType: String,
    val instruction: String
)

data class AiWriterRequest(
    val topic: String,
    val keyword: String = "",
    val audience: String = "",
    val presetLabel: String = "Kustom",
    val tone: String = "Edukatif dan jelas",
    val goal: String = "Mengedukasi pembaca",
    val pov: String = "Orang pertama jamak: kita",
    val formality: String = "Santai dan ramah",
    val length: String = "1000-1400 kata",
    val language: String = "Indonesia",
    val structure: String = "Artikel lengkap dengan pembuka, pembahasan inti, dan penutup",
    val cta: String = "Sertakan ajakan bertindak (CTA) yang halus dan relevan",
    val examples: String = "Ya, sertakan contoh nyata",
    val contentType: String = "Umum",
    val instruction: String = "",
    val outputType: AiWriterOutputType = AiWriterOutputType.ARTICLE
)

object AiWriterTools {

    val presets: List<AiWriterPreset> = listOf(
        AiWriterPreset(
            key = "custom",
            label = "Kustom",
            tone = "Edukatif dan jelas",
            goal = "Mengedukasi pembaca",
            pov = "Orang pertama jamak: kita",
            formality = "Santai dan ramah",
            length = "1000-1400 kata",
            structure = "Artikel lengkap dengan pembuka, pembahasan inti, dan penutup",
            cta = "Sertakan ajakan bertindak (CTA) yang halus dan relevan",
            examples = "Ya, sertakan contoh nyata",
            contentType = "Umum",
            instruction = ""
        ),
        AiWriterPreset(
            key = "entertainment",
            label = "Artikel Hiburan",
            tone = "Enerjik dan dinamis",
            goal = "Menghibur pembaca",
            pov = "Orang ketiga netral",
            formality = "Santai dan ramah",
            length = "800-1200 kata",
            structure = "Artikel hiburan dengan pembuka yang kuat, cerita inti, sorotan fakta menarik, dan penutup yang memikat",
            cta = "Sertakan ajakan bertindak (CTA) yang halus dan relevan",
            examples = "Ya, sertakan contoh nyata",
            contentType = "Hiburan",
            instruction = "Tulis seperti redaksi hiburan online: pembuka cepat, bahasa yang mengalir, tetap akurat, dan mudah dipindai."
        ),
        AiWriterPreset(
            key = "product_review",
            label = "Review Produk",
            tone = "Netral dan objektif",
            goal = "Membantu keputusan pembelian",
            pov = "Orang ketiga netral",
            formality = "Seimbang antara santai dan profesional",
            length = "700-900 kata",
            structure = "Ulasan produk berisi pengantar, spesifikasi, kelebihan, kekurangan, siapa yang cocok, dan kesimpulan",
            cta = "Sertakan ajakan bertindak (CTA) yang kuat dan persuasif",
            examples = "Ya, sertakan contoh nyata",
            contentType = "Review Produk",
            instruction = "Bahas kelebihan dan kekurangan secara seimbang. Sertakan penilaian praktis, hindari klaim berlebihan."
        ),
        AiWriterPreset(
            key = "blog_casual",
            label = "Blog Santai",
            tone = "Santai, akrab, dan ringan",
            goal = "Meningkatkan minat baca dan durasi kunjungan",
            pov = "Orang pertama jamak: kita",
            formality = "Santai dan ramah",
            length = "1000-1400 kata",
            structure = "Artikel blog yang mengalir dengan pembuka menarik, isi ringan, contoh sederhana, dan penutup akrab",
            cta = "Sertakan ajakan bertindak (CTA) yang halus dan relevan",
            examples = "Ya, sertakan contoh nyata",
            contentType = "Gaya Hidup",
            instruction = "Gunakan bahasa yang akrab, langsung ke inti, dan enak dibaca."
        ),
        AiWriterPreset(
            key = "landing_page",
            label = "Landing Page",
            tone = "Persuasif dan meyakinkan",
            goal = "Mendorong tindakan (klik, daftar, beli)",
            pov = "Orang kedua: Anda",
            formality = "Formal dan profesional",
            length = "700-900 kata",
            structure = "Copy landing page dengan tajuk utama, masalah-solusi, manfaat, bukti sosial, penawaran, dan CTA",
            cta = "Sertakan ajakan bertindak (CTA) yang kuat dan persuasif",
            examples = "Ya, sertakan contoh nyata",
            contentType = "Landing Page",
            instruction = "Tulis dengan pola problem-agitate-solve, tonjolkan manfaat utama."
        ),
        AiWriterPreset(
            key = "seo_edu",
            label = "Edukasi SEO",
            tone = "Edukatif dan jelas",
            goal = "Mengedukasi pembaca",
            pov = "Orang kedua: Anda",
            formality = "Seimbang antara santai dan profesional",
            length = "1000-1400 kata",
            structure = "Artikel edukatif dengan H2/H3, definisi, langkah-langkah, contoh, daftar poin, dan penutup",
            cta = "Sertakan ajakan bertindak (CTA) yang halus dan relevan",
            examples = "Ya, sertakan contoh nyata",
            contentType = "Edukasi / SEO",
            instruction = "Fokus pada keterbacaan, alur logis, dan kejelasan konsep."
        ),
        AiWriterPreset(
            key = "news",
            label = "Artikel Berita",
            tone = "Jurnalistik dan faktual",
            goal = "Menyampaikan berita atau fakta terkini",
            pov = "Orang ketiga netral",
            formality = "Formal dan profesional",
            length = "500-700 kata",
            structure = "Artikel berita dengan lead kuat (5W1H), isi berita, dan penutup",
            cta = "Tidak perlu CTA",
            examples = "Tidak perlu contoh",
            contentType = "Berita / Isu Terkini",
            instruction = "Gunakan piramida terbalik: lead ringkas yang menjawab 5W1H, lalu detail pendukung."
        ),
        AiWriterPreset(
            key = "press_release",
            label = "Press Release",
            tone = "Formal dan korporat",
            goal = "Membangun kesadaran merek dan kepercayaan",
            pov = "Orang ketiga netral",
            formality = "Formal dan profesional",
            length = "500-700 kata",
            structure = "Siaran pers dengan judul, tanggal & kota, lead 5W1H, rincian, kutipan narasumber, dan profil singkat perusahaan",
            cta = "Tidak perlu CTA",
            examples = "Tidak perlu contoh",
            contentType = "Press Release",
            instruction = "Tulis dalam format siaran pers resmi. Sertakan [KUTIPAN NARASUMBER] dan [KONTAK MEDIA] jika tidak diberikan."
        ),
        AiWriterPreset(
            key = "social_caption",
            label = "Caption Sosmed",
            tone = "Lucu, cerdas, dan playful",
            goal = "Memancing diskusi dan komentar",
            pov = "Orang kedua: Anda",
            formality = "Santai dan ramah",
            length = "150-300 kata",
            structure = "Caption singkat dengan hook pembuka, pesan inti, dan CTA singkat",
            cta = "Sertakan ajakan bertindak (CTA) yang kuat dan persuasif",
            examples = "Ya, sertakan contoh nyata",
            contentType = "Media Sosial",
            instruction = "Buat 3 variasi caption: (1) Formal, (2) Santai, (3) Energik. Setiap caption diakhiri 5-8 hashtag relevan."
        )
    )

    val tones: List<Pair<String, String>> = listOf(
        "Edukatif dan jelas" to "Edukatif dan jelas",
        "Netral dan objektif" to "Netral dan objektif",
        "Ringkas dan langsung ke inti" to "Ringkas & to the point",
        "Naratif dan imersi" to "Naratif dan imersi",
        "Santai, akrab, dan ringan" to "Santai, akrab, dan ringan",
        "Hangat dan personal" to "Hangat dan personal",
        "Profesional dan tepercaya" to "Profesional dan tepercaya",
        "Formal dan korporat" to "Formal dan korporat",
        "Jurnalistik dan faktual" to "Jurnalistik dan faktual",
        "Persuasif dan meyakinkan" to "Persuasif dan meyakinkan",
        "Soft-selling dan natural" to "Soft-selling dan natural",
        "Enerjik dan dinamis" to "Enerjik dan dinamis",
        "Inspiratif dan motivatif" to "Inspiratif dan motivatif",
        "Lucu, cerdas, dan playful" to "Lucu, cerdas, dan playful",
        "Teknikal dan presisi" to "Teknikal dan presisi",
        "SEO-friendly dan natural" to "SEO-friendly dan natural"
    )

    val contentTypes: List<String> = listOf(
        "Umum", "Hiburan", "Berita / Isu Terkini", "Gaya Hidup", "Teknologi",
        "Bisnis", "Keuangan", "Kesehatan", "Wisata", "Kuliner", "Olahraga",
        "Review Produk", "Edukasi / SEO", "Landing Page", "Press Release", "Media Sosial"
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

    fun buildPrompt(req: AiWriterRequest): String {
        val lang = req.language.trim().ifBlank { "Indonesia" }
        val topic = req.topic.trim()
        val keyword = req.keyword.trim().ifBlank { "tidak ditentukan" }
        val audience = req.audience.trim().ifBlank { "umum" }
        val tone = req.tone.trim().ifBlank { "Edukatif dan jelas" }
        val length = req.length.trim().ifBlank { "1000-1400 kata" }

        val lines = mutableListOf(
            "Tulis konten HTML yang siap ditempel ke Blogger.",
            "Anda adalah penutur asli bahasa $lang sekaligus penulis profesional senior yang menguasai bahasa $lang secara fasih dan alami. Tulis SELURUH artikel sepenuhnya dalam bahasa $lang dengan gaya yang luwes, natural, dan idiomatis — jangan kaku, terasa seperti robot, atau terdengar seperti terjemahan harfiah.",
            "Topik utama: $topic",
            "Kata kunci utama: $keyword",
            "Target pembaca: $audience",
            "Tujuan konten: ${req.goal}",
            "Jenis konten: ${req.contentType}",
            "Nada tulisan: $tone",
            "Sudut pandang: ${req.pov}",
            "Tingkat formalitas: ${req.formality}",
            "Target panjang: $length",
            "Bahasa output: $lang",
            "Format penulisan: ${req.structure}",
            "Preset gaya: ${req.presetLabel}",
            "CTA (ajakan bertindak): ${req.cta}",
            "Contoh praktis: ${req.examples}",
            ""
        )

        if (req.instruction.trim().isNotEmpty()) {
            lines.add("Instruksi tambahan dari pengguna:")
            lines.add(req.instruction.trim())
            lines.add("")
        }

        if (req.contentType.contains("Hiburan", ignoreCase = true) ||
            req.contentType.contains("Entertainment", ignoreCase = true)
        ) {
            lines.add("Khusus konten hiburan: gunakan hook pembuka yang cepat, bahasa yang hidup, dan ritme paragraf yang ringan.")
            lines.add("")
        }

        if (req.outputType == AiWriterOutputType.OUTLINE) {
            lines.add("Tugas: susun kerangka (outline) artikel yang lengkap, bukan artikel penuh.")
            lines.add("Atur 6-10 poin utama H2, masing-masing dengan 2-3 sub-poin H3.")
            lines.add("Beri setiap poin satu kalimat pengait yang menjelaskan apa yang dibahas di bagian tersebut.")
            lines.add("Sertakan perkiraan jumlah kata per bagian di dalam tanda kurung, misalnya (~200 kata).")
        } else {
            lines.add("Tugas: tulis artikel lengkap dengan panjang sekitar $length.")
            lines.add("Struktur wajib:")
            lines.add("  • Pembuka (hook kuat 2-3 kalimat + gambaran singkat isi artikel)")
            lines.add("  • Minimal 4 bagian utama H2, masing-masing dengan 1-2 sub-topik H3")
            lines.add("  • Minimal 1 daftar poin atau bernomor agar teks mudah dipindai")
            lines.add("  • Bagian penutup berisi rangkuman dan CTA yang natural")
            lines.add("Kepadatan kata kunci: sekitar 1-2% dari total kata, tersebar secara alami di H2, paragraf pertama, dan penutup.")
        }

        lines.add("")
        lines.add("Aturan penting:")
        lines.add("- kembalikan HANYA HTML, tanpa markdown, tanpa blok kode (```html), dan tanpa penjelasan tambahan")
        lines.add("- gunakan tag berikut: <h2>, <h3>, <p>, <ul>, <ol>, <li>, <strong>, <em>, <blockquote>, <br>")
        lines.add("- jangan buat tag H1 — judul artikel dikelola oleh Blogger")
        lines.add("- hindari pengulangan dan kalimat yang terasa seperti robot")
        lines.add("- jangan sertakan tag <html>, <head>, atau <body>")
        lines.add("- jangan beri judul H2 generik seperti \"Pendahuluan\", \"Kesimpulan\", atau \"Ringkasan\" — gunakan subjudul bernomor dan mengandung kata kunci yang tepat")

        return lines.joinToString("\n")
    }

    fun buildTopicSuggestionsPrompt(
        keyword: String,
        contentType: String = "Umum",
        language: String = "Indonesia",
        goal: String = ""
    ): String {
        val kw = keyword.trim()
        val lang = language.trim().ifBlank { "Indonesia" }
        val type = contentType.trim().ifBlank { "Umum" }
        val lines = mutableListOf(
            "Anda adalah ahli strategi konten berpengalaman. Buat tepat 10 saran topik artikel yang menarik.",
            "",
            "Kata kunci utama: $kw",
            "Jenis konten: $type",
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
