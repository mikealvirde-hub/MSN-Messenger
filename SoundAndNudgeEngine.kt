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
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

private enum class Timbre {
    BELL,
    WARM_CHORD,
    SUB_HEARTBEAT,
    BIRD_CHIRP,
    KISS_SMACK,
    CLAP_NOISE,
    GROWL_BUZZ,
    ROCK_DISTORTION,
    PARTY_HORN,
    MUSIC_BOX,
    SAD_HORN,
    CARTOON_BOING,
    WHISTLE_SLIDE
}

private data class SoundNote(
    val startFreq: Double,
    val endFreq: Double = startFreq,
    val durationMs: Int,
    val timbre: Timbre = Timbre.BELL,
    val decay: Double = 3.8,
    val gain: Double = 0.42,
    val chordRatio: Double = 0.0
)

class SoundAndNudgeEngine(private val context: Context) {

    private val scope = CoroutineScope(Dispatchers.Default)

    fun playLoginChime() {
        playSequence(
            listOf(
                SoundNote(523.25, 523.25, 95, Timbre.BELL, decay = 3.5),
                SoundNote(659.25, 659.25, 95, Timbre.BELL, decay = 3.5),
                SoundNote(783.99, 783.99, 115, Timbre.BELL, decay = 3.0),
                SoundNote(1046.50, 1046.50, 230, Timbre.WARM_CHORD, decay = 2.4, chordRatio = 0.5)
            )
        )
    }

    fun playMessagePop() {
        playSequence(
            listOf(
                SoundNote(640.0, 680.0, 55, Timbre.BELL, decay = 6.0, gain = 0.36),
                SoundNote(960.0, 960.0, 95, Timbre.BELL, decay = 5.0, gain = 0.36)
            )
        )
    }

    fun playFriendRequestChime() {
        playSequence(
            listOf(
                SoundNote(587.33, 587.33, 110, Timbre.BELL, decay = 3.0),
                SoundNote(880.00, 880.00, 110, Timbre.BELL, decay = 3.0),
                SoundNote(1174.66, 1174.66, 220, Timbre.WARM_CHORD, decay = 2.4, chordRatio = 0.75)
            )
        )
    }

    fun playWinkChime() {
        playWinkSound("estrella")
    }

