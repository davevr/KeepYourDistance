package com.keepyourdistance.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Optional haptics and tiny synthesised sounds. No audio files, no permissions. */
class Feedback {
    var haptics = true
    var sound = false
    var view: View? = null

    fun place(value: Int) {
        buzz(HapticFeedbackConstants.CLOCK_TICK)
        // A pentatonic scale: each number has its own pitch.
        val steps = intArrayOf(0, 2, 4, 7, 9)
        val i = (value - 1).coerceAtLeast(0)
        tone(listOf(330.0 * Math.pow(2.0, (steps[i % 5] + 12 * (i / 5 % 2)) / 12.0)), 70)
    }

    fun erase() { buzz(HapticFeedbackConstants.CLOCK_TICK); tone(listOf(220.0), 50) }

    fun error() {
        buzz(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
        tone(listOf(147.0, 139.0), 90)
    }

    fun complete() {
        buzz(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)
        tone(listOf(392.0, 494.0, 587.0, 784.0), 130)
    }

    private fun buzz(kind: Int) {
        if (haptics) try { view?.performHapticFeedback(kind) } catch (_: Exception) {}
    }

    private fun tone(freqs: List<Double>, msEach: Int) {
        if (!sound) return
        thread(isDaemon = true) {
            try {
                val rate = 22050
                val per = rate * msEach / 1000
                val pcm = ShortArray(per * freqs.size + rate / 10)
                for ((k, f) in freqs.withIndex()) for (i in 0 until per + rate / 10) {
                    val idx = k * per + i
                    if (idx >= pcm.size) break
                    val t = i.toDouble() / rate
                    val env = exp(-t * 18) * minOf(1.0, i / 60.0)
                    pcm[idx] = (pcm[idx] + sin(2 * PI * f * t) * env * 7000).toInt().coerceIn(-32000, 32000).toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size * 2).build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(pcm.size * 1000L / rate + 80)
                track.release()
            } catch (_: Exception) {
            }
        }
    }
}
