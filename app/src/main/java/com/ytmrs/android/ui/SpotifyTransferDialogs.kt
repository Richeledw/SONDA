package com.ytmrs.android.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.transfer.SpotifyImporter
import com.ytmrs.android.transfer.SpotifyPlaylistSummary
import com.ytmrs.android.transfer.SpotifyTransferState

@Composable
fun SpotifyTransferDialog(
    accent: Color,
    onDismiss: () -> Unit,
    onOpenLogin: () -> Unit,
) {
    val context = LocalContext.current
    val spDc by SpotifyImporter.spDc.collectAsStateWithLifecycle()
    val transferState by SpotifyImporter.state.collectAsStateWithLifecycle()
    var playlistLink by remember { mutableStateOf("") }
    var userPlaylists by remember { mutableStateOf<List<SpotifyPlaylistSummary>>(emptyList()) }
    var loadingPlaylists by remember { mutableStateOf(false) }

    LaunchedEffect(spDc) {
        if (!spDc.isNullOrBlank()) {
            loadingPlaylists = true
            userPlaylists = runCatching { SpotifyImporter.fetchUserPlaylists(context) }.getOrDefault(emptyList())
            loadingPlaylists = false
        } else {
            userPlaylists = emptyList()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF1A181F))
                .padding(18.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Transferir desde Spotify",
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = YtmColors.Text,
            )
            Text(
                text = "Pega el enlace de una lista pública (sin iniciar sesión) o elige tus favoritas y listas privadas si iniciaste sesión.",
                fontFamily = YtmFonts.Inter,
                fontSize = 12.5.sp,
                color = YtmColors.TextDim,
            )

            BasicTextField(
                value = playlistLink,
                onValueChange = { playlistLink = it },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = YtmFonts.Inter,
                    fontSize = 13.5.sp,
                    color = YtmColors.Text,
                ),
                cursorBrush = SolidColor(accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                decorationBox = { inner ->
                    if (playlistLink.isEmpty()) {
                        Text(
                            text = "https://open.spotify.com/playlist/...",
                            fontFamily = YtmFonts.Inter,
                            fontSize = 13.5.sp,
                            color = YtmColors.TextFaint,
                        )
                    }
                    inner()
                },
            )

            if (!spDc.isNullOrBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Tu biblioteca de Spotify",
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        color = YtmColors.Text,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.07f))
                            .clickable(enabled = transferState !is SpotifyTransferState.Running) {
                                SpotifyImporter.startTransfer(context, "liked")
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Canciones favoritas",
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = YtmColors.Text,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "Importar",
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = accent,
                        )
                    }
                    if (loadingPlaylists) {
                        Text(
                            text = "Cargando tus listas de Spotify…",
                            fontFamily = YtmFonts.Inter,
                            fontSize = 12.sp,
                            color = YtmColors.TextDim,
                        )
                    } else if (userPlaylists.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            userPlaylists.forEach { pl ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.05f))
                                        .clickable(enabled = transferState !is SpotifyTransferState.Running) {
                                            SpotifyImporter.startTransfer(context, pl.id)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pl.name,
                                            fontFamily = YtmFonts.Inter,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp,
                                            color = YtmColors.Text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (pl.trackCount > 0) {
                                            Text(
                                                text = "${pl.trackCount} canciones",
                                                fontFamily = YtmFonts.Inter,
                                                fontSize = 11.5.sp,
                                                color = YtmColors.TextDim,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Importar",
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = accent,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.09f))
                        .clickable { onOpenLogin() }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = "Iniciar sesión en Spotify (para favoritas y privadas)",
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.5.sp,
                        color = YtmColors.Text,
                    )
                }
            }

            when (val st = transferState) {
                is SpotifyTransferState.Running -> {
                    Text(
                        text = if (st.total > 0) {
                            "Importando ${st.playlistName}: ${st.processed}/${st.total} (${st.matched} encontradas)"
                        } else {
                            st.playlistName
                        },
                        fontFamily = YtmFonts.Inter,
                        fontSize = 12.5.sp,
                        color = accent,
                    )
                }
                is SpotifyTransferState.Completed -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Listo: ${st.matched} de ${st.total} canciones importadas en '${st.playlistName}'.",
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                            color = Color(0xFF4ADE80),
                        )
                        if (st.unmatchedTitles.isNotEmpty()) {
                            Text(
                                text = "Sin coincidencia (${st.unmatchedTitles.size}): ${st.unmatchedTitles.take(5).joinToString("; ")}" +
                                    if (st.unmatchedTitles.size > 5) "…" else "",
                                fontFamily = YtmFonts.Inter,
                                fontSize = 11.5.sp,
                                color = YtmColors.TextDim,
                            )
                        }
                    }
                }
                is SpotifyTransferState.Error -> {
                    Text(
                        text = st.message,
                        fontFamily = YtmFonts.Inter,
                        fontSize = 12.5.sp,
                        color = Color(0xFFFF6B6B),
                    )
                }
                else -> Unit
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { onDismiss() }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = "Cerrar",
                        fontFamily = YtmFonts.Inter,
                        fontSize = 13.sp,
                        color = YtmColors.TextDim,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (playlistLink.isNotBlank() && transferState !is SpotifyTransferState.Running) YtmColors.Text else Color.White.copy(alpha = 0.12f))
                        .clickable(enabled = playlistLink.isNotBlank() && transferState !is SpotifyTransferState.Running) {
                            SpotifyImporter.startTransfer(context, playlistLink)
                        }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = "Importar enlace",
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = if (playlistLink.isNotBlank() && transferState !is SpotifyTransferState.Running) YtmColors.OnText else YtmColors.TextFaint,
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SpotifyLoginDialog(
    onDismiss: () -> Unit,
) {
    var loading by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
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
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Iniciar sesión en Spotify",
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = YtmColors.Text,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Cerrar",
                    fontFamily = YtmFonts.Inter,
                    fontSize = 13.sp,
                    color = YtmColors.TextDim,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onDismiss() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            if (loading) {
                LinearProgressIndicator(
                    color = Color(0xFF1DB954),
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
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            val cm = CookieManager.getInstance()
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, true)
                            SpotifyImporter.clearSpotifyWebViewCookies()
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            @Suppress("DEPRECATION")
                            settings.databaseEnabled = true
                            settings.javaScriptCanOpenWindowsAutomatically = true
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val nextUrl = request?.url?.toString() ?: return false
                                    if (nextUrl.startsWith("https://accounts.google.com/o/oauth2") &&
                                        !nextUrl.contains("prompt=")
                                    ) {
                                        val sep = if ('?' in nextUrl) '&' else '?'
                                        view?.loadUrl("${nextUrl}${sep}prompt=select_account")
                                        return true
                                    }
                                    return !(nextUrl.startsWith("https://") || nextUrl.startsWith("http://"))
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    loading = true
                                    errorText = null
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    loading = false
                                    cm.flush()
                                    if (url?.startsWith("https://open.spotify.com") == true) {
                                        val cookies = cm.getCookie("https://open.spotify.com") ?: ""
                                        val spDcCookie = cookies.split(";")
                                            .map { it.trim() }
                                            .firstOrNull { it.startsWith("sp_dc=") }
                                            ?.removePrefix("sp_dc=")
                                        if (!spDcCookie.isNullOrBlank()) {
                                            SpotifyImporter.saveSpDc(ctx, spDcCookie)
                                            onDismiss()
                                        }
                                    }
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        loading = false
                                        errorText = error?.description?.toString()?.takeIf { it.isNotBlank() }
                                            ?: "No se pudo cargar Spotify."
                                    }
                                }
                            }
                            loadUrl("https://accounts.spotify.com/en/login?continue=https%3A%2F%2Fopen.spotify.com%2F")
                        }
                    },
                )
                errorText?.let { msg ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(YtmColors.Bg)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = msg,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 14.sp,
                            color = YtmColors.TextDim,
                        )
                        Spacer(Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(YtmColors.Text)
                                .clickable {
                                    errorText = null
                                    loading = true
                                    webViewRef?.reload()
                                }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = "Reintentar",
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = YtmColors.OnText,
                            )
                        }
                    }
                }
            }
        }
    }
}
