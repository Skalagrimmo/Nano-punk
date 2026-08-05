package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.sin

object AudioSynth {
    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(Dispatchers.Default)
    private var appContext: Context? = null
    private var staticLoopJob: Job? = null
    private var lastInterferencePct: Float = 0f

    fun init(context: Context) {
        appContext = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.applicationContext.createAttributionContext("game_audio")
        } else {
            context.applicationContext
        }
    }

    fun playSound(type: SoundType, interferenceLevel: Float = 0f) {
        scope.launch {
            try {
                when (type) {
                    SoundType.SCANNER -> playScannerSweep()
                    SoundType.HACK -> playHackBuzz()
                    SoundType.ALERT -> playAlertSiren()
                    SoundType.REBOOT -> playRebootChords()
                    SoundType.FOOTSTEP -> playFootstepChirp()
                    SoundType.NANOBOT_STATIC -> playNanobotStatic(interferenceLevel)
                }
            } catch (e: Exception) {
                // Fail gracefully if audio track is blocked or unavailable
            }
        }
    }

    /**
     * Starts background procedural audio generator that continuously synthesizes
     * low-bit static ambient sounds with pitch, pulse frequency, and bit-crush intensity
     * proportional to current nanobot interference levels.
     */
    fun startNanobotAmbientStaticGenerator(interferenceProvider: () -> Float) {
        if (staticLoopJob?.isActive == true) return
        staticLoopJob = scope.launch {
            while (true) {
                try {
                    val pct = interferenceProvider().coerceIn(0f, 100f)
                    lastInterferencePct = pct
                    if (pct > 1.5f) { // Active nanobot signal interference present
                        playNanobotStatic(pct)
                        // Frequency of static pulses increases as interference climbs
                        val intervalMs = (240L - (pct * 2.0f).toLong()).coerceAtLeast(35L)
                        delay(intervalMs)
                    } else {
                        delay(250L)
                    }
                } catch (e: Exception) {
                    delay(300L)
                }
            }
        }
    }

    /**
     * Procedural Low-Bit Synthesis for Nanobot Static Ambient Sound.
     * Uses LFSR (Linear Feedback Shift Register) 8-bit chip noise, bit-depth quantization (3-bit..6-bit),
     * and carrier wave frequency modulation scaling from 100Hz growl to 3500Hz high-frequency static.
     */
    suspend fun playNanobotStatic(interferencePct: Float) {
        val level = interferencePct.coerceIn(0f, 100f)
        val durationMs = (120 + (level * 0.8f).toInt()).coerceAtMost(220)
        val numSamples = (SAMPLE_RATE * (durationMs / 1000.0)).toInt()
        if (numSamples <= 0) return

        val buffer = ShortArray(numSamples)

        // 1. Frequency Modulation parameters based on Nanobot Interference Level
        // Base carrier frequency ramps from 110Hz up to 3400Hz
        val baseFreq = 110f + (level / 100f) * 3290f
        // Noise pulse frequency rate (modulation speed)
        val pulseRate = 3f + (level / 100f) * 38f
        
        // Low-bit quantization depth (3-bit for intense disruption, 4-bit/6-bit for milder)
        val bitDepth = when {
            level > 70f -> 3
            level > 35f -> 4
            else -> 6
        }
        val quantizeSteps = (1 shl bitDepth).toFloat()

        // 8-bit LFSR pseudo-random noise hardware seed
        var lfsr = 0xACE1

        for (i in 0 until numSamples) {
            val t = i.toFloat() / SAMPLE_RATE

            // Step LFSR 8-bit noise register
            val bit = ((lfsr shr 0) xor (lfsr shr 2) xor (lfsr shr 3) xor (lfsr shr 5)) and 1
            lfsr = (lfsr shr 1) or (bit shl 15)
            val lfsrNoise = ((lfsr and 0xFF) / 127.5f) - 1.0f

            // Frequency modulating carrier square wave
            val freqMod = baseFreq + sin(2.0 * Math.PI * pulseRate * t).toFloat() * (baseFreq * 0.45f)
            val angle = 2.0 * Math.PI * freqMod * t
            val squareWave = if (sin(angle) >= 0.0) 1.0f else -1.0f

            // Blend 8-bit LFSR static noise with modulating carrier
            val rawSample = lfsrNoise * 0.65f + squareWave * 0.35f

            // Apply Low-Bit Quantization / Bitcrush filter
            val quantizedSample = (floor(rawSample * quantizeSteps) / quantizeSteps).coerceIn(-1.0f, 1.0f)

            // Dynamic volume envelope scaled by nanobot signal interference
            val volume = (0.04f + (level / 100f) * 0.32f).coerceIn(0.02f, 0.38f)
            val envelope = 1.0f - (i.toFloat() / numSamples) * 0.3f // slight tail fade
            
            val finalVal = (quantizedSample * 32767.0f * volume * envelope).toInt().coerceIn(-32768, 32767)
            buffer[i] = finalVal.toShort()
        }

        val track = createStaticTrack(buffer)
        track.play()
        delay(durationMs.toLong() + 20L)
        track.stop()
        track.release()
    }

    private suspend fun playTone(
        frequencies: List<Float>, 
        durationMs: Int, 
        isSquareWave: Boolean = false,
        amplitudeMod: ((Int, Int) -> Float)? = null
    ) {
        val numSamples = (SAMPLE_RATE * (durationMs / 1000.0)).toInt()
        val buffer = ShortArray(numSamples)
        
        for (i in 0 until numSamples) {
            var sampleSum = 0f
            val t = i.toFloat() / SAMPLE_RATE
            
            for (freq in frequencies) {
                val angle = 2.0 * Math.PI * freq * t
                val rawValue = if (isSquareWave) {
                    if (sin(angle) >= 0.0) 1.0f else -1.0f
                } else {
                    sin(angle).toFloat()
                }
                sampleSum += rawValue
            }
            sampleSum /= frequencies.size
            
            // Apply volume envelope (fade-out or custom modulation)
            val envelope = amplitudeMod?.invoke(i, numSamples) ?: (1.0f - i.toFloat() / numSamples)
            val finalVal = (sampleSum * 32767.0f * 0.4f * envelope).toInt().coerceIn(-32768, 32767)
            buffer[i] = finalVal.toShort()
        }

        val builder = AudioTrack.Builder()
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
            .setBufferSizeInBytes(buffer.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            appContext?.let { builder.setContext(it) }
        }

        val audioTrack = builder.build()

        audioTrack.write(buffer, 0, buffer.size)
        audioTrack.play()
        
        // Wait and release
        delay(durationMs.toLong() + 50)
        audioTrack.stop()
        audioTrack.release()
    }

    private suspend fun playScannerSweep() {
        // High-pitch sliding sine wave sweep
        val durationMs = 300
        val numSamples = (SAMPLE_RATE * (durationMs / 1000.0)).toInt()
        val buffer = ShortArray(numSamples)
        
        for (i in 0 until numSamples) {
            val progress = i.toFloat() / numSamples
            val currentFreq = 400f + progress * 1600f // sweep from 400Hz to 2000Hz
            val t = i.toFloat() / SAMPLE_RATE
            val angle = 2.0 * Math.PI * currentFreq * t
            val valOut = sin(angle).toFloat()
            val envelope = 1.0f - progress
            buffer[i] = (valOut * 32767.0f * 0.3f * envelope).toInt().toShort()
        }

        val track = createStaticTrack(buffer)
        track.play()
        delay(350)
        track.stop()
        track.release()
    }

    private suspend fun playHackBuzz() {
        // Harsh noise / low-frequency square wave buzz
        playTone(listOf(110f, 165f), 400, isSquareWave = true) { i, max ->
            val step = i / (max / 4)
            if (step % 2 == 0) 0.8f else 0.4f // rapid amplitude switching
        }
    }

    private suspend fun playAlertSiren() {
        // Sliding dual-siren alert tones
        val durationMs = 800
        val numSamples = (SAMPLE_RATE * (durationMs / 1000.0)).toInt()
        val buffer = ShortArray(numSamples)
        
        for (i in 0 until numSamples) {
            val progress = i.toFloat() / numSamples
            // Siren wobble
            val mod = sin(2.0 * Math.PI * 5.0 * progress).toFloat() // 5Hz wobble
            val currentFreq = 600f + mod * 200f
            val t = i.toFloat() / SAMPLE_RATE
            val angle = 2.0 * Math.PI * currentFreq * t
            
            // Square wave makes it sound harsh and techy
            val sampleVal = if (sin(angle) >= 0.0) 1.0f else -1.0f
            buffer[i] = (sampleVal * 32767.0f * 0.25f).toInt().toShort()
        }

        val track = createStaticTrack(buffer)
        track.play()
        delay(850)
        track.stop()
        track.release()
    }

    private suspend fun playRebootChords() {
        // Major, uplifting 8-bit synthetic chord (reboot success!)
        playTone(listOf(261.63f, 329.63f, 392.00f, 523.25f), 500, isSquareWave = false)
    }

    private suspend fun playFootstepChirp() {
        // Quiet short noise click
        playTone(listOf(80f), 40, isSquareWave = true) { i, max ->
            1.0f - (i.toFloat() / max)
        }
    }

    private fun createStaticTrack(buffer: ShortArray): AudioTrack {
        val builder = AudioTrack.Builder()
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
            .setBufferSizeInBytes(buffer.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            appContext?.let { builder.setContext(it) }
        }

        val track = builder.build()
        
        track.write(buffer, 0, buffer.size)
        return track
    }
}

enum class SoundType {
    SCANNER,
    HACK,
    ALERT,
    REBOOT,
    FOOTSTEP,
    NANOBOT_STATIC
}
