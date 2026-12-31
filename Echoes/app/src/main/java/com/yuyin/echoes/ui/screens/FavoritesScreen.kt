package com.yuyin.echoes.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yuyin.echoes.data.Song
import com.yuyin.echoes.ui.components.AlphabetBar
import com.yuyin.echoes.ui.components.LibraryTabs
import com.yuyin.echoes.ui.components.SongRow
import com.yuyin.echoes.ui.components.buildAnchors
import java.io.File
import kotlinx.coroutines.launch

/**
 * 「最爱」：曲库页右滑（或点顶部「最爱」两个字）进来。
 * 页签与曲库共用一排文字，列表与曲库同一套行样式，行尾同样带「⋮」，
 * 收藏里的歌也能改信息、重命名、删除、发送。
 */
@Composable
fun FavoritesScreen(
    songs: List<Song>,
    currentId: String,
    tab: Int,
    coverFiles: Map<String, File>,
    onSelectTab: (Int) -> Unit,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onEnsureCover: (Song) -> Unit,
    onEdit: (Song) -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val anchors = remember(songs) { buildAnchors(songs) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LibraryTabs(
                selected = tab,
                onSelect = onSelectTab,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (songs.isEmpty()) "还没收起一支曲子" else "${songs.size} 首 · 左滑回「歌曲」",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp)
        )

        Spacer(Modifier.height(10.dp))

        if (songs.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 44.dp),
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
                        imageVector = Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "空空如也，先去挑几支心上曲。",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "播放页右上角有一颗心，点下去就收进这里；列表行尾的「⋮」里也能加。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Row(modifier = Modifier.weight(1f)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                        SongRow(
                            song = song,
                            isCurrent = song.id == currentId,
                            favorite = true,
                            coverFile = coverFiles[song.id],
                            onEnsureCover = onEnsureCover,
                            onClick = { onPlaySongs(songs, index) },
                            onMore = { onEdit(song) }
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
