package com.ahsan.waterways.engine

import com.ahsan.waterways.model.*
import java.util.PriorityQueue
import kotlin.math.*

/**
 * Pure Kotlin navigation, vessel scaling, boat-effort, edge-clip viewport,
 * route-planning, and spatial probing engine. Fully unit-testable on the JVM.
 */
object NavigationEngine {

    /**
     * Automatically downgrades vessel class when entering narrower rivers or canals,
     * and upgrades smoothly back up to larger ships on estuaries and open seas.
     */
    fun resolveBoatClass(segment: WaterwaySegment, currentBoat: BoatClass): Pair<BoatClass, BoatTransition> {
        val target = segment.maxAllowedBoatClass
        val transition = when {
            target.tier > currentBoat.tier -> BoatTransition.UPGRADED
            target.tier < currentBoat.tier -> BoatTransition.DOWNGRADED
            else -> BoatTransition.UNCHANGED
        }
        return target to transition
    }

    /**
     * Computes boat effort (0 = effortless silky glide downstream, 1 = heavy hull strain upstream
     * or against a strong ocean/strait current).
     */
    fun computeBoatEffort(
        travelDirX: Float,
        travelDirY: Float,
        segment: WaterwaySegment,
        boat: BoatClass
    ): BoatEffortState {
        val travelLen = hypot(travelDirX.toDouble(), travelDirY.toDouble()).toFloat()
        val curLen = hypot(segment.currentDirX.toDouble(), segment.currentDirY.toDouble()).toFloat()

        val alignment = if (travelLen > 0.001f && curLen > 0.001f) {
            ((travelDirX / travelLen) * (segment.currentDirX / curLen) +
                (travelDirY / travelLen) * (segment.currentDirY / curLen)).coerceIn(-1f, 1f)
        } else {
            0f
        }

        val isUpstream = alignment < -0.15f
        val currentRatio = (segment.currentSpeedKnots / boat.maxCurrentResistanceKnots).coerceIn(0f, 1.5f)

        // Downstream (alignment > 0) reduces effort; upstream (alignment < 0) raises hull strain markedly.
        val rawEffort = if (alignment >= 0f) {
            (0.18f - 0.12f * alignment + 0.10f * currentRatio).coerceIn(0.05f, 0.45f)
        } else {
            val headFactor = -alignment // 0..1
            (0.32f + headFactor * (0.48f * currentRatio + 0.28f)).coerceIn(0.25f, 1.0f)
        }

        val baseCruisingKnots = when (boat) {
            BoatClass.NARROW_CANAL_BOAT -> 4.0f
            BoatClass.RIVER_CRUISER -> 8.5f
            BoatClass.COASTAL_ESTUARY_EXPLORER -> 13.0f
            BoatClass.OCEAN_GOING_SHIP -> 18.0f
        }
        val effectiveSpeed = (baseCruisingKnots + alignment * segment.currentSpeedKnots).coerceAtLeast(1.2f)

        val description = when {
            rawEffort >= 0.72f -> "Heavy hull strain pushing hard against the current"
            isUpstream -> "Steady upstream effort working into the flow"
            alignment > 0.35f -> "Effortless silky glide riding with the current"
            else -> "Balanced headway across the current"
        }

        return BoatEffortState(
            isUpstream = isUpstream,
            alignmentWithCurrent = alignment,
            effortLevel = rawEffort,
            effectiveSpeedKnots = effectiveSpeed,
            description = description
        )
    }

    /**
     * Scores a candidate segment for Route Style:
     * routeDifficulty = 0.0 -> Fast Open-Water (prefers wide seas, large ships, easy open space)
     * routeDifficulty = 1.0 -> Scenic Inland (prefers winding rivers, narrow canals, high scenic score)
     */
    fun segmentPreferenceScore(segment: WaterwaySegment, routeDifficulty: Float): Float {
        val d = routeDifficulty.coerceIn(0f, 1f)
        val fastScore = segment.openWaterEase * 0.65f + (segment.maxAllowedBoatClass.tier / 4f) * 0.35f
        val scenicScore = segment.scenicScore * 0.60f + (1f - segment.openWaterEase) * 0.40f
        return (1f - d) * fastScore + d * scenicScore
    }

