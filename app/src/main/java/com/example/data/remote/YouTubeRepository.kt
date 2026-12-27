package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.example.data.local.RuntimeConfigManager
import com.example.data.model.DurationFilter
import com.example.data.model.FeedVideo
import com.example.data.model.SearchSort
import com.example.data.model.UploadDateFilter
import com.example.data.model.VideoSource
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

sealed interface YouTubeResult<out T> {
    data object ApiKeyMissing : YouTubeResult<Nothing>
    data class Success<T>(val data: T, val nextPageToken: String? = null) : YouTubeResult<T>
    data class Error(val message: String, val isQuotaExceeded: Boolean = false) : YouTubeResult<Nothing>
}

data class YouTubeChannelInfo(
    val id: String,
    val title: String,
    val description: String,
    val avatarUrl: String,
    val subscriberCount: Long,
    val videoCount: Long
)

data class YouTubePlaylistInfo(
    val id: String,
    val title: String,
    val description: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val itemCount: Long
)

data class YouTubeCategory(
    val id: String,
    val title: String
)

class YouTubeRepository {
    private val apiKey: String
        get() = RuntimeConfigManager.currentYouTubeApiKey().ifBlank { BuildConfig.YOUTUBE_API_KEY }

    val isConfigured: Boolean
        get() = apiKey.isNotBlank() &&
            !apiKey.startsWith("MY_") &&
            apiKey != "YOUR_API_KEY"

    private val service: YouTubeApiService by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        Retrofit.Builder()
            .baseUrl("https://www.googleapis.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(YouTubeApiService::class.java)
    }

    suspend fun getTrendingVideos(
        categoryId: String? = null,
        pageToken: String? = null
    ): YouTubeResult<List<FeedVideo>> {
        if (!isConfigured) return YouTubeResult.ApiKeyMissing
        return try {
            val response = service.getPopularVideos(
                videoCategoryId = categoryId,
                pageToken = pageToken,
                apiKey = apiKey
            )
            YouTubeResult.Success(
                data = response.items.map { it.toFeedVideo() },
                nextPageToken = response.nextPageToken
            )
        } catch (e: Exception) {
            mapError("getTrendingVideos", e)
        }
    }

    suspend fun searchVideos(
        query: String,
        sort: SearchSort = SearchSort.RELEVANCE,
        durationFilter: DurationFilter = DurationFilter.ANY,
        uploadDateFilter: UploadDateFilter = UploadDateFilter.ANY,
        shortsOnly: Boolean = false,
        pageToken: String? = null
    ): YouTubeResult<List<FeedVideo>> {
        if (!isConfigured) return YouTubeResult.ApiKeyMissing
        return try {
            val effectiveQuery = if (shortsOnly && !query.contains("#shorts", ignoreCase = true)) {
                "$query #shorts".trim()
            } else query
            val orderParam = when (sort) {
                SearchSort.RELEVANCE -> "relevance"
                SearchSort.DATE -> "date"
                SearchSort.VIEW_COUNT -> "viewCount"
                SearchSort.RATING -> "rating"
            }
            val durationParam = when {
                shortsOnly -> "short"
                durationFilter == DurationFilter.SHORT -> "short"
                durationFilter == DurationFilter.MEDIUM -> "medium"
                durationFilter == DurationFilter.LONG -> "long"
                else -> null
            }
            val publishedAfter = uploadDateToIso(uploadDateFilter)
            val searchResp = service.search(
                query = effectiveQuery,
                type = "video",
                order = orderParam,
                videoDuration = durationParam,
                publishedAfter = publishedAfter,
                pageToken = pageToken,
                apiKey = apiKey
            )
            val ids = searchResp.items.mapNotNull { it.id.videoId }.distinct()
            if (ids.isEmpty()) return YouTubeResult.Success(emptyList(), searchResp.nextPageToken)
            val details = service.getVideosByIds(ids = ids.joinToString(","), apiKey = apiKey)
            val detailMap = details.items.associateBy { it.id }
            val videos = ids.mapNotNull { detailMap[it]?.toFeedVideo(shortsOnly) }
            YouTubeResult.Success(videos, searchResp.nextPageToken)
        } catch (e: Exception) {
            mapError("searchVideos", e)
        }
    }

    suspend fun searchChannels(query: String): YouTubeResult<List<YouTubeChannelInfo>> {
        if (!isConfigured) return YouTubeResult.ApiKeyMissing
        return try {
            val searchResp = service.search(
                query = query,
                type = "channel",
                maxResults = 15,
                apiKey = apiKey
            )
            val ids = searchResp.items.mapNotNull { it.id.channelId }.distinct()
            if (ids.isEmpty()) return YouTubeResult.Success(emptyList())
            val details = service.getChannelsByIds(ids = ids.joinToString(","), apiKey = apiKey)
            val channels = details.items.map {
                YouTubeChannelInfo(
                    id = it.id,
                    title = it.snippet.title,
                    description = it.snippet.description,
                    avatarUrl = it.snippet.thumbnails?.bestUrl().orEmpty(),
                    subscriberCount = it.statistics?.subscriberCount?.toLongOrNull() ?: 0L,
                    videoCount = it.statistics?.videoCount?.toLongOrNull() ?: 0L
                )
            }
            YouTubeResult.Success(channels)
        } catch (e: Exception) {
            mapError("searchChannels", e)
        }
    }

