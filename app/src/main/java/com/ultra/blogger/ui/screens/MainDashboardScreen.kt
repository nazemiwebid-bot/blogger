package com.ultra.blogger.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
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
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ultra.blogger.data.local.ImageUploadConfig
import com.ultra.blogger.data.model.Page
import com.ultra.blogger.data.model.Post
import com.ultra.blogger.ui.viewmodel.BloggerViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboardScreen(
    viewModel: BloggerViewModel,
    onCreatePost: () -> Unit,
    onEditPost: (Post) -> Unit,
    onCreatePage: () -> Unit,
    onEditPage: (Page) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val selectedTab = uiState.activeSection
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showUploadSettings by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.errorMessage, uiState.infoMessage) {
        val msg = uiState.errorMessage ?: uiState.infoMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    val drawerItemColors = NavigationDrawerItemDefaults.colors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurface
    )

    val sectionTitle = when (selectedTab) {
        0 -> "Postingan"
        1 -> "Halaman"
        else -> "Komentar"
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.widthIn(max = 300.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Icon(
                                imageVector = Icons.Default.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = uiState.selectedBlog?.name ?: "Ultra Blogger",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!uiState.currentUserName.isNullOrBlank()) {
                                Text(
                                    text = uiState.currentUserName ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else if (!uiState.selectedBlog?.url.isNullOrBlank()) {
                                Text(
                                    text = uiState.selectedBlog?.url ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Menu",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                    )
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Article, contentDescription = null) },
                        label = { Text("Postingan") },
                        selected = selectedTab == 0 && uiState.selectedBlog != null,
                        onClick = {
                            viewModel.setActiveSection(0)
                            scope.launch { drawerState.close() }
                        },
                        colors = drawerItemColors,
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Description, contentDescription = null) },
                        label = { Text("Halaman") },
                        selected = selectedTab == 1 && uiState.selectedBlog != null,
                        onClick = {
                            viewModel.setActiveSection(1)
                            scope.launch { drawerState.close() }
                        },
                        colors = drawerItemColors,
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Comment, contentDescription = null) },
                        label = { Text("Komentar") },
                        selected = selectedTab == 2 && uiState.selectedBlog != null,
                        onClick = {
                            viewModel.setActiveSection(2)
                            scope.launch { drawerState.close() }
                        },
                        colors = drawerItemColors,
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )

                    if (uiState.blogs.size > 1) {
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Pilih Blog",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                        )
                        uiState.blogs.forEach { blog ->
                            val isSelected = blog.id == uiState.selectedBlog?.id
                            NavigationDrawerItem(
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Default.Check else Icons.Default.Web,
                                        contentDescription = null
                                    )
                                },
                                label = {
                                    Text(
                                        text = blog.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                selected = isSelected,
                                onClick = {
                                    viewModel.selectBlog(blog)
                                    scope.launch { drawerState.close() }
                                },
                                colors = drawerItemColors,
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.CloudUpload, contentDescription = null) },
                        label = { Text("Pengaturan Upload Gambar") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showUploadSettings = true
                        },
                        colors = drawerItemColors,
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                        label = { Text("Muat Ulang Data") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            viewModel.refreshAllForSelectedBlog()
                        },
                        colors = drawerItemColors,
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Logout, contentDescription = null) },
                        label = { Text("Ganti Akun / Keluar") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onLogout()
                        },
                        colors = drawerItemColors,
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                }
            }
        }
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Buka Menu")
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = if (uiState.selectedBlog == null) "Ultra Blogger" else sectionTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                uiState.selectedBlog?.name?.let { blogName ->
                                    Text(
                                        text = blogName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(onClick = { viewModel.refreshAllForSelectedBlog() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Muat Ulang")
                            }
                        }
                    )
                    if (uiState.isLoading) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            floatingActionButton = {
                if (uiState.selectedBlog != null && (selectedTab == 0 || selectedTab == 1)) {
                    FloatingActionButton(
                        onClick = { if (selectedTab == 0) onCreatePost() else onCreatePage() },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = if (selectedTab == 0) "Tulis Postingan Baru" else "Buat Halaman Baru"
                        )
                    }
                }
            }
        ) { padding ->
            Box(modifier = Modifier.padding(padding)) {
                if (uiState.selectedBlog == null) {
                    NoBlogsEmptyState(
                        currentUserName = uiState.currentUserName,
                        isLoading = uiState.isLoading,
                        onRetry = { viewModel.reloadBlogs() },
                        onSwitchAccount = onLogout,
                        onLoadByUrl = { url -> viewModel.addBlogByUrl(url) }
                    )
                } else {
                    when (selectedTab) {
                        0 -> PostsScreen(
                            posts = uiState.posts,
                            blogStats = uiState.blogStats,
                            currentFilter = uiState.postFilter,
                            selectedLabel = uiState.selectedLabelFilter,
                            isSearchMode = uiState.isSearchMode,
                            activeSearchQuery = uiState.activeSearchQuery,
                            hasMore = uiState.postsNextPageToken != null && !uiState.isSearchMode,
                            isLoadingMore = uiState.isLoadingMore,
                            onFilterChange = viewModel::setPostFilter,
                            onLabelChange = viewModel::setLabelFilter,
                            onServerSearch = viewModel::searchPostsOnServer,
                            onClearSearch = viewModel::clearPostSearch,
                            onLoadMore = viewModel::loadMorePosts,
                            onEditPost = onEditPost,
                            onPublishPost = { viewModel.publishPost(it.id) },
                            onRevertPost = { viewModel.revertPost(it.id) },
                            onDeletePost = { post, useTrash -> viewModel.deletePost(post.id, useTrash) },
                            onOpenPostExternal = { post ->
                                post.url?.let { url ->
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            },
                            onSharePost = { post ->
                                post.url?.let { url -> shareTextLink(context, post.title, url) }
                            }
                        )
                        1 -> PagesScreen(
                            pages = uiState.pages,
                            hasMore = uiState.pagesNextPageToken != null,
                            isLoadingMore = uiState.isLoadingMore,
                            onLoadMore = viewModel::loadMorePages,
                            onEditPage = onEditPage,
                            onPublishPage = { viewModel.publishPage(it.id) },
                            onRevertPage = { viewModel.revertPage(it.id) },
                            onDeletePage = { page, useTrash -> viewModel.deletePage(page.id, useTrash) },
                            onOpenPageExternal = { page ->
                                page.url?.let { url ->
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            },
                            onSharePage = { page ->
                                page.url?.let { url -> shareTextLink(context, page.title, url) }
                            }
                        )
                        2 -> CommentsScreen(
                            comments = uiState.comments,
                            posts = uiState.posts,
                            currentFilter = uiState.commentFilter,
                            hasMore = uiState.commentsNextPageToken != null,
                            isLoadingMore = uiState.isLoadingMore,
                            onLoadMore = viewModel::loadMoreComments,
                            onFilterChange = viewModel::setCommentFilter,
                            onApprove = viewModel::approveComment,
                            onMarkSpam = viewModel::markCommentAsSpam,
                            onRemoveContent = viewModel::removeCommentContent,
                            onDelete = viewModel::deleteComment
                        )
                    }
                }
            }
        }
    }

    if (showUploadSettings) {
        ImageUploadSettingsDialog(
            currentConfig = uiState.imageUploadConfig,
            onDismiss = { showUploadSettings = false },
            onSave = { config ->
                viewModel.saveImageUploadConfig(config)
                showUploadSettings = false
            }
        )
    }
}

