package com.ytmrs.android.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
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
    var loadError by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun tryCaptureSession(url: String?) {
        if (completed || url == null) return
        if (!url.startsWith(MUSIC_ORIGIN) && !url.startsWith(YOUTUBE_ORIGIN)) return

        val cm = CookieManager.getInstance()
        cm.flush()
        val musicCookies = cm.getCookie(MUSIC_ORIGIN)
        val ytCookies = cm.getCookie(YOUTUBE_ORIGIN)
        val merged = SessionStore.mergeCookies(ytCookies, musicCookies)
        if (SessionStore.hasAuthCookie(merged)) {
            completed = true
            sessionStore.saveSession(merged)
            onLoginSuccess()
        }
    }

    fun resetCookiesAndReload() {
        loadError = null
        loading = true
        val cm = CookieManager.getInstance()
        cm.removeAllCookies {
            cm.flush()
            webViewRef?.apply {
                clearCache(true)
                clearHistory()
                loadUrl(LOGIN_URL)
            }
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
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Reiniciar",
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = YtmColors.TextDim,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { resetCookiesAndReload() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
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
                        webViewRef = this
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.userAgentString = settings.userAgentString
                            .replace("; wv)", ")")
                            .replace(Regex("Version/[0-9.]+ "), "")

                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                loading = true
                                loadError = null
                                tryCaptureSession(url)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                loading = false
                                CookieManager.getInstance().flush()
                                tryCaptureSession(url)
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                if (request?.isForMainFrame == true) {
                                    loading = false
                                    loadError = error?.description?.toString()
                                        ?.takeIf { it.isNotBlank() }
                                        ?: "No se pudo completar la verificación de inicio de sesión."
                                }
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val nextUrl = request?.url?.toString() ?: return false
                                tryCaptureSession(nextUrl)
                                return !(nextUrl.startsWith("https://") || nextUrl.startsWith("http://"))
                            }
                        }
                        loadUrl(LOGIN_URL)
                    }
                },
            )

            loadError?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(YtmColors.Bg)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "No se pudo iniciar sesión",
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = YtmColors.Text,
                        )
                        Text(
                            text = msg,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 13.5.sp,
                            color = YtmColors.TextDim,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(YtmColors.Text)
                                    .clickable {
                                        loadError = null
                                        loading = true
                                        webViewRef?.reload()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "Reintentar",
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
                                    color = YtmColors.OnText,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .clickable { resetCookiesAndReload() }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "Limpiar cookies",
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.5.sp,
                                    color = YtmColors.Text,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
