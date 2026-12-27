package com.ultra.blogger.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.ultra.blogger.data.local.AiComposerSettings
import com.ultra.blogger.util.AiComposerClient
import com.ultra.blogger.util.AiNewsStyles

@Composable
fun AiComposerDialog(
    settings: AiComposerSettings,
    isProcessing: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onOpenSettings: () -> Unit,
    onCompose: (sourceUrls: List<String>, rawText: String, styleSlug: String) -> Unit,
    onPromptCopied: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var useUrlMode by remember { mutableStateOf(true) }
    val sourceUrls = remember { mutableStateListOf("") }
    var rawText by remember { mutableStateOf("") }
    var selectedStyleSlug by remember(settings.styleSlug) { mutableStateOf(settings.styleSlug) }
    var localFeedback by remember { mutableStateOf<String?>(null) }
    val activeStyle = remember(selectedStyleSlug) { AiNewsStyles.getBySlug(selectedStyleSlug) }
    val hasApiKey = settings.activeApiKey().isNotBlank()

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
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (hasApiKey) {
                        "Provider aktif: ${AiComposerClient.providerLabel(settings.provider)} • Hasil disimpan sebagai Draf."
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
                    AiNewsStyles.builtInStyles.forEach { style ->
                        FilterChip(
                            selected = selectedStyleSlug == style.slug,
                            onClick = { selectedStyleSlug = style.slug },
                            enabled = !isProcessing,
                            label = { Text(style.label) }
                        )
                    }
                }
                Text(
                    text = activeStyle.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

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
                                    sourceCount = if (useUrlMode) sourceUrls.count { it.isNotBlank() }.coerceAtLeast(1) else 1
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
                    onCompose(urls, text, selectedStyleSlug)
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
    onSave: (AiComposerSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var provider by remember(currentSettings) { mutableStateOf(currentSettings.provider) }
    var geminiKey by remember(currentSettings) { mutableStateOf(currentSettings.geminiApiKey) }
    var openaiKey by remember(currentSettings) { mutableStateOf(currentSettings.openaiApiKey) }
    var claudeKey by remember(currentSettings) { mutableStateOf(currentSettings.claudeApiKey) }
    var deepseekKey by remember(currentSettings) { mutableStateOf(currentSettings.deepseekApiKey) }
    var customModel by remember(currentSettings) { mutableStateOf(currentSettings.model) }
    var outputLanguage by remember(currentSettings) { mutableStateOf(currentSettings.outputLanguage) }
    var showKey by remember { mutableStateOf(false) }

    val activeKeyValue = when (provider) {
        AiComposerClient.PROVIDER_OPENAI -> openaiKey
        AiComposerClient.PROVIDER_CLAUDE -> claudeKey
        AiComposerClient.PROVIDER_DEEPSEEK -> deepseekKey
        else -> geminiKey
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pengaturan AI Composer") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Gunakan API Key pribadi Anda (BYOK). Disimpan hanya secara lokal di perangkat ini.",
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
                                    customModel = if (id == currentSettings.provider) currentSettings.model else ""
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
                                contentDescription = if (showKey) "Sembunyikan API Key" else "Tampilkan API Key"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = customModel,
                    onValueChange = { customModel = it },
                    label = { Text("Model ID (opsional)") },
                    placeholder = { Text(AiComposerClient.defaultModelFor(provider)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = outputLanguage,
                    onValueChange = { outputLanguage = it },
                    label = { Text("Bahasa / Negara Output (opsional)") },
                    placeholder = { Text("Kosong = otomatis mengikuti sumber") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        currentSettings.copy(
                            provider = provider,
                            geminiApiKey = geminiKey.trim(),
                            openaiApiKey = openaiKey.trim(),
                            claudeApiKey = claudeKey.trim(),
                            deepseekApiKey = deepseekKey.trim(),
                            model = customModel.trim(),
                            outputLanguage = outputLanguage.trim()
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