    fun playWinkSound(winkId: String) {
        val notes: List<SoundNote> = when (winkId) {
            // 1. TE AMO: Dos latidos profundos graves (tum-tum) + acorde romántico cálido
            "te_amo" -> listOf(
                SoundNote(105.0, 55.0, 130, Timbre.SUB_HEARTBEAT, decay = 5.5, gain = 0.65),
                SoundNote(0.0, 0.0, 85),
                SoundNote(115.0, 58.0, 150, Timbre.SUB_HEARTBEAT, decay = 5.0, gain = 0.65),
                SoundNote(0.0, 0.0, 110),
                SoundNote(392.0, 392.0, 140, Timbre.WARM_CHORD, decay = 2.2, gain = 0.40, chordRatio = 1.25),
                SoundNote(523.25, 523.25, 320, Timbre.WARM_CHORD, decay = 1.8, gain = 0.44, chordRatio = 1.25)
            )

            // 2. TE QUIERO MUCHO: Arpegio rápido de arpa aguda ascendente
            "te_quiero" -> listOf(
                SoundNote(523.25, 523.25, 70, Timbre.MUSIC_BOX, decay = 4.5, gain = 0.40),
                SoundNote(659.25, 659.25, 70, Timbre.MUSIC_BOX, decay = 4.5, gain = 0.40),
                SoundNote(783.99, 783.99, 70, Timbre.MUSIC_BOX, decay = 4.5, gain = 0.40),
                SoundNote(1046.50, 1046.50, 80, Timbre.MUSIC_BOX, decay = 4.0, gain = 0.42),
                SoundNote(1318.51, 1318.51, 80, Timbre.MUSIC_BOX, decay = 4.0, gain = 0.42),
                SoundNote(1567.98, 1567.98, 260, Timbre.MUSIC_BOX, decay = 2.4, gain = 0.44)
            )

            // 3. BESO VOLADO: Silbido coqueto + chasquido "MUAK" seco y claro
            "beso" -> listOf(
                SoundNote(650.0, 1450.0, 150, Timbre.WHISTLE_SLIDE, decay = 2.6, gain = 0.42),
                SoundNote(0.0, 0.0, 55),
                SoundNote(1600.0, 320.0, 75, Timbre.KISS_SMACK, decay = 8.5, gain = 0.62),
                SoundNote(0.0, 0.0, 30),
                SoundNote(1100.0, 1550.0, 110, Timbre.WHISTLE_SLIDE, decay = 4.0, gain = 0.36)
            )

            // 4. ABRAZO FUERTE: Acorde grave-medio envolvente y lento tipo pad cálido
            "abrazo" -> listOf(
                SoundNote(220.0, 246.94, 240, Timbre.WARM_CHORD, decay = 1.4, gain = 0.44, chordRatio = 1.5),
                SoundNote(261.63, 293.66, 260, Timbre.WARM_CHORD, decay = 1.4, gain = 0.46, chordRatio = 1.5),
                SoundNote(329.63, 329.63, 360, Timbre.WARM_CHORD, decay = 1.5, gain = 0.44, chordRatio = 1.25)
            )

            // 5. BUEN DÍA: Canto de pajarito mañanero (trinos agudos con vibrato rápido)
            "buen_dia" -> listOf(
                SoundNote(1550.0, 2300.0, 85, Timbre.BIRD_CHIRP, decay = 3.2, gain = 0.42),
                SoundNote(0.0, 0.0, 40),
                SoundNote(1750.0, 2600.0, 85, Timbre.BIRD_CHIRP, decay = 3.2, gain = 0.42),
                SoundNote(0.0, 0.0, 55),
                SoundNote(2100.0, 1650.0, 70, Timbre.BIRD_CHIRP, decay = 3.8, gain = 0.40),
                SoundNote(1800.0, 2750.0, 140, Timbre.BIRD_CHIRP, decay = 2.8, gain = 0.42)
            )

            // 6. BUENAS NOCHES: Cajita musical de cuna lenta y suave (notas espaciadas)
            "buenas_noches" -> listOf(
                SoundNote(987.77, 987.77, 220, Timbre.MUSIC_BOX, decay = 2.2, gain = 0.34),
                SoundNote(880.00, 880.00, 220, Timbre.MUSIC_BOX, decay = 2.2, gain = 0.32),
                SoundNote(783.99, 783.99, 240, Timbre.MUSIC_BOX, decay = 2.0, gain = 0.30),
                SoundNote(659.25, 659.25, 260, Timbre.MUSIC_BOX, decay = 1.8, gain = 0.28),
                SoundNote(523.25, 523.25, 420, Timbre.MUSIC_BOX, decay = 1.4, gain = 0.28)
            )

            // 7. HASTA MAÑANA: Timbre clásico de despedida en 3 notas con eco
            "hasta_manana" -> listOf(
                SoundNote(783.99, 783.99, 130, Timbre.BELL, decay = 3.2, gain = 0.42),
                SoundNote(659.25, 659.25, 130, Timbre.BELL, decay = 3.2, gain = 0.40),
                SoundNote(0.0, 0.0, 60),
                SoundNote(523.25, 523.25, 130, Timbre.BELL, decay = 3.0, gain = 0.38),
                SoundNote(783.99, 783.99, 260, Timbre.BELL, decay = 2.2, gain = 0.42)
            )

            // 8. GRACIAS: Doble campana brillante tipo "ding-dong" agradecido
            "gracias" -> listOf(
                SoundNote(659.25, 659.25, 160, Timbre.WARM_CHORD, decay = 2.8, gain = 0.42, chordRatio = 1.5),
                SoundNote(0.0, 0.0, 50),
                SoundNote(880.00, 880.00, 320, Timbre.WARM_CHORD, decay = 2.0, gain = 0.45, chordRatio = 1.25)
            )

            // 9. JAJAJA (RISA): 5 rebotes cómicos rápidos tipo caricatura "ja-ja-ja-ja-ja"
            "risa" -> listOf(
                SoundNote(420.0, 880.0, 75, Timbre.CARTOON_BOING, decay = 4.5, gain = 0.48),
                SoundNote(0.0, 0.0, 45),
                SoundNote(460.0, 940.0, 75, Timbre.CARTOON_BOING, decay = 4.5, gain = 0.48),
                SoundNote(0.0, 0.0, 45),
                SoundNote(500.0, 1020.0, 75, Timbre.CARTOON_BOING, decay = 4.5, gain = 0.48),
                SoundNote(0.0, 0.0, 45),
                SoundNote(540.0, 1120.0, 75, Timbre.CARTOON_BOING, decay = 4.5, gain = 0.48),
                SoundNote(0.0, 0.0, 40),
                SoundNote(600.0, 1280.0, 120, Timbre.CARTOON_BOING, decay = 3.5, gain = 0.50)
            )

            // 10. ¡WOW! (SORPRESA): Silbido ascendente muy largo y pronunciado + campanazo agudo
            "sorpresa" -> listOf(
                SoundNote(240.0, 1850.0, 310, Timbre.WHISTLE_SLIDE, decay = 1.6, gain = 0.46),
                SoundNote(0.0, 0.0, 35),
                SoundNote(1975.53, 1975.53, 180, Timbre.BELL, decay = 3.2, gain = 0.44)
            )

            // 11. ENOJADO: Gruñido grave áspero y vibrante "GRRRRR - GRRR"
            "enojado" -> listOf(
                SoundNote(155.0, 88.0, 210, Timbre.GROWL_BUZZ, decay = 2.0, gain = 0.52),
                SoundNote(0.0, 0.0, 65),
                SoundNote(140.0, 72.0, 260, Timbre.GROWL_BUZZ, decay = 1.8, gain = 0.55)
            )

            // 12. TE EXTRAÑO (TRISTE): Clásico "waa-waa-waaa" descendente melancólico
            "triste" -> listOf(
                SoundNote(392.00, 370.00, 210, Timbre.SAD_HORN, decay = 1.8, gain = 0.44),
                SoundNote(0.0, 0.0, 45),
                SoundNote(369.99, 349.23, 210, Timbre.SAD_HORN, decay = 1.8, gain = 0.44),
                SoundNote(0.0, 0.0, 45),
                SoundNote(349.23, 293.66, 420, Timbre.SAD_HORN, decay = 1.3, gain = 0.46)
            )

            // 13. ¡FIESTA!: Fanfarria de corneta + explosión de confeti
            "fiesta" -> listOf(
                SoundNote(523.25, 523.25, 90, Timbre.PARTY_HORN, decay = 3.2, gain = 0.42),
                SoundNote(659.25, 659.25, 90, Timbre.PARTY_HORN, decay = 3.2, gain = 0.42),
                SoundNote(783.99, 783.99, 95, Timbre.PARTY_HORN, decay = 3.0, gain = 0.42),
                SoundNote(1046.50, 1140.0, 220, Timbre.PARTY_HORN, decay = 2.0, gain = 0.46),
                SoundNote(0.0, 0.0, 30),
                SoundNote(0.0, 0.0, 95, Timbre.CLAP_NOISE, decay = 7.0, gain = 0.58)
            )

            // 14. APLAUSOS: 6 palmas secas y rápidas (100% percusión real)
            "aplausos" -> listOf(
                SoundNote(0.0, 0.0, 65, Timbre.CLAP_NOISE, decay = 11.0, gain = 0.56),
                SoundNote(0.0, 0.0, 55),
                SoundNote(0.0, 0.0, 65, Timbre.CLAP_NOISE, decay = 11.0, gain = 0.56),
                SoundNote(0.0, 0.0, 55),
                SoundNote(0.0, 0.0, 65, Timbre.CLAP_NOISE, decay = 11.0, gain = 0.58),
                SoundNote(0.0, 0.0, 50),
                SoundNote(0.0, 0.0, 65, Timbre.CLAP_NOISE, decay = 11.0, gain = 0.60),
                SoundNote(0.0, 0.0, 50),
                SoundNote(0.0, 0.0, 75, Timbre.CLAP_NOISE, decay = 9.5, gain = 0.62)
            )

            // 15. ¡GENIAL! (ESTRELLA): Cascada mágica súper aguda de 6 destellos
            "estrella" -> listOf(
                SoundNote(1046.50, 1046.50, 55, Timbre.BELL, decay = 5.5, gain = 0.38),
                SoundNote(1318.51, 1318.51, 55, Timbre.BELL, decay = 5.5, gain = 0.38),
                SoundNote(1567.98, 1567.98, 55, Timbre.BELL, decay = 5.5, gain = 0.40),
                SoundNote(2093.00, 2093.00, 65, Timbre.BELL, decay = 5.0, gain = 0.42),
                SoundNote(2637.02, 2637.02, 190, Timbre.BELL, decay = 3.0, gain = 0.42)
            )

            // 16. ¡ROCK! (GUITARRA): Riff de guitarra eléctrica pesada con distorsión y power chord
            "guitarra" -> listOf(
                SoundNote(146.83, 146.83, 110, Timbre.ROCK_DISTORTION, decay = 2.6, gain = 0.48, chordRatio = 1.5),
                SoundNote(0.0, 0.0, 25),
                SoundNote(174.61, 174.61, 110, Timbre.ROCK_DISTORTION, decay = 2.6, gain = 0.48, chordRatio = 1.5),
                SoundNote(0.0, 0.0, 25),
                SoundNote(196.00, 196.00, 130, Timbre.ROCK_DISTORTION, decay = 2.4, gain = 0.48, chordRatio = 1.5),
                SoundNote(146.83, 146.83, 90, Timbre.ROCK_DISTORTION, decay = 3.0, gain = 0.48, chordRatio = 1.5),
                SoundNote(220.00, 196.00, 300, Timbre.ROCK_DISTORTION, decay = 1.6, gain = 0.52, chordRatio = 1.5)
            )

            else -> listOf(
                SoundNote(587.33, 587.33, 85, Timbre.BELL),
                SoundNote(880.0, 880.0, 140, Timbre.BELL)
            )
        }
        playSequence(notes)
    }

