package com.ytmrs.android.network

import android.content.Context
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Cliente HTTP compartido (pool de conexiones + caché en disco) y configuración de Coil.
 */
object SharedHttpClient {
    @Volatile
    private var initialized = false

    @Volatile
    var client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
        private set

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val appCtx = context.applicationContext
            val httpCacheDir = File(appCtx.cacheDir, "http_cache")
            val sharedClient = OkHttpClient.Builder()
                .cache(Cache(httpCacheDir, 20L * 1024L * 1024L))
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()
            client = sharedClient

            val imageLoader = ImageLoader.Builder(appCtx)
                .okHttpClient(sharedClient)
                .memoryCache {
                    MemoryCache.Builder(appCtx)
                        .maxSizePercent(0.20)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(File(appCtx.cacheDir, "image_cache"))
                        .maxSizeBytes(80L * 1024L * 1024L)
                        .build()
                }
                .respectCacheHeaders(false)
                .build()
            Coil.setImageLoader(imageLoader)
            initialized = true
        }
    }
}
