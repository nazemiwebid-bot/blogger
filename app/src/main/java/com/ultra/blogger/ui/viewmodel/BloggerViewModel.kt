package com.ultra.blogger.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ultra.blogger.data.api.RetrofitClient
import com.ultra.blogger.data.local.AppPreferences
import com.ultra.blogger.data.model.Blog
import com.ultra.blogger.data.model.Comment
import com.ultra.blogger.data.model.Page
import com.ultra.blogger.data.model.Post
import com.ultra.blogger.data.repository.BloggerRepository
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
    val sessionId: Long = 0L,
    val editingId: String? = null,
    val title: String = "",
    val content: String = "",
    val labelsText: String = "",
    val isDraft: Boolean = false,
    val isSaving: Boolean = false
)

data class BloggerUiState(
    val isAuthenticated: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val currentUserName: String? = null,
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
    private var editorSessionCounter = 0L

    private val _uiState = MutableStateFlow(BloggerUiState())
    val uiState: StateFlow<BloggerUiState> = _uiState.asStateFlow()

    fun getCurrentToken(): String? = RetrofitClient.getAccessToken()

    fun onAccessTokenReceived(token: String) {
        RetrofitClient.setAccessToken(token)
        loadBlogsInternal(clearTokenOnFailure = true)
    }

    fun reloadBlogs() {
        loadBlogsInternal(clearTokenOnFailure = false)
    }

    private fun loadBlogsInternal(clearTokenOnFailure: Boolean) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val userName = repository.fetchCurrentUser().getOrNull()?.displayName
            repository.fetchBlogs().onSuccess { blogs ->
                if (blogs.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isAuthenticated = true,
                            currentUserName = userName,
                            blogs = emptyList(),
                            selectedBlog = null,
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
                        currentUserName = userName,
                        blogs = blogs,
                        selectedBlog = chosen,
                        isLoading = false
                    )
                }
                refreshAllForSelectedBlog()
            }.onFailure { err ->
                if (clearTokenOnFailure) {
                    RetrofitClient.setAccessToken(null)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isAuthenticated = if (clearTokenOnFailure) false else it.isAuthenticated,
                        currentUserName = userName ?: it.currentUserName,
                        errorMessage = "Gagal memuat blog: ${err.localizedMessage}"
                    )
                }
            }
        }
    }

    fun addBlogByUrl(url: String) {
        if (url.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Masukkan URL blog terlebih dahulu.") }
            return
        }
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            repository.fetchBlogByUrl(url).onSuccess { blog ->
                val updatedList = _uiState.value.blogs.filterNot { it.id == blog.id } + blog
                _uiState.update {
                    it.copy(
                        blogs = updatedList,
                        selectedBlog = blog,
                        isLoading = false,
                        infoMessage = "Blog \"${blog.name}\" berhasil dimuat."
                    )
                }
                prefs.saveSelectedBlogId(blog.id)
                refreshAllForSelectedBlog()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Gagal membuka blog dari URL tersebut: ${err.localizedMessage}"
                    )
                }
            }
        }
    }

    fun selectBlog(blog: Blog) {
        _uiState.update {
            it.copy(
                selectedBlog = blog,
                postFilter = "ALL",
                commentFilter = "ALL"
            )
        }
        viewModelScope.launch {
            prefs.saveSelectedBlogId(blog.id)
        }
        refreshAllForSelectedBlog()
    }

    fun refreshAllForSelectedBlog() {
        val blog = _uiState.value.selectedBlog
        if (blog == null) {
            reloadBlogs()
            return
        }
        val blogId = blog.id
        val currentPostFilter = _uiState.value.postFilter
        val currentCommentFilter = _uiState.value.commentFilter
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val postsRes = repository.fetchPosts(blogId, currentPostFilter)
            val pagesRes = repository.fetchPages(blogId)
            val commentsRes = repository.fetchComments(blogId, currentCommentFilter)
            val viewsRes = repository.fetchPageViews(blogId)

            val posts = postsRes.getOrElse { _uiState.value.posts }
            val pages = pagesRes.getOrElse { _uiState.value.pages }
            val comments = commentsRes.getOrElse { _uiState.value.comments }

            val viewsMap = viewsRes.getOrNull()?.counts.orEmpty()
                .associate { it.timeRange.lowercase() to (it.count.toLongOrNull() ?: 0L) }

            val prevStats = _uiState.value.blogStats
            val totalPosts = if (currentPostFilter == "ALL" && postsRes.isSuccess) {
                posts.size
            } else {
                prevStats.totalPosts.takeIf { it > 0 } ?: (blog.posts?.totalItems ?: posts.size)
            }
            val totalPages = if (pagesRes.isSuccess) pages.size else (blog.pages?.totalItems ?: pages.size)
            val totalComments = if (currentCommentFilter == "ALL" && commentsRes.isSuccess) {
                comments.size
            } else {
                prevStats.totalComments
            }

            val stats = BlogStats(
                viewsAllTime = viewsMap["all"] ?: prevStats.viewsAllTime,
                views30Days = viewsMap["30days"] ?: prevStats.views30Days,
                views7Days = viewsMap["7days"] ?: prevStats.views7Days,
                totalPosts = totalPosts,
                totalPages = totalPages,
                totalComments = totalComments,
                isPageViewsAvailable = (viewsRes.isSuccess && viewsMap.isNotEmpty()) || prevStats.isPageViewsAvailable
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
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            posts = list,
                            blogStats = if (filter == "ALL") it.blogStats.copy(totalPosts = list.size) else it.blogStats,
                            isLoading = false
                        )
                    }
                }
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
                            blogStats = if (filter == "ALL") it.blogStats.copy(totalComments = list.size) else it.blogStats,
                            isLoading = false
                        )
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
        }
    }

    // ===== EDITOR HELPERS =====
    private fun nextSessionId(): Long {
        editorSessionCounter += 1L
        return editorSessionCounter
    }

    fun prepareNewPostEditor() {
        _uiState.update {
            it.copy(editor = EditorState(sessionId = nextSessionId()))
        }
    }

    fun prepareEditPostEditor(post: Post) {
        _uiState.update {
            it.copy(
                editor = EditorState(
                    sessionId = nextSessionId(),
                    editingId = post.id,
                    title = post.title,
                    content = post.content,
                    labelsText = post.labels?.joinToString(", ") ?: "",
                    isDraft = post.status == "DRAFT"
                )
            )
        }
    }

    fun prepareNewPageEditor() {
        _uiState.update {
            it.copy(editor = EditorState(sessionId = nextSessionId()))
        }
    }

    fun prepareEditPageEditor(page: Page) {
        _uiState.update {
            it.copy(
                editor = EditorState(
                    sessionId = nextSessionId(),
                    editingId = page.id,
                    title = page.title,
                    content = page.content,
                    labelsText = "",
                    isDraft = page.status == "DRAFT"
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
