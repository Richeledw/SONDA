package com.ytmrs.android.downloads

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.ytmrs.android.model.Link
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import java.io.File

@Entity(tableName = "downloads")
data class DownloadedTrackEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val artistsText: String,
    val albumTitle: String?,
    val albumId: String?,
    val durationSec: Int?,
    val audioPath: String,
    val coverPath: String?,
    val sizeBytes: Long,
    val downloadedAtMs: Long,
) {
    fun toTrack(): Track {
        val artists = artistsText
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { Link(name = it, id = null) }
        val thumbs = coverPath?.takeIf { File(it).exists() }?.let { path ->
            listOf(Thumb(url = "file://$path", width = 512, height = 512))
        } ?: emptyList()
        val album = albumTitle?.takeIf { it.isNotBlank() }?.let { Link(name = it, id = albumId) }
        return Track(
            id = videoId,
            title = title,
            artists = artists,
            album = album,
            durationSec = durationSec,
            thumbs = thumbs,
        )
    }
}
