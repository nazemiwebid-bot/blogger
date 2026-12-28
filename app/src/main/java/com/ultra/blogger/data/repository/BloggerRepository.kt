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
import kotlinx.coroutines.CancellationException

class BloggerRepository {
    private val api get() = RetrofitClient.api

    private suspend inline fun <T> safeCall(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun fetchCurrentUser(): Result<BloggerUser> = safeCall {
        api.getMyUser()
    }

    suspend fun fetchBlogs(): Result<List<Blog>> = safeCall {
        val primary = api.getMyBlogs(fetchUserInfo = true).items.orEmpty()
        if (primary.isNotEmpty()) {
            primary
        } else {
            api.getMyBlogs(fetchUserInfo = false).items.orEmpty()
        }
    }

    suspend fun fetchBlogByUrl(rawUrl: String): Result<Blog> = safeCall {
        val trimmed = rawUrl.trim()
        val normalized = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        api.getBlogByUrl(normalized)
    }

    suspend fun fetchPageViews(blogId: String): Result<PageViewsResponse> = safeCall {
        api.getBlogPageViews(blogId)
    }

    suspend fun fetchPosts(
        blogId: String,
        statusFilter: String = "ALL",
        pageToken: String? = null,
        orderBy: String = "UPDATED"
    ): Result<PagedResult<Post>> = safeCall {
        val statuses = when (statusFilter) {
            "LIVE" -> listOf("LIVE")
            "DRAFT" -> listOf("DRAFT")
            "SCHEDULED" -> listOf("SCHEDULED")
            else -> listOf("LIVE", "DRAFT", "SCHEDULED")
        }
        val resp = api.listPosts(
            blogId = blogId,
            status = statuses,
            orderBy = orderBy,
            pageToken = pageToken
        )
        PagedResult(items = resp.items.orEmpty(), nextPageToken = resp.nextPageToken)
    }

    suspend fun searchPosts(
        blogId: String,
        query: String,
        orderBy: String = "UPDATED"
    ): Result<List<Post>> = safeCall {
        api.searchPosts(
            blogId = blogId,
            query = query.trim(),
            orderBy = orderBy
        ).items.orEmpty()
    }

    suspend fun savePost(
        blogId: String,
        postId: String?,
        title: String,
        content: String,
        labels: List<String>,
        asDraft: Boolean,
        scheduledPublishIso: String? = null,
        onDraftCreated: ((String) -> Unit)? = null
    ): Result<Post> = safeCall {
        val isCreating = postId.isNullOrBlank()
        // Saat PATCH (edit), kirim list kosong [] apa adanya agar label lama benar-benar dihapus.
        // Saat POST (baru), null cukup agar tidak mengirim array kosong.
        val request = PostRequest(
            blog = ResourceId(blogId),
            title = title,
            content = content,
            labels = if (isCreating) labels.ifEmpty { null } else labels,
            published = scheduledPublishIso
        )
        if (isCreating) {
            val isScheduled = !asDraft && !scheduledPublishIso.isNullOrBlank()
            val created = api.insertPost(
                blogId = blogId,
                isDraft = asDraft || isScheduled,
                post = request
            )
            // Simpan ID draf lebih dulu agar percobaan ulang tidak membuat duplikat jika publishPost gagal.
            if (isScheduled && created.id.isNotBlank()) {
                onDraftCreated?.invoke(created.id)
                api.publishPost(
                    blogId = blogId,
                    postId = created.id,
                    publishDate = scheduledPublishIso
                )
            } else {
                created
            }
        } else {
            val targetId = requireNotNull(postId)
            val updated = api.updatePost(blogId = blogId, postId = targetId, post = request)
            val statusUpper = updated.status?.uppercase()
            when {
                !asDraft && !scheduledPublishIso.isNullOrBlank() ->
                    api.publishPost(blogId = blogId, postId = targetId, publishDate = scheduledPublishIso)
                !asDraft && (statusUpper == "DRAFT" || statusUpper == "SCHEDULED") ->
                    api.publishPost(blogId = blogId, postId = targetId)
                asDraft && (statusUpper == "LIVE" || statusUpper == "SCHEDULED") ->
                    api.revertPost(blogId = blogId, postId = targetId)
                else -> updated
            }
        }
    }

    suspend fun publishPost(blogId: String, postId: String): Result<Post> = safeCall {
        api.publishPost(blogId, postId)
    }

    suspend fun revertPost(blogId: String, postId: String): Result<Post> = safeCall {
        api.revertPost(blogId, postId)
    }

    suspend fun deletePost(blogId: String, postId: String, useTrash: Boolean = true): Result<Unit> = safeCall {
        val resp = api.deletePost(blogId, postId, useTrash = useTrash)
        if (!resp.isSuccessful) error("Gagal menghapus postingan (${resp.code()})")
    }

    suspend fun fetchPages(
        blogId: String,
        pageToken: String? = null
    ): Result<PagedResult<Page>> = safeCall {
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
    ): Result<Page> = safeCall {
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

    suspend fun publishPage(blogId: String, pageId: String): Result<Page> = safeCall {
        api.publishPage(blogId, pageId)
    }

    suspend fun revertPage(blogId: String, pageId: String): Result<Page> = safeCall {
        api.revertPage(blogId, pageId)
    }

    suspend fun deletePage(blogId: String, pageId: String, useTrash: Boolean = true): Result<Unit> = safeCall {
        val resp = api.deletePage(blogId, pageId, useTrash = useTrash)
        if (!resp.isSuccessful) error("Gagal menghapus halaman (${resp.code()})")
    }

    suspend fun fetchComments(
        blogId: String,
        statusFilter: String = "ALL",
        pageToken: String? = null,
        postId: String? = null
    ): Result<PagedResult<Comment>> = safeCall {
        // Mengikuti spesifikasi resmi Blogger API v3 (lowercase).
        val statuses = when (statusFilter) {
            "LIVE" -> listOf("live")
            "PENDING" -> listOf("pending")
            "SPAM" -> listOf("spam")
            else -> listOf("live", "pending", "spam")
        }
        val resp = if (!postId.isNullOrBlank()) {
            api.listCommentsByPost(
                blogId = blogId,
                postId = postId,
                status = statuses,
                pageToken = pageToken
            )
        } else {
            api.listCommentsByBlog(
                blogId = blogId,
                status = statuses,
                pageToken = pageToken
            )
        }
        PagedResult(items = resp.items.orEmpty(), nextPageToken = resp.nextPageToken)
    }

    suspend fun approveComment(blogId: String, postId: String, commentId: String): Result<Comment> = safeCall {
        api.approveComment(blogId, postId, commentId)
    }

    suspend fun markCommentAsSpam(blogId: String, postId: String, commentId: String): Result<Comment> = safeCall {
        api.markCommentAsSpam(blogId, postId, commentId)
    }

    suspend fun removeCommentContent(blogId: String, postId: String, commentId: String): Result<Comment> = safeCall {
        api.removeCommentContent(blogId, postId, commentId)
    }

    suspend fun deleteComment(blogId: String, postId: String, commentId: String): Result<Unit> = safeCall {
        val resp = api.deleteComment(blogId, postId, commentId)
        if (!resp.isSuccessful) error("Gagal menghapus komentar (${resp.code()})")
    }
}
