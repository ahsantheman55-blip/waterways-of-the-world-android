package com.ahsan.waterways.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.ahsan.waterways.R
import com.ahsan.waterways.data.SettingsStore
import com.ahsan.waterways.data.WaterwayNetworks
import com.ahsan.waterways.engine.HapticsEngine
import com.ahsan.waterways.engine.NarratorEngine
import com.ahsan.waterways.engine.NavigationEngine
import com.ahsan.waterways.engine.SpatialAudioEngine
import com.ahsan.waterways.model.*
import com.ahsan.waterways.service.DrifterForegroundService
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity(),
    WaterwayMapView.TouchExplorerListener,
    DrifterForegroundService.DriftListener {

    private lateinit var settingsStore: SettingsStore
    private lateinit var settings: ExplorerSettings
    private lateinit var currentNetwork: WaterwayNetwork
    private var currentMode: ExplorationMode = ExplorationMode.DAYTIME_EXPLORER

    // Local engines used during Daytime Explorer's Mode
    private lateinit var localHaptics: HapticsEngine
    private lateinit var localAudio: SpatialAudioEngine
    private lateinit var localNarrator: NarratorEngine

    // Bound Foreground Service used during Drifter's Mode (overnight audio + haptics)
    private var drifterService: DrifterForegroundService? = null
    private var serviceBound = false
    private var isDrifting = false

    private var activeBoat: BoatClass = BoatClass.OCEAN_GOING_SHIP
    private var lastSegmentId: String? = null
    private var lastSceneryTitle: String? = null

    private lateinit var mapView: WaterwayMapView
    private lateinit var tvStatusTitle: TextView
    private lateinit var tvStatusDetails: TextView
    private lateinit var btnDaytimeMode: Button
    private lateinit var btnDrifterMode: Button
    private lateinit var btnBlackSea: Button
    private lateinit var btnGreatLakes: Button
    private lateinit var btnDriftToggle: Button
    private lateinit var btnCredits: Button

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as? DrifterForegroundService.LocalBinder ?: return
            drifterService = binder.getService()
            serviceBound = true
            drifterService?.setListener(this@MainActivity)
            drifterService?.refreshSettings(settings)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            serviceBound = false
            drifterService = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        settingsStore = SettingsStore(this)
        settings = settingsStore.loadSettings()
        currentNetwork = WaterwayNetworks.byId(settingsStore.loadNetworkId())
        currentMode = settingsStore.loadMode()

        localHaptics = HapticsEngine(this)
        localAudio = SpatialAudioEngine(this)
        localNarrator = NarratorEngine(this)
        localNarrator.setNarrativeVolume(settings.narrativeVolume)

        bindViews()
        setupControls()
        setupSliders()
        requestNotificationPermissionIfNeeded()

        val svcIntent = Intent(this, DrifterForegroundService::class.java)
        bindService(svcIntent, serviceConnection, Context.BIND_AUTO_CREATE)

        applyNetwork(currentNetwork, announce = false)
        applyMode(currentMode, announce = false)
    }

    private fun bindViews() {
        mapView = findViewById(R.id.waterwayMapView)
        tvStatusTitle = findViewById(R.id.tvStatusTitle)
        tvStatusDetails = findViewById(R.id.tvStatusDetails)
        btnDaytimeMode = findViewById(R.id.btnDaytimeMode)
        btnDrifterMode = findViewById(R.id.btnDrifterMode)
        btnBlackSea = findViewById(R.id.btnBlackSea)
        btnGreatLakes = findViewById(R.id.btnGreatLakes)
        btnDriftToggle = findViewById(R.id.btnDriftToggle)
        btnCredits = findViewById(R.id.btnCredits)
        mapView.setTouchExplorerListener(this)
    }

    private fun setupControls() {
        btnDaytimeMode.setOnClickListener {
            applyMode(ExplorationMode.DAYTIME_EXPLORER, announce = true)
        }
        btnDrifterMode.setOnClickListener {
            applyMode(ExplorationMode.DRIFTER, announce = true)
        }
        btnBlackSea.setOnClickListener {
            applyNetwork(WaterwayNetworks.blackSeaNetwork, announce = true)
        }
        btnGreatLakes.setOnClickListener {
            applyNetwork(WaterwayNetworks.greatLakesNetwork, announce = true)
        }
        btnDriftToggle.setOnClickListener {
            if (isDrifting) {
                stopDrifterService()
            } else {
                startDrifterService()
            }
        }
        btnCredits.setOnClickListener {
            showAudioCreditsDialog()
        }
    }

    private fun setupSliders() {
        bindPercentSlider(
            R.id.seekHaptic,
            R.id.tvHapticLabel,
            "Haptic Intensity",
            settings.hapticIntensity
        ) { v ->
            settings = settings.copy(hapticIntensity = v)
            persistAndSyncSettings()
        }

        bindPercentSlider(
            R.id.seekWaterVol,
            R.id.tvWaterVolLabel,
            "Water Flow Volume",
            settings.waterFlowVolume
        ) { v ->
            settings = settings.copy(waterFlowVolume = v)
            persistAndSyncSettings()
        }

        bindPercentSlider(
            R.id.seekVesselVol,
            R.id.tvVesselVolLabel,
            "Vessel Sound Volume",
            settings.vesselSoundVolume
        ) { v ->
            settings = settings.copy(vesselSoundVolume = v)
            persistAndSyncSettings()
        }

        bindPercentSlider(
            R.id.seekApproachBlend,
            R.id.tvApproachBlendLabel,
            "Approaching River Blend",
            settings.approachingRiverBlend
        ) { v ->
            settings = settings.copy(approachingRiverBlend = v)
            persistAndSyncSettings()
        }

        bindPercentSlider(
            R.id.seekNarrativeVol,
            R.id.tvNarrativeVolLabel,
            "Narrative Volume",
            settings.narrativeVolume
        ) { v ->
            settings = settings.copy(narrativeVolume = v)
            persistAndSyncSettings()
        }

        bindPercentSlider(
            R.id.seekRiverbed,
            R.id.tvRiverbedLabel,
            "Riverbed Texture (Fisherman's Illusion)",
            settings.riverbedTextureIntensity
        ) { v ->
            settings = settings.copy(riverbedTextureIntensity = v)
            persistAndSyncSettings()
        }

        val seekRoute = findViewById<SeekBar>(R.id.seekRouteDifficulty)
        val tvRoute = findViewById<TextView>(R.id.tvRouteDifficultyLabel)
        fun updateRouteLabel(v: Float) {
            val pct = (v * 100f).roundToInt()
            val style = when {
                pct < 30 -> "Fast Open-Water"
                pct > 70 -> "Scenic Inland"
                else -> "Balanced"
            }
            val text = "Route Style: " + style + " (" + pct + " percent scenic)"
            tvRoute.text = text
            seekRoute.contentDescription = text
        }
        seekRoute.progress = (settings.routeDifficulty * 100f).roundToInt()
        updateRouteLabel(settings.routeDifficulty)
        seekRoute.setOnSeekBarChangeListener(simpleSeekListener { p ->
            val v = p / 100f
            settings = settings.copy(routeDifficulty = v)
            updateRouteLabel(v)
            persistAndSyncSettings()
        })

        val seekSpeed = findViewById<SeekBar>(R.id.seekDriftSpeed)
        val tvSpeed = findViewById<TextView>(R.id.tvDriftSpeedLabel)
        fun updateSpeedLabel(v: Float) {
            val pct = (v * 100f).roundToInt()
            val text = "Drifter's Speed: " + pct + " percent"
            tvSpeed.text = text
            seekSpeed.contentDescription = text
        }
        seekSpeed.progress = ((settings.driftSpeed - 0.3f) / 1.7f * 100f).roundToInt().coerceIn(0, 100)
        updateSpeedLabel(settings.driftSpeed)
        seekSpeed.setOnSeekBarChangeListener(simpleSeekListener { p ->
            val v = 0.3f + (p / 100f) * 1.7f
            settings = settings.copy(driftSpeed = v)
            updateSpeedLabel(v)
            persistAndSyncSettings()
        })
    }

    private fun bindPercentSlider(
        seekId: Int,
        labelId: Int,
        title: String,
        initialValue: Float,
        onChange: (Float) -> Unit
    ) {
        val seek = findViewById<SeekBar>(seekId)
        val label = findViewById<TextView>(labelId)
        fun refresh(v: Float) {
            val pct = (v * 100f).roundToInt()
            val text = title + ": " + pct + " percent"
            label.text = text
            seek.contentDescription = text
        }
        seek.progress = (initialValue * 100f).roundToInt().coerceIn(0, 100)
        refresh(initialValue)
        seek.setOnSeekBarChangeListener(simpleSeekListener { p ->
            val v = p / 100f
            refresh(v)
            onChange(v)
        })
    }

    private fun simpleSeekListener(onProgress: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            if (fromUser) onProgress(progress)
        }
        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
    }

    private fun persistAndSyncSettings() {
        settingsStore.saveSettings(settings)
        localAudio.updateSettings(settings)
        localNarrator.setNarrativeVolume(settings.narrativeVolume)
        drifterService?.refreshSettings(settings)
    }

    private fun applyMode(mode: ExplorationMode, announce: Boolean) {
        currentMode = mode
        settingsStore.saveMode(mode)
        mapView.setExplorationMode(mode)

        btnDaytimeMode.isEnabled = (mode != ExplorationMode.DAYTIME_EXPLORER)
        btnDrifterMode.isEnabled = (mode != ExplorationMode.DRIFTER)

        if (mode == ExplorationMode.DAYTIME_EXPLORER) {
            if (isDrifting) stopDrifterService()
            btnDriftToggle.isEnabled = false
            btnDriftToggle.text = "Switch to Drifter's Mode for Overnight Drift"
            tvStatusTitle.text = "Daytime Explorer's Mode - " + currentNetwork.name
            tvStatusDetails.text = "Touch and drag on the map below to explore rivers, canals, seas, currents, riverbed texture, and bank scenery."
            if (announce) {
                localNarrator.speak("Daytime Explorer's Mode selected. Touch and drag the map to explore freely.", interrupt = true)
            }
        } else {
            localAudio.stop()
            localHaptics.cancel()
            btnDriftToggle.isEnabled = true
            btnDriftToggle.text = if (isDrifting) "Stop Drifting" else "Start Overnight Drifter's Mode"
            tvStatusTitle.text = "Drifter's Mode - " + currentNetwork.name
            tvStatusDetails.text = "Hands-free journey with calm British-English narrative, spatial water audio, and overnight haptics even with the screen off."
            if (announce) {
                localNarrator.speak("Drifter's Mode selected. Press Start Overnight Drifter's Mode to begin your hands-free voyage.", interrupt = true)
            }
        }
    }

    private fun applyNetwork(network: WaterwayNetwork, announce: Boolean) {
        currentNetwork = network
        settingsStore.saveNetworkId(network.id)
        mapView.setNetwork(network)
        lastSegmentId = null
        lastSceneryTitle = null
        btnBlackSea.isEnabled = (network.id != WaterwayNetworks.BLACK_SEA_ID)
        btnGreatLakes.isEnabled = (network.id != WaterwayNetworks.GREAT_LAKES_ID)

        if (isDrifting) {
            startDrifterService()
        } else {
            tvStatusTitle.text = currentMode.displayName + " - " + network.name
            tvStatusDetails.text = network.subtitle
        }
        if (announce) {
            localNarrator.speak(network.name + " loaded. " + network.subtitle, interrupt = true)
        }
    }

    private fun startDrifterService() {
        localAudio.stop()
        localHaptics.cancel()
        val intent = Intent(this, DrifterForegroundService::class.java).apply {
            action = DrifterForegroundService.ACTION_START
            putExtra(DrifterForegroundService.EXTRA_NETWORK_ID, currentNetwork.id)
        }
        ContextCompat.startForegroundService(this, intent)
        isDrifting = true
        btnDriftToggle.text = "Stop Drifting"
    }

    private fun stopDrifterService() {
        val intent = Intent(this, DrifterForegroundService::class.java).apply {
            action = DrifterForegroundService.ACTION_STOP
        }
        startService(intent)
        isDrifting = false
        btnDriftToggle.text = "Start Overnight Drifter's Mode"
        tvStatusDetails.text = "Drifter's Mode paused. Press Start Overnight Drifter's Mode whenever you wish to resume."
    }

    override fun onFingerExplore(
        worldX: Float,
        worldY: Float,
        dx: Float,
        dy: Float,
        edgeClip: EdgeClipResult?
    ) {
        localAudio.start()

        if (edgeClip != null && edgeClip.shifted) {
            localHaptics.pulseEdgeClipShift(settings.hapticIntensity)
            localNarrator.speak("Map shifted " + edgeClip.direction.spokenName + ", continuing seamlessly.", interrupt = true)
        }

        val probe = NavigationEngine.probeWorldPosition(currentNetwork, worldX, worldY)
        val seg = probe.segment

        val (newBoat, transition) = NavigationEngine.resolveBoatClass(seg, activeBoat)
        activeBoat = newBoat
        if (transition != BoatTransition.UNCHANGED) {
            localHaptics.pulseBoatTransition(transition, settings.hapticIntensity)
            val verb = if (transition == BoatTransition.UPGRADED) "Upgrading to " else "Stepping down to "
            localNarrator.speak(verb + activeBoat.displayName + ".", interrupt = false)
        }

        val effort = NavigationEngine.computeBoatEffort(dx, dy, seg, activeBoat)
        localAudio.updateState(seg, activeBoat, effort, probe.approachingJunction, probe.isGrounded, settings)

        if (probe.isGrounded || probe.isNearShore) {
            localHaptics.pulseShoreWarning(probe.isGrounded, settings.hapticIntensity)
        } else {
            localHaptics.pulseWaterAndEffort(seg, effort, settings)
        }

        probe.approachingJunction?.let { j ->
            localHaptics.pulseApproachingJunction(j, settings.hapticIntensity)
        }

        if (seg.id != lastSegmentId) {
            lastSegmentId = seg.id
            lastSceneryTitle = null
            localNarrator.speak(seg.name + ", " + seg.waterType.displayName + ". " + activeBoat.displayName + ".", interrupt = true)
        }

        val scenery = probe.activeBankScenery
        if (scenery != null && scenery.title != lastSceneryTitle) {
            lastSceneryTitle = scenery.title
            localHaptics.pulseBankScenery(scenery.side, settings.hapticIntensity)
            localAudio.triggerBankSceneryChime(scenery.side)
            localNarrator.speak(scenery.side.displayName + ": " + scenery.title + ".", interrupt = false)
        }

        val junctionLine = probe.approachingJunction?.let {
            "Approaching " + it.node.name + " (" + it.branchCount + " branches)."
        } ?: "Open channel."
        val shoreLine = when {
            probe.isGrounded -> "Grounded on shore - steer back into the channel."
            probe.isNearShore -> "Near shoreline."
            else -> effort.description + "."
        }
        tvStatusTitle.text = seg.name + " (" + activeBoat.displayName + ")"
        tvStatusDetails.text = shoreLine + " Riverbed: " + seg.riverbedType.displayName + ". " + junctionLine
    }

    override fun onFingerLifted() {
        localAudio.stop()
        localHaptics.cancel()
    }

    override fun onDriftStateUpdated(snapshot: DrifterForegroundService.DriftSnapshot) {
        runOnUiThread {
            isDrifting = snapshot.isDrifting
            btnDriftToggle.text = if (isDrifting) "Stop Drifting" else "Start Overnight Drifter's Mode"
            mapView.setVesselWorldPosition(snapshot.worldX, snapshot.worldY, autoCentre = true)
            tvStatusTitle.text = snapshot.segment.name + " (" + snapshot.boatClass.displayName + ")"
            val sceneryNote = snapshot.activeScenery?.let { " Scenery (" + it.side.displayName + "): " + it.title + "." } ?: ""
            tvStatusDetails.text = snapshot.effort.description + ". Riverbed: " + snapshot.segment.riverbedType.displayName + ". " + snapshot.nextOptionsText + sceneryNote
        }
    }

        private fun showAudioCreditsDialog() {
        val loadedCount = localAudio.loadedCreativeCommonsCount
        val msg = listOf(
            "Bundled Wikimedia Commons Creative Commons and Public Domain water recordings loaded: " + loadedCount + " of 6.",
            "",
            "1. Welling rivulet in the woods (stephan, Public Domain) - canals",
            "2. Swale (Ksd5, CC0) - steady rivers and calibrated ocean swell",
            "3. Shallow small river with stony riverbed (stephan, Public Domain) - stony rivers",
            "4. Santa Cruz river running high and fast (Matthewcasebier, CC BY-SA 4.0) - fast rivers",
            "5. Rivernoise (Secretlondon, CC BY-SA 3.0) - estuaries and inland seas",
            "6. Water fall (Benzband, CC BY-SA 3.0) - brisk rapids and narrow straits",
            "",
            "Vessel acoustic presence across all four boat classes and bank-scenery chimes are synthesized in real time."
        ).joinToString("\n")

        AlertDialog.Builder(this)
            .setTitle("Audio Credits and Licences")
            .setMessage(msg)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Keep DrifterForegroundService running overnight; only stop local daytime exploration audio
        if (currentMode == ExplorationMode.DAYTIME_EXPLORER) {
            localAudio.stop()
            localHaptics.cancel()
        }
    }

    override fun onDestroy() {
        if (serviceBound) {
            drifterService?.setListener(null)
            unbindService(serviceConnection)
            serviceBound = false
        }
        localAudio.stop()
        localHaptics.cancel()
        localNarrator.shutdown()
        super.onDestroy()
    }
}
