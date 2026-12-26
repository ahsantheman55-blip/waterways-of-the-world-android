package com.ahsan.waterways.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.ahsan.waterways.model.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/**
 * Real-time stereo AudioTrack mixer blending:
 * 1. Primary waterway flow using bundled Wikimedia Commons Creative Commons PCM WAV loops,
 *    calibrated dynamically in pitch, filter cutoff, and sea-swell envelope.
 * 2. Approaching river / tributary / estuary spatial stereo layer panned towards the junction.
 * 3. Persistent vessel acoustic presence (hull, wake, and engine/water lap) matched to BoatClass
 *    and modulated by boat effort.
 * 4. Light stereo-panned bank-scenery chime on notable left, right, or both-bank highlights.
 */
class SpatialAudioEngine(private val context: Context) {

    private val sampleRate = 22050
    private val sampleLibrary = mutableMapOf<String, ShortArray>()

    @Volatile private var running = false
    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    @Volatile private var primaryWaterType: WaterType = WaterType.OPEN_OCEAN
    @Volatile private var primarySpeedKnots: Float = 1.8f
    @Volatile private var approachWaterType: WaterType? = null
    @Volatile private var approachSpeedKnots: Float = 2.0f
    @Volatile private var approachStrength: Float = 0f
    @Volatile private var approachPan: Float = 0f
    @Volatile private var currentBoat: BoatClass = BoatClass.OCEAN_GOING_SHIP
    @Volatile private var boatEffort: Float = 0.2f
    @Volatile private var settings: ExplorerSettings = ExplorerSettings()
    @Volatile private var isGrounded: Boolean = false

    @Volatile private var chimeSamplesLeft: Int = 0
    @Volatile private var chimePan: Float = 0f
    private var chimePhase1 = 0.0
    private var chimePhase2 = 0.0

    var loadedCreativeCommonsCount: Int = 0
        private set

    init {
        loadBundledSamples()
    }

    private fun loadBundledSamples() {
        val assetNames = listOf(
            "water_canal_gentle",
            "water_river_slow",
            "water_river_stony",
            "water_river_fast",
            "water_estuary_wash",
            "water_rapids_fall"
        )
        for (name in assetNames) {
            val pcm = readWavPcm("audio/" + name + ".wav")
            if (pcm != null && pcm.isNotEmpty()) {
                sampleLibrary[name] = pcm
                loadedCreativeCommonsCount++
            }
        }
    }

