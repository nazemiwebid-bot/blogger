package com.ultra.blogger.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultra.blogger.ui.theme.HtmlEditorAccent
import com.ultra.blogger.ui.theme.HtmlEditorBg
import com.ultra.blogger.ui.theme.HtmlEditorGutterBg
import com.ultra.blogger.ui.theme.HtmlEditorLineNum
import com.ultra.blogger.ui.theme.HtmlEditorText
import com.ultra.blogger.ui.theme.HtmlEditorToolbarBg
import com.ultra.blogger.ui.viewmodel.BloggerViewModel
import com.ultra.blogger.util.HtmlFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HtmlEditorScreen(
    viewModel: BloggerViewModel,
    onNavigateBack: () -> Unit
) {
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

    val initialHtml = remember(editor.sessionId) { editor.content }
    var htmlField by remember(editor.sessionId) {
        mutableStateOf(TextFieldValue(initialHtml, TextRange(initialHtml.length)))
    }
    var htmlWordWrap by remember { mutableStateOf(true) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val undoStack = remember(editor.sessionId) { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember(editor.sessionId) { mutableStateListOf<TextFieldValue>() }
    var lastTypingSnapshotMs by remember(editor.sessionId) { mutableLongStateOf(0L) }

    var showImageDialog by remember { mutableStateOf(false) }
    var imageUrlInput by remember { mutableStateOf("") }
    var imageAltInput by remember { mutableStateOf("") }
    var showLinkDialog by remember { mutableStateOf(false) }
    var linkUrlInput by remember { mutableStateOf("") }
    var linkTextInput by remember { mutableStateOf("") }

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

    val hasChanges = htmlField.text != initialHtml

    fun pushUndoSnapshot(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastTypingSnapshotMs <= 800L) return
        if (undoStack.lastOrNull()?.text != htmlField.text) {
            if (undoStack.size >= 40) undoStack.removeAt(0)
            undoStack.add(htmlField)
            redoStack.clear()
        }
        lastTypingSnapshotMs = now
    }

    fun applyNewText(newText: String, cursorPos: Int) {
        pushUndoSnapshot(force = true)
        val clamped = cursorPos.coerceIn(0, newText.length)
        htmlField = TextFieldValue(newText, TextRange(clamped))
    }

    fun onHtmlTyped(newValue: TextFieldValue) {
        if (newValue.text != htmlField.text) {
            val delta = newValue.text.length - htmlField.text.length
            val isWordBreak = delta == 1 && newValue.text.getOrNull(newValue.selection.start - 1)?.let {
                it == ' ' || it == '\n' || it == '>'
            } == true
            pushUndoSnapshot(force = isWordBreak)
        }
        htmlField = newValue
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            redoStack.add(htmlField)
            val prev = undoStack.removeAt(undoStack.lastIndex)
            val safeSel = TextRange(
                prev.selection.start.coerceIn(0, prev.text.length),
                prev.selection.end.coerceIn(0, prev.text.length)
            )
            htmlField = prev.copy(selection = safeSel)
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            undoStack.add(htmlField)
            val next = redoStack.removeAt(redoStack.lastIndex)
            val safeSel = TextRange(
                next.selection.start.coerceIn(0, next.text.length),
                next.selection.end.coerceIn(0, next.text.length)
            )
            htmlField = next.copy(selection = safeSel)
        }
    }

    fun wrapSelection(prefix: String, suffix: String) {
        val text = htmlField.text
        val start = htmlField.selection.min.coerceIn(0, text.length)
        val end = htmlField.selection.max.coerceIn(0, text.length)
        val selected = text.substring(start, end)
        val replacement = "$prefix$selected$suffix"
        val newText = text.replaceRange(start, end, replacement)
        val newCursor = if (selected.isEmpty()) start + prefix.length else start + replacement.length
        applyNewText(newText, newCursor)
    }

    fun insertAtCursor(snippet: String) {
        val text = htmlField.text
        val pos = htmlField.selection.max.coerceIn(0, text.length)
        val newText = text.replaceRange(pos, pos, snippet)
        applyNewText(newText, pos + snippet.length)
    }

    fun saveAndReturn() {
        viewModel.applyHtmlFromHtmlEditor(htmlField.text)
        onNavigateBack()
    }

    fun handleBack() {
        if (hasChanges) {
            showDiscardDialog = true
        } else {
            onNavigateBack()
        }
    }

    BackHandler { handleBack() }

    Scaffold(
        containerColor = HtmlEditorBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = HtmlEditorToolbarBg,
                    titleContentColor = HtmlEditorText,
                    navigationIconContentColor = HtmlEditorText
                ),
                navigationIcon = {
                    IconButton(onClick = { handleBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                title = {
                    Column {
                        Text("Editor HTML", fontSize = 17.sp, color = HtmlEditorText)
                        if (editor.title.isNotBlank()) {
                            Text(
                                text = editor.title,
                                fontSize = 11.sp,
                                color = HtmlEditorLineNum,
                                maxLines = 1
                            )
                        }
                    }
                },
                actions = {
                    Button(
                        onClick = { saveAndReturn() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HtmlEditorAccent,
                            contentColor = HtmlEditorBg
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Terapkan", fontSize = 13.sp)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .background(HtmlEditorBg)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HtmlEditorToolbarBg)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { undo() }, enabled = undoStack.isNotEmpty()) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo",
                        tint = if (undoStack.isNotEmpty()) HtmlEditorText else HtmlEditorLineNum
                    )
                }
                IconButton(onClick = { redo() }, enabled = redoStack.isNotEmpty()) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo",
                        tint = if (redoStack.isNotEmpty()) HtmlEditorText else HtmlEditorLineNum
                    )
                }
                TextButton(onClick = {
                    val formatted = HtmlFormatter.prettyPrint(htmlField.text)
                    applyNewText(formatted, formatted.length)
                }) {
                    Icon(
                        Icons.Default.AutoFixHigh,
                        contentDescription = null,
                        tint = HtmlEditorAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Rapikan", color = HtmlEditorAccent, fontSize = 12.sp)
                }
                IconButton(onClick = { htmlWordWrap = !htmlWordWrap }) {
                    Icon(
                        Icons.AutoMirrored.Filled.WrapText,
                        contentDescription = "Word Wrap",
                        tint = if (htmlWordWrap) HtmlEditorAccent else HtmlEditorLineNum
                    )
                }
                HtmlCodeChip("<b>") { wrapSelection("<b>", "</b>") }
                HtmlCodeChip("<i>") { wrapSelection("<i>", "</i>") }
                HtmlCodeChip("<u>") { wrapSelection("<u>", "</u>") }
                HtmlCodeChip("<h2>") { wrapSelection("<h2>", "</h2>\n") }
                HtmlCodeChip("<h3>") { wrapSelection("<h3>", "</h3>\n") }
                HtmlCodeChip("<p>") { wrapSelection("<p>", "</p>\n") }
                HtmlCodeChip("<br>") { insertAtCursor("<br />\n") }
                HtmlCodeChip("<div>") { wrapSelection("<div>\n  ", "\n</div>\n") }
                HtmlCodeChip("<a>") { showLinkDialog = true }
                HtmlCodeChip("<img>") { showImageDialog = true }
                HtmlCodeChip("<ul>") { insertAtCursor("<ul>\n  <li>Item 1</li>\n  <li>Item 2</li>\n</ul>\n") }
                HtmlCodeChip("<ol>") { insertAtCursor("<ol>\n  <li>Langkah 1</li>\n  <li>Langkah 2</li>\n</ol>\n") }
                HtmlCodeChip("<blockquote>") { wrapSelection("<blockquote>", "</blockquote>\n") }
                HtmlCodeChip("<pre>") { wrapSelection("<pre><code>", "</code></pre>\n") }
                HtmlCodeChip("<table>") {
                    insertAtCursor(
                        "<table>\n  <thead>\n    <tr><th>Kolom 1</th><th>Kolom 2</th></tr>\n  </thead>\n  <tbody>\n    <tr><td>Data 1</td><td>Data 2</td></tr>\n  </tbody>\n</table>\n"
                    )
                }
                HtmlCodeChip("<!-- -->") { wrapSelection("<!-- ", " -->") }
            }

            val verticalScroll = rememberScrollState()
            val horizontalScroll = rememberScrollState()
            val lineCount = remember(htmlField.text) {
                htmlField.text.lines().size.coerceAtLeast(1)
            }
            val lineNumbersText = remember(lineCount) {
                (1..lineCount).joinToString("\n")
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(verticalScroll)
            ) {
                if (!htmlWordWrap) {
                    Text(
                        text = lineNumbersText,
                        color = HtmlEditorLineNum,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                        modifier = Modifier
                            .background(HtmlEditorGutterBg)
                            .padding(horizontal = 8.dp, vertical = 14.dp)
                    )
                }

                val editorModifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .let { base -> if (!htmlWordWrap) base.horizontalScroll(horizontalScroll) else base }

                Box(modifier = editorModifier) {
                    if (htmlField.text.isEmpty()) {
                        Text(
                            text = "<!-- Tulis kode HTML di sini -->",
                            color = HtmlEditorLineNum,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            lineHeight = 22.sp
                        )
                    }
                    BasicTextField(
                        value = htmlField,
                        onValueChange = { onHtmlTyped(it) },
                        textStyle = TextStyle(
                            color = HtmlEditorText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp,
                            lineHeight = 22.sp
                        ),
                        cursorBrush = SolidColor(HtmlEditorAccent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HtmlEditorToolbarBg)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "HTML • ${if (htmlWordWrap) "Wrap ON" else "Scroll X + Nomor Baris"}",
                    color = HtmlEditorAccent,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Baris: $lineCount",
                    color = HtmlEditorLineNum,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Terapkan Perubahan HTML?") },
            text = { Text("Anda mengubah kode HTML. Terapkan ke artikel atau buang perubahan?") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    saveAndReturn()
                }) { Text("Terapkan") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onNavigateBack()
                }) { Text("Buang") }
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
                        insertAtCursor("<img src=\"$url\" alt=\"$alt\" style=\"max-width:100%;\" />\n")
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
                        insertAtCursor("<a href=\"$url\" target=\"_blank\">$label</a>")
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

@Composable
private fun HtmlCodeChip(tag: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(
            text = tag,
            color = HtmlEditorText,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp
        )
    }
}
