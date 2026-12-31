package com.yuyin.echoes.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.yuyin.echoes.data.Song
import com.yuyin.echoes.data.SortMode
import com.yuyin.echoes.data.formatSize
import com.yuyin.echoes.ui.components.CoverArt
import com.yuyin.echoes.ui.components.LibraryTabs
import com.yuyin.echoes.ui.components.SongRow
import java.io.File
import java.text.Collator
import java.util.Locale

/** 一位歌手：名字 + 名下的歌（按歌手字段自动归好的「文件夹」）。 */
data class ArtistGroup(val name: String, val songs: List<Song>) {
    val totalMs: Long get() = songs.sumOf { it.durationMs }
    val totalSize: Long get() = songs.sumOf { it.sizeBytes }
    val albumCount: Int get() = songs.map { it.displayAlbum }.distinct().size
    val head: Song get() = songs.first()
}

/**
 * 按歌手分组：同歌手的歌自动并成一摞，未知歌手也占一摞。
 *
 * 排法与「歌曲」页同一个键（`SortMode`）：
 * 按字母顺序 / 按艺术家 → 歌手名走 ICU 拼音；按标题 → 原样字典序；
 * 按时长 / 大小 → 整摞的总量从多到少。
 * 曲库页右上角换排序，这一页跟着换，不用两处各设一遍。
 */
fun groupArtists(songs: List<Song>, sortMode: SortMode = SortMode.TITLE): List<ArtistGroup> {
    val groups = songs.groupBy { it.displayArtist }
        .map { ArtistGroup(it.key, it.value) }
    val byName: (ArtistGroup) -> String = { it.name.lowercase() }
    return when (sortMode) {
        SortMode.TITLE, SortMode.ARTIST -> groups.sortedBy(byName)
        SortMode.ALPHABET -> {
            val collator = Collator.getInstance(Locale.CHINA)
            groups.sortedWith(compareBy(collator) { it.name })
        }
        SortMode.DURATION -> groups.sortedByDescending { it.totalMs }
        SortMode.SIZE -> groups.sortedByDescending { it.totalSize }
    }
}

/**
 * 「歌手」页：曲库右滑两下到这儿（歌曲 → 最爱 → 歌手）。
 *
 * 同歌手的歌自动归拢成一摞，看起来就是一排歌手文件夹。
 * 右上角那个键在「九宫格」与「列表」之间换，选择记在本地设置里，下次进来照旧。
 * 点一摞进去看曲目，可以听这位歌手的全部，也能把别的歌手动归到这儿 ——
 * 归歌手只写应用内的元数据覆盖，不动音频文件本身。
 */
@Composable
fun ArtistsScreen(
    songs: List<Song>,
    currentId: String,
    tab: Int,
    grid: Boolean,
    sortMode: SortMode,
    coverFiles: Map<String, File>,
    onSelectTab: (Int) -> Unit,
    onToggleLayout: () -> Unit,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onEnsureCover: (Song) -> Unit,
    onEdit: (Song) -> Unit,
    onAssignArtist: (List<Song>, String) -> Unit
) {
    var openedName by rememberSaveable { mutableStateOf<String?>(null) }
    var addOpen by remember { mutableStateOf(false) }
    val artists = remember(songs, sortMode) { groupArtists(songs, sortMode) }
    val opened = artists.firstOrNull { it.name == openedName }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibraryTabs(selected = tab, onSelect = onSelectTab, modifier = Modifier.weight(1f))
            IconButton(onClick = onToggleLayout) {
                Icon(
                    imageVector = if (grid) Icons.AutoMirrored.Rounded.ViewList
                    else Icons.Rounded.GridView,
                    contentDescription = if (grid) "换成列表" else "换成九宫格",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        when {
            artists.isEmpty() -> EmptyArtists()
            opened == null -> Column(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = "${artists.size} 位歌手 · ${songs.size} 首 · 点开看曲目",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp)
                )
                Spacer(Modifier.height(10.dp))
                if (grid) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(artists, key = { it.name }) { artist ->
                            ArtistCell(
                                artist = artist,
                                coverFile = coverFiles[artist.head.id],
                                onEnsureCover = onEnsureCover,
                                onOpen = { openedName = artist.name },
                                onPlayAll = { onPlaySongs(artist.songs, 0) }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(artists, key = { _, artist -> artist.name }) { _, artist ->
                            ArtistRow(
                                artist = artist,
                                coverFile = coverFiles[artist.head.id],
                                onEnsureCover = onEnsureCover,
                                onOpen = { openedName = artist.name },
                                onPlayAll = { onPlaySongs(artist.songs, 0) }
                            )
                        }
                    }
                }
            }
            else -> ArtistDetail(
                artist = opened,
                currentId = currentId,
                coverFiles = coverFiles,
                onBack = { openedName = null },
                onPlaySongs = onPlaySongs,
                onEnsureCover = onEnsureCover,
                onEdit = onEdit,
                onAddSongs = { addOpen = true }
            )
        }
    }

    if (addOpen && opened != null) {
        AssignSongsDialog(
            artistName = opened.name,
            allSongs = songs,
            onDismiss = { addOpen = false },
            onConfirm = { picked ->
                addOpen = false
                onAssignArtist(picked, opened.name)
            }
        )
    }
}

