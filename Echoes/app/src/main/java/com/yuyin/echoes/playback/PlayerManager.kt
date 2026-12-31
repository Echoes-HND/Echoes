package com.yuyin.echoes.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.yuyin.echoes.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val connected: Boolean = false,
    val mediaId: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffle: Boolean = false,
    val queueSize: Int = 0,
    val error: String? = null
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

/**
 * 四种播放模式合一个键循环。原来「随机」与「循环」是两个开关，
 * 界面上要摆两个图标、还要自己判断组合态；现在统一成一条链：
 * 顺序 → 列表循环 → 单曲循环 → 随机 → 顺序。
 */
enum class PlayMode(val label: String, val hint: String) {
    SEQUENTIAL("顺序播放", "曲终即止"),
    LOOP_ALL("列表循环", "循环不绝"),
    LOOP_ONE("单曲循环", "一弹再三叹"),
    SHUFFLE("随机播放", "漫弹无序");

    companion object {
        fun of(repeatMode: Int, shuffle: Boolean): PlayMode = when {
            shuffle -> SHUFFLE
            repeatMode == Player.REPEAT_MODE_ONE -> LOOP_ONE
            repeatMode == Player.REPEAT_MODE_ALL -> LOOP_ALL
            else -> SEQUENTIAL
        }
    }
}

/**
 * 全局唯一的播放控制器。UI 只读 state，所有操作转给 MediaController。
 * 连接失败（极少数机型服务被限制）时 connected=false，界面会给出提示而不是崩溃。
 */
object PlayerManager {

    private var controller: MediaController? = null
    private var connecting = false
    private var appContext: Context? = null
    private var pendingPlay: Pair<List<Song>, Int>? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var ticker: Job? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(player)
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update { it.copy(error = error.message ?: "该文件无法播放，可能是编码不受支持") }
        }
    }

    fun init(context: Context) {
        if (controller != null || connecting) return
        connecting = true
        appContext = context.applicationContext
        val token = SessionToken(
            context.applicationContext,
            ComponentName(context.applicationContext, PlaybackService::class.java)
        )
        val future = MediaController.Builder(context.applicationContext, token).buildAsync()
        future.addListener({
            connecting = false
            val result = runCatching { future.get() }
            result.onSuccess { mediaController ->
                controller = mediaController
                mediaController.addListener(listener)
                publish(mediaController)
                startTicker()
                pendingPlay?.let { (songs, index) ->
                    pendingPlay = null
                    playQueue(songs, index)
                }
            }.onFailure {
                _state.update { state -> state.copy(connected = false, error = "播放服务连接失败，请重启应用") }
            }
        }, ContextCompat.getMainExecutor(context.applicationContext))
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun playQueue(songs: List<Song>, startIndex: Int) {
        val mediaController = controller
        if (mediaController == null) {
            if (songs.isNotEmpty()) {
                pendingPlay = songs to startIndex
                init(appContext ?: return)
            }
            return
        }
        if (songs.isEmpty()) return
        val items = songs.map { song ->
            MediaItem.Builder()
                .setUri(song.uri)
                .setMediaId(song.id)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.displayArtist)
                        .setAlbumTitle(song.displayAlbum)
                        .build()
                )
                .build()
        }
        val index = startIndex.coerceIn(0, items.lastIndex)
        mediaController.setMediaItems(items, index, 0L)
        mediaController.prepare()
        mediaController.play()
        _state.update { it.copy(error = null) }
    }

    fun togglePlayPause() {
        val mediaController = controller ?: return
        if (mediaController.isPlaying) mediaController.pause() else mediaController.play()
    }

    fun next() {
        controller?.seekToNextMediaItem()
    }

    fun previous() {
        val mediaController = controller ?: return
        if (mediaController.currentPosition > 3000L) {
            mediaController.seekTo(0L)
        } else {
            mediaController.seekToPreviousMediaItem()
        }
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun seekToFraction(fraction: Float) {
        val mediaController = controller ?: return
        val duration = mediaController.duration
        if (duration > 0L) mediaController.seekTo((duration * fraction.coerceIn(0f, 1f)).toLong())
    }

    /**
     * 单键循环播放模式：顺序播放 → 列表循环 → 单曲循环 → 随机播放 → 顺序播放。
     * 随机态优先判定：只要随机开着，先把它关掉回到顺序，语义最直白。
     */
    fun cyclePlayMode() {
        val mediaController = controller ?: return
        if (mediaController.shuffleModeEnabled) {
            mediaController.shuffleModeEnabled = false
            mediaController.repeatMode = Player.REPEAT_MODE_OFF
            return
        }
        when (mediaController.repeatMode) {
            Player.REPEAT_MODE_OFF -> mediaController.repeatMode = Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> mediaController.repeatMode = Player.REPEAT_MODE_ONE
            else -> {
                mediaController.repeatMode = Player.REPEAT_MODE_OFF
                mediaController.shuffleModeEnabled = true
            }
        }
    }

    fun cycleRepeatMode() {
        val mediaController = controller ?: return
        mediaController.repeatMode = when (mediaController.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun toggleShuffle() {
        val mediaController = controller ?: return
        mediaController.shuffleModeEnabled = !mediaController.shuffleModeEnabled
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                controller?.let { publish(it) }
                delay(500L)
            }
        }
    }

    private fun publish(player: Player) {
        val duration = player.duration
        val mediaId = player.currentMediaItem?.mediaId.orEmpty()
        _state.update { previous ->
            val resolvedDuration = when {
                duration > 0L -> duration
                mediaId != previous.mediaId -> 0L
                else -> previous.durationMs
            }
            previous.copy(
                connected = true,
                mediaId = mediaId,
                isPlaying = player.isPlaying,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = resolvedDuration,
                repeatMode = player.repeatMode,
                shuffle = player.shuffleModeEnabled,
                queueSize = player.mediaItemCount
            )
        }
    }
}
