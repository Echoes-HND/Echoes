package com.yuyin.echoes.data

import java.util.Locale

data class LyricLine(
    val timeMs: Long,
    val text: String
)

/**
 * LRC 解析：支持一行多个时间标签、[offset:±ms]、毫秒位 1~3 位。
 */
object LrcParser {

    private val timeTag = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.,:](\\d{1,3}))?\\]")
    private val offsetTag = Regex("\\[offset:\\s*([+-]?\\d+)\\]", RegexOption.IGNORE_CASE)

    fun parse(raw: String, fallbackOffsetMs: Long = 0L): List<LyricLine> {
        if (raw.isBlank()) return emptyList()
        val result = ArrayList<LyricLine>(64)
        var offset = fallbackOffsetMs

        raw.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach

            offsetTag.find(line)?.let { match ->
                offset = match.groupValues[1].toLongOrNull() ?: 0L
                return@forEach
            }

            val matches = timeTag.findAll(line).toList()
            if (matches.isEmpty()) return@forEach

            val text = line.substring(matches.last().range.last + 1).trim()
            if (text.isEmpty()) return@forEach

            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                val fraction = match.groupValues[3]
                val millis = when (fraction.length) {
                    0 -> 0L
                    1 -> (fraction.toLongOrNull() ?: 0L) * 100L
                    2 -> (fraction.toLongOrNull() ?: 0L) * 10L
                    else -> fraction.take(3).toLongOrNull() ?: 0L
                }
                val time = minutes * 60_000L + seconds * 1_000L + millis - offset
                result.add(LyricLine(time.coerceAtLeast(0L), text))
            }
        }

        return result.sortedBy { it.timeMs }
    }

    /** 纯文本歌词（无时间轴）按行返回，界面上顺序展示。 */
    fun plain(raw: String): String = raw
        .lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("[") }
        .joinToString("\n")
}

/** 音频格式探测用的扩展名集合（Media3 能解码的常见容器与编码）。 */
object AudioFormats {

    val supportedExtensions: Set<String> = setOf(
        "mp3", "flac", "m4a", "m4b", "aac", "ogg", "oga", "opus",
        "wav", "wave", "amr", "mka", "aiff", "aif", "3gp", "mp4", "weba"
    )

    /** 目录里可能遇到，但本机没有对应解码器的格式，仅用于界面提示。 */
    val unsupportedExtensions: Set<String> = setOf("ape", "wma", "dsd", "dff", "dsf", "mpc", "wv")

    fun isSupported(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return ext.isNotEmpty() && ext in supportedExtensions
    }

    /** 界面展示的支持清单。 */
    val displayList: List<String> = listOf(
        "MP3 · MPEG-1/2 Layer III",
        "FLAC · 无损，16/24bit",
        "ALAC · Apple 无损（.m4a）",
        "AAC · .m4a / .aac",
        "OGG Vorbis · .ogg",
        "Opus · .opus",
        "WAV · PCM / ADPCM",
        "AIFF · PCM",
        "AMR-NB / AMR-WB",
        "MKA · Matroska 音频",
        "3GP / MP4 · 音频轨道"
    )
}
