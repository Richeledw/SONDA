package com.ytmrs.android.ui

import android.content.Context
import org.json.JSONArray
import java.io.File

/**
 * Historial persistente de búsquedas recientes (máximo 20 entradas, con borrado individual o total).
 */
class SearchHistoryStore(context: Context) {
    private val file = File(context.filesDir, "search_history.json")

    fun load(): List<String> = runCatching {
        if (!file.exists()) return emptyList()
        val arr = JSONArray(file.readText(Charsets.UTF_8))
        (0 until arr.length())
            .mapNotNull { i -> arr.optString(i).trim().takeIf { it.isNotEmpty() } }
            .take(MAX_ITEMS)
    }.getOrDefault(emptyList())

    fun add(query: String): List<String> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return load()
        val norm = trimmed.lowercase()
        val next = buildList {
            add(trimmed)
            for (item in load()) {
                if (item.lowercase() != norm && size < MAX_ITEMS) {
                    add(item)
                }
            }
        }
        save(next)
        return next
    }

    fun remove(query: String): List<String> {
        val norm = query.trim().lowercase()
        val next = load().filter { it.lowercase() != norm }
        save(next)
        return next
    }

    fun clear(): List<String> {
        runCatching { if (file.exists()) file.delete() }
        return emptyList()
    }

    private fun save(items: List<String>) {
        runCatching {
            val arr = JSONArray()
            items.take(MAX_ITEMS).forEach { arr.put(it) }
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    companion object {
        private const val MAX_ITEMS = 20
    }
}
