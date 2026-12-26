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
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

private enum class WaveType {
    SINE,
    TRIANGLE,
    ROCK_GUITAR,
    NOISE_BURST
}

private data class SynthStep(
    val startFreq: Double,
    val endFreq: Double = startFreq,
    val durationMs: Int,
    val wave: WaveType = WaveType.SINE,
    val decay: Double = 4.2,
    val gain: Double = 0.36
)

class SoundAndNudgeEngine(private val context: Context) {

    private val scope = CoroutineScope(Dispatchers.Default)

    fun playLoginChime() {
        playSynthSequence(
            listOf(
                SynthStep(523.25, 523.25, 95),
                SynthStep(659.25, 659.25, 95),
                SynthStep(783.99, 783.99, 120),
                SynthStep(1046.50, 1046.50, 210)
            )
        )
    }

    fun playMessagePop() {
        playSynthSequence(
            listOf(
                SynthStep(620.0, 620.0, 65),
                SynthStep(930.0, 930.0, 105)
            )
        )
    }

    fun playWinkChime() {
        playWinkSound("estrella")
    }

    fun playWinkSound(winkId: String) {
        val steps: List<SynthStep> = when (winkId) {
            // --- CARIÑO ---
            "te_amo" -> listOf(
                // Latido cálido + arpegio romántico
                SynthStep(110.0, 72.0, 95, WaveType.SINE, decay = 6.0, gain = 0.48),
                SynthStep(0.0, 0.0, 55),
                SynthStep(120.0, 75.0, 105, WaveType.SINE, decay = 6.0, gain = 0.48),
                SynthStep(0.0, 0.0, 70),
                SynthStep(523.25, 523.25, 110, WaveType.TRIANGLE, decay = 3.2),
                SynthStep(659.25, 659.25, 110, WaveType.TRIANGLE, decay = 3.2),
                SynthStep(783.99, 783.99, 120, WaveType.TRIANGLE, decay = 3.0),
                SynthStep(1046.50, 1046.50, 240, WaveType.SINE, decay = 2.5)
            )

            "te_quiero" -> listOf(
                // Arpa dulce y cariñosa
                SynthStep(440.0, 440.0, 90, WaveType.TRIANGLE, decay = 3.5),
                SynthStep(554.37, 554.37, 90, WaveType.TRIANGLE, decay = 3.5),
                SynthStep(659.25, 659.25, 100, WaveType.TRIANGLE, decay = 3.5),
                SynthStep(880.0, 880.0, 140, WaveType.SINE, decay = 2.8),
                SynthStep(1108.73, 1108.73, 210, WaveType.SINE, decay = 2.6)
            )

            "beso" -> listOf(
                // Deslizamiento suave + "muak" pop
                SynthStep(420.0, 1150.0, 130, WaveType.SINE, decay = 3.5, gain = 0.34),
                SynthStep(0.0, 0.0, 45),
                SynthStep(1400.0, 620.0, 70, WaveType.NOISE_BURST, decay = 9.0, gain = 0.40),
                SynthStep(980.0, 1320.0, 140, WaveType.SINE, decay = 4.0, gain = 0.32)
            )

            "abrazo" -> listOf(
                // Acorde envolvente cálido y sereno
                SynthStep(261.63, 293.66, 150, WaveType.TRIANGLE, decay = 2.2),
                SynthStep(329.63, 392.00, 170, WaveType.TRIANGLE, decay = 2.2),
                SynthStep(523.25, 523.25, 260, WaveType.SINE, decay = 2.0)
            )

            // --- SALUDOS ---
            "buen_dia" -> listOf(
                // Trino alegre de mañana soleada
                SynthStep(783.99, 1046.50, 85, WaveType.SINE, decay = 4.0),
                SynthStep(0.0, 0.0, 35),
                SynthStep(880.0, 1174.66, 85, WaveType.SINE, decay = 4.0),
                SynthStep(0.0, 0.0, 40),
                SynthStep(1046.50, 1046.50, 95, WaveType.TRIANGLE, decay = 3.2),
                SynthStep(1318.51, 1318.51, 180, WaveType.SINE, decay = 2.6)
            )

            "buenas_noches" -> listOf(
                // Cajita musical de cuna descendente
                SynthStep(987.77, 987.77, 140, WaveType.SINE, decay = 2.8, gain = 0.30),
                SynthStep(783.99, 783.99, 140, WaveType.SINE, decay = 2.8, gain = 0.30),
                SynthStep(659.25, 659.25, 160, WaveType.SINE, decay = 2.6, gain = 0.28),
                SynthStep(523.25, 523.25, 290, WaveType.SINE, decay = 2.0, gain = 0.28)
            )

            "hasta_manana" -> listOf(
                // Despedida amistosa en dos tiempos
                SynthStep(659.25, 659.25, 110, WaveType.TRIANGLE, decay = 3.5),
                SynthStep(523.25, 523.25, 110, WaveType.TRIANGLE, decay = 3.5),
                SynthStep(0.0, 0.0, 45),
                SynthStep(587.33, 783.99, 200, WaveType.SINE, decay = 2.8)
            )

            "gracias" -> listOf(
                // Cadencia cálida de agradecimiento
                SynthStep(523.25, 523.25, 100, WaveType.TRIANGLE, decay = 3.5),
                SynthStep(659.25, 659.25, 100, WaveType.TRIANGLE, decay = 3.5),
                SynthStep(783.99, 783.99, 120, WaveType.TRIANGLE, decay = 3.0),
                SynthStep(659.25, 659.25, 100, WaveType.SINE, decay = 3.2),
                SynthStep(1046.50, 1046.50, 220, WaveType.SINE, decay = 2.5)
            )

            // --- EMOCIONES ---
            "risa" -> listOf(
                // Saltitos juguetones tipo "ja-ja-ja-ja"
                SynthStep(520.0, 740.0, 75, WaveType.TRIANGLE, decay = 5.5),
                SynthStep(0.0, 0.0, 45),
                SynthStep(560.0, 800.0, 75, WaveType.TRIANGLE, decay = 5.5),
                SynthStep(0.0, 0.0, 45),
                SynthStep(600.0, 860.0, 75, WaveType.TRIANGLE, decay = 5.5),
                SynthStep(0.0, 0.0, 45),
                SynthStep(660.0, 980.0, 110, WaveType.TRIANGLE, decay = 4.5)
            )

            "sorpresa" -> listOf(
                // Glissando ascendente "¡Wooow!" + destello
                SynthStep(280.0, 1180.0, 220, WaveType.SINE, decay = 2.4, gain = 0.38),
                SynthStep(0.0, 0.0, 35),
                SynthStep(1318.51, 1318.51, 140, WaveType.TRIANGLE, decay = 4.0)
            )

            "enojado" -> listOf(
                // Gruñido grave descendente "Grrr"
                SynthStep(195.0, 125.0, 150, WaveType.ROCK_GUITAR, decay = 3.0, gain = 0.36),
                SynthStep(0.0, 0.0, 45),
                SynthStep(175.0, 105.0, 180, WaveType.ROCK_GUITAR, decay = 2.8, gain = 0.38)
            )

            "triste" -> listOf(
                // Suspiro melancólico descendente en menor
                SynthStep(587.33, 554.37, 170, WaveType.SINE, decay = 2.5, gain = 0.32),
                SynthStep(523.25, 493.88, 180, WaveType.SINE, decay = 2.5, gain = 0.30),
                SynthStep(440.00, 392.00, 280, WaveType.SINE, decay = 2.0, gain = 0.28)
            )

            // --- CELEBRACIÓN ---
            "fiesta" -> listOf(
                // Trompetilla de fiesta + pop de confeti
                SynthStep(523.25, 523.25, 75, WaveType.ROCK_GUITAR, decay = 4.5, gain = 0.30),
                SynthStep(659.25, 659.25, 75, WaveType.ROCK_GUITAR, decay = 4.5, gain = 0.30),
                SynthStep(783.99, 783.99, 85, WaveType.ROCK_GUITAR, decay = 4.0, gain = 0.30),
                SynthStep(1046.50, 1120.0, 190, WaveType.ROCK_GUITAR, decay = 2.6, gain = 0.32),
                SynthStep(0.0, 0.0, 30),
                SynthStep(900.0, 300.0, 65, WaveType.NOISE_BURST, decay = 10.0, gain = 0.42)
            )

            "aplausos" -> listOf(
                // Palmas rítmicas nítidas
                SynthStep(0.0, 0.0, 75, WaveType.NOISE_BURST, decay = 10.0, gain = 0.44),
                SynthStep(0.0, 0.0, 75),
                SynthStep(0.0, 0.0, 75, WaveType.NOISE_BURST, decay = 10.0, gain = 0.44),
                SynthStep(0.0, 0.0, 75),
                SynthStep(0.0, 0.0, 75, WaveType.NOISE_BURST, decay = 10.0, gain = 0.46),
                SynthStep(0.0, 0.0, 65),
                SynthStep(0.0, 0.0, 95, WaveType.NOISE_BURST, decay = 8.5, gain = 0.48)
            )

            "estrella" -> listOf(
                // Destello mágico de estrellas
                SynthStep(880.0, 880.0, 70, WaveType.SINE, decay = 4.5),
                SynthStep(1174.66, 1174.66, 70, WaveType.SINE, decay = 4.5),
                SynthStep(1318.51, 1318.51, 75, WaveType.SINE, decay = 4.2),
                SynthStep(1760.0, 1760.0, 180, WaveType.SINE, decay = 3.0)
            )

            "guitarra" -> listOf(
                // Riff de guitarra eléctrica rockera
                SynthStep(164.81, 164.81, 95, WaveType.ROCK_GUITAR, decay = 3.2, gain = 0.36),
                SynthStep(196.00, 196.00, 95, WaveType.ROCK_GUITAR, decay = 3.2, gain = 0.36),
                SynthStep(220.00, 220.00, 110, WaveType.ROCK_GUITAR, decay = 3.0, gain = 0.36),
                SynthStep(246.94, 246.94, 85, WaveType.ROCK_GUITAR, decay = 3.5, gain = 0.36),
                SynthStep(329.63, 311.13, 240, WaveType.ROCK_GUITAR, decay = 2.2, gain = 0.38)
            )

            else -> listOf(
                SynthStep(587.33, 587.33, 80),
                SynthStep(880.0, 880.0, 80),
                SynthStep(1174.66, 1174.66, 160)
            )
        }
        playSynthSequence(steps)
    }

