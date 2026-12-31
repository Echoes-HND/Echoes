package com.yuyin.echoes.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 单曲就地操作：重命名、删除、发送到。
 *
 * 全部走 SAF（DocumentFile），所以要求用户添加文件夹时给的是「读写」授权；
 * 只有只读时这些动作会失败并给出一句人话提示，而不是抛异常闪退。
 */
class SongEditor(private val context: Context) {

    suspend fun rename(song: Song, newBaseName: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = newBaseName.trim().trimEnd('.', ' ')
            require(base.isNotEmpty()) { "名字不能为空" }
            require(!base.contains('/')) { "名字里不能带斜杠" }
            val document = single(song) ?: error("找不到这个文件，可能已被移动或删除")
            val extension = song.relativePath.substringAfterLast('/').substringAfterLast('.', "")
            val target = if (extension.isBlank()) base else "$base.$extension"
            if (document.name == target) return@runCatching "名字没有变化"
            require(document.renameTo(target)) { "这个文件夹不允许改名，可能只给了只读授权" }
            "已重命名为「$target」"
        }
    }

    suspend fun delete(song: Song): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val document = single(song) ?: error("找不到这个文件，可能已被移动或删除")
            require(document.delete()) { "这个文件夹不允许删除，可能只给了只读授权" }
            "已删除「${song.title}」"
        }
    }

    /** 系统分享面板：微信、蓝牙、网盘都能直接收。 */
    fun share(song: Song) {
        runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "audio/*"
                putExtra(Intent.EXTRA_STREAM, Uri.parse(song.uri))
                putExtra(Intent.EXTRA_TEXT, "${song.title} · ${song.displayArtist}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(send, "发送到").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /**
     * 把标题 / 艺术家 / 专辑写回文件标签。
     *
     * 只支持 MP3：重写开头那段 ID3v2（保留其它帧，替换 TIT2 / TPE1 / TALB），
     * 音频数据一个字节都不动。先整段读进内存、再一次性写回，
     * 写不进去（只读目录、云盘）会失败并提示，不会留下半个文件。
     */
    suspend fun writeTags(
        song: Song,
        title: String,
        artist: String,
        album: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(song.format.equals("MP3", true)) {
                "只有 MP3 能直接写回文件标签，其它格式只在应用内改显示"
            }
            val uri = Uri.parse(song.uri)
            val original = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("读不出这个文件")
            val rebuilt = Id3Tag.rewrite(original, title, artist, album)
            val out = context.contentResolver.openOutputStream(uri, "wt")
                ?: error("这个文件夹不允许写入，可能只给了只读授权")
            out.use {
                it.write(rebuilt)
                it.flush()
            }
            "文件名外的信息也已写回文件"
        }
    }

    private fun single(song: Song): DocumentFile? = runCatching {
        DocumentFile.fromSingleUri(context, Uri.parse(song.uri))
    }.getOrNull()
}

/**
 * 极简 ID3v2 重写器：只为「改标题/艺术家/专辑」这一件事服务。
 *
 * 做法是保守的——解析原 tag 的帧边界，跳过要替换的那三帧，其余帧原样搬，
 * 再在头部插上 UTF-16 编码的新文本帧，最后接上原音频数据。
 * v2.2 不认（帧 ID 只有 3 字节，太老），有扩展头也不认，
 * 这两种情况直接把整段 tag 丢掉重建，歌词帧会丢，但音频与标题是稳的。
 */
private object Id3Tag {

    private const val PADDING = 1024

