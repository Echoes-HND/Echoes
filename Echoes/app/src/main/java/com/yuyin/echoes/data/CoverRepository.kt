package com.yuyin.echoes.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * 封面来源优先级（v1.4 按用户要求改）：本地缓存 -> 在线封面 -> 音频内嵌封面。
 *
 * 也就是「封面优先显示在线获取到的那张」：网络给不出来才退回文件内嵌图，
 * 两者都没有时由界面层落到内置封套（BuiltInCovers），不会出现空白占位。
 * v1.5.1 起封面只落在应用私有缓存 `filesDir/covers/`，不再往音乐目录写 `{歌名}_cover.jpg`，
 * 你的音乐文件夹里永远只有你自己的文件；想清缓存，设置页有「清空封面缓存」。
 */
object CoverRepository {

    private const val DIR_NAME = "covers"
    private const val MAX_EDGE = 640

    fun cached(context: Context, song: Song): File? {
        val file = fileFor(context, song)
        return if (file.exists() && file.length() > 0L) file else null
    }

    suspend fun ensure(context: Context, song: Song): File? = withContext(Dispatchers.IO) {
        cached(context, song)?.let { return@withContext it }
        // v1.5：封面只落在应用私有缓存（filesDir/covers），不再往音乐文件夹里写 *_cover.jpg。
        // 想清就「清空封面缓存」，音乐目录永远只有你自己的文件。
        online(context, song) ?: embedded(context, song)
    }

    fun clear(context: Context) {
        runCatching {
            File(context.filesDir, DIR_NAME).listFiles()?.forEach { it.delete() }
        }
    }

    /** 丢弃某一首歌的缓存封面，用于播放页「重新获取封面」。 */
    fun invalidate(context: Context, song: Song) {
        runCatching { fileFor(context, song).delete() }
    }

    // ---------- 内嵌封面 ----------

    private fun embedded(context: Context, song: Song): File? {
        val bytes = readEmbeddedPicture(context, song.uri.let { android.net.Uri.parse(it) })
            ?: return null
        val bitmap = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
            .getOrNull() ?: return null
        return write(context, song, bitmap)
    }

    // ---------- 在线封面 ----------

    private fun online(context: Context, song: Song): File? {
        val term = listOf(song.displayArtist, song.title)
            .filter { it.isNotBlank() && it != "未知艺术家" }
            .joinToString(" ")
            .ifBlank { song.title }
        if (term.isBlank()) return null

        val url = "https://itunes.apple.com/search".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("term", term)
            ?.addQueryParameter("media", "music")
            ?.addQueryParameter("entity", "song")
            ?.addQueryParameter("limit", "5")
            ?.build()?.toString() ?: return null

        val body = Http.getText(url) ?: return null
        val results = runCatching { JSONObject(body).optJSONArray("results") }.getOrNull() ?: return null

        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val artwork = jsonString(item, "artworkUrl100") ?: continue
            val largeUrl = artwork.replace("100x100bb", "600x600bb")
            val bytes = Http.getBytes(largeUrl) ?: continue
            val bitmap = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
                .getOrNull() ?: continue
            return write(context, song, bitmap)
        }
        return null
    }

    // ---------- 落盘 ----------

    private fun write(context: Context, song: Song, bitmap: Bitmap): File? {
        val scaled = scaleDown(bitmap)
        val file = fileFor(context, song)
        file.parentFile?.mkdirs()
        val ok = runCatching {
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
        }.isSuccess
        if (scaled !== bitmap) scaled.recycle()
        bitmap.recycle()
        return if (ok && file.length() > 0L) file else null
    }

    private fun scaleDown(bitmap: Bitmap): Bitmap {
        val longEdge = maxOf(bitmap.width, bitmap.height)
        if (longEdge <= MAX_EDGE) return bitmap
        val ratio = MAX_EDGE.toFloat() / longEdge
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun fileFor(context: Context, song: Song): File {
        val dir = File(context.filesDir, DIR_NAME)
        return File(dir, "${key(song)}.jpg")
    }

    private fun key(song: Song): String {
        val raw = "${song.displayArtist}|${song.title}|${song.displayAlbum}".lowercase()
        val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
