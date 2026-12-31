package com.yuyin.echoes.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.yuyin.echoes.R
import com.yuyin.echoes.data.FontStyle
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 界面字体。
 *
 * 宋体走系统衬线（Android 自带 Noto Serif，零成本）；
 * 行楷（芒种至盛夏始两万行楷）与颜体（颜真卿《多宝塔碑》）随包内置，
 * 都是两万字级的完整字集，歌名里出现生僻字也不会掉字。
 *
 * v1.5.2 加了第四档「自定义」：从手机里挑一个 ttf / otf，
 * 复制进应用私有目录后由 [rememberCustomFont] 在 IO 线程解析成 FontFamily。
 */
val KaiFamily: FontFamily = FontFamily(Font(R.font.echoes_kai))
val YanFamily: FontFamily = FontFamily(Font(R.font.echoes_yan))

fun fontFamilyFor(style: FontStyle, custom: FontFamily? = null): FontFamily = when (style) {
    FontStyle.SERIF -> FontFamily.Serif
    FontStyle.KAI -> KaiFamily
    FontStyle.YAN -> YanFamily
    FontStyle.CUSTOM -> custom ?: FontFamily.Serif
}

/** 从文件加载 ttf/otf；文件不在、太小或解析失败都返回 null，调用方回落到宋体。 */
fun loadFontFamily(file: File): FontFamily? = runCatching {
    if (!file.exists() || file.length() < 1024L) return@runCatching null
    FontFamily(Font(file = file))
}.getOrNull()

/** 在 IO 线程加载自定义字体，路径一变就重载；加载期间先按 null（宋体）显示，不会白屏。 */
@Composable
fun rememberCustomFont(path: String): FontFamily? {
    var family by remember(path) { mutableStateOf<FontFamily?>(null) }
    LaunchedEffect(path) {
        family = if (path.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) { loadFontFamily(File(path)) }
        }
    }
    return family
}
