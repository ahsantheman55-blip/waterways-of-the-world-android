package com.ahsan.waterways.data

import com.ahsan.waterways.model.*

object WaterwayNetworks {

    const val BLACK_SEA_ID = "black_sea"
    const val GREAT_LAKES_ID = "great_lakes"

    val blackSeaNetwork: WaterwayNetwork = WaterwayNetwork(
        id = BLACK_SEA_ID,
        name = "Black Sea Network",
        subtitle = "Black Sea to Mediterranean, Danube and Rhine, Azov and Caspian",
        startNodeId = "bs_centre",
        worldWidth = 2400f,
        worldHeight = 1600f,
        nodes = listOf(
            WaterwayNode("bs_centre", "Black Sea Central Basin", 1250f, 900f, WaterType.OPEN_OCEAN, "Wide deep-water basin with long steady swell.", isJunction = true),
            WaterwayNode("bosphorus_north", "Bosphorus North Mouth", 1040f, 1080f, WaterType.ESTUARY, "Narrow entrance to the Bosphorus Strait.", isJunction = true),
            WaterwayNode("marmara", "Sea of Marmara", 920f, 1210f, WaterType.INLAND_SEA, "Sheltered inland sea between Istanbul and the Dardanelles.", isJunction = true),
            WaterwayNode("aegean_med", "Aegean and Mediterranean Sea", 660f, 1420f, WaterType.OPEN_OCEAN, "Vast open Mediterranean waters with easy ocean cruising.", isJunction = false),

            WaterwayNode("danube_delta", "Danube Delta", 960f, 760f, WaterType.ESTUARY, "Broad braided reed delta where the Danube meets the Black Sea.", isJunction = true),
            WaterwayNode("iron_gates", "Iron Gates Gorge", 680f, 670f, WaterType.RIVER, "Dramatic limestone gorge on the Danube with brisk current.", isJunction = true),
            WaterwayNode("vienna_danube", "Middle Danube at Vienna", 460f, 520f, WaterType.RIVER, "Historic imperial river bend with rolling stone shoals.", isJunction = true),
            WaterwayNode("rmd_canal", "Rhine-Main-Danube Summit", 290f, 390f, WaterType.CANAL, "Narrow continental divide canal with quiet stone locks.", isJunction = true),
            WaterwayNode("rhine_north_sea", "Rhine Estuary and North Sea", 140f, 200f, WaterType.OPEN_OCEAN, "Wide tidal gateway opening into the North Sea.", isJunction = false),

            WaterwayNode("azov_sea", "Sea of Azov", 1560f, 680f, WaterType.INLAND_SEA, "Shallow sheltered sea reached through the Kerch Strait.", isJunction = true),
            WaterwayNode("don_bend", "Lower Don River", 1800f, 560f, WaterType.RIVER, "Wide steppe river winding east towards the Volga divide.", isJunction = true),
            WaterwayNode("volga_don_locks", "Volga-Don Canal Locks", 1980f, 540f, WaterType.CANAL, "Thirteen-lock canal linking the Don and Volga basins.", isJunction = true),
            WaterwayNode("volga_delta", "Lower Volga and Astrakhan", 2140f, 760f, WaterType.RIVER, "Immense slow-moving river fanning across steppe sandbars.", isJunction = true),
            WaterwayNode("caspian_sea", "Caspian Sea", 2260f, 1080f, WaterType.INLAND_SEA, "Earth's largest inland sea with long rolling waves.", isJunction = false)
        ),
        segments = listOf(
            WaterwaySegment(
                id = "seg_bs_bosphorus",
                name = "Black Sea Approach to Bosphorus",
                fromNodeId = "bs_centre",
                toNodeId = "bosphorus_north",
                waterType = WaterType.OPEN_OCEAN,
                widthMetres = 12000,
                currentSpeedKnots = 1.8f,
                currentDirX = -0.76f,
                currentDirY = 0.65f,
                maxAllowedBoatClass = BoatClass.OCEAN_GOING_SHIP,
                riverbedType = RiverbedType.DEEP_CHANNEL,
                scenicScore = 0.45f,
                openWaterEase = 0.95f,
                bankScenery = listOf(
                    BankScenery(BankSide.RIGHT, "Anatolian Lighthouse Headland", "White lighthouse cliff rising above dark sea swell on the right bank.", 0.78f)
                ),
                waypoints = listOf(1250f to 900f, 1150f to 990f, 1040f to 1080f)
            ),
            WaterwaySegment(
                id = "seg_bosphorus_strait",
                name = "Bosphorus Strait",
                fromNodeId = "bosphorus_north",
                toNodeId = "marmara",
                waterType = WaterType.ESTUARY,
                widthMetres = 950,
                currentSpeedKnots = 4.2f,
                currentDirX = -0.68f,
                currentDirY = 0.73f,
                maxAllowedBoatClass = BoatClass.COASTAL_ESTUARY_EXPLORER,
                riverbedType = RiverbedType.ROCK_GORGE,
                scenicScore = 0.92f,
                openWaterEase = 0.65f,
                bankScenery = listOf(
                    BankScenery(BankSide.BOTH, "Istanbul Domes and Rumeli Fortress", "Ottoman domes and cypress hills line both banks as ferries cross the narrow strait.", 0.55f)
                ),
                waypoints = listOf(1040f to 1080f, 985f to 1140f, 920f to 1210f)
            ),
            WaterwaySegment(
                id = "seg_dardanelles_med",
                name = "Dardanelles to Aegean and Mediterranean",
                fromNodeId = "marmara",
                toNodeId = "aegean_med",
                waterType = WaterType.OPEN_OCEAN,
                widthMetres = 4500,
                currentSpeedKnots = 2.4f,
                currentDirX = -0.78f,
                currentDirY = 0.62f,
                maxAllowedBoatClass = BoatClass.OCEAN_GOING_SHIP,
                riverbedType = RiverbedType.DEEP_CHANNEL,
                scenicScore = 0.62f,
                openWaterEase = 0.96f,
                bankScenery = listOf(
                    BankScenery(BankSide.LEFT, "Gallipoli Ridge", "Pine-covered cliffs of the Gallipoli peninsula stand quiet on the left bank.", 0.35f),
                    BankScenery(BankSide.RIGHT, "Plains of Troy", "Sun-washed hills of ancient Troy open on the right bank.", 0.58f)
                ),
                waypoints = listOf(920f to 1210f, 800f to 1315f, 660f to 1420f)
            ),
            WaterwaySegment(
                id = "seg_bs_danube_delta",
                name = "Western Black Sea to Danube Delta",
                fromNodeId = "bs_centre",
                toNodeId = "danube_delta",
                waterType = WaterType.ESTUARY,
                widthMetres = 3200,
                currentSpeedKnots = 2.1f,
                currentDirX = 0.89f,
                currentDirY = 0.45f,
                maxAllowedBoatClass = BoatClass.COASTAL_ESTUARY_EXPLORER,
                riverbedType = RiverbedType.SMOOTH_SILT,
                scenicScore = 0.78f,
                openWaterEase = 0.75f,
                bankScenery = listOf(
                    BankScenery(BankSide.BOTH, "Danube Reed Marshes", "Vast whispering reed beds and pelican lagoons stretch along both banks.", 0.72f)
                ),
                waypoints = listOf(1250f to 900f, 1105f to 830f, 960f to 760f)
            ),
            WaterwaySegment(
                id = "seg_lower_danube_iron_gates",
                name = "Lower Danube and Iron Gates Gorge",
                fromNodeId = "danube_delta",
                toNodeId = "iron_gates",
                waterType = WaterType.RIVER,
                widthMetres = 420,
                currentSpeedKnots = 4.6f,
                currentDirX = 0.95f,
                currentDirY = 0.31f,
                maxAllowedBoatClass = BoatClass.RIVER_CRUISER,
                riverbedType = RiverbedType.ROCK_GORGE,
                scenicScore = 0.96f,
                openWaterEase = 0.35f,
                bankScenery = listOf(
                    BankScenery(BankSide.BOTH, "Iron Gates Canyon Walls", "Towering Carpathian limestone cliffs close in on both banks above swirling water.", 0.65f)
                ),
                waypoints = listOf(960f to 760f, 820f to 725f, 680f to 670f)
            ),
            WaterwaySegment(
                id = "seg_middle_danube_vienna",
                name = "Middle Danube to Vienna",
                fromNodeId = "iron_gates",
                toNodeId = "vienna_danube",
                waterType = WaterType.RIVER,
                widthMetres = 340,
                currentSpeedKnots = 3.2f,
                currentDirX = 0.83f,
                currentDirY = 0.56f,
                maxAllowedBoatClass = BoatClass.RIVER_CRUISER,
                riverbedType = RiverbedType.ROLLING_STONES,
                scenicScore = 0.90f,
                openWaterEase = 0.42f,
                bankScenery = listOf(
                    BankScenery(BankSide.LEFT, "Wachau Terraced Vineyards", "Steep terraced vineyards and abbey spires look down from the left bank.", 0.60f)
                ),
                waypoints = listOf(680f to 670f, 570f to 600f, 460f to 520f)
            ),
            WaterwaySegment(
                id = "seg_rmd_canal",
                name = "Rhine-Main-Danube Canal",
                fromNodeId = "vienna_danube",
                toNodeId = "rmd_canal",
                waterType = WaterType.CANAL,
                widthMetres = 55,
                currentSpeedKnots = 0.9f,
                currentDirX = 0.80f,
                currentDirY = 0.60f,
                maxAllowedBoatClass = BoatClass.NARROW_CANAL_BOAT,
                riverbedType = RiverbedType.SMOOTH_SILT,
                scenicScore = 0.94f,
                openWaterEase = 0.18f,
                bankScenery = listOf(
                    BankScenery(BankSide.RIGHT, "Bavarian Timber Villages", "Quiet stone towpaths and timbered gables glide past on the right bank.", 0.50f)
                ),
                waypoints = listOf(460f to 520f, 375f to 455f, 290f to 390f)
            ),
            WaterwaySegment(
                id = "seg_rhine_north_sea",
                name = "Rhine River to North Sea",
                fromNodeId = "rmd_canal",
                toNodeId = "rhine_north_sea",
                waterType = WaterType.RIVER,
                widthMetres = 520,
                currentSpeedKnots = 3.5f,
                currentDirX = -0.62f,
                currentDirY = -0.78f,
                maxAllowedBoatClass = BoatClass.RIVER_CRUISER,
                riverbedType = RiverbedType.ROLLING_STONES,
                scenicScore = 0.88f,
                openWaterEase = 0.55f,
                bankScenery = listOf(
                    BankScenery(BankSide.BOTH, "Lorelei Slate Cliffs", "Castles and dark slate crags echo across both banks of the Rhine.", 0.45f)
                ),
                waypoints = listOf(290f to 390f, 215f to 295f, 140f to 200f)
            ),
            WaterwaySegment(
                id = "seg_kerch_azov",
                name = "Kerch Strait and Sea of Azov",
                fromNodeId = "bs_centre",
                toNodeId = "azov_sea",
                waterType = WaterType.INLAND_SEA,
                widthMetres = 4800,
                currentSpeedKnots = 1.6f,
                currentDirX = -0.81f,
                currentDirY = 0.58f,
                maxAllowedBoatClass = BoatClass.COASTAL_ESTUARY_EXPLORER,
                riverbedType = RiverbedType.SMOOTH_SILT,
                scenicScore = 0.58f,
                openWaterEase = 0.85f,
                bankScenery = listOf(
                    BankScenery(BankSide.LEFT, "Crimean Limestone Cliffs", "Pale golden cliffs border the Kerch channel on the left bank.", 0.48f)
                ),
                waypoints = listOf(1250f to 900f, 1410f to 785f, 1560f to 680f)
            ),
            WaterwaySegment(
                id = "seg_don_river",
                name = "Lower Don River",
                fromNodeId = "azov_sea",
                toNodeId = "don_bend",
                waterType = WaterType.RIVER,
                widthMetres = 310,
                currentSpeedKnots = 2.6f,
                currentDirX = -0.89f,
                currentDirY = 0.45f,
                maxAllowedBoatClass = BoatClass.RIVER_CRUISER,
                riverbedType = RiverbedType.SHIFTING_SANDBAR,
                scenicScore = 0.80f,
                openWaterEase = 0.45f,
                bankScenery = listOf(
                    BankScenery(BankSide.RIGHT, "Quiet Don Steppe Meadows", "Willow groves and wide golden grasslands sweep across the right bank.", 0.55f)
                ),
                waypoints = listOf(1560f to 680f, 1680f to 620f, 1800f to 560f)
            ),
            WaterwaySegment(
                id = "seg_volga_don_canal",
                name = "Volga-Don Canal",
                fromNodeId = "don_bend",
                toNodeId = "volga_don_locks",
                waterType = WaterType.CANAL,
                widthMetres = 48,
                currentSpeedKnots = 0.7f,
                currentDirX = 0.99f,
                currentDirY = -0.11f,
                maxAllowedBoatClass = BoatClass.NARROW_CANAL_BOAT,
                riverbedType = RiverbedType.SMOOTH_SILT,
                scenicScore = 0.86f,
                openWaterEase = 0.20f,
                bankScenery = listOf(
                    BankScenery(BankSide.BOTH, "Grand Archway Locks", "Classical stone lock arches rise neatly along both canal walls.", 0.50f)
                ),
                waypoints = listOf(1800f to 560f, 1890f to 550f, 1980f to 540f)
            ),
            WaterwaySegment(
                id = "seg_lower_volga",
                name = "Lower Volga River",
                fromNodeId = "volga_don_locks",
                toNodeId = "volga_delta",
                waterType = WaterType.RIVER,
                widthMetres = 1400,
                currentSpeedKnots = 2.9f,
                currentDirX = 0.59f,
                currentDirY = 0.81f,
                maxAllowedBoatClass = BoatClass.RIVER_CRUISER,
                riverbedType = RiverbedType.SHIFTING_SANDBAR,
                scenicScore = 0.89f,
                openWaterEase = 0.55f,
                bankScenery = listOf(
                    BankScenery(BankSide.LEFT, "Volga Sandbars and Birch Groves", "Broad ochre sandbars and silver birches drift past on the left bank.", 0.52f)
                ),
                waypoints = listOf(1980f to 540f, 2065f to 650f, 2140f to 760f)
            ),
            WaterwaySegment(
                id = "seg_volga_caspian",
                name = "Volga Delta to Caspian Sea",
                fromNodeId = "volga_delta",
                toNodeId = "caspian_sea",
                waterType = WaterType.INLAND_SEA,
                widthMetres = 9000,
                currentSpeedKnots = 1.5f,
                currentDirX = 0.35f,
                currentDirY = 0.94f,
                maxAllowedBoatClass = BoatClass.OCEAN_GOING_SHIP,
                riverbedType = RiverbedType.DEEP_CHANNEL,
                scenicScore = 0.66f,
                openWaterEase = 0.92f,
                bankScenery = listOf(
                    BankScenery(BankSide.BOTH, "Astrakhan Lotus Channels", "Warm lotus marshes open gradually into the wide Caspian horizon.", 0.32f)
                ),
                waypoints = listOf(2140f to 760f, 2205f to 920f, 2260f to 1080f)
            )
        )
    )

