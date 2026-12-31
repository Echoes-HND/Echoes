package com.yuyin.echoes.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

private val Context.libraryDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "melody_library")

/**
 * 本地音乐库：负责「用户指定的文件夹」持久化，以及通过 SAF 递归扫描音频文件。
 * 扫描时一次性读取标题/艺术家/专辑/时长/码率/采样率，列表因此可以直接展示详细信息。
 */
class MusicLibrary(private val context: Context) {

    private val foldersKey = stringPreferencesKey("folders")
    private val cacheFile: File get() = File(context.filesDir, "library_cache.json")

    // ---------- 文件夹 ----------

    suspend fun folders(): List<FolderInfo> {
        val raw = context.libraryDataStore.data.first()[foldersKey].orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val obj = array.optJSONObject(index) ?: return@mapNotNull null
                val uri = obj.optString("uri")
                if (uri.isBlank()) null else FolderInfo(uri, obj.optString("name"))
            }
        }.getOrDefault(emptyList())
    }

    suspend fun addFolder(uri: Uri): FolderInfo {
        val current = folders()
        val name = runCatching { DocumentFile.fromTreeUri(context, uri)?.name }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment.orEmpty()
        val info = FolderInfo(uri.toString(), name)
        if (current.none { it.uri == info.uri }) {
            saveFolders(current + info)
        }
        return info
    }

    suspend fun removeFolder(uriString: String): List<FolderInfo> {
        val remaining = folders().filterNot { it.uri == uriString }
        saveFolders(remaining)
        return remaining
    }

    private suspend fun saveFolders(list: List<FolderInfo>) {
        val array = JSONArray()
        list.forEach { folder ->
            array.put(JSONObject().apply {
                put("uri", folder.uri)
                put("name", folder.name)
            })
        }
        context.libraryDataStore.edit { prefs ->
            prefs[foldersKey] = array.toString()
        }
    }

    // ---------- 扫描 ----------

    suspend fun scanFolder(
        folder: FolderInfo,
        onProgress: (Int) -> Unit = {}
    ): List<Song> = withContext(Dispatchers.IO) {
        val tree = runCatching { DocumentFile.fromTreeUri(context, Uri.parse(folder.uri)) }
            .getOrNull()
            ?: throw IllegalStateException("无法访问「${folder.name}」，授权可能已失效，请在文件夹页重新添加")

        val files = ArrayList<Pair<DocumentFile, String>>()
        walk(tree, "", files, 0)
        if (files.isEmpty()) return@withContext emptyList()

        // 相对路径 -> 文档，用于配同名字幕（.lrc）
        val byPath = HashMap<String, DocumentFile>(files.size * 2)
        files.forEach { (doc, rel) -> byPath[rel.lowercase(Locale.US)] = doc }

        val songs = ArrayList<Song>(files.size)
        files.forEachIndexed { index, (doc, rel) ->
            val song = buildSong(folder.uri, doc, rel, byPath)
            if (song != null) songs.add(song)
            if (index % 25 == 0) onProgress(index)
        }
        onProgress(files.size)
        songs.sortBy { it.title.lowercase(Locale.US) }
        songs
    }

    private fun walk(
        dir: DocumentFile,
        prefix: String,
        out: MutableList<Pair<DocumentFile, String>>,
        depth: Int
    ) {
        if (depth > 24) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        for (child in children) {
            val name = child.name ?: continue
            if (name.startsWith(".")) continue
            val rel = if (prefix.isEmpty()) name else "$prefix/$name"
            if (child.isDirectory) {
                walk(child, rel, out, depth + 1)
            } else if (AudioFormats.isSupported(name)) {
                out.add(child to rel)
            }
        }
    }

    private fun buildSong(
        folderUri: String,
        doc: DocumentFile,
        rel: String,
        byPath: Map<String, DocumentFile>
    ): Song? {
        val uri = doc.uri
        val fileName = doc.name ?: rel.substringAfterLast('/')
        val extension = fileName.substringAfterLast('.', "").uppercase(Locale.US)
        var title = fileName.substringBeforeLast('.')
        var artist = ""
        var album = ""
        var durationMs = 0L
        var bitrate = 0

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
                ?.let { title = it }
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                ?: ""
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: ""
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull() ?: 0
        } catch (_: Throwable) {
            // 损坏或非标准容器：仍按文件名收录，播放时再给出错误提示
        } finally {
            runCatching { retriever.release() }
        }

        val tech = readTechInfo(context, uri)
        if (bitrate <= 0) bitrate = tech.bitrateKbps
        if (bitrate > 1000) bitrate /= 1000

        val size = runCatching { doc.length() }.getOrDefault(0L)
        if (bitrate <= 0 && durationMs > 0L && size > 0L) {
            bitrate = ((size * 8L) / durationMs).toInt()
        }

        val dirPart = rel.substringBeforeLast('/', "")
        val baseName = if (dirPart.isEmpty()) fileName.substringBeforeLast('.')
        else "$dirPart/${fileName.substringBeforeLast('.')}"
        val lrcUri = byPath["$baseName.lrc".lowercase(Locale.US)]?.uri?.toString()

        return Song(
            id = uri.toString(),
            uri = uri.toString(),
            title = title.ifBlank { fileName.substringBeforeLast('.') },
            artist = artist.trim(),
            album = album.trim(),
            durationMs = durationMs,
            sizeBytes = size,
            format = extension,
            sampleRate = tech.sampleRate,
            bitrateKbps = bitrate.coerceAtLeast(0),
            folderUri = folderUri,
            relativePath = rel,
            lrcUri = lrcUri
        )
    }

    // ---------- 缓存 ----------

    suspend fun loadCache(): List<Song> = withContext(Dispatchers.IO) {
        val file = cacheFile
        if (!file.exists() || file.length() == 0L) return@withContext emptyList()
        runCatching {
            val array = JSONArray(file.readText(Charsets.UTF_8))
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { Song.fromJson(it) }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveCache(songs: List<Song>) = withContext(Dispatchers.IO) {
        runCatching {
            val array = JSONArray()
            songs.forEach { array.put(it.toJson()) }
            cacheFile.writeText(array.toString(), Charsets.UTF_8)
        }
        Unit
    }

    fun clearCache() {
        runCatching { cacheFile.delete() }
    }

    // ---------- 同目录 LRC ----------

    suspend fun findLrc(song: Song): Uri? = withContext(Dispatchers.IO) {
        song.lrcUri?.let { return@withContext Uri.parse(it) }
        val tree = runCatching { DocumentFile.fromTreeUri(context, Uri.parse(song.folderUri)) }
            .getOrNull() ?: return@withContext null
        val segments = song.relativePath.split('/').dropLast(1)
        var dir = tree
        for (segment in segments) {
            val next = dir.findFile(segment) ?: return@withContext null
            if (!next.isDirectory) return@withContext null
            dir = next
        }
        val base = song.relativePath.substringAfterLast('/').substringBeforeLast('.')
        val candidate = dir.findFile("$base.lrc")
            ?: dir.findFile("$base.LRC")
            ?: dir.findFile("$base.Lrc")
        candidate?.uri
    }
}
