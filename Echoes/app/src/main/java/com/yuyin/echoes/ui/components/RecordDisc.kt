package com.yuyin.echoes.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.yuyin.echoes.data.Song
import java.io.File

/**
 * 黑胶唱片。
 *
 * 盘面是画出来的，不是图片：黑底 + 密排同心沟槽 + 一道斜向反光，
 * 中间贴当前封面，最中心留一个轴孔。
 *
 * v1.3 起，没取到在线封面时不再画「渐变 + 音符」的占位块，
 * 而是把内置封套（BuiltInCovers 的同一款）裁成圆形贴上去 ——
 * 盘心看上去就是一张真的专辑标签，和曲库列表里的封面也是同一张。
 *
 * 播放时以 48 度/秒匀速转动（比真机 33⅓ 转慢一点，久看不晕），暂停即停。
 */
@Composable
fun RecordDisc(
    song: Song,
    size: Dp,
    imageFile: File? = null,
    playing: Boolean = false,
    modifier: Modifier = Modifier
) {
    var angle by remember(song.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(playing, song.id) {
        if (!playing) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - last) / 1_000_000_000.0
            angle = ((angle + seconds * 48.0).toFloat()) % 360f
            last = now
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .shadow(elevation = 26.dp, shape = CircleShape, clip = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().rotate(angle)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = this.size.minDimension / 2f
                val center = this.center

                drawCircle(color = Color(0xFF0B0B0C), radius = radius, center = center)
                drawCircle(color = Color(0xFF141416), radius = radius * 0.985f, center = center)

                var groove = radius * 0.965f
                var index = 0
                while (groove > radius * 0.40f) {
                    drawCircle(
                        color = if (index % 2 == 0) Color(0x14FFFFFF) else Color(0x0C000000),
                        radius = groove,
                        center = center,
                        style = Stroke(width = 1f)
                    )
                    groove -= radius * 0.0125f
                    index++
                }

                drawCircle(
                    brush = Brush.sweepGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.10f to Color(0x26FFFFFF),
                            0.22f to Color.Transparent,
                            0.55f to Color.Transparent,
                            0.64f to Color(0x1AFFFFFF),
                            0.74f to Color.Transparent,
                            1.00f to Color.Transparent
                        ),
                        center = center
                    ),
                    radius = radius,
                    center = center
                )

                // 唱片中间的标签环，封面贴在这上面
                drawCircle(color = Color(0xFF0A0A0B), radius = radius * 0.245f, center = center)
            }

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(size * 0.44f)
                    .clip(CircleShape)
            ) {
                if (imageFile != null) {
                    AsyncImage(
                        model = imageFile,
                        contentDescription = "${song.title} 封面",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    BuiltInCoverCanvas(song = song, modifier = Modifier.fillMaxSize())
                }
            }

            // 中心轴孔
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(size * 0.042f)
                    .clip(CircleShape)
                    .background(Color(0xFF0B0B0C))
            )
        }
    }
}
