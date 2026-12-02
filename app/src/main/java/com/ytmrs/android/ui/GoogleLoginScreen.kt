package com.ytmrs.android.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ytmrs.android.auth.SessionStore
import com.ytmrs.android.diag.SondaLogBuffer
import com.ytmrs.android.theme.LocalYtmAccent
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.StringsEs
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts

private const val LOGIN_URL =
    "https://accounts.google.com/AccountChooser?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"
private const val MUSIC_ORIGIN = "https://music.youtube.com"
private const val YOUTUBE_ORIGIN = "https://www.youtube.com"

private fun sanitizeUrlForLog(url: String?): String {
    if (url.isNullOrBlank()) return "sin-url"
    return runCatching {
        val uri = Uri.parse(url)
        val scheme = uri.scheme ?: "https"
        val host = uri.host ?: "desconocido"
        val path = uri.path?.takeIf { it.isNotBlank() } ?: "/"
        "$scheme://$host$path"
    }.getOrDefault("url-invalida")
}

private fun packageVersion(context: Context, pkg: String): String = runCatching {
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(pkg, 0)
    }
    info.versionName ?: "desconocida"
}.getOrDefault("no-instalada")

private fun collectWebViewDiagInfo(context: Context): String {
    val wvPkg = WebView.getCurrentWebViewPackage()
    val wvName = wvPkg?.packageName ?: "desconocido"
    val wvVer = wvPkg?.versionName ?: "desconocida"
    val chromeVer = packageVersion(context, "com.android.chrome")
    val model = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}/API ${Build.VERSION.SDK_INT})"
    return "webview=$wvName@$wvVer chrome=$chromeVer model=\"$model\""
}

private fun logLoginDiagnostic(context: Context, isError: Boolean, url: String?, detail: String) {
    val msg = "LoginWebView: $detail url=${sanitizeUrlForLog(url)} ${collectWebViewDiagInfo(context)}"
    if (isError) {
        Log.w("YTM", msg)
        SondaLogBuffer.w("YTM", msg)
    } else {
        Log.i("YTM", msg)
        SondaLogBuffer.i("YTM", msg)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GoogleLoginScreen(
    sessionStore: SessionStore,
    onLoginSuccess: () -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val accent = LocalYtmAccent.current
    var loading by remember { mutableStateOf(true) }
    var completed by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var showHelp by remember { mutableStateOf(false) }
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

    DisposableEffect(Unit) {
        logLoginDiagnostic(context, isError = false, url = LOGIN_URL, detail = "init")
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
                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.login_help_btn),
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = YtmColors.TextDim,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showHelp = !showHelp }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(YtmColors.Surface.copy(alpha = 0.72f))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.login_privacy_notice),
                fontFamily = YtmFonts.Inter,
                fontSize = 11.5.sp,
                color = YtmColors.TextDim,
                lineHeight = 15.sp,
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
                                val path = runCatching { Uri.parse(url).path.orEmpty().lowercase() }.getOrDefault("")
                                if (url?.contains("accounts.google.com") == true &&
                                    (path.contains("rejected") || path.contains("denied") || path.contains("/error"))
                                ) {
                                    val msg = com.ytmrs.android.theme.localizedContext(ctx).getString(com.ytmrs.android.R.string.login_webview_rejected)
                                    logLoginDiagnostic(ctx, isError = true, url = url, detail = "page_rejected")
                                    loadError = msg
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                if (request?.isForMainFrame == true) {
                                    loading = false
                                    val desc = error?.description?.toString()?.takeIf { it.isNotBlank() }
                                        ?: com.ytmrs.android.theme.localizedContext(ctx).getString(com.ytmrs.android.R.string.err_load_code, error?.errorCode ?: -1)
                                    logLoginDiagnostic(
                                        ctx,
                                        isError = true,
                                        url = request.url?.toString(),
                                        detail = "error=\"$desc\"",
                                    )
                                    loadError = desc
                                }
                            }

                            override fun onReceivedHttpError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                errorResponse: WebResourceResponse?,
                            ) {
                                if (request?.isForMainFrame == true) {
                                    val code = errorResponse?.statusCode ?: return
                                    if (code >= 400) {
                                        loading = false
                                        val msg = com.ytmrs.android.theme.localizedContext(ctx).getString(com.ytmrs.android.R.string.login_http_error, code)
                                        logLoginDiagnostic(
                                            ctx,
                                            isError = true,
                                            url = request.url?.toString(),
                                            detail = "http=$code",
                                        )
                                        loadError = msg
                                    }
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

            if (loadError != null || showHelp) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(YtmColors.Bg)
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = if (loadError != null) androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.login_error_title) else androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.login_help_title),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = YtmColors.Text,
                        )
                        loadError?.let { msg ->
                            Text(
                                text = msg,
                                fontFamily = YtmFonts.Inter,
                                fontSize = 13.5.sp,
                                color = YtmColors.TextDim,
                            )
                        }
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.login_help_intro),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.5.sp,
                            color = YtmColors.Text,
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(YtmColors.Surface)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.login_help_step1),
                                fontFamily = YtmFonts.Inter,
                                fontSize = 13.sp,
                                color = YtmColors.TextDim,
                            )
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.login_help_step2),
                                fontFamily = YtmFonts.Inter,
                                fontSize = 13.sp,
                                color = YtmColors.TextDim,
                            )
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.login_help_step3),
                                fontFamily = YtmFonts.Inter,
                                fontSize = 13.sp,
                                color = YtmColors.TextDim,
                            )
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.login_help_step4),
                                fontFamily = YtmFonts.Inter,
                                fontSize = 13.sp,
                                color = YtmColors.TextDim,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(YtmColors.Text)
                                    .clickable {
                                        loadError = null
                                        showHelp = false
                                        loading = true
                                        webViewRef?.loadUrl(LOGIN_URL)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_retry),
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
                                    .clickable(onClick = onCancel)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_continue_guest),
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
