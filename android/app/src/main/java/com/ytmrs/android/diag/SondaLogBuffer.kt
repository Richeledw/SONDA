package com.ytmrs.android.diag

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.content.FileProvider
import com.ytmrs.android.update.AppUpdater
import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * Buffer circular en memoria para registros de diagnóstico `YTM` (sin cookies, tokens ni contraseñas),
 * exportable desde Ajustes > Acerca de > Exportar registros.
 */
object SondaLogBuffer {
    private const val MAX_LINES = 600
    private val lines = ArrayDeque<String>(MAX_LINES)
    private val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private val SENSITIVE_PATTERNS = listOf(
        Regex("""(?i)authorization\s*:\s*[^\r\n]+"""),
        Regex("""(?i)(cookie|x-goog-authuser|sapisidhash|sp_dc|password|token)\s*[:=]\s*[^\s,;]+"""),
        Regex("""(?i)(__Secure-[A-Za-z0-9_-]+|SAPISID|APISID|HSID|SSID|SID|LSID)=[^;\s]+"""),
        Regex("""(?i)(visitorData|sig)=[^&\s]+"""),
    )

    @Synchronized
    fun log(level: String, tag: String, message: String) {
        when (level) {
            "E" -> Log.e(tag, message)
            "W" -> Log.w(tag, message)
            else -> Log.i(tag, message)
        }
        val clean = sanitize(message)
        val ts = timeFmt.format(Date())
        if (lines.size >= MAX_LINES) {
            lines.removeFirst()
        }
        lines.addLast("$ts $level/$tag: $clean")
    }

    fun i(tag: String, message: String) = log("I", tag, message)
    fun w(tag: String, message: String) = log("W", tag, message)
    fun e(tag: String, message: String) = log("E", tag, message)

    internal fun sanitize(input: String): String {
        var out = input
        for (pat in SENSITIVE_PATTERNS) {
            out = pat.replace(out) { m ->
                val key = m.value.substringBefore('=').substringBefore(':')
                "$key=[REDACTED]"
            }
        }
        return out
    }

    @Synchronized
    fun snapshot(): List<String> = lines.toList()

    fun exportAndShare(context: Context) {
        val dir = File(context.cacheDir, "logs").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(dir, "sonda-registros-$stamp.txt")

        val am = context.getSystemService(ActivityManager::class.java)
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val pm = context.getSystemService(PowerManager::class.java)
        val ignoringBat = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        val ver = AppUpdater.currentVersionName(context)
        val verCode = runCatching {
            val pi = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
        }.getOrDefault(0L)

        val report = buildString {
            appendLine("=== SONDA Registros de Diagnóstico ===")
            appendLine("Versión app: $ver ($verCode)")
            appendLine("Dispositivo: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.BRAND})")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("RAM total: ${totalRamMb} MB (isLowRamDevice=${am?.isLowRamDevice})")
            appendLine("Optimización batería desactivada: $ignoringBat")
            appendLine("Fecha: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
            appendLine()
            appendLine("=== Registros YTM (${snapshot().size} líneas) ===")
            val entries = snapshot()
            if (entries.isEmpty()) {
                appendLine("(Sin eventos registrados aún en esta sesión)")
            } else {
                entries.forEach { appendLine(it) }
            }
        }
        outFile.writeText(report, Charsets.UTF_8)

        val lc = com.ytmrs.android.theme.localizedContext(context)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, lc.getString(com.ytmrs.android.R.string.diag_logs_subject, ver))
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, lc.getString(com.ytmrs.android.R.string.settings_export_logs)))
    }
}
