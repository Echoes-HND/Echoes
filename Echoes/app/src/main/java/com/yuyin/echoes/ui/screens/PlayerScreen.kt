package com.yuyin.echoes.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.yuyin.echoes.data.CoverRepository
import com.yuyin.echoes.data.Song
import com.yuyin.echoes.data.formatDuration
import com.yuyin.echoes.data.formatSampleRate
import com.yuyin.echoes.playback.PlayMode
import com.yuyin.echoes.playback.PlaybackUiState
import com.yuyin.echoes.ui.LyricsUiState
import com.yuyin.echoes.ui.components.RecordDisc
import com.yuyin.echoes.ui.theme.AtmosphereBackground
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 正在播放页（v1.3）。
 *
 * 两页结构：左滑或点标签在「封面」与「歌词」之间切换 ——
 * 封面页专心转唱片，歌词页整页铺词，各占满高度，谁也不挤谁。
 * 原来的「随机」「循环」两个独立按钮合成左侧一个键，点一下换一种模式：
 * 顺序 → 列表循环 → 单曲循环 → 随机 → 顺序。
 */
@Composable
fun PlayerScreen(
    song: Song,
    playback: PlaybackUiState,
    lyrics: LyricsUiState,
    isFavorite: Boolean,
    backgroundFile: File? = null,
    onClose: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSeekTo: (Long) -> Unit,
    onCyclePlayMode: () -> Unit,
    onReloadLyrics: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val context = LocalContext.current
    var cover by remember(song.id) { mutableStateOf<File?>(null) }
    var coverToken by remember(song.id) { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    // 歌词与音频的对齐偏移：正值 = 歌词提前，词比声音跑得快时往负里调
    var lyricOffset by remember(song.id) { mutableStateOf(0L) }

    val pager = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val playMode = PlayMode.of(playback.repeatMode, playback.shuffle)

    // 封面页底下那条胶囊要用的「此刻正唱到的一句」
    val lyricNowMs = playback.positionMs + lyricOffset
    val nowLyric = remember(lyrics.lines, lyrics.plain, lyricNowMs) {
        if (lyrics.lines.isNotEmpty()) {
            lyrics.lines.lastOrNull { it.timeMs <= lyricNowMs }?.text
                ?: lyrics.lines.first().text
        } else {
            lyrics.plain.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        }
    }

    LaunchedEffect(song.id, coverToken) {
        cover = withContext(Dispatchers.IO) {
            if (coverToken > 0) CoverRepository.invalidate(context, song)
            CoverRepository.ensure(context, song)
        }
    }

    AtmosphereBackground(
        dark = MaterialTheme.colorScheme.background.luminance() < 0.5f,
        imageFile = backgroundFile
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val discSize = minOf(maxWidth * 0.74f, maxHeight * 0.36f, 330.dp)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = 22.dp)
            ) {
                TopBar(
                    song = song,
                    playMode = playMode,
                    isFavorite = isFavorite,
                    onToggleFavorite = onToggleFavorite,
                    onClose = onClose,
                    onReloadLyrics = onReloadLyrics,
                    menuOpen = menuOpen,
                    onMenuOpenChange = { menuOpen = it },
                    onReloadCover = { coverToken += 1 },
                    onShowInfo = { showInfo = true }
                )

                PageTabs(
                    selected = pager.currentPage,
                    onSelect = { target -> scope.launch { pager.animateScrollToPage(target) } }
                )

                HorizontalPager(
                    state = pager,
                    modifier = Modifier.weight(1f)
                ) { page ->
                    if (page == 0) {
                        CoverPage(
                            song = song,
                            cover = cover,
                            discSize = discSize,
                            playing = playback.isPlaying,
                            lyricLine = nowLyric
                        )
                    } else {
                        LyricsPage(
                            lyrics = lyrics,
                            positionMs = playback.positionMs,
                            offsetMs = lyricOffset,
                            onOffsetChange = { lyricOffset = it },
                            onSeek = onSeekTo
                        )
                    }
                }

                ProgressSection(
                    playback = playback,
                    onSeekFraction = onSeekFraction
                )

                Spacer(Modifier.height(4.dp))

                ControlSection(
                    playMode = playMode,
                    isPlaying = playback.isPlaying,
                    onToggle = onToggle,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onCyclePlayMode = onCyclePlayMode,
                    onSwitchPage = { scope.launch { pager.animateScrollToPage(1 - pager.currentPage) } },
                    pageIndex = pager.currentPage
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "${playMode.label} · ${playMode.hint}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showInfo) {
        SongInfoDialog(song = song, onDismiss = { showInfo = false })
    }
}

@Composable
private fun TopBar(
    song: Song,
    playMode: PlayMode,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClose: () -> Unit,
    onReloadLyrics: () -> Unit,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    onReloadCover: () -> Unit,
    onShowInfo: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "此刻绕梁",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = listOf(song.format, formatSampleRate(song.sampleRate), playMode.label)
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite
                else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isFavorite) "取消收藏" else "加入我的最爱",
                tint = if (isFavorite) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        IconButton(onClick = onReloadLyrics) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "重新匹配歌词",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box {
            IconButton(onClick = { onMenuOpenChange(true) }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "更多",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { onMenuOpenChange(false) }) {
                DropdownMenuItem(
                    text = { Text("重新匹配歌词") },
                    onClick = {
                        onMenuOpenChange(false)
                        onReloadLyrics()
                    }
                )
                DropdownMenuItem(
                    text = { Text("重新获取封面") },
                    onClick = {
                        onMenuOpenChange(false)
                        onReloadCover()
                    }
                )
                DropdownMenuItem(
                    text = { Text("文件信息") },
                    onClick = {
                        onMenuOpenChange(false)
                        onShowInfo()
                    }
                )
            }
        }
    }
}

