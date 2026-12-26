package com.ahsan.waterways

import com.ahsan.waterways.data.WaterwayNetworks
import com.ahsan.waterways.engine.EdgeClipViewport
import com.ahsan.waterways.engine.NavigationEngine
import com.ahsan.waterways.model.*
import org.junit.Assert.*
import org.junit.Test

class WaterwaysEngineTest {

    @Test
    fun boatClassDowngradesForCanalsAndUpgradesOnOpenSeas() {
        val blackSea = WaterwayNetworks.blackSeaNetwork
        val oceanSeg = blackSea.segments.first { it.id == "seg_bs_bosphorus" }
        val riverSeg = blackSea.segments.first { it.id == "seg_lower_danube_iron_gates" }
        val canalSeg = blackSea.segments.first { it.id == "seg_rmd_canal" }

        val (b1, t1) = NavigationEngine.resolveBoatClass(riverSeg, BoatClass.OCEAN_GOING_SHIP)
        assertEquals(BoatClass.RIVER_CRUISER, b1)
        assertEquals(BoatTransition.DOWNGRADED, t1)

        val (b2, t2) = NavigationEngine.resolveBoatClass(canalSeg, b1)
        assertEquals(BoatClass.NARROW_CANAL_BOAT, b2)
        assertEquals(BoatTransition.DOWNGRADED, t2)

        val (b3, t3) = NavigationEngine.resolveBoatClass(oceanSeg, b2)
        assertEquals(BoatClass.OCEAN_GOING_SHIP, b3)
        assertEquals(BoatTransition.UPGRADED, t3)

        val (b4, t4) = NavigationEngine.resolveBoatClass(oceanSeg, b3)
        assertEquals(BoatClass.OCEAN_GOING_SHIP, b4)
        assertEquals(BoatTransition.UNCHANGED, t4)
    }

    @Test
    fun edgeClipShiftsMapAndPreservesWorldFingerContinuity() {
        val vp = EdgeClipViewport(
            worldWidth = 2400f,
            worldHeight = 1600f,
            viewportWidth = 900f,
            viewportHeight = 700f,
            initialX = 500f,
            initialY = 400f
        )

        // Finger inside safe middle does not shift
        val mid = vp.checkAndApplyEdgeClip(0.50f, 0.50f)
        assertFalse(mid.shifted)
        assertEquals(EdgeShiftDirection.NONE, mid.direction)

        // Finger hits right boundary -> shifts east while preserving exact world coordinate
        val beforeWorld = vp.toWorld(0.95f, 0.50f)
        val east = vp.checkAndApplyEdgeClip(0.95f, 0.50f)
        assertTrue(east.shifted)
        assertEquals(EdgeShiftDirection.EAST, east.direction)
        assertEquals(beforeWorld.first, east.worldX, 0.5f)
        assertEquals(beforeWorld.second, east.worldY, 0.5f)
        // New finger norm X should move comfortably back inside the viewport (~33% from left)
        assertTrue("Expected overlapped continuity, got " + east.newFingerNormX, east.newFingerNormX in 0.20f..0.45f)

        // Finger hits top boundary -> shifts north
        val north = vp.checkAndApplyEdgeClip(0.45f, 0.03f)
        assertTrue(north.shifted)
        assertEquals(EdgeShiftDirection.NORTH, north.direction)
    }

    @Test
    fun blackSeaAndGreatLakesNetworksAreConnectedAcrossAllMajorBasins() {
        val bs = WaterwayNetworks.blackSeaNetwork
        val pathToMed = NavigationEngine.findPath(bs, "bs_centre", "aegean_med", routeDifficulty = 0.0f)
        val pathToNorthSea = NavigationEngine.findPath(bs, "bs_centre", "rhine_north_sea", routeDifficulty = 1.0f)
        val pathToCaspian = NavigationEngine.findPath(bs, "bs_centre", "caspian_sea", routeDifficulty = 0.5f)
        assertTrue(pathToMed.isNotEmpty())
        assertTrue(pathToNorthSea.isNotEmpty())
        assertTrue(pathToCaspian.isNotEmpty())

        val gl = WaterwayNetworks.greatLakesNetwork
        val pathToAtlantic = NavigationEngine.findPath(gl, "lake_superior", "north_atlantic", routeDifficulty = 0.2f)
        val pathToGulf = NavigationEngine.findPath(gl, "lake_huron", "gulf_mexico", routeDifficulty = 0.8f)
        assertTrue(pathToAtlantic.isNotEmpty())
        assertTrue(pathToGulf.isNotEmpty())
    }

