package com.ultra.blogger.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ultra.blogger.data.api.RetrofitClient
import com.ultra.blogger.data.local.AppPreferences
import com.ultra.blogger.data.local.ImageUploadConfig
import com.ultra.blogger.data.local.LocalDraft
import com.ultra.blogger.data.model.Blog
import com.ultra.blogger.data.model.Comment
import com.ultra.blogger.data.model.Page
import com.ultra.blogger.data.model.Post
import com.ultra.blogger.data.repository.BloggerRepository
import com.ultra.blogger.util.ImageUploadHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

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
    val itemUrl: String? = null,
    val isSaving: Boolean = false,
    val isUploadingImage: Boolean = false
)

data class BloggerUiState(
    val isAuthenticated: Boolean = false,
    val isCheckingSession: Boolean = true,
    val autoLoginEnabled: Boolean = false,
    val needsSilentAuth: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val currentUserName: String? = null,
    val activeSection: Int = 0,
    val blogs: List<Blog> = emptyList(),
    val selectedBlog: Blog? = null,
    val blogStats: BlogStats = BlogStats(),
    val posts: List<Post> = emptyList(),
    val pages: List<Page> = emptyList(),
    val comments: List<Comment> = emptyList(),
    val postsNextPageToken: String? = null,
    val pagesNextPageToken: String? = null,
    val commentsNextPageToken: String? = null,
    val postFilter: String = "ALL",
    val selectedLabelFilter: String? = null,
    val isSearchMode: Boolean = false,
    val activeSearchQuery: String = "",
    val commentFilter: String = "ALL",
    val editor: EditorState = EditorState(),
    val pendingLocalDraft: LocalDraft? = null,
    val imageUploadConfig: ImageUploadConfig = ImageUploadConfig()
)

class BloggerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = BloggerRepository()
    private val prefs = AppPreferences(application.applicationContext)
    private var editorSessionCounter = 0L

    private val _uiState = MutableStateFlow(BloggerUiState())
    val uiState: StateFlow<BloggerUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            prefs.imageUploadConfig.collect { cfg ->
                _uiState.update { it.copy(imageUploadConfig = cfg) }
            }
        }
        viewModelScope.launch {
            val autoLogin = prefs.autoLoginEnabled.firstOrNull() ?: false
            val (savedToken, _) = prefs.getSavedSessionToken()
            val savedDraft = prefs.getLocalDraft()
            _uiState.update {
                it.copy(
                    autoLoginEnabled = autoLogin,
                    pendingLocalDraft = savedDraft
                )
            }
            if (autoLogin && !savedToken.isNullOrBlank()) {
                RetrofitClient.setAccessToken(savedToken)
                loadBlogsInternal(clearTokenOnFailure = false, isAutoRestore = true)
            } else if (autoLogin) {
                _uiState.update { it.copy(isCheckingSession = true, needsSilentAuth = true) }
            } else {
                _uiState.update { it.copy(isCheckingSession = false) }
            }
        }
    }

    fun getCurrentToken(): String? = RetrofitClient.getAccessToken()

    fun setActiveSection(section: Int) {
        _uiState.update { it.copy(activeSection = section) }
    }

    fun saveImageUploadConfig(config: ImageUploadConfig) {
        viewModelScope.launch {
            prefs.saveImageUploadConfig(config)
            _uiState.update { it.copy(infoMessage = "Pengaturan upload gambar disimpan.") }
        }
    }

    fun uploadImageFromGallery(
        uri: Uri,
        onUploaded: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val cfg = _uiState.value.imageUploadConfig
        _uiState.update { it.copy(editor = it.editor.copy(isUploadingImage = true)) }
        viewModelScope.launch {
            val result = ImageUploadHelper.uploadImage(getApplication(), uri, cfg)
            _uiState.update { it.copy(editor = it.editor.copy(isUploadingImage = false)) }
            result.onSuccess { url ->
                onUploaded(url)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal mengunggah gambar."
                _uiState.update { it.copy(errorMessage = msg) }
                onError(msg)
            }
        }
    }

    fun onAccessTokenReceived(token: String) {
        RetrofitClient.setAccessToken(token)
        _uiState.update {
            it.copy(
                autoLoginEnabled = true,
                needsSilentAuth = false,
                isLoading = true,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            prefs.saveSessionToken(token)
            loadBlogsInternal(clearTokenOnFailure = true, isAutoRestore = false)
        }
    }

    fun onSilentAuthResolutionRequired() {
        _uiState.update {
            it.copy(
                isCheckingSession = false,
                needsSilentAuth = false,
                isLoading = false,
                isAuthenticated = false,
                errorMessage = "Sesi Google perlu dikonfirmasi ulang. Ketuk tombol di bawah untuk melanjutkan."
            )
        }
    }

    fun onSilentAuthFailed() {
        _uiState.update {
            it.copy(
                isCheckingSession = false,
                needsSilentAuth = false,
                isLoading = false,
                isAuthenticated = false
            )
        }
    }

    fun reloadBlogs() {
        loadBlogsInternal(clearTokenOnFailure = false, isAutoRestore = false)
    }

    private fun loadBlogsInternal(clearTokenOnFailure: Boolean, isAutoRestore: Boolean) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val userName = repository.fetchCurrentUser().getOrNull()?.displayName
            repository.fetchBlogs().onSuccess { blogs ->
                if (blogs.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isCheckingSession = false,
                            isAuthenticated = true,
                            currentUserName = userName,
                            blogs = emptyList(),
                            selectedBlog = null,
                            blogStats = BlogStats(),
                            posts = emptyList(),
                            pages = emptyList(),
                            comments = emptyList(),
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
                        isCheckingSession = false,
                        currentUserName = userName,
                        blogs = blogs,
                        selectedBlog = chosen,
                        isLoading = false
                    )
                }
                refreshAllForSelectedBlog()
            }.onFailure { err ->
                val isUnauthorized = (err as? HttpException)?.code() == 401
                if (isAutoRestore && isUnauthorized) {
                    // Token lama kedaluwarsa; coba perbarui secara senyap sebelum tampilkan LoginScreen
                    RetrofitClient.setAccessToken(null)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isCheckingSession = true,
                            needsSilentAuth = true,
                            isAuthenticated = false,
                            currentUserName = userName ?: it.currentUserName,
                            errorMessage = null
                        )
                    }
                } else if (isAutoRestore) {
                    // Gangguan jaringan/timeout: jangan hapus sesi tersimpan
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isCheckingSession = false,
                            needsSilentAuth = false,
                            isAuthenticated = false,
                            currentUserName = userName ?: it.currentUserName,
                            errorMessage = "Tidak dapat terhubung ke Blogger. Periksa koneksi internet Anda lalu coba masuk kembali."
                        )
                    }
                } else {
                    if (clearTokenOnFailure) {
                        RetrofitClient.setAccessToken(null)
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isCheckingSession = false,
                            needsSilentAuth = false,
                            isAuthenticated = if (clearTokenOnFailure) false else it.isAuthenticated,
                            currentUserName = userName ?: it.currentUserName,
                            errorMessage = "Gagal memuat blog: ${err.localizedMessage}"
                        )
                    }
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
                        blogStats = BlogStats(),
                        posts = emptyList(),
                        pages = emptyList(),
                        comments = emptyList(),
                        postsNextPageToken = null,
                        pagesNextPageToken = null,
                        commentsNextPageToken = null,
                        postFilter = "ALL",
                        selectedLabelFilter = null,
                        isSearchMode = false,
                        activeSearchQuery = "",
                        commentFilter = "ALL",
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
                blogStats = BlogStats(),
                posts = emptyList(),
                pages = emptyList(),
                comments = emptyList(),
                postsNextPageToken = null,
                pagesNextPageToken = null,
                commentsNextPageToken = null,
                postFilter = "ALL",
                selectedLabelFilter = null,
                isSearchMode = false,
                activeSearchQuery = "",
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
            _uiState.update { it.copy(isLoading = true, errorMessage = null, isSearchMode = false, activeSearchQuery = "") }
            val postsRes = repository.fetchPosts(blogId, currentPostFilter, pageToken = null)
            val pagesRes = repository.fetchPages(blogId, pageToken = null)
            val commentsRes = repository.fetchComments(blogId, currentCommentFilter, pageToken = null)
            val viewsRes = repository.fetchPageViews(blogId)

            val postsPage = postsRes.getOrNull()
            val pagesPage = pagesRes.getOrNull()
            val commentsPage = commentsRes.getOrNull()

            val posts = postsPage?.items ?: _uiState.value.posts
            val pages = pagesPage?.items ?: _uiState.value.pages
            val comments = commentsPage?.items ?: _uiState.value.comments

            // Blogger API v3 mengembalikan timeRange: "ALL_TIME", "THIRTY_DAYS", "SEVEN_DAYS"
            val rawCounts = viewsRes.getOrNull()?.counts.orEmpty()
            val viewsMap = rawCounts.associate { item ->
                item.timeRange.uppercase() to (item.count.toLongOrNull() ?: 0L)
            }
            val allTimeViews = viewsMap["ALL_TIME"] ?: viewsMap["ALL"]
            val thirtyDayViews = viewsMap["THIRTY_DAYS"] ?: viewsMap["30DAYS"]
            val sevenDayViews = viewsMap["SEVEN_DAYS"] ?: viewsMap["7DAYS"]
            val hasViewsData = viewsRes.isSuccess && (allTimeViews != null || thirtyDayViews != null || sevenDayViews != null)

            val prevStats = _uiState.value.blogStats
            val totalPosts = when {
                currentPostFilter == "ALL" && postsPage != null && postsPage.nextPageToken == null -> posts.size
                currentPostFilter == "ALL" && postsPage != null -> maxOf(blog.posts?.totalItems ?: 0, posts.size)
                else -> prevStats.totalPosts.takeIf { it > 0 } ?: (blog.posts?.totalItems ?: posts.size)
            }
            val totalPages = when {
                pagesPage != null && pagesPage.nextPageToken == null -> pages.size
                pagesPage != null -> maxOf(blog.pages?.totalItems ?: 0, pages.size)
                else -> prevStats.totalPages.takeIf { it > 0 } ?: (blog.pages?.totalItems ?: pages.size)
            }
            val totalComments = if (currentCommentFilter == "ALL" && commentsPage != null) {
                comments.size
            } else {
                prevStats.totalComments
            }

            val stats = BlogStats(
                viewsAllTime = allTimeViews ?: prevStats.viewsAllTime,
                views30Days = thirtyDayViews ?: prevStats.views30Days,
                views7Days = sevenDayViews ?: prevStats.views7Days,
                totalPosts = totalPosts,
                totalPages = totalPages,
                totalComments = totalComments,
                isPageViewsAvailable = hasViewsData || prevStats.isPageViewsAvailable
            )

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    posts = posts,
                    pages = pages,
                    comments = comments,
                    postsNextPageToken = if (postsPage != null) postsPage.nextPageToken else state.postsNextPageToken,
                    pagesNextPageToken = if (pagesPage != null) pagesPage.nextPageToken else state.pagesNextPageToken,
                    commentsNextPageToken = if (commentsPage != null) commentsPage.nextPageToken else state.commentsNextPageToken,
                    blogStats = stats,
                    errorMessage = postsRes.exceptionOrNull()?.localizedMessage
                        ?: pagesRes.exceptionOrNull()?.localizedMessage
                        ?: commentsRes.exceptionOrNull()?.localizedMessage
                )
            }
        }
    }

    fun loadMorePosts() {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val token = _uiState.value.postsNextPageToken ?: return
        if (_uiState.value.isLoadingMore || _uiState.value.isSearchMode) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            repository.fetchPosts(blogId, _uiState.value.postFilter, pageToken = token)
                .onSuccess { page ->
                    _uiState.update { state ->
                        val merged = (state.posts + page.items).distinctBy { it.id }
                        state.copy(
                            isLoadingMore = false,
                            posts = merged,
                            postsNextPageToken = page.nextPageToken,
                            blogStats = if (state.postFilter == "ALL") {
                                state.blogStats.copy(totalPosts = maxOf(state.blogStats.totalPosts, merged.size))
                            } else {
                                state.blogStats
                            }
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoadingMore = false, errorMessage = e.localizedMessage) }
                }
        }
    }

    fun loadMorePages() {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val token = _uiState.value.pagesNextPageToken ?: return
        if (_uiState.value.isLoadingMore) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            repository.fetchPages(blogId, pageToken = token)
                .onSuccess { page ->
                    _uiState.update { state ->
                        val merged = (state.pages + page.items).distinctBy { it.id }
                        state.copy(
                            isLoadingMore = false,
                            pages = merged,
                            pagesNextPageToken = page.nextPageToken,
                            blogStats = state.blogStats.copy(totalPages = maxOf(state.blogStats.totalPages, merged.size))
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoadingMore = false, errorMessage = e.localizedMessage) }
                }
        }
    }

    fun loadMoreComments() {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val token = _uiState.value.commentsNextPageToken ?: return
        if (_uiState.value.isLoadingMore) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            repository.fetchComments(blogId, _uiState.value.commentFilter, pageToken = token)
                .onSuccess { page ->
                    _uiState.update { state ->
                        val merged = (state.comments + page.items).distinctBy { it.id }
                        state.copy(
                            isLoadingMore = false,
                            comments = merged,
                            commentsNextPageToken = page.nextPageToken,
                            blogStats = if (state.commentFilter == "ALL") {
                                state.blogStats.copy(totalComments = maxOf(state.blogStats.totalComments, merged.size))
                            } else {
                                state.blogStats
                            }
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoadingMore = false, errorMessage = e.localizedMessage) }
                }
        }
    }

    fun searchPostsOnServer(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            clearPostSearch()
            return
        }
        val blogId = _uiState.value.selectedBlog?.id ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    isSearchMode = true,
                    activeSearchQuery = trimmed,
                    postsNextPageToken = null
                )
            }
            repository.searchPosts(blogId, trimmed)
                .onSuccess { results ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            posts = results,
                            infoMessage = "Ditemukan ${results.size} hasil untuk \"$trimmed\"."
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Gagal mencari postingan: ${e.localizedMessage}"
                        )
                    }
                }
        }
    }

    fun clearPostSearch() {
        if (!_uiState.value.isSearchMode && _uiState.value.activeSearchQuery.isEmpty()) return
        _uiState.update { it.copy(isSearchMode = false, activeSearchQuery = "") }
        setPostFilter(_uiState.value.postFilter)
    }

    fun setLabelFilter(label: String?) {
        _uiState.update { it.copy(selectedLabelFilter = label) }
    }

    fun setPostFilter(filter: String) {
        _uiState.update {
            it.copy(
                postFilter = filter,
                isSearchMode = false,
                activeSearchQuery = "",
                selectedLabelFilter = null
            )
        }
        val blog = _uiState.value.selectedBlog ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.fetchPosts(blog.id, filter, pageToken = null)
                .onSuccess { page ->
                    _uiState.update {
                        val updatedTotal = if (filter == "ALL") {
                            if (page.nextPageToken == null) page.items.size
                            else maxOf(blog.posts?.totalItems ?: 0, page.items.size)
                        } else {
                            it.blogStats.totalPosts
                        }
                        it.copy(
                            posts = page.items,
                            postsNextPageToken = page.nextPageToken,
                            blogStats = it.blogStats.copy(totalPosts = updatedTotal),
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
            repository.fetchComments(blogId, filter, pageToken = null)
                .onSuccess { page ->
                    _uiState.update {
                        it.copy(
                            comments = page.items,
                            commentsNextPageToken = page.nextPageToken,
                            blogStats = if (filter == "ALL") it.blogStats.copy(totalComments = page.items.size) else it.blogStats,
                            isLoading = false
                        )
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
        }
    }

    // ===== LOCAL OFFLINE DRAFT =====
    fun autoSaveLocalDraft(isPage: Boolean) {
        val editor = _uiState.value.editor
        if (editor.title.isBlank() && editor.content.isBlank()) return
        viewModelScope.launch {
            prefs.saveLocalDraft(
                title = editor.title,
                content = editor.content,
                labelsText = editor.labelsText,
                isPage = isPage,
                editingId = editor.editingId
            )
        }
    }

    fun restoreLocalDraft() {
        val draft = _uiState.value.pendingLocalDraft ?: return
        _uiState.update {
            it.copy(
                pendingLocalDraft = null,
                editor = EditorState(
                    sessionId = nextSessionId(),
                    editingId = draft.editingId,
                    title = draft.title,
                    content = draft.content,
                    labelsText = draft.labelsText,
                    isDraft = true
                ),
                infoMessage = "Draf lokal dipulihkan."
            )
        }
    }

    fun discardLocalDraft() {
        _uiState.update { it.copy(pendingLocalDraft = null) }
        viewModelScope.launch {
            prefs.clearLocalDraft()
        }
    }

    // ===== EDITOR HELPERS =====
    private fun nextSessionId(): Long {
        editorSessionCounter += 1L
        return editorSessionCounter
    }

    fun prepareNewPostEditor() {
        viewModelScope.launch {
            val savedDraft = prefs.getLocalDraft()
            _uiState.update {
                it.copy(
                    activeSection = 0,
                    pendingLocalDraft = savedDraft?.takeIf { d -> !d.isPage },
                    editor = EditorState(sessionId = nextSessionId())
                )
            }
        }
    }

    fun prepareEditPostEditor(post: Post) {
        _uiState.update {
            it.copy(
                activeSection = 0,
                pendingLocalDraft = null,
                editor = EditorState(
                    sessionId = nextSessionId(),
                    editingId = post.id,
                    title = post.title,
                    content = post.content,
                    labelsText = post.labels?.joinToString(", ") ?: "",
                    isDraft = post.status == "DRAFT",
                    itemUrl = post.url
                )
            )
        }
    }

    fun prepareNewPageEditor() {
        viewModelScope.launch {
            val savedDraft = prefs.getLocalDraft()
            _uiState.update {
                it.copy(
                    activeSection = 1,
                    pendingLocalDraft = savedDraft?.takeIf { d -> d.isPage },
                    editor = EditorState(sessionId = nextSessionId())
                )
            }
        }
    }

    fun prepareEditPageEditor(page: Page) {
        _uiState.update {
            it.copy(
                activeSection = 1,
                pendingLocalDraft = null,
                editor = EditorState(
                    sessionId = nextSessionId(),
                    editingId = page.id,
                    title = page.title,
                    content = page.content,
                    labelsText = "",
                    isDraft = page.status == "DRAFT",
                    itemUrl = page.url
                )
            )
        }
    }

    fun updateEditorTitle(value: String) {
        _uiState.update { it.copy(editor = it.editor.copy(title = value)) }
    }

    fun applyHtmlFromHtmlEditor(html: String) {
        _uiState.update { it.copy(editor = it.editor.copy(content = html)) }
    }

    fun updateEditorContent(value: String) {
        _uiState.update { it.copy(editor = it.editor.copy(content = value)) }
    }

    fun updateEditorLabels(value: String) {
        _uiState.update { it.copy(editor = it.editor.copy(labelsText = value)) }
    }

    fun saveEditor(
        isPage: Boolean,
        asDraft: Boolean,
        scheduledPublishIso: String? = null,
        onSaved: () -> Unit
    ) {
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
                    asDraft = asDraft,
                    scheduledPublishIso = scheduledPublishIso
                )
            }

            result.onSuccess {
                prefs.clearLocalDraft()
                val msg = when {
                    !scheduledPublishIso.isNullOrBlank() -> "Postingan berhasil dijadwalkan!"
                    asDraft -> "Disimpan sebagai draf."
                    else -> "Berhasil dipublikasikan!"
                }
                _uiState.update {
                    it.copy(
                        activeSection = if (isPage) 1 else 0,
                        pendingLocalDraft = null,
                        editor = it.editor.copy(isSaving = false),
                        infoMessage = msg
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

    fun deletePost(postId: String, useTrash: Boolean = true) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        viewModelScope.launch {
            repository.deletePost(blogId, postId, useTrash = useTrash)
                .onSuccess {
                    _uiState.update {
                        it.copy(infoMessage = if (useTrash) "Postingan dipindahkan ke sampah." else "Postingan dihapus permanen.")
                    }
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

    fun deletePage(pageId: String, useTrash: Boolean = true) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        viewModelScope.launch {
            repository.deletePage(blogId, pageId, useTrash = useTrash)
                .onSuccess {
                    _uiState.update {
                        it.copy(infoMessage = if (useTrash) "Halaman dipindahkan ke sampah." else "Halaman dihapus permanen.")
                    }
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
        viewModelScope.launch {
            prefs.clearSession()
        }
        _uiState.value = BloggerUiState(isCheckingSession = false, autoLoginEnabled = false, needsSilentAuth = false)
    }
}
