package com.ahsan.waterways.model

enum class BoatClass(
    val tier: Int,
    val displayName: String,
    val shortDescription: String,
    val maxCurrentResistanceKnots: Float,
    val hullMassFactor: Float
) {
    NARROW_CANAL_BOAT(
        tier = 1,
        displayName = "Narrow Canal Boat",
        shortDescription = "Nimble steel narrowboat built for tight canals and locks",
        maxCurrentResistanceKnots = 3.5f,
        hullMassFactor = 0.45f
    ),
    RIVER_CRUISER(
        tier = 2,
        displayName = "River Cruiser",
        shortDescription = "Sturdy inland cruiser built for broad rivers and tributaries",
        maxCurrentResistanceKnots = 6.0f,
        hullMassFactor = 0.70f
    ),
    COASTAL_ESTUARY_EXPLORER(
        tier = 3,
        displayName = "Coastal and Estuary Explorer",
        shortDescription = "Twin-screw vessel suited to wide estuaries, straits, and inland seas",
        maxCurrentResistanceKnots = 9.0f,
        hullMassFactor = 0.88f
    ),
    OCEAN_GOING_SHIP(
        tier = 4,
        displayName = "Ocean-Going Ship",
        shortDescription = "Deep-water explorer ship for open seas and ocean crossings",
        maxCurrentResistanceKnots = 13.0f,
        hullMassFactor = 1.0f
    );

    companion object {
        fun fromTier(tier: Int): BoatClass = values().firstOrNull { it.tier == tier } ?: RIVER_CRUISER
    }
}

enum class WaterType(val displayName: String) {
    CANAL("Canal"),
    RIVER("River"),
    ESTUARY("Estuary"),
    INLAND_SEA("Inland Sea"),
    OPEN_OCEAN("Open Ocean")
}

/**
 * The Fisherman's Illusion: subtle sub-surface riverbed texture layered beneath
 * current haptics on long river, strait, and lake cruises.
 */
enum class RiverbedType(val displayName: String, val description: String) {
    SMOOTH_SILT("Smooth Silt", "Soft, velvet silt bed with faint steady drag"),
    ROLLING_STONES("Rolling Stones", "Rounded river cobbles shifting beneath the flow"),
    ROCK_GORGE("Rock Gorge", "Hard limestone and granite canyon floor with crisp resonance"),
    SHIFTING_SANDBAR("Shifting Sandbar", "Fine drifting sandbars and braided shallows"),
    DEEP_CHANNEL("Deep Channel", "Abyssal open-water basin with distant low-frequency pulse")
}

enum class ExplorationMode(val displayName: String) {
    DAYTIME_EXPLORER("Daytime Explorer's Mode"),
    DRIFTER("Drifter's Mode")
}

enum class BankSide(val displayName: String) {
    NONE("None"),
    LEFT("Left bank"),
    RIGHT("Right bank"),
    BOTH("Both banks")
}

data class BankScenery(
    val side: BankSide,
    val title: String,
    val description: String,
    val progressAlongSegment: Float
)

data class WaterwayNode(
    val id: String,
    val name: String,
    val x: Float,
    val y: Float,
    val waterType: WaterType,
    val description: String,
    val isJunction: Boolean = false
)

data class WaterwaySegment(
    val id: String,
    val name: String,
    val fromNodeId: String,
    val toNodeId: String,
    val waterType: WaterType,
    val widthMetres: Int,
    val currentSpeedKnots: Float,
    val currentDirX: Float,
    val currentDirY: Float,
    val maxAllowedBoatClass: BoatClass,
    val riverbedType: RiverbedType,
    val scenicScore: Float,
    val openWaterEase: Float,
    val bankScenery: List<BankScenery>,
    val waypoints: List<Pair<Float, Float>>
) {
    fun connects(nodeId: String): Boolean = fromNodeId == nodeId || toNodeId == nodeId

    fun otherEnd(nodeId: String): String? = when (nodeId) {
        fromNodeId -> toNodeId
        toNodeId -> fromNodeId
        else -> null
    }
}

data class WaterwayNetwork(
    val id: String,
    val name: String,
    val subtitle: String,
    val startNodeId: String,
    val worldWidth: Float,
    val worldHeight: Float,
    val nodes: List<WaterwayNode>,
    val segments: List<WaterwaySegment>
) {
    fun nodeById(id: String): WaterwayNode? = nodes.firstOrNull { it.id == id }
    fun segmentsFrom(nodeId: String): List<WaterwaySegment> = segments.filter { it.connects(nodeId) }
}

data class ExplorerSettings(
    val hapticIntensity: Float = 0.80f,
    val waterFlowVolume: Float = 0.75f,
    val vesselSoundVolume: Float = 0.60f,
    val approachingRiverBlend: Float = 0.70f,
    val narrativeVolume: Float = 0.85f,
    val riverbedTextureIntensity: Float = 0.55f,
    val routeDifficulty: Float = 0.50f,
    val driftSpeed: Float = 1.00f
)

enum class BoatTransition {
    UNCHANGED,
    UPGRADED,
    DOWNGRADED
}

data class BoatEffortState(
    val isUpstream: Boolean,
    val alignmentWithCurrent: Float,
    val effortLevel: Float,
    val effectiveSpeedKnots: Float,
    val description: String
)

enum class EdgeShiftDirection(val spokenName: String) {
    NONE("none"),
    NORTH("north"),
    SOUTH("south"),
    EAST("east"),
    WEST("west"),
    NORTH_EAST("north-east"),
    NORTH_WEST("north-west"),
    SOUTH_EAST("south-east"),
    SOUTH_WEST("south-west")
}

data class EdgeClipResult(
    val shifted: Boolean,
    val direction: EdgeShiftDirection,
    val newFingerNormX: Float,
    val newFingerNormY: Float,
    val worldX: Float,
    val worldY: Float
)

data class ApproachingJunction(
    val node: WaterwayNode,
    val incomingSegment: WaterwaySegment,
    val branchCount: Int,
    val distanceWorld: Float,
    val approachStrength: Float,
    val stereoPan: Float
)

data class SpatialProbeResult(
    val segment: WaterwaySegment,
    val worldX: Float,
    val worldY: Float,
    val distanceToChannel: Float,
    val isNearShore: Boolean,
    val isGrounded: Boolean,
    val progressAlongSegment: Float,
    val approachingJunction: ApproachingJunction?,
    val activeBankScenery: BankScenery?
)
