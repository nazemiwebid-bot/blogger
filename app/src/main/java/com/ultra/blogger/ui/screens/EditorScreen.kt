package com.ultra.blogger.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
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
fun EditorScreen(
    viewModel: BloggerViewModel,
    isPage: Boolean,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val editor = uiState.editor

    var selectedTab by remember(editor.sessionId) { mutableIntStateOf(0) }
    var contentField by remember(editor.sessionId) {
        mutableStateOf(TextFieldValue(editor.content))
    }
    var htmlWordWrap by remember { mutableStateOf(true) }

    val initialTitle = remember(editor.sessionId) { editor.title }
    val initialContent = remember(editor.sessionId) { editor.content }
    val initialLabels = remember(editor.sessionId) { editor.labelsText }
    val hasUnsavedChanges = editor.title != initialTitle ||
        contentField.text != initialContent ||
        editor.labelsText != initialLabels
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

    fun pushUndoSnapshot(force: Boolean = false, snapshot: TextFieldValue = contentField) {
        val now = System.currentTimeMillis()
        val shouldRecord = force || (now - lastTypingSnapshotMs > 800L)
        if (!shouldRecord) return
        if (undoStack.lastOrNull()?.text != snapshot.text) {
            if (undoStack.size >= 40) undoStack.removeAt(0)
            undoStack.add(snapshot)
            redoStack.clear()
        }
        lastTypingSnapshotMs = now
    }

    fun applyNewText(newText: String, cursorPos: Int) {
        pushUndoSnapshot(force = true)
        val clamped = cursorPos.coerceIn(0, newText.length)
        contentField = TextFieldValue(newText, TextRange(clamped))
        viewModel.updateEditorContent(newText)
    }

    fun onContentTyped(newValue: TextFieldValue) {
        if (newValue.text != contentField.text) {
            val delta = newValue.text.length - contentField.text.length
            val isWordBreak = delta == 1 && newValue.text.getOrNull(newValue.selection.start - 1)?.let {
                it == ' ' || it == '\n'
            } == true
            pushUndoSnapshot(force = isWordBreak)
        }
        contentField = newValue
        viewModel.updateEditorContent(newValue.text)
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            redoStack.add(contentField)
            val prev = undoStack.removeAt(undoStack.lastIndex)
            val safeSel = TextRange(
                prev.selection.start.coerceIn(0, prev.text.length),
                prev.selection.end.coerceIn(0, prev.text.length)
            )
            contentField = prev.copy(selection = safeSel)
            viewModel.updateEditorContent(prev.text)
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            undoStack.add(contentField)
            val next = redoStack.removeAt(redoStack.lastIndex)
            val safeSel = TextRange(
                next.selection.start.coerceIn(0, next.text.length),
                next.selection.end.coerceIn(0, next.text.length)
            )
            contentField = next.copy(selection = safeSel)
            viewModel.updateEditorContent(next.text)
        }
    }

    fun wrapSelection(prefix: String, suffix: String) {
        val text = contentField.text
        val start = contentField.selection.min.coerceIn(0, text.length)
        val end = contentField.selection.max.coerceIn(0, text.length)
        val selected = text.substring(start, end)
        val replacement = "$prefix$selected$suffix"
        val newText = text.replaceRange(start, end, replacement)
        val newCursor = if (selected.isEmpty()) start + prefix.length else start + replacement.length
        applyNewText(newText, newCursor)
    }

    fun insertAtCursor(snippet: String) {
        val text = contentField.text
        val pos = contentField.selection.max.coerceIn(0, text.length)
        val newText = text.replaceRange(pos, pos, snippet)
        applyNewText(newText, pos + snippet.length)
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
                            onClick = { viewModel.saveEditor(isPage = isPage, asDraft = true, onSaved = onNavigateBack) },
                            enabled = !editor.isSaving
                        ) {
                            Text("Draf")
                        }
                        Button(
                            onClick = { viewModel.saveEditor(isPage = isPage, asDraft = false, onSaved = onNavigateBack) },
                            enabled = !editor.isSaving,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Text("Terbit")
                        }
                    }
                )
                if (editor.isSaving) {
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

            Spacer(modifier = Modifier.height(8.dp))
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Tulis") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Mode HTML") })
            }

            when (selectedTab) {
                0 -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { undo() }, enabled = undoStack.isNotEmpty()) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                            }
                            IconButton(onClick = { redo() }, enabled = redoStack.isNotEmpty()) {
                                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                            }
                            IconButton(onClick = { wrapSelection("<b>", "</b>") }) {
                                Icon(Icons.Default.FormatBold, contentDescription = "Tebal")
                            }
                            IconButton(onClick = { wrapSelection("<i>", "</i>") }) {
                                Icon(Icons.Default.FormatItalic, contentDescription = "Miring")
                            }
                            IconButton(onClick = { wrapSelection("<u>", "</u>") }) {
                                Icon(Icons.Default.FormatUnderlined, contentDescription = "Garis Bawah")
                            }
                            TextButton(onClick = { wrapSelection("<h2>", "</h2>\n") }) { Text("H2") }
                            TextButton(onClick = { wrapSelection("<h3>", "</h3>\n") }) { Text("H3") }
                            TextButton(onClick = { wrapSelection("<p>", "</p>\n") }) { Text("P") }
                            IconButton(onClick = { showLinkDialog = true }) {
                                Icon(Icons.Default.Link, contentDescription = "Sisipkan Link")
                            }
                            IconButton(onClick = { showImageDialog = true }) {
                                Icon(Icons.Default.Image, contentDescription = "Sisipkan Gambar")
                            }
                            IconButton(onClick = { wrapSelection("<blockquote>", "</blockquote>\n") }) {
                                Icon(Icons.Default.FormatQuote, contentDescription = "Kutipan")
                            }
                            IconButton(onClick = { insertAtCursor("<ul>\n  <li>Item 1</li>\n  <li>Item 2</li>\n</ul>\n") }) {
                                Icon(Icons.Default.FormatListBulleted, contentDescription = "Daftar")
                            }
                            IconButton(onClick = { wrapSelection("<pre><code>", "</code></pre>\n") }) {
                                Icon(Icons.Default.Code, contentDescription = "Blok Kode")
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    OutlinedTextField(
                        value = contentField,
                        onValueChange = { onContentTyped(it) },
                        placeholder = { Text("Mulai menulis artikel blog Anda...") },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            lineHeight = 25.sp
                        ),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        shape = RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(bottom = 8.dp)
                    )
                }

                else -> {
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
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
                                val formatted = HtmlFormatter.prettyPrint(contentField.text)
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
                            HtmlTagChip("<b>") { wrapSelection("<b>", "</b>") }
                            HtmlTagChip("<i>") { wrapSelection("<i>", "</i>") }
                            HtmlTagChip("<u>") { wrapSelection("<u>", "</u>") }
                            HtmlTagChip("<h2>") { wrapSelection("<h2>", "</h2>\n") }
                            HtmlTagChip("<h3>") { wrapSelection("<h3>", "</h3>\n") }
                            HtmlTagChip("<p>") { wrapSelection("<p>", "</p>\n") }
                            HtmlTagChip("<br>") { insertAtCursor("<br />\n") }
                            HtmlTagChip("<div>") { wrapSelection("<div>\n  ", "\n</div>\n") }
                            HtmlTagChip("<a>") { showLinkDialog = true }
                            HtmlTagChip("<img>") { showImageDialog = true }
                            HtmlTagChip("<ul>") { insertAtCursor("<ul>\n  <li>Item 1</li>\n  <li>Item 2</li>\n</ul>\n") }
                            HtmlTagChip("<ol>") { insertAtCursor("<ol>\n  <li>Langkah 1</li>\n  <li>Langkah 2</li>\n</ol>\n") }
                            HtmlTagChip("<blockquote>") { wrapSelection("<blockquote>", "</blockquote>\n") }
                            HtmlTagChip("<pre>") { wrapSelection("<pre><code>", "</code></pre>\n") }
                            HtmlTagChip("<table>") {
                                insertAtCursor(
                                    "<table>\n  <thead>\n    <tr><th>Kolom 1</th><th>Kolom 2</th></tr>\n  </thead>\n  <tbody>\n    <tr><td>Data 1</td><td>Data 2</td></tr>\n  </tbody>\n</table>\n"
                                )
                            }
                            HtmlTagChip("<!-- -->") { wrapSelection("<!-- ", " -->") }
                        }

                        val verticalScroll = rememberScrollState()
                        val horizontalScroll = rememberScrollState()
                        val lineCount = remember(contentField.text) {
                            contentField.text.lines().size.coerceAtLeast(1)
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
                                        .padding(horizontal = 8.dp, vertical = 12.dp)
                                )
                            }

                            val editorModifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .let { base -> if (!htmlWordWrap) base.horizontalScroll(horizontalScroll) else base }

                            Box(modifier = editorModifier) {
                                if (contentField.text.isEmpty()) {
                                    Text(
                                        text = "<!-- Tulis kode HTML blog Anda di sini -->",
                                        color = HtmlEditorLineNum,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 14.sp,
                                        lineHeight = 22.sp
                                    )
                                }
                                BasicTextField(
                                    value = contentField,
                                    onValueChange = { onContentTyped(it) },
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
                                .padding(horizontal = 12.dp, vertical = 6.dp),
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
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Buang Perubahan?") },
            text = { Text("Perubahan yang belum disimpan akan hilang. Simpan sebagai draf terlebih dahulu jika diperlukan.") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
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
            title = { Text("Sisipkan Gambar dari URL") },
            text = {
                Column {
                    OutlinedTextField(
                        value = imageUrlInput,
                        onValueChange = { imageUrlInput = it },
                        label = { Text("URL Gambar (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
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
                Column {
                    OutlinedTextField(
                        value = linkTextInput,
                        onValueChange = { linkTextInput = it },
                        label = { Text("Teks Tautan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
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
private fun HtmlTagChip(tag: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(
            text = tag,
            color = HtmlEditorText,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp
        )
    }
}
