package com.aistudio.familygames.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Sound effects: short SYNTHESIZED tones (SPEC §7.3). No audio files.
 * Implemented with AudioTrack playing generated PCM sine bursts — the
 * simplest working approach, no SoundPool sample files needed.
 *
 * NO music in v1 (coordinator decision, 2026-12-04): effects only.
 * Mute is read BEFORE any sound is first played after launch and is
 * checked on every play call — never auto-unmutes (F12).
 */
class SoundEngine {

    /** Set from the persisted settings on every play; never cached stale. */
    @Volatile
    var muted: Boolean = false

    @Volatile
    var volume: Float = 0.7f

    private val scope = CoroutineScope(Dispatchers.Default)
    private val sampleRate = 22050

    /** A short tone: frequency in Hz, duration in ms. */
    fun tone(frequencyHz: Double, durationMs: Int) {
        if (muted) return
        scope.launch { playTone(frequencyHz, durationMs, volume) }
    }

    fun click() = tone(660.0, 60)
    fun goal() {
        tone(523.0, 120)
        tone(784.0, 180)
    }
    fun win() {
        tone(523.0, 120)
        tone(659.0, 120)
        tone(784.0, 240)
    }
    fun lose() = tone(220.0, 250)
    fun tap() = tone(440.0, 40)

    private fun playTone(frequencyHz: Double, durationMs: Int, vol: Float) {
        val frames = (sampleRate * durationMs / 1000)
        val buffer = ShortArray(frames)
        for (i in buffer.indices) {
            // Sine burst with a linear fade-out (no click at the end).
            val envelope = 1.0 - i.toDouble() / frames
            val sample = sin(2.0 * PI * frequencyHz * i / sampleRate) * envelope
            buffer[i] = (sample * Short.MAX_VALUE * vol).toInt().toShort()
        }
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
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(buffer.size * 2)
            .build()
        try {
            track.write(buffer, 0, buffer.size)
            track.play()
            // The buffer is short; wait for it to finish, then release.
            Thread.sleep(durationMs.toLong() + 20)
        } catch (_: Exception) {
            // Audio is best-effort: a failed tone must never crash the game.
        } finally {
            track.release()
        }
    }
}
