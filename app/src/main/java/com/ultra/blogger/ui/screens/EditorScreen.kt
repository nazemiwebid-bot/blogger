package com.ultra.blogger.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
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
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val editor = uiState.editor
    val snackbarHostState = remember { SnackbarHostState() }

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
}
