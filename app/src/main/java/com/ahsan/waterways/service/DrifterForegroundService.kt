package com.ahsan.waterways.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.ahsan.waterways.data.SettingsStore
import com.ahsan.waterways.data.WaterwayNetworks
import com.ahsan.waterways.engine.HapticsEngine
import com.ahsan.waterways.engine.NarratorEngine
import com.ahsan.waterways.engine.NavigationEngine
import com.ahsan.waterways.engine.SpatialAudioEngine
import com.ahsan.waterways.model.*

/**
 * Foreground Service keeping Drifter's Mode audio, British-English narrative,
 * and USAGE_MEDIA haptics running smoothly overnight even when the screen turns off.
 */
class DrifterForegroundService : Service() {

    interface DriftListener {
        fun onDriftStateUpdated(snapshot: DriftSnapshot)
    }

    data class DriftSnapshot(
        val isDrifting: Boolean,
        val networkId: String,
        val segment: WaterwaySegment,
        val boatClass: BoatClass,
        val effort: BoatEffortState,
        val worldX: Float,
        val worldY: Float,
        val progress: Float,
        val approaching: ApproachingJunction?,
        val activeScenery: BankScenery?,
        val nextOptionsText: String
    )

    inner class LocalBinder : Binder() {
        fun getService(): DrifterForegroundService = this@DrifterForegroundService
    }

    private val binder = LocalBinder()
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var settingsStore: SettingsStore
    private lateinit var haptics: HapticsEngine
    private lateinit var audio: SpatialAudioEngine
    private lateinit var narrator: NarratorEngine
    private var wakeLock: PowerManager.WakeLock? = null

