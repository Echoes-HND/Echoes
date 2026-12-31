package com.yuyin.echoes.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yuyin.echoes.data.Song
import kotlin.math.abs

/**
 * 内置封面（v1.3）。
 *
 * 以前取不到封面就画一个「渐变底 + 音符图标」，一眼就知道是缺图。
 * 现在改成八款画出来的封套：三色系统里的朱红、墨、黛青、松绿、暗金、月白，
 * 按歌名+艺术家哈希分配到其中一款 —— 同一首歌永远拿到同一张，
 * 曲库里看上去像八张风格统一、但各不相同的专辑封面，而不是一排占位符。
 */
private val SEAL = Color(0xFFA63A2E)
private val SEAL_DEEP = Color(0xFF6B2119)
private val INK = Color(0xFF191A1C)
private val INK_DEEP = Color(0xFF0C0D0F)
private val DAI = Color(0xFF33555F)
private val DAI_DEEP = Color(0xFF16262C)
private val PINE = Color(0xFF3C5544)
private val PINE_DEEP = Color(0xFF1A2921)
private val GOLD = Color(0xFF8A6A2C)
private val GOLD_DEEP = Color(0xFF463512)
private val CREAM = Color(0xFFEDE7DA)

/** 同一首歌固定落到同一款封套。 */
fun builtInCoverIndex(song: Song): Int {
    val key = "${song.title}|${song.displayArtist}|${song.displayAlbum}"
    return abs(key.hashCode()) % VARIANT_COUNT
}

private const val VARIANT_COUNT = 8

@Composable
fun BuiltInCover(
    song: Song,
    size: Dp,
    corner: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val variant = builtInCoverIndex(song)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawVariant(variant, seed = song.title.hashCode())
        }
    }
}

/** 只画内容不裁形状，给黑胶中间那块圆形贴纸复用。 */
@Composable
fun BuiltInCoverCanvas(song: Song, modifier: Modifier = Modifier) {
    val variant = builtInCoverIndex(song)
    Canvas(modifier = modifier) {
        drawVariant(variant, seed = song.title.hashCode())
    }
}

