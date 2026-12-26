package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VideoSource { PLATFORM, YOUTUBE }
enum class VideoVisibility { PUBLIC, UNLISTED, PRIVATE }
enum class PlaylistVisibility { PUBLIC, PRIVATE }
enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class StreamQuality { AUTO, P360, P480, P720, P1080 }
enum class PremiumStatus { FREE, ACTIVE_MONTHLY, ACTIVE_ANNUAL, CANCELLED }
enum class ReactionType { LIKE, DISLIKE, NONE }
enum class SearchScope { ALL, PLATFORM, YOUTUBE, CHANNELS, PLAYLISTS, SHORTS }
enum class DownloadStatus { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED }
enum class UploadDateFilter { ANY, TODAY, THIS_WEEK, THIS_MONTH }
enum class DurationFilter { ANY, SHORT, MEDIUM, LONG }
enum class SearchSort { RELEVANCE, DATE, VIEW_COUNT, RATING }
enum class CommentSort { TOP, NEWEST }

fun StreamQuality.toFirestoreValue(): String = when (this) {
    StreamQuality.AUTO -> "AUTO"
    StreamQuality.P360 -> "360P"
    StreamQuality.P480 -> "480P"
    StreamQuality.P720 -> "720P"
    StreamQuality.P1080 -> "1080P"
}

