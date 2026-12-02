package com.ytmrs.android.downloads

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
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
        setForeground(createForegroundInfo(notifId, title, 0, indeterminate = true))

        val audioDir = File(applicationContext.filesDir, "downloads/audio").apply { mkdirs() }
        val coverDir = File(applicationContext.filesDir, "downloads/covers").apply { mkdirs() }
        val tempFile = File(audioDir, "$videoId.part")

        try {
            val api = YtmApi()
            val visionOs = VisionOsClient()
            val visitorData = api.visitorData()
            val stream = visionOs.audioStream(videoId, visitorData, opus = true)
            val ext = if (stream.opus) "webm" else "m4a"
            val finalFile = File(audioDir, "$videoId.$ext")

            val req = Request.Builder()
                .url(stream.url)
                .header("User-Agent", stream.userAgent)
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code} al descargar audio")
                }
                val body = resp.body ?: error("Respuesta vacía")
                val total = body.contentLength().takeIf { it > 0 } ?: stream.size
                var downloaded = 0L
                var lastNotifPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            if (isStopped) {
                                tempFile.delete()
                                return@withContext Result.failure()
                            }
                            val read = input.read(buf)
                            if (read == -1) break
                            output.write(buf, 0, read)
                            downloaded += read
                            if (total > 0) {
                                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                if (pct != lastNotifPct && (pct % 5 == 0 || pct == 100)) {
                                    lastNotifPct = pct
                                    setForeground(createForegroundInfo(notifId, title, pct, indeterminate = false))
                                }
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
        val lctx = com.ytmrs.android.theme.localizedContext(applicationContext)
        val nm = lctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Descargas de SONDA",
                NotificationManager.IMPORTANCE_LOW,
            )
            nm.createNotificationChannel(ch)
        }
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
            .setContentTitle("Descargando")
            .setContentText(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, indeterminate)
            .addAction(0, "Cancelar", cancelIntent)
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
            .setContentTitle("Error al descargar")
            .setContentText(title)
            .setAutoCancel(true)
            .addAction(0, "Reintentar", pendingRetry)
            .build()
        nm.notify(notifId, notif)
    }
}
