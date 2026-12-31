package com.cg.ludo.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight, zero-asset procedural PCM sound engine for tactile tabletop audio cues:
 * dice rattle, 6-bonus chime, token hop click, capture knockout, home sparkle, and victory fanfare.
 */
object SoundFx {
    @Volatile
    var enabled: Boolean = true

    private const val SAMPLE_RATE = 22050
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "LudoSoundFx").apply { isDaemon = true }
    }

    private val diceSamples: ShortArray by lazy { buildDiceRattle() }
    private val hopSamples: ShortArray by lazy { buildWoodClick(freqHz = 620.0, ms = 42, vol = 0.34) }
    private val sixSamples: ShortArray by lazy { buildArpeggio(doubleArrayOf(587.33, 880.0), noteMs = 80, vol = 0.36) }
    private val captureSamples: ShortArray by lazy { buildCaptureWhoosh() }
    private val homeSamples: ShortArray by lazy { buildArpeggio(doubleArrayOf(523.25, 659.25, 783.99, 1046.50), noteMs = 75, vol = 0.38) }
    private val winSamples: ShortArray by lazy { buildArpeggio(doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 1318.51), noteMs = 110, vol = 0.42) }

    fun playDiceRoll() = play(diceSamples)
    fun playTokenHop() = play(hopSamples)
    fun playSixBonus() = play(sixSamples)
    fun playCapture() = play(captureSamples)
    fun playHomeReach() = play(homeSamples)
    fun playWinFanfare() = play(winSamples)

    private fun play(pcm: ShortArray) {
        if (!enabled || pcm.isEmpty()) return
        runCatching {
            executor.execute {
                if (!enabled) return@execute
                runCatching {
                    val bufBytes = pcm.size * 2
                    val track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(SAMPLE_RATE)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(bufBytes)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    val sleepMs = (pcm.size * 1000L / SAMPLE_RATE) + 35L
                    Thread.sleep(sleepMs)
                    track.stop()
                    track.release()
                }
            }
        }
    }

    private fun buildWoodClick(freqHz: Double, ms: Int, vol: Double): ShortArray {
        val count = (SAMPLE_RATE * ms / 1000).coerceAtLeast(1)
        return ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 85.0)
            val wave = sin(2.0 * PI * freqHz * t) + 0.35 * sin(2.0 * PI * freqHz * 2.1 * t)
            (wave * env * vol * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun buildDiceRattle(): ShortArray {
        val ms = 220
        val count = SAMPLE_RATE * ms / 1000
        val out = ShortArray(count)
        val taps = intArrayOf(0, 48, 98, 152)
        for (tapMs in taps) {
            val start = tapMs * SAMPLE_RATE / 1000
            val tapLen = SAMPLE_RATE * 32 / 1000
            val freq = 340.0 + (tapMs % 130) * 1.8
            for (j in 0 until tapLen) {
                val idx = start + j
                if (idx >= count) break
                val t = j.toDouble() / SAMPLE_RATE
                val env = exp(-t * 110.0)
                val v = (sin(2.0 * PI * freq * t) * 0.7 + sin(2.0 * PI * freq * 2.4 * t) * 0.3) * env * 0.28
                val mixed = out[idx] + (v * Short.MAX_VALUE).toInt()
                out[idx] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return out
    }

    private fun buildCaptureWhoosh(): ShortArray {
        val ms = 240
        val count = SAMPLE_RATE * ms / 1000
        var phase = 0.0
        return ShortArray(count) { i ->
            val p = i.toDouble() / count
            val freq = 720.0 - p * 490.0
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = sin(PI * p) * exp(-p * 2.2)
            val v = (sin(phase) + 0.25 * sin(phase * 2.0)) * env * 0.40
            (v * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun buildArpeggio(freqs: DoubleArray, noteMs: Int, vol: Double): ShortArray {
        val perNote = SAMPLE_RATE * noteMs / 1000
        val count = perNote * freqs.size + SAMPLE_RATE * 70 / 1000
        val out = ShortArray(count)
        freqs.forEachIndexed { nIdx, f ->
            val start = nIdx * perNote
            val dur = (perNote * 1.5).toInt()
            for (j in 0 until dur) {
                val idx = start + j
                if (idx >= count) break
                val t = j.toDouble() / SAMPLE_RATE
                val env = (1.0 - exp(-t * 180.0)) * exp(-t * 14.0)
                val v = (sin(2.0 * PI * f * t) + 0.25 * sin(2.0 * PI * f * 2.0 * t)) * env * vol
                val mixed = out[idx] + (v * Short.MAX_VALUE).toInt()
                out[idx] = mixed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return out
    }
}
