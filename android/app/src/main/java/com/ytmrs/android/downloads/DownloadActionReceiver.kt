package com.ytmrs.android.downloads

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ytmrs.android.model.Link
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track

class DownloadActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_RETRY = "com.ytmrs.android.ACTION_RETRY_DOWNLOAD"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_RETRY) return
        val videoId = intent.getStringExtra(DownloadWorker.KEY_VIDEO_ID) ?: return
        val title = intent.getStringExtra(DownloadWorker.KEY_TITLE) ?: videoId
        val artistsText = intent.getStringExtra(DownloadWorker.KEY_ARTISTS).orEmpty()
        val albumTitle = intent.getStringExtra(DownloadWorker.KEY_ALBUM_TITLE)
        val albumId = intent.getStringExtra(DownloadWorker.KEY_ALBUM_ID)
        val dur = intent.getIntExtra(DownloadWorker.KEY_DURATION_SEC, -1).takeIf { it >= 0 }
        val coverUrl = intent.getStringExtra(DownloadWorker.KEY_COVER_URL)

        val notifId = (videoId.hashCode() and 0x7FFFFFFF) + 1
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(notifId)

        val track = Track(
            id = videoId,
            title = title,
            artists = artistsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.map { Link(it, null) },
            album = albumTitle?.let { Link(it, albumId) },
            durationSec = dur,
            thumbs = coverUrl?.let { listOf(Thumb(it, 512, 512)) } ?: emptyList(),
        )
        DownloadManager.getInstance(context).enqueueTrack(track, wifiOnly = false)
    }
}
