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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.ActiveDownloadState
import com.example.data.model.DownloadRecord
import com.example.data.model.DownloadStatus
import com.example.data.model.FeedVideo
import com.example.data.model.PlaylistEntry
import com.example.data.model.PlaylistRecord
import com.example.data.model.SavedVideoEntry
import com.example.data.model.UserProfile
import com.example.data.model.VideoSource
import com.example.data.model.WatchHistoryEntry
import com.example.ui.components.CompactVideoRow
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.CoralPrimary
import com.example.ui.theme.GoldPremium
import com.example.ui.theme.TealTertiary

private enum class LibraryTab(val label: String) {
    PLAYLISTS("Playlists"),
    HISTORY("History"),
    SAVED("Saved"),
    YOUTUBE_REFS("YouTube Refs"),
    DOWNLOADS("Downloads")
}

@Composable
fun LibraryScreen(
    userProfile: UserProfile?,
    playlists: List<PlaylistRecord>,
    selectedPlaylistEntries: List<PlaylistEntry>,
    watchHistory: List<WatchHistoryEntry>,
    savedVideos: List<SavedVideoEntry>,
    firestoreDownloads: List<DownloadRecord>,
    activeDownloads: Map<String, ActiveDownloadState>,
    localStorageBytes: Long,
    onOpenVideo: (FeedVideo) -> Unit,
    onCreatePlaylist: (String, String, String) -> Unit,
    onUpdatePlaylist: (String, String, String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onSelectPlaylist: (PlaylistRecord) -> Unit,
    onRemovePlaylistEntry: (String, String) -> Unit,
    onClearHistoryItem: (String) -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (FeedVideo) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onOpenStudio: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(LibraryTab.PLAYLISTS) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<PlaylistRecord?>(null) }
    var viewingPlaylist by remember { mutableStateOf<PlaylistRecord?>(null) }

    val platformSaved = remember(savedVideos) {
        savedVideos.filter { it.source == "PLATFORM" && (it.saved || it.reaction == "LIKE") }
    }
    val youtubeRefs = remember(savedVideos) {
        savedVideos.filter { it.source == "YOUTUBE" && (it.saved || it.reaction == "LIKE") }
    }
    val mergedDownloads = remember(firestoreDownloads, activeDownloads) {
        val ids = (firestoreDownloads.map { it.videoId } + activeDownloads.keys).distinct()
        ids.mapNotNull { id ->
            val live = activeDownloads[id]
            val persisted = firestoreDownloads.firstOrNull { it.videoId == id }
            if (live != null) live
            else if (persisted != null) ActiveDownloadState(
                videoId = persisted.videoId,
                title = persisted.title,
                creatorName = persisted.creatorName,
                thumbnailUrl = persisted.thumbnailUrl,
                qualityLabel = persisted.qualityLabel,
                url = "",
                localPath = persisted.localPath,
                bytesDownloaded = persisted.bytesDownloaded,
                totalBytes = persisted.totalBytes,
                status = enumValues<DownloadStatus>().firstOrNull { it.name == persisted.status } ?: DownloadStatus.PAUSED
            ) else null
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        // Profile Header + Studio/Premium Shortcuts
        item(key = "profile_hdr") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(CoralPrimary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            val photo = userProfile?.photoUrl.orEmpty()
                            if (photo.isNotBlank()) {
                                AsyncImage(
                                    model = photo,
                                    contentDescription = "Profile",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    (userProfile?.displayName ?: "K").take(1).uppercase(),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = CoralPrimary
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                userProfile?.displayName ?: "Kinetiq Member",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${userProfile?.handle ?: "@viewer"} • ${userProfile?.premiumStatus ?: "FREE"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onOpenSettings) { Text("Settings") }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onOpenStudio,
                            colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Creator Studio")
                        }
                        OutlinedButton(
                            onClick = onOpenPremium,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = GoldPremium, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Premium")
                        }
                    }
                }
            }
        }

        // Section Tabs
        item(key = "lib_tabs") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LibraryTab.entries) { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab; viewingPlaylist = null },
                        label = { Text(tab.label) }
                    )
                }
            }
        }

        when (activeTab) {
            LibraryTab.PLAYLISTS -> {
                if (viewingPlaylist != null) {
                    val pl = viewingPlaylist!!
                    item(key = "pl_back") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, style = MaterialTheme.typography.titleLarge)
                                Text("${pl.visibility} • ${selectedPlaylistEntries.size} videos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { viewingPlaylist = null }) { Text("Back") }
                        }
                    }
                    if (selectedPlaylistEntries.isEmpty()) {
                        item { EmptyStateView("Playlist is empty", "Save platform videos or YouTube references from any player screen.") }
                    } else {
                        items(selectedPlaylistEntries, key = { it.id }) { entry ->
                            val video = FeedVideo(
                                id = entry.videoKey.removePrefix("yt_").removePrefix("pf_"),
                                source = if (entry.source == "YOUTUBE") VideoSource.YOUTUBE else VideoSource.PLATFORM,
                                title = entry.title,
                                description = "",
                                creatorId = "",
                                creatorName = entry.creatorName,
                                thumbnailUrl = entry.thumbnailUrl,
                                streamUrl = entry.streamUrl,
                                durationSeconds = entry.durationSeconds,
                                externalUrl = entry.externalUrl
                            )
                            CompactVideoRow(
                                video = video,
                                onClick = { onOpenVideo(video) },
                                trailingAction = {
                                    IconButton(onClick = { onRemovePlaylistEntry(pl.id, entry.id) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Remove from playlist")
                                    }
                                }
                            )
                        }
                    }
                } else {
                    item(key = "create_pl_btn") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Your Playlists (${playlists.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            OutlinedButton(onClick = { showCreatePlaylist = true }) {
                                Icon(Icons.Outlined.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New")
                            }
                        }
                    }
                    if (playlists.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "No playlists yet",
                                subtitle = "Group Kinetiq originals and YouTube references into public or private playlists.",
                                actionLabel = "Create Playlist",
                                onAction = { showCreatePlaylist = true }
                            )
                        }
                    } else {
                        items(playlists, key = { it.id }) { pl ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 5.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        viewingPlaylist = pl
                                        onSelectPlaylist(pl)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(AmberSecondary.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = AmberSecondary)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${pl.itemCount} items • ${pl.visibility}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { editingPlaylist = pl }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit playlist")
                                    }
                                    IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Delete playlist")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LibraryTab.HISTORY -> {
                if (watchHistory.isEmpty()) {
                    item { EmptyStateView("No watch history yet", "Videos you watch appear here so you can resume anytime.") }
                } else {
                    items(watchHistory, key = { it.videoKey }) { entry ->
                        val video = FeedVideo(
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
                        CompactVideoRow(
                            video = video,
                            onClick = { onOpenVideo(video) },
                            trailingAction = {
                                IconButton(onClick = { onClearHistoryItem(entry.videoKey) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Remove from history")
                                }
                            }
                        )
                    }
                }
            }

            LibraryTab.SAVED -> {
                if (platformSaved.isEmpty()) {
                    item { EmptyStateView("No saved platform videos", "Save or like Kinetiq originals to access them quickly here.") }
                } else {
                    items(platformSaved, key = { it.videoKey }) { entry ->
                        val video = FeedVideo(
                            id = entry.videoKey.removePrefix("pf_"),
                            source = VideoSource.PLATFORM,
                            title = entry.title,
                            description = "",
                            creatorId = "",
                            creatorName = entry.creatorName,
                            thumbnailUrl = entry.thumbnailUrl,
                            streamUrl = entry.streamUrl,
                            durationSeconds = entry.durationSeconds,
                            downloadAllowed = entry.downloadAllowed
                        )
                        CompactVideoRow(video = video, onClick = { onOpenVideo(video) })
                    }
                }
            }

            LibraryTab.YOUTUBE_REFS -> {
                item {
                    Text(
                        "YouTube references are kept strictly separate from downloadable Kinetiq platform videos.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                if (youtubeRefs.isEmpty()) {
                    item { EmptyStateView("No YouTube references saved", "Bookmark any YouTube video from the player to track it here.") }
                } else {
                    items(youtubeRefs, key = { it.videoKey }) { entry ->
                        val ytId = entry.videoKey.removePrefix("yt_")
                        val video = FeedVideo(
                            id = ytId,
                            source = VideoSource.YOUTUBE,
                            title = entry.title,
                            description = "",
                            creatorId = "",
                            creatorName = entry.creatorName,
                            thumbnailUrl = entry.thumbnailUrl,
                            durationSeconds = entry.durationSeconds,
                            downloadAllowed = false,
                            externalUrl = "https://www.youtube.com/watch?v=$ytId"
                        )
                        CompactVideoRow(video = video, onClick = { onOpenVideo(video) })
                    }
                }
            }

            LibraryTab.DOWNLOADS -> {
                item {
                    val usedMb = localStorageBytes / (1024.0 * 1024.0)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Download, contentDescription = null, tint = TealTertiary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    String.format("Offline Storage Used: %.1f MB", usedMb),
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Only authorized Kinetiq platform videos are stored offline. YouTube streams are never extracted or downloaded.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (mergedDownloads.isEmpty()) {
                    item { EmptyStateView("No offline downloads", "Open any authorized Kinetiq video and tap Download to save it offline.") }
                } else {
                    items(mergedDownloads, key = { it.videoId }) { dl ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 5.dp)
                                .clickable {
                                    if (dl.status == DownloadStatus.COMPLETED && dl.localPath.isNotBlank()) {
                                        onOpenVideo(
                                            FeedVideo(
                                                id = dl.videoId,
                                                source = VideoSource.PLATFORM,
                                                title = dl.title,
                                                description = "Playing offline copy",
                                                creatorId = "",
                                                creatorName = dl.creatorName,
                                                thumbnailUrl = dl.thumbnailUrl,
                                                streamUrl = dl.url,
                                                downloadAllowed = true,
                                                isLocalOffline = true,
                                                localFilePath = dl.localPath
                                            )
                                        )
                                    }
                                }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dl.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${dl.status.name} • ${dl.qualityLabel} • ${dl.bytesDownloaded / 1024} KB",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (dl.status == DownloadStatus.DOWNLOADING) {
                                        IconButton(onClick = { onPauseDownload(dl.videoId) }) {
                                            Icon(Icons.Rounded.Pause, contentDescription = "Pause download")
                                        }
                                    } else if (dl.status == DownloadStatus.PAUSED || dl.status == DownloadStatus.FAILED) {
                                        IconButton(onClick = {
                                            onResumeDownload(
                                                FeedVideo(
                                                    id = dl.videoId,
                                                    source = VideoSource.PLATFORM,
                                                    title = dl.title,
                                                    description = "",
                                                    creatorId = "",
                                                    creatorName = dl.creatorName,
                                                    thumbnailUrl = dl.thumbnailUrl,
                                                    streamUrl = dl.url,
                                                    downloadableUrl = dl.url,
                                                    downloadAllowed = true
                                                )
                                            )
                                        }) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume download")
                                        }
                                    }
                                    IconButton(onClick = { onDeleteDownload(dl.videoId) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Delete download")
                                    }
                                }
                                if (dl.status == DownloadStatus.DOWNLOADING || dl.status == DownloadStatus.PAUSED) {
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { dl.progress },
                                        color = CoralPrimary,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylist || editingPlaylist != null) {
        val editing = editingPlaylist
        var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
        var desc by remember(editing) { mutableStateOf(editing?.description.orEmpty()) }
        var vis by remember(editing) { mutableStateOf(editing?.visibility ?: "PRIVATE") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false; editingPlaylist = null },
            title = { Text(if (editing == null) "Create Playlist" else "Edit Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = vis == "PRIVATE", onClick = { vis = "PRIVATE" }, label = { Text("Private") })
                        FilterChip(selected = vis == "PUBLIC", onClick = { vis = "PUBLIC" }, label = { Text("Public") })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        if (editing == null) onCreatePlaylist(name, desc, vis)
                        else onUpdatePlaylist(editing.id, name, desc, vis)
                        showCreatePlaylist = false
                        editingPlaylist = null
                    }
                }) { Text(if (editing == null) "Create" else "Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false; editingPlaylist = null }) { Text("Cancel") }
            }
        )
    }
}
