package com.example.bloggerstudio.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.bloggerstudio.data.api.RetrofitClient
import com.example.bloggerstudio.data.local.AppPreferences
import com.example.bloggerstudio.data.model.Blog
import com.example.bloggerstudio.data.model.Comment
import com.example.bloggerstudio.data.model.Page
import com.example.bloggerstudio.data.model.Post
import com.example.bloggerstudio.data.repository.BloggerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BlogStats(
    val viewsAllTime: Long = 0,
    val views30Days: Long = 0,
    val views7Days: Long = 0,
    val totalPosts: Int = 0,
    val totalPages: Int = 0,
    val totalComments: Int = 0,
    val isPageViewsAvailable: Boolean = false
)

data class EditorState(
    val editingId: String? = null,
    val title: String = "",
    val content: String = "",
    val labelsText: String = "",
    val isDraft: Boolean = false,
    val statusLabel: String = "Baru",
    val commentCount: String = "0",
    val publishedAt: String? = null,
    val updatedAt: String? = null,
    val postUrl: String? = null,
    val isSaving: Boolean = false
)

data class BloggerUiState(
    val isAuthenticated: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val blogs: List<Blog> = emptyList(),
    val selectedBlog: Blog? = null,
    val blogStats: BlogStats = BlogStats(),
    val posts: List<Post> = emptyList(),
    val pages: List<Page> = emptyList(),
    val comments: List<Comment> = emptyList(),
    val postFilter: String = "ALL",
    val commentFilter: String = "ALL",
    val editor: EditorState = EditorState()
)

class BloggerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = BloggerRepository()
    private val prefs = AppPreferences(application.applicationContext)

    private val _uiState = MutableStateFlow(BloggerUiState())
    val uiState: StateFlow<BloggerUiState> = _uiState.asStateFlow()

    fun getCurrentToken(): String? = RetrofitClient.getAccessToken()

    fun onAccessTokenReceived(token: String) {
        RetrofitClient.setAccessToken(token)
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            repository.fetchBlogs().onSuccess { blogs ->
                if (blogs.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isAuthenticated = true,
                            blogs = emptyList(),
                            errorMessage = "Tidak ada blog ditemukan di akun Google ini."
                        )
                    }
                    return@onSuccess
                }
                val savedBlogId = prefs.selectedBlogId.firstOrNull()
                val chosen = blogs.find { it.id == savedBlogId } ?: blogs.first()
                _uiState.update {
                    it.copy(
                        isAuthenticated = true,
                        blogs = blogs,
                        selectedBlog = chosen,
                        isLoading = false
                    )
                }
                refreshAllForSelectedBlog()
            }.onFailure { err ->
                RetrofitClient.setAccessToken(null)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isAuthenticated = false,
                        errorMessage = "Gagal memuat blog: ${err.localizedMessage}"
                    )
                }
            }
        }
    }

    fun selectBlog(blog: Blog) {
        _uiState.update { it.copy(selectedBlog = blog) }
        viewModelScope.launch {
            prefs.saveSelectedBlogId(blog.id)
        }
        refreshAllForSelectedBlog()
    }

    fun refreshAllForSelectedBlog() {
        val blog = _uiState.value.selectedBlog ?: return
        val blogId = blog.id
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val postsRes = repository.fetchPosts(blogId, _uiState.value.postFilter)
            val pagesRes = repository.fetchPages(blogId)
            val commentsRes = repository.fetchComments(blogId, _uiState.value.commentFilter)
            val viewsRes = repository.fetchPageViews(blogId)

            val posts = postsRes.getOrElse { _uiState.value.posts }
            val pages = pagesRes.getOrElse { _uiState.value.pages }
            val comments = commentsRes.getOrElse { _uiState.value.comments }

            val viewsMap = viewsRes.getOrNull()?.counts
                ?.associate { it.timeRange.lowercase() to (it.count.toLongOrNull() ?: 0L) }
                ?: emptyMap()

            val stats = BlogStats(
                viewsAllTime = viewsMap["all"] ?: 0L,
                views30Days = viewsMap["30days"] ?: 0L,
                views7Days = viewsMap["7days"] ?: 0L,
                totalPosts = blog.posts?.totalItems ?: posts.size,
                totalPages = blog.pages?.totalItems ?: pages.size,
                totalComments = comments.size,
                isPageViewsAvailable = viewsRes.isSuccess && viewsMap.isNotEmpty()
            )

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    posts = posts,
                    pages = pages,
                    comments = comments,
                    blogStats = stats,
                    errorMessage = postsRes.exceptionOrNull()?.localizedMessage
                        ?: pagesRes.exceptionOrNull()?.localizedMessage
                        ?: commentsRes.exceptionOrNull()?.localizedMessage
                )
            }
        }
    }

    fun setPostFilter(filter: String) {
        _uiState.update { it.copy(postFilter = filter) }
        val blogId = _uiState.value.selectedBlog?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.fetchPosts(blogId, filter)
                .onSuccess { list -> _uiState.update { it.copy(posts = list, isLoading = false) } }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
        }
    }

    fun setCommentFilter(filter: String) {
        _uiState.update { it.copy(commentFilter = filter) }
        val blogId = _uiState.value.selectedBlog?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.fetchComments(blogId, filter)
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            comments = list,
                            blogStats = it.blogStats.copy(totalComments = list.size),
                            isLoading = false
                        )
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
        }
    }

    // ===== EDITOR HELPERS =====
    fun prepareNewPostEditor() {
        _uiState.update {
            it.copy(editor = EditorState(statusLabel = "Baru"))
        }
    }

    fun prepareEditPostEditor(post: Post) {
        _uiState.update {
            it.copy(
                editor = EditorState(
                    editingId = post.id,
                    title = post.title,
                    content = post.content,
                    labelsText = post.labels?.joinToString(", ") ?: "",
                    isDraft = post.status == "DRAFT",
                    statusLabel = if (post.status == "DRAFT") "Draf" else "Terbit",
                    commentCount = post.replies?.totalItems ?: "0",
                    publishedAt = post.published,
                    updatedAt = post.updated,
                    postUrl = post.url
                )
            )
        }
    }

    fun prepareNewPageEditor() {
        _uiState.update {
            it.copy(editor = EditorState(statusLabel = "Baru"))
        }
    }

    fun prepareEditPageEditor(page: Page) {
        _uiState.update {
            it.copy(
                editor = EditorState(
                    editingId = page.id,
                    title = page.title,
                    content = page.content,
                    labelsText = "",
                    isDraft = page.status == "DRAFT",
                    statusLabel = if (page.status == "DRAFT") "Draf" else "Terbit",
                    publishedAt = page.published,
                    updatedAt = page.updated,
                    postUrl = page.url
                )
            )
        }
    }

    fun updateEditorTitle(value: String) {
        _uiState.update { it.copy(editor = it.editor.copy(title = value)) }
    }

    fun updateEditorContent(value: String) {
        _uiState.update { it.copy(editor = it.editor.copy(content = value)) }
    }

    fun updateEditorLabels(value: String) {
        _uiState.update { it.copy(editor = it.editor.copy(labelsText = value)) }
    }

    fun saveEditor(isPage: Boolean, asDraft: Boolean, onSaved: () -> Unit) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val editor = _uiState.value.editor
        if (editor.title.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Judul tidak boleh kosong.") }
            return
        }

        _uiState.update { it.copy(editor = it.editor.copy(isSaving = true), errorMessage = null) }
        viewModelScope.launch {
            val result = if (isPage) {
                repository.savePage(
                    blogId = blogId,
                    pageId = editor.editingId,
                    title = editor.title.trim(),
                    content = editor.content,
                    asDraft = asDraft
                )
            } else {
                val labels = editor.labelsText
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                repository.savePost(
                    blogId = blogId,
                    postId = editor.editingId,
                    title = editor.title.trim(),
                    content = editor.content,
                    labels = labels,
                    asDraft = asDraft
                )
            }

            result.onSuccess {
                _uiState.update {
                    it.copy(
                        editor = it.editor.copy(isSaving = false),
                        infoMessage = if (asDraft) "Disimpan sebagai draf." else "Berhasil dipublikasikan!"
                    )
                }
                refreshAllForSelectedBlog()
                onSaved()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        editor = it.editor.copy(isSaving = false),
                        errorMessage = "Gagal menyimpan: ${err.localizedMessage}"
                    )
                }
            }
        }
    }

    // ===== POST ACTIONS =====
    fun publishPost(postId: String) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        viewModelScope.launch {
            repository.publishPost(blogId, postId)
                .onSuccess {
                    _uiState.update { it.copy(infoMessage = "Postingan dipublikasikan.") }
                    refreshAllForSelectedBlog()
                }
                .onFailure { e -> setError(e.localizedMessage ?: "Gagal mempublikasikan postingan.") }
        }
    }

    fun revertPost(postId: String) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        viewModelScope.launch {
            repository.revertPost(blogId, postId)
                .onSuccess {
                    _uiState.update { it.copy(infoMessage = "Postingan dikembalikan ke draf.") }
                    refreshAllForSelectedBlog()
                }
                .onFailure { e -> setError(e.localizedMessage ?: "Gagal mengubah status postingan.") }
        }
    }

    fun deletePost(postId: String) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        viewModelScope.launch {
            repository.deletePost(blogId, postId)
                .onSuccess {
                    _uiState.update { it.copy(infoMessage = "Postingan dihapus.") }
                    refreshAllForSelectedBlog()
                }
                .onFailure { e -> setError(e.localizedMessage ?: "Gagal menghapus postingan.") }
        }
    }

    // ===== PAGE ACTIONS =====
    fun publishPage(pageId: String) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        viewModelScope.launch {
            repository.publishPage(blogId, pageId)
                .onSuccess {
                    _uiState.update { it.copy(infoMessage = "Halaman dipublikasikan.") }
                    refreshAllForSelectedBlog()
                }
                .onFailure { e -> setError(e.localizedMessage ?: "Gagal mempublikasikan halaman.") }
        }
    }

    fun revertPage(pageId: String) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        viewModelScope.launch {
            repository.revertPage(blogId, pageId)
                .onSuccess {
                    _uiState.update { it.copy(infoMessage = "Halaman dikembalikan ke draf.") }
                    refreshAllForSelectedBlog()
                }
                .onFailure { e -> setError(e.localizedMessage ?: "Gagal mengubah status halaman.") }
        }
    }

    fun deletePage(pageId: String) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        viewModelScope.launch {
            repository.deletePage(blogId, pageId)
                .onSuccess {
                    _uiState.update { it.copy(infoMessage = "Halaman dihapus.") }
                    refreshAllForSelectedBlog()
                }
                .onFailure { e -> setError(e.localizedMessage ?: "Gagal menghapus halaman.") }
        }
    }

    // ===== COMMENT ACTIONS =====
    fun approveComment(comment: Comment) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val postId = comment.post?.id ?: return
        viewModelScope.launch {
            repository.approveComment(blogId, postId, comment.id)
                .onSuccess {
                    _uiState.update { it.copy(infoMessage = "Komentar disetujui.") }
                    setCommentFilter(_uiState.value.commentFilter)
                }
                .onFailure { e -> setError(e.localizedMessage ?: "Gagal menyetujui komentar.") }
        }
    }

    fun markCommentAsSpam(comment: Comment) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val postId = comment.post?.id ?: return
        viewModelScope.launch {
            repository.markCommentAsSpam(blogId, postId, comment.id)
                .onSuccess {
                    _uiState.update { it.copy(infoMessage = "Komentar ditandai sebagai spam.") }
                    setCommentFilter(_uiState.value.commentFilter)
                }
                .onFailure { e -> setError(e.localizedMessage ?: "Gagal menandai spam.") }
        }
    }

    fun removeCommentContent(comment: Comment) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val postId = comment.post?.id ?: return
        viewModelScope.launch {
            repository.removeCommentContent(blogId, postId, comment.id)
                .onSuccess {
                    _uiState.update { it.copy(infoMessage = "Isi komentar dihapus.") }
                    setCommentFilter(_uiState.value.commentFilter)
                }
                .onFailure { e -> setError(e.localizedMessage ?: "Gagal menghapus isi komentar.") }
        }
    }

    fun deleteComment(comment: Comment) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val postId = comment.post?.id ?: return
        viewModelScope.launch {
            repository.deleteComment(blogId, postId, comment.id)
                .onSuccess {
                    _uiState.update { it.copy(infoMessage = "Komentar dihapus permanen.") }
                    setCommentFilter(_uiState.value.commentFilter)
                }
                .onFailure { e -> setError(e.localizedMessage ?: "Gagal menghapus komentar.") }
        }
    }

    fun setError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun logout() {
        RetrofitClient.setAccessToken(null)
        _uiState.value = BloggerUiState()
    }
}
