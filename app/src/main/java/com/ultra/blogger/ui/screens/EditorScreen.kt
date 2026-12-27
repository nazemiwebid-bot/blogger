package com.ultra.blogger.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.ultra.blogger.ui.viewmodel.BloggerViewModel
import com.ultra.blogger.util.HtmlFormatter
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
    val uiState by viewModel.uiState.collectAsState()
    val editor = uiState.editor
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.errorMessage) {
        val msg = uiState.errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    val contentHasHtml = remember(editor.content) {
        HtmlFormatter.containsHtmlTags(editor.content)
    }

    var writerField by remember(editor.sessionId, contentHasHtml) {
        val initialText = if (contentHasHtml) "" else editor.content
        mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
    }

    val initialTitle = remember(editor.sessionId) { editor.title }
    val initialLabels = remember(editor.sessionId) { editor.labelsText }
    val initialContent = remember(editor.sessionId) { editor.content }
    val currentEffectiveContent = if (contentHasHtml) editor.content else writerField.text
    val hasUnsavedChanges = editor.title != initialTitle ||
        editor.labelsText != initialLabels ||
        currentEffectiveContent != initialContent
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val undoStack = remember(editor.sessionId) { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember(editor.sessionId) { mutableStateListOf<TextFieldValue>() }
    var lastTypingSnapshotMs by remember(editor.sessionId) { mutableLongStateOf(0L) }

    var showImageDialog by remember { mutableStateOf(false) }
    var imageUrlInput by remember { mutableStateOf("") }
    var imageAltInput by remember { mutableStateOf("") }
    var showLinkDialog by remember { mutableStateOf(false) }
    var linkUrlInput by remember { mutableStateOf("") }
    var linkTextInput by remember { mutableStateOf("") }

    // Auto-save draf lokal offline setelah berhenti mengetik 1,5 detik
    LaunchedEffect(editor.title, editor.content, editor.labelsText, hasUnsavedChanges) {
        if (hasUnsavedChanges && !editor.isSaving) {
            delay(1500L)
            viewModel.autoSaveLocalDraft(isPage = isPage)
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.uploadImageFromGallery(
                uri = uri,
                onUploaded = { uploadedUrl ->
                    imageUrlInput = uploadedUrl
                },
                onError = { /* Error tampil lewat Snackbar */ }
            )
        }
    }

    fun pushUndoSnapshot(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastTypingSnapshotMs <= 800L) return
        if (undoStack.lastOrNull()?.text != writerField.text) {
            if (undoStack.size >= 40) undoStack.removeAt(0)
            undoStack.add(writerField)
            redoStack.clear()
        }
        lastTypingSnapshotMs = now
    }

    fun applyNewWriterText(newText: String, cursorPos: Int) {
        pushUndoSnapshot(force = true)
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
            pushUndoSnapshot(force = isWordBreak)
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

    fun undo() {
        if (undoStack.isNotEmpty()) {
            redoStack.add(writerField)
            val prev = undoStack.removeAt(undoStack.lastIndex)
            val safeSel = TextRange(
                prev.selection.start.coerceIn(0, prev.text.length),
                prev.selection.end.coerceIn(0, prev.text.length)
            )
            writerField = prev.copy(selection = safeSel)
            viewModel.updateEditorContent(prev.text)
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            undoStack.add(writerField)
            val next = redoStack.removeAt(redoStack.lastIndex)
            val safeSel = TextRange(
                next.selection.start.coerceIn(0, next.text.length),
                next.selection.end.coerceIn(0, next.text.length)
            )
            writerField = next.copy(selection = safeSel)
            viewModel.updateEditorContent(next.text)
        }
    }

    fun openHtmlMode() {
        if (!contentHasHtml) {
            val converted = HtmlFormatter.plainTextToHtml(writerField.text)
            viewModel.updateEditorContent(converted)
        }
        onOpenHtmlEditor()
    }

    fun saveArticle(asDraft: Boolean, scheduledIso: String? = null) {
        if (editor.title.isBlank()) {
            viewModel.setError("Judul tidak boleh kosong.")
            return
        }
        val bodyToSave = if (contentHasHtml) {
            editor.content
        } else {
            HtmlFormatter.plainTextToHtml(writerField.text)
        }
        viewModel.updateEditorContent(bodyToSave)
        viewModel.saveEditor(
            isPage = isPage,
            asDraft = asDraft,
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
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(editor.itemUrl)))
                                            }
                                        )
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                            text = { Text("Bagikan Tautan") },
                                            onClick = {
                                                showMoreMenu = false
                                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_SUBJECT, editor.title)
                                                    putExtra(Intent.EXTRA_TEXT, "${editor.title}\n${editor.itemUrl}")
                                                }
                                                context.startActivity(Intent.createChooser(sendIntent, "Bagikan tautan"))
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
            // Banner pemulihan draf lokal offline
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

            // Toolbar format ringan + tombol buka Editor HTML terpisah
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
                    if (!contentHasHtml) {
                        IconButton(onClick = { undo() }, enabled = undoStack.isNotEmpty()) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                        }
                        IconButton(onClick = { redo() }, enabled = redoStack.isNotEmpty()) {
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

            if (contentHasHtml) {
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
            text = { Text("Perubahan yang belum disimpan ke Blogger akan tetap tersimpan sementara di draf lokal, atau buang sekarang.") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    viewModel.discardLocalDraft()
                    onNavigateBack()
                }) { Text("Buang") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Lanjut Menulis") }
            }
        )
    }

    if (showImageDialog) {
        AlertDialog(
            onDismissRequest = { showImageDialog = false },
            title = { Text("Sisipkan Gambar") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { imagePickerLauncher.launch("image/*") },
                        enabled = !editor.isUploadingImage,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (editor.isUploadingImage) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mengunggah...")
                        } else {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Upload dari Galeri HP")
                        }
                    }
                    OutlinedTextField(
                        value = imageUrlInput,
                        onValueChange = { imageUrlInput = it },
                        label = { Text("URL Gambar (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = imageAltInput,
                        onValueChange = { imageAltInput = it },
                        label = { Text("Teks Alternatif (alt)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (imageUrlInput.isNotBlank()) {
                        val url = imageUrlInput.trim()
                        val alt = imageAltInput.trim()
                        insertWriterSnippet("\n\n![$alt]($url)\n\n")
                    }
                    imageUrlInput = ""
                    imageAltInput = ""
                    showImageDialog = false
                }) { Text("Sisipkan") }
            },
            dismissButton = {
                TextButton(onClick = { showImageDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showLinkDialog) {
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            title = { Text("Sisipkan Tautan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = linkTextInput,
                        onValueChange = { linkTextInput = it },
                        label = { Text("Teks Tautan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = linkUrlInput,
                        onValueChange = { linkUrlInput = it },
                        label = { Text("URL Tujuan (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (linkUrlInput.isNotBlank()) {
                        val url = linkUrlInput.trim()
                        val label = linkTextInput.ifBlank { url }.trim()
                        insertWriterSnippet("[$label]($url)")
                    }
                    linkTextInput = ""
                    linkUrlInput = ""
                    showLinkDialog = false
                }) { Text("Sisipkan") }
            },
            dismissButton = {
                TextButton(onClick = { showLinkDialog = false }) { Text("Batal") }
            }
        )
    }
}
