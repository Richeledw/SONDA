package com.ytmrs.android.tv

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.ytmrs.android.network.SharedHttpClient
import com.ytmrs.android.playback.PlayerController
import com.ytmrs.android.theme.YtmTheme
import com.ytmrs.android.theme.syncNotificationChannels

/**
 * Actividad dedicada para Android TV / Google TV (`LEANBACK_LAUNCHER`).
 * Comparte el motor de reproducción, InnerTube, caché y letras con la app móvil,
 * con interfaz 10-foot navegable por control remoto D-pad.
 */
class TvActivity : AppCompatActivity() {

    private val playerController: PlayerController by lazy {
        PlayerController.getInstance(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SharedHttpClient.init(applicationContext)
        syncNotificationChannels(applicationContext)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            YtmTheme {
                TvApp()
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                playerController.togglePlayPause()
                true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY -> {
                if (!playerController.state.value.isPlaying) playerController.togglePlayPause()
                true
            }
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                if (playerController.state.value.isPlaying) playerController.togglePlayPause()
                true
            }
            KeyEvent.KEYCODE_MEDIA_NEXT -> {
                playerController.next()
                true
            }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                playerController.previous()
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }
}
