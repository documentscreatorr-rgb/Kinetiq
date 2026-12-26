package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CreatorProfile
import com.example.data.model.FeedVideo
import com.example.data.model.PlatformCatalog
import com.example.data.model.VideoSource
import com.example.data.model.WatchHistoryEntry
import com.example.ui.components.ShortPreviewCard
import com.example.ui.components.SourceBadge
import com.example.ui.components.VideoFeedCard
import com.example.ui.components.YouTubeApiConfigBanner
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.StatusYouTube
import com.example.viewmodel.HomeYouTubeState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    platformVideos: List<FeedVideo>,
    youTubeState: HomeYouTubeState,
    watchHistory: List<WatchHistoryEntry>,
    creators: List<CreatorProfile>,
    selectedCategory: String,
    isRefreshing: Boolean,
    onSelectCategory: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMoreYouTube: () -> Unit,
    onVideoClick: (FeedVideo) -> Unit,
    onVideoMoreClick: (FeedVideo) -> Unit,
    onOpenShortsTab: () -> Unit,
    onOpenCreatorStudio: () -> Unit,
    onOpenPremium: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    val filteredPlatform = remember(platformVideos, selectedCategory) {
        if (selectedCategory == "All") platformVideos
        else platformVideos.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }
    val shortsList = remember(platformVideos, youTubeState.videos) {
        val pfShorts = platformVideos.filter { it.shortForm }
        val ytShorts = youTubeState.videos.filter { it.shortForm }
        (pfShorts + ytShorts).take(12)
    }
    val heroVideo = remember(platformVideos) {
        platformVideos.firstOrNull { !it.shortForm } ?: platformVideos.firstOrNull()
    }
    val continueWatching = remember(watchHistory, platformVideos, youTubeState.videos) {
        watchHistory.filter { it.durationMs > 0 && it.positionMs < it.durationMs * 0.95f }.take(8)
    }

    // Infinite scroll trigger for YouTube trending
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 4 && lastVisible >= total - 3
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && youTubeState.nextPageToken != null && !youTubeState.isLoading) {
            onLoadMoreYouTube()
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 110.dp),
            modifier = Modifier.fillMaxSize().testTag("home_feed_list")
        ) {
            // Category filter pills
            item(key = "categories") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(PlatformCatalog.categories, key = { it }) { cat ->
                        val selected = selectedCategory == cat
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCategory(cat) },
                            label = { Text(cat, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("category_chip_$cat")
                        )
                    }
                }
            }

            // Hero Premiere Banner
            if (heroVideo != null && selectedCategory == "All") {
                item(key = "hero_banner") {
                    HeroPremiereCard(
                        video = heroVideo,
                        onWatch = { onVideoClick(heroVideo) },
                        onExplorePremium = onOpenPremium
                    )
                }
            }

            // Continue Watching rail
            if (continueWatching.isNotEmpty()) {
                item(key = "continue_watching") {
                    SectionHeader(title = "Continue Watching")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(continueWatching, key = { it.videoKey }) { entry ->
                            val frac = if (entry.durationMs > 0) (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                            val resolved = FeedVideo(
                                id = entry.videoKey.removePrefix("yt_").removePrefix("pf_"),
                                source = if (entry.source == "YOUTUBE") VideoSource.YOUTUBE else VideoSource.PLATFORM,
                                title = entry.title,
                                description = "",
                                creatorId = "",
                                creatorName = entry.creatorName,
                                thumbnailUrl = entry.thumbnailUrl,
                                streamUrl = entry.streamUrl,
                                durationSeconds = entry.durationMs / 1000L,
                                downloadAllowed = entry.source == "PLATFORM",
                                externalUrl = if (entry.source == "YOUTUBE") "https://www.youtube.com/watch?v=${entry.videoKey.removePrefix("yt_")}" else ""
                            )
                            Column(
                                modifier = Modifier
                                    .width(178.dp)
                                    .clickable { onVideoClick(resolved) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    AsyncImage(
                                        model = entry.thumbnailUrl.ifBlank { R.drawable.img_hero_cinema_1798311611545 },
                                        contentDescription = entry.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .align(Alignment.BottomStart)
                                            .background(Color.Black.copy(alpha = 0.5f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(frac)
                                                .height(4.dp)
                                                .background(CoralPrimary)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.creatorName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }

            // Shorts horizontal rail
            if (shortsList.isNotEmpty()) {
                item(key = "shorts_rail") {
                    SectionHeader(
                        title = "Shorts",
                        trailingLabel = "See all",
                        onTrailingClick = onOpenShortsTab,
                        leadingIcon = Icons.Rounded.LocalFireDepartment
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(shortsList, key = { "${it.source}_${it.id}" }) { short ->
                            ShortPreviewCard(video = short, onClick = { onVideoClick(short) })
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            // Popular Creators Rail
            item(key = "popular_creators") {
                val creatorNames = remember(creators, platformVideos) {
                    val remote = creators.map { it.name to it.avatarUrl }
                    val derived = platformVideos.map { it.creatorName to it.creatorAvatarUrl }
                    (remote + derived).distinctBy { it.first }.take(8)
                }
                if (creatorNames.isNotEmpty()) {
                    SectionHeader(
                        title = "Featured Creators",
                        trailingLabel = "Studio",
                        onTrailingClick = onOpenCreatorStudio
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(creatorNames, key = { it.first }) { (name, avatar) ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(72.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (avatar.isNotBlank()) {
                                        AsyncImage(
                                            model = avatar,
                                            contentDescription = name,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Text(
                                            text = name.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = AmberSecondary
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            // Kinetiq Platform Originals Section
            item(key = "platform_header") {
                SectionHeader(title = "Recommended on Kinetiq")
            }
            if (filteredPlatform.isEmpty()) {
                item(key = "empty_platform") {
                    Text(
                        text = "No platform videos in \"$selectedCategory\" yet. Publish one in Creator Studio!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            } else {
                items(filteredPlatform, key = { "pf_${it.id}" }) { video ->
                    val hist = watchHistory.firstOrNull { it.videoKey == video.storageKey }
                    val frac = if (hist != null && hist.durationMs > 0) hist.positionMs.toFloat() / hist.durationMs else null
                    VideoFeedCard(
                        video = video,
                        onClick = { onVideoClick(video) },
                        onMoreClick = { onVideoMoreClick(video) },
                        progressFraction = frac
                    )
                }
            }

            // Live YouTube Trending Section
            item(key = "youtube_header") {
                SectionHeader(
                    title = "Trending on YouTube",
                    leadingIcon = Icons.Rounded.SmartDisplay,
                    leadingTint = StatusYouTube
                )
            }
            when {
                youTubeState.apiKeyMissing -> {
                    item(key = "yt_missing") {
                        YouTubeApiConfigBanner()
                        Spacer(Modifier.height(16.dp))
                    }
                }
                youTubeState.errorMessage != null && youTubeState.videos.isEmpty() -> {
                    item(key = "yt_error") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = youTubeState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onRefresh) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
                else -> {
                    items(youTubeState.videos, key = { "yt_${it.id}" }) { video ->
                        VideoFeedCard(
                            video = video,
                            onClick = { onVideoClick(video) },
                            onMoreClick = { onVideoMoreClick(video) }
                        )
                    }
                    if (youTubeState.isLoading) {
                        item(key = "yt_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = CoralPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroPremiereCard(
    video: FeedVideo,
    onWatch: () -> Unit,
    onExplorePremium: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .height(210.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onWatch)
            .testTag("hero_premiere_card")
    ) {
        val previewPainter = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_hero_cinema_1798311611545)
        } else null
        AsyncImage(
            model = R.drawable.img_hero_cinema_1798311611545,
            contentDescription = "Featured premiere",
            placeholder = previewPainter,
            error = previewPainter,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 0.88f),
                        0.62f to Color.Black.copy(alpha = 0.55f),
                        1f to Color.Transparent
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceBadge(source = video.source)
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "FEATURED PREMIERE",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Column {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = video.creatorName,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onWatch,
                        colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Watch Now")
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onExplorePremium)
                    ) {
                        Text(
                            text = "Go Premium",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    trailingLabel: String? = null,
    onTrailingClick: (() -> Unit)? = null,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    leadingTint: Color = CoralPrimary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = leadingTint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (trailingLabel != null && onTrailingClick != null) {
            TextButton(onClick = onTrailingClick) {
                Text(trailingLabel, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
