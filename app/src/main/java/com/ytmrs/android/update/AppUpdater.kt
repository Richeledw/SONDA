package com.ytmrs.android.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import com.ytmrs.android.MainActivity
import com.ytmrs.android.R
import com.ytmrs.android.network.SharedHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val releaseNotes: String,
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val release: AppReleaseInfo) : UpdateUiState
    data class Downloading(val release: AppReleaseInfo, val progress: Float) : UpdateUiState
    data object Installing : UpdateUiState
    data object NeedsPermission : UpdateUiState
    data class ReadyToLaunch(val message: String) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

/**
 * Actualizador integrado de SONDA usando GitHub Releases + PackageInstaller
 * con limpieza del APK temporal y relanzamiento limpio tras instalar.
 */
object AppUpdater {
    private const val TAG = "YTM"
    private const val LATEST_RELEASE_URL = "https://api.github.com/repos/Richeledw/SONDA/releases/latest"
    private const val UPDATES_DIR = "updates"
    private const val APK_FILE = "sonda-update.apk"
    const val CHANNEL_UPDATE = "sonda_updates"

    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    fun currentVersionName(context: Context): String {
        return runCatching {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName ?: "0.0.0"
        }.getOrDefault("0.0.0")
    }

    suspend fun checkForUpdate(context: Context) {
        _state.value = UpdateUiState.Checking
        val current = currentVersionName(context)
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(LATEST_RELEASE_URL)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "SONDA-Android/$current")
                    .build()
                SharedHttpClient.client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body?.string() ?: error("Respuesta vacía")
                    val json = JSONObject(body)
                    val tag = json.optString("tag_name")
                    val ver = tag.removePrefix("v")
                    val assets = json.optJSONArray("assets")
                    var apkUrl: String? = null
                    var apkSize = 0L
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.optString("browser_download_url")
                                apkSize = asset.optLong("size", 0L)
                                break
                            }
                        }
                    }
                    val url = apkUrl?.takeIf { it.isNotBlank() } ?: error("No se encontró APK en la release")
                    AppReleaseInfo(
                        tagName = tag,
                        versionName = ver,
                        apkUrl = url,
                        apkSizeBytes = apkSize,
                        releaseNotes = json.optString("body"),
                    )
                }
            }
        }
        result.onSuccess { rel ->
            if (isNewerVersion(rel.versionName, current)) {
                _state.value = UpdateUiState.Available(rel)
            } else {
                _state.value = UpdateUiState.UpToDate
            }
        }.onFailure { err ->
            Log.w(TAG, "Error buscando actualización: ${err.message}")
            _state.value = UpdateUiState.Error("No se pudo comprobar actualizaciones: ${err.message}")
        }
    }

    suspend fun downloadAndInstall(context: Context, release: AppReleaseInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            _state.value = UpdateUiState.NeedsPermission
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
            return
        }

        val apkFile = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
            val outFile = File(dir, APK_FILE)
            _state.value = UpdateUiState.Downloading(release, 0f)
            val req = Request.Builder()
                .url(release.apkUrl)
                .header("User-Agent", "SONDA-Android/${currentVersionName(context)}")
                .build()
            SharedHttpClient.client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Error descargando APK: HTTP ${resp.code}")
                val body = resp.body ?: error("APK vacío")
                val total = body.contentLength().takeIf { it > 0 } ?: release.apkSizeBytes
                FileOutputStream(outFile).use { fos ->
                    body.byteStream().use { input ->
                        val buf = ByteArray(32 * 1024)
                        var readTotal = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n == -1) break
                            fos.write(buf, 0, n)
                            readTotal += n
                            if (total > 0) {
                                val pct = (readTotal.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                _state.value = UpdateUiState.Downloading(release, pct)
                            }
                        }
                    }
                }
            }
            outFile
        }

        runCatching {
            _state.value = UpdateUiState.Installing
            installViaPackageInstaller(context, apkFile)
        }.onFailure { err ->
            Log.e(TAG, "Error en PackageInstaller: ${err.message}", err)
            cleanupTempUpdates(context)
            _state.value = UpdateUiState.Error(err.message ?: "No se pudo iniciar la instalación")
        }
    }

    private fun installViaPackageInstaller(context: Context, apkFile: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setSize(apkFile.length())
        }
        val sessionId = installer.createSession(params)
        val session = installer.openSession(sessionId)
        session.use { s ->
            s.openWrite("sonda_base", 0, apkFile.length()).use { out ->
                FileInputStream(apkFile).use { input ->
                    input.copyTo(out)
                }
                s.fsync(out)
            }
            val callbackIntent = Intent(context, AppUpdateInstallerReceiver::class.java).apply {
                action = AppUpdateInstallerReceiver.ACTION_INSTALL_RESULT
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
            s.commit(pendingIntent.intentSender)
        }
    }

    internal fun onInstallResult(status: Int, message: String?) {
        when (status) {
            PackageInstaller.STATUS_SUCCESS -> {
                _state.value = UpdateUiState.ReadyToLaunch("SONDA actualizado correctamente.")
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                _state.value = UpdateUiState.Error("Instalación cancelada.")
            }
            else -> {
                _state.value = UpdateUiState.Error(message ?: "Error al instalar ($status)")
            }
        }
    }

    fun cleanupTempUpdates(context: Context) {
        runCatching {
            File(context.cacheDir, UPDATES_DIR).deleteRecursively()
        }
    }

    fun relaunchApp(context: Context) {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        context.startActivity(intent)
    }

    internal fun isNewerVersion(remote: String, local: String): Boolean {
        fun parts(v: String): List<Int> = v.substringBefore('-')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }
        val r = parts(remote)
        val l = parts(local)
        val max = maxOf(r.size, l.size)
        for (i in 0 until max) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv > lv
        }
        // Si los números coinciden pero local es pre-release (ej. 0.9.0-beta) y remoto estable (0.9.0)
        return local.contains('-') && !remote.contains('-')
    }
}

class AppUpdateInstallerReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_INSTALL_RESULT = "com.ytmrs.android.ACTION_INSTALL_RESULT"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_RESULT) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
            } else {
                intent.getParcelableExtra(Intent.EXTRA_INTENT)
            }
            if (confirmIntent != null) {
                confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(confirmIntent) }
            }
            return
        }
        AppUpdater.cleanupTempUpdates(context)
        AppUpdater.onInstallResult(status, msg)
        if (status == PackageInstaller.STATUS_SUCCESS) {
            AppUpdater.relaunchApp(context)
        }
    }
}

class PackageReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        AppUpdater.cleanupTempUpdates(context)
        showUpdatedNotification(context)
    }

    private fun showUpdatedNotification(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    AppUpdater.CHANNEL_UPDATE,
                    "Actualizaciones de SONDA",
                    NotificationManager.IMPORTANCE_HIGH,
                )
            )
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pi = PendingIntent.getActivity(
            context,
            901,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, AppUpdater.CHANNEL_UPDATE)
            .setSmallIcon(R.drawable.ic_stat_sonda)
            .setContentTitle("SONDA actualizado")
            .setContentText("Toca para abrir la nueva versión.")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { nm.notify(901, notif) }
    }
}
