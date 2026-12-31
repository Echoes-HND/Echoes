package com.yuyin.echoes.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yuyin.echoes.data.AppIcon
import com.yuyin.echoes.data.AppSettings
import com.yuyin.echoes.data.CoverRepository
import com.yuyin.echoes.data.FavoritesStore
import com.yuyin.echoes.data.FolderInfo
import com.yuyin.echoes.data.FontColor
import com.yuyin.echoes.data.FontStyle
import com.yuyin.echoes.data.LyricLine
import com.yuyin.echoes.data.LyricsRepository
import com.yuyin.echoes.data.MetadataStore
import com.yuyin.echoes.data.MusicLibrary
import com.yuyin.echoes.data.SettingsStore
import com.yuyin.echoes.data.Song
import com.yuyin.echoes.data.SongEditor
import com.yuyin.echoes.data.SongMeta
import com.yuyin.echoes.data.SortMode
import com.yuyin.echoes.data.SoundEffect
import com.yuyin.echoes.data.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File

data class LibraryUiState(
    val folders: List<FolderInfo> = emptyList(),
    val songs: List<Song> = emptyList(),
    val scanning: Boolean = false,
    val scanProgress: Int = 0,
    val query: String = "",
    val sortMode: SortMode = SortMode.TITLE,
    val message: String? = null,
    val error: String? = null
)

