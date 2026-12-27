package com.ultra.blogger.data.model

import com.google.gson.annotations.SerializedName

data class BloggerUser(
    val kind: String? = null,
    val id: String? = null,
    val displayName: String? = null,
    val url: String? = null
)

data class BlogListResponse(
    val kind: String? = null,
    val items: List<Blog>? = null
)

data class Blog(
    val id: String = "",
    val name: String = "",
    val description: String? = null,
    val url: String? = null,
    val status: String? = null,
    val posts: CountSummary? = null,
    val pages: CountSummary? = null
)

data class CountSummary(
    val totalItems: Int = 0
)

data class PageViewsResponse(
    val kind: String? = null,
    val blogId: String? = null,
    val counts: List<PageViewCount>? = null
)

data class PageViewCount(
    val timeRange: String = "",
    val count: String = "0"
)

data class PostListResponse(
    val kind: String? = null,
    val nextPageToken: String? = null,
    val items: List<Post>? = null
)

data class Post(
    val id: String = "",
    val blog: ResourceId? = null,
    val published: String? = null,
    val updated: String? = null,
    val url: String? = null,
    val title: String = "",
    val content: String = "",
    val author: Author? = null,
    val replies: RepliesSummary? = null,
    val labels: List<String>? = null,
    val status: String? = null
)

data class PostRequest(
    val kind: String = "blogger#post",
    val blog: ResourceId? = null,
    val title: String,
    val content: String,
    val labels: List<String>? = null,
    val published: String? = null
)

data class PageListResponse(
    val kind: String? = null,
    val nextPageToken: String? = null,
    val items: List<Page>? = null
)

data class Page(
    val id: String = "",
    val blog: ResourceId? = null,
    val published: String? = null,
    val updated: String? = null,
    val url: String? = null,
    val title: String = "",
    val content: String = "",
    val author: Author? = null,
    val status: String? = null
)

data class PageRequest(
    val kind: String = "blogger#page",
    val blog: ResourceId? = null,
    val title: String,
    val content: String
)

data class CommentListResponse(
    val kind: String? = null,
    val nextPageToken: String? = null,
    val items: List<Comment>? = null
)

data class Comment(
    val id: String = "",
    val status: String? = null,
    val blog: ResourceId? = null,
    val post: ResourceId? = null,
    val inReplyTo: ResourceId? = null,
    val published: String? = null,
    val updated: String? = null,
    val content: String = "",
    val author: Author? = null
)

data class ResourceId(
    val id: String = ""
)

data class Author(
    val id: String? = null,
    val displayName: String? = null,
    val url: String? = null,
    val image: AuthorImage? = null
)

data class AuthorImage(
    val url: String? = null
)

data class RepliesSummary(
    @SerializedName("totalItems")
    val totalItems: String? = "0",
    val selfLink: String? = null
)

data class PagedResult<T>(
    val items: List<T>,
    val nextPageToken: String?
)
