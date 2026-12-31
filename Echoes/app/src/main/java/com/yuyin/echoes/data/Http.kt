package com.yuyin.echoes.data

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** 极小的网络层：只做同步 GET，调用方保证在 IO 线程。 */
internal object Http {

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun getText(url: String, referer: String? = null): String? = runCatching {
        client.newCall(request(url, referer)).execute().use { response ->
            if (!response.isSuccessful) null else response.body?.string()
        }
    }.getOrNull()

    fun getBytes(url: String, referer: String? = null): ByteArray? = runCatching {
        client.newCall(request(url, referer)).execute().use { response ->
            if (!response.isSuccessful) null else response.body?.bytes()
        }
    }.getOrNull()

    private fun request(url: String, referer: String?): Request {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", UserAgent)
            .header("Accept", "application/json,text/plain,image/*,*/*")
        if (referer != null) builder.header("Referer", referer)
        return builder.build()
    }

    /**
     * 不同站点对 UA 有各自的脾气：LRCLIB / iTunes 吃通用 UA，
     * 网易云与酷狗的公开接口则要求像浏览器一样访问，否则直接 403。
     */
    const val UserAgent = "Mozilla/5.0 (Linux; Android 14; Echoes) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

    const val AppUserAgent = "Echoes/1.3 (Android Local Music Player)"
}

internal fun jsonString(obj: JSONObject, key: String): String? {
    if (!obj.has(key) || obj.isNull(key)) return null
    return obj.optString(key).takeIf { it.isNotBlank() && it != "null" }
}