data class LyricsUiState(
    val songId: String = "",
    val lines: List<LyricLine> = emptyList(),
    val plain: String = "",
    val source: String = "",
    val loading: Boolean = false,
    val message: String? = null
)

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val settingsStore = SettingsStore(context)
    private val library = MusicLibrary(context)
    private val lyricsRepository = LyricsRepository(context, library)
    private val favoritesStore = FavoritesStore(context)
    private val songEditor = SongEditor(context)
    private val metadataStore = MetadataStore(context)

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    /** 用户改过的显示信息（歌名 / 艺术家 / 专辑）。 */
    val metadata: StateFlow<Map<String, SongMeta>> = metadataStore.overrides
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** 我的最爱：只存 id，界面按曲库顺序筛一遍即可。 */
    val favorites: StateFlow<Set<String>> = favoritesStore.favorites
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /**
     * 已经落到磁盘的封面（song.id -> 文件）。
     *
     * 列表行不再只画内置封套：优先贴真实封面——在线拿到的、内嵌的，都先进这里。
     * 这里不做 IO：只在扫描完成、封面取回、或启动时一次性索引缓存目录。
     */
    private val _coverFiles = MutableStateFlow<Map<String, File>>(emptyMap())
    val coverFiles: StateFlow<Map<String, File>> = _coverFiles.asStateFlow()

    private val coverAttempted = HashSet<String>()
    private val coverGate = Semaphore(3)

    private val _ui = MutableStateFlow(LibraryUiState())
    val ui: StateFlow<LibraryUiState> = _ui.asStateFlow()

    /** 未经显示信息覆盖的原始列表；缓存只存这一份，避免把改过的标题写进扫描结果。 */
    private var rawSongs: List<Song> = emptyList()

    private val _lyrics = MutableStateFlow(LyricsUiState())
    val lyrics: StateFlow<LyricsUiState> = _lyrics.asStateFlow()

    private var scanJob: Job? = null

    init {
        viewModelScope.launch {
            val meta = metadataStore.overrides.first()
            val cached = library.loadCache()
            rawSongs = cached
            if (cached.isNotEmpty()) {
                _ui.update {
                    it.copy(
                        songs = metadataStore.applyAll(cached, meta),
                        scanProgress = cached.size
                    )
                }
                indexCachedCovers(cached)
            }
            val folders = library.folders()
            _ui.update { it.copy(folders = folders) }
            // 有缓存就直接用缓存：进 App 不再每次重扫整库（省掉几秒白等与一次耗电的遍历）。
            // 只有缓存为空——首次使用、清过应用数据、或新增了文件夹——才主动扫一遍；
            // 想强制刷新，设置页与文件夹页都留了「重新扫描」。
            if (folders.isNotEmpty() && cached.isEmpty()) rescan()
        }
    }

    // ---------- 文件夹 ----------

    fun addFolder(uri: Uri) {
        viewModelScope.launch {
            // 先要读写授权：删改文件、往目录里写封面与 .lrc 都要用；
            // 有些网盘只给只读，退回只读授权，功能降级但不至于加不进来。
            val readWrite = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            val granted = runCatching {
                context.contentResolver.takePersistableUriPermission(uri, readWrite)
            }.isSuccess
            if (!granted) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            val folder = library.addFolder(uri)
            _ui.update { state ->
                val folders = if (state.folders.any { it.uri == folder.uri }) state.folders
                else state.folders + folder
                state.copy(folders = folders, message = "已添加「${folder.name}」，开始扫描")
            }
            rescan()
        }
    }

    fun removeFolder(uri: String) {
        viewModelScope.launch {
            val remaining = library.removeFolder(uri)
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    Uri.parse(uri),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            rawSongs = rawSongs.filterNot { it.folderUri == uri }
            _ui.update { state ->
                state.copy(
                    folders = remaining,
                    songs = metadataStore.applyAll(rawSongs, metadata.value),
                    message = "已移除该文件夹"
                )
            }
        }
    }

    // ---------- 扫描 ----------

    fun rescan(onDone: (List<Song>) -> Unit = {}) {
        val folders = _ui.value.folders
        if (folders.isEmpty()) {
            _ui.update { it.copy(songs = emptyList(), scanning = false) }
            return
        }
        if (scanJob?.isActive == true) return
        scanJob = viewModelScope.launch {
            _ui.update { it.copy(scanning = true, scanProgress = 0, error = null) }
            val all = ArrayList<Song>()
            try {
                folders.forEach { folder ->
                    val songs = library.scanFolder(folder) { done ->
                        _ui.update { state -> state.copy(scanProgress = all.size + done) }
                    }
                    all.addAll(songs)
                }
                library.saveCache(all)
                val snapshot = all.toList()
                rawSongs = snapshot
                _ui.update {
                    it.copy(
                        songs = metadataStore.applyAll(snapshot, metadata.value),
                        scanning = false,
                        scanProgress = snapshot.size,
                        message = "新曲入库，共拾得 ${snapshot.size} 支。"
                    )
                }
                indexCachedCovers(snapshot)
                onDone(snapshot)
            } catch (throwable: Throwable) {
                _ui.update {
                    it.copy(scanning = false, error = throwable.message ?: "扫描失败，请检查文件夹是否仍可访问")
                }
            }
        }
    }

    // ---------- 列表控制 ----------

    fun setQuery(query: String) {
        _ui.update { it.copy(query = query) }
    }

    fun setSortMode(mode: SortMode) {
        _ui.update { it.copy(sortMode = mode) }
    }

    fun consumeMessage() {
        _ui.update { it.copy(message = null) }
    }

    fun clearError() {
        _ui.update { it.copy(error = null) }
    }

    // ---------- 外观与音效 ----------

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun setFontStyle(style: FontStyle) {
        viewModelScope.launch { settingsStore.setFontStyle(style) }
    }

    fun setFontColor(color: FontColor) {
        viewModelScope.launch { settingsStore.setFontColor(color) }
    }

    /** 切到自定义档时顺手把参数带上，省一次点击。 */
    fun setSoundEffect(effect: SoundEffect) {
        viewModelScope.launch { settingsStore.setSoundEffect(effect) }
    }

    fun setCustomBass(value: Int) {
        viewModelScope.launch { settingsStore.setCustomBass(value) }
    }

    fun setCustomClarity(value: Int) {
        viewModelScope.launch { settingsStore.setCustomClarity(value) }
    }

    /** 歌手页排布：九宫格 / 列表，写进本地设置，下次进来还是上次那种。 */
    fun setArtistGrid(grid: Boolean) {
        viewModelScope.launch { settingsStore.setArtistGrid(grid) }
    }

    /**
     * 把挑中的几首歌归到某个歌手名下：只动艺术家字段，歌名与专辑原样保留。
     * 走的是应用内元数据覆盖（`MetadataStore`），不改动音频文件本身 ——
     * 因此不碰用户的原文件，也不会因为改写标签让播放器卡一下。
     */
    fun assignArtist(songs: List<Song>, artist: String) {
        val name = artist.trim()
        if (name.isBlank() || songs.isEmpty()) return
        viewModelScope.launch {
            songs.forEach { song ->
                metadataStore.put(
                    song.id,
                    SongMeta(song.title.trim(), name, song.album.trim())
                )
            }
            val merged = metadataStore.overrides.first()
            _ui.update {
                it.copy(
                    songs = metadataStore.applyAll(rawSongs, merged),
                    message = "已把 ${songs.size} 首歌归到「$name」名下"
                )
            }
        }
    }

    // ---------- 歌词 ----------

    fun loadLyrics(song: Song, force: Boolean = false) {
        if (!force) {
            val current = _lyrics.value
            val alreadyLoaded = current.songId == song.id && (
                current.loading || current.lines.isNotEmpty() ||
                    current.plain.isNotBlank() || current.message != null
                )
            if (alreadyLoaded) return
        }
        viewModelScope.launch {
            _lyrics.value = LyricsUiState(songId = song.id, loading = true)
            val result = runCatching { lyricsRepository.load(song) }.getOrNull()
            _lyrics.value = when {
                result == null -> LyricsUiState(songId = song.id, message = "没有找到歌词，可以手动放一个同名 .lrc")
                result.instrumental -> LyricsUiState(
                    songId = song.id,
                    source = result.source,
                    message = "纯音乐，无歌词"
                )
                result.lines.isEmpty() && result.plain.isBlank() -> LyricsUiState(
                    songId = song.id,
                    message = "没有找到歌词"
                )
                else -> LyricsUiState(
                    songId = song.id,
                    lines = result.lines,
                    plain = result.plain,
                    source = result.source
                )
            }
        }
    }

    fun resetLyrics() {
        _lyrics.value = LyricsUiState()
    }

    // ---------- 缓存 ----------

    fun clearCoverCache() {
        CoverRepository.clear(context)
        _ui.update { it.copy(message = "封面缓存已清空") }
    }

    // ---------- 我的最爱 ----------

    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            val added = favoritesStore.toggle(song.id)
            _ui.update {
                it.copy(
                    message = if (added) "已加入我的最爱「${song.title}」" else "已从我的最爱移除"
                )
            }
        }
    }

    // ---------- 单曲操作 ----------

    fun shareSong(song: Song) {
        songEditor.share(song)
    }

    fun renameSong(song: Song, newBaseName: String) {
        val wasFavorite = song.id in favorites.value
        val parent = song.relativePath.substringBeforeLast('/', "")
        viewModelScope.launch {
            songEditor.rename(song, newBaseName)
                .onSuccess { text ->
                    _ui.update { it.copy(message = text) }
                    // 改名后文档 URI 会变，收藏得跟着搬到新 id 上
                    rescan { songs ->
                        if (!wasFavorite) return@rescan
                        val extension = song.relativePath.substringAfterLast('/')
                            .substringAfterLast('.', "")
                        val fileName = if (extension.isBlank()) {
                            newBaseName.trim()
                        } else {
                            "${newBaseName.trim()}.$extension"
                        }
                        val relative = if (parent.isBlank()) fileName else "$parent/$fileName"
                        val target = songs.firstOrNull {
                            it.folderUri == song.folderUri && it.relativePath == relative
                        } ?: return@rescan
                        viewModelScope.launch {
                            favoritesStore.remove(song.id)
                            favoritesStore.toggle(target.id)
                        }
                    }
                }
                .onFailure { error ->
                    _ui.update { it.copy(error = error.message ?: "重命名失败") }
                }
        }
    }

    fun deleteSong(song: Song) {
        viewModelScope.launch {
            songEditor.delete(song)
                .onSuccess { text ->
                    favoritesStore.remove(song.id)
                    metadataStore.remove(song.id)
                    rawSongs = rawSongs.filterNot { it.id == song.id }
                    library.saveCache(rawSongs)
                    _ui.update {
                        it.copy(
                            songs = metadataStore.applyAll(rawSongs, metadata.value),
                            message = text
                        )
                    }
                }
                .onFailure { error ->
                    _ui.update { it.copy(error = error.message ?: "删除失败") }
                }
        }
    }

    /** 只从本应用的列表里拿掉，不动磁盘上的文件。下次「重新扫描」还会回来。 */
    fun removeFromLibrary(song: Song) {
        viewModelScope.launch {
            favoritesStore.remove(song.id)
            rawSongs = rawSongs.filterNot { it.id == song.id }
            library.saveCache(rawSongs)
            _ui.update {
                it.copy(
                    songs = metadataStore.applyAll(rawSongs, metadata.value),
                    message = "已从列表移除「${song.title}」，文件还在原处"
                )
            }
        }
    }

    /**
     * 改显示信息：先落应用内覆盖（所有格式都生效、永远可回退），
     * MP3 再顺手把 ID3 标签写回文件；写不进去（只读目录、非 MP3）只提示，不报错。
     */
    fun updateSongInfo(song: Song, title: String, artist: String, album: String) {
        val meta = SongMeta(title.trim(), artist.trim(), album.trim())
        viewModelScope.launch {
            metadataStore.put(song.id, meta)
            val merged = metadataStore.overrides.first()
            val shown = metadataStore.applyAll(rawSongs, merged)
                .firstOrNull { it.id == song.id }?.title ?: song.title
            _ui.update { it.copy(songs = metadataStore.applyAll(rawSongs, merged)) }
            val raw = rawSongs.firstOrNull { it.id == song.id } ?: song
            val wrote = songEditor.writeTags(
                raw,
                meta.title.ifBlank { raw.title },
                meta.artist.ifBlank { raw.artist },
                meta.album.ifBlank { raw.album }
            )
            _ui.update {
                it.copy(
                    message = if (wrote.isSuccess) {
                        "「$shown」的信息已更新，并写回文件标签"
                    } else {
                        "「$shown」已在本应用内改好；${wrote.exceptionOrNull()?.message ?: "文件没动"}"
                    }
                )
            }
        }
    }

    // ---------- 封面索引 ----------

    /** 一次性把已有封面文件索引进内存，列表行直接用，不在 composition 里碰磁盘。 */
    private fun indexCachedCovers(songs: List<Song>) {
        viewModelScope.launch(Dispatchers.IO) {
            val map = HashMap<String, File>(songs.size)
            songs.forEach { song ->
                CoverRepository.cached(context, song)?.let { map[song.id] = it }
            }
            _coverFiles.value = map
        }
    }

    /**
     * 让某一行的封面去联网取一次：优先级是缓存 → 在线 → 内嵌（见 CoverRepository）。
     * 只对可见行调用，最多 3 个并发，取过的 id 不再重试，列表滚动不会被网络拖住。
     */
    fun ensureCover(song: Song) {
        if (_coverFiles.value.containsKey(song.id)) return
        val first = synchronized(coverAttempted) { coverAttempted.add(song.id) }
        if (!first) return
        viewModelScope.launch {
            coverGate.withPermit {
                val file = runCatching { CoverRepository.ensure(context, song) }.getOrNull()
                if (file != null) {
                    _coverFiles.update { it + (song.id to file) }
                }
            }
        }
    }

    // ---------- 桌面图标与自定义背景 ----------

    fun setAppIcon(icon: AppIcon) {
        viewModelScope.launch {
            settingsStore.setAppIcon(icon)
            AppIcon.apply(context, icon)
            _ui.update {
                it.copy(message = "图标已定为「${icon.label}」，桌面若没变可稍等或回桌面看一眼")
            }
        }
    }

    fun setCustomBackground(uri: Uri) {
        viewModelScope.launch {
            val target = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(context.filesDir, "custom_background.img")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                    }
                    file
                }.getOrNull()
            }
            if (target == null || !target.exists() || target.length() == 0L) {
                _ui.update { it.copy(error = "这张图读不出来，换一张试试") }
                return@launch
            }
            settingsStore.setBackgroundPath(target.absolutePath)
            _ui.update { it.copy(message = "背景已换成你选的图") }
        }
    }

    fun clearCustomBackground() {
        viewModelScope.launch {
            settingsStore.setBackgroundPath("")
            withContext(Dispatchers.IO) {
                runCatching { File(context.filesDir, "custom_background.img").delete() }
            }
            _ui.update { it.copy(message = "已恢复默认氛围背景") }
        }
    }

    // ---------- 自定义字体 ----------

    /**
     * 从手机里挑的 ttf/otf：复制进应用私有目录（`filesDir/fonts/custom_font.ttf`），
     * 再把字体样式切到「自定义」。固定文件名，重复选择直接覆盖，不会越选越占空间。
     */
    fun setCustomFont(uri: Uri) {
        viewModelScope.launch {
            val name = withContext(Dispatchers.IO) { queryDisplayName(uri) } ?: "自定义字体.ttf"
            val target = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.filesDir, "fonts").apply { mkdirs() }
                    val file = File(dir, "custom_font.ttf")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                    }
                    file
                }.getOrNull()
            }
            if (target == null || !target.exists() || target.length() < 1024L) {
                _ui.update { it.copy(error = "这个字体文件读不出来，换一个 ttf / otf 试试") }
                return@launch
            }
            settingsStore.setCustomFont(target.absolutePath, name)
            _ui.update { it.copy(message = "字体已换成「$name」") }
        }
    }

    fun clearCustomFont() {
        viewModelScope.launch {
            settingsStore.clearCustomFont()
            withContext(Dispatchers.IO) {
                runCatching { File(File(context.filesDir, "fonts"), "custom_font.ttf").delete() }
            }
            _ui.update { it.copy(message = "已回到宋体") }
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }.getOrNull()
}