    private var listener: DriftListener? = null
    private var isDrifting = false
    private var network: WaterwayNetwork = WaterwayNetworks.blackSeaNetwork
    private var currentSegment: WaterwaySegment = network.segments.first()
    private var fromNodeId: String = network.startNodeId
    private var toNodeId: String = currentSegment.otherEnd(fromNodeId) ?: currentSegment.toNodeId
    private var previousNodeId: String? = null
    private var segmentProgress: Float = 0f
    private var currentBoat: BoatClass = BoatClass.OCEAN_GOING_SHIP
    private var lastAnnouncedSceneryTitle: String? = null
    private var lastNarrationMs = 0L

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!isDrifting) return
            stepDrift()
            handler.postDelayed(this, 260L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        haptics = HapticsEngine(this)
        audio = SpatialAudioEngine(this)
        narrator = NarratorEngine(this)
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopDrifting()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val netId = intent.getStringExtra(EXTRA_NETWORK_ID) ?: settingsStore.loadNetworkId()
                startDrifting(netId)
            }
        }
        return START_STICKY
    }

    fun setListener(l: DriftListener?) {
        listener = l
    }

    fun getLoadedCreativeCommonsCount(): Int = audio.loadedCreativeCommonsCount

    fun refreshSettings(settings: ExplorerSettings) {
        audio.updateSettings(settings)
        narrator.setNarrativeVolume(settings.narrativeVolume)
    }

    fun startDrifting(networkId: String) {
        val settings = settingsStore.loadSettings()
        network = WaterwayNetworks.byId(networkId)
        fromNodeId = network.startNodeId
        previousNodeId = null
        currentSegment = NavigationEngine.selectNextSegment(
            network, fromNodeId, null, settings.routeDifficulty
        ) ?: network.segments.first()
        toNodeId = currentSegment.otherEnd(fromNodeId) ?: currentSegment.toNodeId
        segmentProgress = 0.05f
        currentBoat = currentSegment.maxAllowedBoatClass
        lastAnnouncedSceneryTitle = null
        lastNarrationMs = 0L
        isDrifting = true

        acquireWakeLock()
        val notification = buildNotification(currentSegment.name, currentBoat.displayName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        narrator.setNarrativeVolume(settings.narrativeVolume)
        audio.start()

        val nextOptions = describeNextOptions(toNodeId, fromNodeId)
        narrator.speak(
            "Drifter's Mode started on the " + network.name + ". You are aboard a " + currentBoat.displayName + " along " + currentSegment.name + ". " + nextOptions,
            interrupt = true
        )
        lastNarrationMs = System.currentTimeMillis()

        handler.removeCallbacks(tickRunnable)
        handler.post(tickRunnable)
    }

    fun stopDrifting() {
        isDrifting = false
        handler.removeCallbacks(tickRunnable)
        audio.stop()
        haptics.cancel()
        narrator.stop()
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun stepDrift() {
        val settings = settingsStore.loadSettings()
        narrator.setNarrativeVolume(settings.narrativeVolume)

        val forward = currentSegment.fromNodeId == fromNodeId
        val rawProg = if (forward) segmentProgress else (1f - segmentProgress)
        val (wx, wy) = NavigationEngine.pointAlongSegment(currentSegment, rawProg)

        val nextProg = (rawProg + if (forward) 0.03f else -0.03f).coerceIn(0f, 1f)
        val (nx, ny) = NavigationEngine.pointAlongSegment(currentSegment, nextProg)
        val effort = NavigationEngine.computeBoatEffort(nx - wx, ny - wy, currentSegment, currentBoat)

        val probe = NavigationEngine.probeWorldPosition(network, wx, wy)

        audio.updateState(currentSegment, currentBoat, effort, probe.approachingJunction, false, settings)
        haptics.pulseWaterAndEffort(currentSegment, effort, settings)
        probe.approachingJunction?.let { haptics.pulseApproachingJunction(it, settings.hapticIntensity) }

        val scenery = probe.activeBankScenery
        if (scenery != null && scenery.title != lastAnnouncedSceneryTitle) {
            lastAnnouncedSceneryTitle = scenery.title
            haptics.pulseBankScenery(scenery.side, settings.hapticIntensity)
            audio.triggerBankSceneryChime(scenery.side)
            narrator.speak(scenery.side.displayName + ": " + scenery.title + ". " + scenery.description, interrupt = false)
        }

        val nextOptionsText = describeNextOptions(toNodeId, fromNodeId)

        val now = System.currentTimeMillis()
        if (now - lastNarrationMs > 28000L) {
            lastNarrationMs = now
            narrator.speak(
                "Cruising along " + currentSegment.name + " in your " + currentBoat.displayName + ". " + effort.description + ". Riverbed beneath you is " + currentSegment.riverbedType.displayName + ". " + nextOptionsText,
                interrupt = false
            )
        }

        listener?.onDriftStateUpdated(
            DriftSnapshot(
                isDrifting = true,
                networkId = network.id,
                segment = currentSegment,
                boatClass = currentBoat,
                effort = effort,
                worldX = wx,
                worldY = wy,
                progress = segmentProgress,
                approaching = probe.approachingJunction,
                activeScenery = scenery,
                nextOptionsText = nextOptionsText
            )
        )

        segmentProgress += 0.0085f * settings.driftSpeed
        if (segmentProgress >= 1f) {
            advanceToNextSegment(settings)
        }
    }

    private fun advanceToNextSegment(settings: ExplorerSettings) {
        previousNodeId = fromNodeId
        fromNodeId = toNodeId
        val nextSeg = NavigationEngine.selectNextSegment(
            network, fromNodeId, previousNodeId, settings.routeDifficulty
        ) ?: currentSegment

        currentSegment = nextSeg
        toNodeId = nextSeg.otherEnd(fromNodeId) ?: nextSeg.toNodeId
        segmentProgress = 0.02f
        lastAnnouncedSceneryTitle = null

        val (newBoat, transition) = NavigationEngine.resolveBoatClass(currentSegment, currentBoat)
        currentBoat = newBoat
        if (transition != BoatTransition.UNCHANGED) {
            haptics.pulseBoatTransition(transition, settings.hapticIntensity)
        }

        val boatPhrase = when (transition) {
            BoatTransition.UPGRADED -> "Upgrading to a " + currentBoat.displayName + ". "
            BoatTransition.DOWNGRADED -> "Stepping down to a " + currentBoat.displayName + ". "
            BoatTransition.UNCHANGED -> ""
        }
        val nextOptions = describeNextOptions(toNodeId, fromNodeId)
        narrator.speak(
            boatPhrase + "Now entering " + currentSegment.name + ", " + currentSegment.waterType.displayName + ". " + nextOptions,
            interrupt = false
        )
        lastNarrationMs = System.currentTimeMillis()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(currentSegment.name, currentBoat.displayName))
    }

    private fun describeNextOptions(aheadNodeId: String, currentFromId: String): String {
        val node = network.nodeById(aheadNodeId) ?: return ""
        val branches = network.segmentsFrom(aheadNodeId).filter { it.otherEnd(aheadNodeId) != currentFromId }
        return if (branches.isEmpty()) {
            "Ahead lies " + node.name + ", where the voyage will gently turn back into the network."
        } else {
            val names = branches.joinToString(" or ") { it.name }
            "Ahead at " + node.name + ", you could continue onto " + names + "."
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WaterwaysOfTheWorld::DrifterOvernightLock").apply {
            setReferenceCounted(false)
            acquire(10 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Waterways Drifter's Mode",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Drifter's Mode water audio and haptics running overnight."
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(waterwayName: String, boatName: String): Notification {
        val stopIntent = Intent(this, DrifterForegroundService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Drifter's Mode Active")
            .setContentText(waterwayName + " (" + boatName + ")")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Stop Drifting", stopPending)
            .build()
    }

    override fun onDestroy() {
        stopDrifting()
        narrator.shutdown()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "waterways_drifter_channel"
        const val NOTIFICATION_ID = 4201
        const val ACTION_START = "com.ahsan.waterways.action.START_DRIFT"
        const val ACTION_STOP = "com.ahsan.waterways.action.STOP_DRIFT"
        const val EXTRA_NETWORK_ID = "network_id"
    }
}
