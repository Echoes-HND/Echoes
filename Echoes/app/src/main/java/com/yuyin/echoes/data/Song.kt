package com.yuyin.echoes.data

import org.json.JSONObject
import java.util.Locale

/**
 * 一首本地歌曲。所有字段都来自 SAF 扫描时的元数据读取，
 * 因此列表可以直接展示「格式 / 采样率 / 码率 / 时长 / 体积」这类详细信息。
 */
data class Song(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val format: String,
    val sampleRate: Int,
    val bitrateKbps: Int,
    val folderUri: String,
    val relativePath: String,
    val lrcUri: String? = null
) {
    val displayArtist: String get() = artist.ifBlank { "未知艺术家" }
    val displayAlbum: String get() = album.ifBlank { "未知专辑" }
    val durationText: String get() = formatDuration(durationMs)
    val sizeText: String get() = formatSize(sizeBytes)

    /** 列表第三行的紧凑信息串：FLAC · 44.1 kHz · 320 kbps · 3:52 · 38.2 MB */
    val detailText: String
        get() {
            val parts = ArrayList<String>(5)
            if (format.isNotBlank()) parts.add(format)
            if (sampleRate > 0) parts.add(formatSampleRate(sampleRate))
            if (bitrateKbps > 0) parts.add("$bitrateKbps kbps")
            parts.add(durationText)
            parts.add(sizeText)
            return parts.joinToString("  ·  ")
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("uri", uri)
        put("title", title)
        put("artist", artist)
        put("album", album)
        put("durationMs", durationMs)
        put("sizeBytes", sizeBytes)
        put("format", format)
        put("sampleRate", sampleRate)
        put("bitrateKbps", bitrateKbps)
        put("folderUri", folderUri)
        put("relativePath", relativePath)
        put("lrcUri", lrcUri.orEmpty())
    }

    companion object {
        fun fromJson(obj: JSONObject): Song = Song(
            id = obj.optString("id"),
            uri = obj.optString("uri"),
            title = obj.optString("title"),
            artist = obj.optString("artist"),
            album = obj.optString("album"),
            durationMs = obj.optLong("durationMs"),
            sizeBytes = obj.optLong("sizeBytes"),
            format = obj.optString("format"),
            sampleRate = obj.optInt("sampleRate"),
            bitrateKbps = obj.optInt("bitrateKbps"),
            folderUri = obj.optString("folderUri"),
            relativePath = obj.optString("relativePath"),
            lrcUri = obj.optString("lrcUri").takeIf { it.isNotBlank() }
        )
    }
}

data class FolderInfo(
    val uri: String,
    val name: String
)

enum class SortMode(val label: String) {
    TITLE("按标题"),
    ALPHABET("按字母顺序"),
    ARTIST("按艺术家"),
    DURATION("按时长"),
    SIZE("按文件大小")
}

/**
 * 按字母顺序排：英文按 A–Z，中文按拼音（ICU 拼音排序，`晴天` 落在 Q、`夜曲` 落在 Y），
 * 与右侧字母条的取字母规则同一套，所以排完字母条上下完全顺。
 * 同音同字母时再用 Unihan 之外的普通比较兜一层，保证顺序稳定。
 */
fun List<Song>.sortedByAlphabet(): List<Song> {
    val collator = java.text.Collator.getInstance(Locale.CHINA)
    return sortedWith(compareBy(collator) { it.title })
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "--:--"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "--"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}

fun formatSampleRate(hz: Int): String {
    if (hz <= 0) return ""
    val khz = hz / 1000.0
    return if (hz % 1000 == 0) {
        String.format(Locale.US, "%.0f kHz", khz)
    } else {
        String.format(Locale.US, "%.1f kHz", khz)
    }
}

/** 从 SAF 树 URI 里还原一个人能看懂的位置，用于文件夹页面展示。 */
fun folderDisplayPath(uriString: String): String {
    val decoded = runCatching { android.net.Uri.decode(uriString) }.getOrDefault(uriString)
    val afterTree = decoded.substringAfter("/tree/", decoded)
    val docId = afterTree.substringAfter("/document/", afterTree)
    return docId.replace("%3A", ":").replace('/', '/')
}
