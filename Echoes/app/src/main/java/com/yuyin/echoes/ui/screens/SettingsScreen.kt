package com.yuyin.echoes.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.yuyin.echoes.R
import com.yuyin.echoes.data.AppIcon
import com.yuyin.echoes.data.AppSettings
import com.yuyin.echoes.data.AudioFormats
import com.yuyin.echoes.data.FontColor
import com.yuyin.echoes.data.FontStyle
import com.yuyin.echoes.data.SoundEffect
import com.yuyin.echoes.data.ThemeMode
import com.yuyin.echoes.ui.theme.fontFamilyFor

/**
 * 设置页（v1.5，液态磨砂玻璃）。
 *
 * 视觉上做了三层：最底是两团跟着色板走的柔和光斑（径向渐变，不用真模糊，
 * 低版本也不会糊成硬边），中间是半透明玻璃卡（顶亮底暗的竖向渐变 + 一圈高光边 +
 * 一道顶部白线），最上是字。卡片不再是「一块实色板贴在背景上」，
 * 而是能透出底下光的磨砂片，暗系也不会和背景糊在一起。
 *
 * 结构上「支持的格式」与「在线歌词与封面」都收进了「关于」，
 * 关于页只留：名称、版本、支持的格式。
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    songCount: Int,
    folderCount: Int,
    favoriteCount: Int,
    hasCustomBackground: Boolean,
    onThemeChange: (ThemeMode) -> Unit,
    onFontStyleChange: (FontStyle) -> Unit,
    onFontColorChange: (FontColor) -> Unit,
    onSoundEffectChange: (SoundEffect) -> Unit,
    onCustomBassChange: (Int) -> Unit,
    onCustomClarityChange: (Int) -> Unit,
    onAppIconChange: (AppIcon) -> Unit,
    onPickBackground: () -> Unit,
    onClearBackground: () -> Unit,
    customFontName: String = "",
    onPickCustomFont: () -> Unit = {},
    onClearCustomFont: () -> Unit = {},
    onClearCoverCache: () -> Unit,
    onRescan: () -> Unit
) {
    val context = LocalContext.current
    val appVersion = remember(context) {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION") info.versionCode.toLong()
            }
            "${info.versionName} · versionCode $code"
        }.getOrDefault("1.5.0")
    }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    // v1.5.1：所有设置项默认折叠，进设置先看到全部标题，想改哪组点哪组
    var appearanceOpen by rememberSaveable { mutableStateOf(false) }
    var fontOpen by rememberSaveable { mutableStateOf(false) }
    var fontColorOpen by rememberSaveable { mutableStateOf(false) }
    var soundOpen by rememberSaveable { mutableStateOf(false) }
    var libraryOpen by rememberSaveable { mutableStateOf(false) }
    var aboutOpen by rememberSaveable { mutableStateOf(false) }
    var formatsOpen by rememberSaveable { mutableStateOf(false) }
    var showUpdateDialog by rememberSaveable { mutableStateOf(false) }
    var showBless by rememberSaveable { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        LiquidGlow(dark = dark)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 28.dp)
        ) {
            Text(
                text = "设置",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "曲终人不散，余音绕梁间。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
            Spacer(Modifier.height(18.dp))

            // ---------- 外观 ----------
            ExpandableCard(
                title = "外观",
                summary = "${settings.themeMode.label} · ${settings.appIcon.label}" +
                    if (hasCustomBackground) " · 自定义背景" else "",
                expanded = appearanceOpen,
                onToggle = { appearanceOpen = !appearanceOpen }
            ) {
                ThemeRow(
                    mode = ThemeMode.LIGHT,
                    icon = Icons.Rounded.LightMode,
                    selected = settings.themeMode == ThemeMode.LIGHT,
                    onClick = { onThemeChange(ThemeMode.LIGHT) }
                )
                RowDivider()
                ThemeRow(
                    mode = ThemeMode.DARK,
                    icon = Icons.Rounded.DarkMode,
                    selected = settings.themeMode == ThemeMode.DARK,
                    onClick = { onThemeChange(ThemeMode.DARK) }
                )
                RowDivider()
                ThemeRow(
                    mode = ThemeMode.SYSTEM,
                    icon = Icons.Rounded.BrightnessAuto,
                    selected = settings.themeMode == ThemeMode.SYSTEM,
                    onClick = { onThemeChange(ThemeMode.SYSTEM) }
                )

                Spacer(Modifier.height(10.dp))
                SectionTitle("桌面图标")
                AppIcon.entries.forEach { icon ->
                    IconOptionRow(
                        icon = icon,
                        selected = settings.appIcon == icon,
                        onClick = { onAppIconChange(icon) }
                    )
                }
                Text(
                    text = "换图标后桌面可能过几秒才刷新；找不到应用时去桌面下拉搜索「余音」。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(10.dp))
                SectionTitle("自定义背景")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Wallpaper,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (hasCustomBackground) "已用你自己的图做背景" else "现在是默认的氛围背景",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "选一张相册里的图，会铺满整屏并压一层同色半透明纱，保证字还看得清。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmallAction("从相册选图", onClick = onPickBackground)
                    if (hasCustomBackground) {
                        SmallAction("恢复默认背景", onClick = onClearBackground)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // ---------- 字体 ----------
            ExpandableCard(
                title = "字体",
                summary = if (settings.fontStyle == FontStyle.CUSTOM && customFontName.isNotBlank()) {
                    "自定义 · $customFontName"
                } else {
                    "${settings.fontStyle.label} · 标题与歌名"
                },
                expanded = fontOpen,
                onToggle = { fontOpen = !fontOpen }
            ) {
                FontStyle.entries.filter { it != FontStyle.CUSTOM }.forEach { style ->
                    FontStyleRow(
                        style = style,
                        selected = settings.fontStyle == style,
                        onClick = { onFontStyleChange(style) }
                    )
                    RowDivider()
                }

                // 自定义字体：没选文件时点一下直接去选，选过就点一下切过去
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (customFontName.isBlank()) onPickCustomFont()
                            else onFontStyleChange(FontStyle.CUSTOM)
                        }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "自定义字体",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (settings.fontStyle == FontStyle.CUSTOM) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (customFontName.isBlank()) "从手机里挑一个 ttf / otf" else customFontName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (customFontName.isBlank()) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SelectionDot(selected = settings.fontStyle == FontStyle.CUSTOM)
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmallAction("选字体文件", onClick = onPickCustomFont)
                    if (customFontName.isNotBlank()) {
                        SmallAction("取消自定义", onClick = onClearCustomFont)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "选中的字体只在本机用：文件会被复制进应用私有目录，卸载即清，原文件不动。" +
                        "字体只管标题、歌名与歌词；标签、说明这类小字仍用系统字，读起来更清楚。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))

            // ---------- 字色 ----------
            ExpandableCard(
                title = "字体颜色",
                summary = settings.fontColor.label,
                expanded = fontColorOpen,
                onToggle = { fontColorOpen = !fontColorOpen }
            ) {
                Column {
                    FontColor.entries.chunked(3).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { color ->
                                ColorSwatch(
                                    color = color,
                                    selected = settings.fontColor == color,
                                    dark = dark,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onFontColorChange(color) }
                                )
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "字色只改正文主色这一层：歌名、卡片标题一起换，次要说明仍保持中性灰。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))

            // ---------- 音效 ----------
            ExpandableCard(
                title = "音效",
                summary = settings.soundEffect.label,
                expanded = soundOpen,
                onToggle = { soundOpen = !soundOpen }
            ) {
                SoundEffect.entries.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { effect ->
                            EffectChip(
                                effect = effect,
                                selected = settings.soundEffect == effect,
                                modifier = Modifier.weight(1f),
                                onClick = { onSoundEffectChange(effect) }
                            )
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Text(
                    text = settings.soundEffect.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                AnimatedVisibility(visible = settings.soundEffect == SoundEffect.CUSTOM) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        RowDivider()
                        LevelSlider(
                            title = "低频",
                            hint = "0 为不动，8 为最沉",
                            value = settings.customBass,
                            onChange = onCustomBassChange
                        )
                        Spacer(Modifier.height(4.dp))
                        LevelSlider(
                            title = "清晰度",
                            hint = "抬起 1–5kHz，认清齿音与弦乐",
                            value = settings.customClarity,
                            onChange = onCustomClarityChange
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // ---------- 音乐库 ----------
            ExpandableCard(
                title = "音乐库",
                summary = "$songCount 首 · $favoriteCount 首收藏 · $folderCount 个文件夹",
                expanded = libraryOpen,
                onToggle = { libraryOpen = !libraryOpen }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "$songCount 首歌曲 · $favoriteCount 首最爱 · $folderCount 个文件夹",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "扫描结果已经存本地：下次打开直接出列表，不再重扫整库。改动文件后可手动重扫一次。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmallAction("重新扫描", onClick = onRescan)
                    SmallAction("清空封面缓存", onClick = onClearCoverCache)
                }
            }

            Spacer(Modifier.height(12.dp))

            // ---------- 关于（只留名称、版本、支持的格式） ----------
            ExpandableCard(
                title = "关于",
                summary = "余音 · Echoes $appVersion",
                expanded = aboutOpen,
                onToggle = { aboutOpen = !aboutOpen }
            ) {
                // 名称与版本居中放大
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "余音 · Echoes",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = fontFamilyFor(settings.fontStyle),
                            fontSize = 26.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = appVersion,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                RowDivider()

                // 版本更新：先把位置留出来，点了说明还没接通道
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showUpdateDialog = true }
                        .padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdateAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "版本更新",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "检查更新",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                RowDivider()

                // 支持格式：本页再折一层，默认收起
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { formatsOpen = !formatsOpen }
                        .padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "支持的格式 · ${AudioFormats.displayList.size} 种",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (formatsOpen) Icons.Rounded.ExpandLess
                        else Icons.Rounded.ExpandMore,
                        contentDescription = if (formatsOpen) "收起" else "展开",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                AnimatedVisibility(visible = formatsOpen) {
                    Column(modifier = Modifier.padding(bottom = 8.dp)) {
                        AudioFormats.displayList.forEach { item ->
                            Text(
                                text = "·  $item",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "APE / WMA / DSD 等需要额外解码器的格式暂不收录。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // ---------- 打赏（最下方，一点就出收款码） ----------
            GlassTapCard(
                title = "打赏",
                summary = "听得开心就添一炷香，不添也一样听",
                icon = Icons.Rounded.Favorite,
                onClick = { showBless = true }
            )

            Spacer(Modifier.height(22.dp))
            Text(
                text = "余音 · Echoes",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (showUpdateDialog) {
            AlertDialog(
                onDismissRequest = { showUpdateDialog = false },
                title = { Text("检查更新") },
                text = {
                    Text(
                        "更新通道还没接上，位置先留着。\n" +
                            "等接上版本服务或应用商店，这里会显示新版本号、更新说明，以及一个「立即更新」按钮。"
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showUpdateDialog = false }) { Text("知道了") }
                }
            )
        }

        if (showBless) {
            Dialog(onDismissRequest = { showBless = false }) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    shadowElevation = 14.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "打赏「余音」",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = fontFamilyFor(settings.fontStyle)
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "左边支付宝，右边微信，扫一扫就好。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Image(
                            painter = painterResource(R.drawable.bless_qr),
                            contentDescription = "收款码",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(Modifier.height(10.dp))
                        TextButton(onClick = { showBless = false }) { Text("收起来") }
                    }
                }
            }
        }
    }
}

/**
 * 两层柔光：不用 Modifier.blur（API 31 以下不生效、边缘会硬），
 * 直接用径向渐变当光斑，任何版本都是软的。
 */
