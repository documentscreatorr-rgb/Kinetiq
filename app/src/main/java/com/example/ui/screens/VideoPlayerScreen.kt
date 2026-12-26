package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.auth.findActivity
import com.example.data.model.CommentSort
import com.example.data.model.FeedVideo
import com.example.data.model.ReactionType
import com.example.data.model.SavedVideoEntry
import com.example.data.model.SubscriptionRecord
import com.example.data.model.VideoComment
import com.example.data.model.VideoSource
import com.example.data.model.formatCompactCount
import com.example.data.model.formatDuration
import com.example.data.model.formatRelativeDate
import com.example.media.YouTubeIFramePlayer
import com.example.ui.components.CompactVideoRow
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.SourceBadge
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.TealTertiary
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    video: FeedVideo,
    relatedVideos: List<FeedVideo>,
    comments: List<VideoComment>,
    subscriptions: List<SubscriptionRecord>,
    savedVideos: List<SavedVideoEntry>,
    initialPositionMs: Long,
    autoplayNext: Boolean,
    onMinimize: () -> Unit,
    onSelectVideo: (FeedVideo) -> Unit,
    onReact: (FeedVideo, ReactionType, Boolean, ReactionType) -> Unit,
    onToggleSave: (FeedVideo, Boolean, ReactionType) -> Unit,
    onToggleSubscribe: (FeedVideo, Boolean) -> Unit,
    onAddToPlaylist: (FeedVideo) -> Unit,
    onDownloadClick: (FeedVideo, String) -> Unit,
    onPostComment: (FeedVideo, String, String) -> Unit,
    onLikeComment: (FeedVideo, String) -> Unit,
    onSaveProgress: (FeedVideo, Long, Long) -> Unit,
    onSubmitReport: (String, String, String, String) -> Unit,
    onBlockUser: (String, String) -> Unit,
    onEnterPip: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }

    var isFullscreen by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var selectedQuality by remember { mutableStateOf("Auto") }
    var captionsEnabled by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var showDownloadDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showDescription by remember { mutableStateOf(false) }
    var commentDraft by remember { mutableStateOf("") }
    var replyToId by remember { mutableStateOf("") }
    var replyToName by remember { mutableStateOf("") }
    var commentSort by remember { mutableStateOf(CommentSort.TOP) }
    var gestureHudLabel by remember { mutableStateOf<String?>(null) }

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            onMinimize()
        }
    }

    val savedEntry = savedVideos.firstOrNull { it.videoKey == video.storageKey }
    val currentReaction = enumValues<ReactionType>().firstOrNull { it.name == savedEntry?.reaction } ?: ReactionType.NONE
    val isSaved = savedEntry?.saved == true
    val isSubscribed = subscriptions.any { it.channelId == video.creatorId || it.name == video.creatorName }

    // Media3 ExoPlayer for Kinetiq Platform Videos (local offline or network stream)
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build()
    }
    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(video.durationSeconds * 1000L) }

    LaunchedEffect(video.id, video.streamUrl, video.localFilePath) {
        if (video.source == VideoSource.PLATFORM) {
            val uri = if (video.isLocalOffline && video.localFilePath.isNotBlank()) {
                Uri.fromFile(java.io.File(video.localFilePath))
            } else {
                Uri.parse(video.streamUrl)
            }
            exoPlayer.setMediaItem(MediaItem.fromUri(uri))
            exoPlayer.prepare()
            if (initialPositionMs > 2000L) exoPlayer.seekTo(initialPositionMs)
            exoPlayer.playWhenReady = true
        } else {
            exoPlayer.pause()
        }
    }

    LaunchedEffect(playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(captionsEnabled) {
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !captionsEnabled)
        exoPlayer.trackSelectionParameters = builder.build()
    }

    LaunchedEffect(selectedQuality) {
        val maxH = when (selectedQuality) {
            "360p" -> 360
            "480p" -> 480
            "720p" -> 720
            "1080p" -> 1080
            else -> Int.MAX_VALUE
        }
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .setMaxVideoSize(Int.MAX_VALUE, maxH)
            .build()
    }

    DisposableEffect(exoPlayer, video.id, autoplayNext, relatedVideos) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(video.durationSeconds * 1000L)
                } else if (playbackState == Player.STATE_ENDED && autoplayNext && relatedVideos.isNotEmpty()) {
                    onSelectVideo(relatedVideos.first())
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            if (video.source == VideoSource.PLATFORM) {
                onSaveProgress(video, exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            }
            exoPlayer.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(exoPlayer, video.id) {
        var tick = 0
        while (true) {
            if (video.source == VideoSource.PLATFORM) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                val d = exoPlayer.duration
                if (d > 0L) durationMs = d
                tick++
                if (tick % 10 == 0 && positionMs > 1000L && durationMs > 0L) {
                    onSaveProgress(video, positionMs, durationMs)
                }
            }
            delay(500L)
        }
    }

    LaunchedEffect(gestureHudLabel) {
        if (gestureHudLabel != null) {
            delay(900L)
            gestureHudLabel = null
        }
    }

    val sortedComments = remember(comments, commentSort) {
        when (commentSort) {
            CommentSort.TOP -> comments.sortedByDescending { it.likesCount }
            CommentSort.NEWEST -> comments.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .let { if (!isFullscreen) it.statusBarsPadding() else it }
    ) {
        // --- Video Surface ---
        Box(
            modifier = (if (isFullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                .background(Color.Black)
                .clickable {
                    if (video.source == VideoSource.PLATFORM) showControls = !showControls
                }
                .pointerInput(video.source) {
                    if (video.source == VideoSource.PLATFORM) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            val isLeft = change.position.x < size.width / 2f
                            if (isLeft && activity != null) {
                                val lp = activity.window.attributes
                                val cur = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                                val next = (cur - dragAmount / 500f).coerceIn(0.05f, 1f)
                                lp.screenBrightness = next
                                activity.window.attributes = lp
                                gestureHudLabel = "Brightness ${(next * 100).toInt()}%"
                            } else if (audioManager != null) {
                                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                val delta = if (dragAmount < -18f) 1 else if (dragAmount > 18f) -1 else 0
                                if (delta != 0) {
                                    val next = (curVol + delta).coerceIn(0, maxVol)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                    gestureHudLabel = "Volume ${(next * 100 / maxVol)}%"
                                }
                            }
                        }
                    }
                }
        ) {
            if (video.source == VideoSource.PLATFORM) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            player = exoPlayer
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) view.player = exoPlayer
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (gestureHudLabel != null) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Text(
                            text = gestureHudLabel.orEmpty(),
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showControls,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.42f))
                    ) {
                        // Top bar controls
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (isFullscreen) {
                                        isFullscreen = false
                                        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                    } else {
                                        onMinimize()
                                    }
                                },
                                modifier = Modifier.testTag("player_minimize_button")
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize player", tint = Color.White)
                            }
                            if (video.isLocalOffline) {
                                Surface(color = TealTertiary, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        "OFFLINE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Black,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Box {
                                IconButton(onClick = { showSpeedMenu = true }) {
                                    Icon(Icons.Rounded.Speed, contentDescription = "Playback speed", tint = Color.White)
                                }
                                DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
                                        DropdownMenuItem(
                                            text = { Text("${speed}x" + if (speed == playbackSpeed) " ✓" else "") },
                                            onClick = {
                                                playbackSpeed = speed
                                                showSpeedMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                            Box {
                                IconButton(onClick = { showQualityMenu = true }) {
                                    Icon(Icons.Rounded.Tune, contentDescription = "Quality", tint = Color.White)
                                }
                                DropdownMenu(expanded = showQualityMenu, onDismissRequest = { showQualityMenu = false }) {
                                    listOf("Auto", "360p", "480p", "720p", "1080p").forEach { q ->
                                        DropdownMenuItem(
                                            text = { Text(q + if (q == selectedQuality) " ✓" else "") },
                                            onClick = {
                                                selectedQuality = q
                                                showQualityMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { captionsEnabled = !captionsEnabled }) {
                                Icon(
                                    Icons.Rounded.ClosedCaption,
                                    contentDescription = "Subtitles",
                                    tint = if (captionsEnabled) CoralPrimary else Color.White
                                )
                            }
                            IconButton(onClick = onEnterPip) {
                                Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = Color.White)
                            }
                        }

                        // Center transport buttons
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) }) {
                                Icon(Icons.Rounded.Replay10, contentDescription = "Back 10 seconds", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                            IconButton(
                                onClick = {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                },
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(CoralPrimary.copy(alpha = 0.9f), CircleShape)
                                    .testTag("player_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            IconButton(onClick = { exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs)) }) {
                                Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10 seconds", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }

                        // Bottom scrubber & fullscreen
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Slider(
                                value = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                                onValueChange = { frac ->
                                    val target = (frac * durationMs).toLong()
                                    positionMs = target
                                    exoPlayer.seekTo(target)
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = CoralPrimary,
                                    activeTrackColor = CoralPrimary,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${formatDuration(positionMs / 1000L)} / ${formatDuration(durationMs / 1000L)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${playbackSpeed}x • $selectedQuality",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.75f)
                                )
                                Spacer(Modifier.weight(1f))
                                IconButton(
                                    onClick = {
                                        isFullscreen = !isFullscreen
                                        activity?.requestedOrientation = if (isFullscreen) {
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                        } else {
                                            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                        contentDescription = "Fullscreen",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Official YouTube IFrame Player API experience
                YouTubeIFramePlayer(
                    videoId = video.id,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = onMinimize,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize", tint = Color.White)
                }
            }
        }

        if (isFullscreen) return

        // --- Scrollable Metadata, Actions, Comments & Related ---
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 48.dp)
        ) {
            item(key = "meta") {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SourceBadge(source = video.source)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${formatCompactCount(video.viewsCount)} views • ${video.publishedLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.clickable { showDescription = !showDescription }
                    )
                    if (showDescription && video.description.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = video.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else if (video.description.isNotBlank()) {
                        Text(
                            text = "Tap title to show description",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clickable { showDescription = true }
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    // Creator row + subscribe
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(video.creatorName.take(1).uppercase(), fontWeight = FontWeight.Bold, color = CoralPrimary)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(video.creatorName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (video.source == VideoSource.YOUTUBE) "YouTube Channel (tracked in Kinetiq)" else "Kinetiq Creator",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onToggleSubscribe(video, isSubscribed) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSubscribed) MaterialTheme.colorScheme.surfaceContainerHigh else CoralPrimary,
                                contentColor = if (isSubscribed) MaterialTheme.colorScheme.onSurface else Color.White
                            ),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text(if (isSubscribed) "Subscribed" else "Subscribe")
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    // Action chips rail
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            ActionChip(
                                icon = if (currentReaction == ReactionType.LIKE) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                                label = formatCompactCount(video.likesCount + if (currentReaction == ReactionType.LIKE) 1 else 0),
                                active = currentReaction == ReactionType.LIKE,
                                onClick = { onReact(video, ReactionType.LIKE, isSaved, currentReaction) }
                            )
                        }
                        item {
                            ActionChip(
                                icon = if (currentReaction == ReactionType.DISLIKE) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
                                label = "Dislike",
                                active = currentReaction == ReactionType.DISLIKE,
                                onClick = { onReact(video, ReactionType.DISLIKE, isSaved, currentReaction) }
                            )
                        }
                        item {
                            ActionChip(
                                icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                label = if (isSaved) "Saved" else "Save",
                                active = isSaved,
                                onClick = { onToggleSave(video, isSaved, currentReaction) }
                            )
                        }
                        item {
                            ActionChip(
                                icon = Icons.Outlined.PlaylistAdd,
                                label = "Playlist",
                                active = false,
                                onClick = { onAddToPlaylist(video) }
                            )
                        }
                        if (video.source == VideoSource.PLATFORM && video.downloadAllowed) {
                            item {
                                ActionChip(
                                    icon = Icons.Outlined.Download,
                                    label = "Download",
                                    active = video.isLocalOffline,
                                    onClick = { showDownloadDialog = true }
                                )
                            }
                        }
                        if (video.source == VideoSource.YOUTUBE && video.externalUrl.isNotBlank()) {
                            item {
                                ActionChip(
                                    icon = Icons.Rounded.OpenInNew,
                                    label = "Open YouTube",
                                    active = false,
                                    onClick = {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(video.externalUrl)))
                                    }
                                )
                            }
                        }
                        item {
                            ActionChip(
                                icon = Icons.Rounded.Share,
                                label = "Share",
                                active = false,
                                onClick = {
                                    val text = if (video.externalUrl.isNotBlank()) "${video.title}\n${video.externalUrl}"
                                    else "${video.title} — Kinetiq"
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share video"))
                                }
                            )
                        }
                        item {
                            ActionChip(
                                icon = Icons.Outlined.Flag,
                                label = "Report",
                                active = false,
                                onClick = { showReportDialog = true }
                            )
                        }
                    }

                    if (video.source == VideoSource.YOUTUBE) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Playing via official YouTube embedded player. Ads, Premium restrictions, and offline downloads remain controlled by YouTube.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            // --- Comments Section ---
            item(key = "comments_hdr") {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Comments (${sortedComments.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = commentSort == CommentSort.TOP,
                            onClick = { commentSort = CommentSort.TOP },
                            label = { Text("Top") }
                        )
                        Spacer(Modifier.width(6.dp))
                        FilterChip(
                            selected = commentSort == CommentSort.NEWEST,
                            onClick = { commentSort = CommentSort.NEWEST },
                            label = { Text("Newest") }
                        )
                    }
                    if (replyToName.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Replying to $replyToName", style = MaterialTheme.typography.labelSmall, color = CoralPrimary)
                            TextButton(onClick = { replyToId = ""; replyToName = "" }) { Text("Cancel") }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { commentDraft = it },
                            placeholder = { Text("Add a comment…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("player_comment_input")
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (commentDraft.isNotBlank()) {
                                    onPostComment(video, commentDraft, replyToId)
                                    commentDraft = ""
                                    replyToId = ""
                                    replyToName = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary)
                        ) {
                            Text("Post")
                        }
                    }
                }
            }

            items(sortedComments, key = { "cmt_${it.id}" }) { comment ->
                val isReply = comment.parentCommentId.isNotBlank()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (isReply) 44.dp else 16.dp, end = 16.dp, bottom = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(comment.authorName, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            formatRelativeDate(comment.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(comment.body, style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onLikeComment(video, comment.id) }) {
                            Text("Like (${comment.likesCount})", style = MaterialTheme.typography.labelSmall)
                        }
                        if (!isReply) {
                            TextButton(onClick = {
                                replyToId = comment.id
                                replyToName = comment.authorName
                            }) {
                                Text("Reply", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (comment.authorUid.isNotBlank()) {
                            TextButton(onClick = { onBlockUser(comment.authorUid, comment.authorName) }) {
                                Text("Block", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // --- Related Videos ---
            item(key = "related_hdr") {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Up Next",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
            items(relatedVideos, key = { "rel_${it.source}_${it.id}" }) { rel ->
                CompactVideoRow(video = rel, onClick = { onSelectVideo(rel) })
            }
        }
    }

    if (showDownloadDialog) {
        var selectedQ by remember { mutableStateOf("720p") }
        AlertDialog(
            onDismissRequest = { showDownloadDialog = false },
            title = { Text("Download Offline") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Save this authorized Kinetiq video to your device for offline playback.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf("360p (Low)", "720p (HD)", "1080p (Full HD)").forEach { label ->
                        val short = label.substringBefore(" ")
                        Surface(
                            color = if (selectedQ == short) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedQ = short }
                        ) {
                            Text(label, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onDownloadClick(video, selectedQ)
                    showDownloadDialog = false
                }) { Text("Download") }
            },
            dismissButton = {
                TextButton(onClick = { showDownloadDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showReportDialog) {
        ReportContentDialog(
            targetLabel = video.title,
            onSubmit = { reason, details ->
                onSubmitReport("VIDEO", video.storageKey, reason, details)
            },
            onDismiss = { showReportDialog = false }
        )
    }
}

@Composable
private fun ActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) CoralPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
