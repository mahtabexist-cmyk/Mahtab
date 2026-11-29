package com.example.watch

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Smooth, distortion-safe audio boost and media audio-focus controller for Focus Watch.
 *
 * Uses a bounded perceptual LoudnessEnhancer gain curve (up to +10 dB / 1000 mB, leveraging
 * Android's built-in dynamic limiter to prevent harsh clipping) combined with gentle stepped
 * ramping and clean STREAM_MUSIC baseline restoration on reset or exit.
 */
class WatchAudioBoostController(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val audioManager: AudioManager? = runCatching {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }.getOrNull()

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var enhancerInitialized = false
    private var baselineMusicVolume: Int? = null
    private var currentAppliedGainMb: Int = 0
    private var rampJob: Job? = null

    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { /* handled cleanly by WebView/AudioTrack */ }

    fun applyBoostPercent(boostPercent: Int) {
        val clamped = boostPercent.coerceIn(100, 200)
        syncStreamVolumeForBoost(clamped)

        val targetGainMb = calculateGainMillibels(clamped)
        if (targetGainMb == currentAppliedGainMb && (targetGainMb == 0 || loudnessEnhancer != null)) {
            return
        }

        val enhancer = if (targetGainMb > 0 || enhancerInitialized) {
            ensureLoudnessEnhancer()
        } else {
            null
        }

        rampJob?.cancel()
        if (enhancer == null) {
            currentAppliedGainMb = targetGainMb
            return
        }

        val startGainMb = currentAppliedGainMb
        if (startGainMb == targetGainMb) {
            runCatching {
                enhancer.setTargetGain(targetGainMb)
                enhancer.enabled = targetGainMb > 0
            }
            return
        }

        rampJob = scope.launch(Dispatchers.Main.immediate) {
            runCatching {
                if (targetGainMb > 0) {
                    enhancer.enabled = true
                }
                val steps = 10
                for (step in 1..steps) {
                    val fraction = step.toFloat() / steps.toFloat()
                    val interpolated = (startGainMb + ((targetGainMb - startGainMb) * fraction)).roundToInt()
                    enhancer.setTargetGain(interpolated)
                    currentAppliedGainMb = interpolated
                    if (step < steps) {
                        delay(14L)
                    }
                }
                if (targetGainMb <= 0) {
                    enhancer.setTargetGain(0)
                    enhancer.enabled = false
                }
                currentAppliedGainMb = targetGainMb
            }.onFailure {
                currentAppliedGainMb = 0
            }
        }
    }

    fun requestPlaybackFocus() {
        val am = audioManager ?: return
        if (hasAudioFocus) return
        runCatching {
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(true)
                    .setOnAudioFocusChangeListener(audioFocusListener)
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    audioFocusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
            hasAudioFocus = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        }
    }

    fun abandonPlaybackFocus() {
        val am = audioManager ?: return
        if (!hasAudioFocus) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusListener)
            }
        }
        hasAudioFocus = false
    }

    fun release() {
        rampJob?.cancel()
        rampJob = null
        abandonPlaybackFocus()
        restoreBaselineVolume()
        runCatching {
            loudnessEnhancer?.apply {
                setTargetGain(0)
                enabled = false
                release()
            }
        }
        loudnessEnhancer = null
        enhancerInitialized = false
        currentAppliedGainMb = 0
    }

    private fun ensureLoudnessEnhancer(): LoudnessEnhancer? {
        if (enhancerInitialized) return loudnessEnhancer
        enhancerInitialized = true
        loudnessEnhancer = runCatching {
            LoudnessEnhancer(0).apply {
                setTargetGain(0)
                enabled = false
            }
        }.getOrNull()
        return loudnessEnhancer
    }

    private fun syncStreamVolumeForBoost(boostPercent: Int) {
        val am = audioManager ?: return
        runCatching {
            if (am.isVolumeFixed) return@runCatching
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (maxVol <= 0) return@runCatching
            if (boostPercent > 100) {
                val currentVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                val base = baselineMusicVolume ?: currentVol.also { baselineMusicVolume = it }
                val targetVol = calculateBoostedStreamVolume(base, maxVol, boostPercent)
                if (currentVol < targetVol) {
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                }
            } else {
                restoreBaselineVolume()
            }
        }
    }

    private fun restoreBaselineVolume() {
        val am = audioManager ?: return
        val savedBase = baselineMusicVolume ?: return
        baselineMusicVolume = null
        runCatching {
            if (am.isVolumeFixed) return@runCatching
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (maxVol <= 0) return@runCatching
            val clampedBase = savedBase.coerceIn(0, maxVol)
            if (am.getStreamVolume(AudioManager.STREAM_MUSIC) > clampedBase) {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, clampedBase, 0)
            }
        }
    }

    companion object {
        const val MAX_SAFE_GAIN_MILLIBELS = 1000

        /**
         * Maps 100..200% boost to a smooth perceptual gain curve in millibels (0..1000 mB / +10 dB).
         * Capped at +10 dB so Android's dynamic range limiter preserves clear voice audio without clipping.
         */
        fun calculateGainMillibels(boostPercent: Int): Int {
            val clamped = boostPercent.coerceIn(100, 200)
            if (clamped <= 100) return 0
            val normalized = (clamped - 100).toFloat() / 100f
            return (MAX_SAFE_GAIN_MILLIBELS * normalized.pow(0.85f))
                .roundToInt()
                .coerceIn(0, MAX_SAFE_GAIN_MILLIBELS)
        }

        fun calculateBoostedStreamVolume(baseVolume: Int, maxVolume: Int, boostPercent: Int): Int {
            if (maxVolume <= 0) return 0
            val clampedBase = baseVolume.coerceIn(0, maxVolume)
            val clampedBoost = boostPercent.coerceIn(100, 200)
            if (clampedBoost <= 100) return clampedBase
            val boostFraction = (clampedBoost - 100) / 100f
            return (clampedBase + ((maxVolume - clampedBase) * boostFraction).roundToInt())
                .coerceIn(clampedBase, maxVolume)
        }
    }
}
