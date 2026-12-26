package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.FeedVideo
import com.example.data.model.SubscriptionRecord
import com.example.data.model.VideoSource
import com.example.data.model.YouTubeConnectionState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.VideoFeedCard
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.StatusYouTube

@Composable
fun SubscriptionsScreen(
    subscriptions: List<SubscriptionRecord>,
    allPlatformVideos: List<FeedVideo>,
    allYouTubeVideos: List<FeedVideo>,
    youTubeConnection: YouTubeConnectionState?,
    onToggleBell: (String, Boolean) -> Unit,
    onUnsubscribe: (SubscriptionRecord) -> Unit,
    onDisconnectYouTube: () -> Unit,
    onVideoClick: (FeedVideo) -> Unit,
    onVideoMoreClick: (FeedVideo) -> Unit,
    onGoExplore: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedChannelId by remember { mutableStateOf<String?>(null) }

    val feedVideos = remember(subscriptions, allPlatformVideos, allYouTubeVideos, selectedChannelId) {
        val all = allPlatformVideos + allYouTubeVideos
        if (selectedChannelId != null) {
            val ch = subscriptions.firstOrNull { it.channelId == selectedChannelId }
            all.filter { it.creatorId == selectedChannelId || (ch != null && it.creatorName.equals(ch.name, ignoreCase = true)) }
        } else {
            val names = subscriptions.map { it.name.lowercase() }.toSet()
            val ids = subscriptions.map { it.channelId }.toSet()
            all.filter { it.creatorId in ids || it.creatorName.lowercase() in names }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        // Separated YouTube Account Connection Info Card
        item(key = "yt_account_card") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(StatusYouTube.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = StatusYouTube)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (youTubeConnection?.connected == true) {
                                "YouTube Connected: ${youTubeConnection.channelTitle}"
                            } else {
                                "YouTube Account (Separate from Kinetiq)"
                            },
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Kinetiq subscriptions are stored locally in your Kinetiq account and do not modify your YouTube subscriptions unless authorized via Google OAuth YouTube scopes.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (youTubeConnection?.connected == true) {
                        TextButton(onClick = onDisconnectYouTube) { Text("Disconnect") }
                    }
                }
            }
        }

        if (subscriptions.isEmpty()) {
            item(key = "empty_subs") {
                EmptyStateView(
                    title = "No subscriptions yet",
                    subtitle = "Follow Kinetiq creators or track YouTube channels to build your personalized feed.",
                    actionLabel = "Explore Channels",
                    onAction = onGoExplore
                )
            }
        } else {
            item(key = "subs_strip") {
                Text(
                    "Subscribed Channels (${subscriptions.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(64.dp)
                                .clickable { selectedChannelId = null }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selectedChannelId == null) CoralPrimary else MaterialTheme.colorScheme.surfaceContainerHigh
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "All",
                                    color = if (selectedChannelId == null) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("All Feed", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                    items(subscriptions, key = { it.channelId }) { sub ->
                        val isSelected = selectedChannelId == sub.channelId
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(72.dp)
                                .clickable { selectedChannelId = if (isSelected) null else sub.channelId }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (sub.source == "YOUTUBE") StatusYouTube.copy(alpha = 0.2f)
                                        else AmberSecondary.copy(alpha = 0.2f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (sub.avatarUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = sub.avatarUrl,
                                        contentDescription = sub.name,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Text(
                                        sub.name.take(1).uppercase(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (sub.source == "YOUTUBE") StatusYouTube else AmberSecondary
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                sub.name,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (isSelected) CoralPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Manage selected channel card
            val selected = subscriptions.firstOrNull { it.channelId == selectedChannelId }
            if (selected != null) {
                item(key = "selected_channel_manage") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(selected.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (selected.source == "YOUTUBE") "YouTube Reference" else "Kinetiq Creator",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onToggleBell(selected.channelId, !selected.notificationsEnabled) }) {
                                Icon(
                                    if (selected.notificationsEnabled) Icons.Rounded.NotificationsActive else Icons.Outlined.NotificationsOff,
                                    contentDescription = "Toggle channel notifications",
                                    tint = if (selected.notificationsEnabled) CoralPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(onClick = {
                                onUnsubscribe(selected)
                                selectedChannelId = null
                            }) {
                                Text("Unsubscribe")
                            }
                        }
                    }
                }
            }

            if (feedVideos.isNotEmpty()) {
                items(feedVideos, key = { "sub_v_${it.source}_${it.id}" }) { video ->
                    VideoFeedCard(
                        video = video,
                        onClick = { onVideoClick(video) },
                        onMoreClick = { onVideoMoreClick(video) }
                    )
                }
            } else {
                item(key = "no_sub_videos") {
                    Text(
                        "No recent videos found for the selected subscription(s) yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }
}
