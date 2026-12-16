package com.ytmrs.android.downloads

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ytmrs.android.R
import com.ytmrs.android.network.VisionOsClient
import com.ytmrs.android.network.YtmApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class DownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    companion object {
        const val CHANNEL_ID = "sonda_downloads"
        const val KEY_VIDEO_ID = "video_id"
        const val KEY_TITLE = "title"
        const val KEY_ARTISTS = "artists"
        const val KEY_ALBUM_TITLE = "album_title"
        const val KEY_ALBUM_ID = "album_id"
        const val KEY_DURATION_SEC = "duration_sec"
        const val KEY_COVER_URL = "cover_url"
        private const val TAG = "YTM"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val videoId = inputData.getString(KEY_VIDEO_ID)?.takeIf { it.isNotBlank() } ?: return@withContext Result.failure()
        val title = inputData.getString(KEY_TITLE) ?: videoId
        val artists = inputData.getString(KEY_ARTISTS).orEmpty()
        val albumTitle = inputData.getString(KEY_ALBUM_TITLE)
        val albumId = inputData.getString(KEY_ALBUM_ID)
        val durationSec = inputData.getInt(KEY_DURATION_SEC, -1).takeIf { it >= 0 }
        val coverUrl = inputData.getString(KEY_COVER_URL)

        ensureChannel()
        val notifId = videoId.hashCode() and 0x7FFFFFFF
        runCatching { setForeground(createForegroundInfo(notifId, title, 0, indeterminate = true)) }

        val audioDir = File(applicationContext.filesDir, "downloads/audio").apply { mkdirs() }
        val coverDir = File(applicationContext.filesDir, "downloads/covers").apply { mkdirs() }
        val tempFile = File(audioDir, "$videoId.part")

        try {
            val api = YtmApi()
            val visionOs = VisionOsClient()
            val visitorData = api.visitorData()
            // Preferir AAC (.m4a / MPEG-4 audio) por compatibilidad universal con MediaStore y reproductores;
            // si no existe AAC, usar Opus (.webm).
            val stream = runCatching { visionOs.audioStream(videoId, visitorData, opus = false) }
                .getOrElse { visionOs.audioStream(videoId, visitorData, opus = true) }
            val ext = if (stream.opus) "webm" else "m4a"
            val finalFile = File(audioDir, "$videoId.$ext")

            val total = stream.size
            var downloaded = 0L
            var lastNotifPct = -1

            if (tempFile.exists()) tempFile.delete()
            FileOutputStream(tempFile).use { output ->
                val chunkBytes = 512L * 1024L
                if (total > 0L) {
                    var offset = 0L
                    while (offset < total) {
                        if (isStopped) {
                            tempFile.delete()
                            return@withContext Result.failure()
                        }
                        val end = (offset + chunkBytes - 1L).coerceAtMost(total - 1L)
                        val req = Request.Builder()
                            .url(stream.url)
                            .header("User-Agent", stream.userAgent)
                            .header("Range", "bytes=$offset-$end")
                            .build()
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful && resp.code != 206) {
                                error("HTTP ${resp.code} al descargar audio")
                            }
                            val body = resp.body ?: error("Respuesta vacía")
                            val buf = ByteArray(16 * 1024)
                            body.byteStream().use { input ->
                                while (true) {
                                    if (isStopped) {
                                        tempFile.delete()
                                        return@withContext Result.failure()
                                    }
                                    val read = input.read(buf)
                                    if (read == -1) break
                                    output.write(buf, 0, read)
                                    downloaded += read
                                }
                            }
                        }
                        offset = end + 1L
                        val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                        if (pct != lastNotifPct && (pct % 5 == 0 || pct == 100)) {
                            lastNotifPct = pct
                            runCatching { setForeground(createForegroundInfo(notifId, title, pct, indeterminate = false)) }
                        }
                    }
                } else {
                    val req = Request.Builder()
                        .url(stream.url)
                        .header("User-Agent", stream.userAgent)
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code} al descargar audio")
                        val body = resp.body ?: error("Respuesta vacía")
                        val buf = ByteArray(16 * 1024)
                        body.byteStream().use { input ->
                            while (true) {
                                if (isStopped) {
                                    tempFile.delete()
                                    return@withContext Result.failure()
                                }
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                downloaded += read
                            }
                        }
                    }
                }
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            var savedCoverPath: String? = null
            if (!coverUrl.isNullOrBlank()) {
                runCatching {
                    val coverFile = File(coverDir, "$videoId.jpg")
                    client.newCall(Request.Builder().url(coverUrl).build()).execute().use { cResp ->
                        if (cResp.isSuccessful) {
                            cResp.body?.byteStream()?.use { inp ->
                                FileOutputStream(coverFile).use { out -> inp.copyTo(out) }
                            }
                            if (coverFile.exists() && coverFile.length() > 0) {
                                savedCoverPath = coverFile.absolutePath
                            }
                        }
                    }
                }
            }

            val totalBytes = finalFile.length() + (savedCoverPath?.let { File(it).length() } ?: 0L)
            val entity = DownloadedTrackEntity(
                videoId = videoId,
                title = title,
                artistsText = artists,
                albumTitle = albumTitle,
                albumId = albumId,
                durationSec = durationSec,
                audioPath = finalFile.absolutePath,
                coverPath = savedCoverPath,
                sizeBytes = totalBytes,
                downloadedAtMs = System.currentTimeMillis(),
            )
            DownloadDatabase.getInstance(applicationContext).downloadDao().upsert(entity)
            runCatching { exportToPublicMusicFolder(finalFile, title, artists, albumTitle, ext) }
            Log.d(TAG, "Descarga completada: $title ($videoId, ${totalBytes / 1024} KB)")
            Result.success()
        } catch (e: Exception) {
            tempFile.delete()
            Log.w(TAG, "Descarga falló para $videoId: ${e.message}")
            showRetryNotification(notifId + 1, videoId, title, artists, albumTitle, albumId, durationSec, coverUrl)
            Result.failure()
        }
    }

    private fun ensureChannel() {
        com.ytmrs.android.theme.syncNotificationChannels(applicationContext)
    }

    private fun createForegroundInfo(
        notifId: Int,
        title: String,
        progress: Int,
        indeterminate: Boolean,
    ): ForegroundInfo {
        val lctx = com.ytmrs.android.theme.localizedContext(applicationContext)
        val cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val notif = NotificationCompat.Builder(lctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_sonda)
            .setContentTitle(lctx.getString(R.string.dl_downloading))
            .setContentText(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, indeterminate)
            .addAction(0, lctx.getString(R.string.action_cancel), cancelIntent)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notifId, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notifId, notif)
        }
    }

    private fun showRetryNotification(
        notifId: Int,
        videoId: String,
        title: String,
        artists: String,
        albumTitle: String?,
        albumId: String?,
        durationSec: Int?,
        coverUrl: String?,
    ) {
        val retryIntent = Intent(applicationContext, DownloadActionReceiver::class.java).apply {
            action = DownloadActionReceiver.ACTION_RETRY
            putExtra(KEY_VIDEO_ID, videoId)
            putExtra(KEY_TITLE, title)
            putExtra(KEY_ARTISTS, artists)
            putExtra(KEY_ALBUM_TITLE, albumTitle)
            putExtra(KEY_ALBUM_ID, albumId)
            putExtra(KEY_DURATION_SEC, durationSec ?: -1)
            putExtra(KEY_COVER_URL, coverUrl)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingRetry = PendingIntent.getBroadcast(applicationContext, notifId, retryIntent, flags)

        val lctx = com.ytmrs.android.theme.localizedContext(applicationContext)
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(lctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_sonda)
            .setContentTitle(lctx.getString(R.string.dl_error))
            .setContentText(title)
            .setAutoCancel(true)
            .addAction(0, lctx.getString(R.string.action_retry), pendingRetry)
            .build()
        nm.notify(notifId, notif)
    }

    private fun exportToPublicMusicFolder(
        sourceFile: File,
        title: String,
        artists: String,
        albumTitle: String?,
        ext: String,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !sourceFile.exists() || sourceFile.length() <= 0L) {
            return
        }
        val resolver = applicationContext.contentResolver
        val baseName = listOf(title, artists)
            .filter { it.isNotBlank() }
            .joinToString(" - ")
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
            .take(100)
            .ifBlank { sourceFile.nameWithoutExtension }
        val displayName = "$baseName.$ext"
        val relativePath = "${Environment.DIRECTORY_MUSIC}/SONDA/"
        val mimeType = if (ext == "webm") "audio/webm" else "audio/mp4"

        // Evitar duplicados si ya existe en Music/SONDA/
        val projection = arrayOf(MediaStore.Audio.Media._ID)
        val selection = "${MediaStore.Audio.Media.DISPLAY_NAME}=? AND ${MediaStore.Audio.Media.RELATIVE_PATH}=?"
        resolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            arrayOf(displayName, relativePath),
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) return
        }

        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.TITLE, title)
            if (artists.isNotBlank()) put(MediaStore.Audio.Media.ARTIST, artists)
            if (!albumTitle.isNullOrBlank()) put(MediaStore.Audio.Media.ALBUM, albumTitle)
            put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
            put(MediaStore.Audio.Media.RELATIVE_PATH, relativePath)
            put(MediaStore.Audio.Media.IS_MUSIC, 1)
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return
        try {
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { inp -> inp.copyTo(out) }
            }
            val done = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }
}
