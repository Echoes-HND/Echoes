package com.yuyin.echoes.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yuyin.echoes.data.Song
import com.yuyin.echoes.data.formatSampleRate

private enum class SheetMode { MENU, INFO_EDIT, RENAME, INFO, DELETE, REMOVE }

/**
 * 单曲操作面板。
 *
 * 菜单、修改信息、重命名、文件信息、移除与删除确认都挤在同一个 bottom sheet 里切换，
 * 不叠第二层窗口：在低端机上更稳，也不会出现「两个遮罩对不齐」。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongActionSheet(
    song: Song,
    favorite: Boolean,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onUpdateInfo: (String, String, String) -> Unit,
    onRename: (String) -> Unit,
    onShare: () -> Unit,
    onRemoveFromLibrary: () -> Unit,
    onDelete: () -> Unit
) {
    var mode by remember(song.id) { mutableStateOf(SheetMode.MENU) }
    var draft by remember(song.id) {
        mutableStateOf(song.relativePath.substringAfterLast('/').substringBeforeLast('.'))
    }
    var draftTitle by remember(song.id) { mutableStateOf(if (song.title == "未知歌曲") "" else song.title) }
    var draftArtist by remember(song.id) { mutableStateOf(song.artist) }
    var draftAlbum by remember(song.id) { mutableStateOf(song.album) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
        ) {
            when (mode) {
                SheetMode.MENU -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CoverArt(song = song, size = 52.dp, corner = 14.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${song.displayArtist} · ${song.detailText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    SheetItem(
                        icon = if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        title = if (favorite) "取消收藏" else "加入我的最爱",
                        hint = if (favorite) "从「我的最爱」里拿掉" else "收进曲库页的「我的最爱」",
                        accent = favorite,
                        onClick = {
                            onToggleFavorite()
                            onDismiss()
                        }
                    )
                    SheetItem(
                        icon = Icons.Rounded.EditNote,
                        title = "修改信息",
                        hint = "改歌名、艺术家、专辑；MP3 会连文件标签一起写回",
                        onClick = { mode = SheetMode.INFO_EDIT }
                    )
                    SheetItem(
                        icon = Icons.Rounded.Edit,
                        title = "重命名",
                        hint = "改的是文件名，扩展名保持不变",
                        onClick = { mode = SheetMode.RENAME }
                    )
                    SheetItem(
                        icon = Icons.Rounded.Share,
                        title = "发送到…",
                        hint = "微信、蓝牙、网盘等系统支持的去处",
                        onClick = {
                            onShare()
                            onDismiss()
                        }
                    )
                    SheetItem(
                        icon = Icons.Rounded.Info,
                        title = "文件信息",
                        hint = "格式、采样率、码率、路径",
                        onClick = { mode = SheetMode.INFO }
                    )
                    SheetItem(
                        icon = Icons.Rounded.PlaylistRemove,
                        title = "从列表移除",
                        hint = "只在「余音」里不显示，音乐文件还留在原处",
                        onClick = { mode = SheetMode.REMOVE }
                    )
                    SheetItem(
                        icon = Icons.Rounded.DeleteOutline,
                        title = "从设备删除",
                        hint = "直接从音乐文件夹里删掉这个文件",
                        danger = true,
                        onClick = { mode = SheetMode.DELETE }
                    )
                }

                SheetMode.INFO_EDIT -> EditInfoContent(
                    title = draftTitle,
                    artist = draftArtist,
                    album = draftAlbum,
                    onTitleChange = { draftTitle = it },
                    onArtistChange = { draftArtist = it },
                    onAlbumChange = { draftAlbum = it },
                    onCancel = { mode = SheetMode.MENU },
                    onConfirm = {
                        if (draftTitle.isNotBlank() || draftArtist.isNotBlank() || draftAlbum.isNotBlank()) {
                            onUpdateInfo(draftTitle.trim(), draftArtist.trim(), draftAlbum.trim())
                            onDismiss()
                        }
                    }
                )

                SheetMode.REMOVE -> RemoveContent(
                    song = song,
                    onCancel = { mode = SheetMode.MENU },
                    onConfirm = {
                        onRemoveFromLibrary()
                        onDismiss()
                    }
                )

                SheetMode.RENAME -> RenameContent(
                    draft = draft,
                    onDraftChange = { draft = it },
                    onCancel = { mode = SheetMode.MENU },
                    onConfirm = {
                        val value = draft
                        if (value.isNotBlank()) {
                            onRename(value)
                            onDismiss()
                        }
                    }
                )

                SheetMode.INFO -> InfoContent(song = song, onBack = { mode = SheetMode.MENU })

                SheetMode.DELETE -> DeleteContent(
                    song = song,
                    onCancel = { mode = SheetMode.MENU },
                    onConfirm = {
                        onDelete()
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun SheetItem(
    icon: ImageVector,
    title: String,
    hint: String,
    danger: Boolean = false,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    val color = when {
        danger -> MaterialTheme.colorScheme.error
        accent -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = color)
            Text(
                text = hint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EditInfoContent(
    title: String,
    artist: String,
    album: String,
    onTitleChange: (String) -> Unit,
    onArtistChange: (String) -> Unit,
    onAlbumChange: (String) -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Text(text = "修改信息", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "MP3 会先存一份应用内覆盖，再把 ID3 标签写回文件；" +
                "其他格式只在「余音」里改显示，文件一个字节都不动。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            singleLine = true,
            label = { Text("歌名") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = artist,
            onValueChange = onArtistChange,
            singleLine = true,
            label = { Text("艺术家") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = album,
            onValueChange = onAlbumChange,
            singleLine = true,
            label = { Text("专辑") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
            TextButton(onClick = onCancel) { Text("取消") }
            TextButton(onClick = onConfirm) { Text("保存") }
        }
    }
}

@Composable
private fun RemoveContent(song: Song, onCancel: () -> Unit, onConfirm: () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Text(text = "从列表移除", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "「${song.title}」会从这个列表里消失，音乐文件本身不会被删，" +
                "还在原来的文件夹里；下次「重新扫描」它会再出现。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
            TextButton(onClick = onCancel) { Text("算了") }
            TextButton(onClick = onConfirm) { Text("不再显示") }
        }
    }
}

@Composable
private fun RenameContent(
    draft: String,
    onDraftChange: (String) -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Text(text = "重命名", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "只改主文件名，扩展名会原样保留。改名后需要重新扫一次曲库。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            singleLine = true,
            label = { Text("文件名") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
            TextButton(onClick = onCancel) { Text("取消") }
            TextButton(onClick = onConfirm, enabled = draft.isNotBlank()) { Text("确定") }
        }
    }
}

@Composable
private fun InfoContent(song: Song, onBack: () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Text(text = "文件信息", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        InfoRow("标题", song.title)
        InfoRow("艺术家", song.displayArtist)
        InfoRow("专辑", song.displayAlbum)
        InfoRow("格式", song.format)
        InfoRow("采样率", formatSampleRate(song.sampleRate).ifBlank { "未知" })
        InfoRow("码率", if (song.bitrateKbps > 0) "${song.bitrateKbps} kbps" else "未知")
        InfoRow("时长", song.durationText)
        InfoRow("大小", song.sizeText)
        InfoRow("相对路径", song.relativePath)
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
            TextButton(onClick = onBack) { Text("返回") }
        }
    }
}

@Composable
private fun DeleteContent(song: Song, onCancel: () -> Unit, onConfirm: () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Text(text = "删除文件", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "「${song.title}」会从音乐文件夹里真的被删掉，不进回收站，删了找不回来。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = song.relativePath,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
            TextButton(onClick = onCancel) { Text("算了") }
            TextButton(onClick = onConfirm) {
                Text("删除", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
