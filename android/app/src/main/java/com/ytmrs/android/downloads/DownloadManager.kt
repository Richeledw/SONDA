package com.ytmrs.android.downloads

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.util.Log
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

sealed interface DeleteDownloadResult {
    data object Deleted : DeleteDownloadResult
    data class RequiresApproval(
        val intentSender: IntentSender,
        val pendingVideoIds: List<String>,
    ) : DeleteDownloadResult
    data class Failed(val message: String) : DeleteDownloadResult
}

class DownloadManager private constructor(context: Context) {
    companion object {
        private const val TAG = "YTM"
        private const val MIN_FREE_BYTES = 64L * 1024L * 1024L
        private const val EST_BYTES_PER_TRACK = 12L * 1024L * 1024L
        private val VIDEO_ID_REGEX = Regex("""\[([A-Za-z0-9_-]{6,20})\]\.[^.]+$""")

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

    suspend fun localAudioUri(videoId: String): Uri? = withContext(Dispatchers.IO) {
        val entity = dao.getById(videoId)
        if (entity != null) {
            if (entity.audioPath.startsWith("content://")) {
                val uri = Uri.parse(entity.audioPath)
                if (isUriReadable(uri)) return@withContext uri
            } else {
                val f = File(entity.audioPath)
                if (f.exists() && f.length() > 0L) return@withContext Uri.fromFile(f)
            }
        }
        val audioDir = File(appContext.filesDir, "downloads/audio")
        for (ext in arrayOf("m4a", "webm")) {
            val fallback = File(audioDir, "$videoId.$ext")
            if (fallback.exists() && fallback.length() > 0L) return@withContext Uri.fromFile(fallback)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            findPublicUriForTrack(videoId, entity?.title, entity?.artistsText)
        } else {
            null
        }
    }

    suspend fun reconcileWithMediaStore() = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext
        val resolver = appContext.contentResolver
        val coverDir = File(appContext.filesDir, "downloads/covers").apply { mkdirs() }

        val existing = dao.getAllOnce()
        val byUri = HashMap<String, DownloadedTrackEntity>()
        val byVideoId = HashMap<String, DownloadedTrackEntity>()
        val existingLegacyNames = HashSet<String>()
        for (e in existing) {
            byVideoId[e.videoId] = e
            if (e.audioPath.startsWith("content://")) {
                byUri[e.audioPath] = e
            }
            val legacyBase = listOf(e.title, e.artistsText)
                .filter { it.isNotBlank() }
                .joinToString(" - ")
                .replace(Regex("""[\\/:*?"<>|]"""), "_")
                .take(100)
            if (legacyBase.isNotBlank()) existingLegacyNames.add(legacyBase)
        }

        // 1. Limpiar registros cuyo archivo ya no existe en disco ni en MediaStore
        for (e in existing) {
            val alive = if (e.audioPath.startsWith("content://")) {
                isUriReadable(Uri.parse(e.audioPath))
            } else {
                File(e.audioPath).let { it.exists() && it.length() > 0L }
            }
            if (!alive) {
                dao.deleteById(e.videoId)
                byVideoId.remove(e.videoId)
                byUri.remove(e.audioPath)
            }
        }

        // 2. Reimportar pistas desde Music/SONDA/ (recuperación tras reinstalar o limpiar datos)
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
        )
        val selection = "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf("%${Environment.DIRECTORY_MUSIC}/SONDA%")
        runCatching {
            resolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId)
                    val uriStr = uri.toString()
                    if (byUri.containsKey(uriStr)) continue

                    val displayName = cursor.getString(nameCol).orEmpty()
                    val parsedVideoId = VIDEO_ID_REGEX.find(displayName)?.groupValues?.getOrNull(1)
                    if (parsedVideoId == null && existingLegacyNames.contains(displayName.substringBeforeLast('.'))) {
                        continue
                    }
                    val videoId = parsedVideoId ?: "local_$mediaId"
                    if (byVideoId.containsKey(videoId)) continue

