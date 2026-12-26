package com.example.ui.screens

import android.content.Intent
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.FeedVideo
import com.example.data.model.ReactionType
import com.example.data.model.SavedVideoEntry
import com.example.data.model.SubscriptionRecord
import com.example.data.model.VideoComment
import com.example.data.model.VideoSource
import com.example.data.model.formatCompactCount
import com.example.media.YouTubeIFramePlayer
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SourceBadge
import com.example.ui.theme.CoralPrimary

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun ShortsScreen(
    shorts: List<FeedVideo>,
    subscriptions: List<SubscriptionRecord>,
    savedVideos: List<SavedVideoEntry>,
    activeComments: List<VideoComment>,
    onReact: (FeedVideo, ReactionType, Boolean, ReactionType) -> Unit,
    onToggleSubscribe: (FeedVideo, Boolean) -> Unit,
    onOpenCommentsForVideo: (FeedVideo) -> Unit,
    onPostComment: (FeedVideo, String) -> Unit,
    onOpenStudioShortUpload: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (shorts.isEmpty()) {
        EmptyStateView(
            title = "No Shorts yet",
            subtitle = "Upload a vertical Short in Creator Studio or add YOUTUBE_API_KEY to discover Shorts.",
            actionLabel = "Upload Short",
            onAction = onOpenStudioShortUpload,
            modifier = modifier
        )
        return
    }

    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { shorts.size })
    var isMuted by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var commentTarget by remember { mutableStateOf<FeedVideo?>(null) }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }
    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    val currentVideo = shorts[pagerState.currentPage]
    LaunchedEffect(currentVideo.id, currentVideo.streamUrl, isMuted, isPaused) {
        exoPlayer.volume = if (isMuted) 0f else 1f
        if (currentVideo.source == VideoSource.PLATFORM && currentVideo.streamUrl.isNotBlank()) {
            val item = MediaItem.fromUri(currentVideo.streamUrl)
            exoPlayer.setMediaItem(item)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = !isPaused
        } else {
            exoPlayer.pause()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("shorts_vertical_pager")
        ) { page ->
            val video = shorts[page]
            val isCurrent = page == pagerState.currentPage
            val savedEntry = savedVideos.firstOrNull { it.videoKey == video.storageKey }
            val currentReaction = enumValues<ReactionType>().firstOrNull { it.name == savedEntry?.reaction } ?: ReactionType.NONE
            val isSaved = savedEntry?.saved == true
            val isSubscribed = subscriptions.any { it.channelId == video.creatorId || it.name == video.creatorName }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable {
                        if (video.source == VideoSource.PLATFORM) {
                            isPaused = !isPaused
                        }
                    }
            ) {
                if (isCurrent) {
                    if (video.source == VideoSource.PLATFORM && video.streamUrl.isNotBlank()) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    player = exoPlayer
                                }
                            },
                            update = { view ->
                                if (view.player !== exoPlayer) view.player = exoPlayer
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (video.source == VideoSource.YOUTUBE) {
                        YouTubeIFramePlayer(
                            videoId = video.id,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Bottom gradient overlay
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))
                        )
                )

                // Top header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Shorts",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(Modifier.width(10.dp))
                    SourceBadge(source = video.source)
                    Spacer(Modifier.weight(1f))
                    if (video.source == VideoSource.PLATFORM) {
                        IconButton(onClick = { isMuted = !isMuted }) {
                            Icon(
                                imageVector = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = "Toggle mute",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(onClick = onOpenStudioShortUpload) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Upload Short",
                            tint = Color.White
                        )
                    }
                }

                if (isPaused && video.source == VideoSource.PLATFORM && isCurrent) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Paused",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier
                            .size(64.dp)
                            .align(Alignment.Center)
                    )
                }

                // Right action rail
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 92.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ShortActionButton(
                        icon = if (currentReaction == ReactionType.LIKE) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                        label = formatCompactCount(video.likesCount + if (currentReaction == ReactionType.LIKE) 1 else 0),
                        tint = if (currentReaction == ReactionType.LIKE) CoralPrimary else Color.White,
                        onClick = { onReact(video, ReactionType.LIKE, isSaved, currentReaction) }
                    )
                    ShortActionButton(
                        icon = if (currentReaction == ReactionType.DISLIKE) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
                        label = "Dislike",
                        tint = if (currentReaction == ReactionType.DISLIKE) CoralPrimary else Color.White,
                        onClick = { onReact(video, ReactionType.DISLIKE, isSaved, currentReaction) }
                    )
                    ShortActionButton(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        label = formatCompactCount(video.commentsCount),
                        tint = Color.White,
                        onClick = {
                            onOpenCommentsForVideo(video)
                            commentTarget = video
                        }
                    )
                    ShortActionButton(
                        icon = Icons.Rounded.Share,
                        label = "Share",
                        tint = Color.White,
                        onClick = {
                            val shareText = if (video.externalUrl.isNotBlank()) "${video.title}\n${video.externalUrl}"
                            else "${video.title} — Watch on Kinetiq"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share Short"))
                        }
                    )
                }

                // Bottom metadata & subscribe
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(0.8f)
                        .padding(start = 16.dp, bottom = 86.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(CoralPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = video.creatorName.take(1).uppercase(),
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = video.creatorName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(10.dp))
                        Surface(
                            color = if (isSubscribed) Color.White.copy(alpha = 0.25f) else CoralPrimary,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onToggleSubscribe(video, isSubscribed) }
                        ) {
                            Text(
                                text = if (isSubscribed) "Subscribed" else "Subscribe",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (video.description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = video.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (commentTarget != null) {
        val target = commentTarget!!
        var commentText by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { commentTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("Comments", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                if (activeComments.isEmpty()) {
                    Text(
                        "No comments yet. Start the conversation!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    activeComments.take(8).forEach { c ->
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Text(c.authorName, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(c.body, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        placeholder = { Text("Add a comment…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (commentText.isNotBlank()) {
                                onPostComment(target, commentText)
                                commentText = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary)
                    ) {
                        Text("Post")
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.35f), CircleShape)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = tint)
        }
        Spacer(Modifier.height(2.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}
