package com.hololivedeck.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.hololivedeck.data.models.AppSettingsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.sin

class SoundAndHapticManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var soundEnabled: Boolean = true

    @Volatile
    private var musicVolume: Float = 0.45f

    @Volatile
    private var sfxVolume: Float = 0.75f

    @Volatile
    private var hapticsEnabled: Boolean = true

    @Volatile
    private var appInForeground: Boolean = true

    private val lastAttackSfxMs = AtomicLong(0L)
    private var musicJob: Job? = null

    private val vibrator: Vibrator? by lazy {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun updateSettings(settings: AppSettingsState) {
        soundEnabled = settings.soundEnabled
        musicVolume = settings.musicVolume.coerceIn(0f, 1f)
        sfxVolume = settings.sfxVolume.coerceIn(0f, 1f)
        hapticsEnabled = settings.hapticsEnabled
        syncAmbientMusicState()
    }

    fun setAppForeground(inForeground: Boolean) {
        appInForeground = inForeground
        syncAmbientMusicState()
    }

    private fun syncAmbientMusicState() {
        val shouldPlayMusic = appInForeground && soundEnabled && musicVolume > 0.02f
        if (shouldPlayMusic) {
            if (musicJob?.isActive != true) {
                startAmbientSynthLoop()
            }
        } else {
            musicJob?.cancel()
            musicJob = null
        }
    }

    private fun startAmbientSynthLoop() {
        musicJob = scope.launch {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()

                // Gentle idol-stage synth pad progression (Fmaj7 -> G6 -> Em7 -> Am7)
                val chordProgression = listOf(
                    doubleArrayOf(174.61, 220.00, 261.63, 329.63),
                    doubleArrayOf(196.00, 246.94, 293.66, 329.63),
                    doubleArrayOf(164.81, 196.00, 246.94, 293.66),
                    doubleArrayOf(220.00, 261.63, 329.63, 392.00)
                )

                val chunkSamples = sampleRate / 10 // 100ms chunks
                val buffer = ShortArray(chunkSamples)
                var sampleIndex = 0L
                val samplesPerChord = sampleRate * 2 // 2 seconds per chord

                while (isActive && appInForeground && soundEnabled && musicVolume > 0.02f) {
                    val vol = musicVolume * 0.11f
                    for (i in 0 until chunkSamples) {
                        val globalSample = sampleIndex + i
                        val chordIdx = ((globalSample / samplesPerChord) % chordProgression.size).toInt()
                        val chordPos = (globalSample % samplesPerChord).toFloat() / samplesPerChord
                        val env = when {
                            chordPos < 0.12f -> chordPos / 0.12f
                            chordPos > 0.85f -> (1f - chordPos) / 0.15f
                            else -> 1f
                        }.coerceIn(0f, 1f)

                        val chord = chordProgression[chordIdx]
                        val t = globalSample.toDouble() / sampleRate
                        var mixed = 0.0
                        for (freq in chord) {
                            mixed += sin(2.0 * PI * freq * t)
                        }
                        mixed /= chord.size
                        val pcm = (mixed * vol * env * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        buffer[i] = pcm.toShort()
                    }
                    sampleIndex += chunkSamples
                    track.write(buffer, 0, chunkSamples)
                }
            } catch (_: Throwable) {
                // Ignore audio hardware failures cleanly
            } finally {
                try {
                    track?.pause()
                    track?.flush()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun playUiTap() {
        hapticTap()
        playToneSequence(
            notes = listOf(880.0 to 28, 1174.66 to 34),
            baseGain = 0.22f
        )
    }

    fun playDeploy() {
        hapticTap()
        playToneSequence(
            notes = listOf(523.25 to 40, 659.25 to 40, 783.99 to 65),
            baseGain = 0.28f
        )
    }

    fun playAttack(isCrit: Boolean) {
        val now = System.currentTimeMillis()
        val prev = lastAttackSfxMs.get()
        if (now - prev < 95L) return
        if (!lastAttackSfxMs.compareAndSet(prev, now)) return

        if (isCrit) {
            playToneSequence(
                notes = listOf(987.77 to 26, 1318.51 to 38),
                baseGain = 0.20f
            )
        } else {
            playToneSequence(
                notes = listOf(620.0 to 22),
                baseGain = 0.14f
            )
        }
    }

    fun playDevourOrSacrifice() {
        hapticImpact()
        playToneSequence(
            notes = listOf(246.94 to 50, 329.63 to 50, 493.88 to 80),
            baseGain = 0.34f
        )
    }

    fun playCursorPower() {
        hapticImpact()
        playToneSequence(
            notes = listOf(587.33 to 45, 880.0 to 45, 1174.66 to 75),
            baseGain = 0.32f
        )
    }

    fun playBossAlert() {
        hapticBossWarning()
        playToneSequence(
            notes = listOf(311.13 to 90, 233.08 to 90, 311.13 to 130),
            baseGain = 0.38f
        )
    }

    fun playWaveClear() {
        hapticImpact()
        playToneSequence(
            notes = listOf(523.25 to 55, 659.25 to 55, 783.99 to 55, 1046.50 to 110),
            baseGain = 0.30f
        )
    }

    fun playRunEnd(victory: Boolean) {
        if (victory) {
            hapticImpact()
            playToneSequence(
                notes = listOf(523.25 to 70, 659.25 to 70, 783.99 to 70, 1046.50 to 160),
                baseGain = 0.35f
            )
        } else {
            hapticBossWarning()
            playToneSequence(
                notes = listOf(392.0 to 90, 349.23 to 90, 293.66 to 150),
                baseGain = 0.32f
            )
        }
    }

    fun hapticTap() {
        vibrateOneShot(18L, 70)
    }

    fun hapticImpact() {
        vibrateOneShot(42L, 145)
    }

    fun hapticBossWarning() {
        if (!hapticsEnabled) return
        try {
            val vib = vibrator ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = longArrayOf(0L, 55L, 55L, 85L)
                val amplitudes = intArrayOf(0, 170, 0, 220)
                vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(90L)
            }
        } catch (_: Throwable) {
        }
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int) {
        if (!hapticsEnabled) return
        try {
            val vib = vibrator ?: return
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        } catch (_: Throwable) {
        }
    }

    private fun playToneSequence(notes: List<Pair<Double, Int>>, baseGain: Float) {
        if (!soundEnabled || sfxVolume <= 0.01f) return
        val effectiveGain = (baseGain * sfxVolume).coerceIn(0f, 0.55f)
        scope.launch {
            val sampleRate = 22050
            val totalSamples = notes.sumOf { (_, ms) -> (sampleRate * ms) / 1000 }
            if (totalSamples <= 0) return@launch

            val pcm = ShortArray(totalSamples)
            var cursor = 0
            for ((freq, ms) in notes) {
                val count = (sampleRate * ms) / 1000
                for (i in 0 until count) {
                    val progress = i.toFloat() / count.coerceAtLeast(1)
                    val env = when {
                        progress < 0.08f -> progress / 0.08f
                        progress > 0.72f -> (1f - progress) / 0.28f
                        else -> 1f
                    }.coerceIn(0f, 1f)
                    val t = i.toDouble() / sampleRate
                    val wave = sin(2.0 * PI * freq * t) + 0.25 * sin(4.0 * PI * freq * t)
                    val sample = (wave * 0.75 * env * effectiveGain * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    if (cursor < pcm.size) {
                        pcm[cursor++] = sample.toShort()
                    }
                }
            }

            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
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
                val totalMs = notes.sumOf { it.second }.toLong()
                delay(totalMs + 30L)
            } catch (_: Throwable) {
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun release() {
        musicJob?.cancel()
        scope.cancel()
    }
}
