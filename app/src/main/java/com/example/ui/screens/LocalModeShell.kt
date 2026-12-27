package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.KinetiqDownloadEngine
import com.example.data.local.PreferencesManager
import com.example.data.model.DurationFilter
import com.example.data.model.FeedVideo
import com.example.data.model.PlatformCatalog
import com.example.data.model.SearchScope
import com.example.data.model.SearchSort
import com.example.data.model.UploadDateFilter
import com.example.data.model.VideoSource
import com.example.data.remote.YouTubeRepository
import com.example.data.remote.YouTubeResult
import com.example.ui.components.KinetiqTopBar
import com.example.ui.components.MiniPlayerBar
import com.example.viewmodel.HomeYouTubeState
import com.example.viewmodel.SearchUiState
import kotlinx.coroutines.launch

private enum class LocalTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home, "local_nav_home"),
    SHORTS("Shorts", Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle, "local_nav_shorts"),
    EXPLORE("Explore", Icons.Rounded.Explore, Icons.Outlined.Explore, "local_nav_explore")
}

/**
 * Fallback shell used when an APK is built without app/google-services.json
 * (so Firebase Auth / Firestore are uninitialized). Keeps Kinetiq fully usable
 * for playing Kinetiq Originals, live YouTube browsing (if YOUTUBE_API_KEY is set),
 * offline downloads, and theme settings instead of showing a dead-end error screen.
 */
