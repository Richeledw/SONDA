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

/**
 * Convierte errores técnicos de red o HTTP en mensajes amigables para el usuario.
 */
fun friendlyErrorMessage(error: Throwable?, fallback: String = "No se pudo cargar el contenido. Inténtalo de nuevo."): String {
    if (error == null) return fallback
    return when (error) {
        is UnknownHostException,
        is ConnectException,
        -> "Sin conexión a internet. Revisa tu Wi-Fi o datos móviles."
        is SocketTimeoutException -> "La conexión tardó demasiado. Inténtalo de nuevo."
        is SSLException -> "No se pudo establecer una conexión segura."
        else -> friendlyErrorText(error.message, fallback)
    }
}

fun friendlyErrorText(raw: String?, fallback: String = "No se pudo cargar el contenido. Inténtalo de nuevo."): String {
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
            "Sin conexión a internet. Revisa tu Wi-Fi o datos móviles."
        "timeout" in lower || "timed out" in lower ->
            "La conexión tardó demasiado. Inténtalo de nuevo."
        "http 401" in lower || "http 403" in lower ->
            "Tu sesión expiró o no tienes permiso para ver este contenido."
        "http 404" in lower ->
            "No se encontró el contenido solicitado."
        "http 5" in lower ->
            "El servicio no está disponible en este momento. Intenta más tarde."
        "ssl" in lower || "handshake" in lower || "cert" in lower ->
            "No se pudo establecer una conexión segura."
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
