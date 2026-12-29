package com.ultra.blogger.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.ultra.blogger.util.AiImageModule
import com.ultra.blogger.util.AiImagePlannerTools
import com.ultra.blogger.util.AiWriterTools
import com.ultra.blogger.util.ThinkingLevel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSettingsScreen(
    viewModel: BloggerViewModel,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentSettings = uiState.aiSettings

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var geminiKey by remember { mutableStateOf(currentSettings.geminiApiKey) }
    var geminiModel by remember { mutableStateOf(currentSettings.geminiModel) }
    var thinkingLevel by remember { mutableStateOf(currentSettings.resolvedThinkingLevel()) }
    var showKey by remember { mutableStateOf(false) }
    var modelMenuExpanded by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf<String?>(null) }

    // Default form AI Penulis
    var defPresetKey by remember { mutableStateOf(currentSettings.defaultWriterPresetKey) }
    var defContentType by remember { mutableStateOf(currentSettings.defaultWriterContentType) }
    var defTone by remember { mutableStateOf(currentSettings.defaultWriterTone) }
    var defGoal by remember { mutableStateOf(currentSettings.defaultWriterGoal) }
    var defPov by remember { mutableStateOf(currentSettings.defaultWriterPov) }
    var defFormality by remember { mutableStateOf(currentSettings.defaultWriterFormality) }
    var defLength by remember { mutableStateOf(currentSettings.defaultWriterLength) }
    var defStructure by remember { mutableStateOf(currentSettings.defaultWriterStructure) }
    var defCta by remember { mutableStateOf(currentSettings.defaultWriterCta) }
    var defExamples by remember { mutableStateOf(currentSettings.defaultWriterExamples) }
    var defLanguage by remember { mutableStateOf(currentSettings.defaultWriterLanguage) }
    var defAudience by remember { mutableStateOf(currentSettings.defaultWriterAudience) }
    var promptTemplate by remember { mutableStateOf(currentSettings.writerPromptTemplate.ifBlank { AiWriterTools.DEFAULT_PROMPT_TEMPLATE }) }

    // Default form AI Gambar
    var defImageModule by remember { mutableStateOf(currentSettings.resolvedImageModule()) }
    var defImageMaxCount by remember { mutableStateOf(currentSettings.defaultImageMaxCount) }
    var defImageAltLanguage by remember { mutableStateOf(currentSettings.defaultImageAltLanguage) }

    fun buildDraftSettings(): AiComposerSettings {
        return AiComposerSettings(
            geminiApiKey = geminiKey.trim(),
            geminiModel = geminiModel.trim(),
            thinkingLevel = thinkingLevel.apiValue,
            defaultWriterPresetKey = defPresetKey,
            defaultWriterContentType = defContentType,
            defaultWriterTone = defTone,
            defaultWriterGoal = defGoal,
            defaultWriterPov = defPov,
            defaultWriterFormality = defFormality,
            defaultWriterLength = defLength,
            defaultWriterStructure = defStructure,
            defaultWriterCta = defCta,
            defaultWriterExamples = defExamples,
            defaultWriterLanguage = defLanguage.trim().ifBlank { "Indonesia" },
            defaultWriterAudience = defAudience.trim(),
            writerPromptTemplate = if (promptTemplate.trim() == AiWriterTools.DEFAULT_PROMPT_TEMPLATE.trim()) "" else promptTemplate.trim(),
            defaultImageModule = defImageModule.id,
            defaultImageMaxCount = defImageMaxCount.coerceIn(1, 15),
            defaultImageAltLanguage = defImageAltLanguage.trim().ifBlank { "Indonesia" }
        )
    }

    fun applyPresetDefaults(presetKey: String) {
        val preset = AiWriterTools.presets.firstOrNull { it.key == presetKey } ?: return
        defPresetKey = preset.key
        defContentType = preset.contentType
        defTone = preset.tone
        defGoal = preset.goal
        defPov = preset.pov
        defFormality = preset.formality
        defLength = preset.length
        defStructure = preset.structure
        defCta = preset.cta
        defExamples = preset.examples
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
            scope.launch { snackbarHostState.showSnackbar("Cadangan pengaturan berhasil diekspor.") }
        } catch (e: Exception) {
            backupStatus = "Gagal mengekspor: ${e.message ?: "error"}"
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
                thinkingLevel = restored.resolvedThinkingLevel()
                defPresetKey = restored.defaultWriterPresetKey
                defContentType = restored.defaultWriterContentType
                defTone = restored.defaultWriterTone
                defGoal = restored.defaultWriterGoal
                defPov = restored.defaultWriterPov
                defFormality = restored.defaultWriterFormality
                defLength = restored.defaultWriterLength
                defStructure = restored.defaultWriterStructure
                defCta = restored.defaultWriterCta
                defExamples = restored.defaultWriterExamples
                defLanguage = restored.defaultWriterLanguage
                defAudience = restored.defaultWriterAudience
                promptTemplate = restored.writerPromptTemplate.ifBlank { AiWriterTools.DEFAULT_PROMPT_TEMPLATE }
                defImageModule = restored.resolvedImageModule()
                defImageMaxCount = restored.defaultImageMaxCount
                defImageAltLanguage = restored.defaultImageAltLanguage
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

    val selectedPresetLabel = AiWriterTools.presets.firstOrNull { it.key == defPresetKey }?.label
        ?: AiWriterTools.presets.first().label
    val selectedToneLabel = AiWriterTools.tones.firstOrNull { it.first == defTone }?.second ?: defTone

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
                    Text(
                        text = "Pengaturan AI",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                actions = {
                    IconButton(onClick = { saveAll() }) {
                        Icon(Icons.Default.Save, contentDescription = "Simpan")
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
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Google Gemini",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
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
                                    contentDescription = if (showKey) "Sembunyikan API Key" else "Tampilkan API Key"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = modelMenuExpanded && uiState.availableAiModels.isNotEmpty(),
                            onExpandedChange = {
                                if (uiState.availableAiModels.isNotEmpty()) {
                                    modelMenuExpanded = !modelMenuExpanded
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = geminiModel,
                                onValueChange = { geminiModel = it },
                                label = { Text("Model AI (Gemini 3+)") },
                                placeholder = { Text(AiComposerClient.DEFAULT_MODEL) },
                                singleLine = true,
                                trailingIcon = {
                                    if (uiState.availableAiModels.isNotEmpty()) {
                                        ExposedDropdownMenuDefaults.TrailingIcon(
                                            expanded = modelMenuExpanded
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryEditable, enabled = true)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = modelMenuExpanded && uiState.availableAiModels.isNotEmpty(),
                                onDismissRequest = { modelMenuExpanded = false }
                            ) {
                                uiState.availableAiModels.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = option.name.ifBlank { option.id },
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                if (option.name.isNotBlank() && option.name != option.id) {
                                                    Text(
                                                        text = option.id,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            geminiModel = option.id
                                            modelMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.refreshAiModels(geminiKey)
                            },
                            enabled = !uiState.isLoadingAiModels && geminiKey.isNotBlank()
                        ) {
                            if (uiState.isLoadingAiModels) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Muat Model", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    if (!uiState.aiModelStatus.isNullOrBlank()) {
                        Text(
                            text = uiState.aiModelStatus.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = "Penalaran Default (Thinking Level)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThinkingLevel.entries.forEach { level ->
                            FilterChip(
                                selected = thinkingLevel == level,
                                onClick = { thinkingLevel = level },
                                label = { Text(level.label) }
                            )
                        }
                    }
                    Text(
                        text = "Low: paling cepat • Medium: seimbang • High: analisis paling mendalam (Gemini 3 & 4).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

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
                            text = "Perintah / Prompt AI Penulis",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = { promptTemplate = AiWriterTools.DEFAULT_PROMPT_TEMPLATE }) {
                            Text("Reset Default")
                        }
                    }
                    Text(
                        text = "Ubah perintah utama AI sesuai gaya blog Anda. Placeholder yang didukung: {bahasa}, {topik}, {kata_kunci}, {audiens}, {tujuan}, {nada}, {sudut_pandang}, {formalitas}, {panjang}, {format}, {cta}, {contoh}.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = promptTemplate,
                        onValueChange = { promptTemplate = it },
                        label = { Text("Template Prompt") },
                        minLines = 10,
                        maxLines = 22,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Default Form AI Penulis",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Otomatis diterapkan setiap kali Anda membuka tab Penulis di editor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CompactDropdownField(
                        label = "Preset Gaya",
                        selectedText = selectedPresetLabel,
                        options = AiWriterTools.presets.map { it.label },
                        enabled = true,
                        onSelect = { label ->
                            AiWriterTools.presets.firstOrNull { it.label == label }?.let {
                                applyPresetDefaults(it.key)
                            }
                        }
                    )
                    CompactDropdownField(
                        label = "Nada Tulisan",
                        selectedText = selectedToneLabel,
                        options = AiWriterTools.tones.map { it.second },
                        enabled = true,
                        onSelect = { label ->
                            defTone = AiWriterTools.tones.firstOrNull { it.second == label }?.first ?: label
                        }
                    )
                    CompactDropdownField(
                        label = "Target Panjang",
                        selectedText = defLength,
                        options = AiWriterTools.lengths,
                        enabled = true,
                        onSelect = { defLength = it }
                    )
                    CompactDropdownField(
                        label = "Jenis Konten",
                        selectedText = defContentType,
                        options = AiWriterTools.contentTypes,
                        enabled = true,
                        onSelect = { defContentType = it }
                    )
                    CompactDropdownField(
                        label = "Tujuan Konten",
                        selectedText = defGoal,
                        options = AiWriterTools.goals,
                        enabled = true,
                        onSelect = { defGoal = it }
                    )
                    CompactDropdownField(
                        label = "Sudut Pandang",
                        selectedText = defPov,
                        options = AiWriterTools.povOptions,
                        enabled = true,
                        onSelect = { defPov = it }
                    )
                    CompactDropdownField(
                        label = "Tingkat Formalitas",
                        selectedText = defFormality,
                        options = AiWriterTools.formalityOptions,
                        enabled = true,
                        onSelect = { defFormality = it }
                    )
                    CompactDropdownField(
                        label = "Format Penulisan",
                        selectedText = defStructure,
                        options = AiWriterTools.structureOptions,
                        enabled = true,
                        onSelect = { defStructure = it }
                    )
                    CompactDropdownField(
                        label = "CTA (Ajakan Bertindak)",
                        selectedText = defCta,
                        options = AiWriterTools.ctaOptions,
                        enabled = true,
                        onSelect = { defCta = it }
                    )
                    CompactDropdownField(
                        label = "Contoh Praktis",
                        selectedText = defExamples,
                        options = AiWriterTools.exampleOptions,
                        enabled = true,
                        onSelect = { defExamples = it }
                    )
                    OutlinedTextField(
                        value = defLanguage,
                        onValueChange = { defLanguage = it },
                        label = { Text("Bahasa Output Default") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = defAudience,
                        onValueChange = { defAudience = it },
                        label = { Text("Target Pembaca Default (opsional)") },
                        placeholder = { Text("Misal: umum, pemula, pekerja kantoran") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Default Form AI Gambar",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Otomatis diterapkan setiap kali Anda membuka tab Gambar di editor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CompactDropdownField(
                        label = "Mode Gambar",
                        selectedText = defImageModule.label,
                        options = AiImageModule.entries.map { it.label },
                        enabled = true,
                        onSelect = { label ->
                            AiImageModule.entries.firstOrNull { it.label == label }?.let {
                                defImageModule = it
                            }
                        }
                    )
                    CompactDropdownField(
                        label = "Maksimal Gambar H2",
                        selectedText = "$defImageMaxCount gambar",
                        options = AiImagePlannerTools.maxImageOptions.map { "$it gambar" },
                        enabled = true,
                        onSelect = { label ->
                            defImageMaxCount = label.substringBefore(" ").toIntOrNull() ?: 5
                        }
                    )
                    OutlinedTextField(
                        value = defImageAltLanguage,
                        onValueChange = { defImageAltLanguage = it },
                        label = { Text("Bahasa Alt Text & Caption Default") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Cadangkan & Pulihkan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Simpan atau pulihkan API Key, model, penalaran, dan default form AI dalam file .json.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { exportBackupLauncher.launch("ultra-blogger-ai-settings.json") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ekspor")
                        }
                        OutlinedButton(
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Impor")
                        }
                    }
                    if (!backupStatus.isNullOrBlank()) {
                        Text(
                            text = backupStatus.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Button(
                onClick = { saveAll() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Simpan Pengaturan")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
