package com.yuyin.echoes.ui.components

import android.icu.text.Transliterator
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 列表右侧那条竖直细胶囊：A → Z（外加「#」）按列表当前顺序排。
 *
 * v1.5.2 改成「独占一列」：宽度加到 34dp，高度交给外层 `fillMaxHeight()`，
 * 与歌曲列表上下齐平；字母在条内均分空格，屏幕越高越松快。
 * 点一下跳到该字母的第一首，按住往下拖可以连续滑。
 *
 * 字母取自歌名：英文取首字母，中文用 ICU 的 Han-Latin 转拼音再取首字母
 * （`晴天` → Q，`夜曲` → Y），不会全挤到「#」里。
 */
@Composable
fun AlphabetBar(
    anchors: Map<Char, Int>,
    firstVisibleIndex: Int,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (anchors.isEmpty()) return
    val letters = remember(anchors) { anchors.keys.toList() }
    val active = remember(anchors, firstVisibleIndex) {
        letters.lastOrNull { anchors.getValue(it) <= firstVisibleIndex } ?: letters.first()
    }
    var barHeight by remember { mutableIntStateOf(0) }
    val shape = RoundedCornerShape(14.dp)

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .clip(shape)
            .onSizeChanged { barHeight = it.height }
            .pointerInput(letters, barHeight) {
                fun pickAt(y: Float) {
                    if (barHeight <= 0) return
                    val index = ((y / barHeight) * letters.size).toInt()
                        .coerceIn(0, letters.lastIndex)
                    onPick(anchors.getValue(letters[index]))
                }
                detectVerticalDragGestures(
                    onDragStart = { offset -> pickAt(offset.y) },
                    onVerticalDrag = { change, _ -> pickAt(change.position.y) }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(vertical = 6.dp, horizontal = 2.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            letters.forEach { letter ->
                val isActive = letter == active
                Box(
                    modifier = Modifier
                        .width(30.dp)
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            if (isActive) MaterialTheme.colorScheme.primary else Color.Transparent
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onPick(anchors.getValue(letter)) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = letter.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            lineHeight = 10.sp
                        ),
                        color = if (isActive) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private val hanLatin: Transliterator? by lazy {
    runCatching { Transliterator.getInstance("Han-Latin") }.getOrNull()
}

/** 取一个字母：英文直接取首字母，中文转拼音取首字母，拿不到归「#」。 */
fun letterOf(title: String): Char {
    val c = title.trimStart().firstOrNull() ?: return '#'
    if (c in 'A'..'Z') return c
    if (c in 'a'..'z') return c.uppercaseChar()
    if (c.code < 128) return '#'
    val latin = hanLatin?.transliterate(c.toString())?.trim()
    val first = latin?.firstOrNull() ?: return '#'
    return when {
        first in 'A'..'Z' -> first
        first in 'a'..'z' -> first.uppercaseChar()
        else -> '#'
    }
}

/** 按列表当前顺序建「字母 -> 首个下标」，重复字母只取第一次出现。 */
fun buildAnchors(songs: List<com.yuyin.echoes.data.Song>): Map<Char, Int> {
    val map = LinkedHashMap<Char, Int>()
    songs.forEachIndexed { index, song ->
        val letter = letterOf(song.title)
        if (!map.containsKey(letter)) map[letter] = index
    }
    return map
}
