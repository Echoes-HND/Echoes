package com.yuyin.echoes.data

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri

/** 供界面显示的音频技术参数。 */
data class AudioTechInfo(
    val sampleRate: Int,
    val bitrateKbps: Int,
    val channels: Int
)

/** 读取音频技术参数：采样率、码率、声道数。读不到就返回 0，由调用方兜底。 */
fun readTechInfo(context: Context, uri: Uri): AudioTechInfo {
    var sampleRate = 0
    var bitrate = 0
    var channels = 0
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(context, uri, null)
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio")) {
                if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                }
                if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                    bitrate = format.getInteger(MediaFormat.KEY_BIT_RATE) / 1000
                }
                if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                }
                break
            }
        }
    } catch (_: Throwable) {
        // 容器信息不完整时按 0 处理
    } finally {
        runCatching { extractor.release() }
    }
    return AudioTechInfo(sampleRate, bitrate, channels)
}

/** 读取内嵌封面。列表不调用，只在播放页与迷你条按需调用。 */
fun readEmbeddedPicture(context: Context, uri: Uri): ByteArray? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.embeddedPicture
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}
