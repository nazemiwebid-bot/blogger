package com.ultra.blogger.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ultra.blogger.ui.theme.HtmlEditorAccent
import com.ultra.blogger.ui.theme.HtmlEditorBg
import com.ultra.blogger.ui.theme.HtmlEditorGutterBg
import com.ultra.blogger.ui.theme.HtmlEditorLineNum
import com.ultra.blogger.ui.theme.HtmlEditorText
import com.ultra.blogger.ui.theme.HtmlEditorToolbarBg
import com.ultra.blogger.ui.viewmodel.BloggerViewModel
import com.ultra.blogger.util.HtmlFormatter
import com.ultra.blogger.util.PostStatsHelper

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EditorScreen(
    viewModel: BloggerViewModel,
    isPage: Boolean,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val editor = uiState.editor

    var selectedTab by remember { mutableIntStateOf(0) }
    var contentField by remember(editor.editingId) {
        mutableStateOf(TextFieldValue(editor.content))
    }
    var showStatsPanel by remember { mutableStateOf(true) }
    var htmlWordWrap by remember { mutableStateOf(true) }

    val undoStack = remember(editor.editingId) { mutableStateListOf<String>() }
    val redoStack = remember(editor.editingId) { mutableStateListOf<String>() }

    var showImageDialog by remember { mutableStateOf(false) }
    var imageUrlInput by remember { mutableStateOf("") }
    var imageAltInput by remember { mutableStateOf("") }
    var showLinkDialog by remember { mutableStateOf(false) }
    var linkUrlInput by remember { mutableStateOf("") }
    var linkTextInput by remember { mutableStateOf("") }

    val liveStats = remember(contentField.text) {
        PostStatsHelper.calculate(contentField.text)
    }

    fun pushUndoSnapshot() {
        val current = contentField.text
        if (undoStack.lastOrNull() != current) {
            if (undoStack.size >= 30) undoStack.removeAt(0)
            undoStack.add(current)
            redoStack.clear()
        }
    }

    fun applyNewText(newText: String, cursorPos: Int) {
        pushUndoSnapshot()
        contentField = TextFieldValue(newText, TextRange(cursorPos.coerceIn(0, newText.length)))
        viewModel.updateEditorContent(newText)
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            redoStack.add(contentField.text)
            val prev = undoStack.removeAt(undoStack.lastIndex)
            contentField = TextFieldValue(prev, TextRange(prev.length))
            viewModel.updateEditorContent(prev)
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            undoStack.add(contentField.text)
            val next = redoStack.removeAt(redoStack.lastIndex)
            contentField = TextFieldValue(next, TextRange(next.length))
            viewModel.updateEditorContent(next)
        }
    }

    fun wrapSelection(prefix: String, suffix: String) {
        val text = contentField.text
        val start = contentField.selection.min
        val end = contentField.selection.max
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

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = when {
                                isPage && editor.editingId == null -> "Halaman Baru"
                                isPage -> "Edit Halaman"
                                editor.editingId == null -> "Postingan Baru"
                                else -> "Edit Postingan"
                            }
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                        }
                    },
                    actions = {
                        OutlinedButton(
                            onClick = { viewModel.saveEditor(isPage = isPage, asDraft = true, onSaved = onNavigateBack) },
                            enabled = !editor.isSaving,
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Draf")
                        }
                        Button(
                            onClick = { viewModel.saveEditor(isPage = isPage, asDraft = false, onSaved = onNavigateBack) },
                            enabled = !editor.isSaving,
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Terbit")
                        }
                    }
                )
                if (editor.isSaving) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.BarChart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPage) {
                                    "Statistik Halaman (${editor.statusLabel})"
                                } else {
                                    "Statistik Postingan (${editor.statusLabel})"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        IconButton(
                            onClick = { showStatsPanel = !showStatsPanel },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = if (showStatsPanel) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Tampilkan/Sembunyikan Statistik"
                            )
                        }
                    }

                    AnimatedVisibility(visible = showStatsPanel) {
                        Column(modifier = Modifier.padding(top = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                if (!isPage) {
                                    EditorStatBadge("Komentar", editor.commentCount)
                                }
                                EditorStatBadge("Kata", PostStatsHelper.formatNumber(liveStats.wordCount))
                                EditorStatBadge("Karakter", PostStatsHelper.formatNumber(liveStats.charCount))
                                EditorStatBadge("Baca", "${liveStats.readingTimeMinutes} mnt")
                                EditorStatBadge("Gambar", liveStats.imageCount.toString())
                                EditorStatBadge("Tautan", liveStats.linkCount.toString())
                            }
                            if (!editor.publishedAt.isNullOrBlank() || !editor.updatedAt.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Terbit: ${PostStatsHelper.formatIsoDate(editor.publishedAt)}  •  Diperbarui: ${PostStatsHelper.formatIsoDate(editor.updatedAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = editor.title,
                onValueChange = viewModel::updateEditorTitle,
                label = { Text(if (isPage) "Judul Halaman" else "Judul Postingan") },
                singleLine = true,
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
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Tulis") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Mode HTML") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Pratinjau") })
            }

            when (selectedTab) {
                0 -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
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

                    OutlinedTextField(
                        value = contentField,
                        onValueChange = {
                            if (it.text != contentField.text) pushUndoSnapshot()
                            contentField = it
                            viewModel.updateEditorContent(it.text)
                        },
                        placeholder = { Text("Mulai menulis artikel blog Anda...") },
                        textStyle = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(bottom = 10.dp)
                    )
                }

                1 -> {
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(bottom = 10.dp)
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
                            Text(
                                text = lineNumbersText,
                                color = HtmlEditorLineNum,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                modifier = Modifier
                                    .background(HtmlEditorGutterBg)
                                    .padding(horizontal = 8.dp, vertical = 12.dp)
                            )

                            val editorModifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp, vertical = 12.dp)
                                .let { base -> if (!htmlWordWrap) base.horizontalScroll(horizontalScroll) else base }

                            Box(modifier = editorModifier) {
                                if (contentField.text.isEmpty()) {
                                    Text(
                                        text = "<!-- Tulis kode HTML blog Anda di sini -->",
                                        color = HtmlEditorLineNum,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp,
                                        lineHeight = 20.sp
                                    )
                                }
                                BasicTextField(
                                    value = contentField,
                                    onValueChange = {
                                        if (it.text != contentField.text) pushUndoSnapshot()
                                        contentField = it
                                        viewModel.updateEditorContent(it.text)
                                    },
                                    textStyle = TextStyle(
                                        color = HtmlEditorText,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp,
                                        lineHeight = 20.sp
                                    ),
                                    cursorBrush = SolidColor(HtmlEditorAccent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight()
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
                                text = "HTML • ${if (htmlWordWrap) "Wrap ON" else "Scroll X"}",
                                color = HtmlEditorAccent,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "Baris: ${liveStats.lineCount} | Kata: ${liveStats.wordCount} | Kar: ${liveStats.charCount}",
                                color = HtmlEditorLineNum,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                else -> {
                    val htmlDoc = remember(editor.title, contentField.text) {
                        """
                        <!DOCTYPE html>
                        <html>
                        <head>
                          <meta name="viewport" content="width=device-width, initial-scale=1.0">
                          <style>
                            body { font-family: -apple-system, Roboto, sans-serif; padding: 14px; line-height: 1.65; color: #1f2328; background: #ffffff; }
                            h1 { font-size: 1.55em; margin-bottom: 0.5em; }
                            h2, h3 { color: #24292f; margin-top: 1.2em; }
                            img { max-width: 100%; height: auto; border-radius: 6px; margin: 8px 0; }
                            pre { background: #1e1e2e; color: #e6edf3; padding: 12px; overflow-x: auto; border-radius: 8px; }
                            code { font-family: monospace; }
                            blockquote { border-left: 4px solid #ff5722; margin: 12px 0; padding: 6px 12px; color: #555; background: #fff5f2; border-radius: 4px; }
                            table { width: 100%; border-collapse: collapse; margin: 12px 0; }
                            th, td { border: 1px solid #d0d7de; padding: 8px; text-align: left; }
                            th { background: #f6f8fa; }
                            a { color: #ff5722; }
                          </style>
                        </head>
                        <body>
                          <h1>${editor.title}</h1>
                          ${contentField.text}
                        </body>
                        </html>
                        """.trimIndent()
                    }
                    AndroidView(
                        factory = { context ->
                            WebView(context).apply {
                                settings.javaScriptEnabled = false
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                            }
                        },
                        update = { webView ->
                            webView.loadDataWithBaseURL(null, htmlDoc, "text/html", "UTF-8", null)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            }
        }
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
private fun EditorStatBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f)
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