    fun triggerNudge() {
        vibrateNudge()
        playSequence(
            listOf(
                SoundNote(180.0, 155.0, 120, Timbre.GROWL_BUZZ, decay = 2.8, gain = 0.52),
                SoundNote(0.0, 0.0, 50),
                SoundNote(165.0, 140.0, 120, Timbre.GROWL_BUZZ, decay = 2.8, gain = 0.52),
                SoundNote(0.0, 0.0, 50),
                SoundNote(195.0, 160.0, 150, Timbre.GROWL_BUZZ, decay = 2.5, gain = 0.54)
            )
        )
    }

    private fun vibrateNudge() {
        try {
            val pattern = longArrayOf(0, 130, 60, 130, 60, 170)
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

    private fun playSequence(notes: List<SoundNote>) {
        scope.launch {
            try {
                val sampleRate = 22050
                val totalSamples = notes.sumOf { (sampleRate * it.durationMs) / 1000 }
                if (totalSamples <= 0) return@launch
                val pcm = ShortArray(totalSamples)
                var offset = 0

                for (note in notes) {
                    val count = (sampleRate * note.durationMs) / 1000
                    var phase = 0.0
                    var chordPhase = 0.0
                    for (i in 0 until count) {
                        val progress = i.toDouble() / maxOf(1, count)
                        val t = i.toDouble() / sampleRate
                        val attack = minOf(1.0, i / 120.0)
                        val env = attack * exp(-note.decay * progress)

                        val sample: Double = when (note.timbre) {
                            Timbre.CLAP_NOISE -> {
                                val noise = Random.nextDouble() * 2.0 - 1.0
                                val snap = sin(2.0 * PI * 1250.0 * t) * 0.25
                                (noise * 0.85 + snap) * exp(-note.decay * progress)
                            }
                            Timbre.KISS_SMACK -> {
                                val freq = note.startFreq + (note.endFreq - note.startFreq) * progress
                                phase += 2.0 * PI * freq / sampleRate
                                val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.55
                                (sin(phase) * 0.6 + noise) * exp(-note.decay * progress)
                            }
                            else -> {
                                val baseFreq = note.startFreq + (note.endFreq - note.startFreq) * progress
                                if (baseFreq <= 0.0) {
                                    0.0
                                } else {
                                    val vibrato = when (note.timbre) {
                                        Timbre.BIRD_CHIRP -> sin(2.0 * PI * 32.0 * t) * 140.0
                                        Timbre.SAD_HORN -> sin(2.0 * PI * 6.0 * t) * 7.0
                                        Timbre.PARTY_HORN -> sin(2.0 * PI * 14.0 * t) * 12.0
                                        else -> 0.0
                                    }
                                    val freq = maxOf(20.0, baseFreq + vibrato)
                                    phase += 2.0 * PI * freq / sampleRate
                                    if (note.chordRatio > 0.0) {
                                        chordPhase += 2.0 * PI * (freq * note.chordRatio) / sampleRate
                                    }

                                    val raw = when (note.timbre) {
                                        Timbre.BELL -> {
                                            sin(phase) * 0.75 + sin(phase * 2.75) * 0.25
                                        }
                                        Timbre.WARM_CHORD -> {
                                            val main = sin(phase) * 0.65 + sin(phase * 2.0) * 0.15
                                            val harm = if (note.chordRatio > 0.0) sin(chordPhase) * 0.45 else 0.0
                                            main + harm
                                        }
                                        Timbre.SUB_HEARTBEAT -> {
                                            tanh(sin(phase) * 1.9)
                                        }
                                        Timbre.BIRD_CHIRP -> {
                                            sin(phase) * 0.85 + sin(phase * 2.0) * 0.15
                                        }
                                        Timbre.MUSIC_BOX -> {
                                            sin(phase) * 0.8 + sin(phase * 3.0) * 0.2
                                        }
                                        Timbre.GROWL_BUZZ -> {
                                            val sq = sign(sin(phase)) * 0.5 + sin(phase * 1.5) * 0.35
                                            val am = 0.65 + 0.35 * sin(2.0 * PI * 28.0 * t)
                                            tanh(sq * 2.2) * am
                                        }
                                        Timbre.ROCK_DISTORTION -> {
                                            val root = sin(phase) + 0.5 * sin(phase * 2.0) + 0.35 * sin(phase * 3.0)
                                            val fifth = if (note.chordRatio > 0.0) sin(chordPhase) * 0.7 else 0.0
                                            tanh((root + fifth) * 3.0)
                                        }
                                        Timbre.PARTY_HORN -> {
                                            val norm = (phase / (2.0 * PI)) % 1.0
                                            val saw = 2.0 * norm - 1.0
                                            tanh((saw * 0.7 + sin(phase * 2.0) * 0.3) * 1.8)
                                        }
                                        Timbre.SAD_HORN -> {
                                            val norm = (phase / (2.0 * PI)) % 1.0
                                            val tri = 4.0 * abs(norm - 0.5) - 1.0
                                            tri * 0.7 + sin(phase * 2.0) * 0.3
                                        }
                                        Timbre.CARTOON_BOING -> {
                                            sin(phase) * 0.7 + sign(sin(phase)) * 0.25
                                        }
                                        Timbre.WHISTLE_SLIDE -> {
                                            sin(phase)
                                        }
                                        Timbre.CLAP_NOISE, Timbre.KISS_SMACK -> 0.0
                                    }
                                    raw * env
                                }
                            }
                        }

                        val clamped = (sample * note.gain).coerceIn(-0.96, 0.96)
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
                val totalMs = notes.sumOf { it.durationMs }.toLong()
                Thread.sleep(totalMs + 140L)
                track.stop()
                track.release()
            } catch (_: Exception) {
                // Evita fallos en dispositivos sin salida de audio
            }
        }
    }
}