@Composable
fun LocalModeKinetiqShell(
    preferencesManager: PreferencesManager,
    onEnterPip: () -> Unit,
    onConfigUpdated: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val youtubeRepository = remember { YouTubeRepository() }
    val downloadEngine = remember(context) { KinetiqDownloadEngine(context.applicationContext) }
    val snackbarHostState = remember { SnackbarHostState() }

    val themeMode by preferencesManager.themeMode.collectAsStateWithLifecycle(initialValue = "DARK")
    val autoplayNext by preferencesManager.autoplayNext.collectAsStateWithLifecycle(initialValue = true)

    val platformVideos = remember { PlatformCatalog.openOriginals }
    val localPositions = remember { mutableStateMapOf<String, Long>() }

    var currentTab by remember { mutableStateOf(LocalTab.HOME) }
    var selectedCategory by remember { mutableStateOf("All") }
    var isRefreshing by remember { mutableStateOf(false) }
    var activeVideo by remember { mutableStateOf<FeedVideo?>(null) }
    var isPlayerExpanded by remember { mutableStateOf(false) }
    var showFirebaseBanner by remember { mutableStateOf(true) }
    var showFirebaseDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAppConfig by remember { mutableStateOf(false) }

    var homeYouTube by remember { mutableStateOf(HomeYouTubeState()) }
    var searchState by remember { mutableStateOf(SearchUiState()) }
    var relatedYouTube by remember { mutableStateOf<List<FeedVideo>>(emptyList()) }

    fun showMessage(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    fun loadYouTubeTrending(reset: Boolean = true) {
        if (!youtubeRepository.isConfigured) {
            homeYouTube = homeYouTube.copy(isLoading = false, apiKeyMissing = true)
            return
        }
        val token = if (reset) null else homeYouTube.nextPageToken
        if (!reset && token == null) return
        scope.launch {
            homeYouTube = homeYouTube.copy(isLoading = true, apiKeyMissing = false, errorMessage = null)
            when (val res = youtubeRepository.getTrendingVideos(pageToken = token)) {
                is YouTubeResult.ApiKeyMissing -> {
                    homeYouTube = homeYouTube.copy(isLoading = false, apiKeyMissing = true)
                }
                is YouTubeResult.Success -> {
                    val combined = if (reset) res.data else (homeYouTube.videos + res.data).distinctBy { it.id }
                    homeYouTube = homeYouTube.copy(
                        isLoading = false,
                        videos = combined,
                        nextPageToken = res.nextPageToken
                    )
                }
                is YouTubeResult.Error -> {
                    homeYouTube = homeYouTube.copy(isLoading = false, errorMessage = res.message)
                }
            }
            isRefreshing = false
        }
    }

    fun executeSearch(explicitQuery: String? = null) {
        val q = (explicitQuery ?: searchState.query).trim()
        if (q.isEmpty()) return
        val localMatches = platformVideos.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.description.contains(q, ignoreCase = true) ||
                it.creatorName.contains(q, ignoreCase = true) ||
                it.category.contains(q, ignoreCase = true) ||
                it.tags.any { t -> t.contains(q, ignoreCase = true) }
        }
        searchState = searchState.copy(
            query = q,
            isLoading = youtubeRepository.isConfigured,
            platformResults = localMatches,
            hasSearched = true,
            errorMessage = null,
            youtubeApiKeyMissing = !youtubeRepository.isConfigured
        )
        if (!youtubeRepository.isConfigured) return
        scope.launch {
            when (searchState.scope) {
                SearchScope.CHANNELS -> {
                    when (val res = youtubeRepository.searchChannels(q)) {
                        is YouTubeResult.Success -> searchState = searchState.copy(isLoading = false, youtubeChannels = res.data)
                        is YouTubeResult.Error -> searchState = searchState.copy(isLoading = false, errorMessage = res.message)
                        YouTubeResult.ApiKeyMissing -> searchState = searchState.copy(isLoading = false, youtubeApiKeyMissing = true)
                    }
                }
                SearchScope.PLAYLISTS -> {
                    when (val res = youtubeRepository.searchPlaylists(q)) {
                        is YouTubeResult.Success -> searchState = searchState.copy(isLoading = false, youtubePlaylists = res.data)
                        is YouTubeResult.Error -> searchState = searchState.copy(isLoading = false, errorMessage = res.message)
                        YouTubeResult.ApiKeyMissing -> searchState = searchState.copy(isLoading = false, youtubeApiKeyMissing = true)
                    }
                }
                else -> {
                    when (val res = youtubeRepository.searchVideos(
                        query = q,
                        sort = searchState.sort,
                        durationFilter = searchState.durationFilter,
                        uploadDateFilter = searchState.uploadDateFilter,
                        shortsOnly = searchState.scope == SearchScope.SHORTS
                    )) {
                        is YouTubeResult.Success -> searchState = searchState.copy(isLoading = false, youtubeVideos = res.data, youtubeNextPageToken = res.nextPageToken)
                        is YouTubeResult.Error -> searchState = searchState.copy(isLoading = false, errorMessage = res.message)
                        YouTubeResult.ApiKeyMissing -> searchState = searchState.copy(isLoading = false, youtubeApiKeyMissing = true)
                    }
                }
            }
        }
    }

    fun openVideo(video: FeedVideo, expanded: Boolean = true) {
        val localFile = downloadEngine.getLocalFileForVideo(video.id)
        val playable = if (video.source == VideoSource.PLATFORM && localFile.exists() && localFile.length() > 0L) {
            video.copy(streamUrl = localFile.toURI().toString(), isLocalOffline = true)
        } else video
        activeVideo = playable
        isPlayerExpanded = expanded
        relatedYouTube = emptyList()
        if (video.source == VideoSource.YOUTUBE && youtubeRepository.isConfigured) {
            scope.launch {
                val res = youtubeRepository.getRelatedVideos(video.title, video.id)
                if (res is YouTubeResult.Success) relatedYouTube = res.data
            }
        }
    }

    LaunchedEffect(Unit) {
        loadYouTubeTrending(reset = true)
    }

    val isExpandedScreen = LocalConfiguration.current.screenWidthDp >= 600
    val allShorts = remember(platformVideos, homeYouTube.videos) {
        (platformVideos.filter { it.shortForm } + homeYouTube.videos.filter { it.shortForm })
            .distinctBy { "${it.source}_${it.id}" }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!isExpandedScreen) {
                    Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                        if (activeVideo != null && !isPlayerExpanded) {
                            MiniPlayerBar(
                                video = activeVideo!!,
                                onExpand = { isPlayerExpanded = true },
                                onClose = { activeVideo = null; isPlayerExpanded = false }
                            )
                        }
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            LocalTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpandedScreen) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        LocalTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .let { if (currentTab != LocalTab.SHORTS) it.statusBarsPadding() else it }
                ) {
                    if (currentTab != LocalTab.SHORTS) {
                        KinetiqTopBar(
                            unreadNotifications = 0,
                            userAvatarUrl = "",
                            userInitial = "G",
                            onSearchClick = { currentTab = LocalTab.EXPLORE },
                            onNotificationsClick = { showAppConfig = true },
                            onProfileClick = { showThemeDialog = true },
                            onStudioClick = { showAppConfig = true }
                        )

                        if (showFirebaseBanner) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .clickable { showAppConfig = true }
                                    .testTag("local_mode_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Local Mode — Tap to add keys",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = "Enter YouTube API key or Firebase config on device",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                    IconButton(onClick = { showFirebaseBanner = false }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Dismiss notice",
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }

                    when (currentTab) {
                        LocalTab.HOME -> HomeScreen(
                            platformVideos = platformVideos,
                            youTubeState = homeYouTube,
                            watchHistory = emptyList(),
                            creators = emptyList(),
                            selectedCategory = selectedCategory,
                            isRefreshing = isRefreshing,
                            onSelectCategory = { selectedCategory = it },
                            onRefresh = {
                                isRefreshing = true
                                loadYouTubeTrending(reset = true)
                            },
                            onLoadMoreYouTube = { loadYouTubeTrending(reset = false) },
                            onVideoClick = { openVideo(it) },
                            onVideoMoreClick = { showFirebaseDialog = true },
                            onOpenShortsTab = { currentTab = LocalTab.SHORTS },
                            onOpenCreatorStudio = { showFirebaseDialog = true },
                            onOpenPremium = { showFirebaseDialog = true }
                        )

                        LocalTab.SHORTS -> ShortsScreen(
                            shorts = allShorts,
                            subscriptions = emptyList(),
                            savedVideos = emptyList(),
                            activeComments = emptyList(),
                            onReact = { _, _, _, _ -> showMessage("Connect Firebase to save reactions.") },
                            onToggleSubscribe = { _, _ -> showFirebaseDialog = true },
                            onOpenCommentsForVideo = { showFirebaseDialog = true },
                            onPostComment = { _, _ -> showFirebaseDialog = true },
                            onOpenStudioShortUpload = { showFirebaseDialog = true }
                        )

                        LocalTab.EXPLORE -> ExploreSearchScreen(
                            searchState = searchState,
                            searchHistory = emptyList(),
                            onQueryChange = { searchState = searchState.copy(query = it) },
                            onScopeChange = {
                                searchState = searchState.copy(scope = it)
                                if (searchState.hasSearched) executeSearch()
                            },
                            onFiltersChange = { s: SearchSort, d: DurationFilter, u: UploadDateFilter ->
                                searchState = searchState.copy(sort = s, durationFilter = d, uploadDateFilter = u)
                                if (searchState.hasSearched) executeSearch()
                            },
                            onExecuteSearch = { executeSearch(it) },
                            onDeleteHistory = {},
                            onVideoClick = { openVideo(it) },
                            onSubscribeYouTubeChannel = { _, _, _ -> showFirebaseDialog = true }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = activeVideo != null && isPlayerExpanded,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            val video = activeVideo
            if (video != null) {
                val related = remember(video.id, platformVideos, homeYouTube.videos, relatedYouTube) {
                    if (video.source == VideoSource.YOUTUBE && relatedYouTube.isNotEmpty()) relatedYouTube
                    else (platformVideos + homeYouTube.videos).filterNot { it.id == video.id }.take(12)
                }
                VideoPlayerScreen(
                    video = video,
                    relatedVideos = related,
                    comments = emptyList(),
                    subscriptions = emptyList(),
                    savedVideos = emptyList(),
                    initialPositionMs = localPositions[video.storageKey] ?: 0L,
                    autoplayNext = autoplayNext,
                    onMinimize = { isPlayerExpanded = false },
                    onSelectVideo = { openVideo(it) },
                    onReact = { _, _, _, _ -> showMessage("Connect Firebase to save reactions.") },
                    onToggleSave = { _, _, _ -> showFirebaseDialog = true },
                    onToggleSubscribe = { _, _ -> showFirebaseDialog = true },
                    onAddToPlaylist = { showFirebaseDialog = true },
                    onDownloadClick = { target, quality ->
                        if (!downloadEngine.isAllowedToDownload(target)) {
                            showMessage("Offline downloads are only allowed for authorized Kinetiq platform videos.")
                        } else {
                            showMessage("Downloading ${target.title} ($quality)…")
                            scope.launch {
                                val res = downloadEngine.startOrResumeDownload(target, quality) { }
                                res.onSuccess { showMessage("Saved offline: ${target.title}") }
                                    .onFailure { showMessage(it.message ?: "Download failed") }
                            }
                        }
                    },
                    onPostComment = { _, _, _ -> showFirebaseDialog = true },
                    onLikeComment = { _, _ -> showFirebaseDialog = true },
                    onSaveProgress = { v, pos, _ -> localPositions[v.storageKey] = pos },
                    onSubmitReport = { _, _, _, _ -> showFirebaseDialog = true },
                    onBlockUser = { _, _ -> showFirebaseDialog = true },
                    onEnterPip = onEnterPip
                )
            }
        }
    }

    if (showFirebaseDialog) {
        AlertDialog(
            onDismissRequest = { showFirebaseDialog = false },
            title = { Text("Enable Cloud Sync & Sign-In") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "You are browsing Kinetiq in Local Mode because this APK was built without app/google-services.json.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "To unlock Google Sign-In, Firestore sync, playlists, subscriptions, comments, and Creator Studio:",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "1. Base64-encode app/google-services.json from your AI Studio project.\n" +
                            "2. Add it as a GitHub Secret named GOOGLE_SERVICES_JSON_BASE64.\n" +
                            "3. Re-run the Build Android APK workflow on GitHub.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showFirebaseDialog = false
                    showAppConfig = true
                }) { Text("Add Keys") }
            },
            dismissButton = {
                TextButton(onClick = { showFirebaseDialog = false }) { Text("Later") }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SYSTEM", "LIGHT", "DARK").forEach { mode ->
                            val selected = themeMode == mode
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        scope.launch { preferencesManager.setThemeMode(mode) }
                                        showThemeDialog = false
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = if (mode == "LIGHT") Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = mode.lowercase().replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showThemeDialog = false
                                showAppConfig = true
                            }
                            .testTag("local_open_keys_button")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "API & Firebase Keys",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Configure YOUTUBE_API_KEY & google-services.json",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Close") }
            }
        )
    }

    if (showAppConfig) {
        AppConfigSheet(
            onSaved = { firebaseInitialized, msg ->
                showAppConfig = false
                showMessage(msg)
                loadYouTubeTrending(reset = true)
                if (firebaseInitialized) {
                    onConfigUpdated()
                }
            },
            onDismiss = { showAppConfig = false }
        )
    }
}
