package com.ultra.blogger.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.ui.platform.LocalContext
import com.ultra.blogger.util.HtmlFormatter
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unpublished
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.ultra.blogger.R

@Composable
fun StatusBadge(
    label: String,
    isDraft: Boolean = false,
    isWarning: Boolean = false,
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        isWarning -> MaterialTheme.colorScheme.errorContainer
        isDraft -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = when {
        isWarning -> MaterialTheme.colorScheme.onErrorContainer
        isDraft -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

class TextUndoRedoController(private val maxHistory: Int = 40) {
    private val undoStack = mutableStateListOf<TextFieldValue>()
    private val redoStack = mutableStateListOf<TextFieldValue>()
    private val lastSnapshotMs = mutableLongStateOf(0L)

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun pushSnapshot(current: TextFieldValue, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastSnapshotMs.longValue <= 800L) return
        if (undoStack.lastOrNull()?.text != current.text) {
            if (undoStack.size >= maxHistory) undoStack.removeAt(0)
            undoStack.add(current)
            redoStack.clear()
        }
        lastSnapshotMs.longValue = now
    }

    fun undo(current: TextFieldValue): TextFieldValue? {
        if (undoStack.isEmpty()) return null
        redoStack.add(current)
        val prev = undoStack.removeAt(undoStack.lastIndex)
        val safeSel = TextRange(
            prev.selection.start.coerceIn(0, prev.text.length),
            prev.selection.end.coerceIn(0, prev.text.length)
        )
        return prev.copy(selection = safeSel)
    }

    fun redo(current: TextFieldValue): TextFieldValue? {
        if (redoStack.isEmpty()) return null
        undoStack.add(current)
        val next = redoStack.removeAt(redoStack.lastIndex)
        val safeSel = TextRange(
            next.selection.start.coerceIn(0, next.text.length),
            next.selection.end.coerceIn(0, next.text.length)
        )
        return next.copy(selection = safeSel)
    }
}

@Composable
fun InsertImageDialog(
    imageUrl: String,
    imageAlt: String,
    isUploading: Boolean,
    errorMessage: String? = null,
    onUrlChange: (String) -> Unit,
    onAltChange: (String) -> Unit,
    onPickFromGallery: () -> Unit,
    onPasteImageUri: ((Uri) -> Unit)? = null,
    onClipboardError: ((String) -> Unit)? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val noImageMsg = stringResource(R.string.dialog_clipboard_no_image)

    AlertDialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        title = { Text(stringResource(R.string.dialog_insert_image_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onPickFromGallery,
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isUploading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.dialog_uploading))
                    } else {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.dialog_upload_gallery))
                    }
                }
                if (onPasteImageUri != null) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clip = clipboard?.primaryClip
                            if (clip == null || clip.itemCount == 0) {
                                onClipboardError?.invoke(noImageMsg)
                                return@OutlinedButton
                            }
                            val item = clip.getItemAt(0)
                            val uri = item.uri
                            if (uri != null) {
                                val mime = try {
                                    context.contentResolver.getType(uri).orEmpty()
                                } catch (_: Exception) {
                                    ""
                                }
                                val isImage = mime.startsWith("image/", ignoreCase = true) ||
                                    clip.description.hasMimeType("image/*")
                                if (isImage) {
                                    onPasteImageUri(uri)
                                    return@OutlinedButton
                                }
                            }
                            val text = item.coerceToText(context)?.toString()?.trim().orEmpty()
                            val safeUrl = HtmlFormatter.sanitizeUrl(text)
                            if (safeUrl != null) {
                                onUrlChange(safeUrl)
                            } else {
                                onClipboardError?.invoke(noImageMsg)
                            }
                        },
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.dialog_paste_clipboard_image))
                    }
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = imageUrl,
                    onValueChange = onUrlChange,
                    label = { Text(stringResource(R.string.label_image_url)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = imageAlt,
                    onValueChange = onAltChange,
                    label = { Text(stringResource(R.string.label_image_alt)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !isUploading && imageUrl.isNotBlank()
            ) { Text(stringResource(R.string.action_insert)) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isUploading
            ) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
fun InsertLinkDialog(
    linkText: String,
    linkUrl: String,
    errorMessage: String? = null,
    onTextChange: (String) -> Unit,
    onUrlChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_insert_link_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = linkText,
                    onValueChange = onTextChange,
                    label = { Text(stringResource(R.string.label_link_text)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = linkUrl,
                    onValueChange = onUrlChange,
                    label = { Text(stringResource(R.string.label_link_url)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.action_insert)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
fun ItemActionsMenu(
    hasUrl: Boolean,
    isDraft: Boolean,
    isScheduled: Boolean = false,
    onOpenExternal: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onPublish: () -> Unit,
    onRevert: () -> Unit,
    onDelete: () -> Unit,
    commentCount: Int? = null,
    onViewComments: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Menu opsi"
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            if (hasUrl) {
                DropdownMenuItem(
                    text = { Text("Lihat") },
                    leadingIcon = { Icon(Icons.Default.OpenInBrowser, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onOpenExternal()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Bagikan") },
                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onShare()
                    }
                )
            }
            if (onViewComments != null) {
                val commentLabel = if (commentCount != null && commentCount > 0) {
                    "Komentar ($commentCount)"
                } else {
                    "Komentar"
                }
                DropdownMenuItem(
                    text = { Text(commentLabel) },
                    leadingIcon = { Icon(Icons.Default.Comment, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onViewComments()
                    }
                )
            }
            DropdownMenuItem(
                text = { Text("Edit") },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                onClick = {
                    expanded = false
                    onEdit()
                }
            )
            if (isDraft || isScheduled) {
                DropdownMenuItem(
                    text = { Text("Publikasikan") },
                    leadingIcon = { Icon(Icons.Default.Publish, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onPublish()
                    }
                )
            }
            if (!isDraft) {
                DropdownMenuItem(
                    text = { Text("Jadikan Draf") },
                    leadingIcon = { Icon(Icons.Default.Unpublished, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onRevert()
                    }
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                onClick = {
                    expanded = false
                    onDelete()
                }
            )
        }
    }
}