    suspend fun searchPlaylists(query: String): YouTubeResult<List<YouTubePlaylistInfo>> {
        if (!isConfigured) return YouTubeResult.ApiKeyMissing
        return try {
            val searchResp = service.search(
                query = query,
                type = "playlist",
                maxResults = 15,
                apiKey = apiKey
            )
            val playlists = searchResp.items.mapNotNull { item ->
                val pid = item.id.playlistId ?: return@mapNotNull null
                YouTubePlaylistInfo(
                    id = pid,
                    title = item.snippet.title,
                    description = item.snippet.description,
                    channelTitle = item.snippet.channelTitle,
                    thumbnailUrl = item.snippet.thumbnails?.bestUrl().orEmpty(),
                    itemCount = 0L
                )
            }
            YouTubeResult.Success(playlists)
        } catch (e: Exception) {
            mapError("searchPlaylists", e)
        }
    }

    suspend fun getRelatedVideos(titleQuery: String, excludeVideoId: String): YouTubeResult<List<FeedVideo>> {
        if (!isConfigured) return YouTubeResult.ApiKeyMissing
        return when (val result = searchVideos(titleQuery.take(60))) {
            is YouTubeResult.Success -> YouTubeResult.Success(result.data.filterNot { it.id == excludeVideoId })
            is YouTubeResult.Error -> result
            YouTubeResult.ApiKeyMissing -> YouTubeResult.ApiKeyMissing
        }
    }

    suspend fun getChannelVideos(channelId: String): YouTubeResult<List<FeedVideo>> {
        if (!isConfigured) return YouTubeResult.ApiKeyMissing
        return try {
            val resp = service.search(
                query = "",
                channelId = channelId,
                type = "video",
                order = "date",
                maxResults = 15,
                apiKey = apiKey
            )
            val ids = resp.items.mapNotNull { it.id.videoId }.distinct()
            if (ids.isEmpty()) return YouTubeResult.Success(emptyList())
            val details = service.getVideosByIds(ids = ids.joinToString(","), apiKey = apiKey)
            YouTubeResult.Success(details.items.map { it.toFeedVideo() })
        } catch (e: Exception) {
            mapError("getChannelVideos", e)
        }
    }

    suspend fun getVideoCategories(): YouTubeResult<List<YouTubeCategory>> {
        if (!isConfigured) return YouTubeResult.ApiKeyMissing
        return try {
            val resp = service.getVideoCategories(apiKey = apiKey)
            YouTubeResult.Success(
                resp.items
                    .filter { it.snippet.assignable }
                    .map { YouTubeCategory(id = it.id, title = it.snippet.title) }
            )
        } catch (e: Exception) {
            mapError("getVideoCategories", e)
        }
    }

    private fun YouTubeVideoItem.toFeedVideo(forceShort: Boolean = false): FeedVideo {
        val durationSec = parseIso8601Duration(contentDetails?.duration.orEmpty())
        val isShort = forceShort || (durationSec in 1..60)
        return FeedVideo(
            id = id,
            source = VideoSource.YOUTUBE,
            title = snippet.title,
            description = snippet.description,
            creatorId = snippet.channelId,
            creatorName = snippet.channelTitle,
            thumbnailUrl = snippet.thumbnails?.bestUrl().orEmpty(),
            streamUrl = "",
            durationSeconds = durationSec,
            viewsCount = statistics?.viewCount?.toLongOrNull() ?: 0L,
            likesCount = statistics?.likeCount?.toLongOrNull() ?: 0L,
            commentsCount = statistics?.commentCount?.toLongOrNull() ?: 0L,
            category = snippet.categoryId ?: "YouTube",
            publishedLabel = formatIsoDate(snippet.publishedAt),
            shortForm = isShort,
            downloadAllowed = false, // Strict YouTube compliance: never download protected YouTube streams
            tags = snippet.tags.orEmpty().take(10),
            externalUrl = "https://www.youtube.com/watch?v=$id"
        )
    }

    private fun mapError(tag: String, e: Exception): YouTubeResult.Error {
        Log.w("YouTubeRepo", "$tag failed: ${e.message}", e)
        val isQuota = e is HttpException && e.code() == 403
        val message = when {
            e is HttpException && e.code() == 400 -> "Invalid YouTube API request or key."
            e is HttpException && e.code() == 403 -> "YouTube API quota exceeded or key restricted."
            else -> e.localizedMessage ?: "Failed to load YouTube content."
        }
        return YouTubeResult.Error(message, isQuotaExceeded = isQuota)
    }

    private fun parseIso8601Duration(iso: String): Long {
        if (!iso.startsWith("PT")) return 0L
        var total = 0L
        val regex = Regex("(\\d+)([HMS])")
        regex.findAll(iso).forEach { match ->
            val value = match.groupValues[1].toLongOrNull() ?: 0L
            when (match.groupValues[2]) {
                "H" -> total += value * 3600L
                "M" -> total += value * 60L
                "S" -> total += value
            }
        }
        return total
    }

    private fun uploadDateToIso(filter: UploadDateFilter): String? {
        if (filter == UploadDateFilter.ANY) return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        when (filter) {
            UploadDateFilter.TODAY -> cal.add(Calendar.DAY_OF_YEAR, -1)
            UploadDateFilter.THIS_WEEK -> cal.add(Calendar.DAY_OF_YEAR, -7)
            UploadDateFilter.THIS_MONTH -> cal.add(Calendar.DAY_OF_YEAR, -30)
            UploadDateFilter.ANY -> return null
        }
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(cal.time)
    }

    private fun formatIsoDate(iso: String?): String {
        if (iso.isNullOrBlank()) return "YouTube"
        return iso.take(10)
    }
}
