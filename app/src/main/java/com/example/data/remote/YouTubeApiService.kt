package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

interface YouTubeApiService {
    @GET("youtube/v3/videos")
    suspend fun getPopularVideos(
        @Query("part") part: String = "snippet,contentDetails,statistics",
        @Query("chart") chart: String = "mostPopular",
        @Query("regionCode") regionCode: String = "US",
        @Query("videoCategoryId") videoCategoryId: String? = null,
        @Query("maxResults") maxResults: Int = 20,
        @Query("pageToken") pageToken: String? = null,
        @Query("key") apiKey: String
    ): YouTubeVideosResponse

    @GET("youtube/v3/videos")
    suspend fun getVideosByIds(
        @Query("part") part: String = "snippet,contentDetails,statistics",
        @Query("id") ids: String,
        @Query("key") apiKey: String
    ): YouTubeVideosResponse

    @GET("youtube/v3/search")
    suspend fun search(
        @Query("part") part: String = "snippet",
        @Query("q") query: String,
        @Query("type") type: String = "video",
        @Query("order") order: String = "relevance",
        @Query("videoDuration") videoDuration: String? = null,
        @Query("publishedAfter") publishedAfter: String? = null,
        @Query("relatedToVideoId") relatedToVideoId: String? = null,
        @Query("channelId") channelId: String? = null,
        @Query("maxResults") maxResults: Int = 20,
        @Query("pageToken") pageToken: String? = null,
        @Query("key") apiKey: String
    ): YouTubeSearchResponse

    @GET("youtube/v3/channels")
    suspend fun getChannelsByIds(
        @Query("part") part: String = "snippet,statistics",
        @Query("id") ids: String,
        @Query("key") apiKey: String
    ): YouTubeChannelsResponse

    @GET("youtube/v3/playlists")
    suspend fun getChannelPlaylists(
        @Query("part") part: String = "snippet,contentDetails",
        @Query("channelId") channelId: String,
        @Query("maxResults") maxResults: Int = 15,
        @Query("key") apiKey: String
    ): YouTubePlaylistsResponse

    @GET("youtube/v3/videoCategories")
    suspend fun getVideoCategories(
        @Query("part") part: String = "snippet",
        @Query("regionCode") regionCode: String = "US",
        @Query("key") apiKey: String
    ): YouTubeCategoriesResponse
}

@JsonClass(generateAdapter = true)
data class YouTubeVideosResponse(
    @Json(name = "items") val items: List<YouTubeVideoItem> = emptyList(),
    @Json(name = "nextPageToken") val nextPageToken: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeVideoItem(
    @Json(name = "id") val id: String = "",
    @Json(name = "snippet") val snippet: YouTubeSnippet = YouTubeSnippet(),
    @Json(name = "contentDetails") val contentDetails: YouTubeContentDetails? = null,
    @Json(name = "statistics") val statistics: YouTubeStatistics? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchResponse(
    @Json(name = "items") val items: List<YouTubeSearchItem> = emptyList(),
    @Json(name = "nextPageToken") val nextPageToken: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchItem(
    @Json(name = "id") val id: YouTubeSearchId = YouTubeSearchId(),
    @Json(name = "snippet") val snippet: YouTubeSnippet = YouTubeSnippet()
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchId(
    @Json(name = "kind") val kind: String = "",
    @Json(name = "videoId") val videoId: String? = null,
    @Json(name = "channelId") val channelId: String? = null,
    @Json(name = "playlistId") val playlistId: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeChannelsResponse(
    @Json(name = "items") val items: List<YouTubeChannelItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubeChannelItem(
    @Json(name = "id") val id: String = "",
    @Json(name = "snippet") val snippet: YouTubeSnippet = YouTubeSnippet(),
    @Json(name = "statistics") val statistics: YouTubeStatistics? = null
)

@JsonClass(generateAdapter = true)
data class YouTubePlaylistsResponse(
    @Json(name = "items") val items: List<YouTubePlaylistItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubePlaylistItem(
    @Json(name = "id") val id: String = "",
    @Json(name = "snippet") val snippet: YouTubeSnippet = YouTubeSnippet(),
    @Json(name = "contentDetails") val contentDetails: YouTubePlaylistDetails? = null
)

@JsonClass(generateAdapter = true)
data class YouTubePlaylistDetails(
    @Json(name = "itemCount") val itemCount: Long = 0L
)

@JsonClass(generateAdapter = true)
data class YouTubeCategoriesResponse(
    @Json(name = "items") val items: List<YouTubeCategoryItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubeCategoryItem(
    @Json(name = "id") val id: String = "",
    @Json(name = "snippet") val snippet: YouTubeCategorySnippet = YouTubeCategorySnippet()
)

@JsonClass(generateAdapter = true)
data class YouTubeCategorySnippet(
    @Json(name = "title") val title: String = "",
    @Json(name = "assignable") val assignable: Boolean = false
)

@JsonClass(generateAdapter = true)
data class YouTubeSnippet(
    @Json(name = "publishedAt") val publishedAt: String? = null,
    @Json(name = "channelId") val channelId: String = "",
    @Json(name = "title") val title: String = "",
    @Json(name = "description") val description: String = "",
    @Json(name = "channelTitle") val channelTitle: String = "",
    @Json(name = "categoryId") val categoryId: String? = null,
    @Json(name = "tags") val tags: List<String>? = null,
    @Json(name = "thumbnails") val thumbnails: YouTubeThumbnails? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeThumbnails(
    @Json(name = "default") val defaultThumb: YouTubeThumbnail? = null,
    @Json(name = "medium") val medium: YouTubeThumbnail? = null,
    @Json(name = "high") val high: YouTubeThumbnail? = null,
    @Json(name = "standard") val standard: YouTubeThumbnail? = null,
    @Json(name = "maxres") val maxres: YouTubeThumbnail? = null
) {
    fun bestUrl(): String =
        maxres?.url ?: standard?.url ?: high?.url ?: medium?.url ?: defaultThumb?.url ?: ""
}

@JsonClass(generateAdapter = true)
data class YouTubeThumbnail(
    @Json(name = "url") val url: String = ""
)

@JsonClass(generateAdapter = true)
data class YouTubeContentDetails(
    @Json(name = "duration") val duration: String = ""
)

@JsonClass(generateAdapter = true)
data class YouTubeStatistics(
    @Json(name = "viewCount") val viewCount: String? = null,
    @Json(name = "likeCount") val likeCount: String? = null,
    @Json(name = "commentCount") val commentCount: String? = null,
    @Json(name = "subscriberCount") val subscriberCount: String? = null,
    @Json(name = "videoCount") val videoCount: String? = null
)
