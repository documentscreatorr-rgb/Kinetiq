package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.KinetiqRepository
import com.example.data.local.ActiveDownloadState
import com.example.data.local.KinetiqDownloadEngine
import com.example.data.local.PreferencesManager
import com.example.data.model.AppNotification
import com.example.data.model.BlockedUserRecord
import com.example.data.model.CreatorProfile
import com.example.data.model.DownloadRecord
import com.example.data.model.DurationFilter
import com.example.data.model.FeedVideo
import com.example.data.model.PlatformCatalog
import com.example.data.model.PlatformVideo
import com.example.data.model.PlaylistEntry
import com.example.data.model.PlaylistRecord
import com.example.data.model.ReactionType
import com.example.data.model.SavedVideoEntry
import com.example.data.model.SearchHistoryEntry
import com.example.data.model.SearchScope
import com.example.data.model.SearchSort
import com.example.data.model.SubscriptionRecord
import com.example.data.model.UiState
import com.example.data.model.UploadDateFilter
import com.example.data.model.UserProfile
import com.example.data.model.VideoComment
import com.example.data.model.VideoSource
import com.example.data.model.WatchHistoryEntry
import com.example.data.model.YouTubeConnectionState
import com.example.data.model.sanitizeId
import com.example.data.model.toFeedVideo
import com.example.data.remote.YouTubeCategory
import com.example.data.remote.YouTubeChannelInfo
import com.example.data.remote.YouTubePlaylistInfo
import com.example.data.remote.YouTubeRepository
import com.example.data.remote.YouTubeResult
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val scope: SearchScope = SearchScope.ALL,
    val sort: SearchSort = SearchSort.RELEVANCE,
    val durationFilter: DurationFilter = DurationFilter.ANY,
    val uploadDateFilter: UploadDateFilter = UploadDateFilter.ANY,
    val isLoading: Boolean = false,
    val platformResults: List<FeedVideo> = emptyList(),
    val youtubeVideos: List<FeedVideo> = emptyList(),
    val youtubeChannels: List<YouTubeChannelInfo> = emptyList(),
    val youtubePlaylists: List<YouTubePlaylistInfo> = emptyList(),
    val youtubeNextPageToken: String? = null,
    val youtubeApiKeyMissing: Boolean = false,
    val errorMessage: String? = null,
    val hasSearched: Boolean = false
)

data class HomeYouTubeState(
    val isLoading: Boolean = false,
    val videos: List<FeedVideo> = emptyList(),
    val categories: List<YouTubeCategory> = emptyList(),
    val nextPageToken: String? = null,
    val apiKeyMissing: Boolean = false,
    val errorMessage: String? = null
)

