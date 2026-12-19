package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEngine {
    @Volatile
    var muted: Boolean = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 22050

    fun playJump() = playToneSequence(listOf(280f to 420f to 90))
    fun playClue() = playToneSequence(listOf(523f to 523f to 85, 659f to 659f to 90, 784f to 988f to 160))
    fun playTreasure() = playToneSequence(listOf(523f to 523f to 90, 659f to 659f to 90, 784f to 784f to 90, 1046f to 1046f to 260))
    fun playDeploy() = playToneSequence(listOf(220f to 330f to 90, 330f to 554f to 150))
    fun playForge() = playToneSequence(listOf(392f to 494f to 110, 587f to 784f to 140, 987f to 1175f to 220))
    fun playPush() = playToneSequence(listOf(95f to 72f to 180))
    fun playPulse() = playToneSequence(listOf(640f to 190f to 240))
    fun playVictory() = playToneSequence(
        listOf(523f to 523f to 110, 659f to 659f to 110, 784f to 784f to 110, 1047f to 1047f to 140, 1319f to 1319f to 320)
    )

    private fun playToneSequence(notes: List<Pair<Pair<Float, Float>, Int>>) {
        if (muted) return
        scope.launch {
            try {
                val totalSamples = notes.sumOf { (sampleRate * it.second) / 1000 }
                val pcm = ShortArray(totalSamples)
                var offset = 0
                var phase = 0.0
                for ((freqs, durationMs) in notes) {
                    val count = (sampleRate * durationMs) / 1000
                    val fStart = freqs.first.toDouble()
                    val fEnd = freqs.second.toDouble()
                    for (i in 0 until count) {
                        val t = i.toDouble() / count.coerceAtLeast(1)
                        val freq = fStart + (fEnd - fStart) * t
                        phase += 2.0 * PI * freq / sampleRate
                        val env = sin(PI * t) * exp(-t * 1.4)
                        val sample = (sin(phase) * env * 0.28 * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcm[offset + i] = sample.toShort()
                    }
                    offset += count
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
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                val sleepMs = (totalSamples * 1000L / sampleRate) + 80L
                Thread.sleep(sleepMs)
                track.stop()
                track.release()
            } catch (_: Exception) {
                // Ignore transient audio device errors in headless/muted environments
            }
        }
    }
}
