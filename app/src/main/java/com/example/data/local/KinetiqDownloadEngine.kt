package com.example.data.local

import android.content.Context
import android.util.Log
import com.example.data.model.DownloadStatus
import com.example.data.model.FeedVideo
import com.example.data.model.VideoSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class ActiveDownloadState(
    val videoId: String,
    val title: String,
    val creatorName: String,
    val thumbnailUrl: String,
    val qualityLabel: String,
    val url: String,
    val localPath: String,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val errorMessage: String? = null
) {
    val progress: Float
        get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Real HTTP download manager with Range resume support for AUTHORIZED Kinetiq platform videos only.
 * Strictly blocks any YouTube URLs or non-authorized sources.
 */
class KinetiqDownloadEngine(private val context: Context) {
    private val downloadsDir: File
        get() = File(context.filesDir, "offline_videos").apply { if (!exists()) mkdirs() }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private val activeJobs = mutableMapOf<String, Job>()

    private val _downloads = MutableStateFlow<Map<String, ActiveDownloadState>>(emptyMap())
    val downloads: StateFlow<Map<String, ActiveDownloadState>> = _downloads.asStateFlow()

    fun getLocalStorageUsedBytes(): Long {
        return downloadsDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    fun getLocalFileForVideo(videoId: String): File {
        val safe = videoId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return File(downloadsDir, "$safe.mp4")
    }

    fun isAllowedToDownload(video: FeedVideo): Boolean {
        if (video.source != VideoSource.PLATFORM) return false
        if (!video.downloadAllowed) return false
        val url = video.downloadableUrl.ifBlank { video.streamUrl }
        if (url.isBlank()) return false
        val lower = url.lowercase()
        // Never download YouTube streams or HLS manifest playlists as raw mp4
        if (lower.contains("youtube.com") || lower.contains("youtu.be") || lower.contains("googlevideo.com")) return false
        return lower.startsWith("https://") || lower.startsWith("http://")
    }

    suspend fun startOrResumeDownload(
        video: FeedVideo,
        qualityLabel: String,
        onPersist: suspend (ActiveDownloadState) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isAllowedToDownload(video)) {
            return@withContext Result.failure(
                IllegalStateException("Only authorized Kinetiq platform videos can be downloaded offline.")
            )
        }
        val url = video.downloadableUrl.ifBlank { video.streamUrl }
        val file = getLocalFileForVideo(video.id)
        val existingBytes = if (file.exists()) file.length() else 0L

        val initialState = ActiveDownloadState(
            videoId = video.id,
            title = video.title,
            creatorName = video.creatorName,
            thumbnailUrl = video.thumbnailUrl,
            qualityLabel = qualityLabel,
            url = url,
            localPath = file.absolutePath,
            bytesDownloaded = existingBytes,
            totalBytes = _downloads.value[video.id]?.totalBytes ?: 0L,
            status = DownloadStatus.DOWNLOADING
        )
        _downloads.update { it + (video.id to initialState) }
        onPersist(initialState)

        return@withContext try {
            coroutineScope {
                val job = launch {
                    executeDownload(initialState, file, onPersist)
                }
                activeJobs[video.id] = job
                job.join()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            val paused = _downloads.value[video.id]?.copy(
                bytesDownloaded = if (file.exists()) file.length() else 0L,
                status = DownloadStatus.PAUSED
            )
            if (paused != null) {
                _downloads.update { it + (video.id to paused) }
                onPersist(paused)
            }
            throw e
        } catch (e: Exception) {
            Log.e("DownloadEngine", "Download failed for ${video.id}", e)
            val failed = initialState.copy(
                bytesDownloaded = if (file.exists()) file.length() else 0L,
                status = DownloadStatus.FAILED,
                errorMessage = e.localizedMessage ?: "Download failed"
            )
            _downloads.update { it + (video.id to failed) }
            onPersist(failed)
            Result.failure(e)
        } finally {
            activeJobs.remove(video.id)
        }
    }

    private suspend fun executeDownload(
        state: ActiveDownloadState,
        targetFile: File,
        onPersist: suspend (ActiveDownloadState) -> Unit
    ) {
        val existingLength = if (targetFile.exists()) targetFile.length() else 0L
        val reqBuilder = Request.Builder().url(state.url)
        if (existingLength > 0L) {
            reqBuilder.header("Range", "bytes=$existingLength-")
        }
        client.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful && response.code != 206) {
                throw IllegalStateException("HTTP ${response.code}: unable to download video")
            }
            val body = response.body ?: throw IllegalStateException("Empty response body")
            val isResumed = response.code == 206 && existingLength > 0L
            val contentLength = body.contentLength().coerceAtLeast(0L)
            val totalBytes = if (isResumed) existingLength + contentLength else contentLength
            var bytesReadTotal = if (isResumed) existingLength else 0L

            FileOutputStream(targetFile, isResumed).use { output ->
                val buffer = ByteArray(16 * 1024)
                val input = body.byteStream()
                var lastEmitTime = 0L
                while (true) {
                    kotlin.coroutines.coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read == -1) break
                    output.write(buffer, 0, read)
                    bytesReadTotal += read
                    val now = System.currentTimeMillis()
                    if (now - lastEmitTime > 300L) {
                        lastEmitTime = now
                        val updating = state.copy(
                            bytesDownloaded = bytesReadTotal,
                            totalBytes = totalBytes,
                            status = DownloadStatus.DOWNLOADING
                        )
                        _downloads.update { it + (state.videoId to updating) }
                    }
                }
                output.flush()
            }
            val completed = state.copy(
                bytesDownloaded = bytesReadTotal,
                totalBytes = maxOf(totalBytes, bytesReadTotal),
                status = DownloadStatus.COMPLETED
            )
            _downloads.update { it + (state.videoId to completed) }
            onPersist(completed)
        }
    }

    fun pauseDownload(videoId: String) {
        activeJobs[videoId]?.cancel()
        val file = getLocalFileForVideo(videoId)
        _downloads.update { current ->
            val item = current[videoId] ?: return@update current
            current + (videoId to item.copy(
                bytesDownloaded = if (file.exists()) file.length() else item.bytesDownloaded,
                status = DownloadStatus.PAUSED
            ))
        }
    }

    fun deleteDownload(videoId: String) {
        activeJobs[videoId]?.cancel()
        activeJobs.remove(videoId)
        val file = getLocalFileForVideo(videoId)
        if (file.exists()) file.delete()
        _downloads.update { it - videoId }
    }
}