    /**
     * Selects the next connected segment from a junction according to Fast vs Scenic preference,
     * avoiding immediate backtracking unless it is a dead end.
     */
    fun selectNextSegment(
        network: WaterwayNetwork,
        currentNodeId: String,
        previousNodeId: String?,
        routeDifficulty: Float
    ): WaterwaySegment? {
        val connected = network.segmentsFrom(currentNodeId)
        if (connected.isEmpty()) return null
        val forward = connected.filter { it.otherEnd(currentNodeId) != previousNodeId }
        val pool = if (forward.isNotEmpty()) forward else connected
        return pool.maxByOrNull { segmentPreferenceScore(it, routeDifficulty) }
    }

    /**
     * Weighted shortest-path planner respecting the Fast Open-Water vs Scenic Inland axis.
     */
    fun findPath(
        network: WaterwayNetwork,
        startNodeId: String,
        goalNodeId: String,
        routeDifficulty: Float
    ): List<WaterwaySegment> {
        if (startNodeId == goalNodeId) return emptyList()
        val dist = mutableMapOf(startNodeId to 0f)
        val prevEdge = mutableMapOf<String, Pair<String, WaterwaySegment>>()
        val pq = PriorityQueue<Pair<String, Float>>(compareBy { it.second })
        pq.add(startNodeId to 0f)

        while (pq.isNotEmpty()) {
            val (u, d) = pq.poll() ?: break
            if (u == goalNodeId) break
            if (d > (dist[u] ?: Float.MAX_VALUE)) continue
            for (seg in network.segmentsFrom(u)) {
                val v = seg.otherEnd(u) ?: continue
                val pref = segmentPreferenceScore(seg, routeDifficulty).coerceIn(0.05f, 1f)
                val cost = 1.15f - pref
                val nd = d + cost
                if (nd < (dist[v] ?: Float.MAX_VALUE)) {
                    dist[v] = nd
                    prevEdge[v] = u to seg
                    pq.add(v to nd)
                }
            }
        }

        val path = mutableListOf<WaterwaySegment>()
        var cur = goalNodeId
        while (cur != startNodeId) {
            val step = prevEdge[cur] ?: return emptyList()
            path.add(step.second)
            cur = step.first
        }
        return path.reversed()
    }

    /**
     * Probes the waterway network at world coordinates (worldX, worldY).
     * Returns nearest waterway segment, shore/grounding status, approaching river/junction
     * with stereo pan, and any notable bank scenery trigger.
     */
    fun probeWorldPosition(
        network: WaterwayNetwork,
        worldX: Float,
        worldY: Float,
        approachRadius: Float = 260f,
        sceneryWindow: Float = 0.14f
    ): SpatialProbeResult {
        var bestSeg = network.segments.first()
        var bestDist = Float.MAX_VALUE
        var bestProgress = 0f

        for (seg in network.segments) {
            val (d, prog) = distanceToPolyline(worldX, worldY, seg.waypoints)
            if (d < bestDist) {
                bestDist = d
                bestSeg = seg
                bestProgress = prog
            }
        }

        val channelHalfWidth = when (bestSeg.waterType) {
            WaterType.CANAL -> 42f
            WaterType.RIVER -> 68f
            WaterType.ESTUARY -> 95f
            WaterType.INLAND_SEA -> 145f
            WaterType.OPEN_OCEAN -> 190f
        }
        val isNearShore = bestDist > channelHalfWidth * 0.72f && bestDist <= channelHalfWidth * 1.18f
        val isGrounded = bestDist > channelHalfWidth * 1.18f

        // Find nearest approaching junction / connected tributary or river mouth
        var bestApproach: ApproachingJunction? = null
        val endpointIds = listOf(bestSeg.fromNodeId, bestSeg.toNodeId)
        for (nodeId in endpointIds) {
            val node = network.nodeById(nodeId) ?: continue
            val branches = network.segmentsFrom(nodeId).filter { it.id != bestSeg.id }
            if (branches.isEmpty()) continue
            val distToNode = hypot((node.x - worldX).toDouble(), (node.y - worldY).toDouble()).toFloat()
            if (distToNode <= approachRadius) {
                val strength = (1f - (distToNode / approachRadius)).coerceIn(0f, 1f)
                val pan = ((node.x - worldX) / approachRadius).coerceIn(-1f, 1f)
                val incoming = branches.maxByOrNull { it.currentSpeedKnots } ?: branches.first()
                if (bestApproach == null || distToNode < bestApproach.distanceWorld) {
                    bestApproach = ApproachingJunction(
                        node = node,
                        incomingSegment = incoming,
                        branchCount = branches.size,
                        distanceWorld = distToNode,
                        approachStrength = strength,
                        stereoPan = pan
                    )
                }
            }
        }

        // Check notable bank scenery along current segment
        val activeScenery = if (!isGrounded) {
            bestSeg.bankScenery.firstOrNull { abs(it.progressAlongSegment - bestProgress) <= sceneryWindow }
        } else {
            null
        }

        return SpatialProbeResult(
            segment = bestSeg,
            worldX = worldX,
            worldY = worldY,
            distanceToChannel = bestDist,
            isNearShore = isNearShore,
            isGrounded = isGrounded,
            progressAlongSegment = bestProgress,
            approachingJunction = bestApproach,
            activeBankScenery = activeScenery
        )
    }

