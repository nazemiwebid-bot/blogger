package com.example.bloggerstudio.data.api

import com.example.bloggerstudio.data.model.BlogListResponse
import com.example.bloggerstudio.data.model.Comment
import com.example.bloggerstudio.data.model.CommentListResponse
import com.example.bloggerstudio.data.model.Page
import com.example.bloggerstudio.data.model.PageListResponse
import com.example.bloggerstudio.data.model.PageRequest
import com.example.bloggerstudio.data.model.PageViewsResponse
import com.example.bloggerstudio.data.model.Post
import com.example.bloggerstudio.data.model.PostListResponse
import com.example.bloggerstudio.data.model.PostRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface BloggerApiService {

    // ===== BLOGS & STATS =====
    @GET("users/self/blogs")
    suspend fun getMyBlogs(
        @Query("fetchUserInfo") fetchUserInfo: Boolean = true
    ): BlogListResponse

    @GET("blogs/{blogId}/pageviews")
    suspend fun getBlogPageViews(
        @Path("blogId") blogId: String,
        @Query("range") range: List<String> = listOf("all", "30DAYS", "7DAYS")
    ): PageViewsResponse

    // ===== POSTS =====
    @GET("blogs/{blogId}/posts")
    suspend fun listPosts(
        @Path("blogId") blogId: String,
        @Query("status") status: List<String>? = null,
        @Query("fetchBodies") fetchBodies: Boolean = true,
        @Query("fetchImages") fetchImages: Boolean = true,
        @Query("maxResults") maxResults: Int = 50,
        @Query("orderBy") orderBy: String = "UPDATED"
    ): PostListResponse

    @POST("blogs/{blogId}/posts")
    suspend fun insertPost(
        @Path("blogId") blogId: String,
        @Query("isDraft") isDraft: Boolean = false,
        @Body post: PostRequest
    ): Post

    @PUT("blogs/{blogId}/posts/{postId}")
    suspend fun updatePost(
        @Path("blogId") blogId: String,
        @Path("postId") postId: String,
        @Body post: PostRequest
    ): Post

    @POST("blogs/{blogId}/posts/{postId}/publish")
    suspend fun publishPost(
        @Path("blogId") blogId: String,
        @Path("postId") postId: String
    ): Post

    @POST("blogs/{blogId}/posts/{postId}/revert")
    suspend fun revertPost(
        @Path("blogId") blogId: String,
        @Path("postId") postId: String
    ): Post

    @DELETE("blogs/{blogId}/posts/{postId}")
    suspend fun deletePost(
        @Path("blogId") blogId: String,
        @Path("postId") postId: String,
        @Query("useTrash") useTrash: Boolean = true
    ): Response<Unit>

    // ===== PAGES =====
    @GET("blogs/{blogId}/pages")
    suspend fun listPages(
        @Path("blogId") blogId: String,
        @Query("status") status: List<String>? = null,
        @Query("fetchBodies") fetchBodies: Boolean = true,
        @Query("maxResults") maxResults: Int = 50
    ): PageListResponse

    @POST("blogs/{blogId}/pages")
    suspend fun insertPage(
        @Path("blogId") blogId: String,
        @Query("isDraft") isDraft: Boolean = false,
        @Body page: PageRequest
    ): Page

    @PUT("blogs/{blogId}/pages/{pageId}")
    suspend fun updatePage(
        @Path("blogId") blogId: String,
        @Path("pageId") pageId: String,
        @Body page: PageRequest
    ): Page

    @POST("blogs/{blogId}/pages/{pageId}/publish")
    suspend fun publishPage(
        @Path("blogId") blogId: String,
        @Path("pageId") pageId: String
    ): Page

    @POST("blogs/{blogId}/pages/{pageId}/revert")
    suspend fun revertPage(
        @Path("blogId") blogId: String,
        @Path("pageId") pageId: String
    ): Page

    @DELETE("blogs/{blogId}/pages/{pageId}")
    suspend fun deletePage(
        @Path("blogId") blogId: String,
        @Path("pageId") pageId: String,
        @Query("useTrash") useTrash: Boolean = true
    ): Response<Unit>

    // ===== COMMENTS (Baca & Moderasi) =====
    @GET("blogs/{blogId}/comments")
    suspend fun listCommentsByBlog(
        @Path("blogId") blogId: String,
        @Query("status") status: List<String>? = null,
        @Query("fetchBodies") fetchBodies: Boolean = true,
        @Query("maxResults") maxResults: Int = 50
    ): CommentListResponse

    @POST("blogs/{blogId}/posts/{postId}/comments/{commentId}/approve")
    suspend fun approveComment(
        @Path("blogId") blogId: String,
        @Path("postId") postId: String,
        @Path("commentId") commentId: String
    ): Comment

    @POST("blogs/{blogId}/posts/{postId}/comments/{commentId}/spam")
    suspend fun markCommentAsSpam(
        @Path("blogId") blogId: String,
        @Path("postId") postId: String,
        @Path("commentId") commentId: String
    ): Comment

    @POST("blogs/{blogId}/posts/{postId}/comments/{commentId}/removecontent")
    suspend fun removeCommentContent(
        @Path("blogId") blogId: String,
        @Path("postId") postId: String,
        @Path("commentId") commentId: String
    ): Comment

    @DELETE("blogs/{blogId}/posts/{postId}/comments/{commentId}")
    suspend fun deleteComment(
        @Path("blogId") blogId: String,
        @Path("postId") postId: String,
        @Path("commentId") commentId: String
    ): Response<Unit>
}