    fun rewrite(bytes: ByteArray, title: String, artist: String, album: String): ByteArray {
        var audioStart = 0
        val kept = ArrayList<ByteArray>()

        if (bytes.size > 10 &&
            bytes[0] == 'I'.code.toByte() &&
            bytes[1] == 'D'.code.toByte() &&
            bytes[2] == '3'.code.toByte()
        ) {
            val major = bytes[3].toInt()
            val flags = bytes[4].toInt()
            val size = syncSafe(bytes, 6)
            audioStart = (10 + size).coerceAtMost(bytes.size)
            if (flags and 0x80 != 0) audioStart = (audioStart + 10).coerceAtMost(bytes.size)

            if (major >= 3 && flags and 0x40 == 0) {
                var pointer = 10
                while (pointer + 10 <= audioStart) {
                    val id = String(bytes, pointer, 4, Charsets.ISO_8859_1)
                    if (id[0] == '\u0000') break
                    if (!id.all { it.isLetterOrDigit() }) break
                    val frameSize = if (major == 4) {
                        syncSafe(bytes, pointer + 4)
                    } else {
                        be32(bytes, pointer + 4)
                    }
                    if (frameSize <= 0 || pointer + 10 + frameSize > audioStart) break
                    if (id !in REPLACED) {
                        kept.add(bytes.copyOfRange(pointer, pointer + 10 + frameSize))
                    }
                    pointer += 10 + frameSize
                }
            }
        }

        val body = java.io.ByteArrayOutputStream()
        body.write(textFrame("TIT2", title))
        body.write(textFrame("TPE1", artist))
        body.write(textFrame("TALB", album))
        kept.forEach { body.write(it) }
        body.write(ByteArray(PADDING))
        val frames = body.toByteArray()

        val header = ByteArray(10)
        header[0] = 'I'.code.toByte()
        header[1] = 'D'.code.toByte()
        header[2] = '3'.code.toByte()
        header[3] = 3
        header[4] = 0
        header[5] = 0
        header[6] = ((frames.size shr 21) and 0x7F).toByte()
        header[7] = ((frames.size shr 14) and 0x7F).toByte()
        header[8] = ((frames.size shr 7) and 0x7F).toByte()
        header[9] = (frames.size and 0x7F).toByte()

        val out = java.io.ByteArrayOutputStream(frames.size + 10 + (bytes.size - audioStart))
        out.write(header)
        out.write(frames)
        out.write(bytes, audioStart, bytes.size - audioStart)
        return out.toByteArray()
    }

    private val REPLACED = setOf("TIT2", "TPE1", "TALB", "TPE2")

    private fun textFrame(id: String, value: String): ByteArray {
        val body = java.io.ByteArrayOutputStream()
        body.write(1) // encoding: UTF-16 with BOM
        body.write(0xFF)
        body.write(0xFE)
        body.write(value.toByteArray(Charsets.UTF_16LE))
        body.write(0)
        body.write(0)
        val payload = body.toByteArray()

        val frame = java.io.ByteArrayOutputStream()
        frame.write(id.toByteArray(Charsets.ISO_8859_1))
        frame.write((payload.size shr 21) and 0x7F)
        frame.write((payload.size shr 14) and 0x7F)
        frame.write((payload.size shr 7) and 0x7F)
        frame.write(payload.size and 0x7F)
        frame.write(0)
        frame.write(0)
        frame.write(payload)
        return frame.toByteArray()
    }

    private fun syncSafe(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)

    private fun be32(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
}

/**
 * 往「歌曲所在的那个文件夹」写附件：封面 `{歌名}_cover.jpg`、歌词 `{歌名}.lrc`。
 *
 * 这是用户要求的默认行为——封面与歌词跟着音乐文件走，
 * 换台设备、换个播放器，图与词都还在原地。写不进去（只读授权、网盘只读挂载）
 * 时调用方会退回应用私有目录，不影响显示。
 */
class SongSidecar(private val context: Context) {

    suspend fun directoryOf(song: Song): DocumentFile? = withContext(Dispatchers.IO) {
        resolve(song)
    }

    /**
     * [fileName] 已存在则覆盖，不存在则新建。返回是否真的写成功。
     */
    suspend fun write(
        song: Song,
        fileName: String,
        mime: String,
        bytes: ByteArray
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val dir = resolve(song) ?: return@runCatching false
            val target = dir.findFile(fileName) ?: dir.createFile(mime, fileName)
            ?: return@runCatching false
            val stream = runCatching {
                context.contentResolver.openOutputStream(target.uri, "wt")
            }.getOrNull() ?: runCatching {
                context.contentResolver.openOutputStream(target.uri, "w")
            }.getOrNull() ?: return@runCatching false
            stream.use { out ->
                out.write(bytes)
                out.flush()
            }
            true
        }.getOrDefault(false)
    }

    /** 歌曲目录里是否已经有一份同名附件。 */
    suspend fun exists(song: Song, fileName: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { resolve(song)?.findFile(fileName) != null }.getOrDefault(false)
    }

    private fun resolve(song: Song): DocumentFile? {
        val tree = runCatching {
            DocumentFile.fromTreeUri(context, Uri.parse(song.folderUri))
        }.getOrNull() ?: return null
        var dir = tree
        val segments = song.relativePath.split('/').dropLast(1)
        for (segment in segments) {
            val next = dir.findFile(segment) ?: return null
            if (!next.isDirectory) return null
            dir = next
        }
        return dir
    }
}
