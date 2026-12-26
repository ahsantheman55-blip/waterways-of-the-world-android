package com.ahsan.waterways.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.ahsan.waterways.data.WaterwayNetworks
import com.ahsan.waterways.engine.EdgeClipViewport
import com.ahsan.waterways.model.*

/**
 * Custom full-width tactile waterway map view supporting Daytime Explorer's Mode
 * with Edge-Clip Seamless Map Continuation and live vessel tracking in Drifter's Mode.
 */
class WaterwayMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    interface TouchExplorerListener {
        fun onFingerExplore(worldX: Float, worldY: Float, dx: Float, dy: Float, edgeClip: EdgeClipResult?)
        fun onFingerLifted()
    }

    private var network: WaterwayNetwork = WaterwayNetworks.blackSeaNetwork
    private var viewport: EdgeClipViewport = EdgeClipViewport(
        worldWidth = network.worldWidth,
        worldHeight = network.worldHeight,
        viewportWidth = 960f,
        viewportHeight = 760f
    )

    private var mode: ExplorationMode = ExplorationMode.DAYTIME_EXPLORER
    private var listener: TouchExplorerListener? = null

    private var vesselWorldX: Float = 1250f
    private var vesselWorldY: Float = 900f
    private var lastTouchWorldX: Float? = null
    private var lastTouchWorldY: Float? = null
    private var lastEdgeShiftMs: Long = 0L

    private val bgPaint = Paint().apply {
        color = Color.parseColor("#0D1B2A")
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint().apply {
        color = Color.parseColor("#415A77")
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val edgeZonePaint = Paint().apply {
        color = Color.parseColor("#22384D")
        style = Paint.Style.STROKE
        strokeWidth = 10f
    }
    private val waterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#77C9D4")
        style = Paint.Style.FILL
    }
    private val vesselPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFD166")
        style = Paint.Style.FILL
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E0E1DD")
        textSize = 26f
    }

    init {
        isFocusable = true
        contentDescription = "Tactile waterway exploration map. Drag your finger across the screen in Daytime Explorer's Mode to feel river currents, boat effort, riverbed texture, junctions, and bank scenery. Reaching any screen edge shifts the map seamlessly without resetting."
        setNetwork(WaterwayNetworks.blackSeaNetwork)
    }

    fun setTouchExplorerListener(l: TouchExplorerListener?) {
        listener = l
    }

    fun setExplorationMode(newMode: ExplorationMode) {
        mode = newMode
        invalidate()
    }

    fun setNetwork(newNetwork: WaterwayNetwork) {
        network = newNetwork
        viewport = EdgeClipViewport(
            worldWidth = newNetwork.worldWidth,
            worldHeight = newNetwork.worldHeight,
            viewportWidth = 960f,
            viewportHeight = 760f
        )
        val startNode = newNetwork.nodeById(newNetwork.startNodeId)
        if (startNode != null) {
            vesselWorldX = startNode.x
            vesselWorldY = startNode.y
            viewport.centreOn(startNode.x, startNode.y)
        }
        invalidate()
    }

    fun setVesselWorldPosition(worldX: Float, worldY: Float, autoCentre: Boolean) {
        vesselWorldX = worldX
        vesselWorldY = worldY
        if (autoCentre) {
            viewport.centreOn(worldX, worldY)
        }
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (mode != ExplorationMode.DAYTIME_EXPLORER) {
            return super.onTouchEvent(event)
        }
        if (width <= 0 || height <= 0) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val normX = (event.x / width.toFloat()).coerceIn(0f, 1f)
                val normY = (event.y / height.toFloat()).coerceIn(0f, 1f)

                val now = System.currentTimeMillis()
                var clipResult: EdgeClipResult? = null
                if (now - lastEdgeShiftMs > 650L) {
                    val candidate = viewport.checkAndApplyEdgeClip(normX, normY)
                    if (candidate.shifted) {
                        lastEdgeShiftMs = now
                        clipResult = candidate
                    }
                }

                val (wx, wy) = if (clipResult != null) {
                    clipResult.worldX to clipResult.worldY
                } else {
                    viewport.toWorld(normX, normY)
                }

                val prevX = lastTouchWorldX ?: wx
                val prevY = lastTouchWorldY ?: wy
                val dx = wx - prevX
                val dy = wy - prevY
                lastTouchWorldX = wx
                lastTouchWorldY = wy

                vesselWorldX = wx
                vesselWorldY = wy
                invalidate()

                listener?.onFingerExplore(wx, wy, dx, dy, clipResult)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                lastTouchWorldX = null
                lastTouchWorldY = null
                listener?.onFingerLifted()
                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        canvas.drawRect(0f, 0f, w, h, bgPaint)
        canvas.drawRect(8f, 8f, w - 8f, h - 8f, edgeZonePaint)
        canvas.drawRect(2f, 2f, w - 2f, h - 2f, borderPaint)

        for (seg in network.segments) {
            if (seg.waypoints.size < 2) continue
            waterPaint.color = when (seg.waterType) {
                WaterType.CANAL -> Color.parseColor("#52B788")
                WaterType.RIVER -> Color.parseColor("#48CAE4")
                WaterType.ESTUARY -> Color.parseColor("#0096C7")
                WaterType.INLAND_SEA -> Color.parseColor("#0077B6")
                WaterType.OPEN_OCEAN -> Color.parseColor("#023E8A")
            }
            waterPaint.strokeWidth = when (seg.waterType) {
                WaterType.CANAL -> 12f
                WaterType.RIVER -> 20f
                WaterType.ESTUARY -> 30f
                WaterType.INLAND_SEA -> 44f
                WaterType.OPEN_OCEAN -> 56f
            }

            val path = Path()
            seg.waypoints.forEachIndexed { idx, (wx, wy) ->
                val sx = ((wx - viewport.viewportX) / viewport.viewportWidth) * w
                val sy = ((wy - viewport.viewportY) / viewport.viewportHeight) * h
                if (idx == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
            }
            canvas.drawPath(path, waterPaint)
        }

        for (node in network.nodes) {
            val sx = ((node.x - viewport.viewportX) / viewport.viewportWidth) * w
            val sy = ((node.y - viewport.viewportY) / viewport.viewportHeight) * h
            if (sx in -40f..(w + 40f) && sy in -40f..(h + 40f)) {
                canvas.drawCircle(sx, sy, if (node.isJunction) 12f else 9f, nodePaint)
                canvas.drawText(node.name, sx + 14f, sy - 8f, labelPaint)
            }
        }

        val vx = ((vesselWorldX - viewport.viewportX) / viewport.viewportWidth) * w
        val vy = ((vesselWorldY - viewport.viewportY) / viewport.viewportHeight) * h
        canvas.drawCircle(vx, vy, 16f, vesselPaint)
    }
}
