package com.example.bloggerstudio.data.repository

import com.example.bloggerstudio.data.api.RetrofitClient
import com.example.bloggerstudio.data.model.Blog
import com.example.bloggerstudio.data.model.Comment
import com.example.bloggerstudio.data.model.Page
import com.example.bloggerstudio.data.model.PageRequest
import com.example.bloggerstudio.data.model.PageViewsResponse
import com.example.bloggerstudio.data.model.Post
import com.example.bloggerstudio.data.model.PostRequest
import com.example.bloggerstudio.data.model.ResourceId

class BloggerRepository {
    private val api get() = RetrofitClient.api

    suspend fun fetchBlogs(): Result<List<Blog>> = runCatching {
        api.getMyBlogs().items
    }

    suspend fun fetchPageViews(blogId: String): Result<PageViewsResponse> = runCatching {
        api.getBlogPageViews(blogId)
    }

    suspend fun fetchPosts(blogId: String, statusFilter: String = "ALL"): Result<List<Post>> = runCatching {
        val statuses = when (statusFilter) {
            "LIVE" -> listOf("LIVE")
            "DRAFT" -> listOf("DRAFT")
            "SCHEDULED" -> listOf("SCHEDULED")
            else -> listOf("LIVE", "DRAFT", "SCHEDULED")
        }
        api.listPosts(blogId = blogId, status = statuses).items
    }

    suspend fun savePost(
        blogId: String,
        postId: String?,
        title: String,
        content: String,
        labels: List<String>,
        asDraft: Boolean
    ): Result<Post> = runCatching {
        val request = PostRequest(
            blog = ResourceId(blogId),
            title = title,
            content = content,
            labels = labels.ifEmpty { null }
        )
        if (postId.isNullOrBlank()) {
            api.insertPost(blogId = blogId, isDraft = asDraft, post = request)
        } else {
            val updated = api.updatePost(blogId = blogId, postId = postId, post = request)
            if (!asDraft && updated.status == "DRAFT") {
                api.publishPost(blogId = blogId, postId = postId)
            } else {
                updated
            }
        }
    }

    suspend fun publishPost(blogId: String, postId: String): Result<Post> = runCatching {
        api.publishPost(blogId, postId)
    }

    suspend fun revertPost(blogId: String, postId: String): Result<Post> = runCatching {
        api.revertPost(blogId, postId)
    }

    suspend fun deletePost(blogId: String, postId: String): Result<Unit> = runCatching {
        val resp = api.deletePost(blogId, postId)
        if (!resp.isSuccessful) error("Gagal menghapus postingan (${resp.code()})")
    }

    suspend fun fetchPages(blogId: String): Result<List<Page>> = runCatching {
        api.listPages(blogId = blogId, status = listOf("LIVE", "DRAFT")).items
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
            if (!asDraft && updated.status == "DRAFT") {
                api.publishPage(blogId = blogId, pageId = pageId)
            } else {
                updated
            }
        }
    }

    suspend fun publishPage(blogId: String, pageId: String): Result<Page> = runCatching {
        api.publishPage(blogId, pageId)
    }

    suspend fun revertPage(blogId: String, pageId: String): Result<Page> = runCatching {
        api.revertPage(blogId, pageId)
    }

    suspend fun deletePage(blogId: String, pageId: String): Result<Unit> = runCatching {
        val resp = api.deletePage(blogId, pageId)
        if (!resp.isSuccessful) error("Gagal menghapus halaman (${resp.code()})")
    }

    suspend fun fetchComments(blogId: String, statusFilter: String = "ALL"): Result<List<Comment>> = runCatching {
        val statuses = when (statusFilter) {
            "LIVE" -> listOf("LIVE")
            "PENDING" -> listOf("PENDING")
            "SPAM" -> listOf("SPAM")
            else -> listOf("LIVE", "PENDING", "SPAM")
        }
        api.listCommentsByBlog(blogId = blogId, status = statuses).items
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
