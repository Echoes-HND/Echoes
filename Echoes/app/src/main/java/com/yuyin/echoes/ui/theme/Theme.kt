package com.yuyin.echoes.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.yuyin.echoes.data.FontColor
import com.yuyin.echoes.data.FontStyle
import com.yuyin.echoes.data.ThemeMode

/**
 * 余音 · 两套皮肤，共用一套配色逻辑：
 * - 明亮：宣纸米白底 + 墨黑字 + 朱红作唯一强调色，整套只有三个颜色
 * - 暗系：夜色近黑底 + 提亮的朱红，夜里不刺眼
 * 强调色只出现在「正在播放」、主按钮与选中态，其余交给中性色，界面因此克制。
 *
 * v1.3 的两处调整：
 * 1. 亮系底色整体压暗一档（#F5F1E7 → #F0EADD），白得不再刺眼，长时间翻列表更柔和；
 * 2. 暗系把卡片面（surface）从 #131A1E 提到 #19242A，与背景 #0A1013 拉开明显层级，
 *    设置页那种「卡片贴在背景上看不出边界」的问题就此解决。
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFFA63A2E),          // 朱红（印章色）
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF0D8D1),
    onPrimaryContainer = Color(0xFF44100A),
    secondary = Color(0xFF6B665C),        // 墨灰
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3DCCC),
    onSecondaryContainer = Color(0xFF1C1B18),
    background = Color(0xFFF0EADD),       // 宣纸米白（压暗一档）
    onBackground = Color(0xFF1C1B18),     // 墨黑
    surface = Color(0xFFF9F5EE),
    onSurface = Color(0xFF1C1B18),
    surfaceVariant = Color(0xFFE6DFD1),
    onSurfaceVariant = Color(0xFF6B665C),
    outline = Color(0xFFCFC7B7),
    outlineVariant = Color(0xFFDDD6C7),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFDE8972),
    onPrimary = Color(0xFF3A0F08),
    primaryContainer = Color(0xFF5A241B),
    onPrimaryContainer = Color(0xFFF6D7CE),
    secondary = Color(0xFFA8A297),
    onSecondary = Color(0xFF2A2722),
    secondaryContainer = Color(0xFF2E393F),
    onSecondaryContainer = Color(0xFFE7E0D3),
    background = Color(0xFF0A1013),       // 夜墨偏青（对照参考包的夜色壁纸）
    onBackground = Color(0xFFE8E3D6),
    surface = Color(0xFF19242A),          // 卡片面提亮，与背景拉开层级
    onSurface = Color(0xFFE8E3D6),
    surfaceVariant = Color(0xFF223038),
    onSurfaceVariant = Color(0xFFA2B0B6),
    outline = Color(0xFF36474F),
    outlineVariant = Color(0xFF26343B),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

/**
 * 标题与歌词走用户选的字体（默认宋体），标签类小字仍用系统无衬线 ——
 * 小字号用毛笔体容易发糊，阅读类信息交给更清楚的字面。
 */
private fun typographyFor(family: FontFamily): Typography = Typography(
    headlineSmall = TextStyle(
        fontFamily = family,
        fontSize = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp
    ),
    titleLarge = TextStyle(fontFamily = family, fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontFamily = family, fontSize = 16.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontFamily = family, fontSize = 14.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontFamily = family, fontSize = 15.sp),
    bodyMedium = TextStyle(fontSize = 13.5.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp)
)

@Composable
fun EchoesTheme(
    themeMode: ThemeMode,
    fontStyle: FontStyle = FontStyle.SERIF,
    fontColor: FontColor = FontColor.INK,
    customFont: FontFamily? = null,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    // 字色只改「正文主色」这一层：卡片标题、列表歌名一起跟着变，
    // 次要信息（onSurfaceVariant）仍保持中性灰，层次不会被拉平。
    val ink = Color(fontColor.argb(dark))
    val base = if (dark) DarkColors else LightColors
    val colors = if (fontColor == FontColor.INK) base else base.copy(onBackground = ink, onSurface = ink)

    MaterialTheme(
        colorScheme = colors,
        typography = typographyFor(fontFamilyFor(fontStyle, customFont)),
        content = content
    )
}
