package com.yuyin.echoes.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.favoriteDataStore by preferencesDataStore(name = "melody_favorites")

/**
 * 「我的最爱」。
 *
 * 只存歌曲 id（也就是 SAF 文档 URI）：换封面、改文件名之外的信息都不影响收藏关系。
 * 存 id 而不是下标，是因为曲库每次重扫的顺序都可能变。
 */
class FavoritesStore(private val context: Context) {

    private val key = stringPreferencesKey("favorite_ids")

    val favorites: Flow<Set<String>> = context.favoriteDataStore.data.map { prefs ->
        prefs[key].orEmpty()
            .split(SEPARATOR)
            .filter { it.isNotBlank() }
            .toSet()
    }

    /** 返回 true 表示这次是「加入」，false 表示「取消」。 */
    suspend fun toggle(id: String): Boolean {
        var added = false
        context.favoriteDataStore.edit { prefs ->
            val current = prefs[key].orEmpty().split(SEPARATOR).filter { it.isNotBlank() }
            added = id !in current
            val next = if (added) current + id else current - id
            prefs[key] = next.joinToString(SEPARATOR)
        }
        return added
    }

    suspend fun remove(id: String) {
        context.favoriteDataStore.edit { prefs ->
            val current = prefs[key].orEmpty().split(SEPARATOR).filter { it.isNotBlank() }
            prefs[key] = (current - id).joinToString(SEPARATOR)
        }
    }

    private companion object {
        /** SAF URI 里带 / 和 :，用不可见控制符做分隔最安全。 */
        const val SEPARATOR = "\u0001"
    }
}