                    val rawTitle = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.').replace(Regex("""\s*\[[A-Za-z0-9_-]{6,20}\]$"""), "")
                    val rawArtist = cursor.getString(artistCol)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        .orEmpty()
                    val rawAlbum = cursor.getString(albumCol)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    val durationSec = (cursor.getLong(durCol) / 1000L).toInt().takeIf { it > 0 }
                    val sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    val dateAddedMs = cursor.getLong(dateCol).let { if (it > 0L) it * 1000L else System.currentTimeMillis() }

                    val coverFile = File(coverDir, "$videoId.jpg")
                    val coverPath = if (coverFile.exists() && coverFile.length() > 0L) {
                        coverFile.absolutePath
                    } else {
                        extractEmbeddedCover(uri, coverFile)
                    }

                    val entity = DownloadedTrackEntity(
                        videoId = videoId,
                        title = rawTitle,
                        artistsText = rawArtist,
                        albumTitle = rawAlbum,
                        albumId = null,
                        durationSec = durationSec,
                        audioPath = uriStr,
                        coverPath = coverPath,
                        sizeBytes = sizeBytes,
                        downloadedAtMs = dateAddedMs,
                    )
                    dao.upsert(entity)
                    byVideoId[videoId] = entity
                }
            }
        }.onFailure { e ->
            Log.w(TAG, "Error reconciliando descargas con MediaStore: ${e.message}")
        }
    }

    suspend fun deleteTrack(videoId: String): DeleteDownloadResult = withContext(Dispatchers.IO) {
        val entity = dao.getById(videoId)
        val uris = collectPublicUris(listOfNotNull(entity), listOf(videoId))
        val res = deleteMediaStoreUris(uris, listOf(videoId))
        if (res is DeleteDownloadResult.Deleted) {
            cleanupLocalArtifacts(videoId, entity)
            dao.deleteById(videoId)
        }
        res
    }

    suspend fun deleteAll(): DeleteDownloadResult = withContext(Dispatchers.IO) {
        workManager.cancelAllWork()
        val all = dao.getAllOnce()
        val videoIds = all.map { it.videoId }
        val uris = collectPublicUris(all, videoIds) + queryAllSondaPublicUris()
        val distinctUris = uris.distinct()
        val res = deleteMediaStoreUris(distinctUris, videoIds)
        if (res is DeleteDownloadResult.Deleted) {
            dao.deleteAll()
            runCatching { File(appContext.filesDir, "downloads").deleteRecursively() }
        }
        res
    }

    suspend fun finishPendingDeletes(videoIds: List<String>) = withContext(Dispatchers.IO) {
        for (id in videoIds) {
            val entity = dao.getById(id)
            cleanupLocalArtifacts(id, entity)
            dao.deleteById(id)
        }
    }

    private fun cleanupLocalArtifacts(videoId: String, entity: DownloadedTrackEntity?) {
        if (entity != null && !entity.audioPath.startsWith("content://")) {
            runCatching { File(entity.audioPath).delete() }
        }
        val audioDir = File(appContext.filesDir, "downloads/audio")
        for (ext in arrayOf("m4a", "webm")) {
            runCatching { File(audioDir, "$videoId.$ext").delete() }
        }
        entity?.coverPath?.let { p -> runCatching { File(p).delete() } }
        runCatching { File(appContext.filesDir, "downloads/covers/$videoId.jpg").delete() }
    }

    private fun isUriReadable(uri: Uri): Boolean = runCatching {
        appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            afd.length != 0L
        } ?: false
    }.getOrDefault(false)

    private fun extractEmbeddedCover(uri: Uri, destFile: File): String? = runCatching {
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(appContext, uri)
            val art = mmr.embeddedPicture ?: return@runCatching null
            if (art.isEmpty()) return@runCatching null
            destFile.writeBytes(art)
            destFile.absolutePath
        } finally {
            runCatching { mmr.release() }
        }
    }.getOrNull()

    private fun findPublicUriForTrack(videoId: String, title: String?, artists: String?): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return collectPublicUris(
            entities = if (title != null) {
                listOf(
                    DownloadedTrackEntity(
                        videoId = videoId,
                        title = title,
                        artistsText = artists.orEmpty(),
                        albumTitle = null,
                        albumId = null,
                        durationSec = null,
                        audioPath = "",
                        coverPath = null,
                        sizeBytes = 0L,
                        downloadedAtMs = 0L,
                    ),
                )
            } else {
                emptyList()
            },
            videoIds = listOf(videoId),
        ).firstOrNull()
    }

    private fun collectPublicUris(
        entities: List<DownloadedTrackEntity>,
        videoIds: List<String>,
    ): List<Uri> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptyList()
        val result = LinkedHashSet<Uri>()
        for (e in entities) {
            if (e.audioPath.startsWith("content://")) {
                result.add(Uri.parse(e.audioPath))
            }
        }
        val resolver = appContext.contentResolver
        val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DISPLAY_NAME)
        val selection = "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?"
        val args = arrayOf("%${Environment.DIRECTORY_MUSIC}/SONDA%")
        val legacyNames = entities.mapNotNull { e ->
            listOf(e.title, e.artistsText)
                .filter { it.isNotBlank() }
                .joinToString(" - ")
                .replace(Regex("""[\\/:*?"<>|]"""), "_")
                .take(100)
                .takeIf { it.isNotBlank() }
        }.toSet()

        runCatching {
            resolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                null,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameCol).orEmpty()
                    val base = name.substringBeforeLast('.')
                    val matchesId = videoIds.any { id -> name.contains("[$id]") }
                    val matchesLegacy = legacyNames.any { legacy -> base == legacy }
                    if (matchesId || matchesLegacy) {
                        result.add(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cursor.getLong(idCol)))
                    }
                }
            }
        }
        return result.toList()
    }

    private fun queryAllSondaPublicUris(): List<Uri> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptyList()
        val resolver = appContext.contentResolver
        val uris = mutableListOf<Uri>()
        runCatching {
            resolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Audio.Media._ID),
                "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?",
                arrayOf("%${Environment.DIRECTORY_MUSIC}/SONDA%"),
                null,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                while (cursor.moveToNext()) {
                    uris.add(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cursor.getLong(idCol)))
                }
            }
        }
        return uris
    }

    private fun deleteMediaStoreUris(
        uris: List<Uri>,
        videoIds: List<String>,
    ): DeleteDownloadResult {
        if (uris.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return DeleteDownloadResult.Deleted
        }
        val resolver = appContext.contentResolver
        val needsApproval = mutableListOf<Uri>()
        var lastError: String? = null

        for (uri in uris) {
            try {
                val deleted = resolver.delete(uri, null, null)
                if (deleted <= 0 && isUriReadable(uri)) {
                    needsApproval.add(uri)
                }
            } catch (sec: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    needsApproval.add(uri)
                } else if (sec is RecoverableSecurityException) {
                    return DeleteDownloadResult.RequiresApproval(
                        intentSender = sec.userAction.actionIntent.intentSender,
                        pendingVideoIds = videoIds,
                    )
                } else {
                    lastError = sec.message ?: "Sin permiso para eliminar archivo en Music/SONDA/"
                }
            } catch (e: Exception) {
                lastError = e.message ?: "Error al eliminar archivo en Music/SONDA/"
            }
        }

        if (needsApproval.isNotEmpty()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pi = MediaStore.createDeleteRequest(resolver, needsApproval)
                return DeleteDownloadResult.RequiresApproval(
                    intentSender = pi.intentSender,
                    pendingVideoIds = videoIds,
                )
            }
            return DeleteDownloadResult.Failed(lastError ?: "No se pudo eliminar el archivo de Music/SONDA/")
        }

        if (lastError != null) {
            return DeleteDownloadResult.Failed(lastError)
        }
        return DeleteDownloadResult.Deleted
    }
}
