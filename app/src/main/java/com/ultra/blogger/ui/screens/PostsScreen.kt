package com.ultra.blogger.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unpublished
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ultra.blogger.data.model.Post
import com.ultra.blogger.ui.components.StatusBadge
import com.ultra.blogger.ui.viewmodel.BlogStats
import com.ultra.blogger.util.HtmlFormatter
import com.ultra.blogger.util.PostStatsHelper

@Composable
fun PostsScreen(
    posts: List<Post>,
    blogStats: BlogStats,
    currentFilter: String,
    selectedLabel: String?,
    isSearchMode: Boolean,
    activeSearchQuery: String,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onFilterChange: (String) -> Unit,
    onLabelChange: (String?) -> Unit,
    onServerSearch: (String) -> Unit,
    onClearSearch: () -> Unit,
    onLoadMore: () -> Unit,
    onEditPost: (Post) -> Unit,
    onPublishPost: (Post) -> Unit,
    onRevertPost: (Post) -> Unit,
    onDeletePost: (Post, Boolean) -> Unit,
    onOpenPostExternal: (Post) -> Unit,
    onSharePost: (Post) -> Unit
) {
    var searchQuery by remember { mutableStateOf(activeSearchQuery) }
    var pendingDelete by remember { mutableStateOf<Post?>(null) }

    // Sinkronkan input pencarian saat ViewModel mereset mode pencarian (mis. ganti blog/refresh).
    LaunchedEffect(activeSearchQuery, isSearchMode) {
        if (!isSearchMode && activeSearchQuery.isEmpty() && searchQuery.isNotEmpty()) {
            searchQuery = ""
        } else if (isSearchMode && searchQuery != activeSearchQuery) {
            searchQuery = activeSearchQuery
        }
    }

    val availableLabels = remember(posts) {
        posts.flatMap { it.labels.orEmpty() }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }

    val filteredPosts = remember(posts, searchQuery, selectedLabel, isSearchMode) {
        posts.filter { post ->
            val matchesLabel = selectedLabel == null ||
                post.labels.orEmpty().any { it.equals(selectedLabel, ignoreCase = true) }
            val matchesQuery = isSearchMode || searchQuery.isBlank() ||
                post.title.contains(searchQuery, ignoreCase = true) ||
                post.labels.orEmpty().any { label -> label.contains(searchQuery, ignoreCase = true) }
            matchesLabel && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            TotalBlogStatsCard(stats = blogStats)
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    if (it.isBlank() && isSearchMode) {
                        onClearSearch()
                    }
                },
                leadingIcon = {
                    IconButton(onClick = { onServerSearch(searchQuery) }) {
                        Icon(Icons.Default.Search, contentDescription = "Cari di Server")
                    }
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank() || isSearchMode) {
                        IconButton(onClick = {
                            searchQuery = ""
                            onClearSearch()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Bersihkan Pencarian")
                        }
                    }
                },
                placeholder = { Text("Cari judul/label (Enter = seluruh arsip)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onServerSearch(searchQuery) }),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "ALL" to "Semua",
                    "LIVE" to "Terbit",
                    "DRAFT" to "Draf",
                    "SCHEDULED" to "Terjadwal"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = !isSearchMode && currentFilter == key,
                        onClick = {
                            searchQuery = ""
                            onFilterChange(key)
                        },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (availableLabels.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedLabel == null,
                        onClick = { onLabelChange(null) },
                        label = { Text("Semua Label") }
                    )
                    availableLabels.forEach { label ->
                        FilterChip(
                            selected = selectedLabel == label,
                            onClick = { onLabelChange(if (selectedLabel == label) null else label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        if (isSearchMode) {
            item {
                Text(
                    text = "Hasil pencarian server untuk \"$activeSearchQuery\" (${filteredPosts.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (filteredPosts.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Belum ada postingan.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(filteredPosts.distinctBy { it.id }, key = { it.id }) { post ->
                val snippet = remember(post.content) {
                    HtmlFormatter.toPlainText(post.content)
                }
                val dateText = remember(post.updated, post.published) {
                    PostStatsHelper.formatIsoDate(post.updated ?: post.published)
                }
                val statusLabel = when (post.status) {
                    "DRAFT" -> "Draf"
                    "SCHEDULED" -> "Terjadwal"
                    else -> "Terbit"
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditPost(post) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = post.title.ifBlank { "(Tanpa Judul)" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusBadge(
                                label = statusLabel,
                                isDraft = post.status == "DRAFT" || post.status == "SCHEDULED"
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

                        if (!post.labels.isNullOrEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Label: ${post.labels.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (post.status == "SCHEDULED") "Jadwal: $dateText" else "Diperbarui: $dateText",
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
                            if (!post.url.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { onOpenPostExternal(post) }) {
                                        Icon(
                                            Icons.Default.OpenInBrowser,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Lihat")
                                    }
                                    IconButton(onClick = { onSharePost(post) }) {
                                        Icon(Icons.Default.Share, contentDescription = "Bagikan")
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onEditPost(post) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit")
                                }
                                if (post.status == "DRAFT") {
                                    IconButton(onClick = { onPublishPost(post) }) {
                                        Icon(Icons.Default.Publish, contentDescription = "Publikasikan")
                                    }
                                } else {
                                    IconButton(onClick = { onRevertPost(post) }) {
                                        Icon(Icons.Default.Unpublished, contentDescription = "Jadikan Draf")
                                    }
                                }
                                IconButton(onClick = { pendingDelete = post }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus")
                                }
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
                        Text("Muat Lebih Banyak Postingan")
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(84.dp)) }
    }

    pendingDelete?.let { post ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus Postingan?") },
            text = { Text("Pilih apakah \"${post.title}\" dipindahkan ke sampah atau dihapus permanen.") },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        onDeletePost(post, false)
                        pendingDelete = null
                    }) { Text("Hapus Permanen", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = {
                        onDeletePost(post, true)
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

@Composable
private fun TotalBlogStatsCard(stats: BlogStats) {
    fun formatCount(value: Int, isExact: Boolean): String {
        val base = PostStatsHelper.formatNumber(value)
        return if (isExact || value == 0) base else "$base+"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.BarChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Statistik Total Blog",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (stats.isPageViewsAvailable) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatColumn("Total Tayangan", PostStatsHelper.formatNumber(stats.viewsAllTime))
                    StatColumn("30 Hari", PostStatsHelper.formatNumber(stats.views30Days))
                    StatColumn("7 Hari", PostStatsHelper.formatNumber(stats.views7Days))
                }
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatColumn("Postingan", formatCount(stats.totalPosts, stats.totalPostsIsExact))
                StatColumn("Halaman", formatCount(stats.totalPages, stats.totalPagesIsExact))
                StatColumn("Komentar", formatCount(stats.totalComments, stats.totalCommentsIsExact))
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
        )
    }
}