    fun triggerNudge() {
        vibrateNudge()
        playSynthSequence(
            listOf(
                SynthStep(185.0, 165.0, 110, WaveType.ROCK_GUITAR, decay = 3.5, gain = 0.42),
                SynthStep(0.0, 0.0, 55),
                SynthStep(165.0, 150.0, 110, WaveType.ROCK_GUITAR, decay = 3.5, gain = 0.42),
                SynthStep(0.0, 0.0, 55),
                SynthStep(190.0, 170.0, 130, WaveType.ROCK_GUITAR, decay = 3.2, gain = 0.42)
            )
        )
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

    private fun playSynthSequence(steps: List<SynthStep>) {
        scope.launch {
            try {
                val sampleRate = 22050
                val totalSamples = steps.sumOf { (sampleRate * it.durationMs) / 1000 }
                if (totalSamples <= 0) return@launch
                val pcm = ShortArray(totalSamples)
                var offset = 0

                for (step in steps) {
                    val count = (sampleRate * step.durationMs) / 1000
                    var phase = 0.0
                    for (i in 0 until count) {
                        val progress = i.toDouble() / maxOf(1, count)
                        val envelope = exp(-step.decay * progress)
                        val sample: Double = when (step.wave) {
                            WaveType.NOISE_BURST -> {
                                (Random.nextDouble() * 2.0 - 1.0) * envelope
                            }
                            else -> {
                                val freq = step.startFreq + (step.endFreq - step.startFreq) * progress
                                if (freq <= 0.0) {
                                    0.0
                                } else {
                                    phase += 2.0 * PI * freq / sampleRate
                                    val raw = when (step.wave) {
                                        WaveType.SINE -> sin(phase)
                                        WaveType.TRIANGLE -> {
                                            val norm = (phase / (2.0 * PI)) % 1.0
                                            4.0 * abs(norm - 0.5) - 1.0
                                        }
                                        WaveType.ROCK_GUITAR -> {
                                            val fundamental = sin(phase) + 0.5 * sin(phase * 2.0) + 0.25 * sin(phase * 3.0)
                                            tanh(fundamental * 2.4)
                                        }
                                        WaveType.NOISE_BURST -> 0.0
                                    }
                                    raw * envelope
                                }
                            }
                        }
                        val clamped = (sample * step.gain).coerceIn(-0.95, 0.95)
                        pcm[offset + i] = (clamped * Short.MAX_VALUE).toInt().toShort()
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
                val totalMs = steps.sumOf { it.durationMs }.toLong()
                Thread.sleep(totalMs + 130L)
                track.stop()
                track.release()
            } catch (_: Exception) {
                // Evita fallos en dispositivos sin salida de audio
            }
        }
    }
}
