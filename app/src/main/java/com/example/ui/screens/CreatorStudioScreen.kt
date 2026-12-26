package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.PlatformCatalog
import com.example.data.model.PlatformVideo
import com.example.data.model.formatCompactCount
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.CoralPrimary

@Composable
fun CreatorStudioScreen(
    myVideos: List<PlatformVideo>,
    startWithShortMode: Boolean = false,
    onBack: () -> Unit,
    onPublish: (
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
    ) -> Unit,
    onUpdateVideo: (String, String, String, String, String, Boolean) -> Unit,
    onDeleteVideo: (String) -> Unit
) {
    BackHandler { onBack() }

    var showUploadForm by remember { mutableStateOf(startWithShortMode) }
    var editingVideo by remember { mutableStateOf<PlatformVideo?>(null) }

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Tech") }
    var tags by remember { mutableStateOf("") }
    var streamUrl by remember { mutableStateOf("") }
    var thumbnailUrl by remember { mutableStateOf("") }
    var durationInput by remember { mutableStateOf(if (startWithShortMode) "30" else "180") }
    var isShort by remember { mutableStateOf(startWithShortMode) }
    var downloadAllowed by remember { mutableStateOf(true) }
    var visibility by remember { mutableStateOf("PUBLIC") }

    // Zero-permission Android Photo Picker for videos and thumbnails
    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            streamUrl = uri.toString()
        }
    }
    val pickThumbLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            thumbnailUrl = uri.toString()
        }
    }

    val totalViews = myVideos.sumOf { it.viewsCount }
    val totalLikes = myVideos.sumOf { it.likesCount }
    val totalComments = myVideos.sumOf { it.commentsCount }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text("Creator Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Button(
                onClick = { showUploadForm = !showUploadForm },
                colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary)
            ) {
                Icon(Icons.Rounded.VideoCall, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (showUploadForm) "Hide Form" else "Upload")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 48.dp)
        ) {
            // Hero Studio Banner
            item(key = "studio_banner") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .height(144.dp)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_creator_studio_banner_1798311614038)
                    } else null
                    AsyncImage(
                        model = R.drawable.img_creator_studio_banner_1798311614038,
                        contentDescription = "Creator Studio",
                        placeholder = previewPainter,
                        error = previewPainter,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Black.copy(alpha = 0.2f)))
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(18.dp)
                    ) {
                        Text("Your Channel Analytics", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${myVideos.size} uploads • ${formatCompactCount(totalViews)} views",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            // Stats summary row + Canvas chart
            item(key = "analytics") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMiniCard("Views", formatCompactCount(totalViews), Modifier.weight(1f))
                    StatMiniCard("Likes", formatCompactCount(totalLikes), Modifier.weight(1f))
                    StatMiniCard("Comments", formatCompactCount(totalComments), Modifier.weight(1f))
                }
                if (myVideos.isNotEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Recent Video Views", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(10.dp))
                            val bars = myVideos.take(6)
                            val maxVal = bars.maxOf { it.viewsCount }.coerceAtLeast(1L).toFloat()
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(92.dp)
                            ) {
                                val slotW = size.width / bars.size.coerceAtLeast(1)
                                bars.forEachIndexed { idx, v ->
                                    val barH = (v.viewsCount / maxVal * (size.height - 12f)).coerceAtLeast(8f)
                                    drawRoundRect(
                                        color = if (idx % 2 == 0) CoralPrimary else AmberSecondary,
                                        topLeft = Offset(idx * slotW + slotW * 0.2f, size.height - barH),
                                        size = Size(slotW * 0.6f, barH),
                                        cornerRadius = CornerRadius(8f, 8f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Storage & Transcoding Info Notice
            item(key = "storage_notice") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        "Published metadata saves live to Cloud Firestore. Use the Android Photo Picker below for local media or paste an HLS/DASH/MP4 URL. Multi-resolution transcoding & cloud file hosting require enabling Firebase Cloud Storage + Cloud Functions.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Upload / Publish Form
            if (showUploadForm) {
                item(key = "upload_form") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Publish Video or Short", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text("Description") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = tags,
                                onValueChange = { tags = it },
                                label = { Text("Tags (comma separated)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = durationInput,
                                onValueChange = { durationInput = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Duration (seconds)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        pickVideoLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pick Video")
                                }
                                OutlinedButton(
                                    onClick = {
                                        pickThumbLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Thumbnail")
                                }
                            }
                            OutlinedTextField(
                                value = streamUrl,
                                onValueChange = { streamUrl = it },
                                label = { Text("Stream URL (HLS/DASH/MP4) or picked URI") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = thumbnailUrl,
                                onValueChange = { thumbnailUrl = it },
                                label = { Text("Thumbnail URL or picked URI (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Category", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(PlatformCatalog.categories.filterNot { it == "All" }) { cat ->
                                    FilterChip(
                                        selected = category == cat,
                                        onClick = { category = cat },
                                        label = { Text(cat) }
                                    )
                                }
                            }
                            Text("Visibility", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("PUBLIC", "UNLISTED", "PRIVATE").forEach { vis ->
                                    FilterChip(
                                        selected = visibility == vis,
                                        onClick = { visibility = vis },
                                        label = { Text(vis.lowercase().replaceFirstChar { it.uppercase() }) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Vertical Short Format", modifier = Modifier.weight(1f))
                                Switch(checked = isShort, onCheckedChange = { isShort = it })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Allow Offline Downloads", modifier = Modifier.weight(1f))
                                Switch(checked = downloadAllowed, onCheckedChange = { downloadAllowed = it })
                            }
                            Button(
                                onClick = {
                                    onPublish(
                                        title, description, category, tags, streamUrl, thumbnailUrl,
                                        durationInput.toLongOrNull() ?: 60L, isShort, downloadAllowed, visibility
                                    )
                                    title = ""
                                    description = ""
                                    tags = ""
                                    streamUrl = ""
                                    thumbnailUrl = ""
                                    showUploadForm = false
                                },
                                enabled = title.isNotBlank() && streamUrl.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = CoralPrimary),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Publish to Kinetiq")
                            }
                        }
                    }
                }
            }

            // Manage Uploaded Videos
            item(key = "manage_hdr") {
                Text(
                    "Manage Videos (${myVideos.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
            if (myVideos.isEmpty()) {
                item {
                    Text(
                        "You haven't published any videos yet. Tap Upload above to add your first video or Short.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            } else {
                items(myVideos, key = { it.id }) { v ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 5.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = v.thumbnailUrl.ifBlank { R.drawable.img_hero_cinema_1798311611545 },
                                contentDescription = v.title,
                                modifier = Modifier
                                    .width(88.dp)
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(v.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${v.visibility} • ${formatCompactCount(v.viewsCount)} views • ${if (v.shortForm) "Short" else "Video"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { editingVideo = v }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit video")
                            }
                            IconButton(onClick = { onDeleteVideo(v.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete video")
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingVideo != null) {
        val v = editingVideo!!
        var eTitle by remember(v) { mutableStateOf(v.title) }
        var eDesc by remember(v) { mutableStateOf(v.description) }
        var eCat by remember(v) { mutableStateOf(v.category) }
        var eVis by remember(v) { mutableStateOf(v.visibility) }
        var eDl by remember(v) { mutableStateOf(v.downloadAllowed) }
        AlertDialog(
            onDismissRequest = { editingVideo = null },
            title = { Text("Edit Video") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = eTitle, onValueChange = { eTitle = it }, label = { Text("Title") })
                    OutlinedTextField(value = eDesc, onValueChange = { eDesc = it }, label = { Text("Description") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PUBLIC", "UNLISTED", "PRIVATE").forEach { vis ->
                            FilterChip(selected = eVis == vis, onClick = { eVis = vis }, label = { Text(vis.take(3)) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Allow Downloads", modifier = Modifier.weight(1f))
                        Switch(checked = eDl, onCheckedChange = { eDl = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateVideo(v.id, eTitle, eDesc, eCat, eVis, eDl)
                    editingVideo = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingVideo = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatMiniCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}
