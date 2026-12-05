package com.ytmrs.android.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

data class AuthSession(
    val cookie: String,
    val pageId: String? = null,
    val accountName: String? = null,
    val accountPhoto: String? = null,
)

/**
 * Almacén cifrado para la sesión de Google (`EncryptedSharedPreferences` + Android Keystore).
 * Nunca registra cookies ni tokens en logs.
 */
class SessionStore private constructor(context: Context) {
    private val prefs: SharedPreferences = createEncryptedPrefs(context.applicationContext)

    private val _session = MutableStateFlow(loadFromPrefs())
    val session: StateFlow<AuthSession?> = _session.asStateFlow()

    val currentSession: AuthSession?
        get() = _session.value

    val isSignedIn: Boolean
        get() = _session.value != null

    private fun createEncryptedPrefs(appContext: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appContext,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    private fun loadFromPrefs(): AuthSession? {
        val cookie = prefs.getString(KEY_COOKIE, null)?.takeIf { it.isNotBlank() } ?: return null
        if (!hasAuthCookie(cookie)) return null
        return AuthSession(
            cookie = cookie,
            pageId = prefs.getString(KEY_PAGE_ID, null)?.takeIf { it.isNotBlank() },
            accountName = prefs.getString(KEY_NAME, null)?.takeIf { it.isNotBlank() },
            accountPhoto = prefs.getString(KEY_PHOTO, null)?.takeIf { it.isNotBlank() },
        )
    }

    @Synchronized
    fun saveSession(cookie: String, pageId: String? = null) {
        val normalized = normalizeCookieString(cookie)
        if (!hasAuthCookie(normalized)) return
        val existing = _session.value
        val next = AuthSession(
            cookie = normalized,
            pageId = pageId ?: existing?.pageId,
            accountName = existing?.accountName,
            accountPhoto = existing?.accountPhoto,
        )
        prefs.edit()
            .putString(KEY_COOKIE, next.cookie)
            .putString(KEY_PAGE_ID, next.pageId)
            .apply()
        _session.value = next
    }

    @Synchronized
    fun updateProfile(name: String?, photo: String?) {
        val current = _session.value ?: return
        val next = current.copy(
            accountName = name ?: current.accountName,
            accountPhoto = photo ?: current.accountPhoto,
        )
        prefs.edit()
            .putString(KEY_NAME, next.accountName)
            .putString(KEY_PHOTO, next.accountPhoto)
            .apply()
        _session.value = next
    }

    @Synchronized
    fun rotateCookies(setCookieHeaders: List<String>) {
        val current = _session.value ?: return
        if (setCookieHeaders.isEmpty()) return
        val map = parseCookieMap(current.cookie).toMutableMap()
        var changed = false
        for (header in setCookieHeaders) {
            val pair = header.substringBefore(';').trim()
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            val k = pair.substring(0, eq).trim()
            val v = pair.substring(eq + 1).trim()
            if (v.isEmpty() || v.equals("deleted", ignoreCase = true)) {
                if (map.remove(k) != null) changed = true
            } else if (map[k] != v) {
                map[k] = v
                changed = true
            }
        }
        if (changed) {
            val updated = map.entries.joinToString("; ") { "${it.key}=${it.value}" }
            prefs.edit().putString(KEY_COOKIE, updated).apply()
            _session.value = current.copy(cookie = updated)
        }
    }

    @Synchronized
    fun clear() {
        prefs.edit().clear().apply()
        _session.value = null
    }

    fun authorizationHeader(origin: String, cookie: String): String? {
        val map = parseCookieMap(cookie)
        val sapisid = map["SAPISID"] ?: map["__Secure-3PAPISID"]
        val p1 = map["__Secure-1PAPISID"]
        val p3 = map["__Secure-3PAPISID"]
        val ts = System.currentTimeMillis() / 1000L
        val parts = buildList {
            if (!sapisid.isNullOrEmpty()) add("SAPISIDHASH ${ts}_${sha1Hex("$ts $sapisid $origin")}")
            if (!p1.isNullOrEmpty()) add("SAPISID1PHASH ${ts}_${sha1Hex("$ts $p1 $origin")}")
            if (!p3.isNullOrEmpty()) add("SAPISID3PHASH ${ts}_${sha1Hex("$ts $p3 $origin")}")
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    companion object {
        private const val PREFS_NAME = "ytm_auth_secure"
        private const val KEY_COOKIE = "cookie"
        private const val KEY_PAGE_ID = "page_id"
        private const val KEY_NAME = "account_name"
        private const val KEY_PHOTO = "account_photo"

        @Volatile
        private var instance: SessionStore? = null

        fun getInstance(context: Context): SessionStore {
            return instance ?: synchronized(this) {
                instance ?: SessionStore(context.applicationContext).also { instance = it }
            }
        }

        fun current(): SessionStore? = instance

        fun hasAuthCookie(cookie: String): Boolean {
            val map = parseCookieMap(cookie)
            return !map["SAPISID"].isNullOrEmpty() || !map["__Secure-3PAPISID"].isNullOrEmpty()
        }

        fun mergeCookies(vararg rawStrings: String?): String {
            val merged = linkedMapOf<String, String>()
            for (raw in rawStrings) {
                if (raw.isNullOrBlank()) continue
                merged.putAll(parseCookieMap(raw))
            }
            return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
        }

        private fun normalizeCookieString(raw: String): String {
            return parseCookieMap(raw).entries.joinToString("; ") { "${it.key}=${it.value}" }
        }

        private fun parseCookieMap(cookie: String): Map<String, String> {
            val out = linkedMapOf<String, String>()
            for (part in cookie.split(';')) {
                val trimmed = part.trim()
                val eq = trimmed.indexOf('=')
                if (eq <= 0) continue
                val k = trimmed.substring(0, eq).trim()
                val v = trimmed.substring(eq + 1).trim()
                if (k.isNotEmpty() && v.isNotEmpty()) {
                    out[k] = v
                }
            }
            return out
        }

        private fun sha1Hex(input: String): String {
            val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
