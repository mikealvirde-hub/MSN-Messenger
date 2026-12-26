package com.msnmessenger.app

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundAndNudgeEngine(private val context: Context) {

    private val scope = CoroutineScope(Dispatchers.Default)

    fun playLoginChime() {
        playToneSequence(listOf(523.25 to 95, 659.25 to 95, 783.99 to 120, 1046.50 to 210))
    }

    fun playMessagePop() {
        playToneSequence(listOf(620.0 to 70, 930.0 to 110))
    }

    fun playWinkChime() {
        playToneSequence(listOf(587.33 to 80, 880.0 to 80, 1174.66 to 160))
    }

    fun triggerNudge() {
        vibrateNudge()
        playToneSequence(listOf(185.0 to 110, 0.0 to 55, 165.0 to 110, 0.0 to 55, 190.0 to 130))
    }

    private fun vibrateNudge() {
        try {
            val pattern = longArrayOf(0, 110, 60, 110, 60, 140)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                manager.defaultVibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            }
        } catch (_: Exception) {
            // Dispositivo sin vibrador
        }
    }

    private fun playToneSequence(notes: List<Pair<Double, Int>>) {
        scope.launch {
            try {
                val sampleRate = 22050
                val totalSamples = notes.sumOf { (sampleRate * it.second) / 1000 }
                val pcm = ShortArray(totalSamples)
                var offset = 0

                for ((freq, durationMs) in notes) {
                    val count = (sampleRate * durationMs) / 1000
                    for (i in 0 until count) {
                        val value = if (freq <= 0.0) {
                            0.0
                        } else {
                            val t = i.toDouble() / sampleRate
                            val envelope = exp(-4.5 * (i.toDouble() / count))
                            sin(2.0 * PI * freq * t) * envelope
                        }
                        pcm[offset + i] = (value * Short.MAX_VALUE * 0.35).toInt().toShort()
                    }
                    offset += count
                }

                val minBuffer = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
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
                    .setBufferSizeInBytes(maxOf(minBuffer, pcm.size * 2))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                val totalMs = notes.sumOf { it.second }.toLong()
                Thread.sleep(totalMs + 120L)
                track.stop()
                track.release()
            } catch (_: Exception) {
                // Evita fallos en dispositivos sin salida de audio
            }
        }
    }
}
