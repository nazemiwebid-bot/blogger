package com.ultra.blogger.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ultra.blogger.data.local.AiComposerSettings
import com.ultra.blogger.ui.viewmodel.BloggerViewModel
import com.ultra.blogger.util.AiComposerClient
import com.ultra.blogger.util.AiNewsStyles
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSettingsScreen(
    viewModel: BloggerViewModel,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentSettings = uiState.aiSettings
    val availableModels = uiState.availableAiModels
    val isLoadingModels = uiState.isLoadingAiModels
    val modelStatus = uiState.aiModelStatus

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Inisialisasi sekali agar perubahan gaya kustom tidak menimpa API key yang belum disimpan.
    var geminiKey by remember { mutableStateOf(currentSettings.geminiApiKey) }
    var geminiModel by remember { mutableStateOf(currentSettings.geminiModel) }
    var outputLanguage by remember { mutableStateOf(currentSettings.outputLanguage) }
    var defaultStyleSlug by remember { mutableStateOf(currentSettings.styleSlug) }
    var showKey by remember { mutableStateOf(false) }

    // Pengaturan artikel & AI
    var reasoningEnabled by remember { mutableStateOf(currentSettings.reasoningEnabled) }
    var showSourceLinks by remember { mutableStateOf(currentSettings.showSourceLinks) }
    var showAiPrompt by remember { mutableStateOf(currentSettings.showAiPrompt) }
    var siteInfoEnabled by remember { mutableStateOf(currentSettings.siteInfoEnabled) }
    var siteName by remember { mutableStateOf(currentSettings.siteName) }

    // Pengaturan Query String URL sumber
    var sourceQsEnabled by remember { mutableStateOf(currentSettings.sourceQsEnabled) }
    var sourceQs by remember { mutableStateOf(currentSettings.sourceQs) }
    var sourceQsExclude by remember { mutableStateOf(currentSettings.sourceQsExclude) }
    var sourceQsLocalEnabled by remember { mutableStateOf(currentSettings.sourceQsLocalEnabled) }
    var sourceQsLocalRules by remember { mutableStateOf(currentSettings.sourceQsLocalRules) }

    // Pengaturan scraping lokal & ScraperAPI fallback
    var googleTranslateEnabled by remember { mutableStateOf(currentSettings.googleTranslateEnabled) }
    var localCookieEnabled by remember { mutableStateOf(currentSettings.localCookieEnabled) }
    var localCookie by remember { mutableStateOf(currentSettings.localCookie) }
    var scraperApiEnabled by remember { mutableStateOf(currentSettings.scraperApiEnabled) }
    var scraperApiKey by remember { mutableStateOf(currentSettings.scraperApiKey) }
    var scraperApiRenderJs by remember { mutableStateOf(currentSettings.scraperApiRenderJs) }
    var showScraperKey by remember { mutableStateOf(false) }

    // Gaya tulis kustom (reaktif terhadap currentSettings.customStylesJson)
    val customStyles = remember(currentSettings.customStylesJson) {
        AiNewsStyles.parseCustomStyles(currentSettings.customStylesJson)
    }
    val allStyles = remember(currentSettings.customStylesJson) {
        AiNewsStyles.allStyles(currentSettings.customStylesJson)
    }
    var editingStyleSlug by remember { mutableStateOf<String?>(null) }
    var csLabel by remember { mutableStateOf("") }
    var csDesc by remember { mutableStateOf("") }
    var csRole by remember { mutableStateOf("") }
    var csRules by remember { mutableStateOf("") }
    var showStyleForm by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf<String?>(null) }

    fun buildDraftSettings(): AiComposerSettings {
        return currentSettings.copy(
            geminiApiKey = geminiKey.trim(),
            geminiModel = geminiModel.trim(),
            styleSlug = defaultStyleSlug,
            outputLanguage = outputLanguage.trim(),
            reasoningEnabled = reasoningEnabled,
            showSourceLinks = showSourceLinks,
            showAiPrompt = showAiPrompt,
            siteInfoEnabled = siteInfoEnabled,
            siteName = siteName.trim(),
            googleTranslateEnabled = googleTranslateEnabled,
            localCookieEnabled = localCookieEnabled,
            localCookie = localCookie.trim(),
            scraperApiEnabled = scraperApiEnabled,
            scraperApiKey = scraperApiKey.trim(),
            scraperApiRenderJs = scraperApiRenderJs,
            sourceQsEnabled = sourceQsEnabled,
            sourceQs = sourceQs.trim(),
            sourceQsExclude = sourceQsExclude.trim(),
            sourceQsLocalEnabled = sourceQsLocalEnabled,
            sourceQsLocalRules = sourceQsLocalRules.trim()
        )
    }

    fun saveAll() {
        viewModel.saveAiSettings(buildDraftSettings())
        scope.launch { snackbarHostState.showSnackbar("Pengaturan AI berhasil disimpan.") }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val json = buildDraftSettings().toBackupJson()
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            }
            backupStatus = "Cadangan .json berhasil disimpan."
            scope.launch { snackbarHostState.showSnackbar("Cadangan .json berhasil disimpan.") }
        } catch (e: Exception) {
            backupStatus = "Gagal menyimpan cadangan: ${e.message ?: "error"}"
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            AiComposerSettings.fromBackupJson(raw).onSuccess { restored ->
                geminiKey = restored.geminiApiKey
                geminiModel = restored.geminiModel
                defaultStyleSlug = restored.styleSlug
                outputLanguage = restored.outputLanguage
                reasoningEnabled = restored.reasoningEnabled
                showSourceLinks = restored.showSourceLinks
                showAiPrompt = restored.showAiPrompt
                siteInfoEnabled = restored.siteInfoEnabled
                siteName = restored.siteName
                googleTranslateEnabled = restored.googleTranslateEnabled
                localCookieEnabled = restored.localCookieEnabled
                localCookie = restored.localCookie
                scraperApiEnabled = restored.scraperApiEnabled
                scraperApiKey = restored.scraperApiKey
                scraperApiRenderJs = restored.scraperApiRenderJs
                sourceQsEnabled = restored.sourceQsEnabled
                sourceQs = restored.sourceQs
                sourceQsExclude = restored.sourceQsExclude
                sourceQsLocalEnabled = restored.sourceQsLocalEnabled
                sourceQsLocalRules = restored.sourceQsLocalRules
                viewModel.saveAiSettings(restored)
                backupStatus = "Pengaturan berhasil dipulihkan dari file .json."
                scope.launch { snackbarHostState.showSnackbar("Pengaturan berhasil dipulihkan.") }
            }.onFailure { err ->
                backupStatus = err.message ?: "File cadangan tidak valid."
            }
        } catch (e: Exception) {
            backupStatus = "Gagal membaca file: ${e.message ?: "error"}"
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Pengaturan AI News Composer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "API Key pribadi (BYOK) disimpan lokal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { saveAll() }) {
                        Icon(Icons.Default.Save, contentDescription = "Simpan Pengaturan")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ═══ KARTU 1: PROVIDER AI, API KEY, MODEL, BAHASA & GAYA DEFAULT ═══
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Google Gemini & Model",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Hanya memuat model teks Gemini 3+ stabil (tanpa preview, TTS, audio, gambar, atau video).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        label = { Text("API Key Google Gemini") },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showKey) "Sembunyikan" else "Tampilkan"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = geminiModel,
                            onValueChange = { geminiModel = it },
                            label = { Text("Model ID (Gemini 3+)") },
                            placeholder = { Text(AiComposerClient.DEFAULT_MODEL) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.refreshAiModels(geminiKey) },
                            enabled = !isLoadingModels
                        ) {
                            if (isLoadingModels) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Muat Daftar Model")
                            }
                        }
                    }

                    if (!modelStatus.isNullOrBlank()) {
                        Text(
                            text = modelStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (availableModels.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableModels.forEach { m ->
                                FilterChip(
                                    selected = geminiModel == m.id,
                                    onClick = { geminiModel = m.id },
                                    label = { Text(m.name) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = outputLanguage,
                        onValueChange = { outputLanguage = it },
                        label = { Text("Bahasa / Negara Output (opsional)") },
                        placeholder = { Text("Kosong = ikuti bahasa artikel sumber") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "Gaya Penulisan Default",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allStyles.forEach { st ->
                            FilterChip(
                                selected = defaultStyleSlug == st.slug,
                                onClick = { defaultStyleSlug = st.slug },
                                label = {
                                    Text(if (st.isCustom) "${st.label} (Kustom)" else st.label)
                                }
                            )
                        }
                    }
                }
            }

            // ═══ KARTU 2: INFO SITUS & OPSI ARTIKEL ═══
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Pengaturan Artikel & Info Situs",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    SettingsPageToggleRow(
                        title = "Info Situs untuk AI",
                        subtitle = "Kirim nama blog & tanggal saat ini sebagai konteks publikasi.",
                        checked = siteInfoEnabled,
                        onCheckedChange = { siteInfoEnabled = it }
                    )
                    if (siteInfoEnabled) {
                        OutlinedTextField(
                            value = siteName,
                            onValueChange = { siteName = it },
                            label = { Text("Nama Situs (opsional)") },
                            placeholder = { Text("Kosong = pakai nama blog aktif") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    HorizontalDivider()
                    SettingsPageToggleRow(
                        title = "Tampilkan Tautan Sumber",
                        subtitle = "Tambahkan baris 'Sumber: domain.com' di akhir artikel.",
                        checked = showSourceLinks,
                        onCheckedChange = { showSourceLinks = it }
                    )
                    SettingsPageToggleRow(
                        title = "Simpan Prompt AI",
                        subtitle = "Simpan prompt terakhir agar bisa ditinjau di halaman proses.",
                        checked = showAiPrompt,
                        onCheckedChange = { showAiPrompt = it }
                    )
                    SettingsPageToggleRow(
                        title = "Reasoning Default",
                        subtitle = "Aktifkan penalaran (thinkingLevel tinggi) untuk Gemini 3+ secara default.",
                        checked = reasoningEnabled,
                        onCheckedChange = { reasoningEnabled = it }
                    )
                }
            }

            // ═══ KARTU 3: QUERY STRING URL SUMBER ═══
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Query String URL Sumber",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    SettingsPageToggleRow(
                        title = "Global Query String",
                        subtitle = "Tambahkan parameter ke semua URL sumber sebelum scraping.",
                        checked = sourceQsEnabled,
                        onCheckedChange = { sourceQsEnabled = it }
                    )
                    if (sourceQsEnabled) {
                        OutlinedTextField(
                            value = sourceQs,
                            onValueChange = { sourceQs = it },
                            label = { Text("Parameter Global (contoh: page=all)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = sourceQsExclude,
                            onValueChange = { sourceQsExclude = it },
                            label = { Text("Domain dikecualikan (1 per baris)") },
                            placeholder = { Text("bbc.com\ncnn.com") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    HorizontalDivider()
                    SettingsPageToggleRow(
                        title = "Aturan Lokal per Domain",
                        subtitle = "Format tiap baris: domain.com query=string (# untuk komentar).",
                        checked = sourceQsLocalEnabled,
                        onCheckedChange = { sourceQsLocalEnabled = it }
                    )
                    if (sourceQsLocalEnabled) {
                        OutlinedTextField(
                            value = sourceQsLocalRules,
                            onValueChange = { sourceQsLocalRules = it },
                            label = { Text("Aturan per domain (1 per baris)") },
                            placeholder = { Text("detik.com page=all\nkompas.com amp=1") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // ═══ KARTU 4: SCRAPING LOKAL LANJUTAN ═══
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Scraping Lokal Lanjutan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Urutan fallback: 1. Lokal → 2. Proxy Google Translate → 3. ScraperAPI.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SettingsPageToggleRow(
                        title = "Proxy Google Translate",
                        subtitle = "Bantu ambil halaman yang sulit diakses langsung secara gratis.",
                        checked = googleTranslateEnabled,
                        onCheckedChange = { googleTranslateEnabled = it }
                    )
                    SettingsPageToggleRow(
                        title = "Cookie Kustom (Lokal)",
                        subtitle = "Kirim header Cookie untuk situs yang memerlukan consent/sesi.",
                        checked = localCookieEnabled,
                        onCheckedChange = { localCookieEnabled = it }
                    )
                    if (localCookieEnabled) {
                        OutlinedTextField(
                            value = localCookie,
                            onValueChange = { localCookie = it },
                            label = { Text("Cookie (name=value; ...)") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // ═══ KARTU 5: SCRAPERAPI FALLBACK ═══
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "ScraperAPI (Fallback Opsional)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    SettingsPageToggleRow(
                        title = "Aktifkan ScraperAPI",
                        subtitle = "Hanya dipanggil jika metode lokal & proxy gagal.",
                        checked = scraperApiEnabled,
                        onCheckedChange = { scraperApiEnabled = it }
                    )
                    if (scraperApiEnabled) {
                        OutlinedTextField(
                            value = scraperApiKey,
                            onValueChange = { scraperApiKey = it },
                            label = { Text("API Key ScraperAPI") },
                            singleLine = true,
                            visualTransformation = if (showScraperKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showScraperKey = !showScraperKey }) {
                                    Icon(
                                        imageVector = if (showScraperKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (showScraperKey) "Sembunyikan" else "Tampilkan"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        SettingsPageToggleRow(
                            title = "Render JavaScript (render=true)",
                            subtitle = "Lewati proteksi anti-bot & lazy-load JS (lebih lambat & lebih boros kredit).",
                            checked = scraperApiRenderJs,
                            onCheckedChange = { scraperApiRenderJs = it }
                        )
                    }
                }
            }

            // ═══ KARTU 6: GAYA TULIS KUSTOM ═══
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Gaya Tulis Kustom (${customStyles.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = {
                            editingStyleSlug = null
                            csLabel = ""
                            csDesc = ""
                            csRole = ""
                            csRules = ""
                            showStyleForm = true
                        }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tambah")
                        }
                    }

                    if (showStyleForm) {
                        OutlinedTextField(
                            value = csLabel,
                            onValueChange = { csLabel = it },
                            label = { Text("Nama Gaya *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = csDesc,
                            onValueChange = { csDesc = it },
                            label = { Text("Deskripsi Singkat") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = csRole,
                            onValueChange = { csRole = it },
                            label = { Text("Peran AI (Role)") },
                            placeholder = { Text("You are a senior editor...") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = csRules,
                            onValueChange = { csRules = it },
                            label = { Text("Aturan Penulisan (Rules) *") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    viewModel.saveCustomAiStyle(editingStyleSlug, csLabel, csDesc, csRole, csRules)
                                    showStyleForm = false
                                },
                                enabled = csLabel.isNotBlank() && csRules.isNotBlank()
                            ) {
                                Text("Simpan Gaya")
                            }
                            TextButton(onClick = { showStyleForm = false }) {
                                Text("Batal")
                            }
                        }
                    }

                    if (customStyles.isEmpty() && !showStyleForm) {
                        Text(
                            text = "Belum ada gaya kustom. Gaya bawaan tetap tersedia.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        customStyles.forEach { st ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(st.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(st.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = {
                                        editingStyleSlug = st.slug
                                        csLabel = st.label
                                        csDesc = st.description
                                        csRole = st.role
                                        csRules = st.rules
                                        showStyleForm = true
                                    }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit gaya")
                                    }
                                    IconButton(onClick = { viewModel.deleteCustomAiStyle(st.slug) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus gaya")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ═══ KARTU 7: CADANGKAN & PULIHKAN (.json) ═══
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Cadangkan & Pulihkan (.json)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Ekspor atau impor seluruh pengaturan AI (API Key, ScraperAPI, Cookie, aturan Query String, dan gaya kustom).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Peringatan: file .json berisi API Key dalam teks biasa (tidak terenkripsi). Simpan di lokasi aman dan jangan bagikan ke publik.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { exportBackupLauncher.launch("ultra-blogger-ai-backup.json") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ekspor")
                        }
                        OutlinedButton(
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Impor")
                        }
                    }
                    if (!backupStatus.isNullOrBlank()) {
                        Text(
                            text = backupStatus.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Button(
                onClick = { saveAll() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Simpan Pengaturan")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsPageToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