    fun pointAlongSegment(segment: WaterwaySegment, progress: Float): Pair<Float, Float> {
        val pts = segment.waypoints
        if (pts.size < 2) return pts.firstOrNull() ?: (0f to 0f)
        val p = progress.coerceIn(0f, 1f)
        val segLengths = FloatArray(pts.size - 1)
        var totalLen = 0f
        for (i in 0 until pts.size - 1) {
            val l = hypot((pts[i + 1].first - pts[i].first).toDouble(), (pts[i + 1].second - pts[i].second).toDouble()).toFloat()
            segLengths[i] = l
            totalLen += l
        }
        if (totalLen <= 0.001f) return pts.first()
        var target = p * totalLen
        for (i in segLengths.indices) {
            if (target <= segLengths[i] || i == segLengths.lastIndex) {
                val frac = if (segLengths[i] > 0.001f) (target / segLengths[i]).coerceIn(0f, 1f) else 0f
                val x = pts[i].first + (pts[i + 1].first - pts[i].first) * frac
                val y = pts[i].second + (pts[i + 1].second - pts[i].second) * frac
                return x to y
            }
            target -= segLengths[i]
        }
        return pts.last()
    }

    private fun distanceToPolyline(px: Float, py: Float, pts: List<Pair<Float, Float>>): Pair<Float, Float> {
        if (pts.size < 2) {
            val q = pts.firstOrNull() ?: (0f to 0f)
            return hypot((px - q.first).toDouble(), (py - q.second).toDouble()).toFloat() to 0f
        }
        var totalLen = 0f
        val lengths = FloatArray(pts.size - 1)
        for (i in 0 until pts.size - 1) {
            lengths[i] = hypot((pts[i + 1].first - pts[i].first).toDouble(), (pts[i + 1].second - pts[i].second).toDouble()).toFloat()
            totalLen += lengths[i]
        }
        var bestDist = Float.MAX_VALUE
        var bestProg = 0f
        var accum = 0f
        for (i in 0 until pts.size - 1) {
            val ax = pts[i].first
            val ay = pts[i].second
            val bx = pts[i + 1].first
            val by = pts[i + 1].second
            val dx = bx - ax
            val dy = by - ay
            val lenSq = dx * dx + dy * dy
            val t = if (lenSq > 0.0001f) (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0f, 1f) else 0f
            val cx = ax + t * dx
            val cy = ay + t * dy
            val dist = hypot((px - cx).toDouble(), (py - cy).toDouble()).toFloat()
            if (dist < bestDist) {
                bestDist = dist
                bestProg = if (totalLen > 0.001f) (accum + t * lengths[i]) / totalLen else 0f
            }
            accum += lengths[i]
        }
        return bestDist to bestProg.coerceIn(0f, 1f)
    }
}

/**
 * Edge-Clip Seamless Map Continuation viewport controller.
 * When the explorer's finger reaches any screen boundary, remembers the exact world position,
 * shifts the viewport by shiftRatio (~62%) keeping ~38% overlap context, and returns the
 * updated normalised finger coordinates so exploration never resets.
 */