class KinetiqViewModel(
    private val repository: KinetiqRepository,
    private val youtubeRepository: YouTubeRepository,
    private val downloadEngine: KinetiqDownloadEngine,
    private val preferencesManager: PreferencesManager,
    val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "KinetiqVM"
        const val STOP_TIMEOUT = 5000L
    }

    private fun <T> Flow<T>.toSafeUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    // --- Snackbar / Toast Feedback ---
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()
    fun clearToast() { _toastMessage.value = null }
    fun showToast(msg: String) { _toastMessage.value = msg }

    // --- User Profile & Preferences ---
    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toSafeUiState("userProfile")

    val themeMode: StateFlow<String> = preferencesManager.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), "DARK")

    val autoplayNext: StateFlow<Boolean> = preferencesManager.autoplayNext
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), true)

    val defaultQuality: StateFlow<String> = preferencesManager.defaultQuality
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), "AUTO")

    // --- Platform Catalog & Studio ---
    val publicPlatformVideos: StateFlow<UiState<List<PlatformVideo>>> =
        repository.observePublicVideos(currentUserId).toSafeUiState("publicVideos")

    val myStudioVideos: StateFlow<UiState<List<PlatformVideo>>> =
        repository.observeMyStudioVideos(currentUserId).toSafeUiState("studioVideos")

    val creators: StateFlow<UiState<List<CreatorProfile>>> =
        repository.observeCreators(currentUserId).toSafeUiState("creators")

    val combinedPlatformFeed: StateFlow<List<FeedVideo>> = publicPlatformVideos.map { state ->
        val remote = (state as? UiState.Success)?.data?.map { it.toFeedVideo() }.orEmpty()
        (remote + PlatformCatalog.openOriginals).distinctBy { it.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), PlatformCatalog.openOriginals)

    // --- Personal Library Flows ---
    val subscriptions: StateFlow<UiState<List<SubscriptionRecord>>> =
        repository.observeSubscriptions(currentUserId).toSafeUiState("subscriptions")

    val playlists: StateFlow<UiState<List<PlaylistRecord>>> =
        repository.observePlaylists(currentUserId).toSafeUiState("playlists")

    val watchHistory: StateFlow<UiState<List<WatchHistoryEntry>>> =
        repository.observeWatchHistory(currentUserId).toSafeUiState("watchHistory")

    val savedVideos: StateFlow<UiState<List<SavedVideoEntry>>> =
        repository.observeSavedVideos(currentUserId).toSafeUiState("savedVideos")

    val searchHistory: StateFlow<UiState<List<SearchHistoryEntry>>> =
        repository.observeSearchHistory(currentUserId).toSafeUiState("searchHistory")

    val notifications: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).toSafeUiState("notifications")

    val firestoreDownloads: StateFlow<UiState<List<DownloadRecord>>> =
        repository.observeDownloads(currentUserId).toSafeUiState("downloads")

    val activeDownloads: StateFlow<Map<String, ActiveDownloadState>> = downloadEngine.downloads

    val blockedUsers: StateFlow<UiState<List<BlockedUserRecord>>> =
        repository.observeBlockedUsers(currentUserId).toSafeUiState("blockedUsers")

    val youtubeConnection: StateFlow<UiState<YouTubeConnectionState?>> =
        repository.observeYouTubeConnection(currentUserId).toSafeUiState("youtubeConnection")

    // --- Home Category & YouTube State ---
    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _homeYouTube = MutableStateFlow(
        HomeYouTubeState(apiKeyMissing = !youtubeRepository.isConfigured)
    )
    val homeYouTube: StateFlow<HomeYouTubeState> = _homeYouTube.asStateFlow()

    val isYouTubeApiConfigured: Boolean
        get() = youtubeRepository.isConfigured

    // --- Active Player & Mini Player ---
    private val _activeVideo = MutableStateFlow<FeedVideo?>(null)
    val activeVideo: StateFlow<FeedVideo?> = _activeVideo.asStateFlow()

    private val _isPlayerExpanded = MutableStateFlow(false)
    val isPlayerExpanded: StateFlow<Boolean> = _isPlayerExpanded.asStateFlow()

    private val _relatedYouTubeVideos = MutableStateFlow<List<FeedVideo>>(emptyList())
    val relatedYouTubeVideos: StateFlow<List<FeedVideo>> = _relatedYouTubeVideos.asStateFlow()

    private val _activeComments = MutableStateFlow<List<VideoComment>>(emptyList())
    val activeComments: StateFlow<List<VideoComment>> = _activeComments.asStateFlow()

    // --- Selected Playlist Details ---
    private val _selectedPlaylistEntries = MutableStateFlow<List<PlaylistEntry>>(emptyList())
    val selectedPlaylistEntries: StateFlow<List<PlaylistEntry>> = _selectedPlaylistEntries.asStateFlow()

    // --- Search State ---
    private val _searchState = MutableStateFlow(
        SearchUiState(youtubeApiKeyMissing = !youtubeRepository.isConfigured)
    )
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    // --- Channel Viewer State ---
    private val _channelVideos = MutableStateFlow<List<FeedVideo>>(emptyList())
    val channelVideos: StateFlow<List<FeedVideo>> = _channelVideos.asStateFlow()

    // --- Pull-to-refresh State ---
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
            loadYouTubeTrending(reset = true)
            loadYouTubeCategories()
        }
    }

    // --- Navigation / Player Controls ---
    fun openVideo(video: FeedVideo, startExpanded: Boolean = true) {
        val localFile = downloadEngine.getLocalFileForVideo(video.id)
        val playable = if (video.source == VideoSource.PLATFORM && localFile.exists() && localFile.length() > 1024L) {
            video.copy(isLocalOffline = true, localFilePath = localFile.absolutePath)
        } else video
        _activeVideo.value = playable
        _isPlayerExpanded.value = startExpanded
        _activeComments.value = emptyList()
        _relatedYouTubeVideos.value = emptyList()

        viewModelScope.launch {
            if (playable.source == VideoSource.PLATFORM && !playable.id.startsWith("kinetiq_orig_")) {
                repository.incrementVideoView(playable.id)
            }
            repository.recordWatchProgress(playable, 0L, playable.durationSeconds * 1000L)
        }
        viewModelScope.launch {
            repository.observeComments(currentUserId, playable.storageKey)
                .catch { /* keep empty on offline/unseeded video */ }
                .collect { _activeComments.value = it }
        }
        if (playable.source == VideoSource.YOUTUBE && youtubeRepository.isConfigured) {
            viewModelScope.launch {
                val res = youtubeRepository.getRelatedVideos(playable.title, playable.id)
                if (res is YouTubeResult.Success) {
                    _relatedYouTubeVideos.value = res.data
                }
            }
        }
    }

    fun minimizePlayer() { _isPlayerExpanded.value = false }
    fun expandPlayer() { if (_activeVideo.value != null) _isPlayerExpanded.value = true }
    fun closePlayer() {
        _isPlayerExpanded.value = false
        _activeVideo.value = null
    }

    fun saveWatchProgress(video: FeedVideo, positionMs: Long, durationMs: Long) {
        if (durationMs <= 0L) return
        viewModelScope.launch {
            repository.recordWatchProgress(video, positionMs, durationMs)
        }
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun refreshHome() {
        viewModelScope.launch {
            _isRefreshing.value = true
            loadYouTubeTrending(reset = true)
            _isRefreshing.value = false
        }
    }

    fun loadYouTubeTrending(reset: Boolean = false) {
        if (!youtubeRepository.isConfigured) {
            _homeYouTube.update { it.copy(apiKeyMissing = true, isLoading = false) }
            return
        }
        val token = if (reset) null else _homeYouTube.value.nextPageToken
        if (!reset && token == null) return
        viewModelScope.launch {
            _homeYouTube.update { it.copy(isLoading = true, errorMessage = null, apiKeyMissing = false) }
            when (val res = youtubeRepository.getTrendingVideos(pageToken = token)) {
                is YouTubeResult.ApiKeyMissing -> _homeYouTube.update {
                    it.copy(isLoading = false, apiKeyMissing = true)
                }
                is YouTubeResult.Success -> _homeYouTube.update { prev ->
                    val merged = if (reset) res.data else (prev.videos + res.data).distinctBy { it.id }
                    prev.copy(
                        isLoading = false,
                        videos = merged,
                        nextPageToken = res.nextPageToken,
                        errorMessage = null
                    )
                }
                is YouTubeResult.Error -> _homeYouTube.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    private fun loadYouTubeCategories() {
        if (!youtubeRepository.isConfigured) return
        viewModelScope.launch {
            val res = youtubeRepository.getVideoCategories()
            if (res is YouTubeResult.Success) {
                _homeYouTube.update { it.copy(categories = res.data) }
            }
        }
    }

    // --- Search ---
    fun updateSearchQuery(query: String) {
        _searchState.update { it.copy(query = query) }
    }

    fun updateSearchScope(scope: SearchScope) {
        _searchState.update { it.copy(scope = scope) }
        if (_searchState.value.query.isNotBlank()) runSearch()
    }

    fun updateSearchFilters(
        sort: SearchSort = _searchState.value.sort,
        duration: DurationFilter = _searchState.value.durationFilter,
        uploadDate: UploadDateFilter = _searchState.value.uploadDateFilter
    ) {
        _searchState.update {
            it.copy(sort = sort, durationFilter = duration, uploadDateFilter = uploadDate)
        }
        if (_searchState.value.query.isNotBlank()) runSearch()
    }

    fun runSearch(customQuery: String? = null) {
        val state = _searchState.value
        val q = (customQuery ?: state.query).trim()
        if (q.isEmpty()) return
        _searchState.update { it.copy(query = q, isLoading = true, errorMessage = null, hasSearched = true) }

        viewModelScope.launch {
            repository.saveSearchQuery(q, state.scope)
        }

        // Local + Firestore platform match
        val platformMatches = combinedPlatformFeed.value.filter { video ->
            val matchesQuery = video.title.contains(q, ignoreCase = true) ||
                video.description.contains(q, ignoreCase = true) ||
                video.creatorName.contains(q, ignoreCase = true) ||
                video.category.contains(q, ignoreCase = true) ||
                video.tags.any { it.contains(q, ignoreCase = true) }
            val matchesScope = when (state.scope) {
                SearchScope.SHORTS -> video.shortForm
                SearchScope.YOUTUBE -> false
                else -> true
            }
            val matchesDuration = when (state.durationFilter) {
                DurationFilter.ANY -> true
                DurationFilter.SHORT -> video.durationSeconds in 1..240
                DurationFilter.MEDIUM -> video.durationSeconds in 241..1200
                DurationFilter.LONG -> video.durationSeconds > 1200
            }
            matchesQuery && matchesScope && matchesDuration
        }.let { list ->
            when (state.sort) {
                SearchSort.VIEW_COUNT -> list.sortedByDescending { it.viewsCount }
                SearchSort.RATING -> list.sortedByDescending { it.likesCount }
                else -> list
            }
        }
        _searchState.update { it.copy(platformResults = platformMatches) }

        if (state.scope == SearchScope.PLATFORM) {
            _searchState.update { it.copy(isLoading = false) }
            return
        }

        if (!youtubeRepository.isConfigured) {
            _searchState.update { it.copy(isLoading = false, youtubeApiKeyMissing = true) }
            return
        }

        viewModelScope.launch {
            when (state.scope) {
                SearchScope.CHANNELS -> {
                    when (val res = youtubeRepository.searchChannels(q)) {
                        is YouTubeResult.Success -> _searchState.update {
                            it.copy(isLoading = false, youtubeChannels = res.data, youtubeApiKeyMissing = false)
                        }
                        is YouTubeResult.Error -> _searchState.update {
                            it.copy(isLoading = false, errorMessage = res.message)
                        }
                        YouTubeResult.ApiKeyMissing -> _searchState.update {
                            it.copy(isLoading = false, youtubeApiKeyMissing = true)
                        }
                    }
                }
                SearchScope.PLAYLISTS -> {
                    when (val res = youtubeRepository.searchPlaylists(q)) {
                        is YouTubeResult.Success -> _searchState.update {
                            it.copy(isLoading = false, youtubePlaylists = res.data, youtubeApiKeyMissing = false)
                        }
                        is YouTubeResult.Error -> _searchState.update {
                            it.copy(isLoading = false, errorMessage = res.message)
                        }
                        YouTubeResult.ApiKeyMissing -> _searchState.update {
                            it.copy(isLoading = false, youtubeApiKeyMissing = true)
                        }
                    }
                }
                else -> {
                    val shortsOnly = state.scope == SearchScope.SHORTS
                    when (val res = youtubeRepository.searchVideos(
                        query = q,
                        sort = state.sort,
                        durationFilter = state.durationFilter,
                        uploadDateFilter = state.uploadDateFilter,
                        shortsOnly = shortsOnly
                    )) {
                        is YouTubeResult.Success -> _searchState.update {
                            it.copy(
                                isLoading = false,
                                youtubeVideos = res.data,
                                youtubeNextPageToken = res.nextPageToken,
                                youtubeApiKeyMissing = false
                            )
                        }
                        is YouTubeResult.Error -> _searchState.update {
                            it.copy(isLoading = false, errorMessage = res.message)
                        }
                        YouTubeResult.ApiKeyMissing -> _searchState.update {
                            it.copy(isLoading = false, youtubeApiKeyMissing = true)
                        }
                    }
                }
            }
        }
    }

    fun deleteSearchHistory(id: String) {
        viewModelScope.launch { repository.deleteSearchHistoryItem(id) }
    }

    // --- Social, Reactions, Comments, Safety ---
    fun toggleSaveVideo(video: FeedVideo, currentSaved: Boolean, currentReaction: ReactionType) {
        viewModelScope.launch {
            val next = !currentSaved
            repository.upsertSavedVideo(video, next, currentReaction)
                .onSuccess { showToast(if (next) "Saved to Library" else "Removed from Saved") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to save") }
        }
    }

    fun setVideoReaction(video: FeedVideo, target: ReactionType, currentSaved: Boolean, currentReaction: ReactionType) {
        val next = if (currentReaction == target) ReactionType.NONE else target
        viewModelScope.launch {
            repository.upsertSavedVideo(video, currentSaved, next)
                .onFailure { showToast(it.localizedMessage ?: "Could not update reaction") }
        }
    }

    fun postComment(video: FeedVideo, body: String, parentCommentId: String = "") {
        viewModelScope.launch {
            repository.postComment(video.storageKey, body, parentCommentId)
                .onSuccess { showToast("Comment posted") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to post comment") }
        }
    }

    fun likeComment(video: FeedVideo, commentId: String) {
        viewModelScope.launch {
            repository.likeComment(video.storageKey, commentId)
        }
    }

    fun toggleSubscription(
        channelId: String,
        source: VideoSource,
        name: String,
        handle: String = "",
        avatarUrl: String = "",
        currentlySubscribed: Boolean
    ) {
        viewModelScope.launch {
            repository.toggleSubscription(channelId, source, name, handle, avatarUrl, currentlySubscribed)
                .onSuccess { showToast(if (currentlySubscribed) "Unsubscribed from $name" else "Subscribed to $name") }
                .onFailure { showToast(it.localizedMessage ?: "Subscription update failed") }
        }
    }

    fun toggleChannelBell(channelId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleChannelNotification(channelId, enabled)
                .onSuccess { showToast(if (enabled) "Notifications on" else "Notifications muted") }
        }
    }

    fun loadChannelVideos(channelId: String, source: VideoSource) {
        if (source == VideoSource.PLATFORM) {
            _channelVideos.value = combinedPlatformFeed.value.filter { it.creatorId == channelId || it.ownerUid == channelId }
        } else if (youtubeRepository.isConfigured) {
            viewModelScope.launch {
                val res = youtubeRepository.getChannelVideos(channelId)
                _channelVideos.value = if (res is YouTubeResult.Success) res.data else emptyList()
            }
        } else {
            _channelVideos.value = emptyList()
        }
    }

    fun submitReport(targetType: String, targetId: String, reason: String, details: String) {
        viewModelScope.launch {
            repository.submitReport(targetType, targetId, reason, details)
                .onSuccess { showToast("Report submitted for review") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to submit report") }
        }
    }

    fun blockUser(targetUid: String, displayName: String) {
        viewModelScope.launch {
            repository.blockUser(targetUid, displayName)
                .onSuccess { showToast("Blocked $displayName") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to block user") }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch { repository.unblockUser(targetUid) }
    }

    // --- Playlists ---
    fun observePlaylist(playlistId: String) {
        viewModelScope.launch {
            repository.observePlaylistEntries(currentUserId, playlistId)
                .catch { _selectedPlaylistEntries.value = emptyList() }
                .collect { _selectedPlaylistEntries.value = it }
        }
    }

    fun createPlaylist(name: String, description: String, visibility: String) {
        viewModelScope.launch {
            repository.createPlaylist(name, description, visibility)
                .onSuccess { showToast("Playlist \"$name\" created") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to create playlist") }
        }
    }

    fun updatePlaylist(id: String, name: String, description: String, visibility: String) {
        viewModelScope.launch {
            repository.updatePlaylist(id, name, description, visibility)
                .onSuccess { showToast("Playlist updated") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update playlist") }
        }
    }

    fun deletePlaylist(id: String) {
        viewModelScope.launch {
            repository.deletePlaylist(id)
                .onSuccess { showToast("Playlist deleted") }
        }
    }

    fun addVideoToPlaylist(playlistId: String, video: FeedVideo) {
        viewModelScope.launch {
            repository.addVideoToPlaylist(playlistId, video)
                .onSuccess { showToast("Added to playlist") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to add video") }
        }
    }

    fun removeFromPlaylist(playlistId: String, entryId: String) {
        viewModelScope.launch {
            repository.removeVideoFromPlaylist(playlistId, entryId)
                .onSuccess { showToast("Removed from playlist") }
        }
    }

    fun clearWatchHistoryItem(videoKey: String) {
        viewModelScope.launch { repository.clearWatchHistoryEntry(videoKey) }
    }

    // --- Offline Downloads (Platform Authorized Only) ---
    fun getLocalStorageUsedBytes(): Long = downloadEngine.getLocalStorageUsedBytes()

    fun startOrResumeDownload(video: FeedVideo, qualityLabel: String = "720p") {
        if (!downloadEngine.isAllowedToDownload(video)) {
            showToast("Only authorized Kinetiq platform videos can be downloaded.")
            return
        }
        viewModelScope.launch {
            downloadEngine.startOrResumeDownload(video, qualityLabel) { state ->
                repository.upsertDownloadRecord(
                    videoId = state.videoId,
                    title = state.title,
                    creatorName = state.creatorName,
                    thumbnailUrl = state.thumbnailUrl,
                    qualityLabel = state.qualityLabel,
                    localPath = state.localPath,
                    bytesDownloaded = state.bytesDownloaded,
                    totalBytes = state.totalBytes,
                    status = state.status.name
                )
            }.onSuccess {
                showToast("Downloaded \"${video.title}\" for offline playback")
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "Download failed")
            }
        }
    }

    fun pauseDownload(videoId: String) {
        downloadEngine.pauseDownload(videoId)
        val state = downloadEngine.downloads.value[videoId] ?: return
        viewModelScope.launch {
            repository.upsertDownloadRecord(
                videoId = state.videoId,
                title = state.title,
                creatorName = state.creatorName,
                thumbnailUrl = state.thumbnailUrl,
                qualityLabel = state.qualityLabel,
                localPath = state.localPath,
                bytesDownloaded = state.bytesDownloaded,
                totalBytes = state.totalBytes,
                status = "PAUSED"
            )
        }
    }

    fun deleteDownload(videoId: String) {
        downloadEngine.deleteDownload(videoId)
        viewModelScope.launch {
            repository.deleteDownloadRecord(videoId)
            showToast("Download deleted")
        }
    }

    // --- Creator Studio ---
    fun publishVideo(
        title: String,
        description: String,
        category: String,
        tagsRaw: String,
        streamUrl: String,
        thumbnailUrl: String,
        durationSeconds: Long,
        shortForm: Boolean,
        downloadAllowed: Boolean,
        visibility: String
    ) {
        val tags = tagsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        viewModelScope.launch {
            repository.publishPlatformVideo(
                title, description, category, tags, streamUrl, thumbnailUrl,
                durationSeconds, shortForm, downloadAllowed, visibility
            ).onSuccess {
                showToast("Published \"$title\"!")
            }.onFailure {
                showToast(it.localizedMessage ?: "Failed to publish video")
            }
        }
    }

    fun updateStudioVideo(
        videoId: String,
        title: String,
        description: String,
        category: String,
        visibility: String,
        downloadAllowed: Boolean
    ) {
        viewModelScope.launch {
            repository.updatePlatformVideo(videoId, title, description, category, visibility, downloadAllowed)
                .onSuccess { showToast("Video updated") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to update video") }
        }
    }

    fun deleteStudioVideo(videoId: String) {
        viewModelScope.launch {
            repository.deletePlatformVideo(videoId)
                .onSuccess { showToast("Video deleted") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to delete video") }
        }
    }

    // --- Notifications ---
    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun deleteNotification(id: String) {
        viewModelScope.launch { repository.deleteNotification(id) }
    }

    // --- Settings & Theme ---
    fun updateSettings(
        displayName: String,
        handle: String,
        bio: String,
        themeMode: String,
        autoplayNext: Boolean,
        defaultQuality: String
    ) {
        viewModelScope.launch {
            preferencesManager.setThemeMode(themeMode)
            preferencesManager.setAutoplayNext(autoplayNext)
            preferencesManager.setDefaultQuality(defaultQuality)
            repository.updateUserProfile(displayName, handle, bio, themeMode, autoplayNext, defaultQuality)
                .onSuccess { showToast("Settings saved") }
                .onFailure { showToast(it.localizedMessage ?: "Failed to save profile") }
        }
    }

    fun setThemeModeQuick(mode: String) {
        viewModelScope.launch {
            preferencesManager.setThemeMode(mode)
        }
    }

    fun disconnectYouTube() {
        viewModelScope.launch {
            repository.disconnectYouTubeAccount()
                .onSuccess { showToast("YouTube account disconnected") }
        }
    }

    fun deleteUserProfileData(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAccountData()
                .onSuccess { onComplete() }
                .onFailure { showToast(it.localizedMessage ?: "Failed to remove account data") }
        }
    }
}
