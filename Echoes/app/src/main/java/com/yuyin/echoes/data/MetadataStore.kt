package com.yuyin.echoes.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.metaDataStore by preferencesDataStore(name = "melody_meta")

/** 一首歌在本应用里被改过的显示信息；空串表示沿用文件里的原值。 */
data class SongMeta(
    val title: String = "",
    val artist: String = "",
    val album: String = ""
) {
    val isEmpty: Boolean get() = title.isBlank() && artist.isBlank() && album.isBlank()
}

/**
 * 歌曲「显示信息」的覆盖层。
 *
 * 为什么单独存一层、而不是每次都改文件：改标签要整文件读写，遇上只读目录、
 * 云盘、或者非 MP3 的容器就写不进去，一失败就会把曲库搞成两套真相。
 * 所以这里存「应用内覆盖」，永远生效、永远可回退；能写文件标签的（MP3）
 * 由 [SongEditor.writeTags] 顺手写一份回文件，写不进去也不影响显示。
 *
 * 序列化不用 JSON：一行一条，字段用 U+0002 分隔，行间用 U+0001，
 * 因为 SAF 的 URI 里有 `/` 与 `:`，逗号分隔会打架。
 */
class MetadataStore(private val context: Context) {

    private object Keys {
        val map = stringPreferencesKey("meta_map")
    }

    val overrides: Flow<Map<String, SongMeta>> = context.metaDataStore.data.map { prefs ->
        prefs[Keys.map].orEmpty()
            .split('\u0001')
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split('\u0002')
                if (parts.size < 4 || parts[0].isBlank()) {
                    null
                } else {
                    parts[0] to SongMeta(parts[1], parts[2], parts[3])
                }
            }
            .toMap()
    }

    suspend fun put(id: String, meta: SongMeta) {
        context.metaDataStore.edit { prefs ->
            val current = read(prefs[Keys.map])
            val next = if (meta.isEmpty) current - id else current + (id to meta)
            prefs[Keys.map] = write(next)
        }
    }

    suspend fun remove(id: String) {
        context.metaDataStore.edit { prefs ->
            val current = read(prefs[Keys.map])
            prefs[Keys.map] = write(current - id)
        }
    }

    fun apply(song: Song, meta: SongMeta?): Song {
        if (meta == null || meta.isEmpty) return song
        return song.copy(
            title = meta.title.ifBlank { song.title },
            artist = meta.artist.ifBlank { song.artist },
            album = meta.album.ifBlank { song.album }
        )
    }

    fun applyAll(songs: List<Song>, meta: Map<String, SongMeta>): List<Song> {
        if (meta.isEmpty()) return songs
        return songs.map { apply(it, meta[it.id]) }
    }

    private fun read(raw: String?): Map<String, SongMeta> =
        raw.orEmpty()
            .split('\u0001')
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split('\u0002')
                if (parts.size < 4 || parts[0].isBlank()) null
                else parts[0] to SongMeta(parts[1], parts[2], parts[3])
            }
            .toMap()

    private fun write(map: Map<String, SongMeta>): String =
        map.entries.joinToString("\u0001") { (id, meta) ->
            listOf(id, meta.title, meta.artist, meta.album).joinToString("\u0002")
        }
}
