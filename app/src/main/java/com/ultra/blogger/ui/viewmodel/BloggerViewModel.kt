package com.ultra.blogger.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ultra.blogger.data.api.RetrofitClient
import com.ultra.blogger.data.local.AiComposerSettings
import com.ultra.blogger.data.local.AppPreferences
import com.ultra.blogger.data.local.LocalDraft
import com.ultra.blogger.data.model.Blog
import com.ultra.blogger.data.model.Comment
import com.ultra.blogger.data.model.Page
import com.ultra.blogger.data.model.Post
import com.ultra.blogger.data.repository.BloggerRepository
import com.ultra.blogger.util.AiComposerClient
import com.ultra.blogger.util.AiModelOption
import com.ultra.blogger.util.AiNewsStyles
import com.ultra.blogger.util.AiWritingStyle
import com.ultra.blogger.util.ArticleScraper
import com.ultra.blogger.util.ScrapeOptions
import com.ultra.blogger.util.ErrorMapper
import com.ultra.blogger.util.HtmlFormatter
import com.ultra.blogger.util.ImageUploadHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class EditorMode {
    WRITER,
    HTML
}

data class BlogStats(
    val viewsAllTime: Long = 0,
    val views30Days: Long = 0,
    val views7Days: Long = 0,
    val totalPosts: Int = 0,
    val totalPages: Int = 0,
    val totalComments: Int = 0,
    val totalPostsIsExact: Boolean = true,
    val totalPagesIsExact: Boolean = true,
    val totalCommentsIsExact: Boolean = true,
    val isPageViewsAvailable: Boolean = false
)

data class EditorState(
    val sessionId: Long = 0L,
    val editingId: String? = null,
    val title: String = "",
    val content: String = "",
    val labelsText: String = "",
    val editorMode: EditorMode = EditorMode.WRITER,
    val isDraft: Boolean = false,
    val itemUrl: String? = null,
    val pendingHtmlContent: String? = null,
    val isSaving: Boolean = false,
    val isUploadingImage: Boolean = false
)

data class RawHtmlDebugEntry(
    val label: String,
    val filename: String,
    val html: String
)

data class BloggerUiState(
    val isAuthenticated: Boolean = false,
    val isCheckingSession: Boolean = true,
    val autoLoginEnabled: Boolean = false,
    val needsSilentAuth: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMorePosts: Boolean = false,
    val isLoadingMorePages: Boolean = false,
    val isLoadingMoreComments: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val currentUserName: String? = null,
    val currentUserUrl: String? = null,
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
    val postSortOrder: String = "UPDATED",
    val selectedLabelFilter: String? = null,
    val isSearchMode: Boolean = false,
    val activeSearchQuery: String = "",
    val commentFilter: String = "ALL",
    val commentPostIdFilter: String? = null,
    val commentPostTitleFilter: String? = null,
    val editor: EditorState = EditorState(),
    val pendingLocalDraft: LocalDraft? = null,
    val aiSettings: AiComposerSettings = AiComposerSettings(),
    val isComposingAi: Boolean = false,
    val aiComposeError: String? = null,
    val availableAiModels: List<AiModelOption> = emptyList(),
    val isLoadingAiModels: Boolean = false,
    val aiModelStatus: String? = null,
    val lastAiAttemptSummary: List<String> = emptyList(),
    val lastAiWarnings: List<String> = emptyList(),
    val lastAiPrompt: String? = null,
    val lastAiSourceText: String? = null,
    val lastRawHtmlEntries: List<RawHtmlDebugEntry> = emptyList(),
    val aiDraftUrl1: String = "",
    val aiDraftUrl2: String = "",
    val aiDraftUrl3: String = ""
)

class BloggerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = BloggerRepository()
    private val prefs = AppPreferences(application.applicationContext)
    private var editorSessionCounter = 0L

    private var loadBlogsJob: Job? = null
    private var refreshBlogJob: Job? = null
    private var postsJob: Job? = null
    private var commentsJob: Job? = null
    private var loadMorePostsJob: Job? = null
    private var loadMorePagesJob: Job? = null
    private var loadMoreCommentsJob: Job? = null
    private val inFlightItemActions = mutableSetOf<String>()

    private val _uiState = MutableStateFlow(BloggerUiState())
    val uiState: StateFlow<BloggerUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val autoLogin = prefs.autoLoginEnabled.firstOrNull() ?: false
            val savedSection = prefs.getActiveSection().coerceIn(0, 2)
            val savedSortOrder = prefs.getPostSortOrder()
            val savedAiSettings = prefs.getAiComposerSettings()
            val savedCachedModels = decodeCachedModels(prefs.getCachedAiModelsJson())
            val (savedAiUrl1, savedAiUrl2, savedAiUrl3) = prefs.getAiDraftUrls()
            if (autoLogin) {
                // Langsung masuk ke halaman terakhir tanpa layar "Memulihkan sesi…"; token diperbarui senyap di latar belakang.
                _uiState.update {
                    it.copy(
                        autoLoginEnabled = true,
                        pendingLocalDraft = null,
                        activeSection = savedSection,
                        postSortOrder = savedSortOrder,
                        aiSettings = savedAiSettings,
                        availableAiModels = savedCachedModels,
                        aiDraftUrl1 = savedAiUrl1,
                        aiDraftUrl2 = savedAiUrl2,
                        aiDraftUrl3 = savedAiUrl3,
                        isAuthenticated = true,
                        isCheckingSession = false,
                        needsSilentAuth = true,
                        isLoading = true
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        autoLoginEnabled = false,
                        pendingLocalDraft = null,
                        postSortOrder = savedSortOrder,
                        aiSettings = savedAiSettings,
                        availableAiModels = savedCachedModels,
                        aiDraftUrl1 = savedAiUrl1,
                        aiDraftUrl2 = savedAiUrl2,
                        aiDraftUrl3 = savedAiUrl3,
                        isAuthenticated = false,
                        isCheckingSession = false
                    )
                }
            }
        }
    }

    fun setActiveSection(section: Int) {
        val safeSection = section.coerceIn(0, 2)
        _uiState.update { it.copy(activeSection = safeSection) }
        viewModelScope.launch {
            prefs.saveActiveSection(safeSection)
        }
    }

    fun uploadImageFromGallery(
        uri: Uri,
        onUploaded: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (_uiState.value.editor.isUploadingImage) return
        val token = RetrofitClient.getAccessToken()
        if (token.isNullOrBlank()) {
            handleUnauthorized()
            onError("Sesi Google berakhir. Silakan coba lagi.")
            return
        }
        _uiState.update { it.copy(editor = it.editor.copy(isUploadingImage = true)) }
        viewModelScope.launch {
            val cachedFolderId = prefs.getDriveMediaFolderId()
            val result = ImageUploadHelper.uploadToGoogleDrive(
                context = getApplication(),
                uri = uri,
                accessToken = token,
                cachedFolderId = cachedFolderId,
                onFolderResolved = { resolvedFolderId ->
                    prefs.saveDriveMediaFolderId(resolvedFolderId)
                }
            )
            _uiState.update { it.copy(editor = it.editor.copy(isUploadingImage = false)) }
            result.onSuccess { uploadResult ->
                onUploaded(uploadResult.imageUrl)
            }.onFailure { err ->
                handleApiError(err, "Gagal mengunggah gambar ke Google Drive.")
                onError(ErrorMapper.toUserMessage(err, "Gagal mengunggah gambar ke Google Drive."))
            }
        }
    }

    fun onAccessTokenReceived(token: String) {
        val wasLoaded = _uiState.value.isAuthenticated && _uiState.value.blogs.isNotEmpty()
        RetrofitClient.setAccessToken(token)
        if (wasLoaded) {
            // Mid-session silent refresh: pertahankan layar editor & data aktif tanpa membongkar NavHost.
            _uiState.update {
                it.copy(
                    needsSilentAuth = false,
                    isCheckingSession = false,
                    isLoading = false,
                    errorMessage = null,
                    infoMessage = "Sesi Google diperbarui. Silakan ulangi aksi terakhir."
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                needsSilentAuth = false,
                isLoading = true,
                errorMessage = null
            )
        }
        loadBlogsInternal(
            clearTokenOnFailure = true,
            isAutoRestore = false,
            persistAutoLoginOnSuccess = true
        )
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
        loadBlogsInternal(
            clearTokenOnFailure = false,
            isAutoRestore = false,
            persistAutoLoginOnSuccess = false
        )
    }

    private fun loadBlogsInternal(
        clearTokenOnFailure: Boolean,
        isAutoRestore: Boolean,
        persistAutoLoginOnSuccess: Boolean
    ) {
        loadBlogsJob?.cancel()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        loadBlogsJob = viewModelScope.launch {
            val (userRes, blogsRes) = coroutineScope {
                val userDeferred = async { repository.fetchCurrentUser() }
                val blogsDeferred = async { repository.fetchBlogs() }
                userDeferred.await() to blogsDeferred.await()
            }
            val user = userRes.getOrNull()
            val userName = user?.displayName
            val userUrl = user?.url
            blogsRes.onSuccess { blogs ->
                if (persistAutoLoginOnSuccess) {
                    prefs.setAutoLoginEnabled(true)
                }
                if (blogs.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isCheckingSession = false,
                            isAuthenticated = true,
                            autoLoginEnabled = true,
                            currentUserName = userName,
                            currentUserUrl = userUrl,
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
                        autoLoginEnabled = true,
                        currentUserName = userName,
                        currentUserUrl = userUrl,
                        blogs = blogs,
                        selectedBlog = chosen,
                        isLoading = true
                    )
                }
                refreshAllForSelectedBlog(refreshBlogsList = false)
            }.onFailure { err ->
                val isUnauthorized = ErrorMapper.isUnauthorized(err)
                if (isAutoRestore && isUnauthorized) {
                    RetrofitClient.setAccessToken(null)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isCheckingSession = true,
                            needsSilentAuth = true,
                            isAuthenticated = false,
                            currentUserName = userName ?: it.currentUserName,
                            currentUserUrl = userUrl ?: it.currentUserUrl,
                            errorMessage = null
                        )
                    }
                } else if (isAutoRestore) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isCheckingSession = false,
                            needsSilentAuth = false,
                            isAuthenticated = false,
                            currentUserName = userName ?: it.currentUserName,
                            currentUserUrl = userUrl ?: it.currentUserUrl,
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
                            currentUserUrl = userUrl ?: it.currentUserUrl,
                            errorMessage = ErrorMapper.toUserMessage(err, "Gagal memuat daftar blog.")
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
        cancelDataJobs()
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
                        errorMessage = ErrorMapper.toUserMessage(err, "Gagal membuka blog dari URL tersebut.")
                    )
                }
            }
        }
    }

    fun selectBlog(blog: Blog) {
        cancelDataJobs()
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
                commentFilter = "ALL",
                commentPostIdFilter = null,
                commentPostTitleFilter = null
            )
        }
        viewModelScope.launch {
            prefs.saveSelectedBlogId(blog.id)
        }
        refreshAllForSelectedBlog()
    }

    private fun cancelDataJobs() {
        refreshBlogJob?.cancel()
        postsJob?.cancel()
        commentsJob?.cancel()
        loadMorePostsJob?.cancel()
        loadMorePagesJob?.cancel()
        loadMoreCommentsJob?.cancel()
        _uiState.update {
            it.copy(
                isLoadingMorePosts = false,
                isLoadingMorePages = false,
                isLoadingMoreComments = false
            )
        }
    }

    fun refreshAllForSelectedBlog(refreshBlogsList: Boolean = true) {
        val blog = _uiState.value.selectedBlog
        if (blog == null) {
            reloadBlogs()
            return
        }
        cancelDataJobs()
        val blogId = blog.id
        val currentPostFilter = _uiState.value.postFilter
        val currentPostSortOrder = _uiState.value.postSortOrder
        val currentCommentFilter = _uiState.value.commentFilter
        val currentCommentPostId = _uiState.value.commentPostIdFilter
        refreshBlogJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    isSearchMode = false,
                    activeSearchQuery = ""
                )
            }

            // Jalankan 5 request API secara paralel agar data & jumlah total postingan/halaman selalu segar.
            val (postsRes, pagesRes, commentsRes, viewsRes, blogsRes) = coroutineScope {
                val postsDeferred = async { repository.fetchPosts(blogId, currentPostFilter, pageToken = null, orderBy = currentPostSortOrder) }
                val pagesDeferred = async { repository.fetchPages(blogId, pageToken = null) }
                val commentsDeferred = async { repository.fetchComments(blogId, currentCommentFilter, pageToken = null, postId = currentCommentPostId) }
                val viewsDeferred = async { repository.fetchPageViews(blogId) }
                val blogsDeferred = async {
                    if (refreshBlogsList) repository.fetchBlogs() else Result.success(_uiState.value.blogs)
                }
                Quintuple(
                    postsDeferred.await(),
                    pagesDeferred.await(),
                    commentsDeferred.await(),
                    viewsDeferred.await(),
                    blogsDeferred.await()
                )
            }

            // Abaikan hasil jika pengguna sudah berpindah ke blog lain.
            if (_uiState.value.selectedBlog?.id != blogId) return@launch

            val refreshedBlog = blogsRes.getOrNull()?.find { it.id == blogId } ?: blog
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
            val freshPostsTotal = refreshedBlog.posts?.totalItems
            val totalPosts = when {
                currentPostFilter == "ALL" && postsPage != null && postsPage.nextPageToken == null -> posts.size
                currentPostFilter == "ALL" && postsPage != null -> maxOf(freshPostsTotal ?: 0, posts.size)
                else -> prevStats.totalPosts.takeIf { it > 0 } ?: (freshPostsTotal ?: posts.size)
            }
            val totalPostsExact = when {
                currentPostFilter == "ALL" && postsPage != null ->
                    postsPage.nextPageToken == null || (blogsRes.isSuccess && (freshPostsTotal ?: 0) >= posts.size)
                else -> prevStats.totalPostsIsExact
            }

            val freshPagesTotal = refreshedBlog.pages?.totalItems
            val totalPages = when {
                pagesPage != null && pagesPage.nextPageToken == null -> pages.size
                pagesPage != null -> maxOf(freshPagesTotal ?: 0, pages.size)
                else -> prevStats.totalPages.takeIf { it > 0 } ?: (freshPagesTotal ?: pages.size)
            }
            val totalPagesExact = when {
                pagesPage != null ->
                    pagesPage.nextPageToken == null || (blogsRes.isSuccess && (freshPagesTotal ?: 0) >= pages.size)
                else -> prevStats.totalPagesIsExact
            }

            val totalComments = if (currentCommentFilter == "ALL" && currentCommentPostId == null && commentsPage != null) {
                comments.size
            } else {
                prevStats.totalComments
            }
            val totalCommentsExact = if (currentCommentFilter == "ALL" && currentCommentPostId == null && commentsPage != null) {
                commentsPage.nextPageToken == null
            } else {
                prevStats.totalCommentsIsExact
            }

            val stats = BlogStats(
                viewsAllTime = allTimeViews ?: prevStats.viewsAllTime,
                views30Days = thirtyDayViews ?: prevStats.views30Days,
                views7Days = sevenDayViews ?: prevStats.views7Days,
                totalPosts = totalPosts,
                totalPages = totalPages,
                totalComments = totalComments,
                totalPostsIsExact = totalPostsExact,
                totalPagesIsExact = totalPagesExact,
                totalCommentsIsExact = totalCommentsExact,
                isPageViewsAvailable = hasViewsData || prevStats.isPageViewsAvailable
            )

            val firstError = postsRes.exceptionOrNull()
                ?: pagesRes.exceptionOrNull()
                ?: commentsRes.exceptionOrNull()
            if (ErrorMapper.isUnauthorized(firstError)) {
                handleUnauthorized()
                return@launch
            }
            val updatedBlogsList = blogsRes.getOrNull()
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    selectedBlog = refreshedBlog,
                    blogs = if (!updatedBlogsList.isNullOrEmpty()) updatedBlogsList else state.blogs,
                    posts = posts,
                    pages = pages,
                    comments = comments,
                    postsNextPageToken = if (postsPage != null) postsPage.nextPageToken else state.postsNextPageToken,
                    pagesNextPageToken = if (pagesPage != null) pagesPage.nextPageToken else state.pagesNextPageToken,
                    commentsNextPageToken = if (commentsPage != null) commentsPage.nextPageToken else state.commentsNextPageToken,
                    blogStats = stats,
                    errorMessage = firstError?.let { ErrorMapper.toUserMessage(it, "Gagal memuat data blog.") }
                )
            }
        }
    }

    fun loadMorePosts() {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val token = _uiState.value.postsNextPageToken ?: return
        if (_uiState.value.isLoadingMorePosts || _uiState.value.isSearchMode) return
        val activeFilter = _uiState.value.postFilter
        val activeSortOrder = _uiState.value.postSortOrder
        loadMorePostsJob?.cancel()
        loadMorePostsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMorePosts = true) }
            try {
                repository.fetchPosts(blogId, activeFilter, pageToken = token, orderBy = activeSortOrder)
                    .onSuccess { page ->
                        if (_uiState.value.selectedBlog?.id != blogId ||
                            _uiState.value.postFilter != activeFilter ||
                            _uiState.value.postSortOrder != activeSortOrder ||
                            _uiState.value.isSearchMode
                        ) return@onSuccess
                        _uiState.update { state ->
                            val merged = (state.posts + page.items).distinctBy { it.id }
                            state.copy(
                                isLoadingMorePosts = false,
                                posts = merged,
                                postsNextPageToken = page.nextPageToken,
                                blogStats = if (state.postFilter == "ALL") {
                                    state.blogStats.copy(
                                        totalPosts = maxOf(state.blogStats.totalPosts, merged.size),
                                        totalPostsIsExact = page.nextPageToken == null || state.blogStats.totalPostsIsExact
                                    )
                                } else {
                                    state.blogStats
                                }
                            )
                        }
                    }
                    .onFailure { e ->
                        _uiState.update { it.copy(isLoadingMorePosts = false) }
                        handleApiError(e, "Gagal memuat data tambahan.")
                    }
            } finally {
                _uiState.update { it.copy(isLoadingMorePosts = false) }
            }
        }
    }

    fun loadMorePages() {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val token = _uiState.value.pagesNextPageToken ?: return
        if (_uiState.value.isLoadingMorePages) return
        loadMorePagesJob?.cancel()
        loadMorePagesJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMorePages = true) }
            try {
                repository.fetchPages(blogId, pageToken = token)
                    .onSuccess { page ->
                        if (_uiState.value.selectedBlog?.id != blogId) return@onSuccess
                        _uiState.update { state ->
                            val merged = (state.pages + page.items).distinctBy { it.id }
                            state.copy(
                                isLoadingMorePages = false,
                                pages = merged,
                                pagesNextPageToken = page.nextPageToken,
                                blogStats = state.blogStats.copy(
                                    totalPages = maxOf(state.blogStats.totalPages, merged.size),
                                    totalPagesIsExact = page.nextPageToken == null || state.blogStats.totalPagesIsExact
                                )
                            )
                        }
                    }
                    .onFailure { e ->
                        _uiState.update { it.copy(isLoadingMorePages = false) }
                        handleApiError(e, "Gagal memuat data tambahan.")
                    }
            } finally {
                _uiState.update { it.copy(isLoadingMorePages = false) }
            }
        }
    }

    fun loadMoreComments() {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val token = _uiState.value.commentsNextPageToken ?: return
        if (_uiState.value.isLoadingMoreComments) return
        val activeFilter = _uiState.value.commentFilter
        val activePostId = _uiState.value.commentPostIdFilter
        loadMoreCommentsJob?.cancel()
        loadMoreCommentsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreComments = true) }
            try {
                repository.fetchComments(blogId, activeFilter, pageToken = token, postId = activePostId)
                    .onSuccess { page ->
                        if (_uiState.value.selectedBlog?.id != blogId ||
                            _uiState.value.commentFilter != activeFilter ||
                            _uiState.value.commentPostIdFilter != activePostId
                        ) return@onSuccess
                        _uiState.update { state ->
                            val merged = (state.comments + page.items).distinctBy { it.id }
                            state.copy(
                                isLoadingMoreComments = false,
                                comments = merged,
                                commentsNextPageToken = page.nextPageToken,
                                blogStats = if (state.commentFilter == "ALL" && activePostId == null) {
                                    state.blogStats.copy(
                                        totalComments = maxOf(state.blogStats.totalComments, merged.size),
                                        totalCommentsIsExact = page.nextPageToken == null
                                    )
                                } else {
                                    state.blogStats
                                }
                            )
                        }
                    }
                    .onFailure { e ->
                        _uiState.update { it.copy(isLoadingMoreComments = false) }
                        handleApiError(e, "Gagal memuat data tambahan.")
                    }
            } finally {
                _uiState.update { it.copy(isLoadingMoreComments = false) }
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
        postsJob?.cancel()
        loadMorePostsJob?.cancel()
        postsJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    isSearchMode = true,
                    activeSearchQuery = trimmed,
                    postsNextPageToken = null,
                    isLoadingMorePosts = false
                )
            }
            repository.searchPosts(blogId, trimmed, orderBy = _uiState.value.postSortOrder)
                .onSuccess { results ->
                    if (_uiState.value.selectedBlog?.id != blogId) return@onSuccess
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            posts = results,
                            infoMessage = "Ditemukan ${results.size} hasil untuk \"$trimmed\"."
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false) }
                    handleApiError(e, "Gagal mencari postingan.")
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

    fun setPostSortOrder(order: String) {
        val safe = if (order == "PUBLISHED") "PUBLISHED" else "UPDATED"
        if (_uiState.value.postSortOrder == safe) return
        _uiState.update { it.copy(postSortOrder = safe) }
        viewModelScope.launch {
            prefs.savePostSortOrder(safe)
        }
        if (_uiState.value.isSearchMode && _uiState.value.activeSearchQuery.isNotBlank()) {
            searchPostsOnServer(_uiState.value.activeSearchQuery)
        } else {
            setPostFilter(_uiState.value.postFilter)
        }
    }

    fun setPostFilter(filter: String) {
        postsJob?.cancel()
        loadMorePostsJob?.cancel()
        _uiState.update {
            it.copy(
                postFilter = filter,
                isSearchMode = false,
                activeSearchQuery = "",
                selectedLabelFilter = null,
                isLoadingMorePosts = false
            )
        }
        val blog = _uiState.value.selectedBlog ?: return
        val blogId = blog.id
        postsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.fetchPosts(blogId, filter, pageToken = null, orderBy = _uiState.value.postSortOrder)
                .onSuccess { page ->
                    if (_uiState.value.selectedBlog?.id != blogId) return@onSuccess
                    _uiState.update {
                        val updatedTotal = if (filter == "ALL") {
                            if (page.nextPageToken == null) page.items.size
                            else maxOf(blog.posts?.totalItems ?: 0, page.items.size)
                        } else {
                            it.blogStats.totalPosts
                        }
                        val updatedExact = if (filter == "ALL") {
                            page.nextPageToken == null || (blog.posts?.totalItems ?: 0) >= page.items.size
                        } else {
                            it.blogStats.totalPostsIsExact
                        }
                        it.copy(
                            posts = page.items,
                            postsNextPageToken = page.nextPageToken,
                            blogStats = it.blogStats.copy(
                                totalPosts = updatedTotal,
                                totalPostsIsExact = updatedExact
                            ),
                            isLoading = false
                        )
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false) }; handleApiError(e, "Gagal memuat data.") }
        }
    }

    fun openCommentsForPost(post: Post) {
        _uiState.update {
            it.copy(
                activeSection = 2,
                commentPostIdFilter = post.id,
                commentPostTitleFilter = post.title.ifBlank { "(Tanpa Judul)" },
                commentFilter = "ALL"
            )
        }
        viewModelScope.launch {
            prefs.saveActiveSection(2)
        }
        setCommentFilter("ALL")
    }

    fun clearCommentPostFilter() {
        if (_uiState.value.commentPostIdFilter == null) return
        _uiState.update {
            it.copy(
                commentPostIdFilter = null,
                commentPostTitleFilter = null
            )
        }
        setCommentFilter(_uiState.value.commentFilter)
    }

    fun setCommentFilter(filter: String) {
        commentsJob?.cancel()
        loadMoreCommentsJob?.cancel()
        _uiState.update { it.copy(commentFilter = filter, isLoadingMoreComments = false) }
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val activePostId = _uiState.value.commentPostIdFilter
        commentsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.fetchComments(blogId, filter, pageToken = null, postId = activePostId)
                .onSuccess { page ->
                    if (_uiState.value.selectedBlog?.id != blogId) return@onSuccess
                    _uiState.update {
                        it.copy(
                            comments = page.items,
                            commentsNextPageToken = page.nextPageToken,
                            blogStats = if (filter == "ALL" && activePostId == null) {
                                it.blogStats.copy(
                                    totalComments = page.items.size,
                                    totalCommentsIsExact = page.nextPageToken == null
                                )
                            } else {
                                it.blogStats
                            },
                            isLoading = false
                        )
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false) }; handleApiError(e, "Gagal memuat data.") }
        }
    }

    // ===== LOCAL OFFLINE DRAFT =====
    fun autoSaveLocalDraft(isPage: Boolean) {
        val editor = _uiState.value.editor
        if (editor.editingId != null) return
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
        val mode = if (HtmlFormatter.containsHtmlTags(draft.content)) EditorMode.HTML else EditorMode.WRITER
        _uiState.update {
            it.copy(
                pendingLocalDraft = null,
                editor = EditorState(
                    sessionId = nextSessionId(),
                    editingId = draft.editingId,
                    title = draft.title,
                    content = draft.content,
                    labelsText = draft.labelsText,
                    editorMode = mode,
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
        val newSessionId = nextSessionId()
        viewModelScope.launch { prefs.saveActiveSection(0) }
        _uiState.update {
            it.copy(
                activeSection = 0,
                pendingLocalDraft = null,
                editor = EditorState(sessionId = newSessionId, editorMode = EditorMode.WRITER)
            )
        }
        viewModelScope.launch {
            val savedDraft = prefs.getLocalDraft()
            _uiState.update { state ->
                if (state.editor.sessionId == newSessionId) {
                    state.copy(pendingLocalDraft = savedDraft?.takeIf { d -> !d.isPage })
                } else {
                    state
                }
            }
        }
    }

    fun prepareEditPostEditor(post: Post) {
        val mode = if (HtmlFormatter.containsHtmlTags(post.content)) EditorMode.HTML else EditorMode.WRITER
        viewModelScope.launch { prefs.saveActiveSection(0) }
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
                    editorMode = mode,
                    isDraft = post.status == "DRAFT",
                    itemUrl = post.url
                )
            )
        }
    }

    fun prepareNewPageEditor() {
        val newSessionId = nextSessionId()
        viewModelScope.launch { prefs.saveActiveSection(1) }
        _uiState.update {
            it.copy(
                activeSection = 1,
                pendingLocalDraft = null,
                editor = EditorState(sessionId = newSessionId, editorMode = EditorMode.WRITER)
            )
        }
        viewModelScope.launch {
            val savedDraft = prefs.getLocalDraft()
            _uiState.update { state ->
                if (state.editor.sessionId == newSessionId) {
                    state.copy(pendingLocalDraft = savedDraft?.takeIf { d -> d.isPage })
                } else {
                    state
                }
            }
        }
    }

    fun prepareEditPageEditor(page: Page) {
        val mode = if (HtmlFormatter.containsHtmlTags(page.content)) EditorMode.HTML else EditorMode.WRITER
        viewModelScope.launch { prefs.saveActiveSection(1) }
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
                    editorMode = mode,
                    isDraft = page.status == "DRAFT",
                    itemUrl = page.url
                )
            )
        }
    }

    fun updateEditorTitle(value: String) {
        _uiState.update { it.copy(editor = it.editor.copy(title = value)) }
    }

    fun prepareHtmlEditorDraft(convertedHtml: String) {
        _uiState.update {
            it.copy(
                editor = it.editor.copy(pendingHtmlContent = convertedHtml)
            )
        }
    }

    fun discardPendingHtmlEditor() {
        _uiState.update {
            it.copy(
                editor = it.editor.copy(pendingHtmlContent = null)
            )
        }
    }

    fun applyHtmlFromHtmlEditor(html: String) {
        _uiState.update {
            it.copy(
                editor = it.editor.copy(
                    content = html,
                    editorMode = EditorMode.HTML,
                    pendingHtmlContent = null
                )
            )
        }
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
        contentOverride: String? = null,
        scheduledPublishIso: String? = null,
        onSaved: () -> Unit
    ) {
        if (_uiState.value.editor.isSaving) return
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val editor = _uiState.value.editor
        if (editor.title.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Judul tidak boleh kosong.") }
            return
        }

        val payloadContent = contentOverride ?: if (editor.editorMode == EditorMode.WRITER) {
            HtmlFormatter.plainTextToHtml(editor.content)
        } else {
            editor.content
        }

        _uiState.update { it.copy(editor = it.editor.copy(isSaving = true), errorMessage = null) }
        viewModelScope.launch {
            val result = if (isPage) {
                repository.savePage(
                    blogId = blogId,
                    pageId = editor.editingId,
                    title = editor.title.trim(),
                    content = payloadContent,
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
                    content = payloadContent,
                    labels = labels,
                    asDraft = asDraft,
                    scheduledPublishIso = scheduledPublishIso,
                    onDraftCreated = { draftId ->
                        _uiState.update { state ->
                            state.copy(editor = state.editor.copy(editingId = draftId))
                        }
                    }
                )
            }

            result.onSuccess {
                prefs.clearLocalDraft()
                val msg = when {
                    !scheduledPublishIso.isNullOrBlank() -> "Postingan berhasil dijadwalkan!"
                    asDraft -> "Disimpan sebagai draf."
                    else -> "Berhasil dipublikasikan!"
                }
                viewModelScope.launch { prefs.saveActiveSection(if (isPage) 1 else 0) }
                _uiState.update {
                    it.copy(
                        activeSection = if (isPage) 1 else 0,
                        pendingLocalDraft = null,
                        editor = it.editor.copy(
                            content = payloadContent,
                            isSaving = false
                        ),
                        infoMessage = msg
                    )
                }
                refreshAllForSelectedBlog()
                onSaved()
            }.onFailure { err ->
                _uiState.update { it.copy(editor = it.editor.copy(isSaving = false)) }
                handleApiError(err, "Gagal menyimpan artikel.")
            }
        }
    }

    // ===== POST ACTIONS =====
    fun publishPost(postId: String) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val actionKey = "post_pub_$postId"
        if (!inFlightItemActions.add(actionKey)) return
        viewModelScope.launch {
            try {
                repository.publishPost(blogId, postId)
                    .onSuccess {
                        _uiState.update { it.copy(infoMessage = "Postingan dipublikasikan.") }
                        refreshAllForSelectedBlog()
                    }
                    .onFailure { e -> handleApiError(e, "Gagal mempublikasikan postingan.") }
            } finally {
                inFlightItemActions.remove(actionKey)
            }
        }
    }

    fun revertPost(postId: String) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val actionKey = "post_rev_$postId"
        if (!inFlightItemActions.add(actionKey)) return
        viewModelScope.launch {
            try {
                repository.revertPost(blogId, postId)
                    .onSuccess {
                        _uiState.update { it.copy(infoMessage = "Postingan dikembalikan ke draf.") }
                        refreshAllForSelectedBlog()
                    }
                    .onFailure { e -> handleApiError(e, "Gagal mengubah status postingan.") }
            } finally {
                inFlightItemActions.remove(actionKey)
            }
        }
    }

    private data class DriveCleanupPlan(
        val fileIdsToProcess: List<String>,
        val skippedSharedCount: Int
    )

    private fun buildDriveCleanupPlan(
        targetContent: String?,
        excludePostId: String? = null,
        excludePageId: String? = null
    ): DriveCleanupPlan {
        val targetIds = targetContent
            ?.let { ImageUploadHelper.extractDriveFileIds(it) }
            .orEmpty()
        if (targetIds.isEmpty()) {
            return DriveCleanupPlan(emptyList(), 0)
        }
        val snapshot = _uiState.value
        val otherReferencedIds = buildSet {
            snapshot.posts
                .asSequence()
                .filter { excludePostId == null || it.id != excludePostId }
                .flatMap { ImageUploadHelper.extractDriveFileIds(it.content).asSequence() }
                .forEach { add(it) }
            snapshot.pages
                .asSequence()
                .filter { excludePageId == null || it.id != excludePageId }
                .flatMap { ImageUploadHelper.extractDriveFileIds(it.content).asSequence() }
                .forEach { add(it) }
        }
        val (sharedIds, uniqueIds) = targetIds.partition { it in otherReferencedIds }
        return DriveCleanupPlan(
            fileIdsToProcess = uniqueIds,
            skippedSharedCount = sharedIds.size
        )
    }

    private suspend fun cleanupDriveImagesAfterDelete(
        baseMessage: String,
        plan: DriveCleanupPlan,
        useTrash: Boolean
    ): String {
        val sharedNote = if (plan.skippedSharedCount > 0) {
            " ${plan.skippedSharedCount} gambar dipertahankan karena masih dipakai di konten lain."
        } else {
            ""
        }
        if (plan.fileIdsToProcess.isEmpty()) {
            return "$baseMessage$sharedNote"
        }
        val token = RetrofitClient.getAccessToken()
        if (token.isNullOrBlank()) {
            return "$baseMessage Gambar Drive tidak dapat diproses (sesi Google tidak tersedia).$sharedNote"
        }
        val summary = ImageUploadHelper.deleteOrTrashFilesFromDrive(
            accessToken = token,
            fileIds = plan.fileIdsToProcess,
            moveToTrash = useTrash
        )
        val actionVerb = if (useTrash) "dipindahkan ke Sampah Drive" else "dihapus dari Google Drive"
        val reasonHint = when (summary.lastErrorCode) {
            401 -> " (sesi Google berakhir)"
            403 -> " (akses Google Drive ditolak)"
            else -> ""
        }
        val driveStatus = when {
            summary.failedCount > 0 && summary.deletedCount > 0 ->
                " ${summary.deletedCount} gambar di Drive diproses, ${summary.failedCount} gagal$reasonHint."
            summary.failedCount > 0 ->
                " Namun ${summary.failedCount} gambar gagal $actionVerb$reasonHint."
            summary.deletedCount > 0 && useTrash ->
                " ${summary.deletedCount} gambar ikut dipindahkan ke Sampah Drive."
            summary.deletedCount > 0 ->
                " ${summary.deletedCount} gambar ikut dihapus permanen dari Google Drive."
            else -> ""
        }
        return "$baseMessage$driveStatus$sharedNote"
    }

    fun deletePost(postId: String, useTrash: Boolean = true) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val actionKey = "post_del_$postId"
        if (!inFlightItemActions.add(actionKey)) return
        val targetPost = _uiState.value.posts.firstOrNull { it.id == postId }
        val cleanupPlan = buildDriveCleanupPlan(
            targetContent = targetPost?.content,
            excludePostId = postId
        )

        viewModelScope.launch {
            try {
                repository.deletePost(blogId, postId, useTrash = useTrash)
                    .onSuccess {
                        val baseMessage = if (useTrash) {
                            "Postingan dipindahkan ke sampah."
                        } else {
                            "Postingan dihapus permanen."
                        }
                        val finalMessage = cleanupDriveImagesAfterDelete(baseMessage, cleanupPlan, useTrash)
                        _uiState.update { it.copy(infoMessage = finalMessage) }
                        refreshAllForSelectedBlog()
                    }
                    .onFailure { e -> handleApiError(e, "Gagal menghapus postingan.") }
            } finally {
                inFlightItemActions.remove(actionKey)
            }
        }
    }

    // ===== PAGE ACTIONS =====
    fun publishPage(pageId: String) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val actionKey = "page_pub_$pageId"
        if (!inFlightItemActions.add(actionKey)) return
        viewModelScope.launch {
            try {
                repository.publishPage(blogId, pageId)
                    .onSuccess {
                        _uiState.update { it.copy(infoMessage = "Halaman dipublikasikan.") }
                        refreshAllForSelectedBlog()
                    }
                    .onFailure { e -> handleApiError(e, "Gagal mempublikasikan halaman.") }
            } finally {
                inFlightItemActions.remove(actionKey)
            }
        }
    }

    fun revertPage(pageId: String) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val actionKey = "page_rev_$pageId"
        if (!inFlightItemActions.add(actionKey)) return
        viewModelScope.launch {
            try {
                repository.revertPage(blogId, pageId)
                    .onSuccess {
                        _uiState.update { it.copy(infoMessage = "Halaman dikembalikan ke draf.") }
                        refreshAllForSelectedBlog()
                    }
                    .onFailure { e -> handleApiError(e, "Gagal mengubah status halaman.") }
            } finally {
                inFlightItemActions.remove(actionKey)
            }
        }
    }

    fun deletePage(pageId: String, useTrash: Boolean = true) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val actionKey = "page_del_$pageId"
        if (!inFlightItemActions.add(actionKey)) return
        val targetPage = _uiState.value.pages.firstOrNull { it.id == pageId }
        val cleanupPlan = buildDriveCleanupPlan(
            targetContent = targetPage?.content,
            excludePageId = pageId
        )

        viewModelScope.launch {
            try {
                repository.deletePage(blogId, pageId, useTrash = useTrash)
                    .onSuccess {
                        val baseMessage = if (useTrash) {
                            "Halaman dipindahkan ke sampah."
                        } else {
                            "Halaman dihapus permanen."
                        }
                        val finalMessage = cleanupDriveImagesAfterDelete(baseMessage, cleanupPlan, useTrash)
                        _uiState.update { it.copy(infoMessage = finalMessage) }
                        refreshAllForSelectedBlog()
                    }
                    .onFailure { e -> handleApiError(e, "Gagal menghapus halaman.") }
            } finally {
                inFlightItemActions.remove(actionKey)
            }
        }
    }

    // ===== COMMENT ACTIONS =====
    fun approveComment(comment: Comment) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val postId = comment.post?.id ?: return
        val actionKey = "comment_approveComment_${comment.id}"
        if (!inFlightItemActions.add(actionKey)) return
        viewModelScope.launch {
            try {
                repository.approveComment(blogId, postId, comment.id)
                    .onSuccess {
                        _uiState.update { it.copy(infoMessage = "Komentar disetujui.") }
                        setCommentFilter(_uiState.value.commentFilter)
                    }
                    .onFailure { e -> handleApiError(e, "Gagal menyetujui komentar.") }
            } finally {
                inFlightItemActions.remove(actionKey)
            }
        }
    }

    fun markCommentAsSpam(comment: Comment) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val postId = comment.post?.id ?: return
        val actionKey = "comment_markCommentAsSpam_${comment.id}"
        if (!inFlightItemActions.add(actionKey)) return
        viewModelScope.launch {
            try {
                repository.markCommentAsSpam(blogId, postId, comment.id)
                    .onSuccess {
                        _uiState.update { it.copy(infoMessage = "Komentar ditandai sebagai spam.") }
                        setCommentFilter(_uiState.value.commentFilter)
                    }
                    .onFailure { e -> handleApiError(e, "Gagal menandai spam.") }
            } finally {
                inFlightItemActions.remove(actionKey)
            }
        }
    }

    fun removeCommentContent(comment: Comment) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val postId = comment.post?.id ?: return
        val actionKey = "comment_removeCommentContent_${comment.id}"
        if (!inFlightItemActions.add(actionKey)) return
        viewModelScope.launch {
            try {
                repository.removeCommentContent(blogId, postId, comment.id)
                    .onSuccess {
                        _uiState.update { it.copy(infoMessage = "Isi komentar dihapus.") }
                        setCommentFilter(_uiState.value.commentFilter)
                    }
                    .onFailure { e -> handleApiError(e, "Gagal menghapus isi komentar.") }
            } finally {
                inFlightItemActions.remove(actionKey)
            }
        }
    }

    fun deleteComment(comment: Comment) {
        val blogId = _uiState.value.selectedBlog?.id ?: return
        val postId = comment.post?.id ?: return
        val actionKey = "comment_deleteComment_${comment.id}"
        if (!inFlightItemActions.add(actionKey)) return
        viewModelScope.launch {
            try {
                repository.deleteComment(blogId, postId, comment.id)
                    .onSuccess {
                        _uiState.update { it.copy(infoMessage = "Komentar dihapus permanen.") }
                        setCommentFilter(_uiState.value.commentFilter)
                    }
                    .onFailure { e -> handleApiError(e, "Gagal menghapus komentar.") }
            } finally {
                inFlightItemActions.remove(actionKey)
            }
        }
    }

    fun setError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun saveAiSettings(settings: AiComposerSettings) {
        _uiState.update { it.copy(aiSettings = settings, infoMessage = "Pengaturan AI disimpan.") }
        viewModelScope.launch {
            prefs.saveAiComposerSettings(settings)
        }
    }

    fun updateAiDraftUrls(url1: String, url2: String, url3: String) {
        _uiState.update {
            it.copy(
                aiDraftUrl1 = url1,
                aiDraftUrl2 = url2,
                aiDraftUrl3 = url3
            )
        }
        viewModelScope.launch {
            prefs.saveAiDraftUrls(url1, url2, url3)
        }
    }

    fun clearAiDraftUrls() {
        updateAiDraftUrls("", "", "")
    }

    fun clearAiComposeError() {
        _uiState.update { it.copy(aiComposeError = null) }
    }

    fun refreshAiModels(apiKey: String) {
        if (_uiState.value.isLoadingAiModels) return
        _uiState.update { it.copy(isLoadingAiModels = true, aiModelStatus = null) }
        viewModelScope.launch {
            AiComposerClient.fetchAvailableModels(apiKey)
                .onSuccess { models ->
                    prefs.saveCachedAiModelsJson(encodeCachedModels(models))
                    _uiState.update {
                        it.copy(
                            isLoadingAiModels = false,
                            availableAiModels = models,
                            aiModelStatus = "${models.size} model dimuat."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingAiModels = false,
                            aiModelStatus = ErrorMapper.toUserMessage(err, "Gagal memuat daftar model.")
                        )
                    }
                }
        }
    }

    fun clearAiModelStatus() {
        _uiState.update { it.copy(aiModelStatus = null) }
    }

    private fun encodeCachedModels(models: List<AiModelOption>): String {
        val arr = org.json.JSONArray()
        models.forEach { m ->
            arr.put(
                org.json.JSONObject()
                    .put("id", m.id)
                    .put("name", m.name)
                    .put("outputTokens", m.outputTokens)
            )
        }
        return arr.toString()
    }

    private fun decodeCachedModels(raw: String): List<AiModelOption> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isEmpty()) continue
                    add(
                        AiModelOption(
                            id = id,
                            name = obj.optString("name").ifBlank { id },
                            outputTokens = obj.optInt("outputTokens", 0)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCustomAiStyle(existingSlug: String?, label: String, description: String, role: String, rules: String) {
        val current = _uiState.value.aiSettings
        val existingList = AiNewsStyles.parseCustomStyles(current.customStylesJson).toMutableList()
        val slug = existingSlug?.takeIf { it.isNotBlank() }
            ?: ("custom_" + System.currentTimeMillis())
        val updatedStyle = AiWritingStyle(
            slug = slug,
            label = label.trim(),
            description = description.trim().ifBlank { "Gaya tulis kustom." },
            prompt = AiNewsStyles.buildCustomPrompt(role, rules),
            isCustom = true,
            role = role.trim(),
            rules = rules.trim()
        )
        val idx = existingList.indexOfFirst { it.slug == slug }
        if (idx >= 0) existingList[idx] = updatedStyle else existingList.add(updatedStyle)
        val newJson = AiNewsStyles.serializeCustomStyles(existingList)
        saveAiSettings(current.copy(customStylesJson = newJson))
    }

    fun deleteCustomAiStyle(slug: String) {
        val current = _uiState.value.aiSettings
        val filtered = AiNewsStyles.parseCustomStyles(current.customStylesJson).filterNot { it.slug == slug }
        val newJson = AiNewsStyles.serializeCustomStyles(filtered)
        val newDefault = if (current.styleSlug == slug) "journalistic" else current.styleSlug
        saveAiSettings(current.copy(customStylesJson = newJson, styleSlug = newDefault))
    }

    private data class PreparedAiSource(
        val sourceText: String,
        val sourceCount: Int,
        val mainImageUrl: String,
        val mainImageCredit: String,
        val mainImageSourceUrl: String,
        val contentImages: List<com.ultra.blogger.util.ScrapedImageRef>,
        val succeededUrls: List<String>,
        val attemptSummary: List<String>,
        val warnings: List<String>,
        val rawHtmlEntries: List<RawHtmlDebugEntry>
    )

    private suspend fun scrapeAndPrepareAiSource(
        sourceUrls: List<String>,
        settings: AiComposerSettings,
        enableImages: Boolean
    ): PreparedAiSource? {
        val cleanedUrls = sourceUrls.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(3)
        if (cleanedUrls.size < 2) {
            _uiState.update {
                it.copy(
                    isComposingAi = false,
                    aiComposeError = "Minimal 2 URL sumber diperlukan (Sumber 1 & Sumber 2 wajib)."
                )
            }
            return null
        }

        val scrapeOpts = ScrapeOptions(
            extractImages = enableImages,
            googleTranslateEnabled = settings.googleTranslateEnabled,
            localCookieEnabled = settings.localCookieEnabled,
            localCookie = settings.localCookie,
            scraperApiEnabled = settings.scraperApiEnabled,
            scraperApiKey = settings.scraperApiKey,
            scraperApiRenderJs = settings.scraperApiRenderJs,
            sourceQsEnabled = settings.sourceQsEnabled,
            sourceQs = settings.sourceQs,
            sourceQsExclude = settings.sourceQsExclude,
            sourceQsLocalEnabled = settings.sourceQsLocalEnabled,
            sourceQsLocalRules = settings.sourceQsLocalRules
        )
        val scrapeRes = ArticleScraper.fetchArticles(cleanedUrls, scrapeOpts)
        val batch = scrapeRes.getOrElse { err ->
            _uiState.update {
                it.copy(
                    isComposingAi = false,
                    aiComposeError = ErrorMapper.toUserMessage(err, "Gagal mengambil isi artikel sumber.")
                )
            }
            return null
        }

        val articles = batch.articles
        val warnings = batch.warnings.toMutableList()
        val attemptSummary = mutableListOf<String>()
        val rawHtmlEntries = mutableListOf<RawHtmlDebugEntry>()

        // Rekam log & HTML mentah untuk SEMUA sumber (sukses maupun gagal), seperti view-scraper.php.
        batch.sourceLogs.forEach { sl ->
            sl.attemptLog.forEach { log ->
                val htmlBody = log.rawHtml
                if (!htmlBody.isNullOrBlank()) {
                    val safeDomain = ArticleScraper.domainOf(sl.url).replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "source" }
                    rawHtmlEntries.add(
                        RawHtmlDebugEntry(
                            label = "HTML Sumber ${sl.sourceNumber} (${AiComposerClient.viaLabel(log.method)})",
                            filename = "raw_s${sl.sourceNumber}_${safeDomain}_${log.method}.html",
                            html = htmlBody
                        )
                    )
                }
            }
            val logDetail = if (sl.attemptLog.isEmpty()) {
                "URL tidak valid"
            } else {
                sl.attemptLog.joinToString(" -> ") { log ->
                    val status = when {
                        !log.downloadOk -> "gagal download (${log.downloadMessage})"
                        log.parseOk == false -> "gagal urai (${log.parseMessage})"
                        else -> "sukses"
                    }
                    "${AiComposerClient.viaLabel(log.method)}: $status"
                }
            }
            val outcome = if (sl.success) "sukses via ${AiComposerClient.viaLabel(sl.via)}" else "gagal semua metode"
            attemptSummary.add("Sumber ${sl.sourceNumber} (${ArticleScraper.domainOf(sl.url)}) [$outcome]: $logDetail")
        }

        if (articles.isEmpty()) {
            _uiState.update {
                it.copy(
                    isComposingAi = false,
                    lastAiAttemptSummary = attemptSummary,
                    lastAiWarnings = warnings,
                    lastRawHtmlEntries = rawHtmlEntries,
                    aiComposeError = warnings.joinToString("\n").ifBlank { "Gagal mengambil isi artikel sumber." }
                )
            }
            return null
        }

        var mainImageUrl = ""
        var mainImageCredit = ""
        var mainImageSourceUrl = ""
        val contentImages = mutableListOf<com.ultra.blogger.util.ScrapedImageRef>()
        val succeededUrls = mutableListOf<String>()
        articles.forEach { a ->
            succeededUrls.add(a.url)
            if (enableImages && mainImageUrl.isBlank() && a.mainImageUrl.isNotBlank()) {
                mainImageUrl = a.mainImageUrl
                mainImageCredit = a.mainImageCredit
                mainImageSourceUrl = a.url
            }
            if (enableImages) {
                contentImages.addAll(a.contentImages)
            }
        }
        val sourceText = articles.mapIndexed { idx, a ->
            val domain = ArticleScraper.domainOf(a.url).ifBlank { a.url }
            val header = "=== PRIMARY SOURCE ${idx + 1} (site: ${a.url} ($domain)) ===\n\n"
            header + a.content
        }.joinToString("\n\n")

        if (sourceText.isBlank()) {
            _uiState.update {
                it.copy(isComposingAi = false, aiComposeError = "Teks sumber artikel kosong.")
            }
            return null
        }

        val dedupedContentImages = contentImages
            .distinctBy { ArticleScraper.normalizeImageDedupKey(it.src) }
            .filterNot {
                mainImageUrl.isNotBlank() &&
                    ArticleScraper.normalizeImageDedupKey(it.src) == ArticleScraper.normalizeImageDedupKey(mainImageUrl)
            }
            .take(12)

        return PreparedAiSource(
            sourceText = sourceText,
            sourceCount = articles.size,
            mainImageUrl = mainImageUrl,
            mainImageCredit = mainImageCredit,
            mainImageSourceUrl = mainImageSourceUrl,
            contentImages = dedupedContentImages,
            succeededUrls = succeededUrls,
            attemptSummary = attemptSummary,
            warnings = warnings,
            rawHtmlEntries = rawHtmlEntries
        )
    }

    /**
     * Melakukan scraping URL sumber dengan alur yang sama persis seperti composeArticleWithAi,
     * lalu merakit prompt penuh (tanpa memanggil Gemini) untuk disalin ke clipboard.
     */
    fun prepareCopyPromptOnly(
        sourceUrls: List<String>,
        styleSlug: String,
        enableImages: Boolean = false,
        onPromptReady: (String) -> Unit
    ) {
        if (_uiState.value.isComposingAi) return
        val settings = _uiState.value.aiSettings
        val cleanedUrlsPrecheck = sourceUrls.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(3)
        if (cleanedUrlsPrecheck.size < 2) {
            _uiState.update {
                it.copy(aiComposeError = "Minimal 2 URL sumber diperlukan (Sumber 1 & Sumber 2 wajib).")
            }
            return
        }

        _uiState.update {
            it.copy(
                isComposingAi = true,
                aiComposeError = null,
                lastAiAttemptSummary = emptyList(),
                lastAiWarnings = emptyList()
            )
        }
        viewModelScope.launch {
            val prepared = scrapeAndPrepareAiSource(sourceUrls, settings, enableImages) ?: return@launch
            val prompt = AiNewsStyles.buildPrompt(
                articleText = prepared.sourceText,
                styleSlug = styleSlug,
                outputLanguage = settings.outputLanguage,
                sourceCount = prepared.sourceCount,
                images = prepared.contentImages,
                customStylesJson = settings.customStylesJson
            )
            _uiState.update {
                it.copy(
                    isComposingAi = false,
                    aiComposeError = null,
                    lastAiAttemptSummary = prepared.attemptSummary,
                    lastAiWarnings = prepared.warnings,
                    lastAiPrompt = if (settings.showAiPrompt) prompt else null,
                    lastAiSourceText = prepared.sourceText.trim(),
                    lastRawHtmlEntries = prepared.rawHtmlEntries,
                    infoMessage = "Prompt lengkap dari artikel sumber siap disalin."
                )
            }
            onPromptReady(prompt)
        }
    }

    fun composeArticleWithAi(
        sourceUrls: List<String>,
        styleSlug: String,
        enableImages: Boolean = false,
        reasoningEnabled: Boolean = _uiState.value.aiSettings.reasoningEnabled,
        overrideModel: String? = null,
        onDraftReady: () -> Unit
    ) {
        if (_uiState.value.isComposingAi) return
        val settings = _uiState.value.aiSettings
        val apiKey = settings.activeApiKey()
        if (apiKey.isBlank()) {
            _uiState.update {
                it.copy(
                    aiComposeError = "API Key Google Gemini belum diisi. Ketuk 'Atur' terlebih dahulu."
                )
            }
            return
        }
        val cleanedUrlsPrecheck = sourceUrls.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(3)
        if (cleanedUrlsPrecheck.size < 2) {
            _uiState.update {
                it.copy(aiComposeError = "Minimal 2 URL sumber diperlukan (Sumber 1 & Sumber 2 wajib).")
            }
            return
        }

        _uiState.update {
            it.copy(
                isComposingAi = true,
                aiComposeError = null,
                lastAiAttemptSummary = emptyList(),
                lastAiWarnings = emptyList()
            )
        }
        viewModelScope.launch {
            val prepared = scrapeAndPrepareAiSource(sourceUrls, settings, enableImages) ?: return@launch
            val resolvedModel = overrideModel?.trim()?.takeIf { it.isNotBlank() } ?: settings.activeModel()
            val result = AiComposerClient.rewriteArticle(
                apiKey = apiKey,
                model = resolvedModel,
                styleSlug = styleSlug,
                outputLanguage = settings.outputLanguage,
                articleText = prepared.sourceText,
                sourceCount = prepared.sourceCount,
                reasoningEnabled = reasoningEnabled,
                customStylesJson = settings.customStylesJson,
                mainImageUrl = prepared.mainImageUrl,
                mainImageCredit = prepared.mainImageCredit,
                mainImageSourceUrl = prepared.mainImageSourceUrl,
                contentImages = prepared.contentImages,
                sourceUrls = prepared.succeededUrls,
                showSourceLinks = settings.showSourceLinks,
                attemptSummary = prepared.attemptSummary,
                warnings = prepared.warnings
            )
            result.onSuccess { composed ->
                val newSessionId = nextSessionId()
                prefs.saveActiveSection(0)
                val imgNote = if (enableImages && (prepared.mainImageUrl.isNotBlank() || prepared.contentImages.isNotEmpty())) {
                    " (gambar disisipkan)"
                } else ""
                _uiState.update {
                    it.copy(
                        isComposingAi = false,
                        aiComposeError = null,
                        lastAiAttemptSummary = composed.attemptSummary,
                        lastAiWarnings = composed.warnings,
                        lastAiPrompt = if (settings.showAiPrompt) composed.usedPrompt else null,
                        lastAiSourceText = composed.sourceCopyText,
                        lastRawHtmlEntries = prepared.rawHtmlEntries,
                        activeSection = 0,
                        pendingLocalDraft = null,
                        editor = EditorState(
                            sessionId = newSessionId,
                            editingId = null,
                            title = composed.title,
                            content = composed.htmlContent,
                            labelsText = "",
                            editorMode = EditorMode.HTML,
                            isDraft = true
                        ),
                        infoMessage = "Draf AI siap ditinjau$imgNote."
                    )
                }
                onDraftReady()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isComposingAi = false,
                        lastAiAttemptSummary = prepared.attemptSummary,
                        lastAiWarnings = prepared.warnings,
                        lastRawHtmlEntries = prepared.rawHtmlEntries,
                        aiComposeError = ErrorMapper.toUserMessage(err, "Gagal membuat artikel dengan AI.")
                    )
                }
            }
        }
    }

    fun setInfoMessage(message: String) {
        _uiState.update { it.copy(infoMessage = message) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    private fun handleUnauthorized() {
        RetrofitClient.setAccessToken(null)
        val currentlyAuthenticated = _uiState.value.isAuthenticated
        _uiState.update {
            it.copy(
                isLoading = false,
                isLoadingMorePosts = false,
                isLoadingMorePages = false,
                isLoadingMoreComments = false,
                isCheckingSession = false,
                needsSilentAuth = true,
                isAuthenticated = currentlyAuthenticated,
                errorMessage = null
            )
        }
    }

    private fun handleApiError(error: Throwable, fallback: String) {
        if (ErrorMapper.isUnauthorized(error)) {
            handleUnauthorized()
        } else {
            setError(ErrorMapper.toUserMessage(error, fallback))
        }
    }

    fun logout() {
        loadBlogsJob?.cancel()
        cancelDataJobs()
        inFlightItemActions.clear()
        RetrofitClient.setAccessToken(null)
        viewModelScope.launch {
            prefs.clearSession()
        }
        val currentState = _uiState.value
        _uiState.value = BloggerUiState(
            isCheckingSession = false,
            autoLoginEnabled = false,
            needsSilentAuth = false,
            postSortOrder = currentState.postSortOrder,
            aiSettings = currentState.aiSettings,
            availableAiModels = currentState.availableAiModels
        )
    }

    private data class Quintuple<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
}
