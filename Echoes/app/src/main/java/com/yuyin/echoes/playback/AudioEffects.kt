package com.yuyin.echoes.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import com.yuyin.echoes.data.SoundEffect

/**
 * 音效引擎。
 *
 * 挂在 ExoPlayer 自己生成的 audio session 上，用系统自带的 Equalizer / BassBoost，
 * 不引入第三方 DSP 库 —— 包体不变、延迟为零，代价是效果上限受设备固件限制。
 *
 * 设备频段数与频率各不相同（常见 5 段，也有 10 段），所以预设存的是
 * 60/230/910/3600/14000Hz 五个锚点的目标增益，播放时按真实频段频率插值。
 */
class AudioEffects {

    private var sessionId = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var bandFreq: FloatArray = FloatArray(0)
    private var minLevel = -1500
    private var maxLevel = 1500

    fun attach(id: Int) {
        if (id <= 0 || id == sessionId) return
        release()
        sessionId = id

        runCatching {
            val eq = Equalizer(0, id)
            val range = eq.bandLevelRange
            minLevel = range[0].toInt()
            maxLevel = range[1].toInt()
            bandFreq = FloatArray(eq.numberOfBands.toInt()) { index ->
                eq.getCenterFreq(index.toShort()).toFloat()
            }
            eq.enabled = true
            equalizer = eq
        }

        runCatching {
            val bass = BassBoost(0, id)
            bass.enabled = true
            bassBoost = bass
        }
    }

    fun apply(effect: SoundEffect, customBass: Int, customClarity: Int) {
        val eq = equalizer
        if (eq == null) return
        runCatching {
            if (effect == SoundEffect.OFF) {
                eq.enabled = false
                bassBoost?.let { boost -> runCatching { boost.enabled = false } }
                return@runCatching
            }

            eq.enabled = true
            for (index in bandFreq.indices) {
                val gain = targetGain(effect, bandFreq[index], customBass, customClarity)
                val level = gain.coerceIn(minLevel.toFloat(), maxLevel.toFloat())
                eq.setBandLevel(index.toShort(), level.toInt().toShort())
            }

            val bass = bassBoost
            if (bass != null) {
                val strength = if (effect == SoundEffect.CUSTOM) {
                    customBass / 8f * 1000f
                } else {
                    effect.bassMoment.toFloat()
                }
                runCatching {
                    bass.enabled = strength > 20f
                    bass.setStrength(strength.coerceIn(0f, 1000f).toInt().toShort())
                }
            }
        }
    }

    fun release() {
        runCatching {
            equalizer?.enabled = false
            equalizer?.release()
        }
        runCatching {
            bassBoost?.enabled = false
            bassBoost?.release()
        }
        equalizer = null
        bassBoost = null
        sessionId = 0
        bandFreq = FloatArray(0)
    }

    private fun targetGain(effect: SoundEffect, freq: Float, customBass: Int, customClarity: Int): Float {
        if (effect == SoundEffect.CUSTOM) {
            val bass = customBass / 8f
            val clarity = customClarity / 8f
            return when {
                freq <= 90f -> bass * 900f
                freq <= 300f -> bass * 420f
                freq <= 1200f -> (clarity - bass) * 90f
                freq <= 5000f -> clarity * 620f
                else -> (clarity - bass) * 220f
            }
        }
        return interpolate(effect.curve, freq)
    }

    private fun interpolate(curve: FloatArray, freq: Float): Float {
        if (freq <= ANCHORS[0]) return curve[0]
        for (index in 1 until ANCHORS.size) {
            if (freq <= ANCHORS[index]) {
                val span = ANCHORS[index] - ANCHORS[index - 1]
                val ratio = if (span <= 0f) 0f else (freq - ANCHORS[index - 1]) / span
                return curve[index - 1] + (curve[index] - curve[index - 1]) * ratio
            }
        }
        return curve.last()
    }

    private companion object {
        val ANCHORS = floatArrayOf(60f, 230f, 910f, 3600f, 14000f)
    }
}
