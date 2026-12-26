package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.floor
import kotlin.math.sin

object AudioSynth {
    private const val SAMPLE_RATE = 22050
    private const val BUFFER_SIZE = 2048
    private val scope = CoroutineScope(Dispatchers.Default)
    private var appContext: Context? = null
    private var staticLoopJob: Job? = null
    private var streamingJob: Job? = null
    @Volatile private var audioTrack: AudioTrack? = null

    // Queue for lightweight audio chunks
    private val audioQueue = ConcurrentLinkedQueue<ShortArray>()

    fun init(context: Context) {
        appContext = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.applicationContext.createAttributionContext("game_audio")
        } else {
            context.applicationContext
        }
        initStreamingTrack()
    }

    private fun initStreamingTrack() {
        if (audioTrack != null) return
        try {
            val minBufferSize = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(BUFFER_SIZE * 2)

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
                .setBufferSizeInBytes(minBufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                appContext?.let { builder.setContext(it) }
            }

            audioTrack = builder.build().apply {
                play()
            }

            // Start audio dispatcher coroutine
            streamingJob?.cancel()
            streamingJob = scope.launch {
                val track = audioTrack
                while (isActive && track != null && track === audioTrack) {
                    val chunk = audioQueue.poll()
                    if (track != null && track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        if (chunk != null) {
                            try {
                                track.write(chunk, 0, chunk.size, AudioTrack.WRITE_BLOCKING)
                            } catch (_: IllegalStateException) {
                                break // Activity stopped while a write was pending.
                            }
                        } else {
                            delay(10)
                        }
                    } else {
                        delay(50)
                    }
                }
            }
        } catch (e: Exception) {
            // Handle devices with audio limitations
        }
    }

    fun playSound(type: SoundType, interferenceLevel: Float = 0f) {
        if (audioTrack == null) return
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
                // Fail gracefully
            }
        }
    }

    fun startNanobotAmbientStaticGenerator(interferenceProvider: () -> Float) {
        if (audioTrack == null || staticLoopJob?.isActive == true) return
        staticLoopJob = scope.launch {
            while (isActive) {
                try {
                    val pct = interferenceProvider().coerceIn(0f, 100f)
                    if (pct > 1.5f) {
                        playNanobotStatic(pct)
                        val intervalMs = (240L - (pct * 2.0f).toLong()).coerceAtLeast(35L)
                        delay(intervalMs)
                    } else {
                        delay(250L)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    delay(300L)
                }
            }
        }
    }

    suspend fun playNanobotStatic(interferencePct: Float) {
        val level = interferencePct.coerceIn(0f, 100f)
        val durationMs = (100 + (level * 0.6f).toInt()).coerceAtMost(180)
        val numSamples = (SAMPLE_RATE * (durationMs / 1000.0)).toInt()
        if (numSamples <= 0) return

        val buffer = ShortArray(numSamples)
        val baseFreq = 110f + (level / 100f) * 3290f
        val pulseRate = 3f + (level / 100f) * 38f
        val bitDepth = when {
            level > 70f -> 3
            level > 35f -> 4
            else -> 6
        }
        val quantizeSteps = (1 shl bitDepth).toFloat()
        var lfsr = 0xACE1

        for (i in 0 until numSamples) {
            val t = i.toFloat() / SAMPLE_RATE
            val bit = ((lfsr shr 0) xor (lfsr shr 2) xor (lfsr shr 3) xor (lfsr shr 5)) and 1
            lfsr = (lfsr shr 1) or (bit shl 15)
            val lfsrNoise = ((lfsr and 0xFF) / 127.5f) - 1.0f

            val freqMod = baseFreq + sin(2.0 * Math.PI * pulseRate * t).toFloat() * (baseFreq * 0.45f)
            val angle = 2.0 * Math.PI * freqMod * t
            val squareWave = if (sin(angle) >= 0.0) 1.0f else -1.0f

            val rawSample = lfsrNoise * 0.65f + squareWave * 0.35f
            val quantizedSample = (floor(rawSample * quantizeSteps) / quantizeSteps).coerceIn(-1.0f, 1.0f)
            val volume = (0.04f + (level / 100f) * 0.32f).coerceIn(0.02f, 0.38f)
            val envelope = 1.0f - (i.toFloat() / numSamples) * 0.3f
            
            val finalVal = (quantizedSample * 32767.0f * volume * envelope).toInt().coerceIn(-32768, 32767)
            buffer[i] = finalVal.toShort()
        }

        enqueueBuffer(buffer)
    }

    private fun playTone(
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
            
            val envelope = amplitudeMod?.invoke(i, numSamples) ?: (1.0f - i.toFloat() / numSamples)
            val finalVal = (sampleSum * 32767.0f * 0.35f * envelope).toInt().coerceIn(-32768, 32767)
            buffer[i] = finalVal.toShort()
        }

        enqueueBuffer(buffer)
    }

    private fun playScannerSweep() {
        val durationMs = 220
        val numSamples = (SAMPLE_RATE * (durationMs / 1000.0)).toInt()
        val buffer = ShortArray(numSamples)
        
        for (i in 0 until numSamples) {
            val progress = i.toFloat() / numSamples
            val currentFreq = 400f + progress * 1600f
            val t = i.toFloat() / SAMPLE_RATE
            val angle = 2.0 * Math.PI * currentFreq * t
            val valOut = sin(angle).toFloat()
            val envelope = 1.0f - progress
            buffer[i] = (valOut * 32767.0f * 0.28f * envelope).toInt().toShort()
        }

        enqueueBuffer(buffer)
    }

    private fun playHackBuzz() {
        playTone(listOf(110f, 165f), 300, isSquareWave = true) { i, max ->
            val step = i / (max / 4)
            if (step % 2 == 0) 0.8f else 0.4f
        }
    }

    private fun playAlertSiren() {
        val durationMs = 500
        val numSamples = (SAMPLE_RATE * (durationMs / 1000.0)).toInt()
        val buffer = ShortArray(numSamples)
        
        for (i in 0 until numSamples) {
            val progress = i.toFloat() / numSamples
            val mod = sin(2.0 * Math.PI * 5.0 * progress).toFloat()
            val currentFreq = 600f + mod * 200f
            val t = i.toFloat() / SAMPLE_RATE
            val angle = 2.0 * Math.PI * currentFreq * t
            
            val sampleVal = if (sin(angle) >= 0.0) 1.0f else -1.0f
            buffer[i] = (sampleVal * 32767.0f * 0.22f).toInt().toShort()
        }

        enqueueBuffer(buffer)
    }

    private fun playRebootChords() {
        playTone(listOf(261.63f, 329.63f, 392.00f, 523.25f), 450, isSquareWave = false)
    }

    private fun playFootstepChirp() {
        playTone(listOf(80f), 30, isSquareWave = true) { i, max ->
            1.0f - (i.toFloat() / max)
        }
    }

    fun stop() {
        staticLoopJob?.cancel()
        staticLoopJob = null
        streamingJob?.cancel()
        streamingJob = null
        val track = audioTrack
        audioTrack = null
        audioQueue.clear()
        if (track != null) {
            runCatching { track.pause() }
            runCatching { track.flush() }
            runCatching { track.release() }
        }
        appContext = null
    }

    private fun enqueueBuffer(buffer: ShortArray) {
        if (audioTrack == null) return
        if (audioQueue.size < 6) {
            audioQueue.offer(buffer)
        }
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
