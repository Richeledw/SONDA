package com.ytmrs.android.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ytmrs.android.auth.SessionStore
import com.ytmrs.android.theme.LocalYtmAccent
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.StringsEs
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts

private const val LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"
private const val MUSIC_ORIGIN = "https://music.youtube.com"
private const val YOUTUBE_ORIGIN = "https://www.youtube.com"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GoogleLoginScreen(
    sessionStore: SessionStore,
    onLoginSuccess: () -> Unit,
    onCancel: () -> Unit,
) {
    val accent = LocalYtmAccent.current
    var loading by remember { mutableStateOf(true) }
    var completed by remember { mutableStateOf(false) }

    fun tryCaptureSession(url: String?) {
        if (completed || url == null) return
        if (!url.startsWith(MUSIC_ORIGIN)) return

        val cm = CookieManager.getInstance()
        val musicCookies = cm.getCookie(MUSIC_ORIGIN)
        val ytCookies = cm.getCookie(YOUTUBE_ORIGIN)
        val merged = SessionStore.mergeCookies(ytCookies, musicCookies)
        if (SessionStore.hasAuthCookie(merged)) {
            completed = true
            sessionStore.saveSession(merged)
            onLoginSuccess()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // No dejamos cookies en memoria sin cifrar fuera del WebView
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(YtmColors.Bg)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(YtmColors.Surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                LucideIcon(glyph = Lucide.CHEVRON_LEFT, size = 18.sp, tint = YtmColors.Text)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = StringsEs.SIGN_IN_GOOGLE,
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                color = YtmColors.Text,
            )
        }

        if (loading) {
            LinearProgressIndicator(
                color = accent,
                trackColor = Color.White.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                loading = true
                                tryCaptureSession(url)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                loading = false
                                CookieManager.getInstance().flush()
                                tryCaptureSession(url)
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                tryCaptureSession(request?.url?.toString())
                                return false
                            }
                        }
                        loadUrl(LOGIN_URL)
                    }
                },
            )
        }
    }
}