fun qualityFromFirestore(raw: String?): StreamQuality = when (raw) {
    "360P" -> StreamQuality.P360
    "480P" -> StreamQuality.P480
    "720P" -> StreamQuality.P720
    "1080P" -> StreamQuality.P1080
    else -> StreamQuality.AUTO
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val themeMode: String = "DARK",
    val autoplayNext: Boolean = true,
    val defaultQuality: String = "AUTO",
    val premiumStatus: String = "FREE",
    val premiumExpiryEpochMs: Long = 0L,
    val youtubeChannelConnected: Boolean = false,
    val youtubeChannelTitle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CreatorProfile(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val name: String = "",
    val handle: String = "",
    val description: String = "",
    val avatarUrl: String = "",
    val visibility: String = "PUBLIC",
    val verified: Boolean = false,
    val subscriberCount: Long = 0L,
    val videoCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformVideo(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val creatorAvatarUrl: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Tech",
    val tags: List<String> = emptyList(),
    val streamUrl: String = "",
    val downloadableUrl: String = "",
    val thumbnailUrl: String = "",
    val durationSeconds: Long = 0L,
    val shortForm: Boolean = false,
    val downloadAllowed: Boolean = true,
    val visibility: String = "PUBLIC",
    val viewsCount: Long = 0L,
    val likesCount: Long = 0L,
    val dislikesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoComment(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorAvatarUrl: String = "",
    val parentCommentId: String = "",
    val body: String = "",
    val likesCount: Long = 0L,
    val moderationStatus: String = "VISIBLE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionRecord(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val source: String = "PLATFORM",
    val name: String = "",
    val handle: String = "",
    val avatarUrl: String = "",
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlaylistRecord(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val visibility: String = "PRIVATE",
    val itemCount: Long = 0L,
    val coverUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlaylistEntry(
    @DocumentId val id: String = "",
    val videoKey: String = "",
    val source: String = "PLATFORM",
    val title: String = "",
    val creatorName: String = "",
    val thumbnailUrl: String = "",
    val durationSeconds: Long = 0L,
    val streamUrl: String = "",
    val externalUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchHistoryEntry(
    @DocumentId val id: String = "",
    val videoKey: String = "",
    val source: String = "PLATFORM",
    val title: String = "",
    val creatorName: String = "",
    val thumbnailUrl: String = "",
    val streamUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    @ServerTimestamp val lastWatchedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedVideoEntry(
    @DocumentId val id: String = "",
    val videoKey: String = "",
    val source: String = "PLATFORM",
    val title: String = "",
    val creatorName: String = "",
    val thumbnailUrl: String = "",
    val streamUrl: String = "",
    val durationSeconds: Long = 0L,
    val saved: Boolean = false,
    val reaction: String = "NONE",
    val downloadAllowed: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SearchHistoryEntry(
    @DocumentId val id: String = "",
    val query: String = "",
    val scope: String = "ALL",
    @ServerTimestamp val searchedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val kind: String = "UPLOAD",
    val title: String = "",
    val body: String = "",
    val targetId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DownloadRecord(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val title: String = "",
    val creatorName: String = "",
    val thumbnailUrl: String = "",
    val qualityLabel: String = "720p",
    val localPath: String = "",
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val status: String = "QUEUED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUserRecord(
    @DocumentId val id: String = "",
    val targetUid: String = "",
    val displayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class YouTubeConnectionState(
    @DocumentId val id: String = "",
    val connected: Boolean = false,
    val channelId: String = "",
    val channelTitle: String = "",
    val channelAvatarUrl: String = "",
    val subscriberCount: Long = 0L,
    val scopeGranted: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Unified UI model for displaying both Kinetiq platform videos and live YouTube Data API v3 results.
 */
data class FeedVideo(
    val id: String,
    val source: VideoSource,
    val title: String,
    val description: String,
    val creatorId: String,
    val creatorName: String,
    val creatorAvatarUrl: String = "",
    val thumbnailUrl: String = "",
    val streamUrl: String = "",
    val downloadableUrl: String = "",
    val durationSeconds: Long = 0L,
    val viewsCount: Long = 0L,
    val likesCount: Long = 0L,
    val dislikesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val category: String = "General",
    val publishedLabel: String = "",
    val shortForm: Boolean = false,
    val downloadAllowed: Boolean = false,
    val ownerUid: String = "",
    val visibility: VideoVisibility = VideoVisibility.PUBLIC,
    val tags: List<String> = emptyList(),
    val externalUrl: String = "",
    val isLocalOffline: Boolean = false,
    val localFilePath: String = ""
) {
    val storageKey: String
        get() = if (source == VideoSource.YOUTUBE) "yt_${sanitizeId(id)}" else "pf_${sanitizeId(id)}"
}

fun sanitizeId(raw: String): String {
    val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    return cleaned.take(110).ifBlank { "item_0" }
}

fun PlatformVideo.toFeedVideo(): FeedVideo = FeedVideo(
    id = id,
    source = VideoSource.PLATFORM,
    title = title,
    description = description,
    creatorId = creatorId,
    creatorName = creatorName,
    creatorAvatarUrl = creatorAvatarUrl,
    thumbnailUrl = thumbnailUrl,
    streamUrl = streamUrl,
    downloadableUrl = downloadableUrl.ifBlank { streamUrl },
    durationSeconds = durationSeconds,
    viewsCount = viewsCount,
    likesCount = likesCount,
    dislikesCount = dislikesCount,
    commentsCount = commentsCount,
    category = category,
    publishedLabel = formatRelativeDate(createdAt),
    shortForm = shortForm,
    downloadAllowed = downloadAllowed,
    ownerUid = ownerUid,
    visibility = enumValues<VideoVisibility>().firstOrNull { it.name == visibility } ?: VideoVisibility.PUBLIC,
    tags = tags,
    externalUrl = ""
)

fun formatCompactCount(count: Long): String = when {
    count >= 1_000_000_000L -> String.format("%.1fB", count / 1_000_000_000.0)
    count >= 1_000_000L -> String.format("%.1fM", count / 1_000_000.0)
    count >= 1_000L -> String.format("%.1fK", count / 1_000.0)
    else -> count.toString()
}

fun formatDuration(seconds: Long): String {
    if (seconds <= 0L) return "0:00"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
    else String.format("%d:%02d", m, s)
}

fun formatRelativeDate(timestamp: Timestamp?): String {
    if (timestamp == null) return "Just now"
    val diffSec = ((System.currentTimeMillis() - timestamp.toDate().time) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "Just now"
        diffSec < 3600 -> "${diffSec / 60}m ago"
        diffSec < 86400 -> "${diffSec / 3600}h ago"
        diffSec < 604800 -> "${diffSec / 86400}d ago"
        diffSec < 2592000 -> "${diffSec / 604800}w ago"
        diffSec < 31536000 -> "${diffSec / 2592000}mo ago"
        else -> "${diffSec / 31536000}y ago"
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
