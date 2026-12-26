package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.DurationFilter
import com.example.data.model.FeedVideo
import com.example.data.model.PlatformCatalog
import com.example.data.model.SearchHistoryEntry
import com.example.data.model.SearchScope
import com.example.data.model.SearchSort
import com.example.data.model.UploadDateFilter
import com.example.data.model.VideoSource
import com.example.data.model.formatCompactCount
import com.example.ui.components.CompactVideoRow
import com.example.ui.components.EmptyStateView
import com.example.ui.components.YouTubeApiConfigBanner
import com.example.ui.theme.CoralPrimary
import com.example.viewmodel.SearchUiState

@Composable
fun ExploreSearchScreen(
    searchState: SearchUiState,
    searchHistory: List<SearchHistoryEntry>,
    onQueryChange: (String) -> Unit,
    onScopeChange: (SearchScope) -> Unit,
    onFiltersChange: (SearchSort, DurationFilter, UploadDateFilter) -> Unit,
    onExecuteSearch: (String?) -> Unit,
    onDeleteHistory: (String) -> Unit,
    onVideoClick: (FeedVideo) -> Unit,
    onSubscribeYouTubeChannel: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showFiltersDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        // Search Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchState.query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search videos, YouTube, channels…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchState.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onExecuteSearch(null) }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("explore_search_input")
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = { showFiltersDialog = true },
                modifier = Modifier.testTag("search_filters_button")
            ) {
                Icon(Icons.Rounded.FilterList, contentDescription = "Search filters")
            }
        }

        // Scope filter chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SearchScope.entries) { scope ->
                FilterChip(
                    selected = searchState.scope == scope,
                    onClick = { onScopeChange(scope) },
                    label = {
                        Text(
                            scope.name.lowercase().replaceFirstChar { it.uppercase() }
                        )
                    }
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 110.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (!searchState.hasSearched && searchState.query.isBlank()) {
                // Trending searches
                item(key = "trending_header") {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = CoralPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Trending Searches", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                item(key = "trending_chips") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(PlatformCatalog.trendingSearches) { suggestion ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onExecuteSearch(suggestion) }
                            ) {
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }

                // Category Explorer Grid
                item(key = "explore_categories") {
                    Text(
                        "Explore Categories",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlatformCatalog.categories.filterNot { it == "All" }.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { cat ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { onExecuteSearch(cat) }
                                    ) {
                                        Text(
                                            text = cat,
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.padding(vertical = 16.dp, horizontal = 10.dp),
                                            maxLines = 1
                                        )
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }

                // Recent searches
                if (searchHistory.isNotEmpty()) {
                    item(key = "recent_header") {
                        Text(
                            "Recent Searches",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        )
                    }
                    items(searchHistory, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onExecuteSearch(item.query) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.query, style = MaterialTheme.typography.bodyMedium)
                                Text(item.scope, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onDeleteHistory(item.id) }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Remove search history")
                            }
                        }
                    }
                }

                if (searchState.youtubeApiKeyMissing) {
                    item(key = "yt_banner_idle") {
                        Spacer(Modifier.height(16.dp))
                        YouTubeApiConfigBanner()
                    }
                }
            } else {
                if (searchState.isLoading) {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = CoralPrimary)
                        }
                    }
                }

                if (searchState.youtubeApiKeyMissing && searchState.scope != SearchScope.PLATFORM) {
                    item(key = "yt_key_missing_res") {
                        Spacer(Modifier.height(8.dp))
                        YouTubeApiConfigBanner()
                        Spacer(Modifier.height(12.dp))
                    }
                }

                if (searchState.errorMessage != null) {
                    item(key = "err") {
                        Text(
                            text = searchState.errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                if (searchState.platformResults.isNotEmpty() && searchState.scope != SearchScope.CHANNELS && searchState.scope != SearchScope.PLAYLISTS) {
                    item(key = "pf_res_hdr") {
                        Text(
                            "Kinetiq Platform Results (${searchState.platformResults.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    items(searchState.platformResults, key = { "sr_pf_${it.id}" }) { video ->
                        CompactVideoRow(video = video, onClick = { onVideoClick(video) })
                    }
                }

                if (searchState.scope == SearchScope.CHANNELS && searchState.youtubeChannels.isNotEmpty()) {
                    items(searchState.youtubeChannels, key = { "yt_ch_${it.id}" }) { channel ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = channel.avatarUrl,
                                contentDescription = channel.title,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(channel.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${formatCompactCount(channel.subscriberCount)} subscribers • ${channel.videoCount} videos",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { onSubscribeYouTubeChannel(channel.id, channel.title, channel.avatarUrl) }) {
                                Text("Follow")
                            }
                        }
                    }
                }

                if (searchState.scope == SearchScope.PLAYLISTS && searchState.youtubePlaylists.isNotEmpty()) {
                    items(searchState.youtubePlaylists, key = { "yt_pl_${it.id}" }) { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val url = "https://www.youtube.com/playlist?list=${playlist.id}"
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = playlist.thumbnailUrl,
                                contentDescription = playlist.title,
                                modifier = Modifier
                                    .width(112.dp)
                                    .height(64.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(playlist.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(playlist.channelTitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Rounded.OpenInNew, contentDescription = "Open playlist", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                if (searchState.youtubeVideos.isNotEmpty() && searchState.scope != SearchScope.PLATFORM && searchState.scope != SearchScope.CHANNELS && searchState.scope != SearchScope.PLAYLISTS) {
                    item(key = "yt_res_hdr") {
                        Text(
                            "YouTube Results (${searchState.youtubeVideos.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = CoralPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    items(searchState.youtubeVideos, key = { "sr_yt_${it.id}" }) { video ->
                        CompactVideoRow(video = video, onClick = { onVideoClick(video) })
                    }
                }

                val noResults = !searchState.isLoading &&
                    searchState.platformResults.isEmpty() &&
                    searchState.youtubeVideos.isEmpty() &&
                    searchState.youtubeChannels.isEmpty() &&
                    searchState.youtubePlaylists.isEmpty() &&
                    !searchState.youtubeApiKeyMissing
                if (noResults) {
                    item(key = "empty_search") {
                        EmptyStateView(
                            title = "No matches found",
                            subtitle = "Try broader keywords or adjust your search filters."
                        )
                    }
                }
            }
        }
    }

    if (showFiltersDialog) {
        var sort by remember { mutableStateOf(searchState.sort) }
        var duration by remember { mutableStateOf(searchState.durationFilter) }
        var uploadDate by remember { mutableStateOf(searchState.uploadDateFilter) }
        AlertDialog(
            onDismissRequest = { showFiltersDialog = false },
            title = { Text("Search Filters") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sort by", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SearchSort.entries) { opt ->
                            FilterChip(
                                selected = sort == opt,
                                onClick = { sort = opt },
                                label = { Text(opt.name.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Text("Duration", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(DurationFilter.entries) { opt ->
                            FilterChip(
                                selected = duration == opt,
                                onClick = { duration = opt },
                                label = { Text(opt.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Text("Upload Date", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(UploadDateFilter.entries) { opt ->
                            FilterChip(
                                selected = uploadDate == opt,
                                onClick = { uploadDate = opt },
                                label = { Text(opt.name.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onFiltersChange(sort, duration, uploadDate)
                    showFiltersDialog = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showFiltersDialog = false }) { Text("Cancel") }
            }
        )
    }
}
