package com.ytmrs.android.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

private var appContextRef: Context? = null

fun initNetworkStrings(context: Context) {
    appContextRef = context.applicationContext
}

private fun netStr(resId: Int, defaultEn: String): String =
    appContextRef?.let { com.ytmrs.android.theme.localizedContext(it).getString(resId) } ?: defaultEn

fun appString(resId: Int, vararg args: Any): String =
    appContextRef?.let { ctx ->
        val lc = com.ytmrs.android.theme.localizedContext(ctx)
        if (args.isEmpty()) lc.getString(resId) else lc.getString(resId, *args)
    }.orEmpty()

/**
 * Convierte errores técnicos de red o HTTP en mensajes amigables para el usuario.
 */
fun friendlyErrorMessage(
    error: Throwable?,
    fallback: String = netStr(com.ytmrs.android.R.string.err_generic, "Couldn't load content. Please try again."),
): String {
    if (error == null) return fallback
    return when (error) {
        is UnknownHostException,
        is ConnectException,
        -> netStr(com.ytmrs.android.R.string.err_no_internet, "No internet connection. Check your Wi-Fi or mobile data.")
        is SocketTimeoutException -> netStr(com.ytmrs.android.R.string.err_timeout, "Connection timed out. Please try again.")
        is SSLException -> netStr(com.ytmrs.android.R.string.err_ssl, "Could not establish a secure connection.")
        else -> friendlyErrorText(error.message, fallback)
    }
}

fun friendlyErrorText(
    raw: String?,
    fallback: String = netStr(com.ytmrs.android.R.string.err_generic, "Couldn't load content. Please try again."),
): String {
    val msg = raw?.trim().orEmpty()
    if (msg.isEmpty()) return fallback
    val lower = msg.lowercase()
    return when {
        "unable to resolve host" in lower ||
            "no address associated with hostname" in lower ||
            "failed to connect" in lower ||
            "network is unreachable" in lower ||
            "software caused connection abort" in lower ||
            "connection reset" in lower ||
            "enetunreach" in lower ||
            "econnrefused" in lower ->
            netStr(com.ytmrs.android.R.string.err_no_internet, "No internet connection. Check your Wi-Fi or mobile data.")
        "timeout" in lower || "timed out" in lower ->
            netStr(com.ytmrs.android.R.string.err_timeout, "Connection timed out. Please try again.")
        "http 401" in lower || "http 403" in lower ->
            netStr(com.ytmrs.android.R.string.err_session, "Your session expired or you don't have permission to view this content.")
        "http 404" in lower ->
            netStr(com.ytmrs.android.R.string.err_not_found, "Requested content was not found.")
        "http 5" in lower ->
            netStr(com.ytmrs.android.R.string.err_unavailable, "The service is currently unavailable. Try again later.")
        "ssl" in lower || "handshake" in lower || "cert" in lower ->
            netStr(com.ytmrs.android.R.string.err_ssl, "Could not establish a secure connection.")
        "youtube" in lower || "sin conexión" in lower || "no se pudo" in lower || "inténtalo" in lower ->
            msg
        else -> fallback
    }
}

private fun Context.checkHasValidatedInternet(): Boolean {
    val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

@Composable
fun rememberIsOnline(): State<Boolean> {
    val context = LocalContext.current.applicationContext
    val onlineState = remember { mutableStateOf(context.checkHasValidatedInternet()) }

    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            onlineState.value = true
            return@DisposableEffect onDispose {}
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                onlineState.value = context.checkHasValidatedInternet()
            }

            override fun onLost(network: Network) {
                onlineState.value = context.checkHasValidatedInternet()
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                onlineState.value = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching {
            cm.registerNetworkCallback(request, callback)
        }
        onlineState.value = context.checkHasValidatedInternet()

        onDispose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }

    return onlineState
}
