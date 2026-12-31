package com.yuyin.echoes.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.yuyin.echoes.data.Song
import java.io.File

/**
 * 列表与播放页统一用这个取封面：
 * 有真实封面文件就贴图，没有则落到内置八款封套之一（见 BuiltInCovers）。
 * 这里绝不发起 IO —— 列表滚动不会因为封面请求而卡。
 */
@Composable
fun CoverArt(
    song: Song,
    size: Dp,
    corner: Dp = 12.dp,
    imageFile: File? = null
) {
    if (imageFile != null) {
        AsyncImage(
            model = imageFile,
            contentDescription = "${song.title} 封面",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(corner))
        )
    } else {
        BuiltInCover(song = song, size = size, corner = corner)
    }
}

@Composable
fun EmptyCoverPlaceholder(size: Dp, corner: Dp = 12.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(size * 0.4f)
        )
    }
}
