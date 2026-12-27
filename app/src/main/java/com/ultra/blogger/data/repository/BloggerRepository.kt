package com.ultra.blogger.data.repository

import com.ultra.blogger.data.api.RetrofitClient
import com.ultra.blogger.data.model.Blog
import com.ultra.blogger.data.model.BloggerUser
import com.ultra.blogger.data.model.Comment
import com.ultra.blogger.data.model.Page
import com.ultra.blogger.data.model.PageRequest
import com.ultra.blogger.data.model.PageViewsResponse
import com.ultra.blogger.data.model.PagedResult
import com.ultra.blogger.data.model.Post
import com.ultra.blogger.data.model.PostRequest
import com.ultra.blogger.data.model.ResourceId

class BloggerRepository {
    private val api get() = RetrofitClient.api

    suspend fun fetchCurrentUser(): Result<BloggerUser> = runCatching {
        api.getMyUser()
    }

    suspend fun fetchBlogs(): Result<List<Blog>> = runCatching {
        val primary = api.getMyBlogs(fetchUserInfo = true).items.orEmpty()
        if (primary.isNotEmpty()) {
            primary
        } else {
            api.getMyBlogs(fetchUserInfo = false).items.orEmpty()
        }
    }

    suspend fun fetchBlogByUrl(rawUrl: String): Result<Blog> = runCatching {
        val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl.trim()
        } else {
            "https://${rawUrl.trim()}"
        }
        api.getBlogByUrl(normalized)
    }

    suspend fun fetchPageViews(blogId: String): Result<PageViewsResponse> = runCatching {
        api.getBlogPageViews(blogId)
    }

    suspend fun fetchPosts(
        blogId: String,
        statusFilter: String = "ALL",
        pageToken: String? = null
    ): Result<PagedResult<Post>> = runCatching {
        val statuses = when (statusFilter) {
            "LIVE" -> listOf("LIVE")
            "DRAFT" -> listOf("DRAFT")
            "SCHEDULED" -> listOf("SCHEDULED")
            else -> listOf("LIVE", "DRAFT", "SCHEDULED")
        }
        val resp = api.listPosts(blogId = blogId, status = statuses, pageToken = pageToken)
        PagedResult(items = resp.items.orEmpty(), nextPageToken = resp.nextPageToken)
    }

    suspend fun searchPosts(blogId: String, query: String): Result<List<Post>> = runCatching {
        api.searchPosts(blogId = blogId, query = query.trim()).items.orEmpty()
    }

    suspend fun savePost(
        blogId: String,
        postId: String?,
        title: String,
        content: String,
        labels: List<String>,
        asDraft: Boolean,
        scheduledPublishIso: String? = null
    ): Result<Post> = runCatching {
        val request = PostRequest(
            blog = ResourceId(blogId),
            title = title,
            content = content,
            labels = labels.ifEmpty { null },
            published = scheduledPublishIso
        )
        if (postId.isNullOrBlank()) {
            val created = api.insertPost(
                blogId = blogId,
                isDraft = asDraft || !scheduledPublishIso.isNullOrBlank(),
                post = request
            )
            if (!asDraft && !scheduledPublishIso.isNullOrBlank()) {
                api.publishPost(blogId = blogId, postId = created.id, publishDate = scheduledPublishIso)
            } else {
                created
            }
        } else {
            val updated = api.updatePost(blogId = blogId, postId = postId, post = request)
            when {
                !asDraft && !scheduledPublishIso.isNullOrBlank() ->
                    api.publishPost(blogId = blogId, postId = postId, publishDate = scheduledPublishIso)
                !asDraft && updated.status == "DRAFT" ->
                    api.publishPost(blogId = blogId, postId = postId)
                asDraft && updated.status == "LIVE" ->
                    api.revertPost(blogId = blogId, postId = postId)
                else -> updated
            }
        }
    }

    suspend fun publishPost(blogId: String, postId: String): Result<Post> = runCatching {
        api.publishPost(blogId, postId)
    }

    suspend fun revertPost(blogId: String, postId: String): Result<Post> = runCatching {
        api.revertPost(blogId, postId)
    }

    suspend fun deletePost(blogId: String, postId: String, useTrash: Boolean = true): Result<Unit> = runCatching {
        val resp = api.deletePost(blogId, postId, useTrash = useTrash)
        if (!resp.isSuccessful) error("Gagal menghapus postingan (${resp.code()})")
    }

    suspend fun fetchPages(
        blogId: String,
        pageToken: String? = null
    ): Result<PagedResult<Page>> = runCatching {
        val resp = api.listPages(
            blogId = blogId,
            status = listOf("LIVE", "DRAFT"),
            pageToken = pageToken
        )
        PagedResult(items = resp.items.orEmpty(), nextPageToken = resp.nextPageToken)
    }

    suspend fun savePage(
        blogId: String,
        pageId: String?,
        title: String,
        content: String,
        asDraft: Boolean
    ): Result<Page> = runCatching {
        val request = PageRequest(
            blog = ResourceId(blogId),
            title = title,
            content = content
        )
        if (pageId.isNullOrBlank()) {
            api.insertPage(blogId = blogId, isDraft = asDraft, page = request)
        } else {
            val updated = api.updatePage(blogId = blogId, pageId = pageId, page = request)
            when {
                !asDraft && updated.status == "DRAFT" -> api.publishPage(blogId = blogId, pageId = pageId)
                asDraft && updated.status == "LIVE" -> api.revertPage(blogId = blogId, pageId = pageId)
                else -> updated
            }
        }
    }

    suspend fun publishPage(blogId: String, pageId: String): Result<Page> = runCatching {
        api.publishPage(blogId, pageId)
    }

    suspend fun revertPage(blogId: String, pageId: String): Result<Page> = runCatching {
        api.revertPage(blogId, pageId)
    }

    suspend fun deletePage(blogId: String, pageId: String, useTrash: Boolean = true): Result<Unit> = runCatching {
        val resp = api.deletePage(blogId, pageId, useTrash = useTrash)
        if (!resp.isSuccessful) error("Gagal menghapus halaman (${resp.code()})")
    }

    suspend fun fetchComments(
        blogId: String,
        statusFilter: String = "ALL",
        pageToken: String? = null
    ): Result<PagedResult<Comment>> = runCatching {
        val statuses = when (statusFilter) {
            "LIVE" -> listOf("LIVE")
            "PENDING" -> listOf("PENDING")
            "SPAM" -> listOf("SPAM")
            else -> listOf("LIVE", "PENDING", "SPAM")
        }
        val resp = api.listCommentsByBlog(blogId = blogId, status = statuses, pageToken = pageToken)
        PagedResult(items = resp.items.orEmpty(), nextPageToken = resp.nextPageToken)
    }

    suspend fun approveComment(blogId: String, postId: String, commentId: String): Result<Comment> = runCatching {
        api.approveComment(blogId, postId, commentId)
    }

    suspend fun markCommentAsSpam(blogId: String, postId: String, commentId: String): Result<Comment> = runCatching {
        api.markCommentAsSpam(blogId, postId, commentId)
    }

    suspend fun removeCommentContent(blogId: String, postId: String, commentId: String): Result<Comment> = runCatching {
        api.removeCommentContent(blogId, postId, commentId)
    }

    suspend fun deleteComment(blogId: String, postId: String, commentId: String): Result<Unit> = runCatching {
        val resp = api.deleteComment(blogId, postId, commentId)
        if (!resp.isSuccessful) error("Gagal menghapus komentar (${resp.code()})")
    }
}
