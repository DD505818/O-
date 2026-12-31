package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

enum class VoiceAlertCategory(val badge: String) {
    AEGIS_BREAKER("BREAKER"),
    ORDER_EXECUTION("FILL"),
    TELEMETRY("VOICE"),
}

data class VoiceAlertLogEntry(
    val id: String,
    val timeLabel: String,
    val category: VoiceAlertCategory,
    val message: String,
    val urgent: Boolean,
)

/**
 * Native Android Speech Synthesis & Audible Alert Chime engine.
 *
 * Mirrors Web Speech API (SpeechSynthesis / SpeechSynthesisUtterance) controls
 * (speech rate, pitch, cancel, priority queueing) using on-device Android TextToSpeech
 * paired with synthesized PCM audio chimes for AEGIS circuit breakers and VULTURE fills.
 */
class VoiceAlertSynthesizer(context: Context) {
    private var tts: TextToSpeech? = null
    @Volatile
    private var ready: Boolean = false
    @Volatile
    private var speechRate: Float = 1.04f
    @Volatile
    private var speechPitch: Float = 0.95f

    private val chimeExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "omega-voice-chime").apply { isDaemon = true }
    }

    init {
        val appContext = context.applicationContext
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val res = tts?.setLanguage(Locale.US)
                    ready = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
                    tts?.setSpeechRate(speechRate)
                    tts?.setPitch(speechPitch)
                } else {
                    Log.w("VoiceAlert", "TextToSpeech init failed with status=$status")
                }
            }
        } catch (t: Throwable) {
            Log.w("VoiceAlert", "TextToSpeech unavailable: ${t.message}")
            ready = false
        }
    }

    fun isReady(): Boolean = ready

    fun updateSpeechParams(rate: Float, pitch: Float) {
        speechRate = rate.coerceIn(0.75f, 1.40f)
        speechPitch = pitch.coerceIn(0.75f, 1.25f)
        tts?.setSpeechRate(speechRate)
        tts?.setPitch(speechPitch)
    }

    fun speak(
        message: String,
        category: VoiceAlertCategory = VoiceAlertCategory.TELEMETRY,
        urgent: Boolean = false,
        playChime: Boolean = true,
    ) {
        if (message.isBlank()) return
        if (playChime) {
            playAlertChimeAsync(category)
        }
        if (!ready) return
        val mode = if (urgent || category == VoiceAlertCategory.AEGIS_BREAKER) {
            TextToSpeech.QUEUE_FLUSH
        } else {
            TextToSpeech.QUEUE_ADD
        }
        tts?.speak(message, mode, null, "omega_${category.name}_${System.currentTimeMillis()}")
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Throwable) {
            // Ignore shutdown races
        }
    }

    fun shutdown() {
        ready = false
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
            // Ignore shutdown races
        }
        tts = null
        chimeExecutor.shutdownNow()
    }

    private fun playAlertChimeAsync(category: VoiceAlertCategory) {
        if (chimeExecutor.isShutdown) return
        try {
            chimeExecutor.execute {
                val tones: List<Pair<Double, Int>> = when (category) {
                    // Urgent dual-pulse descending breaker warning
                    VoiceAlertCategory.AEGIS_BREAKER -> listOf(
                        880.0 to 110,
                        0.0 to 55,
                        587.33 to 150,
                        0.0 to 55,
                        880.0 to 130,
                    )
                    // Clean ascending institutional execution fill chime
                    VoiceAlertCategory.ORDER_EXECUTION -> listOf(
                        659.25 to 75,
                        880.0 to 75,
                        1174.66 to 120,
                    )
                    // Crisp single telemetry ping
                    VoiceAlertCategory.TELEMETRY -> listOf(
                        740.0 to 85,
                    )
                }
                playPcmSequence(tones)
            }
        } catch (_: Throwable) {
            // Executor rejected during shutdown
        }
    }

    private fun playPcmSequence(tones: List<Pair<Double, Int>>) {
        val sampleRate = 22_050
        val totalSamples = tones.sumOf { (sampleRate * it.second) / 1000 }
        if (totalSamples <= 0) return

        val pcm = ShortArray(totalSamples)
        var offset = 0
        for ((freqHz, durationMs) in tones) {
            val count = (sampleRate * durationMs) / 1000
            val fadeSamples = min(count / 6, 220).coerceAtLeast(1)
            for (i in 0 until count) {
                val sample = if (freqHz <= 0.0) {
                    0
                } else {
                    val env = when {
                        i < fadeSamples -> i.toDouble() / fadeSamples
                        i > count - fadeSamples -> (count - i).toDouble() / fadeSamples
                        else -> 1.0
                    }
                    val angle = 2.0 * PI * i * freqHz / sampleRate
                    // Blend fundamental + gentle 2nd harmonic for crisp metallic timbre
                    val wave = 0.82 * sin(angle) + 0.18 * sin(angle * 2.0)
                    (wave * env * 0.36 * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                if (offset + i < pcm.size) {
                    pcm[offset + i] = sample
                }
            }
            offset += count
        }

        var track: AudioTrack? = null
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(pcm.size * 2)

            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            val sleepMs = (totalSamples * 1000L / sampleRate) + 40L
            Thread.sleep(sleepMs)
        } catch (_: Throwable) {
            // Safe fallback on headless JVM / emulator without audio sink
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Throwable) {
                // Ignore cleanup failure
            }
        }
    }
}
