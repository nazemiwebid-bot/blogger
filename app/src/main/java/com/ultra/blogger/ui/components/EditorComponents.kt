package com.ultra.blogger.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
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
    onUrlChange: (String) -> Unit,
    onAltChange: (String) -> Unit,
    onPickFromGallery: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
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
