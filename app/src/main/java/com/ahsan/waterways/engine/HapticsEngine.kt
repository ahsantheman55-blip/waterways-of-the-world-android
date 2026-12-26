package com.ahsan.waterways.engine

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.ahsan.waterways.model.*
import kotlin.math.roundToInt

/**
 * Tactile haptics engine for Waterways of the World.
 * Uses VibrationAttributes.USAGE_MEDIA on Android 13+ (API 33+) so Drifter's Mode
 * haptics continue cleanly overnight even when the screen turns off.
 */
class HapticsEngine(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var lastFlowPulseMs = 0L
    private var lastRiverbedPulseMs = 0L
    private var lastJunctionPulseMs = 0L
    private var lastSceneryPulseMs = 0L
    private var lastShorePulseMs = 0L

    private fun scaleAmp(raw: Int, intensity: Float): Int {
        if (intensity <= 0.01f) return 0
        return (raw * intensity.coerceIn(0f, 1f)).roundToInt().coerceIn(1, 255)
    }

    private fun dispatch(effect: VibrationEffect) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_MEDIA)
                    .build()
                vib.vibrate(effect, attrs)
            } else {
                vib.vibrate(effect)
            }
        } catch (_: Throwable) {
            // Ignore hardware vibration edge exceptions on unusual devices
        }
    }

    /**
     * Rhythmic water flow, upstream-vs-downstream direction, and boat-effort haptics,
     * layered with subtle Fisherman's Illusion sub-surface riverbed texture.
     */
    fun pulseWaterAndEffort(
        segment: WaterwaySegment,
        effort: BoatEffortState,
        settings: ExplorerSettings
    ) {
        val intensity = settings.hapticIntensity
        if (intensity <= 0.01f) return
        val now = System.currentTimeMillis()

        val intervalMs = when (segment.waterType) {
            WaterType.CANAL -> 780L
            WaterType.RIVER -> (640L - (segment.currentSpeedKnots * 55f).toLong()).coerceIn(280L, 680L)
            WaterType.ESTUARY -> 560L
            WaterType.INLAND_SEA -> 860L
            WaterType.OPEN_OCEAN -> 1050L
        }

        if (now - lastFlowPulseMs >= intervalMs) {
            lastFlowPulseMs = now
            val baseAmp = (55 + segment.currentSpeedKnots * 26f).roundToInt().coerceIn(40, 210)
            val effortAmp = (baseAmp + effort.effortLevel * 75f).roundToInt().coerceIn(45, 245)

            val effect = if (effort.isUpstream) {
                val a1 = scaleAmp(effortAmp, intensity)
                val a2 = scaleAmp((effortAmp * 0.72f).roundToInt(), intensity)
                VibrationEffect.createWaveform(
                    longArrayOf(0, 48, 36, 68),
                    intArrayOf(0, a1, 0, a2),
                    -1
                )
            } else if (segment.waterType == WaterType.OPEN_OCEAN || segment.waterType == WaterType.INLAND_SEA) {
                val low = scaleAmp((baseAmp * 0.45f).roundToInt(), intensity)
                val peak = scaleAmp((baseAmp * 0.85f).roundToInt(), intensity)
                VibrationEffect.createWaveform(
                    longArrayOf(0, 60, 75, 65),
                    intArrayOf(0, low, peak, low),
                    -1
                )
            } else {
                val soft = scaleAmp((baseAmp * 0.60f).roundToInt(), intensity)
                val tail = scaleAmp((baseAmp * 0.35f).roundToInt(), intensity)
                VibrationEffect.createWaveform(
                    longArrayOf(0, 40, 50),
                    intArrayOf(0, soft, tail),
                    -1
                )
            }
            dispatch(effect)
        }

        val bedStrength = settings.riverbedTextureIntensity * intensity
        if (bedStrength > 0.04f) {
            val bedIntervalMs = when (segment.riverbedType) {
                RiverbedType.SMOOTH_SILT -> 1650L
                RiverbedType.ROLLING_STONES -> 1150L
                RiverbedType.ROCK_GORGE -> 980L
                RiverbedType.SHIFTING_SANDBAR -> 1320L
                RiverbedType.DEEP_CHANNEL -> 2100L
            }
            if (now - lastRiverbedPulseMs >= bedIntervalMs && now - lastFlowPulseMs > 140L) {
                lastRiverbedPulseMs = now
                dispatchRiverbedTexture(segment.riverbedType, bedStrength)
            }
        }
    }

    private fun dispatchRiverbedTexture(bed: RiverbedType, strength: Float) {
        val effect = when (bed) {
            RiverbedType.SMOOTH_SILT -> VibrationEffect.createWaveform(
                longArrayOf(0, 55),
                intArrayOf(0, scaleAmp(42, strength)),
                -1
            )
            RiverbedType.ROLLING_STONES -> VibrationEffect.createWaveform(
                longArrayOf(0, 16, 26, 20, 28, 14),
                intArrayOf(0, scaleAmp(85, strength), 0, scaleAmp(105, strength), 0, scaleAmp(70, strength)),
                -1
            )
            RiverbedType.ROCK_GORGE -> VibrationEffect.createWaveform(
                longArrayOf(0, 14, 18, 14),
                intArrayOf(0, scaleAmp(135, strength), 0, scaleAmp(115, strength)),
                -1
            )
            RiverbedType.SHIFTING_SANDBAR -> VibrationEffect.createWaveform(
                longArrayOf(0, 22, 16, 24, 16, 18),
                intArrayOf(0, scaleAmp(60, strength), 0, scaleAmp(78, strength), 0, scaleAmp(52, strength)),
                -1
            )
            RiverbedType.DEEP_CHANNEL -> VibrationEffect.createWaveform(
                longArrayOf(0, 90),
                intArrayOf(0, scaleAmp(65, strength)),
                -1
            )
        }
        dispatch(effect)
    }

    fun pulseApproachingJunction(junction: ApproachingJunction, intensity: Float) {
        if (intensity <= 0.01f || junction.approachStrength < 0.25f) return
        val now = System.currentTimeMillis()
        if (now - lastJunctionPulseMs < 1300L) return
        lastJunctionPulseMs = now

        val a1 = scaleAmp((75 + 90 * junction.approachStrength).roundToInt(), intensity)
        val a2 = scaleAmp((110 + 115 * junction.approachStrength).roundToInt(), intensity)
        val timings = if (junction.branchCount >= 2) {
            longArrayOf(0, 26, 36, 26, 36, 44)
        } else {
            longArrayOf(0, 28, 42, 46)
        }
        val amps = if (junction.branchCount >= 2) {
            intArrayOf(0, a1, 0, a1, 0, a2)
        } else {
            intArrayOf(0, a1, 0, a2)
        }
        dispatch(VibrationEffect.createWaveform(timings, amps, -1))
    }

    fun pulseBankScenery(side: BankSide, intensity: Float) {
        if (intensity <= 0.01f || side == BankSide.NONE) return
        val now = System.currentTimeMillis()
        if (now - lastSceneryPulseMs < 2400L) return
        lastSceneryPulseMs = now

        val soft = scaleAmp(95, intensity)
        val bright = scaleAmp(155, intensity)
        val effect = when (side) {
            BankSide.LEFT -> VibrationEffect.createWaveform(
                longArrayOf(0, 24, 34, 48),
                intArrayOf(0, bright, 0, soft),
                -1
            )
            BankSide.RIGHT -> VibrationEffect.createWaveform(
                longArrayOf(0, 48, 34, 24),
                intArrayOf(0, soft, 0, bright),
                -1
            )
            BankSide.BOTH -> VibrationEffect.createWaveform(
                longArrayOf(0, 28, 28, 48, 28, 28),
                intArrayOf(0, bright, 0, soft, 0, bright),
                -1
            )
            BankSide.NONE -> return
        }
        dispatch(effect)
    }

    fun pulseBoatTransition(transition: BoatTransition, intensity: Float) {
        if (intensity <= 0.01f || transition == BoatTransition.UNCHANGED) return
        val effect = when (transition) {
            BoatTransition.UPGRADED -> VibrationEffect.createWaveform(
                longArrayOf(0, 35, 30, 55, 30, 90),
                intArrayOf(0, scaleAmp(90, intensity), 0, scaleAmp(150, intensity), 0, scaleAmp(220, intensity)),
                -1
            )
            BoatTransition.DOWNGRADED -> VibrationEffect.createWaveform(
                longArrayOf(0, 80, 30, 45, 30, 28),
                intArrayOf(0, scaleAmp(190, intensity), 0, scaleAmp(125, intensity), 0, scaleAmp(75, intensity)),
                -1
            )
            BoatTransition.UNCHANGED -> return
        }
        dispatch(effect)
    }

    fun pulseEdgeClipShift(intensity: Float) {
        if (intensity <= 0.01f) return
        dispatch(
            VibrationEffect.createWaveform(
                longArrayOf(0, 22, 24, 34),
                intArrayOf(0, scaleAmp(120, intensity), 0, scaleAmp(175, intensity)),
                -1
            )
        )
    }

    fun pulseShoreWarning(isGrounded: Boolean, intensity: Float) {
        if (intensity <= 0.01f) return
        val now = System.currentTimeMillis()
        if (now - lastShorePulseMs < 550L) return
        lastShorePulseMs = now
        val amp = scaleAmp(if (isGrounded) 240 else 165, intensity)
        dispatch(
            VibrationEffect.createWaveform(
                longArrayOf(0, 55, 35, 55),
                intArrayOf(0, amp, 0, amp),
                -1
            )
        )
    }

    fun cancel() {
        runCatching { vibrator?.cancel() }
    }
}
