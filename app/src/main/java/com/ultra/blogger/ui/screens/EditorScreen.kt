package com.ultra.blogger.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.material.icons.filled.ContentPaste
import android.content.Context
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultra.blogger.ui.components.InsertImageDialog
import com.ultra.blogger.ui.components.InsertLinkDialog
import com.ultra.blogger.ui.components.TextUndoRedoController
import com.ultra.blogger.ui.viewmodel.BloggerViewModel
import com.ultra.blogger.ui.viewmodel.EditorMode
import com.ultra.blogger.util.HtmlFormatter
import com.ultra.blogger.util.IntentHelper
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.Switch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.ultra.blogger.util.AiComposerClient
import com.ultra.blogger.util.AiImageModule
import com.ultra.blogger.util.AiImagePlanResult
import com.ultra.blogger.util.AiImagePlannerTools
import com.ultra.blogger.util.AiKeywordSuggestion
import com.ultra.blogger.util.AiTopicSuggestion
import com.ultra.blogger.util.AiWriterOutputType
import com.ultra.blogger.util.AiWriterRequest
import com.ultra.blogger.util.AiWriterTools
import com.ultra.blogger.util.EditorAiAction
import com.ultra.blogger.util.EditorAiResult
import com.ultra.blogger.util.EditorAiTools
import com.ultra.blogger.util.ThinkingLevel
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: BloggerViewModel,
    isPage: Boolean,
    onOpenHtmlEditor: () -> Unit,
    onOpenAiSettings: () -> Unit = {},
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val editor = uiState.editor
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var showAiDialog by remember { mutableStateOf(false) }
    var aiActiveTab by remember { mutableStateOf(0) } // 0 = AI Penulis, 1 = AI Editor
    var aiInstructionInput by remember(editor.sessionId) { mutableStateOf("") }
    var aiSelectedAction by remember { mutableStateOf(EditorAiAction.POLISH) }
    var aiTargetLanguage by remember { mutableStateOf("Indonesia") }
    var aiTargetTone by remember { mutableStateOf("Santai") }
    var aiThinkingLevel by remember(uiState.aiSettings.thinkingLevel) {
        mutableStateOf(uiState.aiSettings.resolvedThinkingLevel())
    }
    var aiResult by remember(editor.sessionId) { mutableStateOf<EditorAiResult?>(null) }
    val defaultWriterPreset = remember { AiWriterTools.presets.first() }
    var writerPresetKey by remember { mutableStateOf(defaultWriterPreset.key) }
    var writerTopic by remember(editor.sessionId) { mutableStateOf("") }
    var writerKeyword by remember(editor.sessionId) { mutableStateOf("") }
    var writerAudience by remember(editor.sessionId) { mutableStateOf("") }
    var writerContentType by remember { mutableStateOf(defaultWriterPreset.contentType) }
    var writerTone by remember { mutableStateOf(defaultWriterPreset.tone) }
    var writerGoal by remember { mutableStateOf(defaultWriterPreset.goal) }
    var writerPov by remember { mutableStateOf(defaultWriterPreset.pov) }
    var writerFormality by remember { mutableStateOf(defaultWriterPreset.formality) }
    var writerLength by remember { mutableStateOf(defaultWriterPreset.length) }
    var writerStructure by remember { mutableStateOf(defaultWriterPreset.structure) }
    var writerCta by remember { mutableStateOf(defaultWriterPreset.cta) }
    var writerExamples by remember { mutableStateOf(defaultWriterPreset.examples) }
    var writerLanguage by remember { mutableStateOf("Indonesia") }
    var writerInstruction by remember { mutableStateOf(defaultWriterPreset.instruction) }
    var writerOutputType by remember { mutableStateOf(AiWriterOutputType.ARTICLE) }
    var topicSuggestions by remember(editor.sessionId) { mutableStateOf<List<AiTopicSuggestion>>(emptyList()) }
    var keywordSuggestions by remember(editor.sessionId) { mutableStateOf<List<AiKeywordSuggestion>>(emptyList()) }
    var showAdvancedWriter by remember { mutableStateOf(false) }
    var imageModule by remember { mutableStateOf(AiImageModule.BOTH) }
    var imageMaxCount by remember { mutableStateOf(5) }
    var imageAltLanguage by remember { mutableStateOf("Indonesia") }
    var imagePlanResult by remember(editor.sessionId) { mutableStateOf<AiImagePlanResult?>(null) }
    val attachedImageUrls = remember(editor.sessionId) { mutableStateMapOf<String, String>() }
    val aiPostKey = editor.editingId?.takeIf { it.isNotBlank() } ?: if (isPage) "new_page" else "new_post"

    LaunchedEffect(editor.sessionId, aiPostKey) {
        viewModel.loadAiImagePlan(aiPostKey) { saved ->
            if (saved != null) {
                imagePlanResult = saved.plan
                attachedImageUrls.clear()
                attachedImageUrls.putAll(saved.attachedUrls)
            }
        }
    }
    var pendingAiImageTarget by remember { mutableStateOf<String?>(null) }
    var isUploadingAiImageTarget by remember { mutableStateOf<String?>(null) }

    val aiImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        val target = pendingAiImageTarget
        pendingAiImageTarget = null
        if (uri != null && target != null) {
            isUploadingAiImageTarget = target
            viewModel.uploadImageFromGallery(
                uri = uri,
                onUploaded = { uploadedUrl ->
                    isUploadingAiImageTarget = null
                    attachedImageUrls[target] = uploadedUrl
                    imagePlanResult?.let { plan -> viewModel.saveAiImagePlan(aiPostKey, plan, attachedImageUrls.toMap()) }
                    scope.launch { snackbarHostState.showSnackbar("Gambar berhasil diunggah ke Drive.") }
                },
                onError = { err ->
                    isUploadingAiImageTarget = null
                    scope.launch { snackbarHostState.showSnackbar(err) }
                }
            )
        }
    }

    fun handleAiImagePaste(target: String) {
        val sysClip = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = sysClip?.primaryClip
        if (clip == null || clip.itemCount == 0) {
            scope.launch { snackbarHostState.showSnackbar("Tidak ada gambar atau tautan gambar di papan klip.") }
            return
        }
        val item = clip.getItemAt(0)
        val uri = item.uri
        if (uri != null) {
            val mime = try { context.contentResolver.getType(uri).orEmpty() } catch (_: Exception) { "" }
            val isImage = mime.startsWith("image/", ignoreCase = true) || clip.description.hasMimeType("image/*")
            if (isImage) {
                isUploadingAiImageTarget = target
                viewModel.uploadImageFromGallery(
                    uri = uri,
                    onUploaded = { uploadedUrl ->
                        isUploadingAiImageTarget = null
                        attachedImageUrls[target] = uploadedUrl
                        imagePlanResult?.let { plan -> viewModel.saveAiImagePlan(aiPostKey, plan, attachedImageUrls.toMap()) }
                        scope.launch { snackbarHostState.showSnackbar("Gambar dari papan klip diunggah ke Drive.") }
                    },
                    onError = { err ->
                        isUploadingAiImageTarget = null
                        scope.launch { snackbarHostState.showSnackbar(err) }
                    }
                )
                return
            }
        }
        val text = item.coerceToText(context)?.toString()?.trim().orEmpty()
        val safeUrl = HtmlFormatter.sanitizeUrl(text)
        if (safeUrl != null) {
            attachedImageUrls[target] = safeUrl
            imagePlanResult?.let { plan -> viewModel.saveAiImagePlan(aiPostKey, plan, attachedImageUrls.toMap()) }
            scope.launch { snackbarHostState.showSnackbar("URL gambar ditempel dari papan klip.") }
        } else {
            scope.launch { snackbarHostState.showSnackbar("Tidak ada gambar atau tautan gambar di papan klip.") }
        }
    }

    LaunchedEffect(uiState.errorMessage, uiState.infoMessage) {
        val msg = uiState.errorMessage ?: uiState.infoMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    val isHtmlMode = editor.editorMode == EditorMode.HTML

    var writerField by remember(editor.sessionId) {
        val initialText = if (editor.editorMode == EditorMode.HTML) "" else editor.content
        mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
    }

    val initialTitle = remember(editor.sessionId) { editor.title }
    val initialLabels = remember(editor.sessionId) { editor.labelsText }
    val initialContent = remember(editor.sessionId) { editor.content }
    val currentEffectiveContent = if (isHtmlMode) editor.content else writerField.text
    val hasUnsavedChanges = editor.title != initialTitle ||
        editor.labelsText != initialLabels ||
        currentEffectiveContent != initialContent
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val undoRedo = remember(editor.sessionId) { TextUndoRedoController() }

    var showImageDialog by remember { mutableStateOf(false) }
    var imageUrlInput by remember { mutableStateOf("") }
    var imageAltInput by remember { mutableStateOf("") }
    var imageUploadError by remember { mutableStateOf<String?>(null) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var linkUrlInput by remember { mutableStateOf("") }
    var linkTextInput by remember { mutableStateOf("") }
    var linkError by remember { mutableStateOf<String?>(null) }

    // Auto-save draf lokal offline hanya untuk artikel baru agar tidak menimpa draf lain saat mengedit artikel lama.
    LaunchedEffect(editor.title, editor.content, editor.labelsText, hasUnsavedChanges, editor.editingId) {
        if (hasUnsavedChanges && !editor.isSaving && editor.editingId == null) {
            delay(1500L)
            viewModel.autoSaveLocalDraft(isPage = isPage)
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            imageUploadError = null
            viewModel.uploadImageFromGallery(
                uri = uri,
                onUploaded = { uploadedUrl ->
                    imageUploadError = null
                    imageUrlInput = uploadedUrl
                },
                onError = { msg ->
                    imageUploadError = msg
                }
            )
        }
    }

    fun applyNewWriterText(newText: String, cursorPos: Int) {
        undoRedo.pushSnapshot(writerField, force = true)
        val clamped = cursorPos.coerceIn(0, newText.length)
        writerField = TextFieldValue(newText, TextRange(clamped))
        viewModel.updateEditorContent(newText)
    }

    fun onWriterTyped(newValue: TextFieldValue) {
        if (newValue.text != writerField.text) {
            val delta = newValue.text.length - writerField.text.length
            val isWordBreak = delta == 1 && newValue.text.getOrNull(newValue.selection.start - 1)?.let {
                it == ' ' || it == '\n'
            } == true
            undoRedo.pushSnapshot(writerField, force = isWordBreak)
        }
        writerField = newValue
        viewModel.updateEditorContent(newValue.text)
    }

    fun wrapWriterSelection(prefix: String, suffix: String) {
        val text = writerField.text
        val start = writerField.selection.min.coerceIn(0, text.length)
        val end = writerField.selection.max.coerceIn(0, text.length)
        val selected = text.substring(start, end)
        val replacement = "$prefix$selected$suffix"
        val newText = text.replaceRange(start, end, replacement)
        val newCursor = if (selected.isEmpty()) start + prefix.length else start + replacement.length
        applyNewWriterText(newText, newCursor)
    }

    fun insertWriterSnippet(snippet: String) {
        val text = writerField.text
        val pos = writerField.selection.max.coerceIn(0, text.length)
        val newText = text.replaceRange(pos, pos, snippet)
        applyNewWriterText(newText, pos + snippet.length)
    }

    fun openHtmlMode() {
        if (!isHtmlMode) {
            val converted = HtmlFormatter.plainTextToHtml(writerField.text)
            viewModel.prepareHtmlEditorDraft(converted)
        } else {
            viewModel.discardPendingHtmlEditor()
        }
        onOpenHtmlEditor()
    }

    fun saveArticle(asDraft: Boolean, scheduledIso: String? = null) {
        if (editor.title.isBlank()) {
            viewModel.setError("Judul tidak boleh kosong.")
            return
        }
        // Konversi ke HTML hanya untuk payload simpan; jangan ubah state editor sebelum request berhasil.
        val bodyToSave = if (isHtmlMode) {
            editor.content
        } else {
            HtmlFormatter.plainTextToHtml(writerField.text)
        }
        viewModel.saveEditor(
            isPage = isPage,
            asDraft = asDraft,
            contentOverride = bodyToSave,
            scheduledPublishIso = scheduledIso,
            onSaved = onNavigateBack
        )
    }

    fun openSchedulePicker() {
        if (editor.title.isBlank()) {
            viewModel.setError("Judul tidak boleh kosong.")
            return
        }
        val cal = Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1) }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        val chosen = Calendar.getInstance().apply {
                            set(year, month, day, hour, minute, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        if (chosen.timeInMillis <= System.currentTimeMillis() + 60_000L) {
                            viewModel.setError("Waktu jadwal terbit harus minimal 1 menit di masa depan.")
                            return@TimePickerDialog
                        }
                        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
                        val isoString = isoFormat.format(chosen.time)
                        saveArticle(asDraft = false, scheduledIso = isoString)
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    true
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    fun handleBack() {
        if (hasUnsavedChanges && !editor.isSaving) {
            showDiscardDialog = true
        } else {
            onNavigateBack()
        }
    }

    BackHandler(enabled = !editor.isSaving) {
        handleBack()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Text(
                            text = when {
                                isPage && editor.editingId == null -> "Halaman Baru"
                                isPage -> "Edit Halaman"
                                editor.editingId == null -> "Postingan Baru"
                                else -> "Edit Postingan"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { handleBack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                viewModel.clearAiComposeError()
                                aiResult = null
                                if (writerTopic.isBlank() && editor.title.isNotBlank()) {
                                    writerTopic = editor.title.trim()
                                }
                                aiActiveTab = if (currentEffectiveContent.isNotBlank()) 1 else 0
                                showAiDialog = true
                            },
                            enabled = !editor.isSaving
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "AI Penulis, Editor & Gambar")
                        }
                        TextButton(
                            onClick = { saveArticle(asDraft = true) },
                            enabled = !editor.isSaving
                        ) {
                            Text("Draf")
                        }
                        Button(
                            onClick = { saveArticle(asDraft = false) },
                            enabled = !editor.isSaving,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Terbit")
                        }
                        if (!isPage || !editor.itemUrl.isNullOrBlank()) {
                            Box {
                                IconButton(onClick = { showMoreMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Opsi Lainnya")
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false }
                                ) {
                                    if (!isPage) {
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Default.Schedule, contentDescription = null) },
                                            text = { Text("Jadwalkan Terbit") },
                                            onClick = {
                                                showMoreMenu = false
                                                openSchedulePicker()
                                            }
                                        )
                                    }
                                    if (!editor.itemUrl.isNullOrBlank()) {
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Default.OpenInBrowser, contentDescription = null) },
                                            text = { Text(if (isPage) "Lihat Halaman" else "Lihat Postingan") },
                                            onClick = {
                                                showMoreMenu = false
                                                IntentHelper.openExternalUrl(context, editor.itemUrl)
                                            }
                                        )
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                            text = { Text("Bagikan Tautan") },
                                            onClick = {
                                                showMoreMenu = false
                                                editor.itemUrl?.let { url ->
                                                    IntentHelper.shareTextLink(context, editor.title, url)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                    }
                )
                if (editor.isSaving || editor.isUploadingImage) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(horizontal = 12.dp)
        ) {
            uiState.pendingLocalDraft?.let { draft ->
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Draf lokal ditemukan",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = draft.title.ifBlank { "(Tanpa judul)" },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = { viewModel.discardLocalDraft() }) {
                            Text("Buang")
                        }
                        Button(
                            onClick = { viewModel.restoreLocalDraft() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Pulihkan")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = editor.title,
                onValueChange = viewModel::updateEditorTitle,
                label = { Text(if (isPage) "Judul Halaman" else "Judul Postingan") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )

            if (!isPage) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = editor.labelsText,
                    onValueChange = viewModel::updateEditorLabels,
                    label = { Text("Label (pisahkan dengan koma)") },
                    placeholder = { Text("Android, Tutorial, Blog") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isHtmlMode) {
                        IconButton(
                            onClick = {
                                undoRedo.undo(writerField)?.let {
                                    writerField = it
                                    viewModel.updateEditorContent(it.text)
                                }
                            },
                            enabled = undoRedo.canUndo
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                        }
                        IconButton(
                            onClick = {
                                undoRedo.redo(writerField)?.let {
                                    writerField = it
                                    viewModel.updateEditorContent(it.text)
                                }
                            },
                            enabled = undoRedo.canRedo
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                        }
                        IconButton(onClick = { wrapWriterSelection("**", "**") }) {
                            Icon(Icons.Default.FormatBold, contentDescription = "Tebal")
                        }
                        IconButton(onClick = { wrapWriterSelection("*", "*") }) {
                            Icon(Icons.Default.FormatItalic, contentDescription = "Miring")
                        }
                        TextButton(onClick = { insertWriterSnippet("\n\n## ") }) { Text("H2") }
                        TextButton(onClick = { insertWriterSnippet("\n\n### ") }) { Text("H3") }
                        IconButton(onClick = { insertWriterSnippet("\n\n> ") }) {
                            Icon(Icons.Default.FormatQuote, contentDescription = "Kutipan")
                        }
                        IconButton(onClick = { insertWriterSnippet("\n- ") }) {
                            Icon(Icons.Default.FormatListBulleted, contentDescription = "Daftar")
                        }
                        IconButton(onClick = { showLinkDialog = true }) {
                            Icon(Icons.Default.Link, contentDescription = "Sisipkan Tautan")
                        }
                        IconButton(onClick = { showImageDialog = true }) {
                            Icon(Icons.Default.Image, contentDescription = "Sisipkan Gambar")
                        }
                    } else {
                        Text(
                            text = "Konten HTML",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    FilledTonalButton(
                        onClick = { openHtmlMode() },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Editor HTML")
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (isHtmlMode) {
                val readableText = remember(editor.content) {
                    HtmlFormatter.htmlToReadableText(editor.content)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Artikel ini menggunakan kode HTML",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Untuk menjaga tata letak kode Anda tetap aman, silakan edit isi artikel melalui Editor HTML terpisah.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { openHtmlMode() }) {
                                Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Buka Editor HTML")
                            }
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = readableText.ifBlank { "(Belum ada teks)" },
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = writerField,
                    onValueChange = { onWriterTyped(it) },
                    placeholder = { Text("Tulis isi artikel di sini. Gunakan toolbar ringan (**tebal**, ## H2, daftar) lalu tekan Editor HTML untuk melihat kode HTML-nya...") },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = 10.dp)
                )
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Buang Perubahan?") },
            text = {
                Text(
                    if (editor.editingId == null) {
                        "Perubahan yang belum disimpan ke Blogger akan dibuang termasuk draf lokal."
                    } else {
                        "Perubahan pada artikel ini yang belum disimpan ke Blogger akan dibuang."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    if (editor.editingId == null) {
                        viewModel.discardLocalDraft()
                    }
                    onNavigateBack()
                }) { Text("Buang", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Lanjut Menulis") }
            }
        )
    }

    if (showImageDialog) {
        InsertImageDialog(
            imageUrl = imageUrlInput,
            imageAlt = imageAltInput,
            isUploading = editor.isUploadingImage,
            errorMessage = imageUploadError,
            onUrlChange = {
                imageUploadError = null
                imageUrlInput = it
            },
            onAltChange = { imageAltInput = it },
            onPickFromGallery = {
                imageUploadError = null
                imagePickerLauncher.launch("image/*")
            },
            onPasteImageUri = { uri ->
                imageUploadError = null
                viewModel.uploadImageFromGallery(
                    uri = uri,
                    onUploaded = { uploadedUrl ->
                        imageUploadError = null
                        imageUrlInput = uploadedUrl
                    },
                    onError = { msg ->
                        imageUploadError = msg
                    }
                )
            },
            onClipboardError = { msg ->
                imageUploadError = msg
            },
            onConfirm = {
                val safeUrl = HtmlFormatter.sanitizeUrl(imageUrlInput)
                if (safeUrl != null) {
                    val alt = imageAltInput.trim()
                    insertWriterSnippet("\n\n![$alt]($safeUrl)\n\n")
                    imageUrlInput = ""
                    imageAltInput = ""
                    imageUploadError = null
                    showImageDialog = false
                } else if (imageUrlInput.isNotBlank()) {
                    imageUploadError = "URL gambar tidak valid. Gunakan awalan https:// atau http://."
                }
            },
            onDismiss = {
                imageUploadError = null
                showImageDialog = false
            }
        )
    }

    if (showLinkDialog) {
        InsertLinkDialog(
            linkText = linkTextInput,
            linkUrl = linkUrlInput,
            errorMessage = linkError,
            onTextChange = { linkTextInput = it },
            onUrlChange = {
                linkError = null
                linkUrlInput = it
            },
            onConfirm = {
                val safeUrl = HtmlFormatter.sanitizeUrl(linkUrlInput)
                if (safeUrl != null) {
                    val label = linkTextInput.ifBlank { safeUrl }.trim()
                    insertWriterSnippet("[$label]($safeUrl)")
                    linkTextInput = ""
                    linkUrlInput = ""
                    linkError = null
                    showLinkDialog = false
                } else if (linkUrlInput.isNotBlank()) {
                    linkError = "URL tautan tidak valid. Gunakan awalan https:// atau http://."
                }
            },
            onDismiss = {
                linkError = null
                showLinkDialog = false
            }
        )
    }

    if (showAiDialog) {
        val aiSettings = uiState.aiSettings
        val activeModel = aiSettings.activeModel().ifBlank { AiComposerClient.DEFAULT_MODEL }
        val isAiConfigured = aiSettings.activeApiKey().isNotBlank()
        val liveTitle = editor.title.trim()
        val liveContent = if (isHtmlMode) editor.content else writerField.text
        val liveCharCount = liveContent.trim().length
        val selectedWriterPreset = AiWriterTools.presets.firstOrNull { it.key == writerPresetKey }
            ?: AiWriterTools.presets.first()
        val selectedToneLabel = AiWriterTools.tones.firstOrNull { it.first == writerTone }?.second ?: writerTone
        val writerRequest = AiWriterRequest(
            topic = writerTopic.trim(),
            keyword = writerKeyword.trim(),
            audience = writerAudience.trim(),
            presetLabel = selectedWriterPreset.label,
            tone = writerTone,
            goal = writerGoal,
            pov = writerPov,
            formality = writerFormality,
            length = writerLength,
            language = writerLanguage.trim().ifBlank { "Indonesia" },
            structure = writerStructure,
            cta = writerCta,
            examples = writerExamples,
            contentType = writerContentType,
            instruction = writerInstruction.trim(),
            outputType = writerOutputType
        )
        val hasEditorInput = liveTitle.isNotEmpty() || liveContent.trim().isNotEmpty() || aiInstructionInput.trim().isNotEmpty()
        val hasWriterInput = writerTopic.trim().isNotEmpty()
        val hasImageInput = liveTitle.isNotEmpty() || liveContent.trim().isNotEmpty()
        val hasActiveInput = when (aiActiveTab) {
            0 -> hasWriterInput
            1 -> hasEditorInput
            else -> hasImageInput
        }
        val canRun = !uiState.isComposingAi && isAiConfigured && hasActiveInput
        val canCopyPrompt = !uiState.isComposingAi && hasActiveInput

        AlertDialog(
            onDismissRequest = {
                if (!uiState.isComposingAi && isUploadingAiImageTarget == null) {
                    showAiDialog = false
                    viewModel.clearAiComposeError()
                }
            },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (aiActiveTab) {
                                0 -> "AI Penulis"
                                1 -> "AI Editor"
                                else -> "AI Gambar"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (aiActiveTab == 2) "$activeModel • Perintah Gambar" else "$activeModel • Output HTML",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = {
                        showAiDialog = false
                        onOpenAiSettings()
                    }) {
                        Icon(Icons.Default.Settings, contentDescription = "Pengaturan AI")
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header tab switcher: AI Penulis | AI Editor
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf("Penulis", "Editor", "Gambar").forEachIndexed { tabIdx, tabLabel ->
                                FilterChip(
                                    selected = aiActiveTab == tabIdx,
                                    onClick = {
                                        aiActiveTab = tabIdx
                                        aiResult = null
                                        viewModel.clearAiComposeError()
                                    },
                                    label = {
                                        Text(
                                            text = tabLabel,
                                            modifier = Modifier.fillMaxWidth(),
                                            maxLines = 1,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                    },
                                    enabled = !uiState.isComposingAi,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (!isAiConfigured) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "API Key Gemini belum diisi. Ketuk ikon Pengaturan atau gunakan tombol Prompt.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    if (!uiState.aiComposeError.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = uiState.aiComposeError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (aiActiveTab == 0) {
                        // ===== TAB 0: AI PENULIS =====
                        // Card 1: Topik & Kata Kunci
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Topik & Kata Kunci",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                OutlinedTextField(
                                    value = writerKeyword,
                                    onValueChange = {
                                        writerKeyword = it
                                        topicSuggestions = emptyList()
                                        keywordSuggestions = emptyList()
                                        viewModel.clearAiComposeError()
                                    },
                                    label = { Text("Kata Kunci Utama (Opsional)") },
                                    placeholder = { Text("Contoh: cara merawat hp android") },
                                    singleLine = true,
                                    enabled = !uiState.isComposingAi,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            keywordSuggestions = emptyList()
                                            viewModel.suggestWriterTopics(
                                                keyword = writerKeyword.trim(),
                                                contentType = writerContentType,
                                                language = writerLanguage.trim().ifBlank { "Indonesia" },
                                                goal = writerGoal,
                                                modelId = activeModel,
                                                thinkingLevel = aiThinkingLevel
                                            ) { list ->
                                                topicSuggestions = list
                                            }
                                        },
                                        enabled = !uiState.isComposingAi && isAiConfigured && writerKeyword.trim().isNotEmpty(),
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Text("Saran Topik", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            topicSuggestions = emptyList()
                                            viewModel.suggestWriterKeywords(
                                                keyword = writerKeyword.trim(),
                                                language = writerLanguage.trim().ifBlank { "Indonesia" },
                                                modelId = activeModel,
                                                thinkingLevel = aiThinkingLevel
                                            ) { list ->
                                                keywordSuggestions = list
                                            }
                                        },
                                        enabled = !uiState.isComposingAi && isAiConfigured && writerKeyword.trim().isNotEmpty(),
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Text("Saran Kata Kunci", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                }

                                if (topicSuggestions.isNotEmpty()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Saran Topik (${topicSuggestions.size})",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                TextButton(
                                                    onClick = { topicSuggestions = emptyList() },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                                ) { Text("Tutup", style = MaterialTheme.typography.labelSmall) }
                                            }
                                            topicSuggestions.forEach { item ->
                                                Surface(
                                                    onClick = {
                                                        writerTopic = item.title
                                                        topicSuggestions = emptyList()
                                                        scope.launch { snackbarHostState.showSnackbar("Topik utama diisi dari saran AI.") }
                                                    },
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.surface,
                                                    tonalElevation = 1.dp,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(8.dp)) {
                                                        Text(
                                                            text = item.title,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                        if (item.hook.isNotBlank()) {
                                                            Text(
                                                                text = item.hook,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (keywordSuggestions.isNotEmpty()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Kata Kunci Ekor Panjang (${keywordSuggestions.size})",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                TextButton(
                                                    onClick = { keywordSuggestions = emptyList() },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                                ) { Text("Tutup", style = MaterialTheme.typography.labelSmall) }
                                            }
                                            keywordSuggestions.forEach { item ->
                                                Surface(
                                                    onClick = {
                                                        writerKeyword = item.keyword
                                                        keywordSuggestions = emptyList()
                                                        scope.launch { snackbarHostState.showSnackbar("Kata kunci utama diisi dari saran AI.") }
                                                    },
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.surface,
                                                    tonalElevation = 1.dp,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = item.keyword,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Medium,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        if (item.intent.isNotBlank()) {
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text(
                                                                text = item.intent,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = writerTopic,
                                    onValueChange = {
                                        writerTopic = it
                                        viewModel.clearAiComposeError()
                                    },
                                    label = { Text("Topik Utama *") },
                                    placeholder = { Text("Contoh: Tips merawat HP Android agar tetap awet") },
                                    singleLine = false,
                                    maxLines = 2,
                                    enabled = !uiState.isComposingAi,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = writerAudience,
                                    onValueChange = { writerAudience = it },
                                    label = { Text("Audiens Target (Opsional)") },
                                    placeholder = { Text("Contoh: pemula, pelajar, pengguna harian") },
                                    singleLine = true,
                                    enabled = !uiState.isComposingAi,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Card 2: Gaya & Format (Dropdown rapi)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Gaya & Format",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                CompactDropdownField(
                                    label = "Preset Gaya",
                                    selectedText = selectedWriterPreset.label,
                                    options = AiWriterTools.presets.map { it.label },
                                    enabled = !uiState.isComposingAi,
                                    onSelect = { chosenLabel ->
                                        val preset = AiWriterTools.presets.firstOrNull { it.label == chosenLabel }
                                            ?: return@CompactDropdownField
                                        writerPresetKey = preset.key
                                        writerTone = preset.tone
                                        writerGoal = preset.goal
                                        writerPov = preset.pov
                                        writerFormality = preset.formality
                                        writerLength = preset.length
                                        writerStructure = preset.structure
                                        writerCta = preset.cta
                                        writerExamples = preset.examples
                                        writerContentType = preset.contentType
                                        writerInstruction = preset.instruction
                                        aiResult = null
                                        viewModel.clearAiComposeError()
                                    }
                                )
                                CompactDropdownField(
                                    label = "Jenis Konten",
                                    selectedText = writerContentType,
                                    options = AiWriterTools.contentTypes,
                                    enabled = !uiState.isComposingAi,
                                    onSelect = { writerContentType = it }
                                )
                                CompactDropdownField(
                                    label = "Nada Tulisan",
                                    selectedText = selectedToneLabel,
                                    options = AiWriterTools.tones.map { it.second },
                                    enabled = !uiState.isComposingAi,
                                    onSelect = { chosenLabel ->
                                        AiWriterTools.tones.firstOrNull { it.second == chosenLabel }?.let {
                                            writerTone = it.first
                                        }
                                    }
                                )
                                CompactDropdownField(
                                    label = "Tujuan Konten",
                                    selectedText = writerGoal,
                                    options = (AiWriterTools.goals + writerGoal).distinct(),
                                    enabled = !uiState.isComposingAi,
                                    onSelect = { writerGoal = it }
                                )
                                CompactDropdownField(
                                    label = "Sudut Pandang",
                                    selectedText = writerPov,
                                    options = (AiWriterTools.povOptions + writerPov).distinct(),
                                    enabled = !uiState.isComposingAi,
                                    onSelect = { writerPov = it }
                                )
                                CompactDropdownField(
                                    label = "Formalitas",
                                    selectedText = writerFormality,
                                    options = (AiWriterTools.formalityOptions + writerFormality).distinct(),
                                    enabled = !uiState.isComposingAi,
                                    onSelect = { writerFormality = it }
                                )
                                CompactDropdownField(
                                    label = "Panjang Artikel",
                                    selectedText = writerLength,
                                    options = AiWriterTools.lengths,
                                    enabled = !uiState.isComposingAi,
                                    onSelect = { writerLength = it }
                                )

                                Text("Mode Output", style = MaterialTheme.typography.labelMedium)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AiWriterOutputType.entries.forEach { mode ->
                                        FilterChip(
                                            selected = writerOutputType == mode,
                                            onClick = {
                                                writerOutputType = mode
                                                aiResult = null
                                            },
                                            label = {
                                                Text(
                                                    text = mode.label,
                                                    modifier = Modifier.fillMaxWidth(),
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                                )
                                            },
                                            enabled = !uiState.isComposingAi,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        // Card 3: Opsi Lanjutan (Collapsible)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = { showAdvancedWriter = !showAdvancedWriter },
                                    color = androidx.compose.ui.graphics.Color.Transparent,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "Opsi Lanjutan",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "Bahasa: $writerLanguage" + if (writerInstruction.isNotBlank()) " • Ada instruksi khusus" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(
                                            imageVector = if (showAdvancedWriter) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = if (showAdvancedWriter) "Tutup opsi lanjutan" else "Buka opsi lanjutan"
                                        )
                                    }
                                }
                                if (showAdvancedWriter) {
                                    CompactDropdownField(
                                        label = "Format Tulisan",
                                        selectedText = writerStructure,
                                        options = (AiWriterTools.structureOptions + writerStructure).distinct(),
                                        enabled = !uiState.isComposingAi,
                                        onSelect = { writerStructure = it }
                                    )
                                    CompactDropdownField(
                                        label = "CTA (Ajakan Bertindak)",
                                        selectedText = writerCta,
                                        options = (AiWriterTools.ctaOptions + writerCta).distinct(),
                                        enabled = !uiState.isComposingAi,
                                        onSelect = { writerCta = it }
                                    )
                                    CompactDropdownField(
                                        label = "Contoh Praktis",
                                        selectedText = writerExamples,
                                        options = (AiWriterTools.exampleOptions + writerExamples).distinct(),
                                        enabled = !uiState.isComposingAi,
                                        onSelect = { writerExamples = it }
                                    )
                                    OutlinedTextField(
                                        value = writerLanguage,
                                        onValueChange = { writerLanguage = it },
                                        label = { Text("Bahasa Output") },
                                        singleLine = true,
                                        enabled = !uiState.isComposingAi,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = writerInstruction,
                                        onValueChange = { writerInstruction = it },
                                        label = { Text("Instruksi Tambahan (Opsional)") },
                                        placeholder = { Text("Contoh: sertakan contoh kasus lokal dan FAQ singkat") },
                                        maxLines = 3,
                                        enabled = !uiState.isComposingAi,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    } else if (aiActiveTab == 1) {
                        // ===== TAB 1: AI EDITOR =====
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Sumber Editor Aktif",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Judul: ${liveTitle.ifBlank { "(Belum ada judul)" }}",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 2
                                )
                                Text(
                                    text = if (liveCharCount > 0) {
                                        "Isi editor: $liveCharCount karakter (${if (isHtmlMode) "HTML" else "Teks"})"
                                    } else {
                                        "Isi editor: masih kosong"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Aksi Penyuntingan",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                CompactDropdownField(
                                    label = "Pilih Aksi AI",
                                    selectedText = aiSelectedAction.label,
                                    options = EditorAiAction.entries.map { it.label },
                                    enabled = !uiState.isComposingAi,
                                    onSelect = { chosenLabel ->
                                        EditorAiAction.entries.firstOrNull { it.label == chosenLabel }?.let { action ->
                                            aiSelectedAction = action
                                            aiResult = null
                                            viewModel.clearAiComposeError()
                                        }
                                    }
                                )
                                Text(
                                    text = aiSelectedAction.shortHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (aiSelectedAction == EditorAiAction.TRANSLATE) {
                                    CompactDropdownField(
                                        label = "Bahasa Tujuan",
                                        selectedText = aiTargetLanguage.ifBlank { "Indonesia" },
                                        options = EditorAiTools.translateLanguages,
                                        enabled = !uiState.isComposingAi,
                                        onSelect = { aiTargetLanguage = it }
                                    )
                                    OutlinedTextField(
                                        value = aiTargetLanguage,
                                        onValueChange = { aiTargetLanguage = it },
                                        label = { Text("Atau tulis bahasa lain") },
                                        singleLine = true,
                                        enabled = !uiState.isComposingAi,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (aiSelectedAction == EditorAiAction.TONE) {
                                    CompactDropdownField(
                                        label = "Nada Tulisan",
                                        selectedText = aiTargetTone,
                                        options = EditorAiTools.toneOptions,
                                        enabled = !uiState.isComposingAi,
                                        onSelect = { aiTargetTone = it }
                                    )
                                }

                                OutlinedTextField(
                                    value = aiInstructionInput,
                                    onValueChange = {
                                        aiInstructionInput = it
                                        viewModel.clearAiComposeError()
                                    },
                                    label = {
                                        Text(
                                            if (aiSelectedAction == EditorAiAction.CUSTOM) {
                                                "Instruksi untuk AI"
                                            } else {
                                                "Instruksi Tambahan (Opsional)"
                                            }
                                        )
                                    },
                                    placeholder = { Text("Contoh: pertahankan istilah teknis, tambahkan kesimpulan singkat") },
                                    maxLines = 3,
                                    enabled = !uiState.isComposingAi,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        // ===== TAB 2: AI GAMBAR (Pembuat Perintah Gambar) =====
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Sumber Artikel Aktif",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Judul: ${liveTitle.ifBlank { "(Belum ada judul)" }}",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 2
                                )
                                Text(
                                    text = if (liveCharCount > 0) {
                                        "Isi editor: $liveCharCount karakter (${if (isHtmlMode) "HTML" else "Teks"})"
                                    } else {
                                        "Isi editor: masih kosong"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Pengaturan Perintah Gambar",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                CompactDropdownField(
                                    label = "Modul Gambar",
                                    selectedText = imageModule.label,
                                    options = AiImageModule.entries.map { it.label },
                                    enabled = !uiState.isComposingAi,
                                    onSelect = { chosenLabel ->
                                        AiImageModule.entries.firstOrNull { it.label == chosenLabel }?.let {
                                            imageModule = it
                                            imagePlanResult = null
                                            attachedImageUrls.clear()
                                attachedImageUrls.clear()
                                        }
                                    }
                                )
                                if (imageModule == AiImageModule.BOTH || imageModule == AiImageModule.H2) {
                                    CompactDropdownField(
                                        label = "Maksimal Gambar H2",
                                        selectedText = "$imageMaxCount gambar",
                                        options = AiImagePlannerTools.maxImageOptions.map { "$it gambar" },
                                        enabled = !uiState.isComposingAi,
                                        onSelect = { chosen ->
                                            chosen.substringBefore(" ").toIntOrNull()?.let { imageMaxCount = it }
                                        }
                                    )
                                }
                                OutlinedTextField(
                                    value = imageAltLanguage,
                                    onValueChange = { imageAltLanguage = it },
                                    label = { Text("Bahasa Alt Text & Caption") },
                                    singleLine = true,
                                    enabled = !uiState.isComposingAi,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "Prompt gambar AI otomatis dibuat dalam bahasa Inggris agar optimal di Imagen, Midjourney, Flux, dan generator gambar lainnya.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        imagePlanResult?.let { plan ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Hasil Perintah Gambar",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        TextButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(plan.toCopyableText()))
                                                scope.launch { snackbarHostState.showSnackbar("Semua perintah gambar disalin.") }
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Salin Semua", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }

                                    if (plan.hasFeatured) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(10.dp),
                                            tonalElevation = 1.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "Gambar Unggulan (Featured)",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (plan.featuredPrompt.isNotBlank()) {
                                                    Text(
                                                        text = plan.featuredPrompt,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                                if (plan.featuredAlt.isNotBlank()) {
                                                    Text(
                                                        text = "Alt: ${plan.featuredAlt}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (plan.featuredCaption.isNotBlank()) {
                                                    Text(
                                                        text = "Caption: ${plan.featuredCaption}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                val featKey = "featured"
                                                val featUrl = attachedImageUrls[featKey]
                                                val featUploading = isUploadingAiImageTarget == featKey
                                                if (!featUrl.isNullOrBlank()) {
                                                    Text(
                                                        text = "✓ Siap: $featUrl",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    FilledTonalButton(
                                                        onClick = {
                                                            pendingAiImageTarget = featKey
                                                            aiImagePickerLauncher.launch("image/*")
                                                        },
                                                        enabled = isUploadingAiImageTarget == null,
                                                        modifier = Modifier.weight(1f),
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                                    ) {
                                                        if (featUploading) {
                                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                                        } else {
                                                            Text("Upload", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                                        }
                                                    }
                                                    FilledTonalButton(
                                                        onClick = { handleAiImagePaste(featKey) },
                                                        enabled = isUploadingAiImageTarget == null,
                                                        modifier = Modifier.weight(1f),
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                                    ) {
                                                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(14.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Tempel", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                                    }
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    if (plan.featuredPrompt.isNotBlank()) {
                                                        OutlinedButton(
                                                            onClick = {
                                                                clipboard.setText(AnnotatedString(plan.featuredPrompt))
                                                                scope.launch { snackbarHostState.showSnackbar("Prompt gambar unggulan disalin.") }
                                                            },
                                                            modifier = Modifier.weight(1f),
                                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                                        ) { Text("Salin Prompt", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                                    }
                                                    if (plan.featuredAlt.isNotBlank()) {
                                                        OutlinedButton(
                                                            onClick = {
                                                                clipboard.setText(AnnotatedString(plan.featuredAlt))
                                                                scope.launch { snackbarHostState.showSnackbar("Alt text disalin.") }
                                                            },
                                                            modifier = Modifier.weight(1f),
                                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                                        ) { Text("Salin Alt", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                                    }
                                                    if (!featUrl.isNullOrBlank()) {
                                                        TextButton(
                                                            onClick = { attachedImageUrls.remove(featKey); imagePlanResult?.let { plan -> viewModel.saveAiImagePlan(aiPostKey, plan, attachedImageUrls.toMap()) } },
                                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                                        ) { Text("Hapus", style = MaterialTheme.typography.labelSmall) }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    plan.placements.forEachIndexed { idx, p ->
                                        val num = if (p.h2Index > 0) p.h2Index else idx + 1
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(10.dp),
                                            tonalElevation = 1.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "H2 #$num: ${p.h2Heading}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (p.imagePrompt.isNotBlank()) {
                                                    Text(
                                                        text = p.imagePrompt,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                                if (p.altText.isNotBlank()) {
                                                    Text(
                                                        text = "Alt: ${p.altText}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (p.caption.isNotBlank()) {
                                                    Text(
                                                        text = "Caption: ${p.caption}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                val h2Key = "h2_$idx"
                                                val h2Url = attachedImageUrls[h2Key]
                                                val h2Uploading = isUploadingAiImageTarget == h2Key
                                                if (!h2Url.isNullOrBlank()) {
                                                    Text(
                                                        text = "✓ Siap: $h2Url",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    FilledTonalButton(
                                                        onClick = {
                                                            pendingAiImageTarget = h2Key
                                                            aiImagePickerLauncher.launch("image/*")
                                                        },
                                                        enabled = isUploadingAiImageTarget == null,
                                                        modifier = Modifier.weight(1f),
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                                    ) {
                                                        if (h2Uploading) {
                                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                                        } else {
                                                            Text("Upload", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                                        }
                                                    }
                                                    FilledTonalButton(
                                                        onClick = { handleAiImagePaste(h2Key) },
                                                        enabled = isUploadingAiImageTarget == null,
                                                        modifier = Modifier.weight(1f),
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                                    ) {
                                                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(14.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Tempel", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                                    }
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    if (p.imagePrompt.isNotBlank()) {
                                                        OutlinedButton(
                                                            onClick = {
                                                                clipboard.setText(AnnotatedString(p.imagePrompt))
                                                                scope.launch { snackbarHostState.showSnackbar("Prompt H2 #$num disalin.") }
                                                            },
                                                            modifier = Modifier.weight(1f),
                                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                                        ) { Text("Salin Prompt", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                                    }
                                                    if (p.altText.isNotBlank()) {
                                                        OutlinedButton(
                                                            onClick = {
                                                                clipboard.setText(AnnotatedString(p.altText))
                                                                scope.launch { snackbarHostState.showSnackbar("Alt text H2 #$num disalin.") }
                                                            },
                                                            modifier = Modifier.weight(1f),
                                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                                        ) { Text("Salin Alt", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                                    }
                                                    if (!h2Url.isNullOrBlank()) {
                                                        TextButton(
                                                            onClick = { attachedImageUrls.remove(h2Key); imagePlanResult?.let { plan -> viewModel.saveAiImagePlan(aiPostKey, plan, attachedImageUrls.toMap()) } },
                                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                                        ) { Text("Hapus", style = MaterialTheme.typography.labelSmall) }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    val attachedCount = (if (plan.hasFeatured && !attachedImageUrls["featured"].isNullOrBlank()) 1 else 0) +
                                        plan.placements.indices.count { !attachedImageUrls["h2_$it"].isNullOrBlank() }
                                    if (attachedCount > 0) {
                                        Button(
                                            onClick = {
                                                val h2Map = plan.placements.indices.mapNotNull { idx ->
                                                    attachedImageUrls["h2_$idx"]?.let { idx to it }
                                                }.toMap()
                                                val updatedHtml = AiImagePlannerTools.insertImagesIntoContent(
                                                    content = liveContent,
                                                    isHtmlMode = isHtmlMode,
                                                    featuredUrl = attachedImageUrls["featured"],
                                                    featuredAlt = plan.featuredAlt,
                                                    featuredCaption = plan.featuredCaption,
                                                    placements = plan.placements,
                                                    placementUrls = h2Map
                                                )
                                                viewModel.applyHtmlFromHtmlEditor(updatedHtml)
                                                showAiDialog = false
                                                scope.launch { snackbarHostState.showSnackbar("$attachedCount gambar berhasil disisipkan ke artikel (HTML Blogger).") }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Sisipkan $attachedCount Gambar ke Artikel")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Penalaran (symmetrical 3-column selector)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Penalaran Gemini",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ThinkingLevel.entries.forEach { level ->
                                    FilterChip(
                                        selected = aiThinkingLevel == level,
                                        onClick = { aiThinkingLevel = level },
                                        label = {
                                            Text(
                                                text = level.label,
                                                modifier = Modifier.fillMaxWidth(),
                                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                maxLines = 1
                                            )
                                        },
                                        enabled = !uiState.isComposingAi,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.isComposingAi) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("Memproses dengan Gemini…", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    aiResult?.let { res ->
                        if (aiActiveTab == 1 && res.action.isTitleList && res.titleSuggestions.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Pilih Salah Satu Judul",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    res.titleSuggestions.forEach { suggestion ->
                                        Surface(
                                            onClick = {
                                                viewModel.updateEditorTitle(suggestion)
                                                showAiDialog = false
                                                scope.launch { snackbarHostState.showSnackbar("Judul postingan diperbarui.") }
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            tonalElevation = 1.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = suggestion,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (res.htmlContent.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Pratinjau Hasil HTML",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    OutlinedTextField(
                                        value = res.htmlContent,
                                        onValueChange = {},
                                        readOnly = true,
                                        minLines = 4,
                                        maxLines = 7,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(res.htmlContent))
                                                scope.launch { snackbarHostState.showSnackbar("HTML hasil AI disalin.") }
                                            },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                        ) { Text("Salin", maxLines = 1) }
                                        OutlinedButton(
                                            onClick = {
                                                if (aiActiveTab == 0 && liveTitle.isBlank() && writerTopic.isNotBlank()) {
                                                    viewModel.updateEditorTitle(writerTopic.trim())
                                                }
                                                val combined = if (liveContent.isBlank()) {
                                                    res.htmlContent
                                                } else {
                                                    val baseHtml = if (!isHtmlMode && !HtmlFormatter.containsHtmlTags(liveContent)) {
                                                        HtmlFormatter.plainTextToHtml(liveContent)
                                                    } else {
                                                        liveContent
                                                    }
                                                    "$baseHtml\n\n${res.htmlContent}"
                                                }
                                                viewModel.applyHtmlFromHtmlEditor(combined)
                                                showAiDialog = false
                                                scope.launch { snackbarHostState.showSnackbar("Hasil HTML ditambahkan ke editor.") }
                                            },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                        ) { Text("Tambah", maxLines = 1) }
                                        Button(
                                            onClick = {
                                                if (aiActiveTab == 0 && liveTitle.isBlank() && writerTopic.isNotBlank()) {
                                                    viewModel.updateEditorTitle(writerTopic.trim())
                                                }
                                                viewModel.applyHtmlFromHtmlEditor(res.htmlContent)
                                                showAiDialog = false
                                                scope.launch { snackbarHostState.showSnackbar("Isi editor diperbarui ke HTML hasil AI.") }
                                            },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                        ) { Text("Ganti", maxLines = 1) }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        aiResult = null
                        when (aiActiveTab) {
                            0 -> viewModel.runWriterAiAction(
                                request = writerRequest,
                                modelId = activeModel,
                                thinkingLevel = aiThinkingLevel
                            ) { res ->
                                aiResult = res
                            }
                            1 -> viewModel.runEditorAiAction(
                                action = aiSelectedAction,
                                currentTitle = liveTitle,
                                sourceText = liveContent,
                                modelId = activeModel,
                                thinkingLevel = aiThinkingLevel,
                                targetLanguage = aiTargetLanguage,
                                targetTone = aiTargetTone,
                                customInstruction = aiInstructionInput
                            ) { res ->
                                aiResult = res
                            }
                            else -> {
                                imagePlanResult = null
                                viewModel.runImagePlanner(
                                    title = liveTitle,
                                    content = liveContent,
                                    module = imageModule,
                                    maxImages = imageMaxCount,
                                    language = imageAltLanguage.trim().ifBlank { "Indonesia" },
                                    modelId = activeModel,
                                    thinkingLevel = aiThinkingLevel,
                                    postKey = aiPostKey
                                ) { plan ->
                                    imagePlanResult = plan
                                }
                            }
                        }
                    },
                    enabled = canRun
                ) {
                    val label = when {
                        aiActiveTab == 2 && imagePlanResult != null -> "Ulangi"
                        aiActiveTab != 2 && aiResult != null -> "Ulangi"
                        aiActiveTab == 0 -> if (writerOutputType == AiWriterOutputType.OUTLINE) "Buat Outline" else "Buat Artikel"
                        aiActiveTab == 1 -> "Proses AI"
                        else -> "Buat Prompt"
                    }
                    Text(label)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(
                        onClick = {
                            val prompt = when (aiActiveTab) {
                                0 -> viewModel.buildWriterAiPrompt(writerRequest)
                                1 -> viewModel.buildEditorAiPrompt(
                                    action = aiSelectedAction,
                                    currentTitle = liveTitle,
                                    sourceText = liveContent,
                                    targetLanguage = aiTargetLanguage,
                                    targetTone = aiTargetTone,
                                    customInstruction = aiInstructionInput
                                )
                                else -> viewModel.buildImagePlannerPrompt(
                                    title = liveTitle,
                                    content = liveContent,
                                    module = imageModule,
                                    maxImages = imageMaxCount,
                                    language = imageAltLanguage.trim().ifBlank { "Indonesia" }
                                )
                            }
                            clipboard.setText(AnnotatedString(prompt))
                            scope.launch { snackbarHostState.showSnackbar("Prompt disalin ke papan klip.") }
                        },
                        enabled = canCopyPrompt
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Prompt")
                    }
                    TextButton(
                        onClick = {
                            showAiDialog = false
                            viewModel.clearAiComposeError()
                        },
                        enabled = !uiState.isComposingAi && isUploadingAiImageTarget == null
                    ) {
                        Text("Tutup")
                    }
                }
            }
        )
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactDropdownField(
    label: String,
    selectedText: String,
    options: List<String>,
    enabled: Boolean,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = enabled)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}