class EdgeClipViewport(
    val worldWidth: Float,
    val worldHeight: Float,
    val viewportWidth: Float = 900f,
    val viewportHeight: Float = 720f,
    initialX: Float = 0f,
    initialY: Float = 0f
) {
    var viewportX: Float = initialX.coerceIn(0f, (worldWidth - viewportWidth).coerceAtLeast(0f))
        private set
    var viewportY: Float = initialY.coerceIn(0f, (worldHeight - viewportHeight).coerceAtLeast(0f))
        private set

    fun centreOn(worldX: Float, worldY: Float) {
        viewportX = (worldX - viewportWidth / 2f).coerceIn(0f, (worldWidth - viewportWidth).coerceAtLeast(0f))
        viewportY = (worldY - viewportHeight / 2f).coerceIn(0f, (worldHeight - viewportHeight).coerceAtLeast(0f))
    }

    fun toWorld(normX: Float, normY: Float): Pair<Float, Float> {
        val wx = (viewportX + normX.coerceIn(0f, 1f) * viewportWidth).coerceIn(0f, worldWidth)
        val wy = (viewportY + normY.coerceIn(0f, 1f) * viewportHeight).coerceIn(0f, worldHeight)
        return wx to wy
    }

    fun toNorm(worldX: Float, worldY: Float): Pair<Float, Float> {
        val nx = ((worldX - viewportX) / viewportWidth).coerceIn(0f, 1f)
        val ny = ((worldY - viewportY) / viewportHeight).coerceIn(0f, 1f)
        return nx to ny
    }

    fun checkAndApplyEdgeClip(
        fingerNormX: Float,
        fingerNormY: Float,
        edgeMargin: Float = 0.08f,
        shiftRatio: Float = 0.62f
    ): EdgeClipResult {
        val (worldX, worldY) = toWorld(fingerNormX, fingerNormY)
        val maxX = (worldWidth - viewportWidth).coerceAtLeast(0f)
        val maxY = (worldHeight - viewportHeight).coerceAtLeast(0f)

        var dx = 0f
        var dy = 0f
        if (fingerNormX <= edgeMargin && viewportX > 0f) {
            dx = -viewportWidth * shiftRatio
        } else if (fingerNormX >= 1f - edgeMargin && viewportX < maxX) {
            dx = viewportWidth * shiftRatio
        }
        if (fingerNormY <= edgeMargin && viewportY > 0f) {
            dy = -viewportHeight * shiftRatio
        } else if (fingerNormY >= 1f - edgeMargin && viewportY < maxY) {
            dy = viewportHeight * shiftRatio
        }

        val oldX = viewportX
        val oldY = viewportY
        viewportX = (viewportX + dx).coerceIn(0f, maxX)
        viewportY = (viewportY + dy).coerceIn(0f, maxY)

        val actualDx = viewportX - oldX
        val actualDy = viewportY - oldY
        val shifted = abs(actualDx) > 0.5f || abs(actualDy) > 0.5f

        val dir = when {
            !shifted -> EdgeShiftDirection.NONE
            actualDy < -0.5f && actualDx > 0.5f -> EdgeShiftDirection.NORTH_EAST
            actualDy < -0.5f && actualDx < -0.5f -> EdgeShiftDirection.NORTH_WEST
            actualDy > 0.5f && actualDx > 0.5f -> EdgeShiftDirection.SOUTH_EAST
            actualDy > 0.5f && actualDx < -0.5f -> EdgeShiftDirection.SOUTH_WEST
            actualDy < -0.5f -> EdgeShiftDirection.NORTH
            actualDy > 0.5f -> EdgeShiftDirection.SOUTH
            actualDx > 0.5f -> EdgeShiftDirection.EAST
            else -> EdgeShiftDirection.WEST
        }

        val (newNormX, newNormY) = toNorm(worldX, worldY)
        return EdgeClipResult(
            shifted = shifted,
            direction = dir,
            newFingerNormX = newNormX,
            newFingerNormY = newNormY,
            worldX = worldX,
            worldY = worldY
        )
    }
}