// ---------- 九宫格 ----------

@Composable
private fun ArtistCell(
    artist: ArtistGroup,
    coverFile: File?,
    onEnsureCover: (Song) -> Unit,
    onOpen: () -> Unit,
    onPlayAll: () -> Unit
) {
    LaunchedEffect(artist.head.id) {
        if (coverFile == null) onEnsureCover(artist.head)
    }
    Column(
        modifier = Modifier.clickable(onClick = onOpen),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            CoverArt(song = artist.head, size = 96.dp, corner = 14.dp, imageFile = coverFile)
            // 封面右下角那颗小播放键 = 这位歌手全听
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onPlayAll),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "整位歌手播放「${artist.name}」",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = artist.name,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = "${artist.songs.size} 首",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---------- 列表 ----------

@Composable
private fun ArtistRow(
    artist: ArtistGroup,
    coverFile: File?,
    onEnsureCover: (Song) -> Unit,
    onOpen: () -> Unit,
    onPlayAll: () -> Unit
) {
    LaunchedEffect(artist.head.id) {
        if (coverFile == null) onEnsureCover(artist.head)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArt(song = artist.head, size = 52.dp, corner = 12.dp, imageFile = coverFile)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${artist.albumCount} 张专辑 · ${artist.songs.size} 首 · ${formatSize(artist.totalSize)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        IconButton(onClick = onPlayAll, modifier = Modifier.size(38.dp)) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "整位歌手播放「${artist.name}」",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

// ---------- 这位歌手名下的曲目 ----------

@Composable
private fun ArtistDetail(
    artist: ArtistGroup,
    currentId: String,
    coverFiles: Map<String, File>,
    onBack: () -> Unit,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onEnsureCover: (Song) -> Unit,
    onEdit: (Song) -> Unit,
    onAddSongs: () -> Unit
) {
    val minutes = artist.totalMs / 60_000L
    val span = if (minutes >= 60) "${minutes / 60} 小时 ${minutes % 60} 分" else "$minutes 分钟"
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "回到歌手列表",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${artist.albumCount} 张专辑 · ${artist.songs.size} 首 · $span",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { onPlaySongs(artist.songs, 0) }) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "全部播放",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onAddSongs) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "把歌归到这位歌手名下",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(Modifier.height(4.dp))

        LazyColumn(
            contentPadding = PaddingValues(bottom = 12.dp),
            modifier = Modifier.weight(1f)
        ) {
            itemsIndexed(artist.songs, key = { _, song -> song.id }) { index, song ->
                SongRow(
                    song = song,
                    isCurrent = song.id == currentId,
                    coverFile = coverFiles[song.id],
                    onEnsureCover = onEnsureCover,
                    onClick = { onPlaySongs(artist.songs, index) },
                    onMore = { onEdit(song) }
                )
            }
        }

        Text(
            text = "点右侧「＋」可把别的歌归到这位歌手名下；只改应用内记录，不动音频文件。",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun EmptyArtists() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(64.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "还没有歌手",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "扫描进来的歌会按各自的艺术家自动归堆，同一位歌手就是同一摞。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** 勾歌归歌手的弹窗：默认只列「不是这位歌手」的歌，勾好一次写进覆盖表。 */
@Composable
private fun AssignSongsDialog(
    artistName: String,
    allSongs: List<Song>,
    onDismiss: () -> Unit,
    onConfirm: (List<Song>) -> Unit
) {
    var picked by remember { mutableStateOf<Set<String>>(emptySet()) }
    val candidates = remember(allSongs, artistName) {
        allSongs.filter { it.displayArtist != artistName }
            .sortedBy { it.title.lowercase() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "归入「$artistName」",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "勾选要归过来的歌。只改应用内的艺术家记录，原文件不动。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                if (candidates.isEmpty()) {
                    Text(
                        text = "曲库里没有别的歌可以并过来了。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                        itemsIndexed(candidates, key = { _, song -> song.id }) { _, song ->
                            val checked = song.id in picked
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        picked = if (checked) picked - song.id else picked + song.id
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = checked, onCheckedChange = { on ->
                                    picked = if (on) picked + song.id else picked - song.id
                                })
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${song.displayArtist} · ${song.displayAlbum}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = picked.isNotEmpty(),
                        onClick = { onConfirm(candidates.filter { it.id in picked }) }
                    ) {
                        Text(if (picked.isEmpty()) "归入" else "归入 ${picked.size} 首")
                    }
                }
            }
        }
    }
}