private fun DrawScope.drawVariant(index: Int, seed: Int) {
    val w = this.size.width
    val h = this.size.height
    val unit = minOf(w, h)

    when (index) {
        // 0 · 朱红斜纹
        0 -> {
            drawRect(
                Brush.linearGradient(listOf(SEAL, SEAL_DEEP), Offset(0f, 0f), Offset(w, h))
            )
            repeat(4) { i ->
                val x = w * (0.16f + i * 0.26f)
                drawLine(
                    color = CREAM.copy(alpha = 0.35f),
                    start = Offset(x, 0f),
                    end = Offset(x - h * 0.55f, h),
                    strokeWidth = unit * 0.012f
                )
            }
            drawCircle(
                color = CREAM.copy(alpha = 0.9f),
                radius = unit * 0.06f,
                center = Offset(w * 0.78f, h * 0.22f)
            )
        }

        // 1 · 墨底同心环
        1 -> {
            drawRect(INK_DEEP)
            drawCircle(
                color = CREAM.copy(alpha = 0.85f),
                radius = unit * 0.33f,
                center = center,
                style = Stroke(width = unit * 0.014f)
            )
            drawCircle(color = SEAL, radius = unit * 0.19f, center = center)
            drawCircle(color = INK_DEEP, radius = unit * 0.05f, center = center)
        }

        // 2 · 黛青立柱
        2 -> {
            drawRect(
                Brush.linearGradient(listOf(DAI, DAI_DEEP), Offset(0f, 0f), Offset(w, h))
            )
            repeat(5) { i ->
                val factor = (((seed shr (i * 3)) and 0x7) / 7f)
                val barHeight = h * (0.28f + factor * 0.52f)
                drawRect(
                    color = if (i == 2) SEAL.copy(alpha = 0.92f) else CREAM.copy(alpha = 0.78f),
                    topLeft = Offset(w * (0.10f + i * 0.17f), h - barHeight),
                    size = Size(w * 0.072f, barHeight)
                )
            }
        }

        // 3 · 松绿弧线
        3 -> {
            drawRect(PINE)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(PINE_DEEP, PINE),
                    center = Offset(w * 0.3f, h * 0.25f),
                    radius = unit * 0.9f
                ),
                radius = unit * 0.9f,
                center = Offset(w * 0.3f, h * 0.25f)
            )
            repeat(3) { i ->
                drawArc(
                    color = CREAM.copy(alpha = 0.5f - i * 0.1f),
                    startAngle = 200f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(w * 0.5f - unit * (0.18f + i * 0.1f), h * 0.5f - unit * (0.18f + i * 0.1f)),
                    size = Size(unit * (0.36f + i * 0.2f), unit * (0.36f + i * 0.2f)),
                    style = Stroke(width = unit * 0.01f)
                )
            }
        }

        // 4 · 暗金点阵
        4 -> {
            drawRect(
                Brush.verticalGradient(listOf(GOLD, GOLD_DEEP))
            )
            val step = unit * 0.13f
            var y = step * 0.6f
            var row = 0
            while (y < h) {
                var x = step * 0.6f
                while (x < w) {
                    val radius = if (((row + (x / step).toInt()) and 1) == 0) step * 0.10f else step * 0.045f
                    drawCircle(
                        color = CREAM.copy(alpha = 0.55f),
                        radius = radius,
                        center = Offset(x, y)
                    )
                    x += step
                }
                y += step
                row++
            }
        }

        // 5 · 月白之上的远山
        5 -> {
            drawRect(CREAM)
            drawCircle(
                color = SEAL.copy(alpha = 0.85f),
                radius = unit * 0.10f,
                center = Offset(w * 0.72f, h * 0.28f)
            )
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, h)
                lineTo(w * 0.20f, h * 0.55f)
                lineTo(w * 0.40f, h * 0.78f)
                lineTo(w * 0.62f, h * 0.42f)
                lineTo(w, h * 0.85f)
                lineTo(w, h)
                close()
            }
            drawPath(path, color = DAI.copy(alpha = 0.85f))
            val second = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, h)
                lineTo(w * 0.30f, h * 0.74f)
                lineTo(w * 0.58f, h * 0.92f)
                lineTo(w, h * 0.70f)
                lineTo(w, h)
                close()
            }
            drawPath(second, color = INK.copy(alpha = 0.72f))
        }

        // 6 · 墨底朱红三角
        6 -> {
            drawRect(INK)
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.5f, h * 0.12f)
                lineTo(w * 0.88f, h * 0.82f)
                lineTo(w * 0.12f, h * 0.82f)
                close()
            }
            drawPath(path, color = SEAL)
            drawLine(
                color = INK.copy(alpha = 0.9f),
                start = Offset(w * 0.5f, h * 0.12f),
                end = Offset(w * 0.5f, h * 0.82f),
                strokeWidth = unit * 0.012f
            )
        }

        // 7 · 渐变细网格
        else -> {
            drawRect(
                Brush.linearGradient(listOf(SEAL_DEEP, INK_DEEP, DAI_DEEP), Offset(0f, 0f), Offset(w, h))
            )
            val lines = 6
            repeat(lines + 1) { i ->
                val offset = w * i / lines
                drawLine(
                    color = CREAM.copy(alpha = 0.16f),
                    start = Offset(offset, 0f),
                    end = Offset(offset, h),
                    strokeWidth = unit * 0.004f
                )
                val y = h * i / lines
                drawLine(
                    color = CREAM.copy(alpha = 0.16f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = unit * 0.004f
                )
            }
            drawCircle(
                color = CREAM.copy(alpha = 0.88f),
                radius = unit * 0.13f,
                center = Offset(w * 0.5f, h * 0.46f)
            )
        }
    }
}
