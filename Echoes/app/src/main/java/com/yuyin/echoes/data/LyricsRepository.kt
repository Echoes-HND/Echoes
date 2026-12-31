package com.yuyin.echoes.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.Charset
import java.util.Base64

data class LyricsResult(
    val lines: List<LyricLine>,
    val plain: String,
    val source: String,
    val instrumental: Boolean = false
)

/**
 * 歌词来源优先级（v1.3 从两条扩到五条）：
 * 1. 音频同目录的同名 .lrc —— 纯本地、离线可用，自己修过的词最准
 * 2. LRCLIB 精确匹配（artist + track + album + duration）
 * 3. LRCLIB 关键词搜索
 * 4. 网易云音乐公开接口（先搜歌取 id，再取逐句词）
 * 5. 酷狗歌词（搜 hash → 取候选 → 下载 lrc，返回 base64）
 *
 * 4、5 都是各家网页版的公开接口，不保证永远可用，所以放在最后兜底：
 * 任何一步失败都静默跳到下一步，绝不因为一个第三方挂了就整页报错。
 */
class LyricsRepository(
    private val context: Context,
    private val library: MusicLibrary
) {

    suspend fun load(song: Song): LyricsResult? = withContext(Dispatchers.IO) {
        val result = localLrc(song)
            ?: runCatching { exactMatch(song) }.getOrNull()
            ?: runCatching { search(song) }.getOrNull()
            ?: runCatching { netease(song) }.getOrNull()
            ?: runCatching { kugou(song) }.getOrNull()
        // 在线拿到的词顺手存一份到音乐文件旁边（{歌名}.lrc），下次直接本地命中
        if (result != null && result.source != LOCAL_SOURCE && !result.instrumental) {
            persistBeside(song, result)
        }
        result
    }

    // ---------- 回写同目录 .lrc ----------

    private suspend fun persistBeside(song: Song, result: LyricsResult) {
        if (result.lines.isEmpty()) return
        val base = song.relativePath.substringAfterLast('/').substringBeforeLast('.')
        if (base.isBlank()) return
        val text = buildLrc(result.lines)
        runCatching {
            SongSidecar(context).write(
                song = song,
                fileName = "$base.lrc",
                mime = "text/plain",
                bytes = text.toByteArray(Charsets.UTF_8)
            )
        }
    }

    /** 把带时间轴的歌词还原成标准 LRC 文本（毫秒保留三位，[mm:ss.SSS]）。 */
    private fun buildLrc(lines: List<LyricLine>): String = buildString {
        lines.forEach { line ->
            val total = line.timeMs.coerceAtLeast(0L)
            append('[')
            append((total / 60_000L).toString().padStart(2, '0'))
            append(':')
            append(((total % 60_000L) / 1000L).toString().padStart(2, '0'))
            append('.')
            append((total % 1000L).toString().padStart(3, '0'))
            append(']')
            append(line.text)
            append('\n')
        }
    }

    // ---------- 1. 本地同名 .lrc ----------

    private suspend fun localLrc(song: Song): LyricsResult? {
        val lrcUri = runCatching { library.findLrc(song) }.getOrNull() ?: return null
        val text = readText(lrcUri)
        if (text.isNullOrBlank()) return null
        val lines = LrcParser.parse(text)
        val plain = if (lines.isEmpty()) LrcParser.plain(text) else ""
        if (lines.isEmpty() && plain.isBlank()) return null
        return LyricsResult(lines, plain, LOCAL_SOURCE)
    }

    private fun readText(uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            decode(stream.readBytes())
        }
    }.getOrNull()

    /** 中文 LRC 常见 GBK 编码，先按 UTF-8 解码，出现替换符再退回 GBK。 */
    private fun decode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val utf8 = String(bytes, Charsets.UTF_8)
        if (utf8.none { it == '\uFFFD' }) return utf8
        return runCatching { String(bytes, Charset.forName("GBK")) }.getOrDefault(utf8)
    }

    // ---------- 2 / 3. LRCLIB ----------

    private fun exactMatch(song: Song): LyricsResult? {
        val url = "https://lrclib.net/api/get".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("artist_name", song.displayArtist)
            ?.addQueryParameter("track_name", song.title)
            ?.addQueryParameter("album_name", song.displayAlbum)
            ?.addQueryParameter("duration", (song.durationMs / 1000L).toString())
            ?.build()?.toString() ?: return null

        val body = Http.getText(url) ?: return null
        val obj = runCatching { JSONObject(body) }.getOrNull() ?: return null
        return toResult(obj)
    }

    private fun search(song: Song): LyricsResult? {
        val url = "https://lrclib.net/api/search".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("track_name", song.title)
            ?.addQueryParameter("artist_name", song.displayArtist)
            ?.build()?.toString() ?: return null

        val body = Http.getText(url) ?: return null
        val array = runCatching { JSONArray(body) }.getOrNull() ?: return null
        var fallbackPlain: LyricsResult? = null
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val result = toResult(obj) ?: continue
            if (result.lines.isNotEmpty()) return result
            if (fallbackPlain == null && result.plain.isNotBlank()) fallbackPlain = result
        }
        return fallbackPlain
    }

    private fun toResult(obj: JSONObject): LyricsResult? {
        if (obj.optBoolean("instrumental", false)) {
            return LyricsResult(emptyList(), "", "LRCLIB", instrumental = true)
        }
        val synced = jsonString(obj, "syncedLyrics")?.let { LrcParser.parse(it, obj.optLong("offset", 0L)) }
            .orEmpty()
        val plainRaw = jsonString(obj, "plainLyrics").orEmpty()
        if (synced.isEmpty() && plainRaw.isBlank()) return null
        return LyricsResult(
            lines = synced,
            plain = if (synced.isEmpty()) LrcParser.plain(plainRaw) else "",
            source = "LRCLIB"
        )
    }

    // ---------- 4. 网易云音乐 ----------

    private fun netease(song: Song): LyricsResult? {
        val keyword = "${song.title} ${song.displayArtist}".trim()
        val url = "https://music.163.com/api/search/get".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("s", keyword)
            ?.addQueryParameter("type", "1")
            ?.addQueryParameter("limit", "5")
            ?.addQueryParameter("offset", "0")
            ?.build()?.toString() ?: return null

        val body = Http.getText(url, NETEASE_REFERER) ?: return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val songs = root.optJSONObject("result")?.optJSONArray("songs") ?: return null
        for (i in 0 until minOf(songs.length(), 5)) {
            val item = songs.optJSONObject(i) ?: continue
            val id = item.optLong("id", 0L)
            if (id <= 0L) continue
            val lyric = neteaseLyric(id) ?: continue
            if (lyric.lines.isNotEmpty() || lyric.plain.isNotBlank()) return lyric
        }
        return null
    }

    private fun neteaseLyric(id: Long): LyricsResult? {
        val url = "https://music.163.com/api/song/lyric".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("id", id.toString())
            ?.addQueryParameter("lv", "1")
            ?.addQueryParameter("kv", "1")
            ?.addQueryParameter("tv", "-1")
            ?.build()?.toString() ?: return null

        val body = Http.getText(url, NETEASE_REFERER) ?: return null
        val obj = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val raw = obj.optJSONObject("lrc")?.optString("lyric").orEmpty()
        if (raw.isBlank()) return null
        val lines = LrcParser.parse(raw)
        if (lines.isNotEmpty()) {
            return LyricsResult(lines, "", "网易云音乐")
        }
        val plain = LrcParser.plain(raw)
        return if (plain.isBlank()) null else LyricsResult(emptyList(), plain, "网易云音乐")
    }

    // ---------- 5. 酷狗歌词 ----------

    private fun kugou(song: Song): LyricsResult? {
        val keyword = "${song.title} ${song.displayArtist}".trim()
        val searchUrl = "https://mobilecdn.kugou.com/api/v3/search/song".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("format", "json")
            ?.addQueryParameter("keyword", keyword)
            ?.addQueryParameter("page", "1")
            ?.addQueryParameter("pagesize", "5")
            ?.addQueryParameter("showtype", "1")
            ?.build()?.toString() ?: return null

        val body = Http.getText(searchUrl) ?: return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val info = root.optJSONObject("data")?.optJSONArray("info") ?: return null
        for (i in 0 until minOf(info.length(), 5)) {
            val item = info.optJSONObject(i) ?: continue
            val hash = jsonString(item, "hash") ?: continue
            val duration = item.optInt("duration", 0)
            val lyrics = kugouLyric(hash, duration, keyword) ?: continue
            if (lyrics.lines.isNotEmpty() || lyrics.plain.isNotBlank()) return lyrics
        }
        return null
    }

    private fun kugouLyric(hash: String, duration: Int, keyword: String): LyricsResult? {
        val searchUrl = "https://krcs.kugou.com/search".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("ver", "1")
            ?.addQueryParameter("man", "yes")
            ?.addQueryParameter("client", "mobi")
            ?.addQueryParameter("keyword", keyword)
            ?.addQueryParameter("duration", duration.toString())
            ?.addQueryParameter("hash", hash)
            ?.build()?.toString() ?: return null

        val body = Http.getText(searchUrl) ?: return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val candidates = root.optJSONArray("candidates") ?: return null
        val first = candidates.optJSONObject(0) ?: return null
        val id = jsonString(first, "id") ?: return null
        val key = jsonString(first, "accesskey") ?: return null

        val downloadUrl = "https://lyrics.kugou.com/download".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("ver", "1")
            ?.addQueryParameter("client", "pc")
            ?.addQueryParameter("id", id)
            ?.addQueryParameter("accesskey", key)
            ?.addQueryParameter("fmt", "lrc")
            ?.addQueryParameter("charset", "utf8")
            ?.build()?.toString() ?: return null

        val payload = Http.getText(downloadUrl) ?: return null
        val obj = runCatching { JSONObject(payload) }.getOrNull() ?: return null
        val content = jsonString(obj, "content") ?: return null
        val text = runCatching {
            String(Base64.getMimeDecoder().decode(content), Charsets.UTF_8)
        }.getOrNull() ?: return null
        if (text.isBlank()) return null

        val lines = LrcParser.parse(text)
        if (lines.isNotEmpty()) return LyricsResult(lines, "", "酷狗歌词")
        val plain = LrcParser.plain(text)
        return if (plain.isBlank()) null else LyricsResult(emptyList(), plain, "酷狗歌词")
    }

    private companion object {
        const val NETEASE_REFERER = "https://music.163.com/"

        /** 本地 .lrc 的来源标记：命中它就不用再回写，否则会把用户自己的词覆盖掉。 */
        const val LOCAL_SOURCE = "本地 .lrc"
    }
}
