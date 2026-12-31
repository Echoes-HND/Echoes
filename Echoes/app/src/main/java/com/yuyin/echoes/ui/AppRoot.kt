package com.yuyin.echoes.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yuyin.echoes.data.Song
import com.yuyin.echoes.playback.PlayerManager
import com.yuyin.echoes.ui.components.MiniPlayer
import com.yuyin.echoes.ui.components.SongActionSheet
import com.yuyin.echoes.ui.screens.ArtistsScreen
import com.yuyin.echoes.ui.screens.FavoritesScreen
import com.yuyin.echoes.ui.screens.FoldersScreen
import com.yuyin.echoes.ui.screens.LibraryScreen
import com.yuyin.echoes.ui.screens.PlayerScreen
import com.yuyin.echoes.ui.screens.SettingsScreen
import com.yuyin.echoes.ui.theme.AtmosphereBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private const val TAB_LIBRARY = 0
private const val TAB_FOLDERS = 1
private const val TAB_SETTINGS = 2

@Composable
fun AppRoot(vm: LibraryViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val playback by PlayerManager.state.collectAsStateWithLifecycle()
    val lyrics by vm.lyrics.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val coverFiles by vm.coverFiles.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(TAB_LIBRARY) }
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    var editingSong by remember { mutableStateOf<Song?>(null) }

    // 曲库这一排横向分页：歌曲 → 右滑 → 最爱 → 再右滑 → 专辑，左滑逐页回来
    val libraryPager = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    val currentSong = remember(ui.songs, playback.mediaId) {
        ui.songs.firstOrNull { it.id == playback.mediaId }
    }
    val favoriteSongs = remember(ui.songs, favorites) {
        ui.songs.filter { it.id in favorites }
    }
    val backgroundImage = remember(settings.backgroundPath) {
        settings.backgroundPath
            .takeIf { it.isNotBlank() }
            ?.let { File(it) }
            ?.takeIf { it.exists() && it.length() > 0L }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) vm.addFolder(uri)
    }

    val backgroundPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.setCustomBackground(uri)
    }

    // 自定义字体：机型对 font/* 的识别五花八门，索性放开成 */*，读不到再给出提示
    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.setCustomFont(uri)
    }

    // 播放中的歌曲被移除或列表被清空时，自动退出全屏播放页
    LaunchedEffect(showPlayer, currentSong) {
        if (showPlayer && currentSong == null) showPlayer = false
    }

    // 播放当前歌曲时加载歌词
    LaunchedEffect(currentSong?.id) {
        currentSong?.let { vm.loadLyrics(it) }
    }

    BackHandler(enabled = showPlayer) { showPlayer = false }
    BackHandler(
        enabled = !showPlayer && tab == TAB_LIBRARY && libraryPager.currentPage > 0
    ) {
        val target = (libraryPager.currentPage - 1).coerceAtLeast(0)
        scope.launch { libraryPager.animateScrollToPage(target) }
    }

    // 轻提示：优先展示播放错误，其次展示操作结果
    val bannerText = playback.error ?: ui.message
    LaunchedEffect(bannerText) {
        if (bannerText == null) return@LaunchedEffect
        delay(if (playback.error != null) 4200L else 2600L)
        if (playback.error != null) PlayerManager.clearError() else vm.consumeMessage()
    }

    AtmosphereBackground(
        dark = MaterialTheme.colorScheme.background.luminance() < 0.5f,
        imageFile = backgroundImage
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                when (tab) {
                    TAB_LIBRARY -> HorizontalPager(
                        state = libraryPager,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (page) {
                            0 -> LibraryScreen(
                                ui = ui,
                                currentId = playback.mediaId,
                                favorites = favorites,
                                tab = libraryPager.currentPage,
                                coverFiles = coverFiles,
                                onSelectTab = { target ->
                                    scope.launch { libraryPager.animateScrollToPage(target) }
                                },
                                onPlaySongs = { songs, index ->
                                    PlayerManager.playQueue(songs, index)
                                    showPlayer = true
                                },
                                onEnsureCover = vm::ensureCover,
                                onAddFolder = { folderPicker.launch(null) },
                                onQueryChange = vm::setQuery,
                                onSortChange = vm::setSortMode,
                                onRescan = { vm.rescan() },
                                onEditSong = { editingSong = it }
                            )

                            1 -> FavoritesScreen(
                                songs = favoriteSongs,
                                currentId = playback.mediaId,
                                tab = libraryPager.currentPage,
                                coverFiles = coverFiles,
                                onSelectTab = { target ->
                                    scope.launch { libraryPager.animateScrollToPage(target) }
                                },
                                onPlaySongs = { songs, index ->
                                    PlayerManager.playQueue(songs, index)
                                    showPlayer = true
                                },
                                onEnsureCover = vm::ensureCover,
                                onEdit = { editingSong = it }
                            )

                            else -> ArtistsScreen(
                                songs = ui.songs,
                                currentId = playback.mediaId,
                                tab = libraryPager.currentPage,
                                grid = settings.artistGrid,
                                sortMode = ui.sortMode,
                                coverFiles = coverFiles,
                                onSelectTab = { target ->
                                    scope.launch { libraryPager.animateScrollToPage(target) }
                                },
                                onToggleLayout = { vm.setArtistGrid(!settings.artistGrid) },
                                onPlaySongs = { songs, index ->
                                    PlayerManager.playQueue(songs, index)
                                    showPlayer = true
                                },
                                onEnsureCover = vm::ensureCover,
                                onEdit = { editingSong = it },
                                onAssignArtist = vm::assignArtist
                            )
                        }
                    }

                    TAB_FOLDERS -> FoldersScreen(
                        folders = ui.folders,
                        songs = ui.songs,
                        scanning = ui.scanning,
                        onAddFolder = { folderPicker.launch(null) },
                        onRemoveFolder = vm::removeFolder,
                        onRescan = { vm.rescan() }
                    )

                    else -> SettingsScreen(
                        settings = settings,
                        songCount = ui.songs.size,
                        folderCount = ui.folders.size,
                        favoriteCount = favoriteSongs.size,
                        hasCustomBackground = backgroundImage != null,
                        onThemeChange = vm::setThemeMode,
                        onFontStyleChange = vm::setFontStyle,
                        onFontColorChange = vm::setFontColor,
                        onSoundEffectChange = vm::setSoundEffect,
                        onCustomBassChange = vm::setCustomBass,
                        onCustomClarityChange = vm::setCustomClarity,
                        onAppIconChange = vm::setAppIcon,
                        onPickBackground = { backgroundPicker.launch(arrayOf("image/*")) },
                        onClearBackground = vm::clearCustomBackground,
                        customFontName = settings.customFontName,
                        onPickCustomFont = { fontPicker.launch(arrayOf("*/*")) },
                        onClearCustomFont = vm::clearCustomFont,
                        onClearCoverCache = vm::clearCoverCache,
                        onRescan = { vm.rescan() }
                    )
                }
            }

            if (currentSong != null) {
                MiniPlayer(
                    song = currentSong!!,
                    playback = playback,
                    onOpen = { showPlayer = true },
                    onToggle = { PlayerManager.togglePlayPause() },
                    onPrevious = { PlayerManager.previous() },
                    onNext = { PlayerManager.next() }
                )
            }

            BottomBar(selected = tab, onSelect = { tab = it })
        }

        if (showPlayer && currentSong != null) {
            PlayerScreen(
                song = currentSong!!,
                playback = playback,
                lyrics = lyrics,
                isFavorite = currentSong!!.id in favorites,
                backgroundFile = backgroundImage,
                onClose = { showPlayer = false },
                onToggle = { PlayerManager.togglePlayPause() },
                onNext = { PlayerManager.next() },
                onPrevious = { PlayerManager.previous() },
                onSeekFraction = { PlayerManager.seekToFraction(it) },
                onSeekTo = { PlayerManager.seekTo(it) },
                onCyclePlayMode = { PlayerManager.cyclePlayMode() },
                onReloadLyrics = { currentSong?.let { vm.loadLyrics(it, force = true) } },
                onToggleFavorite = { currentSong?.let { vm.toggleFavorite(it) } }
            )
        }

        editingSong?.let { song ->
            SongActionSheet(
                song = song,
                favorite = song.id in favorites,
                onDismiss = { editingSong = null },
                onToggleFavorite = { vm.toggleFavorite(song) },
                onUpdateInfo = { title, artist, album ->
                    vm.updateSongInfo(song, title, artist, album)
                },
                onRename = { newName -> vm.renameSong(song, newName) },
                onShare = { vm.shareSong(song) },
                onRemoveFromLibrary = { vm.removeFromLibrary(song) },
                onDelete = { vm.deleteSong(song) }
            )
        }

        if (bannerText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 24.dp, end = 24.dp, bottom = 96.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (playback.error != null) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.inverseSurface
                ) {
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (playback.error != null) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.inverseOnSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = selected == TAB_LIBRARY,
            onClick = { onSelect(TAB_LIBRARY) },
            icon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = null) },
            label = { Text("曲库") }
        )
        NavigationBarItem(
            selected = selected == TAB_FOLDERS,
            onClick = { onSelect(TAB_FOLDERS) },
            icon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
            label = { Text("文件夹") }
        )
        NavigationBarItem(
            selected = selected == TAB_SETTINGS,
            onClick = { onSelect(TAB_SETTINGS) },
            icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
            label = { Text("设置") }
        )
    }
}
