package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.BlockedUserRecord
import com.example.data.model.CreatorProfile
import com.example.data.model.DownloadRecord
import com.example.data.model.FeedVideo
import com.example.data.model.PlatformVideo
import com.example.data.model.PlaylistEntry
import com.example.data.model.PlaylistRecord
import com.example.data.model.ReactionType
import com.example.data.model.SavedVideoEntry
import com.example.data.model.SearchHistoryEntry
import com.example.data.model.SearchScope
import com.example.data.model.SubscriptionRecord
import com.example.data.model.UserProfile
import com.example.data.model.VideoComment
import com.example.data.model.VideoSource
import com.example.data.model.WatchHistoryEntry
import com.example.data.model.YouTubeConnectionState
import com.example.data.model.sanitizeId
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class KinetiqRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, path: String, op: OperationType): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val ex = firestoreError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    // --- User Profile ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, path, OperationType.GET)
        )
    }

    suspend fun ensureUserProfile(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not authenticated"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = (user.displayName ?: "Kinetiq Viewer").take(80).ifBlank { "Kinetiq Viewer" }
                val handleBase = safeName.lowercase().replace(Regex("[^a-z0-9]"), "").take(20).ifBlank { "creator" }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "handle" to "@$handleBase",
                    "bio" to "",
                    "email" to (user.email ?: "").take(160),
                    "photoUrl" to (user.photoUrl?.toString() ?: "").take(500),
                    "themeMode" to "DARK",
                    "autoplayNext" to true,
                    "defaultQuality" to "AUTO",
                    "premiumStatus" to "FREE",
                    "youtubeChannelConnected" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        displayName: String,
        handle: String,
        bio: String,
        themeMode: String,
        autoplayNext: Boolean,
        defaultQuality: String
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val payload = mapOf(
                "displayName" to displayName.trim().take(80).ifBlank { "Kinetiq Viewer" },
                "handle" to handle.trim().take(40).ifBlank { "@viewer" },
                "bio" to bio.trim().take(300),
                "themeMode" to themeMode.takeIf { it in listOf("SYSTEM", "LIGHT", "DARK") }.orEmpty().ifBlank { "DARK" },
                "autoplayNext" to autoplayNext,
                "defaultQuality" to defaultQuality.takeIf { it in listOf("AUTO", "360P", "480P", "720P", "1080P") }.orEmpty().ifBlank { "AUTO" },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountData(): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Platform Videos & Creator Studio ---
    fun observePublicVideos(userId: String): Flow<List<PlatformVideo>> = flow {
        val path = "videos"
        emitAll(
            db.collection("videos")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlatformVideo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    fun observeMyStudioVideos(userId: String): Flow<List<PlatformVideo>> = flow {
        val path = "videos"
        emitAll(
            db.collection("videos")
                .whereEqualTo("ownerUid", userId)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlatformVideo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    fun observeCreators(userId: String): Flow<List<CreatorProfile>> = flow {
        val path = "creators"
        emitAll(
            db.collection("creators")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(40)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CreatorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    suspend fun publishPlatformVideo(
        title: String,
        description: String,
        category: String,
        tags: List<String>,
        streamUrl: String,
        thumbnailUrl: String,
        durationSeconds: Long,
        shortForm: Boolean,
        downloadAllowed: Boolean,
        visibility: String
    ): Result<String> {
        var path = "videos"
        return try {
            val user = auth.currentUser ?: error("User must be signed in")
            val uid = user.uid
            val cleanTitle = title.trim().take(140)
            require(cleanTitle.isNotEmpty()) { "Title is required" }
            val cleanUrl = streamUrl.trim().take(800)
            require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://") || cleanUrl.startsWith("content://")) {
                "Provide a valid stream URL or pick a local media file."
            }
            val safeVis = visibility.takeIf { it in listOf("PUBLIC", "UNLISTED", "PRIVATE") } ?: "PUBLIC"
            val docRef = db.collection("videos").document()
            path = docRef.path
            val payload = mapOf(
                "ownerUid" to uid,
                "creatorId" to sanitizeId(uid),
                "creatorName" to (user.displayName ?: "Kinetiq Creator").take(80).ifBlank { "Kinetiq Creator" },
                "creatorAvatarUrl" to (user.photoUrl?.toString() ?: "").take(500),
                "title" to cleanTitle,
                "description" to description.trim().take(2000),
                "category" to category.trim().take(40).ifBlank { "Tech" },
                "tags" to tags.map { it.trim().take(24) }.filter { it.isNotEmpty() }.take(10),
                "streamUrl" to cleanUrl,
                "downloadableUrl" to if (downloadAllowed && cleanUrl.startsWith("http")) cleanUrl else "",
                "thumbnailUrl" to thumbnailUrl.trim().take(800),
                "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                "shortForm" to shortForm,
                "downloadAllowed" to downloadAllowed,
                "visibility" to safeVis,
                "viewsCount" to 0L,
                "likesCount" to 0L,
                "dislikesCount" to 0L,
                "commentsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            addNotification(
                kind = "UPLOAD",
                title = "Video published",
                body = "\"$cleanTitle\" is now $safeVis on Kinetiq.",
                targetId = docRef.id
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePlatformVideo(
        videoId: String,
        title: String,
        description: String,
        category: String,
        visibility: String,
        downloadAllowed: Boolean
    ): Result<Unit> {
        var path = "videos/$videoId"
        return try {
            requireUserId()
            val safeVis = visibility.takeIf { it in listOf("PUBLIC", "UNLISTED", "PRIVATE") } ?: "PUBLIC"
            db.collection("videos").document(videoId).update(
                mapOf(
                    "title" to title.trim().take(140).ifBlank { "Untitled" },
                    "description" to description.trim().take(2000),
                    "category" to category.trim().take(40).ifBlank { "Tech" },
                    "visibility" to safeVis,
                    "downloadAllowed" to downloadAllowed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlatformVideo(videoId: String): Result<Unit> {
        var path = "videos/$videoId"
        return try {
            requireUserId()
            db.collection("videos").document(videoId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementVideoView(videoId: String): Result<Unit> {
        val path = "videos/$videoId"
        return try {
            requireUserId()
            db.collection("videos").document(videoId).update(
                mapOf(
                    "viewsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Non-fatal for open sample videos not persisted in Firestore
            Result.failure(e)
        }
    }

    // --- Comments & Replies ---
    fun observeComments(userId: String, videoId: String): Flow<List<VideoComment>> = flow {
        val safeVideoId = sanitizeId(videoId)
        val path = "videos/$safeVideoId/comments"
        emitAll(
            db.collection("videos").document(safeVideoId).collection("comments")
                .whereEqualTo("moderationStatus", "VISIBLE")
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    suspend fun postComment(
        videoId: String,
        body: String,
        parentCommentId: String = ""
    ): Result<Unit> {
        val safeVideoId = sanitizeId(videoId)
        var path = "videos/$safeVideoId/comments"
        return try {
            val user = auth.currentUser ?: error("Sign in required")
            val cleanBody = body.trim().take(1000)
            require(cleanBody.isNotEmpty()) { "Comment cannot be empty" }
            val docRef = db.collection("videos").document(safeVideoId).collection("comments").document()
            path = docRef.path
            val payload = mapOf(
                "videoId" to safeVideoId,
                "authorUid" to user.uid,
                "authorName" to (user.displayName ?: "Viewer").take(80).ifBlank { "Viewer" },
                "authorAvatarUrl" to (user.photoUrl?.toString() ?: "").take(500),
                "parentCommentId" to parentCommentId.take(128),
                "body" to cleanBody,
                "likesCount" to 0L,
                "moderationStatus" to "VISIBLE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun likeComment(videoId: String, commentId: String): Result<Unit> {
        val safeVideoId = sanitizeId(videoId)
        val path = "videos/$safeVideoId/comments/$commentId"
        return try {
            requireUserId()
            db.collection("videos").document(safeVideoId).collection("comments").document(commentId)
                .update(
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Subscriptions ---
    fun observeSubscriptions(userId: String): Flow<List<SubscriptionRecord>> = flow {
        val path = "users/$userId/subscriptions"
        emitAll(
            db.collection("users").document(userId).collection("subscriptions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SubscriptionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    suspend fun toggleSubscription(
        channelId: String,
        source: VideoSource,
        name: String,
        handle: String,
        avatarUrl: String,
        currentlySubscribed: Boolean
    ): Result<Unit> {
        var path = "users/unauthenticated/subscriptions"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(channelId)
            val docRef = db.collection("users").document(uid).collection("subscriptions").document(safeId)
            path = docRef.path
            if (currentlySubscribed) {
                docRef.delete().await()
            } else {
                docRef.set(
                    mapOf(
                        "channelId" to safeId,
                        "source" to source.name,
                        "name" to name.take(100).ifBlank { "Creator" },
                        "handle" to handle.take(60),
                        "avatarUrl" to avatarUrl.take(500),
                        "notificationsEnabled" to true,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleChannelNotification(channelId: String, enabled: Boolean): Result<Unit> {
        var path = "users/unauthenticated/subscriptions"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(channelId)
            path = "users/$uid/subscriptions/$safeId"
            db.collection("users").document(uid).collection("subscriptions").document(safeId)
                .update("notificationsEnabled", enabled).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Playlists ---
    fun observePlaylists(userId: String): Flow<List<PlaylistRecord>> = flow {
        val path = "users/$userId/playlists"
        emitAll(
            db.collection("users").document(userId).collection("playlists")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlaylistRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    fun observePlaylistEntries(userId: String, playlistId: String): Flow<List<PlaylistEntry>> = flow {
        val safeId = sanitizeId(playlistId)
        val path = "users/$userId/playlists/$safeId/entries"
        emitAll(
            db.collection("users").document(userId).collection("playlists").document(safeId)
                .collection("entries")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlaylistEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    suspend fun createPlaylist(name: String, description: String, visibility: String): Result<String> {
        var path = "users/unauthenticated/playlists"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Playlist name is required" }
            val safeVis = if (visibility == "PUBLIC") "PUBLIC" else "PRIVATE"
            val docRef = db.collection("users").document(uid).collection("playlists").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "name" to cleanName,
                    "description" to description.trim().take(500),
                    "visibility" to safeVis,
                    "itemCount" to 0L,
                    "coverUrl" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePlaylist(playlistId: String, name: String, description: String, visibility: String): Result<Unit> {
        var path = "users/unauthenticated/playlists/$playlistId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(playlistId)
            path = "users/$uid/playlists/$safeId"
            val safeVis = if (visibility == "PUBLIC") "PUBLIC" else "PRIVATE"
            db.collection("users").document(uid).collection("playlists").document(safeId).update(
                mapOf(
                    "name" to name.trim().take(100).ifBlank { "Playlist" },
                    "description" to description.trim().take(500),
                    "visibility" to safeVis,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> {
        var path = "users/unauthenticated/playlists/$playlistId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(playlistId)
            path = "users/$uid/playlists/$safeId"
            db.collection("users").document(uid).collection("playlists").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addVideoToPlaylist(playlistId: String, video: FeedVideo): Result<Unit> {
        var path = "users/unauthenticated/playlists/$playlistId/entries"
        return try {
            val uid = requireUserId()
            val safePlaylistId = sanitizeId(playlistId)
            val safeEntryId = sanitizeId(video.storageKey)
            val playlistRef = db.collection("users").document(uid).collection("playlists").document(safePlaylistId)
            val entryRef = playlistRef.collection("entries").document(safeEntryId)
            path = entryRef.path
            val alreadyExists = entryRef.get().await().exists()
            entryRef.set(
                mapOf(
                    "videoKey" to safeEntryId,
                    "source" to video.source.name,
                    "title" to video.title.take(160).ifBlank { "Video" },
                    "creatorName" to video.creatorName.take(100).ifBlank { "Creator" },
                    "thumbnailUrl" to video.thumbnailUrl.take(800),
                    "durationSeconds" to video.durationSeconds.coerceIn(0L, 86400L),
                    "streamUrl" to video.streamUrl.take(800),
                    "externalUrl" to video.externalUrl.take(800),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (!alreadyExists) {
                playlistRef.update(
                    mapOf(
                        "itemCount" to FieldValue.increment(1L),
                        "coverUrl" to video.thumbnailUrl.take(800),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeVideoFromPlaylist(playlistId: String, entryId: String): Result<Unit> {
        var path = "users/unauthenticated/playlists/$playlistId/entries/$entryId"
        return try {
            val uid = requireUserId()
            val safePlaylistId = sanitizeId(playlistId)
            val safeEntryId = sanitizeId(entryId)
            val playlistRef = db.collection("users").document(uid).collection("playlists").document(safePlaylistId)
            val entryRef = playlistRef.collection("entries").document(safeEntryId)
            path = entryRef.path
            entryRef.delete().await()
            val pSnap = playlistRef.get().await()
            val count = (pSnap.getLong("itemCount") ?: 1L).coerceAtLeast(1L) - 1L
            playlistRef.update(
                mapOf(
                    "itemCount" to count,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Watch History & Saved / Reactions ---
    fun observeWatchHistory(userId: String): Flow<List<WatchHistoryEntry>> = flow {
        val path = "users/$userId/watchHistory"
        emitAll(
            db.collection("users").document(userId).collection("watchHistory")
                .snapshots()
                .map { snap ->
                    snap.toObjects(WatchHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastWatchedAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    suspend fun recordWatchProgress(video: FeedVideo, positionMs: Long, durationMs: Long): Result<Unit> {
        var path = "users/unauthenticated/watchHistory"
        return try {
            val uid = requireUserId()
            val key = sanitizeId(video.storageKey)
            path = "users/$uid/watchHistory/$key"
            db.collection("users").document(uid).collection("watchHistory").document(key).set(
                mapOf(
                    "videoKey" to key,
                    "source" to video.source.name,
                    "title" to video.title.take(160).ifBlank { "Video" },
                    "creatorName" to video.creatorName.take(100).ifBlank { "Creator" },
                    "thumbnailUrl" to video.thumbnailUrl.take(800),
                    "streamUrl" to video.streamUrl.take(800),
                    "positionMs" to positionMs.coerceAtLeast(0L),
                    "durationMs" to durationMs.coerceAtLeast(0L),
                    "lastWatchedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearWatchHistoryEntry(videoKey: String): Result<Unit> {
        var path = "users/unauthenticated/watchHistory/$videoKey"
        return try {
            val uid = requireUserId()
            val safeKey = sanitizeId(videoKey)
            path = "users/$uid/watchHistory/$safeKey"
            db.collection("users").document(uid).collection("watchHistory").document(safeKey).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeSavedVideos(userId: String): Flow<List<SavedVideoEntry>> = flow {
        val path = "users/$userId/savedVideos"
        emitAll(
            db.collection("users").document(userId).collection("savedVideos")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedVideoEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    suspend fun upsertSavedVideo(
        video: FeedVideo,
        saved: Boolean,
        reaction: ReactionType
    ): Result<Unit> {
        var path = "users/unauthenticated/savedVideos"
        return try {
            val uid = requireUserId()
            val key = sanitizeId(video.storageKey)
            path = "users/$uid/savedVideos/$key"
            db.collection("users").document(uid).collection("savedVideos").document(key).set(
                mapOf(
                    "videoKey" to key,
                    "source" to video.source.name,
                    "title" to video.title.take(160).ifBlank { "Video" },
                    "creatorName" to video.creatorName.take(100).ifBlank { "Creator" },
                    "thumbnailUrl" to video.thumbnailUrl.take(800),
                    "streamUrl" to video.streamUrl.take(800),
                    "durationSeconds" to video.durationSeconds.coerceIn(0L, 86400L),
                    "saved" to saved,
                    "reaction" to reaction.name,
                    "downloadAllowed" to video.downloadAllowed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Search History ---
    fun observeSearchHistory(userId: String): Flow<List<SearchHistoryEntry>> = flow {
        val path = "users/$userId/searchHistory"
        emitAll(
            db.collection("users").document(userId).collection("searchHistory")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SearchHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.searchedAt?.toDate()?.time ?: 0L }
                        .take(15)
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    suspend fun saveSearchQuery(query: String, scope: SearchScope): Result<Unit> {
        var path = "users/unauthenticated/searchHistory"
        return try {
            val uid = requireUserId()
            val clean = query.trim().take(120)
            if (clean.isEmpty()) return Result.success(Unit)
            val id = sanitizeId(clean.lowercase())
            path = "users/$uid/searchHistory/$id"
            db.collection("users").document(uid).collection("searchHistory").document(id).set(
                mapOf(
                    "query" to clean,
                    "scope" to scope.name,
                    "searchedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSearchHistoryItem(searchId: String): Result<Unit> {
        var path = "users/unauthenticated/searchHistory/$searchId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(searchId)
            path = "users/$uid/searchHistory/$safeId"
            db.collection("users").document(uid).collection("searchHistory").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Notifications ---
    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    suspend fun addNotification(kind: String, title: String, body: String, targetId: String = ""): Result<Unit> {
        var path = "users/unauthenticated/notifications"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notifications").document()
            path = docRef.path
            val safeKind = kind.takeIf { it in listOf("UPLOAD", "SUBSCRIPTION", "REPLY", "ANNOUNCEMENT", "ACCOUNT") } ?: "ACCOUNT"
            docRef.set(
                mapOf(
                    "kind" to safeKind,
                    "title" to title.take(120).ifBlank { "Update" },
                    "body" to body.take(400).ifBlank { "Notification" },
                    "targetId" to targetId.take(128),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        var path = "users/unauthenticated/notifications/$notifId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(notifId)
            path = "users/$uid/notifications/$safeId"
            db.collection("users").document(uid).collection("notifications").document(safeId)
                .update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notifId: String): Result<Unit> {
        var path = "users/unauthenticated/notifications/$notifId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(notifId)
            path = "users/$uid/notifications/$safeId"
            db.collection("users").document(uid).collection("notifications").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Downloads ---
    fun observeDownloads(userId: String): Flow<List<DownloadRecord>> = flow {
        val path = "users/$userId/downloads"
        emitAll(
            db.collection("users").document(userId).collection("downloads")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DownloadRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    suspend fun upsertDownloadRecord(
        videoId: String,
        title: String,
        creatorName: String,
        thumbnailUrl: String,
        qualityLabel: String,
        localPath: String,
        bytesDownloaded: Long,
        totalBytes: Long,
        status: String
    ): Result<Unit> {
        var path = "users/unauthenticated/downloads"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(videoId)
            val docRef = db.collection("users").document(uid).collection("downloads").document(safeId)
            path = docRef.path
            val safeStatus = status.takeIf { it in listOf("QUEUED", "DOWNLOADING", "PAUSED", "COMPLETED", "FAILED") } ?: "QUEUED"
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "localPath" to localPath.take(600),
                        "bytesDownloaded" to bytesDownloaded.coerceAtLeast(0L),
                        "totalBytes" to totalBytes.coerceAtLeast(0L),
                        "status" to safeStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "videoId" to safeId,
                        "title" to title.take(160).ifBlank { "Video" },
                        "creatorName" to creatorName.take(100).ifBlank { "Creator" },
                        "thumbnailUrl" to thumbnailUrl.take(800),
                        "qualityLabel" to qualityLabel.take(20).ifBlank { "720p" },
                        "localPath" to localPath.take(600),
                        "bytesDownloaded" to bytesDownloaded.coerceAtLeast(0L),
                        "totalBytes" to totalBytes.coerceAtLeast(0L),
                        "status" to safeStatus,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDownloadRecord(videoId: String): Result<Unit> {
        var path = "users/unauthenticated/downloads/$videoId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(videoId)
            path = "users/$uid/downloads/$safeId"
            db.collection("users").document(uid).collection("downloads").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Reports & Blocked Users ---
    suspend fun submitReport(targetType: String, targetId: String, reason: String, details: String): Result<Unit> {
        var path = "users/unauthenticated/reports"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("reports").document()
            path = docRef.path
            val safeType = targetType.takeIf { it in listOf("VIDEO", "COMMENT", "CHANNEL") } ?: "VIDEO"
            docRef.set(
                mapOf(
                    "targetType" to safeType,
                    "targetId" to sanitizeId(targetId),
                    "reason" to reason.trim().take(120).ifBlank { "Inappropriate content" },
                    "details" to details.trim().take(600),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeBlockedUsers(userId: String): Flow<List<BlockedUserRecord>> = flow {
        val path = "users/$userId/blockedUsers"
        emitAll(
            db.collection("users").document(userId).collection("blockedUsers")
                .snapshots()
                .map { snap -> snap.toObjects(BlockedUserRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, path, OperationType.LIST)
        )
    }

    suspend fun blockUser(targetUid: String, displayName: String): Result<Unit> {
        var path = "users/unauthenticated/blockedUsers"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(targetUid)
            path = "users/$uid/blockedUsers/$safeId"
            db.collection("users").document(uid).collection("blockedUsers").document(safeId).set(
                mapOf(
                    "targetUid" to safeId,
                    "displayName" to displayName.take(80).ifBlank { "User" },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> {
        var path = "users/unauthenticated/blockedUsers"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(targetUid)
            path = "users/$uid/blockedUsers/$safeId"
            db.collection("users").document(uid).collection("blockedUsers").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Separated YouTube Account Connection State ---
    fun observeYouTubeConnection(userId: String): Flow<YouTubeConnectionState?> = flow {
        val path = "users/$userId/youtubeConnection/state"
        emitAll(
            db.collection("users").document(userId).collection("youtubeConnection").document("state")
                .snapshots()
                .map { it.toObject(YouTubeConnectionState::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, path, OperationType.GET)
        )
    }

    suspend fun disconnectYouTubeAccount(): Result<Unit> {
        var path = "users/unauthenticated/youtubeConnection/state"
        return try {
            val uid = requireUserId()
            path = "users/$uid/youtubeConnection/state"
            db.collection("users").document(uid).collection("youtubeConnection").document("state").set(
                mapOf(
                    "connected" to false,
                    "channelId" to "",
                    "channelTitle" to "",
                    "channelAvatarUrl" to "",
                    "subscriberCount" to 0L,
                    "scopeGranted" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