@Composable
private fun LiquidGlow(dark: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .size(320.dp)
                .offset(x = (-100).dp, y = (-80).dp)
                .background(
                    Brush.radialGradient(
                        listOf(primary.copy(alpha = if (dark) 0.30f else 0.20f), Color.Transparent)
                    ),
                    CircleShape
                )
        )
        Box(
            modifier = Modifier
                .size(300.dp)
                .offset(x = 160.dp, y = 190.dp)
                .background(
                    Brush.radialGradient(
                        listOf(tertiary.copy(alpha = if (dark) 0.22f else 0.16f), Color.Transparent)
                    ),
                    CircleShape
                )
        )
        Box(
            modifier = Modifier
                .size(340.dp)
                .offset(x = 40.dp, y = 640.dp)
                .background(
                    Brush.radialGradient(
                        listOf(primary.copy(alpha = if (dark) 0.16f else 0.12f), Color.Transparent)
                    ),
                    CircleShape
                )
        )
    }
}

/**
 * 磨砂玻璃折叠卡：半透明竖向渐变 + 一圈高光边 + 顶部一道白线。
 * 折叠时只留标题与一行摘要，展开才铺内容。
 */
@Composable
private fun ExpandableCard(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(20.dp)
    val glassTop = Color.White.copy(alpha = if (dark) 0.09f else 0.62f)
    val glassBottom = MaterialTheme.colorScheme.surface.copy(alpha = if (dark) 0.40f else 0.56f)
    val edge = BorderStroke(
        width = 0.9.dp,
        brush = Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (dark) 0.30f else 0.90f),
                Color.White.copy(alpha = if (dark) 0.06f else 0.30f),
                MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
            )
        )
    )

    Surface(
        shape = shape,
        color = Color.Transparent,
        border = edge,
        shadowElevation = if (dark) 0.dp else 5.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(glassTop, glassBottom)))
        ) {
            Column {
                // 顶部一道细高光，玻璃的「厚度」全靠它
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (dark) 0.22f else 0.95f),
                                    Color.White.copy(alpha = 0.02f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onToggle)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "收起" else "展开",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                AnimatedVisibility(visible = expanded) {
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        content = content
                    )
                }
            }
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 0.dp, top = 2.dp, bottom = 2.dp),
        thickness = 0.6.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun ThemeRow(
    mode: ThemeMode,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = mode.label, style = MaterialTheme.typography.titleSmall)
            Text(
                text = mode.description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SelectionDot(selected = selected)
    }
}

