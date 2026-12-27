package com.ultra.blogger.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unpublished
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.ultra.blogger.data.model.Page
import com.ultra.blogger.ui.components.StatusBadge
import com.ultra.blogger.util.HtmlFormatter
import com.ultra.blogger.util.PostStatsHelper

@Composable
fun PagesScreen(
    pages: List<Page>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onEditPage: (Page) -> Unit,
    onPublishPage: (Page) -> Unit,
    onRevertPage: (Page) -> Unit,
    onDeletePage: (Page, Boolean) -> Unit,
    onOpenPageExternal: (Page) -> Unit,
    onSharePage: (Page) -> Unit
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
        items(pages.distinctBy { it.id }, key = { it.id }) { page ->
            val snippet = remember(page.content) {
                HtmlFormatter.toPlainText(page.content)
            }
            val isDraft = page.status == "DRAFT"
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditPage(page) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(
                            label = if (isDraft) "Draf" else "Terbit",
                            isDraft = isDraft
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
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Diperbarui: ${PostStatsHelper.formatIsoDate(page.updated ?: page.published)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!page.url.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { onOpenPageExternal(page) }) {
                                    Icon(
                                        Icons.Default.OpenInBrowser,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Lihat")
                                }
                                IconButton(onClick = { onSharePage(page) }) {
                                    Icon(Icons.Default.Share, contentDescription = "Bagikan")
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onEditPage(page) }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Halaman")
                            }
                            if (isDraft) {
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
        }

        if (hasMore) {
            item {
                OutlinedButton(
                    onClick = onLoadMore,
                    enabled = !isLoadingMore,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    if (isLoadingMore) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Muat Lebih Banyak Halaman")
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
            text = { Text("Pilih apakah \"${page.title}\" dipindahkan ke sampah atau dihapus permanen.") },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        onDeletePage(page, false)
                        pendingDelete = null
                    }) { Text("Hapus Permanen", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = {
                        onDeletePage(page, true)
                        pendingDelete = null
                    }) { Text("Ke Sampah") }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Batal") }
            }
        )
    }
}