/** 两个页面的标签，选中那条留一道朱红短线。 */
@Composable
private fun PageTabs(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf("封面", "歌词").forEachIndexed { index, label ->
            Column(
                modifier = Modifier
                    .clickable { onSelect(index) }
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected == index) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(2.dp)
                        .background(
                            if (selected == index) MaterialTheme.colorScheme.primary
                            else Color.Transparent
                        )
                )
            }
        }
    }
}

@Composable
private fun CoverPage(
    song: Song,
    cover: File?,
    discSize: Dp,
    playing: Boolean,
    lyricLine: String = ""
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            RecordDisc(
                song = song,
                size = discSize,
                imageFile = cover,
                playing = playing
            )
            Spacer(Modifier.height(26.dp))
            Text(
                text = song.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${song.displayArtist} · ${song.displayAlbum}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // 贴着进度条上方那一行：与进度条等宽，高度按歌名字号定，词长了自动横向走马
        if (lyricLine.isNotBlank()) {
            NowLyricCapsule(
                text = lyricLine,
                playing = playing,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
            )
        }
    }
}

/**
 * 封面页的「此刻正唱」胶囊：宽度铺满（与进度条左右齐），高 46dp，比一行歌名再高一指。
 * 文字是一道流动的彩色渐变（六色：朱红—赭—金—松绿—黛青—紫，Mirror 平铺成一条彩带），
 * 播放时整行随拍轻轻涨缩（一拍约 0.52 秒），暂停即静止；词长了照旧横向匀速走。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NowLyricCapsule(
    text: String,
    playing: Boolean,
    modifier: Modifier = Modifier
) {
    val beat = rememberInfiniteTransition(label = "lyricBeat")
    val pulse by beat.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val phase = if (playing) pulse else 0.35f
    val scale = if (playing) 1f + 0.055f * pulse else 1f
    val colors = listOf(
        Color(0xFFA63A2E),
        Color(0xFFD98652),
        Color(0xFFC9A227),
        Color(0xFF4E8C6A),
        Color(0xFF3E7C9B),
        Color(0xFF7A5C9E),
        Color(0xFFA63A2E)
    )

    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.62f),
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.38f)),
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                    brush = Brush.linearGradient(
                        colors = colors,
                        start = Offset(phase * 260f, 0f),
                        end = Offset(phase * 260f + 300f, 0f),
                        tileMode = TileMode.Mirror
                    )
                ),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .scale(scale)
                    .basicMarquee(iterations = Int.MAX_VALUE)
            )
        }
    }
}

/** 整页歌词：当前行朱红加粗，上面几行渐淡，点任意一行可跳过去。 */
@Composable
private fun LyricsPage(
    lyrics: LyricsUiState,
    positionMs: Long,
    offsetMs: Long = 0L,
    onOffsetChange: (Long) -> Unit = {},
    onSeek: (Long) -> Unit
) {
    val listState = rememberLazyListState()
    val effectiveMs = positionMs + offsetMs
    val currentIndex = remember(lyrics.lines, effectiveMs) {
        if (lyrics.lines.isEmpty()) {
            -1
        } else {
            var index = -1
            for (i in lyrics.lines.indices) {
                if (lyrics.lines[i].timeMs <= effectiveMs) index = i else break
            }
            index
        }
    }

    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0 && lyrics.lines.isNotEmpty()) {
            listState.animateScrollToItem((currentIndex - 2).coerceAtLeast(0))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            lyrics.loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "正在匹配歌词…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            lyrics.lines.isNotEmpty() -> Column(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(lyrics.lines) { index, line ->
                        val active = index == currentIndex
                        Text(
                            text = line.text,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = if (active) 18.sp else 14.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                letterSpacing = if (active) 0.4.sp else 0.sp
                            ),
                            color = if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSeek((line.timeMs - offsetMs).coerceAtLeast(0L))
                                }
                                .padding(vertical = 7.dp, horizontal = 6.dp)
                        )
                    }
                }
                LyricSyncBar(offsetMs = offsetMs, onOffsetChange = onOffsetChange)
                Text(
                    text = if (lyrics.source.isBlank()) "歌词已就位" else "歌词来源 · ${lyrics.source}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }

            lyrics.plain.isNotBlank() -> Column(modifier = Modifier.fillMaxSize()) {
                LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
                    items(lyrics.plain.split("\n")) { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                        )
                    }
                }
                Text(
                    text = "这一份没有时间轴，只有整段词",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }

            lyrics.message != null -> Text(
                text = lyrics.message!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            else -> Text(
                text = "暂无歌词",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * 歌词对齐条：−0.2s / 对齐 / +0.2s，最多调到 ±10 秒。
 * 词跑在声音前面就点左边把词往后推，词落后于点右边把词提前；
 * 中间的「对齐」点一下归零。偏移只对这一首歌有效，换歌自动复位。
 */
@Composable
private fun LyricSyncBar(offsetMs: Long, onOffsetChange: (Long) -> Unit) {
    val step = 200L
    val limit = 10_000L
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .padding(top = 8.dp, bottom = 4.dp)
            .fillMaxWidth()
            .height(42.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SyncButton("−0.2s") { onOffsetChange((offsetMs - step).coerceIn(-limit, limit)) }
            Text(
                text = when {
                    offsetMs == 0L -> "词与曲对齐"
                    offsetMs > 0L -> "词提前 ${offsetText(offsetMs)}"
                    else -> "词延后 ${offsetText(-offsetMs)}"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = if (offsetMs == 0L) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
                else MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOffsetChange(0L) }
                    .padding(vertical = 6.dp)
            )
            SyncButton("+0.2s") { onOffsetChange((offsetMs + step).coerceIn(-limit, limit)) }
        }
    }
}

private fun offsetText(ms: Long): String = "${ms / 1000}.${(ms % 1000) / 100}s"

@Composable
private fun SyncButton(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
        modifier = Modifier
            .height(30.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProgressSection(
    playback: PlaybackUiState,
    onSeekFraction: (Float) -> Unit
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val fraction = drag ?: playback.progressFraction
    val elapsed = (fraction * playback.durationMs).toLong()

    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = fraction,
            onValueChange = { drag = it },
            onValueChangeFinished = {
                drag?.let(onSeekFraction)
                drag = null
            },
            valueRange = 0f..1f,
            // 原生的拖动柄是一根 44dp 高的长竖线，太抢眼；换成比轨道上下各高一点的短一截
            thumb = {
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 4.dp, height = 13.dp)
                            .background(
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(2.dp)
                            )
                    )
                }
            }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(elapsed),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatDuration(playback.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 左：播放模式单键循环；右：封面/歌词互切。中间三键是常规播放控制。 */
@Composable
private fun ControlSection(
    playMode: PlayMode,
    isPlaying: Boolean,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onCyclePlayMode: () -> Unit,
    onSwitchPage: () -> Unit,
    pageIndex: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onCyclePlayMode) {
            Icon(
                imageVector = playModeIcon(playMode),
                contentDescription = "切换到${playMode.label}",
                tint = if (playMode == PlayMode.SEQUENTIAL) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.primary
            )
        }
        IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "上一首",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(32.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "暂停" else "播放",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(34.dp)
            )
        }
        IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "下一首",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(32.dp)
            )
        }
        IconButton(onClick = onSwitchPage) {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = if (pageIndex == 0) "看歌词" else "看封面",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun playModeIcon(mode: PlayMode): ImageVector = when (mode) {
    PlayMode.SEQUENTIAL -> Icons.Rounded.Repeat
    PlayMode.LOOP_ALL -> Icons.Rounded.Repeat
    PlayMode.LOOP_ONE -> Icons.Rounded.RepeatOne
    PlayMode.SHUFFLE -> Icons.Rounded.Shuffle
}

@Composable
private fun SongInfoDialog(song: Song, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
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
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = onDismiss) { Text("关闭") }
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