    private fun readWavPcm(assetPath: String): ShortArray? {
        return try {
            context.assets.open(assetPath).use { stream ->
                val bytes = stream.readBytes()
                if (bytes.size <= 44) return null
                var pos = 12
                var dataOffset = 44
                var dataSize = bytes.size - 44
                while (pos + 8 <= bytes.size) {
                    val id = String(bytes, pos, 4, Charsets.US_ASCII)
                    val chunkSize = ByteBuffer.wrap(bytes, pos + 4, 4)
                        .order(ByteOrder.LITTLE_ENDIAN).int
                    if (id == "data") {
                        dataOffset = pos + 8
                        dataSize = minOf(chunkSize, bytes.size - dataOffset)
                        break
                    }
                    pos += 8 + chunkSize + (chunkSize and 1)
                }
                val sampleCount = dataSize / 2
                val out = ShortArray(sampleCount)
                val bb = ByteBuffer.wrap(bytes, dataOffset, sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until sampleCount) {
                    out[i] = bb.short
                }
                out
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun selectSampleKey(waterType: WaterType, speedKnots: Float): String = when (waterType) {
        WaterType.CANAL -> "water_canal_gentle"
        WaterType.RIVER -> when {
            speedKnots >= 4.2f -> "water_river_fast"
            speedKnots >= 3.0f -> "water_river_stony"
            else -> "water_river_slow"
        }
        WaterType.ESTUARY -> if (speedKnots >= 3.8f) "water_rapids_fall" else "water_estuary_wash"
        WaterType.INLAND_SEA -> "water_estuary_wash"
        WaterType.OPEN_OCEAN -> "water_river_slow"
    }

    fun updateState(
        segment: WaterwaySegment,
        boat: BoatClass,
        effort: BoatEffortState,
        approaching: ApproachingJunction?,
        grounded: Boolean,
        newSettings: ExplorerSettings
    ) {
        primaryWaterType = segment.waterType
        primarySpeedKnots = segment.currentSpeedKnots
        currentBoat = boat
        boatEffort = effort.effortLevel
        isGrounded = grounded
        settings = newSettings

        if (approaching != null && approaching.approachStrength > 0.05f) {
            approachWaterType = approaching.incomingSegment.waterType
            approachSpeedKnots = approaching.incomingSegment.currentSpeedKnots
            approachStrength = approaching.approachStrength
            approachPan = approaching.stereoPan
        } else {
            approachStrength = 0f
        }
    }

    fun updateSettings(newSettings: ExplorerSettings) {
        settings = newSettings
    }

    fun triggerBankSceneryChime(side: BankSide) {
        if (side == BankSide.NONE) return
        chimePan = when (side) {
            BankSide.LEFT -> -0.78f
            BankSide.RIGHT -> 0.78f
            BankSide.BOTH -> 0f
            BankSide.NONE -> 0f
        }
        chimePhase1 = 0.0
        chimePhase2 = 0.0
        chimeSamplesLeft = (sampleRate * 0.55f).toInt()
    }

    @Synchronized
    fun start() {
        if (running) return
        running = true
        audioThread = Thread(::renderLoop, "WaterwaysAudioMixer").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    @Synchronized
    fun stop() {
        running = false
        audioThread?.join(400)
        audioThread = null
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        }
        audioTrack = null
    }

    private fun renderLoop() {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        track.play()

        val framesPerChunk = 1024
        val stereoBuf = ShortArray(framesPerChunk * 2)

        var primaryPos = 0.0
        var approachPos = 0.0
        var swellPhase = 0.0
        var enginePhase1 = 0.0
        var enginePhase2 = 0.0
        var wakeLp = 0f
        var primaryLp = 0f
        var prngState = 0x1234567

        while (running) {
            val s = settings
            val pKey = selectSampleKey(primaryWaterType, primarySpeedKnots)
            val pBuf = sampleLibrary[pKey]
            val pRate = when (primaryWaterType) {
                WaterType.CANAL -> 0.85 + (primarySpeedKnots * 0.06)
                WaterType.RIVER -> 0.82 + (primarySpeedKnots * 0.09)
                WaterType.ESTUARY -> 0.78 + (primarySpeedKnots * 0.07)
                WaterType.INLAND_SEA -> 0.62 + (primarySpeedKnots * 0.05)
                WaterType.OPEN_OCEAN -> 0.48 + (primarySpeedKnots * 0.04)
            }.coerceIn(0.42, 1.45)

            val pCutoff = when (primaryWaterType) {
                WaterType.CANAL -> 0.42f
                WaterType.RIVER -> (0.35f + primarySpeedKnots * 0.08f).coerceIn(0.35f, 0.85f)
                WaterType.ESTUARY -> 0.48f
                WaterType.INLAND_SEA -> 0.28f
                WaterType.OPEN_OCEAN -> 0.18f
            }

            val aType = approachWaterType
            val aBuf = if (aType != null) sampleLibrary[selectSampleKey(aType, approachSpeedKnots)] else null
            val aGain = (approachStrength * s.approachingRiverBlend * s.waterFlowVolume * 0.68f).coerceIn(0f, 0.9f)
            val aLeftGain = aGain * ((1f - approachPan) * 0.5f).coerceIn(0.1f, 1f)
            val aRightGain = aGain * ((1f + approachPan) * 0.5f).coerceIn(0.1f, 1f)

            val waterGain = if (isGrounded) s.waterFlowVolume * 0.22f else s.waterFlowVolume * 0.78f
            val vesselGain = if (isGrounded) s.vesselSoundVolume * 0.15f else s.vesselSoundVolume * 0.36f

            val baseEngineHz = when (currentBoat) {
                BoatClass.NARROW_CANAL_BOAT -> 96.0
                BoatClass.RIVER_CRUISER -> 76.0
                BoatClass.COASTAL_ESTUARY_EXPLORER -> 58.0
                BoatClass.OCEAN_GOING_SHIP -> 42.0
            } + (boatEffort * 14.0)

            val swellHz = when (primaryWaterType) {
                WaterType.OPEN_OCEAN -> 0.14
                WaterType.INLAND_SEA -> 0.21
                WaterType.ESTUARY -> 0.28
                else -> 0.0
            }

            for (i in 0 until framesPerChunk) {
                prngState = prngState xor (prngState shl 13)
                prngState = prngState xor (prngState ushr 17)
                prngState = prngState xor (prngState shl 5)
                val white = (prngState and 0xFFFF) / 32768f - 1f

                val rawPrimary = if (pBuf != null && pBuf.isNotEmpty()) {
                    val idx = primaryPos.toInt() % pBuf.size
                    val nextIdx = (idx + 1) % pBuf.size
                    val frac = (primaryPos - primaryPos.toInt()).toFloat()
                    val v = pBuf[idx] * (1f - frac) + pBuf[nextIdx] * frac
                    primaryPos += pRate
                    if (primaryPos >= pBuf.size) primaryPos -= pBuf.size
                    v / 32768f
                } else {
                    white * 0.35f
                }

                primaryLp += pCutoff * (rawPrimary - primaryLp)
                var swellEnv = 1f
                if (swellHz > 0.0) {
                    swellPhase += 2.0 * PI * swellHz / sampleRate
                    if (swellPhase > 2.0 * PI) swellPhase -= 2.0 * PI
                    swellEnv = 0.65f + 0.35f * sin(swellPhase).toFloat()
                }
                val primarySample = primaryLp * swellEnv * waterGain

                var approachSample = 0f
                if (aGain > 0.01f && aBuf != null && aBuf.isNotEmpty()) {
                    val idx = approachPos.toInt() % aBuf.size
                    approachSample = aBuf[idx] / 32768f
                    approachPos += 0.95
                    if (approachPos >= aBuf.size) approachPos -= aBuf.size
                }

                enginePhase1 += 2.0 * PI * baseEngineHz / sampleRate
                enginePhase2 += 2.0 * PI * (baseEngineHz * 1.5) / sampleRate
                if (enginePhase1 > 2.0 * PI) enginePhase1 -= 2.0 * PI
                if (enginePhase2 > 2.0 * PI) enginePhase2 -= 2.0 * PI
                wakeLp += 0.08f * (white - wakeLp)
                val hullHum = (sin(enginePhase1).toFloat() * 0.55f + sin(enginePhase2).toFloat() * 0.25f) *
                    (0.75f + 0.45f * boatEffort)
                val vesselSample = (hullHum * 0.55f + wakeLp * 0.65f) * vesselGain

                var chimeL = 0f
                var chimeR = 0f
                if (chimeSamplesLeft > 0) {
                    val env = (chimeSamplesLeft / (sampleRate * 0.55f)).coerceIn(0f, 1f)
                    chimePhase1 += 2.0 * PI * 528.0 / sampleRate
                    chimePhase2 += 2.0 * PI * 660.0 / sampleRate
                    val tone = (sin(chimePhase1).toFloat() * 0.6f + sin(chimePhase2).toFloat() * 0.4f) * env * 0.18f
                    chimeL = tone * ((1f - chimePan) * 0.5f).coerceIn(0.15f, 1f)
                    chimeR = tone * ((1f + chimePan) * 0.5f).coerceIn(0.15f, 1f)
                    chimeSamplesLeft--
                }

                val left = (primarySample + approachSample * aLeftGain + vesselSample + chimeL).coerceIn(-0.98f, 0.98f)
                val right = (primarySample + approachSample * aRightGain + vesselSample + chimeR).coerceIn(-0.98f, 0.98f)

                stereoBuf[i * 2] = (left * 32767f).toInt().toShort()
                stereoBuf[i * 2 + 1] = (right * 32767f).toInt().toShort()
            }

            if (running) {
                track.write(stereoBuf, 0, stereoBuf.size)
            }
        }
    }
}