/** 图标选项：左边是真实图标的小样（底色 + 前景），右边名字与说明。 */
@Composable
private fun IconOptionRow(
    icon: AppIcon,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colorResource(icon.backgroundColorRes)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(icon.foregroundRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = icon.label,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = icon.description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SelectionDot(selected = selected)
    }
}

@Composable
private fun SelectionDot(selected: Boolean) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            )
    )
}

/** 字体选项用该字体本身渲染自己的名字，选之前就知道长什么样。 */
@Composable
private fun FontStyleRow(
    style: FontStyle,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = style.label,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = fontFamilyFor(style),
                fontSize = 21.sp
            ),
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(84.dp)
        )
        Text(
            text = style.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        SelectionDot(selected = selected)
    }
}

@Composable
private fun ColorSwatch(
    color: FontColor,
    selected: Boolean,
    dark: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val swatch = Color(color.argb(dark))
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(swatch)
                .then(
                    if (selected) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    } else {
                        Modifier.border(0.7.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    }
                )
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = color.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun EffectChip(
    effect: SoundEffect,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary
        else Color.White.copy(alpha = 0.10f),
        border = if (selected) null else BorderStroke(0.6.dp, Color.White.copy(alpha = 0.18f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = effect.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 4.dp)
        )
    }
}

@Composable
private fun LevelSlider(
    title: String,
    hint: String,
    value: Int,
    onChange: (Int) -> Unit
) {
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$value / 8",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..8f,
            steps = 7
        )
        Text(
            text = hint,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SmallAction(text: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.18f)),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

/** 只能点、不能展开的玻璃卡（打赏用），外观与 ExpandableCard 完全一致。 */
@Composable
private fun GlassTapCard(
    title: String,
    summary: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(
            width = 0.9.dp,
            brush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = if (dark) 0.30f else 0.90f),
                    Color.White.copy(alpha = if (dark) 0.06f else 0.30f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                )
            )
        ),
        shadowElevation = if (dark) 0.dp else 5.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (dark) 0.09f else 0.62f),
                            MaterialTheme.colorScheme.surface.copy(alpha = if (dark) 0.40f else 0.56f)
                        )
                    )
                )
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (dark) 0.22f else 0.95f),
                                    Color.White.copy(alpha = 0.02f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onClick)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
