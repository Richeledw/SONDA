package com.ytmrs.android.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.ytmrs.android.BuildConfig
import com.ytmrs.android.MainActivity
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
import java.security.MessageDigest

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val versionCode: Int? = null,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val sha256: String? = null,
    val releaseNotes: String,
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val release: AppReleaseInfo) : UpdateUiState
    data class Downloading(val release: AppReleaseInfo, val progress: Float) : UpdateUiState
    data object Verifying : UpdateUiState
    data object Installing : UpdateUiState
    data object NeedsPermission : UpdateUiState
    data class ReadyToLaunch(val message: String) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

/**
 * Actualizador integrado de SONDA (latest.json en GitHub Pages o API de GitHub Releases),
 * verificación SHA-256, PackageInstaller y pantalla de Novedades tras actualizar.
 */
object AppUpdater {
    private const val TAG = "YTM"
    private const val LATEST_JSON_URL = "https://richeledw.github.io/SONDA/latest.json"
    private const val LATEST_RELEASE_URL = "https://api.github.com/repos/Richeledw/SONDA/releases/latest"
    private const val UPDATES_DIR = "updates"
    private const val APK_FILE = "sonda-update.apk"
    private const val PREFS_UPDATE = "sonda_update_prefs"
    private const val KEY_WHATS_NEW_NOTES = "whats_new_notes"

    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    fun currentVersionName(context: Context): String = BuildConfig.VERSION_NAME

    fun currentVersionCode(): Int = BuildConfig.VERSION_CODE

    suspend fun checkForUpdate(context: Context, silent: Boolean = false) {
        if (!silent) _state.value = UpdateUiState.Checking
        val currentVer = currentVersionName(context)
        val currentCode = currentVersionCode()
        val result = withContext(Dispatchers.IO) {
            runCatching {
                fetchFromLatestJson(currentVer) ?: fetchFromGitHubApi(currentVer)
            }
        }
        result.onSuccess { rel ->
            val newerByCode = rel.versionCode != null && rel.versionCode > currentCode
            val newerByName = isNewerVersion(rel.versionName, currentVer)
            if (newerByCode || newerByName) {
                _state.value = UpdateUiState.Available(rel)
            } else if (!silent) {
                _state.value = UpdateUiState.UpToDate
            }
        }.onFailure { err ->
            Log.w(TAG, "Error buscando actualización: ${err.message}")
            if (!silent) {
                _state.value = UpdateUiState.Error(com.ytmrs.android.ui.appString(com.ytmrs.android.R.string.update_check_failed, err.message.orEmpty()))
            }
        }
    }

    private fun fetchFromLatestJson(currentVer: String): AppReleaseInfo? {
        return runCatching {
            val req = Request.Builder()
                .url(LATEST_JSON_URL)
                .header("User-Agent", "SONDA-Android/$currentVer")
                .build()
            SharedHttpClient.client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val json = JSONObject(resp.body?.string() ?: return@runCatching null)
                val ver = json.optString("versionName").takeIf { it.isNotBlank() } ?: return@runCatching null
                val url = json.optString("apkUrl").takeIf { it.isNotBlank() } ?: return@runCatching null
                AppReleaseInfo(
                    tagName = json.optString("tagName").ifBlank { "v$ver" },
                    versionName = ver,
                    versionCode = json.optInt("versionCode", -1).takeIf { it > 0 },
                    apkUrl = url,
                    apkSizeBytes = json.optLong("size", 0L),
                    sha256 = json.optString("sha256").takeIf { it.length == 64 },
                    releaseNotes = json.optString("notes"),
                )
            }
        }.getOrNull()
    }

    private fun fetchFromGitHubApi(currentVer: String): AppReleaseInfo {
        val req = Request.Builder()
            .url(LATEST_RELEASE_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "SONDA-Android/$currentVer")
            .build()
        SharedHttpClient.client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val body = resp.body?.string() ?: error("Respuesta vacía")
            val json = JSONObject(body)
            val tag = json.optString("tag_name")
            val ver = tag.removePrefix("v")
            val notes = json.optString("body")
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
            val url = apkUrl?.takeIf { it.isNotBlank() } ?: error(com.ytmrs.android.ui.appString(com.ytmrs.android.R.string.update_no_apk))
            val shaRegex = Regex("""(?i)sha-?256\s*[:=]\s*([0-9a-f]{64})""")
            val shaFromNotes = shaRegex.find(notes)?.groupValues?.getOrNull(1)
            return AppReleaseInfo(
                tagName = tag,
                versionName = ver,
                apkUrl = url,
                apkSizeBytes = apkSize,
                sha256 = shaFromNotes,
                releaseNotes = notes,
            )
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

        // Guardar notas para mostrar "Novedades" en el primer inicio tras actualizar
        context.applicationContext.getSharedPreferences(PREFS_UPDATE, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_WHATS_NEW_NOTES, release.releaseNotes)
            .apply()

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
                val body = resp.body ?: error(com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.update_empty_apk))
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

        val expectedSha = release.sha256
        if (!expectedSha.isNullOrBlank()) {
            _state.value = UpdateUiState.Verifying
            val actualSha = withContext(Dispatchers.IO) { sha256Hex(apkFile) }
            if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                cleanupTempUpdates(context)
                _state.value = UpdateUiState.Error(com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.update_sha_failed))
                return
            }
        }

        runCatching {
            _state.value = UpdateUiState.Installing
            installViaPackageInstaller(context, apkFile)
        }.onFailure { err ->
            Log.e(TAG, "Error en PackageInstaller: ${err.message}", err)
            cleanupTempUpdates(context)
            _state.value = UpdateUiState.Error(err.message ?: com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.update_install_failed))
        }
    }

    private fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(32 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n == -1) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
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
                _state.value = UpdateUiState.ReadyToLaunch(com.ytmrs.android.ui.appString(com.ytmrs.android.R.string.update_installed_ready).ifBlank { "SONDA updated successfully." })
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                _state.value = UpdateUiState.Error(com.ytmrs.android.ui.appString(com.ytmrs.android.R.string.update_cancelled).ifBlank { "Installation cancelled." })
            }
            else -> {
                _state.value = UpdateUiState.Error(message ?: com.ytmrs.android.ui.appString(com.ytmrs.android.R.string.update_install_error, status).ifBlank { "Install error ($status)" })
            }
        }
    }

    fun consumeReleaseNotes(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_UPDATE, Context.MODE_PRIVATE)
        val notes = prefs.getString(KEY_WHATS_NEW_NOTES, null).orEmpty()
        if (notes.isNotEmpty()) {
            prefs.edit().remove(KEY_WHATS_NEW_NOTES).apply()
        }
        return notes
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
        fun nums(v: String): List<Int> = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val r = nums(remote)
        val l = nums(local)
        val max = maxOf(r.size, l.size)
        for (i in 0 until max) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv > lv
        }
        val rPre = remote.substringAfter('-', "")
        val lPre = local.substringAfter('-', "")
        if (lPre.isNotEmpty() && rPre.isEmpty()) return true
        if (lPre.isEmpty() && rPre.isNotEmpty()) return false
        return rPre > lPre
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
