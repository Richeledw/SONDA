package com.ytmrs.android

import android.Manifest
import android.app.ActivityManager
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.ytmrs.android.ui.YtmApp

class MainActivity : AppCompatActivity() {
    companion object {
        @Volatile
        private var coldStartPending = true
    }

    private val resetOnboardingCounter = mutableIntStateOf(0)
    private val pendingJamCode = mutableStateOf<String?>(null)

    private fun extractJamCode(intent: Intent?): String? {
        val data = intent?.data ?: return null
        val raw = data.getQueryParameter("c") ?: data.getQueryParameter("code") ?: return null
        return com.ytmrs.android.jam.JamClient.normalizeCode(raw)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        com.ytmrs.android.network.SharedHttpClient.init(applicationContext)
        com.ytmrs.android.ui.EpisodeProgressStore.init(applicationContext)
        com.ytmrs.android.transfer.SpotifyImporter.init(applicationContext)
        val isResetOnboarding = intent?.getBooleanExtra("reset_onboarding", false) == true
        val fromMediaSession = intent?.getBooleanExtra("from_media_session", false) == true
        val isColdStart = coldStartPending
        coldStartPending = false
        if (isResetOnboarding) {
            resetOnboardingCounter.intValue++
        }
        if (isColdStart && savedInstanceState == null && !isResetOnboarding && !fromMediaSession) {
            runCatching {
                splashScreen.setOnExitAnimationListener { splashViewProvider ->
                    runCatching {
                        val icon = splashViewProvider.iconView
                        val root = splashViewProvider.view
                        val anims = mutableListOf<Animator>(
                            ObjectAnimator.ofFloat(root, View.ALPHA, 1f, 0f),
                        )
                        if (icon != null) {
                            anims.add(ObjectAnimator.ofFloat(icon, View.SCALE_X, 1f, 1.35f))
                            anims.add(ObjectAnimator.ofFloat(icon, View.SCALE_Y, 1f, 1.35f))
                            anims.add(ObjectAnimator.ofFloat(icon, View.ALPHA, 1f, 0f))
                        }
                        AnimatorSet().apply {
                            playTogether(anims)
                            duration = 340L
                            interpolator = DecelerateInterpolator()
                            addListener(object : AnimatorListenerAdapter() {
                                override fun onAnimationEnd(animation: Animator) {
                                    runCatching { splashViewProvider.remove() }
                                }

                                override fun onAnimationCancel(animation: Animator) {
                                    runCatching { splashViewProvider.remove() }
                                }
                            })
                            start()
                        }
                    }.onFailure {
                        runCatching { splashViewProvider.remove() }
                    }
                }
            }
        }
        logHistoricalExitReasons()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        extractJamCode(intent)?.let { pendingJamCode.value = it }
        setContent {
            YtmApp(
                resetOnboardingTrigger = resetOnboardingCounter.intValue,
                incomingJamCode = pendingJamCode.value,
                onConsumeJamCode = { pendingJamCode.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("reset_onboarding", false)) {
            resetOnboardingCounter.intValue++
        }
        extractJamCode(intent)?.let { pendingJamCode.value = it }
    }

    private fun logHistoricalExitReasons() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            val reasons = am.getHistoricalProcessExitReasons(packageName, 0, 5)
            if (reasons.isEmpty()) {
                Log.d("YTM", "ExitReasons: sin registros previos")
            } else {
                reasons.forEach { info ->
                    Log.w(
                        "YTM",
                        "ExitReason: reason=${info.reason} (${info.description}) " +
                            "status=${info.status} importance=${info.importance} " +
                            "rss=${info.rss}KB pss=${info.pss}KB time=${info.timestamp}",
                    )
                }
            }
        }
    }
}
