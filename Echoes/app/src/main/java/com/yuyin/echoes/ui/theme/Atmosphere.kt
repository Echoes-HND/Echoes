package com.yuyin.echoes.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import java.io.File

/**
 * 氛围背景。
 *
 * 参考播放器的做法是「深色半透明 / 浅色半透明」两档底，再叠柔光与动态背景动画；
 * 这里用同一思路，但配色仍是余音的三色：
 * - 暗系取夜色青（#0A1218 → #14323C），对应参考包里那张深青夜景壁纸的调子；
 * - 亮系仍是宣纸米白，只是加了一层极淡的暖光，白得不再是死板一片。
 *
 * 两团柔光以 24 秒为周期缓慢游动，幅度很小，只在静止时看得出来。
 *
 * v1.3 把亮系整体再压一档（#F8F4EB → #F3EEE3，底部 #EBE3D4 → #E7DECE）：
 * 原来的米白在白天直射下偏亮、翻列表久了刺眼；暗系底部也略收一点，
 * 好让提亮后的卡片面（surface）真正浮起来。
 */
@Composable
fun AtmosphereBackground(
    dark: Boolean,
    imageFile: File? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    // 用户自己选的背景图：满屏铺开，再压一层与主题同色的半透明纱，
    // 保证歌名、列表这类文字压在任何照片上都还看得清。
    if (imageFile != null && imageFile.exists() && imageFile.length() > 0L) {
        Box(modifier = modifier.fillMaxSize()) {
            AsyncImage(
                model = imageFile,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (dark) Color(0xB3080D10) else Color(0x9EF3EEE3))
            )
            content()
        }
        return
    }

    val top = if (dark) Color(0xFF080D10) else Color(0xFFF3EEE3)
    val bottom = if (dark) Color(0xFF12303A) else Color(0xFFE7DECE)
    val cool = if (dark) Color(0x4A1E4C5A) else Color(0x14D6CFC0)
    val warm = if (dark) Color(0x30A63A2E) else Color(0x12A63A2E)

    val transition = rememberInfiniteTransition(label = "atmosphere")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .drawBehind {
                val w = size.width
                val h = size.height

                val coolRadius = w * 1.10f
                val coolCenter = Offset(w * 0.10f, h * (0.08f + drift * 0.10f))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(cool, Color.Transparent),
                        center = coolCenter,
                        radius = coolRadius
                    ),
                    radius = coolRadius,
                    center = coolCenter
                )

                val warmRadius = w * 0.90f
                val warmCenter = Offset(w * 0.94f, h * (0.90f - drift * 0.08f))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(warm, Color.Transparent),
                        center = warmCenter,
                        radius = warmRadius
                    ),
                    radius = warmRadius,
                    center = warmCenter
                )
            },
        content = content
    )
}
