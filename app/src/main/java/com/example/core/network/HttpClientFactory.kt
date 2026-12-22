package com.example.core.network

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object HttpClientFactory {
    /**
     * Creates an OkHttpClient without body/header logging so credentials,
     * tokens, DRM headers, and private playlist URLs are never written to logcat.
     */
    fun create(timeoutSeconds: Int = 15, userAgent: String = "KurdishIPTVPlayer/1.0 (Android)"): OkHttpClient {
        val safeTimeout = timeoutSeconds.coerceIn(5, 60).toLong()
        return OkHttpClient.Builder()
            .connectTimeout(safeTimeout, TimeUnit.SECONDS)
            .readTimeout(safeTimeout * 2, TimeUnit.SECONDS)
            .writeTimeout(safeTimeout, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", userAgent.ifBlank { "KurdishIPTVPlayer/1.0 (Android)" })
                    .build()
                chain.proceed(request)
            }
            .build()
    }
}
