package com.ultra.blogger.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.ultra.blogger.data.local.AiComposerSettings
import com.ultra.blogger.util.AiComposerClient
import com.ultra.blogger.util.AiModelOption
import com.ultra.blogger.util.AiNewsStyles

@Composable
fun AiComposerDialog(
    settings: AiComposerSettings,
    selectedBlogName: String,
    isProcessing: Boolean,
    errorMessage: String?,
    attemptSummary: List<String>,
    warnings: List<String>,
    lastAiPrompt: String? = null,
    lastAiSourceText: String? = null,
    lastRawHtmlDebug: String? = null,
    lastRawHtmlFilename: String? = null,
    onClearError: () -> Unit,
    onOpenSettings: () -> Unit,
    onCompose: (
        sourceUrls: List<String>,
        rawText: String,
        styleSlug: String,
        enableImages: Boolean,
        reasoningEnabled: Boolean
    ) -> Unit,
    onPromptCopied: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showPromptDebug by remember { mutableStateOf(false) }
    var useUrlMode by remember { mutableStateOf(true) }
    val sourceUrls = remember { mutableStateListOf("") }
    var rawText by remember { mutableStateOf("") }
    var enableImages by remember { mutableStateOf(false) } // Default nonaktif sesuai plugin
    var reasoningEnabled by remember(settings.reasoningEnabled) { mutableStateOf(settings.reasoningEnabled) }
    var selectedStyleSlug by remember(settings.styleSlug) { mutableStateOf(settings.styleSlug) }
    var localFeedback by remember { mutableStateOf<String?>(null) }

    val allStyles = remember(settings.customStylesJson) { AiNewsStyles.allStyles(settings.customStylesJson) }
    val activeStyle = remember(selectedStyleSlug, settings.customStylesJson) {
        AiNewsStyles.getBySlug(selectedStyleSlug, settings.customStylesJson)
    }
    val hasApiKey = settings.activeApiKey().isNotBlank()

    val saveRawHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        val html = lastRawHtmlDebug ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(html.toByteArray(Charsets.UTF_8))
            }
            localFeedback = "HTML mentah berhasil disimpan."
        } catch (e: Exception) {
            localFeedback = "Gagal menyimpan HTML mentah: ${e.message ?: "error"}"
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Tulis dengan AI")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 490.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (hasApiKey) {
                        "Provider: ${AiComposerClient.providerLabel(settings.provider)} • Hasil disimpan sebagai Draf."
                    } else {
                        "API Key ${AiComposerClient.providerLabel(settings.provider)} belum diatur. Ketuk 'Atur API' atau gunakan 'Salin Prompt'."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasApiKey) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = useUrlMode,
                        onClick = {
                            useUrlMode = true
                            localFeedback = null
                            onClearError()
                        },
                        label = { Text("Dari URL (1–3)") }
                    )
                    FilterChip(
                        selected = !useUrlMode,
                        onClick = {
                            useUrlMode = false
                            localFeedback = null
                            onClearError()
                        },
                        label = { Text("Tempel Teks") }
                    )
                }

                if (useUrlMode) {
                    sourceUrls.forEachIndexed { index, url ->
                        OutlinedTextField(
                            value = url,
                            onValueChange = {
                                sourceUrls[index] = it
                                onClearError()
                            },
                            label = { Text("URL Sumber ${index + 1}") },
                            placeholder = { Text("https://...") },
                            singleLine = true,
                            enabled = !isProcessing,
                            trailingIcon = {
                                if (sourceUrls.size > 1) {
                                    IconButton(
                                        onClick = { sourceUrls.removeAt(index) },
                                        enabled = !isProcessing
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Hapus URL")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (sourceUrls.size < 3) {
                        TextButton(
                            onClick = { sourceUrls.add("") },
                            enabled = !isProcessing
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tambah URL Sumber")
                        }
                    }

                    // Toggle Gambar Artikel per-proses (default nonaktif sesuai plugin)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Sertakan Gambar Artikel",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = enableImages,
                                    onCheckedChange = { enableImages = it },
                                    enabled = !isProcessing
                                )
                            }
                            Text(
                                text = "Ambil gambar utama (og:image) & gambar isi artikel beserta atribusi sumber. Pastikan Anda berhak menggunakannya.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = {
                            rawText = it
                            onClearError()
                        },
                        label = { Text("Teks Artikel / Catatan Sumber") },
                        placeholder = { Text("Tempel isi berita atau fakta sumber di sini…") },
                        enabled = !isProcessing,
                        minLines = 5,
                        maxLines = 9,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Toggle Reasoning (Penalaran)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Penalaran (Reasoning) Gemini",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = reasoningEnabled,
                        onCheckedChange = { reasoningEnabled = it },
                        enabled = !isProcessing
                    )
                }

                Text(
                    text = "Gaya Penulisan",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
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
                            enabled = !isProcessing,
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

                if (attemptSummary.isNotEmpty() || warnings.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Log Pengambilan Sumber:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            attemptSummary.forEach { line ->
                                Text(line, style = MaterialTheme.typography.labelSmall)
                            }
                            warnings.forEach { warn ->
                                Text(warn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                            if (!lastRawHtmlDebug.isNullOrBlank()) {
                                TextButton(
                                    onClick = {
                                        saveRawHtmlLauncher.launch(lastRawHtmlFilename ?: "source_raw.html")
                                    }
                                ) {
                                    Text("Simpan HTML Mentah")
                                }
                            }
                        }
                    }
                }

                if (!lastAiPrompt.isNullOrBlank() || !lastAiSourceText.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { showPromptDebug = !showPromptDebug }) {
                                    Text(if (showPromptDebug) "Sembunyikan Prompt Terakhir" else "Lihat Prompt AI Terakhir")
                                }
                                if (!lastAiSourceText.isNullOrBlank()) {
                                    TextButton(onClick = {
                                        clipboard.setText(AnnotatedString(lastAiSourceText))
                                        localFeedback = "Artikel sumber terakhir disalin."
                                    }) {
                                        Text("Salin Sumber")
                                    }
                                }
                            }
                            if (showPromptDebug && !lastAiPrompt.isNullOrBlank()) {
                                Text(
                                    text = lastAiPrompt.take(2500) + if (lastAiPrompt.length > 2500) "\n…(terpotong)" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (!localFeedback.isNullOrBlank()) {
                    Text(
                        text = localFeedback.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val sampleText = if (useUrlMode) {
                                sourceUrls.filter { it.isNotBlank() }.joinToString("\n")
                            } else {
                                rawText.trim()
                            }
                            if (sampleText.isBlank()) {
                                localFeedback = "Isi URL atau teks sumber terlebih dahulu untuk menyalin prompt."
                            } else {
                                val prompt = AiNewsStyles.buildPrompt(
                                    articleText = sampleText,
                                    styleSlug = selectedStyleSlug,
                                    outputLanguage = settings.outputLanguage,
                                    sourceCount = if (useUrlMode) sourceUrls.count { it.isNotBlank() }.coerceAtLeast(1) else 1,
                                    siteInfoEnabled = settings.siteInfoEnabled,
                                    siteName = settings.siteName.ifBlank { selectedBlogName },
                                    customStylesJson = settings.customStylesJson
                                )
                                clipboard.setText(AnnotatedString(prompt))
                                val note = if (useUrlMode) {
                                    "Prompt manual (berisi URL) disalin. Tempel di AI yang mendukung baca tautan."
                                } else {
                                    "Prompt manual disalin. Tempel di Claude/ChatGPT/Gemini."
                                }
                                localFeedback = note
                                onPromptCopied(note)
                            }
                        },
                        enabled = !isProcessing,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Salin Prompt")
                    }
                    TextButton(
                        onClick = onOpenSettings,
                        enabled = !isProcessing
                    ) {
                        Text("Atur API")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val urls = if (useUrlMode) sourceUrls.toList() else emptyList()
                    val text = if (useUrlMode) "" else rawText
                    onCompose(urls, text, selectedStyleSlug, useUrlMode && enableImages, reasoningEnabled)
                },
                enabled = !isProcessing && (
                    (useUrlMode && sourceUrls.any { it.isNotBlank() }) ||
                        (!useUrlMode && rawText.isNotBlank())
                    )
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Memproses…")
                } else {
                    Text("Buat Draf")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isProcessing
            ) {
                Text("Tutup")
            }
        }
    )
}

