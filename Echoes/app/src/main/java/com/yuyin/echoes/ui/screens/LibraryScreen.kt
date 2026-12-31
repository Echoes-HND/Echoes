package com.yuyin.echoes.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yuyin.echoes.data.Song
import com.yuyin.echoes.data.SortMode
import com.yuyin.echoes.data.formatSize
import com.yuyin.echoes.data.sortedByAlphabet
import com.yuyin.echoes.ui.LibraryUiState
import com.yuyin.echoes.ui.components.AlphabetBar
import com.yuyin.echoes.ui.components.LibraryTabs
import com.yuyin.echoes.ui.components.SongRow
import com.yuyin.echoes.ui.components.buildAnchors
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    ui: LibraryUiState,
    currentId: String,
    favorites: Set<String>,
    tab: Int,
    coverFiles: Map<String, File>,
    onSelectTab: (Int) -> Unit,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onEnsureCover: (Song) -> Unit,
    onAddFolder: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSortChange: (SortMode) -> Unit,
    onRescan: () -> Unit,
    onEditSong: (Song) -> Unit
) {
    val filtered = remember(ui.songs, ui.query, ui.sortMode) {
        val keyword = ui.query.trim()
        val matched = if (keyword.isEmpty()) ui.songs else ui.songs.filter { song ->
            song.title.contains(keyword, true) ||
                song.artist.contains(keyword, true) ||
                song.album.contains(keyword, true) ||
                song.relativePath.contains(keyword, true)
        }
        when (ui.sortMode) {
            SortMode.TITLE -> matched.sortedBy { it.title.lowercase() }
            SortMode.ARTIST -> matched.sortedWith(
                compareBy({ it.artist.lowercase() }, { it.title.lowercase() })
            )
            SortMode.DURATION -> matched.sortedByDescending { it.durationMs }
            SortMode.SIZE -> matched.sortedByDescending { it.sizeBytes }
            SortMode.ALPHABET -> matched.sortedByAlphabet()
        }
    }

    val totalSize = remember(ui.songs) { ui.songs.sumOf { it.sizeBytes } }
    val totalDuration = remember(ui.songs) { ui.songs.sumOf { it.durationMs } }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val anchors = remember(filtered) { buildAnchors(filtered) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibraryTabs(
                selected = tab,
                onSelect = onSelectTab,
                modifier = Modifier.weight(1f)
            )
            SortMenu(current = ui.sortMode, onSelect = onSortChange)
            IconButton(onClick = onRescan, enabled = !ui.scanning) {
                if (ui.scanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "重新扫描",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = summaryText(ui, totalSize, totalDuration),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp)
        )

        Spacer(Modifier.height(10.dp))
        SearchBar(query = ui.query, onQueryChange = onQueryChange)

        if (ui.scanning) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "正在扫描… 已发现 ${ui.scanProgress} 首",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        when {
            ui.songs.isEmpty() && !ui.scanning -> EmptyLibrary(
                modifier = Modifier.weight(1f),
                hasFolders = ui.folders.isNotEmpty(),
                onAddFolder = onAddFolder
            )
            ui.songs.isEmpty() -> Box(modifier = Modifier.weight(1f))
            filtered.isEmpty() -> Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Text(
                    text = "没有匹配「${ui.query}」的歌曲",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            else -> Row(modifier = Modifier.weight(1f)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp)
                ) {
                    itemsIndexed(filtered, key = { _, song -> song.id }) { index, song ->
                        SongRow(
                            song = song,
                            isCurrent = song.id == currentId,
                            favorite = song.id in favorites,
                            coverFile = coverFiles[song.id],
                            onEnsureCover = onEnsureCover,
                            onClick = { onPlaySongs(filtered, index) },
                            onMore = { onEditSong(song) }
                        )
                    }
                }
                if (anchors.size > 1) {
                    AlphabetBar(
                        anchors = anchors,
                        firstVisibleIndex = listState.firstVisibleItemIndex,
                        onPick = { target -> scope.launch { listState.scrollToItem(target) } },
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(34.dp)
                            .padding(top = 4.dp, bottom = 4.dp, end = 4.dp)
                    )
                }
            }
        }
    }
}

private fun summaryText(ui: LibraryUiState, totalSize: Long, totalDuration: Long): String {
    if (ui.songs.isEmpty()) return "还没有歌曲，先添加一个文件夹"
    val builder = StringBuilder()
    builder.append("${ui.songs.size} 首")
    if (ui.folders.isNotEmpty()) builder.append(" · ${ui.folders.size} 个文件夹")
    if (totalSize > 0L) builder.append(" · ${formatSize(totalSize)}")
    if (totalDuration > 0L) builder.append(" · ${formatTotalDuration(totalDuration)}")
    return builder.toString()
}

private fun formatTotalDuration(ms: Long): String {
    val minutes = ms / 60_000L
    return if (minutes >= 60L) "${minutes / 60} 小时 ${minutes % 60} 分" else "${minutes} 分钟"
}

@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "搜索歌名、艺术家、专辑或路径",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(24.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "清空",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun SortMenu(current: SortMode, onSelect: (SortMode) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "排序方式",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            SortMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(mode.label) },
                    onClick = {
                        onSelect(mode)
                        expanded = false
                    },
                    trailingIcon = {
                        if (mode == current) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun EmptyLibrary(
    modifier: Modifier,
    hasFolders: Boolean,
    onAddFolder: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (hasFolders) "这个文件夹里没有找到音频文件" else "曲库尚空，拾几支曲子回来吧。",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (hasFolders) "确认文件夹里是 MP3、FLAC、M4A、OGG、WAV 等格式，然后点右上角重新扫描"
            else "选一个存放音乐的文件夹，应用只会读取你指定的目录",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        Button(onClick = onAddFolder) {
            Text(if (hasFolders) "再添加一个文件夹" else "选择文件夹")
        }
    }
}