    @Test
    fun routeDifficultyAxisSeparatesFastOpenWaterFromScenicInland() {
        val bs = WaterwayNetworks.blackSeaNetwork
        val fastChoice = NavigationEngine.selectNextSegment(bs, "bs_centre", null, routeDifficulty = 0.0f)
        val scenicChoice = NavigationEngine.selectNextSegment(bs, "bs_centre", null, routeDifficulty = 1.0f)

        assertNotNull(fastChoice)
        assertNotNull(scenicChoice)
        assertEquals(WaterType.OPEN_OCEAN, fastChoice!!.waterType)
        assertTrue("Scenic choice should have higher scenic score than fast choice", scenicChoice!!.scenicScore > fastChoice.scenicScore)
    }

    @Test
    fun boatEffortIsHigherUpstreamThanDownstream() {
        val ironGates = WaterwayNetworks.blackSeaNetwork.segments.first { it.id == "seg_lower_danube_iron_gates" }
        val downstream = NavigationEngine.computeBoatEffort(
            ironGates.currentDirX,
            ironGates.currentDirY,
            ironGates,
            BoatClass.RIVER_CRUISER
        )
        val upstream = NavigationEngine.computeBoatEffort(
            -ironGates.currentDirX,
            -ironGates.currentDirY,
            ironGates,
            BoatClass.RIVER_CRUISER
        )

        assertFalse(downstream.isUpstream)
        assertTrue(upstream.isUpstream)
        assertTrue("Upstream effort must exceed downstream effort", upstream.effortLevel > downstream.effortLevel + 0.30f)
        assertTrue("Downstream speed must exceed upstream speed", downstream.effectiveSpeedKnots > upstream.effectiveSpeedKnots)
    }

    @Test
    fun spatialProbeDetectsApproachingJunctionBankSceneryAndGrounding() {
        val bs = WaterwayNetworks.blackSeaNetwork
        val bosphorus = bs.segments.first { it.id == "seg_bosphorus_strait" }
        val (midX, midY) = NavigationEngine.pointAlongSegment(bosphorus, 0.55f)

        val midProbe = NavigationEngine.probeWorldPosition(bs, midX, midY)
        assertEquals(bosphorus.id, midProbe.segment.id)
        assertFalse(midProbe.isGrounded)
        assertNotNull("Expected Istanbul Domes bank scenery trigger", midProbe.activeBankScenery)
        assertEquals(BankSide.BOTH, midProbe.activeBankScenery!!.side)
        assertNotNull("Expected approaching junction near Bosphorus mouth", midProbe.approachingJunction)
        assertTrue(midProbe.approachingJunction!!.approachStrength > 0.1f)
        assertTrue(midProbe.approachingJunction!!.stereoPan in -1f..1f)

        // Probe far from any channel -> grounded warning
        val landProbe = NavigationEngine.probeWorldPosition(bs, 20f, 1550f)
        assertTrue(landProbe.isGrounded)
    }

    @Test
    fun fishermansIllusionRiverbedTypesAreMappedOnFamousLongRivers() {
        val bs = WaterwayNetworks.blackSeaNetwork
        val gl = WaterwayNetworks.greatLakesNetwork

        val ironGates = bs.segments.first { it.id == "seg_lower_danube_iron_gates" }
        val vienna = bs.segments.first { it.id == "seg_middle_danube_vienna" }
        val volga = bs.segments.first { it.id == "seg_lower_volga" }
        val mississippi = gl.segments.first { it.id == "seg_mississippi_river" }
        val stLawrence = gl.segments.first { it.id == "seg_st_lawrence" }

        assertEquals(RiverbedType.ROCK_GORGE, ironGates.riverbedType)
        assertEquals(RiverbedType.ROLLING_STONES, vienna.riverbedType)
        assertEquals(RiverbedType.SHIFTING_SANDBAR, volga.riverbedType)
        assertEquals(RiverbedType.SHIFTING_SANDBAR, mississippi.riverbedType)
        assertEquals(RiverbedType.ROLLING_STONES, stLawrence.riverbedType)
    }
}