@Composable
fun AiSettingsDialog(
    currentSettings: AiComposerSettings,
    availableModels: List<AiModelOption>,
    isLoadingModels: Boolean,
    modelStatus: String?,
    onRefreshModels: (provider: String, apiKey: String) -> Unit,
    onClearModelStatus: () -> Unit,
    onSaveCustomStyle: (existingSlug: String?, label: String, description: String, role: String, rules: String) -> Unit,
    onDeleteCustomStyle: (slug: String) -> Unit,
    onSave: (AiComposerSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0=Provider, 1=Scraping, 2=Artikel, 3=Gaya

    var provider by remember { mutableStateOf(currentSettings.provider) }
    var geminiKey by remember { mutableStateOf(currentSettings.geminiApiKey) }
    var openaiKey by remember { mutableStateOf(currentSettings.openaiApiKey) }
    var claudeKey by remember { mutableStateOf(currentSettings.claudeApiKey) }
    var deepseekKey by remember { mutableStateOf(currentSettings.deepseekApiKey) }
    var geminiModel by remember { mutableStateOf(currentSettings.geminiModel.ifBlank { if (currentSettings.provider == "gemini") currentSettings.model else "" }) }
    var openaiModel by remember { mutableStateOf(currentSettings.openaiModel.ifBlank { if (currentSettings.provider == "openai") currentSettings.model else "" }) }
    var claudeModel by remember { mutableStateOf(currentSettings.claudeModel.ifBlank { if (currentSettings.provider == "claude") currentSettings.model else "" }) }
    var deepseekModel by remember { mutableStateOf(currentSettings.deepseekModel.ifBlank { if (currentSettings.provider == "deepseek") currentSettings.model else "" }) }
    var outputLanguage by remember { mutableStateOf(currentSettings.outputLanguage) }
    var showKey by remember { mutableStateOf(false) }

    // Scraping options
    var googleTranslateEnabled by remember { mutableStateOf(currentSettings.googleTranslateEnabled) }
    var localCookieEnabled by remember { mutableStateOf(currentSettings.localCookieEnabled) }
    var localCookie by remember { mutableStateOf(currentSettings.localCookie) }
    var scraperApiEnabled by remember { mutableStateOf(currentSettings.scraperApiEnabled) }
    var scraperApiKey by remember { mutableStateOf(currentSettings.scraperApiKey) }
    var scraperApiRenderJs by remember { mutableStateOf(currentSettings.scraperApiRenderJs) }
    var showScraperKey by remember { mutableStateOf(false) }
    var sourceQsEnabled by remember { mutableStateOf(currentSettings.sourceQsEnabled) }
    var sourceQs by remember { mutableStateOf(currentSettings.sourceQs) }
    var sourceQsExclude by remember { mutableStateOf(currentSettings.sourceQsExclude) }
    var sourceQsLocalEnabled by remember { mutableStateOf(currentSettings.sourceQsLocalEnabled) }
    var sourceQsLocalRules by remember { mutableStateOf(currentSettings.sourceQsLocalRules) }

    // Article options
    var reasoningEnabled by remember { mutableStateOf(currentSettings.reasoningEnabled) }
    var showSourceLinks by remember { mutableStateOf(currentSettings.showSourceLinks) }
    var showAiPrompt by remember { mutableStateOf(currentSettings.showAiPrompt) }
    var siteInfoEnabled by remember { mutableStateOf(currentSettings.siteInfoEnabled) }
    var siteName by remember { mutableStateOf(currentSettings.siteName) }

    // Custom styles CRUD form
    val customStyles = remember(currentSettings.customStylesJson) { AiNewsStyles.parseCustomStyles(currentSettings.customStylesJson) }
    var editingStyleSlug by remember { mutableStateOf<String?>(null) }
    var csLabel by remember { mutableStateOf("") }
    var csDesc by remember { mutableStateOf("") }
    var csRole by remember { mutableStateOf("") }
    var csRules by remember { mutableStateOf("") }
    var showStyleForm by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf<String?>(null) }
    val settingsContext = LocalContext.current

    fun currentDraftSettings(): AiComposerSettings {
        val activeModel = when (provider) {
            AiComposerClient.PROVIDER_OPENAI -> openaiModel.trim()
            AiComposerClient.PROVIDER_CLAUDE -> claudeModel.trim()
            AiComposerClient.PROVIDER_DEEPSEEK -> deepseekModel.trim()
            else -> geminiModel.trim()
        }
        return currentSettings.copy(
            provider = provider,
            geminiApiKey = geminiKey.trim(),
            openaiApiKey = openaiKey.trim(),
            claudeApiKey = claudeKey.trim(),
            deepseekApiKey = deepseekKey.trim(),
            geminiModel = geminiModel.trim(),
            openaiModel = openaiModel.trim(),
            claudeModel = claudeModel.trim(),
            deepseekModel = deepseekModel.trim(),
            model = activeModel,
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

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val json = currentDraftSettings().toBackupJson()
            settingsContext.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            }
            backupStatus = "Cadangan .json berhasil disimpan."
        } catch (e: Exception) {
            backupStatus = "Gagal menyimpan cadangan: ${e.message ?: "error"}"
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val raw = settingsContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            AiComposerSettings.fromBackupJson(raw).onSuccess { restored ->
                provider = restored.provider
                geminiKey = restored.geminiApiKey
                openaiKey = restored.openaiApiKey
                claudeKey = restored.claudeApiKey
                deepseekKey = restored.deepseekApiKey
                geminiModel = restored.geminiModel
                openaiModel = restored.openaiModel
                claudeModel = restored.claudeModel
                deepseekModel = restored.deepseekModel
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
                onSave(restored)
                backupStatus = "Pengaturan berhasil dipulihkan dari file .json."
            }.onFailure { err ->
                backupStatus = err.message ?: "File cadangan tidak valid."
            }
        } catch (e: Exception) {
            backupStatus = "Gagal membaca file: ${e.message ?: "error"}"
        }
    }

    val activeKeyValue = when (provider) {
        AiComposerClient.PROVIDER_OPENAI -> openaiKey
        AiComposerClient.PROVIDER_CLAUDE -> claudeKey
        AiComposerClient.PROVIDER_DEEPSEEK -> deepseekKey
        else -> geminiKey
    }
    val activeModelValue = when (provider) {
        AiComposerClient.PROVIDER_OPENAI -> openaiModel
        AiComposerClient.PROVIDER_CLAUDE -> claudeModel
        AiComposerClient.PROVIDER_DEEPSEEK -> deepseekModel
        else -> geminiModel
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pengaturan AI Composer") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Provider", "Scraping", "Artikel", "Gaya Kustom", "Cadangan").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = activeTab == idx,
                            onClick = { activeTab = idx },
                            label = { Text(label) }
                        )
                    }
                }
                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (activeTab) {
                        0 -> {
                            Text(
                                text = "API Key pribadi (BYOK) disimpan lokal di perangkat ini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    AiComposerClient.PROVIDER_GEMINI to "Gemini",
                                    AiComposerClient.PROVIDER_OPENAI to "ChatGPT",
                                    AiComposerClient.PROVIDER_CLAUDE to "Claude",
                                    AiComposerClient.PROVIDER_DEEPSEEK to "DeepSeek"
                                ).forEach { (id, label) ->
                                    FilterChip(
                                        selected = provider == id,
                                        onClick = {
                                            if (provider != id) {
                                                provider = id
                                                onClearModelStatus()
                                            }
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = activeKeyValue,
                                onValueChange = { value ->
                                    when (provider) {
                                        AiComposerClient.PROVIDER_OPENAI -> openaiKey = value
                                        AiComposerClient.PROVIDER_CLAUDE -> claudeKey = value
                                        AiComposerClient.PROVIDER_DEEPSEEK -> deepseekKey = value
                                        else -> geminiKey = value
                                    }
                                },
                                label = { Text("API Key ${AiComposerClient.providerLabel(provider)}") },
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
                                    value = activeModelValue,
                                    onValueChange = { value ->
                                        when (provider) {
                                            AiComposerClient.PROVIDER_OPENAI -> openaiModel = value
                                            AiComposerClient.PROVIDER_CLAUDE -> claudeModel = value
                                            AiComposerClient.PROVIDER_DEEPSEEK -> deepseekModel = value
                                            else -> geminiModel = value
                                        }
                                    },
                                    label = { Text("Model ID") },
                                    placeholder = { Text(AiComposerClient.defaultModelFor(provider)) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onRefreshModels(provider, activeKeyValue) },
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
                                            selected = activeModelValue == m.id,
                                            onClick = {
                                                when (provider) {
                                                    AiComposerClient.PROVIDER_OPENAI -> openaiModel = m.id
                                                    AiComposerClient.PROVIDER_CLAUDE -> claudeModel = m.id
                                                    AiComposerClient.PROVIDER_DEEPSEEK -> deepseekModel = m.id
                                                    else -> geminiModel = m.id
                                                }
                                            },
                                            label = { Text(m.name) }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = outputLanguage,
                                onValueChange = { outputLanguage = it },
                                label = { Text("Bahasa / Negara Output (opsional)") },
                                placeholder = { Text("Kosong = ikuti bahasa sumber") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        1 -> {
                            Text("Alur Fallback Scraping", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "1. Lokal → 2. Proxy Google Translate (opsional) → 3. ScraperAPI (opsional).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            SettingToggleRow("Proxy Google Translate", "Bantu render halaman berbasis JS secara gratis.", googleTranslateEnabled) {
                                googleTranslateEnabled = it
                            }

                            SettingToggleRow("Cookie Kustom (Lokal)", "Kirim header Cookie untuk situs yang butuh consent/login.", localCookieEnabled) {
                                localCookieEnabled = it
                            }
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

                            HorizontalDivider()
                            SettingToggleRow("Aktifkan ScraperAPI (Fallback)", "Hanya dipanggil jika metode lokal & gratis gagal.", scraperApiEnabled) {
                                scraperApiEnabled = it
                            }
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
                                                contentDescription = null
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                SettingToggleRow("Render JavaScript (render=true)", "Lewati proteksi anti-bot / lazy-load JS. Lebih lambat & boros kredit.", scraperApiRenderJs) {
                                    scraperApiRenderJs = it
                                }
                            }

                            HorizontalDivider()
                            Text("Query String URL Sumber", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            SettingToggleRow("Global Query String", "Tambahkan ke semua URL sumber sebelum scraping.", sourceQsEnabled) {
                                sourceQsEnabled = it
                            }
                            if (sourceQsEnabled) {
                                OutlinedTextField(
                                    value = sourceQs,
                                    onValueChange = { sourceQs = it },
                                    label = { Text("Contoh: page=all") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = sourceQsExclude,
                                    onValueChange = { sourceQsExclude = it },
                                    label = { Text("Domain dikecualikan (1/baris)") },
                                    placeholder = { Text("bbc.com\ncnn.com") },
                                    minLines = 2,
                                    maxLines = 4,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            SettingToggleRow("Aturan Query String Lokal (per domain)", "Format: domain.com query=string", sourceQsLocalEnabled) {
                                sourceQsLocalEnabled = it
                            }
                            if (sourceQsLocalEnabled) {
                                OutlinedTextField(
                                    value = sourceQsLocalRules,
                                    onValueChange = { sourceQsLocalRules = it },
                                    label = { Text("Aturan per domain (1/baris)") },
                                    placeholder = { Text("detik.com page=all\nkompas.com amp=1") },
                                    minLines = 2,
                                    maxLines = 4,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        2 -> {
                            SettingToggleRow("Reasoning Default (Gemini)", "Aktifkan thinking level tinggi secara default.", reasoningEnabled) {
                                reasoningEnabled = it
                            }
                            SettingToggleRow("Tampilkan Tautan Sumber", "Tambahkan baris 'Sumber: domain.com' di bawah artikel.", showSourceLinks) {
                                showSourceLinks = it
                            }
                            SettingToggleRow("Simpan Prompt AI", "Simpan prompt terakhir untuk keperluan transparansi/debug.", showAiPrompt) {
                                showAiPrompt = it
                            }
                            HorizontalDivider()
                            SettingToggleRow("Info Situs untuk AI", "Kirim nama blog & tanggal saat ini sebagai konteks publikasi.", siteInfoEnabled) {
                                siteInfoEnabled = it
                            }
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
                        }

                        3 -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Gaya Tulis Kustom (${customStyles.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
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
                                            onSaveCustomStyle(editingStyleSlug, csLabel, csDesc, csRole, csRules)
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
                                Spacer(modifier = Modifier.height(4.dp))
                            }

                            if (customStyles.isEmpty() && !showStyleForm) {
                                Text(
                                    "Belum ada gaya kustom. Gaya bawaan tetap tersedia (13 gaya).",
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
                                            IconButton(onClick = { onDeleteCustomStyle(st.slug) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Hapus gaya")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        4 -> {
                            Text(
                                text = "Cadangkan & Pulihkan (.json)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Ekspor atau impor seluruh pengaturan AI Composer (API Key, ScraperAPI, Cookie, aturan Query String, dan gaya kustom).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Penting: file .json berisi API Key dalam teks biasa (tidak terenkripsi). Simpan di tempat aman dan jangan bagikan ke publik.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Button(
                                onClick = { exportBackupLauncher.launch("ultra-blogger-ai-backup.json") },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Unduh Cadangan (.json)")
                            }
                            OutlinedButton(
                                onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/*")) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Pulihkan dari File (.json)")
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
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val activeModel = when (provider) {
                        AiComposerClient.PROVIDER_OPENAI -> openaiModel.trim()
                        AiComposerClient.PROVIDER_CLAUDE -> claudeModel.trim()
                        AiComposerClient.PROVIDER_DEEPSEEK -> deepseekModel.trim()
                        else -> geminiModel.trim()
                    }
                    onSave(
                        currentSettings.copy(
                            provider = provider,
                            geminiApiKey = geminiKey.trim(),
                            openaiApiKey = openaiKey.trim(),
                            claudeApiKey = claudeKey.trim(),
                            deepseekApiKey = deepseekKey.trim(),
                            geminiModel = geminiModel.trim(),
                            openaiModel = openaiModel.trim(),
                            claudeModel = claudeModel.trim(),
                            deepseekModel = deepseekModel.trim(),
                            model = activeModel,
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
                    )
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun SettingToggleRow(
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
