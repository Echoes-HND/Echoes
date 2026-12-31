package com.yuyin.echoes.playback

import android.content.Intent
import android.media.AudioManager
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.yuyin.echoes.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * 后台播放服务：持有 ExoPlayer 与 MediaSession，
 * 通知栏、锁屏、蓝牙耳机按键都由 Media3 统一处理。
 *
 * v1.3 起这里还兼职音效：服务自己生成一个 audio session id 交给播放器，
 * 再把系统的均衡器/低音增强挂到这个 session 上。音效放服务里而不是界面里，
 * 是为了让「切到后台、锁屏、界面重建」都不影响正在生效的音效。
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private val effects = AudioEffects()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val audioManager = runCatching { getSystemService(AudioManager::class.java) }.getOrNull()
        val sessionId = runCatching { audioManager?.generateAudioSessionId() ?: C.AUDIO_SESSION_ID_UNSET }
            .getOrDefault(C.AUDIO_SESSION_ID_UNSET)
        if (sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId > 0) {
            runCatching { player.setAudioSessionId(sessionId) }
            effects.attach(sessionId)
            scope.launch {
                SettingsStore(this@PlaybackService).settings.collectLatest { settings ->
                    effects.apply(settings.soundEffect, settings.customBass, settings.customClarity)
                }
            }
        }

        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        effects.release()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}
