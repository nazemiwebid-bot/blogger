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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ultra.blogger.ui.viewmodel.BloggerViewModel
import com.ultra.blogger.util.AiComposerClient
import com.ultra.blogger.util.AiNewsStyles
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiComposerScreen(
    viewModel: BloggerViewModel,
    onOpenSettings: () -> Unit,
    onEditDraft: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = uiState.aiSettings
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val activeModel = settings.activeModel().ifBlank { AiComposerClient.DEFAULT_MODEL }
    val isConfigured = settings.activeApiKey().isNotBlank()

    val url1 = uiState.aiDraftUrl1
    val url2 = uiState.aiDraftUrl2
    val url3 = uiState.aiDraftUrl3
    var selectedModelId by remember(settings.geminiModel) { mutableStateOf(activeModel) }
    var selectedStyleSlug by remember(settings.styleSlug) { mutableStateOf(settings.styleSlug) }
    var enableImages by remember { mutableStateOf(false) } // Default nonaktif sesuai plugin
    var reasoningEnabled by remember(settings.reasoningEnabled) { mutableStateOf(settings.reasoningEnabled) }
    var hasCreatedDraft by remember { mutableStateOf(false) }
    var showPromptDetail by remember { mutableStateOf(false) }
    var showLogDetail by remember { mutableStateOf(true) }

    val allStyles = remember(settings.customStylesJson) { AiNewsStyles.allStyles(settings.customStylesJson) }
    val activeStyle = remember(selectedStyleSlug, settings.customStylesJson) {
        AiNewsStyles.getBySlug(selectedStyleSlug, settings.customStylesJson)
    }

    val activeSourceCount = listOf(url1, url2, url3).count { it.trim().isNotEmpty() }

    var pendingRawHtml by remember { mutableStateOf<String?>(null) }
    val saveRawHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        val html = pendingRawHtml ?: return@rememberLauncherForActivityResult
        pendingRawHtml = null
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(html.toByteArray(Charsets.UTF_8))
            }
            scope.launch { snackbarHostState.showSnackbar("HTML mentah berhasil disimpan.") }
        } catch (e: Exception) {
            scope.launch { snackbarHostState.showSnackbar("Gagal menyimpan HTML mentah: ${e.message ?: "error"}") }
        }
    }

    LaunchedEffect(uiState.infoMessage) {
        val msg = uiState.infoMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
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
                            text = "Proses Artikel Baru",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Google Gemini • $selectedModelId",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Pengaturan AI")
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
            // Banner jika belum dikonfigurasi (seperti view-scraper.php)
            if (!isConfigured) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "API Key Google Gemini belum diisi.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Atur API Key terlebih dahulu atau gunakan tombol Salin Prompt manual.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        TextButton(onClick = onOpenSettings) {
                            Text("Atur")
                        }
                    }
                }
            }

            // ═══ AREA HASIL (seperti wp-ai-news-composer-result-area di plugin) ═══
            if (hasCreatedDraft && uiState.aiComposeError.isNullOrBlank()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Draf berhasil dibuat: ${uiState.editor.title.ifBlank { "(Tanpa Judul)" }}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Gaya: ${activeStyle.label} • Disimpan sebagai draf di editor HTML (belum dipublikasikan).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onEditDraft) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Edit Draf")
                            }
                            if (!uiState.lastAiSourceText.isNullOrBlank()) {
                                OutlinedButton(onClick = {
                                    clipboard.setText(AnnotatedString(uiState.lastAiSourceText.orEmpty()))
                                    scope.launch { snackbarHostState.showSnackbar("Artikel sumber disalin.") }
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Salin Sumber")
                                }
                            }
                        }

                        if (!uiState.lastAiPrompt.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TextButton(onClick = { showPromptDetail = !showPromptDetail }) {
                                    Icon(
                                        imageVector = if (showPromptDetail) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (showPromptDetail) "Sembunyikan Prompt AI" else "Lihat Prompt AI")
                                }
                                TextButton(onClick = {
                                    clipboard.setText(AnnotatedString(uiState.lastAiPrompt.orEmpty()))
                                    scope.launch { snackbarHostState.showSnackbar("Prompt AI disalin ke clipboard.") }
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Salin Prompt")
                                }
                            }
                            if (showPromptDetail) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = uiState.lastAiPrompt.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!uiState.aiComposeError.isNullOrBlank()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                        Text(
                            text = uiState.aiComposeError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Log metode pengambilan per sumber + Unduh HTML Mentah
            if (uiState.lastAiAttemptSummary.isNotEmpty() || uiState.lastAiWarnings.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Log Pengambilan Sumber",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = { showLogDetail = !showLogDetail }) {
                                Text(if (showLogDetail) "Tutup" else "Lihat")
                            }
                        }
                        if (showLogDetail) {
                            uiState.lastAiAttemptSummary.forEach { line ->
                                Text(line, style = MaterialTheme.typography.bodySmall)
                            }
                            uiState.lastAiWarnings.forEach { warn ->
                                Text(warn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            uiState.lastRawHtmlEntries.forEach { entry ->
                                OutlinedButton(
                                    onClick = {
                                        pendingRawHtml = entry.html
                                        saveRawHtmlLauncher.launch(entry.filename)
                                    }
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Unduh ${entry.label}")
                                }
                            }
                        }
                    }
                }
            }

            // ═══ KARTU URL SUMBER (3 kolom tetap seperti view-scraper.php) ═══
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
                            text = "URL Artikel Sumber",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (activeSourceCount > 0) {
                            TextButton(
                                onClick = {
                                    viewModel.clearAiDraftUrls()
                                    viewModel.clearAiComposeError()
                                },
                                enabled = !uiState.isComposingAi
                            ) {
                                Text("Bersihkan")
                            }
                        }
                    }
                    Text(
                        text = "Sumber 1 adalah sumber utama; Sumber 2 & 3 sebagai pendukung untuk memperkaya tulisan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = url1,
                        onValueChange = { viewModel.updateAiDraftUrls(it, url2, url3); viewModel.clearAiComposeError() },
                        label = { Text("Sumber 1 — Sumber Utama (Wajib)") },
                        placeholder = { Text("https://detik.com/news/...") },
                        singleLine = true,
                        enabled = !uiState.isComposingAi,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = url2,
                        onValueChange = { viewModel.updateAiDraftUrls(url1, it, url3); viewModel.clearAiComposeError() },
                        label = { Text("Sumber 2 — Pendukung (Wajib)") },
                        placeholder = { Text("https://kompas.com/read/...") },
                        singleLine = true,
                        enabled = !uiState.isComposingAi,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = url3,
                        onValueChange = { viewModel.updateAiDraftUrls(url1, url2, it); viewModel.clearAiComposeError() },
                        label = { Text("Sumber 3 — Pendukung (Opsional)") },
                        placeholder = { Text("https://cnnindonesia.com/...") },
                        singleLine = true,
                        enabled = !uiState.isComposingAi,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = if (activeSourceCount < 2) "Minimal 2 sumber diperlukan (Sumber 1 & 2 wajib)." else "$activeSourceCount sumber aktif.",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activeSourceCount < 2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )

                    if (isConfigured) {
                        Text(
                            text = "Model AI (Per Proses)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        val modelChoices = uiState.availableAiModels
                        if (modelChoices.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                modelChoices.forEach { m ->
                                    FilterChip(
                                        selected = selectedModelId == m.id,
                                        onClick = { selectedModelId = m.id },
                                        enabled = !uiState.isComposingAi,
                                        label = { Text(m.name) }
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Aktif: $selectedModelId (muat daftar model di Pengaturan AI untuk mengganti per proses).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // ═══ KARTU GAYA, REASONING & OPSI GAMBAR ═══
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Pilih Gaya Artikel",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allStyles.forEach { style ->
                            FilterChip(
                                selected = selectedStyleSlug == style.slug,
                                onClick = { selectedStyleSlug = style.slug },
                                enabled = !uiState.isComposingAi,
                                label = {
                                    Text(if (style.isCustom) "${style.label} (Kustom)" else style.label)
                                }
                            )
                        }
                    }
                    Text(
                        text = activeStyle.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Gambar untuk Artikel Ini",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = enableImages,
                                    onCheckedChange = { enableImages = it },
                                    enabled = !uiState.isComposingAi
                                )
                            }
                            Text(
                                text = "Nonaktif secara default. Mengambil gambar utama (og:image) & gambar isi beserta kredit sumber. Pastikan Anda memiliki hak pakai gambar.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Penalaran (Reasoning)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Otomatis memakai thinkingLevel tinggi untuk model Gemini 3+.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = reasoningEnabled,
                            onCheckedChange = { reasoningEnabled = it },
                            enabled = !uiState.isComposingAi
                        )
                    }
                }
            }

            // ═══ TOMBOL AKSI UTAMA ═══
            Button(
                onClick = {
                    hasCreatedDraft = false
                    viewModel.composeArticleWithAi(
                        sourceUrls = listOf(url1, url2, url3),
                        styleSlug = selectedStyleSlug,
                        enableImages = enableImages,
                        reasoningEnabled = reasoningEnabled,
                        overrideModel = selectedModelId,
                        onDraftReady = {
                            hasCreatedDraft = true
                            showPromptDetail = false
                            showLogDetail = true
                        }
                    )
                },
                enabled = !uiState.isComposingAi && isConfigured && url1.trim().isNotEmpty() && url2.trim().isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (uiState.isComposingAi) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mengambil & menulis ulang artikel…")
                } else {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Proses dengan Gemini")
                }
            }

            OutlinedButton(
                onClick = {
                    viewModel.prepareCopyPromptOnly(
                        sourceUrls = listOf(url1, url2, url3),
                        styleSlug = selectedStyleSlug,
                        enableImages = enableImages,
                        onPromptReady = { prompt ->
                            clipboard.setText(AnnotatedString(prompt))
                            showLogDetail = true
                            scope.launch {
                                snackbarHostState.showSnackbar("Prompt lengkap hasil scraping disalin ke clipboard.")
                            }
                        }
                    )
                },
                enabled = !uiState.isComposingAi && url1.trim().isNotEmpty() && url2.trim().isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (uiState.isComposingAi) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mengambil isi artikel sumber…")
                } else {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Salin Prompt Manual (Tanpa API Key)")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