private fun shareTextLink(context: Context, title: String, url: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, "$title\n$url")
    }
    context.startActivity(Intent.createChooser(sendIntent, "Bagikan tautan"))
}

@Composable
private fun ImageUploadSettingsDialog(
    currentConfig: ImageUploadConfig,
    onDismiss: () -> Unit,
    onSave: (ImageUploadConfig) -> Unit
) {
    var provider by remember(currentConfig) { mutableStateOf(currentConfig.provider) }
    var cloudName by remember(currentConfig) { mutableStateOf(currentConfig.cloudinaryCloudName) }
    var uploadPreset by remember(currentConfig) { mutableStateOf(currentConfig.cloudinaryUploadPreset) }
    var imgurClientId by remember(currentConfig) { mutableStateOf(currentConfig.imgurClientId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pengaturan Upload Gambar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Blogger API v3 tidak menyediakan upload media langsung. Pilih hosting gratis untuk tombol galeri.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = provider == "CLOUDINARY",
                        onClick = { provider = "CLOUDINARY" },
                        label = { Text("Cloudinary") }
                    )
                    FilterChip(
                        selected = provider == "IMGUR",
                        onClick = { provider = "IMGUR" },
                        label = { Text("Imgur") }
                    )
                }
                if (provider == "CLOUDINARY") {
                    OutlinedTextField(
                        value = cloudName,
                        onValueChange = { cloudName = it },
                        label = { Text("Cloud Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = uploadPreset,
                        onValueChange = { uploadPreset = it },
                        label = { Text("Unsigned Upload Preset") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = imgurClientId,
                        onValueChange = { imgurClientId = it },
                        label = { Text("Imgur Client-ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        ImageUploadConfig(
                            provider = provider,
                            cloudinaryCloudName = cloudName,
                            cloudinaryUploadPreset = uploadPreset,
                            imgurClientId = imgurClientId
                        )
                    )
                }
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun NoBlogsEmptyState(
    currentUserName: String?,
    isLoading: Boolean,
    onRetry: () -> Unit,
    onSwitchAccount: () -> Unit,
    onLoadByUrl: (String) -> Unit
) {
    var blogUrl by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Web,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Tidak ada blog ditemukan",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        if (!currentUserName.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Akun Blogger terhubung: $currentUserName",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Akun Google yang dipilih belum memiliki blog aktif di Blogger, atau blog Anda dikelola di akun Google lain.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onRetry,
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.size(8.dp))
            Text("Muat Ulang Daftar Blog")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onSwitchAccount,
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Logout, contentDescription = null)
            Spacer(modifier = Modifier.size(8.dp))
            Text("Ganti Akun Google")
        }

        Spacer(modifier = Modifier.height(20.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Coba Buka Blog via URL",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Masukkan alamat blogspot atau domain kustom Anda (misalnya https://namablog.blogspot.com).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = blogUrl,
                    onValueChange = { blogUrl = it },
                    label = { Text("URL Blog") },
                    placeholder = { Text("https://namablog.blogspot.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { onLoadByUrl(blogUrl) },
                    enabled = blogUrl.isNotBlank() && !isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Muat Blog")
                }
            }
        }
    }
}
