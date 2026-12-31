package com.yuyin.echoes.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuyin.echoes.R
import com.yuyin.echoes.data.ThemeMode
import kotlinx.coroutines.delay

/**
 * 启动页 · 三色克制版
 *
 * 宣纸米白底、墨黑行楷大字「余音」、侧后方竖排小字题跋、底部细体英文副标、右下朱红「绕梁」印章。
 * 留白占六成以上，不放插画——名字与文案本身就是画面。
 * 夜间皮肤换成夜色底与「夜深曲未尽」版文案，随主题昼夜切换。
 *
 * 字号与停留时间按「一屏读完」调过：3.4 秒，够看清名字、两行题跋和英文副标。
 */
private val KaiFamily = FontFamily(Font(R.font.echoes_kai))

@Composable
fun SplashScreen(themeMode: ThemeMode, onFinish: () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val paper = if (dark) Color(0xFF12110F) else Color(0xFFF5F1E7)
    val ink = if (dark) Color(0xFFEDE7DA) else Color(0xFF1C1B18)
    val sealRed = if (dark) Color(0xFFD9836C) else Color(0xFFA63A2E)

    val appName = stringResource(R.string.splash_name)
    val tagline = stringResource(
        if (dark) R.string.splash_tagline_night else R.string.splash_tagline_day
    )
    val subtitle = stringResource(R.string.splash_subtitle)
    val sealText = stringResource(R.string.splash_seal)

    // 竖排从右往左读：按每列六字切分，再倒序渲染
    val columns = tagline.chunked(6)

    var entered by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        entered = true
        delay(3400)
        onFinish()
    }

    val alpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 900),
        label = "splashAlpha"
    )
    val rise by animateDpAsState(
        targetValue = if (entered) 0.dp else 14.dp,
        animationSpec = tween(durationMillis = 900),
        label = "splashRise"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(paper)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 40.dp)
                .graphicsLayer {
                    this.alpha = alpha
                    translationY = rise.toPx()
                }
        ) {
            Spacer(Modifier.weight(0.95f))

            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = appName,
                    fontFamily = KaiFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 84.sp,
                    letterSpacing = 6.sp,
                    lineHeight = 100.sp,
                    color = ink
                )
                Row(
                    modifier = Modifier.padding(start = 20.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    columns.reversed().forEach { col ->
                        VerticalLine(text = col, ink = ink)
                    }
                }
            }

            Spacer(Modifier.weight(1.55f))

            Text(
                text = subtitle,
                fontSize = 11.sp,
                letterSpacing = 1.6.sp,
                color = ink.copy(alpha = 0.55f),
                fontWeight = FontWeight.Light
            )

            Spacer(Modifier.height(22.dp))
        }

        // 朱红小印章：刻「绕梁」二字
        SealMark(
            red = sealRed,
            paper = paper,
            text = sealText,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 34.dp, bottom = 34.dp)
        )
    }
}

@Composable
private fun VerticalLine(text: String, ink: Color) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        text.forEach { ch ->
            Text(
                text = ch.toString(),
                fontSize = 13.sp,
                lineHeight = 14.sp,
                color = ink.copy(alpha = 0.72f),
                fontFamily = KaiFamily
            )
        }
    }
}

@Composable
private fun SealMark(red: Color, paper: Color, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .size(46.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(red)
            .border(1.dp, red.copy(alpha = 0.55f), RoundedCornerShape(3.dp)),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        text.take(2).forEach { ch ->
            Text(
                text = ch.toString(),
                fontSize = 10.sp,
                lineHeight = 11.sp,
                color = paper,
                fontFamily = KaiFamily
            )
        }
    }
}
