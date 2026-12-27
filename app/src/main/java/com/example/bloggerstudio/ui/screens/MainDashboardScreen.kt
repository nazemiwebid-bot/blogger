package com.example.bloggerstudio.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.example.bloggerstudio.data.model.Page
import com.example.bloggerstudio.data.model.Post
import com.example.bloggerstudio.ui.viewmodel.BloggerViewModel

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
    var selectedTab by remember { mutableIntStateOf(0) }
    var showBlogMenu by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.errorMessage, uiState.infoMessage) {
        val msg = uiState.errorMessage ?: uiState.infoMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Box {
                            TextButton(onClick = { showBlogMenu = true }) {
                                Text(
                                    text = uiState.selectedBlog?.name ?: "Pilih Blog",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Ganti Blog")
                            }
                            DropdownMenu(
                                expanded = showBlogMenu,
                                onDismissRequest = { showBlogMenu = false }
                            ) {
                                uiState.blogs.forEach { blog ->
                                    DropdownMenuItem(
                                        text = { Text(blog.name) },
                                        onClick = {
                                            viewModel.selectBlog(blog)
                                            showBlogMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.refreshAllForSelectedBlog() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Muat Ulang")
                        }
                        IconButton(onClick = onLogout) {
                            Icon(Icons.Default.Logout, contentDescription = "Keluar")
                        }
                    }
                )
                if (uiState.isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Article, contentDescription = null) },
                    label = { Text("Postingan") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Description, contentDescription = null) },
                    label = { Text("Halaman") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Comment, contentDescription = null) },
                    label = { Text("Komentar") }
                )
            }
        },
        floatingActionButton = {
            if (selectedTab == 0 || selectedTab == 1) {
                FloatingActionButton(
                    onClick = { if (selectedTab == 0) onCreatePost() else onCreatePage() }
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
            when (selectedTab) {
                0 -> PostsScreen(
                    posts = uiState.posts,
                    blogStats = uiState.blogStats,
                    currentFilter = uiState.postFilter,
                    onFilterChange = viewModel::setPostFilter,
                    onEditPost = onEditPost,
                    onPublishPost = { viewModel.publishPost(it.id) },
                    onRevertPost = { viewModel.revertPost(it.id) },
                    onDeletePost = { viewModel.deletePost(it.id) },
                    onOpenPostExternal = { post ->
                        post.url?.let { url ->
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    }
                )
                1 -> PagesScreen(
                    pages = uiState.pages,
                    onEditPage = onEditPage,
                    onPublishPage = { viewModel.publishPage(it.id) },
                    onRevertPage = { viewModel.revertPage(it.id) },
                    onDeletePage = { viewModel.deletePage(it.id) }
                )
                2 -> CommentsScreen(
                    comments = uiState.comments,
                    posts = uiState.posts,
                    currentFilter = uiState.commentFilter,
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
