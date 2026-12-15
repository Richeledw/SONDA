package com.ytmrs.android.downloads

import android.content.Context
import android.os.StatFs
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class DownloadManager private constructor(context: Context) {
    companion object {
        private const val MIN_FREE_BYTES = 64L * 1024L * 1024L
        private const val EST_BYTES_PER_TRACK = 12L * 1024L * 1024L

        @Volatile
        private var instance: DownloadManager? = null

        fun getInstance(context: Context): DownloadManager {
            return instance ?: synchronized(this) {
                instance ?: DownloadManager(context.applicationContext).also { instance = it }
            }
        }
    }

    private val appContext = context.applicationContext
    private val dao = DownloadDatabase.getInstance(appContext).downloadDao()
    private val workManager = WorkManager.getInstance(appContext)

    val downloads: Flow<List<DownloadedTrackEntity>> = dao.observeAll()
    val totalBytes: Flow<Long> = dao.observeTotalBytes()

    fun availableBytes(): Long {
        val stat = StatFs(appContext.filesDir.absolutePath)
        return stat.availableBytes
    }

    fun hasEnoughSpaceFor(trackCount: Int): Boolean {
        val needed = MIN_FREE_BYTES + trackCount.coerceAtLeast(1) * EST_BYTES_PER_TRACK
        return availableBytes() >= needed
    }

    fun enqueueTrack(track: Track, wifiOnly: Boolean): Result<Unit> {
        if (!hasEnoughSpaceFor(1)) {
            return Result.failure(IllegalStateException("Espacio insuficiente en el dispositivo"))
        }
        val coverUrl = Thumb.pick(track.thumbs, 300)?.let { Thumb.sized(it, 512) }
        val data = Data.Builder()
            .putString(DownloadWorker.KEY_VIDEO_ID, track.id)
            .putString(DownloadWorker.KEY_TITLE, track.title)
            .putString(DownloadWorker.KEY_ARTISTS, track.artistLine())
            .putString(DownloadWorker.KEY_ALBUM_TITLE, track.album?.name)
            .putString(DownloadWorker.KEY_ALBUM_ID, track.album?.id)
            .putInt(DownloadWorker.KEY_DURATION_SEC, track.durationSec ?: -1)
            .putString(DownloadWorker.KEY_COVER_URL, coverUrl)
            .build()

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .build()

        val req = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(data)
            .setConstraints(constraints)
            .addTag("download_${track.id}")
            .build()

        workManager.enqueueUniqueWork("download_${track.id}", ExistingWorkPolicy.KEEP, req)
        return Result.success(Unit)
    }

    suspend fun enqueueAll(tracks: List<Track>, wifiOnly: Boolean): Result<Int> = withContext(Dispatchers.IO) {
        val existingIds = dao.getAllOnce().map { it.videoId }.toHashSet()
        val pending = tracks.filter { it.id !in existingIds }
        if (pending.isEmpty()) return@withContext Result.success(0)
        if (!hasEnoughSpaceFor(pending.size)) {
            return@withContext Result.failure(IllegalStateException("Espacio insuficiente en el dispositivo"))
        }
        var count = 0
        for (t in pending) {
            if (enqueueTrack(t, wifiOnly).isSuccess) count++
        }
        Result.success(count)
    }

    suspend fun localAudioFile(videoId: String): File? = withContext(Dispatchers.IO) {
        val entity = dao.getById(videoId)
        if (entity != null) {
            val f = File(entity.audioPath)
            if (f.exists() && f.length() > 0L) return@withContext f
        }
        // Respaldo persistente por si cambió la ruta absoluta tras una actualización
        val audioDir = File(appContext.filesDir, "downloads/audio")
        for (ext in arrayOf("webm", "m4a")) {
            val fallback = File(audioDir, "$videoId.$ext")
            if (fallback.exists() && fallback.length() > 0L) return@withContext fallback
        }
        null
    }

    suspend fun deleteTrack(videoId: String) = withContext(Dispatchers.IO) {
        val entity = dao.getById(videoId)
        if (entity != null) {
            runCatching { File(entity.audioPath).delete() }
            entity.coverPath?.let { p -> runCatching { File(p).delete() } }
        }
        dao.deleteById(videoId)
    }

    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        workManager.cancelAllWork()
        dao.deleteAll()
        val dir = File(appContext.filesDir, "downloads")
        runCatching { dir.deleteRecursively() }
    }
}