    val greatLakesNetwork: WaterwayNetwork = WaterwayNetwork(
        id = GREAT_LAKES_ID,
        name = "American Great Lakes Network",
        subtitle = "Five Great Lakes to St Lawrence and Atlantic, plus Illinois and Mississippi to Gulf",
        startNodeId = "lake_huron",
        worldWidth = 2400f,
        worldHeight = 1600f,
        nodes = listOf(
            WaterwayNode("lake_superior", "Lake Superior", 560f, 340f, WaterType.INLAND_SEA, "Cold inland ocean with deep resonant swell.", isJunction = true),
            WaterwayNode("soo_locks", "Soo Locks and St Marys River", 920f, 430f, WaterType.CANAL, "Busy shipping locks dropping from Lake Superior into Lake Huron.", isJunction = true),
            WaterwayNode("lake_huron", "Lake Huron", 1180f, 560f, WaterType.INLAND_SEA, "Broad central crossroads of the Great Lakes.", isJunction = true),
            WaterwayNode("lake_michigan", "Lake Michigan", 860f, 700f, WaterType.INLAND_SEA, "Long north-south freshwater sea with steady winds.", isJunction = true),
            WaterwayNode("chicago_canal", "Chicago Sanitary and Ship Canal", 760f, 940f, WaterType.CANAL, "Engineered canal cutting through the continental divide.", isJunction = true),
            WaterwayNode("illinois_river", "Illinois Waterway", 660f, 1140f, WaterType.RIVER, "Gentle lock-controlled river descending towards the Mississippi.", isJunction = true),
            WaterwayNode("mississippi_mid", "Mississippi River", 580f, 1340f, WaterType.RIVER, "Mighty brown river rolling south over shifting sandbars.", isJunction = true),
            WaterwayNode("gulf_mexico", "Mississippi Delta and Gulf of Mexico", 520f, 1540f, WaterType.OPEN_OCEAN, "Warm open ocean beyond the bird-foot delta.", isJunction = false),

            WaterwayNode("lake_erie", "Lake Erie", 1360f, 820f, WaterType.INLAND_SEA, "Shallow lively lake with quick chop and sandy shoals.", isJunction = true),
            WaterwayNode("welland_canal", "Welland Canal", 1560f, 760f, WaterType.CANAL, "Eight towering locks climbing around Niagara Falls.", isJunction = true),
            WaterwayNode("lake_ontario", "Lake Ontario", 1740f, 640f, WaterType.INLAND_SEA, "Deep easternmost Great Lake feeding the St Lawrence.", isJunction = true),
            WaterwayNode("st_lawrence", "Thousand Islands and St Lawrence Seaway", 2000f, 470f, WaterType.RIVER, "Granite-island river widening into a grand tidal estuary.", isJunction = true),
            WaterwayNode("north_atlantic", "Gulf of St Lawrence and North Atlantic", 2280f, 280f, WaterType.OPEN_OCEAN, "Vast North Atlantic swell for ocean-going ships.", isJunction = false)
        ),
        segments = listOf(
            WaterwaySegment(
                id = "seg_superior_soo",
                name = "Lake Superior to Soo Locks",
                fromNodeId = "lake_superior",
                toNodeId = "soo_locks",
                waterType = WaterType.INLAND_SEA,
                widthMetres = 14000,
                currentSpeedKnots = 1.4f,
                currentDirX = 0.97f,
                currentDirY = 0.24f,
                maxAllowedBoatClass = BoatClass.OCEAN_GOING_SHIP,
                riverbedType = RiverbedType.DEEP_CHANNEL,
                scenicScore = 0.72f,
                openWaterEase = 0.94f,
                bankScenery = listOf(
                    BankScenery(BankSide.RIGHT, "Pictured Rocks Sandstone Cliffs", "Coloured sandstone arches and pine forests rise along the right bank.", 0.52f)
                ),
                waypoints = listOf(560f to 340f, 740f to 385f, 920f to 430f)
            ),
            WaterwaySegment(
                id = "seg_soo_huron",
                name = "Soo Locks and St Marys Channel",
                fromNodeId = "soo_locks",
                toNodeId = "lake_huron",
                waterType = WaterType.CANAL,
                widthMetres = 90,
                currentSpeedKnots = 2.8f,
                currentDirX = 0.89f,
                currentDirY = 0.45f,
                maxAllowedBoatClass = BoatClass.NARROW_CANAL_BOAT,
                riverbedType = RiverbedType.ROCK_GORGE,
                scenicScore = 0.85f,
                openWaterEase = 0.30f,
                bankScenery = listOf(
                    BankScenery(BankSide.BOTH, "Soo Lock Gates and Rapids", "Foaming rapids and steel lock gates hum on both banks.", 0.45f)
                ),
                waypoints = listOf(920f to 430f, 1050f to 495f, 1180f to 560f)
            ),
            WaterwaySegment(
                id = "seg_huron_michigan",
                name = "Straits of Mackinac and Lake Michigan",
                fromNodeId = "lake_huron",
                toNodeId = "lake_michigan",
                waterType = WaterType.INLAND_SEA,
                widthMetres = 7000,
                currentSpeedKnots = 1.7f,
                currentDirX = -0.91f,
                currentDirY = 0.40f,
                maxAllowedBoatClass = BoatClass.OCEAN_GOING_SHIP,
                riverbedType = RiverbedType.DEEP_CHANNEL,
                scenicScore = 0.68f,
                openWaterEase = 0.93f,
                bankScenery = listOf(
                    BankScenery(BankSide.BOTH, "Mackinac Suspension Bridge", "Tall twin bridge towers arch high above the strait.", 0.42f)
                ),
                waypoints = listOf(1180f to 560f, 1020f to 620f, 860f to 700f)
            ),
            WaterwaySegment(
                id = "seg_michigan_chicago",
                name = "Southern Lake Michigan to Chicago Canal",
                fromNodeId = "lake_michigan",
                toNodeId = "chicago_canal",
                waterType = WaterType.CANAL,
                widthMetres = 62,
                currentSpeedKnots = 1.2f,
                currentDirX = -0.38f,
                currentDirY = 0.92f,
                maxAllowedBoatClass = BoatClass.NARROW_CANAL_BOAT,
                riverbedType = RiverbedType.SMOOTH_SILT,
                scenicScore = 0.82f,
                openWaterEase = 0.25f,
                bankScenery = listOf(
                    BankScenery(BankSide.LEFT, "Chicago Lakefront Skyline", "Limestone piers and tall steel towers rise along the left bank.", 0.40f)
                ),
                waypoints = listOf(860f to 700f, 810f to 820f, 760f to 940f)
            ),
            WaterwaySegment(
                id = "seg_illinois_waterway",
                name = "Illinois Waterway",
                fromNodeId = "chicago_canal",
                toNodeId = "illinois_river",
                waterType = WaterType.RIVER,
                widthMetres = 220,
                currentSpeedKnots = 2.1f,
                currentDirX = -0.45f,
                currentDirY = 0.89f,
                maxAllowedBoatClass = BoatClass.RIVER_CRUISER,
                riverbedType = RiverbedType.SMOOTH_SILT,
                scenicScore = 0.84f,
                openWaterEase = 0.45f,
                bankScenery = listOf(
                    BankScenery(BankSide.RIGHT, "Starved Rock Sandstone Bluffs", "Mossy sandstone canyons overlook the quiet river on the right bank.", 0.55f)
                ),
                waypoints = listOf(760f to 940f, 710f to 1040f, 660f to 1140f)
            ),
            WaterwaySegment(
                id = "seg_mississippi_river",
                name = "Mississippi River Main Channel",
                fromNodeId = "illinois_river",
                toNodeId = "mississippi_mid",
                waterType = WaterType.RIVER,
                widthMetres = 1200,
                currentSpeedKnots = 3.8f,
                currentDirX = -0.37f,
                currentDirY = 0.93f,
                maxAllowedBoatClass = BoatClass.RIVER_CRUISER,
                riverbedType = RiverbedType.SHIFTING_SANDBAR,
                scenicScore = 0.93f,
                openWaterEase = 0.52f,
                bankScenery = listOf(
                    BankScenery(BankSide.BOTH, "Mississippi Limestone Bluffs and Cypress Bend", "High river bluffs and hanging cypress trees frame the wide brown current.", 0.58f)
                ),
                waypoints = listOf(660f to 1140f, 620f to 1240f, 580f to 1340f)
            ),
            WaterwaySegment(
                id = "seg_mississippi_gulf",
                name = "Mississippi Delta to Gulf of Mexico",
                fromNodeId = "mississippi_mid",
                toNodeId = "gulf_mexico",
                waterType = WaterType.OPEN_OCEAN,
                widthMetres = 8500,
                currentSpeedKnots = 2.2f,
                currentDirX = -0.29f,
                currentDirY = 0.96f,
                maxAllowedBoatClass = BoatClass.OCEAN_GOING_SHIP,
                riverbedType = RiverbedType.DEEP_CHANNEL,
                scenicScore = 0.64f,
                openWaterEase = 0.95f,
                bankScenery = listOf(
                    BankScenery(BankSide.BOTH, "Bayou Delta Passes", "Low salt marshes dissolve into warm open Gulf waters.", 0.35f)
                ),
                waypoints = listOf(580f to 1340f, 550f to 1440f, 520f to 1540f)
            ),
            WaterwaySegment(
                id = "seg_huron_erie",
                name = "Detroit River to Lake Erie",
                fromNodeId = "lake_huron",
                toNodeId = "lake_erie",
                waterType = WaterType.RIVER,
                widthMetres = 850,
                currentSpeedKnots = 2.7f,
                currentDirX = 0.57f,
                currentDirY = 0.82f,
                maxAllowedBoatClass = BoatClass.COASTAL_ESTUARY_EXPLORER,
                riverbedType = RiverbedType.ROLLING_STONES,
                scenicScore = 0.76f,
                openWaterEase = 0.72f,
                bankScenery = listOf(
                    BankScenery(BankSide.LEFT, "Pelee Island Shoals", "Cedar-fringed islands and sandy spits lie off the left bank.", 0.70f)
                ),
                waypoints = listOf(1180f to 560f, 1270f to 690f, 1360f to 820f)
            ),
            WaterwaySegment(
                id = "seg_erie_welland",
                name = "Lake Erie to Welland Canal",
                fromNodeId = "lake_erie",
                toNodeId = "welland_canal",
                waterType = WaterType.CANAL,
                widthMetres = 68,
                currentSpeedKnots = 1.1f,
                currentDirX = 0.96f,
                currentDirY = -0.29f,
                maxAllowedBoatClass = BoatClass.NARROW_CANAL_BOAT,
                riverbedType = RiverbedType.ROCK_GORGE,
                scenicScore = 0.91f,
                openWaterEase = 0.22f,
                bankScenery = listOf(
                    BankScenery(BankSide.RIGHT, "Niagara Escarpment Flight Locks", "Steep stone escarpment orchards overlook the staircase locks on the right bank.", 0.55f)
                ),
                waypoints = listOf(1360f to 820f, 1465f to 790f, 1560f to 760f)
            ),
            WaterwaySegment(
                id = "seg_welland_ontario",
                name = "Lake Ontario Basin",
                fromNodeId = "welland_canal",
                toNodeId = "lake_ontario",
                waterType = WaterType.INLAND_SEA,
                widthMetres = 11000,
                currentSpeedKnots = 1.3f,
                currentDirX = 0.83f,
                currentDirY = -0.55f,
                maxAllowedBoatClass = BoatClass.OCEAN_GOING_SHIP,
                riverbedType = RiverbedType.DEEP_CHANNEL,
                scenicScore = 0.60f,
                openWaterEase = 0.94f,
                bankScenery = listOf(
                    BankScenery(BankSide.LEFT, "Scarborough Bluffs", "High chalky bluffs gleam along the northern shore on the left bank.", 0.45f)
                ),
                waypoints = listOf(1560f to 760f, 1650f to 700f, 1740f to 640f)
            ),
            WaterwaySegment(
                id = "seg_st_lawrence",
                name = "Thousand Islands and St Lawrence Seaway",
                fromNodeId = "lake_ontario",
                toNodeId = "st_lawrence",
                waterType = WaterType.ESTUARY,
                widthMetres = 1800,
                currentSpeedKnots = 3.9f,
                currentDirX = 0.84f,
                currentDirY = -0.55f,
                maxAllowedBoatClass = BoatClass.COASTAL_ESTUARY_EXPLORER,
                riverbedType = RiverbedType.ROLLING_STONES,
                scenicScore = 0.95f,
                openWaterEase = 0.62f,
                bankScenery = listOf(
                    BankScenery(BankSide.BOTH, "Thousand Islands Granite Archipelagos", "Pine-crowned granite islets and stone lighthouses weave past both banks.", 0.50f)
                ),
                waypoints = listOf(1740f to 640f, 1870f to 555f, 2000f to 470f)
            ),
            WaterwaySegment(
                id = "seg_st_lawrence_atlantic",
                name = "Gulf of St Lawrence to North Atlantic",
                fromNodeId = "st_lawrence",
                toNodeId = "north_atlantic",
                waterType = WaterType.OPEN_OCEAN,
                widthMetres = 22000,
                currentSpeedKnots = 2.6f,
                currentDirX = 0.83f,
                currentDirY = -0.56f,
                maxAllowedBoatClass = BoatClass.OCEAN_GOING_SHIP,
                riverbedType = RiverbedType.DEEP_CHANNEL,
                scenicScore = 0.70f,
                openWaterEase = 0.97f,
                bankScenery = listOf(
                    BankScenery(BankSide.LEFT, "Saguenay Fjord Headlands", "Dark fjord cliffs open to the salt wind on the left bank.", 0.35f)
                ),
                waypoints = listOf(2000f to 470f, 2140f to 375f, 2280f to 280f)
            )
        )
    )

    val allNetworks: List<WaterwayNetwork> = listOf(blackSeaNetwork, greatLakesNetwork)

    fun byId(id: String): WaterwayNetwork = allNetworks.firstOrNull { it.id == id } ?: blackSeaNetwork
}
