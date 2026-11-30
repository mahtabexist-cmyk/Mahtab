package com.example.watch

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.roundToInt

enum class SoundBoostProfile(
    val label: String,
    val shortLabel: String
) {
    VOICE_CLARITY("Voice Clarity", "Voice"),
    SMOOTH_WARM("Smooth Warm", "Warm"),
    PURE_GAIN("Pure Gain", "Pure")
}

/**
 * Real multi-stage DSP audio enhancement & media focus controller for Focus Watch.
 *
 * - API 28+ (Android 9+): Uses `DynamicsProcessing` on audio session 0 with a 6-band pre-EQ
 *   vocal clarity/warmth curve, 3-band soft-knee MBC (brings up quiet lecture speech without
 *   harsher transients), smooth ramped input gain (+0 dB to +12 dB), and a -0.8 dB look-ahead
 *   limiter to prevent digital clipping at 200%.
 * - API < 28 (or fallback if OEM omits DynamicsProcessing): Bounded `LoudnessEnhancer` curve
 *   with stepped ramp + clean `STREAM_MUSIC` volume restoration.
 */
class WatchAudioBoostController(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val audioManager: AudioManager? = runCatching {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }.getOrNull()

    private var dynamicsProcessing: DynamicsProcessing? = null
    private var dpInitialized = false
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var enhancerInitialized = false

    private var baselineMusicVolume: Int? = null
    private var currentAppliedBoostPercent: Int = 100
    private var currentAppliedGainMb: Int = 0
    private var currentProfile: SoundBoostProfile = SoundBoostProfile.VOICE_CLARITY
    private var rampJob: Job? = null

    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { }

    fun setProfile(profile: SoundBoostProfile) {
        if (currentProfile == profile) return
        currentProfile = profile
        applyBoostPercent(currentAppliedBoostPercent, forceReapply = true)
    }

    fun applyBoostPercent(
        boostPercent: Int,
        forceReapply: Boolean = false,
        immediate: Boolean = false
    ) {
        val clamped = boostPercent.coerceIn(100, 200)
        currentAppliedBoostPercent = clamped
        syncStreamVolumeForBoost(clamped)

        val targetGainMb = calculateGainMillibels(clamped)
        val hasActiveProcessor = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && dynamicsProcessing != null) || loudnessEnhancer != null
        if (!forceReapply && targetGainMb == currentAppliedGainMb && (targetGainMb == 0 || hasActiveProcessor)) {
            return
        }

        val dp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && (targetGainMb > 0 || dpInitialized)) {
            ensureDynamicsProcessing()
        } else {
            null
        }

        rampJob?.cancel()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && dp != null) {
            val startPercent = if (currentAppliedGainMb == 0 && targetGainMb > 0) 100 else currentPercentFromGainMb(currentAppliedGainMb)
            if (immediate || (!forceReapply && startPercent == clamped)) {
                val dpOk = runCatching {
                    if (clamped > 100) {
                        dp.enabled = true
                        if (!dp.hasControl()) {
                            throw IllegalStateException("DynamicsProcessing hasControl=false")
                        }
                        applyDynamicsStage(dp, clamped, currentProfile)
                    } else {
                        applyDynamicsStage(dp, 100, currentProfile)
                        dp.enabled = false
                    }
                    true
                }.getOrDefault(false)
                if (dpOk) {
                    currentAppliedGainMb = targetGainMb
                    return
                }
                applyViaLoudnessFallback(clamped, immediate = true)
                return
            }

            rampJob = scope.launch(Dispatchers.Main.immediate) {
                runCatching {
                    if (clamped > 100) {
                        dp.enabled = true
                        if (!dp.hasControl()) {
                            throw IllegalStateException("DynamicsProcessing hasControl=false")
                        }
                    }
                    val steps = 6
                    for (step in 1..steps) {
                        val fraction = step.toFloat() / steps.toFloat()
                        val interpPct = (startPercent + ((clamped - startPercent) * fraction)).roundToInt().coerceIn(100, 200)
                        applyDynamicsStage(dp, interpPct, currentProfile)
                        currentAppliedGainMb = calculateGainMillibels(interpPct)
                        if (step < steps) {
                            delay(10L)
                        }
                    }
                    if (clamped <= 100) {
                        applyDynamicsStage(dp, 100, currentProfile)
                        dp.enabled = false
                    }
                    currentAppliedGainMb = targetGainMb
                }.onFailure {
                    applyViaLoudnessFallback(clamped, immediate = false)
                }
            }
            return
        }

        applyViaLoudnessFallback(clamped, immediate = immediate)
    }

    private fun applyViaLoudnessFallback(boostPercent: Int, immediate: Boolean) {
        val targetPublicMb = calculateGainMillibels(boostPercent)
        val targetFallbackMb = calculateFallbackEnhancerMb(boostPercent)
        val enhancer = if (targetFallbackMb > 0 || enhancerInitialized) {
            ensureLoudnessEnhancer()
        } else {
            null
        }

        if (enhancer == null) {
            currentAppliedGainMb = targetPublicMb
            return
        }

        val startFallbackMb = calculateFallbackEnhancerMb(currentPercentFromGainMb(currentAppliedGainMb))
        if (immediate || startFallbackMb == targetFallbackMb) {
            runCatching {
                enhancer.setTargetGain(targetFallbackMb)
                enhancer.enabled = targetFallbackMb > 0
            }
            currentAppliedGainMb = targetPublicMb
            return
        }

        rampJob = scope.launch(Dispatchers.Main.immediate) {
            runCatching {
                if (targetFallbackMb > 0) {
                    enhancer.enabled = true
                }
                val steps = 6
                for (step in 1..steps) {
                    val fraction = step.toFloat() / steps.toFloat()
                    val interpolated = (startFallbackMb + ((targetFallbackMb - startFallbackMb) * fraction)).roundToInt()
                    enhancer.setTargetGain(interpolated)
                    if (step < steps) {
                        delay(10L)
                    }
                }
                if (targetFallbackMb <= 0) {
                    enhancer.setTargetGain(0)
                    enhancer.enabled = false
                }
                currentAppliedGainMb = targetPublicMb
            }.onFailure {
                currentAppliedGainMb = 0
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun ensureDynamicsProcessing(): DynamicsProcessing? {
        if (dpInitialized) return dynamicsProcessing
        dpInitialized = true
        dynamicsProcessing = runCatching {
            val builder = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                true,
                6,
                true,
                3,
                false,
                0,
                true
            )
            builder.setPreferredFrameDuration(10.0f)
            val cfg = builder.build()
            DynamicsProcessing(0, 0, cfg).apply {
                enabled = false
            }
        }.getOrNull()
        return dynamicsProcessing
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun applyDynamicsStage(
        dp: DynamicsProcessing,
        boostPercent: Int,
        profile: SoundBoostProfile
    ) {
        val intensity = ((boostPercent - 100).coerceIn(0, 100)) / 100f
        val gainDb = calculateDynamicsGainDb(boostPercent)
        dp.setInputGainAllChannelsTo(gainDb)

        val bandGains = calculateProfileEqGainsDb(profile, intensity)
        val eq = DynamicsProcessing.Eq(true, true, EQ_BAND_FREQUENCIES.size)
        for (i in EQ_BAND_FREQUENCIES.indices) {
            eq.setBand(
                i,
                DynamicsProcessing.EqBand(
                    true,
                    EQ_BAND_FREQUENCIES[i],
                    bandGains[i]
                )
            )
        }
        dp.setPreEqAllChannelsTo(eq)

        val mbcActive = boostPercent > 100
        val mbc = DynamicsProcessing.Mbc(true, mbcActive, 3)
        val cutoffs = floatArrayOf(250f, 2500f, 20000f)
        val postGains = floatArrayOf(4.0f * intensity, 6.0f * intensity, 5.5f * intensity)
        val preGain = 1.5f * intensity
        val ratio = 1.45f + (0.35f * intensity)
        val threshold = -26.0f + (4.0f * (1f - intensity))
        for (b in 0..2) {
            mbc.setBand(
                b,
                DynamicsProcessing.MbcBand(
                    mbcActive,
                    cutoffs[b],
                    12.0f,
                    140.0f,
                    ratio,
                    threshold,
                    10.0f,
                    -90.0f,
                    1.0f,
                    preGain,
                    postGains[b]
                )
            )
        }
        dp.setMbcAllChannelsTo(mbc)

        val limiter = DynamicsProcessing.Limiter(
            true,
            true,
            0,
            1.5f,
            75.0f,
            10.0f,
            -0.3f,
            0.0f
        )
        dp.setLimiterAllChannelsTo(limiter)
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                dynamicsProcessing?.apply {
                    setInputGainAllChannelsTo(0f)
                    enabled = false
                    release()
                }
            }
        }
        dynamicsProcessing = null
        dpInitialized = false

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
        currentAppliedBoostPercent = 100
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
        const val MAX_DYNAMICS_GAIN_DB = 12.0f
        private val EQ_BAND_FREQUENCIES = floatArrayOf(80f, 240f, 800f, 1800f, 3600f, 8000f)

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

        fun calculateDynamicsGainDb(boostPercent: Int): Float {
            val clamped = boostPercent.coerceIn(100, 200)
            if (clamped <= 100) return 0f
            val normalized = (clamped - 100).toFloat() / 100f
            return (MAX_DYNAMICS_GAIN_DB * normalized.pow(0.85f)).coerceIn(0f, MAX_DYNAMICS_GAIN_DB)
        }

        fun calculateProfileEqGainsDb(profile: SoundBoostProfile, intensity: Float): FloatArray {
            val t = intensity.coerceIn(0f, 1f)
            return when (profile) {
                SoundBoostProfile.VOICE_CLARITY -> floatArrayOf(
                    -1.5f * t,
                    0.4f * t,
                    1.0f * t,
                    2.2f * t,
                    2.6f * t,
                    1.0f * t
                )
                SoundBoostProfile.SMOOTH_WARM -> floatArrayOf(
                    1.8f * t,
                    1.4f * t,
                    0.6f * t,
                    1.0f * t,
                    0.6f * t,
                    -0.4f * t
                )
                SoundBoostProfile.PURE_GAIN -> floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f)
            }
        }

        private fun calculateFallbackEnhancerMb(boostPercent: Int): Int {
            val clamped = boostPercent.coerceIn(100, 200)
            if (clamped <= 100) return 0
            val normalized = (clamped - 100).toFloat() / 100f
            return (1600f * normalized.pow(0.85f)).roundToInt().coerceIn(0, 1600)
        }

        private fun currentPercentFromGainMb(gainMb: Int): Int {
            if (gainMb <= 0) return 100
            val ratio = (gainMb.toFloat() / MAX_SAFE_GAIN_MILLIBELS.toFloat()).coerceIn(0f, 1f)
            return (100f + 100f * ratio.pow(1f / 0.85f)).roundToInt().coerceIn(100, 200)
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
