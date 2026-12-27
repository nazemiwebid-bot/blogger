package com.example.bloggerstudio.ui.screens

import android.text.Html
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Unpublished
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.bloggerstudio.data.model.Page
import com.example.bloggerstudio.util.PostStatsHelper

@Composable
fun PagesScreen(
    pages: List<Page>,
    onEditPage: (Page) -> Unit,
    onPublishPage: (Page) -> Unit,
    onRevertPage: (Page) -> Unit,
    onDeletePage: (Page) -> Unit
) {
    var pendingDelete by remember { mutableStateOf<Page?>(null) }

    if (pages.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Belum ada halaman statis.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Tekan tombol + untuk membuat halaman (Tentang, Kontak, dll.).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(pages, key = { it.id }) { page ->
            val snippet = remember(page.content) {
                Html.fromHtml(page.content, Html.FROM_HTML_MODE_COMPACT).toString().trim()
            }
            val stats = remember(page.content) {
                PostStatsHelper.calculate(page.content)
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditPage(page) }
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = page.title.ifBlank { "(Tanpa Judul)" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        AssistChip(
                            onClick = {},
                            label = { Text(if (page.status == "DRAFT") "Draf" else "Terbit") }
                        )
                    }
                    if (snippet.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = snippet,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${PostStatsHelper.formatNumber(stats.wordCount)} kata • ${stats.readingTimeMinutes} mnt baca • Diperbarui ${PostStatsHelper.formatIsoDate(page.updated ?: page.published)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = { onEditPage(page) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Halaman")
                        }
                        if (page.status == "DRAFT") {
                            IconButton(onClick = { onPublishPage(page) }) {
                                Icon(Icons.Default.Publish, contentDescription = "Publikasikan")
                            }
                        } else {
                            IconButton(onClick = { onRevertPage(page) }) {
                                Icon(Icons.Default.Unpublished, contentDescription = "Jadikan Draf")
                            }
                        }
                        IconButton(onClick = { pendingDelete = page }) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus")
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(80.dp)) }
    }

    pendingDelete?.let { page ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus Halaman?") },
            text = { Text("Halaman "${page.title}" akan dipindahkan ke sampah.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePage(page)
                    pendingDelete = null
                }) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Batal") }
            }
        )
    }
}
