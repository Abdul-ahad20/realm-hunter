package com.example.game.maps

import com.example.game.model.Aabb
import com.example.game.model.MapDefinition
import com.example.game.model.MapId
import com.example.game.model.MapTheme
import com.example.game.model.SurfaceType
import com.example.game.model.Vec3

object ExtraMapsB {
    /**
     * MAP 4 — JAPANESE VILLAGE
     * Traditional houses, shoji screens, bamboo grove, arched bridge, koi pond, temple shrine!
     */
    fun buildJapaneseVillage(): MapDefinition = MapBuilder(
        mapId = MapId.VILLAGE,
        theme = MapTheme(
            skyTopRgb = 0x1E1F3F,
            skyBottomRgb = 0x5E3E69,
            fogColorRgb = 0x2F2B4D,
            fogDensity = 0.015f,
            sunDir = Vec3(0.55f, 0.65f, 0.45f),
            sunColorRgb = 0xFFC58A,
            ambientSkyRgb = 0x7A66A3,
            ambientGroundRgb = 0x2C2424,
            waterRgb = 0x25A6B8,
        ),
        bounds = Aabb(-28f, -1f, -24f, 28f, 10f, 24f),
    ).apply {
        val cedar = 0x6E4229
        val shoji = 0xF0DFC2
        val vermilion = 0xC83A32
        val bamboo = 0x4E8E4A

        floor(-28f, -24f, 28f, 24f, 0f, 0x4C7346, 0x43663D, SurfaceType.GRASS, 0.35f)
        // Winding Koi Stream + Arched Red Bridge
        water(-28f, -2.5f, 28f, 2.5f, 0.03f, 0x2AA8BC)
        floor(-3.2f, -3.4f, 3.2f, 3.4f, 0.65f, vermilion, 0xB02F28, SurfaceType.WOOD, 0.3f)
        rampZ(-3.2f, 3.2f, 3.4f, 5.2f, 0f, 0.65f, ascending = false, color = vermilion, altColor = cedar)
        rampZ(-3.2f, 3.2f, -5.2f, -3.4f, 0f, 0.65f, ascending = true, color = vermilion, altColor = cedar)
        secretSpot("v_bridge", "Under Bridge", "Koi Stream", Vec3(0f, 0.05f, 0f), Vec3(0f, 0.65f, 3.5f))

        // Traditional House 1 (SW)
        floor(-20f, 6f, -8f, 17f, 0.25f, 0xB89460, 0xA88450, SurfaceType.WOOD, 0.25f)
        wall(-20f, 16.6f, -8f, 17f, 0.25f, 3.8f, shoji)
        wall(-20f, 6f, -19.6f, 17f, 0.25f, 3.8f, cedar)
        box(-20.6f, 3.8f, 5.4f, -7.4f, 4.5f, 17.6f, 0x2C3140, SurfaceType.STONE)
        curtain("v_shoji_1", "Tea House", -13f, 0.25f, 7.2f, facingZ = 1f, color = shoji)
        wardrobe("v_tansu_1", "Tea House", -17.5f, 0.25f, 14.5f, facingZ = -1f)
        secretBookcase("v_sec_1", "Tea House", -10f, 0.25f, 15.2f, facingZ = -1f)

        // Traditional House 2 / Market Shop (SE)
        floor(8f, 6f, 20f, 17f, 0.25f, 0xB89460, 0xA88450, SurfaceType.WOOD, 0.25f)
        wall(8f, 16.6f, 20f, 17f, 0.25f, 3.8f, shoji)
        wall(19.6f, 6f, 20f, 17f, 0.25f, 3.8f, cedar)
        box(7.4f, 3.8f, 5.4f, 20.6f, 4.5f, 17.6f, 0x2C3140, SurfaceType.STONE)
        crates("v_shop_box", "Lantern Shop", 16.5f, 0.25f, 10f)
        cabinet("v_shop_cab", "Lantern Shop", 11.5f, 0.25f, 14.8f, "Sliding Cabinet", cedar, shoji, facingZ = -1f)

        // Temple Shrine Pavilion (North Center)
        floor(-10f, -20f, 10f, -9f, 0.55f, 0x8F8A82, 0x7D7972, SurfaceType.STONE, 0.55f)
        wall(-10f, -20f, 10f, -19.5f, 0.55f, 5.0f, vermilion)
        box(-11f, 5.0f, -21f, 11f, 5.9f, -8f, 0x2A2F3D, SurfaceType.STONE)
        // Torii Gate
        box(-3.6f, 0f, -7.2f, -3.0f, 4.2f, -6.6f, vermilion, SurfaceType.WOOD)
        box(3.0f, 0f, -7.2f, 3.6f, 4.2f, -6.6f, vermilion, SurfaceType.WOOD)
        box(-4.6f, 4.0f, -7.4f, 4.6f, 4.6f, -6.4f, vermilion, SurfaceType.WOOD)
        wardrobe("v_shrine_1", "Temple Shrine", -6.5f, 0.55f, -17.5f, facingZ = 1f, woodColor = vermilion, doorColor = cedar)
        wardrobe("v_shrine_2", "Temple Shrine", 6.5f, 0.55f, -17.5f, facingZ = 1f, woodColor = vermilion, doorColor = cedar)
        curtain("v_shrine_curt", "Temple Shrine", 0f, 0.55f, -18.2f, facingZ = 1f, color = vermilion)

        // Dense Bamboo Forest (NW & NE) — awesome natural camouflage!
        listOf(-22f to -10f, -18f to -15f, -14f to -11f, -21f to -19f, 14f to -10f, 19f to -13f, 22f to -18f, 16f to -19f).forEachIndexed { i, (bx, bz) ->
            bush("v_bamb_$i", "Bamboo Grove", bx, 0f, bz, bamboo)
            box(bx - 0.16f, 0f, bz - 0.16f, bx + 0.16f, 5.4f, bz + 0.16f, 0x5D9E52, SurfaceType.WOOD)
        }
        tree("v_sakura_1", "Zen Garden", -5f, 0f, 10f, 0x5C3A29, 0xE68FB8)
        tree("v_sakura_2", "Zen Garden", 5f, 0f, 11f, 0x5C3A29, 0xE68FB8)

        // Seeker Waiting Pagoda Corner
        wall(-24f, 18f, -18f, 18.4f, 0f, 3.6f, vermilion)
        wall(-18f, 18f, -17.6f, 23.5f, 0f, 3.6f, vermilion)
        seekerBox(Vec3(-21f, 0f, 21f), Vec3(-15f, 0f, 20f), Aabb(-18f, 0f, 19f, -17.6f, 3.2f, 22.5f), vermilion)

        // Red bridge railings & glowing stone toro lanterns along path
        box(-3.2f, 0.65f, -3.4f, -2.9f, 1.45f, 3.4f, vermilion, SurfaceType.WOOD)
        box(2.9f, 0.65f, -3.4f, 3.2f, 1.45f, 3.4f, vermilion, SurfaceType.WOOD)
        listOf(-4.2f to 6.5f, 4.2f to 6.5f, -4.2f to -6.5f, 4.2f to -6.5f).forEach { (lx, lz) ->
            box(lx - 0.35f, 0f, lz - 0.35f, lx + 0.35f, 1.45f, lz + 0.35f, 0x8F8A82, SurfaceType.STONE)
            box(lx - 0.28f, 1.45f, lz - 0.28f, lx + 0.28f, 1.85f, lz + 0.28f, 0xFFD082, SurfaceType.STONE, gloss = 0.85f)
            box(lx - 0.50f, 1.85f, lz - 0.50f, lx + 0.50f, 2.08f, lz + 0.50f, 0x5C5954, SurfaceType.STONE)
        }
        // Hidden Zen Garden Bell Pavilion alcove
        box(-9.8f, 0.55f, -13.2f, -7.8f, 2.15f, -11.2f, 0x3D352E, SurfaceType.STONE, gloss = 0.65f)
        secretSpot("v_bell", "Behind Temple Bell", "Temple Shrine", Vec3(-8.8f, 0.55f, -14.0f), Vec3(-8.8f, 0.55f, -10.5f))

        light(0f, 3.8f, 0f, 0xFFBC70, 1.15f, 20f)
        light(0f, 4.0f, -14f, 0xFF9E5A, 1.15f, 18f)
        light(-14f, 2.8f, 12f, 0xFFD089, 1.0f, 16f)
        light(14f, 2.8f, 12f, 0xFFD089, 1.0f, 16f)

        spawn(-4f, 0f, 7f); spawn(4f, 0f, 7f); spawn(-14f, 0.25f, 11f); spawn(14f, 0.25f, 11f)
        spawn(-18f, 0f, -12f); spawn(18f, 0f, -12f); spawn(-5f, 0.55f, -14f); spawn(5f, 0.55f, -14f)
    }.build()

    /**
     * MAP 5 — LUXURY RESORT
     * Hotel wing, turquoise pool, golden beach, colorful cabanas, gardens, restaurant!
     */
    fun buildLuxuryResort(): MapDefinition = MapBuilder(
        mapId = MapId.RESORT,
        theme = MapTheme(
            skyTopRgb = 0x1A6FA8,
            skyBottomRgb = 0x6EC6E8,
            fogColorRgb = 0x79C1DF,
            fogDensity = 0.011f,
            sunDir = Vec3(0.55f, 0.85f, 0.35f),
            sunColorRgb = 0xFFF3D1,
            ambientSkyRgb = 0x9BD4F0,
            ambientGroundRgb = 0x70604A,
            waterRgb = 0x17D2DE,
        ),
        bounds = Aabb(-28f, -1f, -24f, 28f, 10f, 24f),
    ).apply {
        val whiteWall = 0xF5F1E8
        val sand = 0xE6CF9C
        val woodDeck = 0xB88B5D

        // Resort Lawn & Golden Beach
        floor(-28f, -24f, 28f, 6f, 0f, 0x3D8A55, 0x367C4C, SurfaceType.GRASS, 0.3f)
        floor(-28f, 6f, 28f, 24f, 0f, sand, 0xDCC490, SurfaceType.GRASS, 0.3f)
        water(-28f, 19.5f, 28f, 24f, 0.05f, 0x14B8D4)

        // Pool Terrace
        floor(-12f, -4f, 12f, 5.5f, 0.1f, 0xEAE4DA, 0xD8D1C6, SurfaceType.TILE, 0.15f)
        water(-7f, -2f, 7f, 3.8f, 0.12f, 0x1CE3EE)

        // Beach Cabanas (with curtains!)
        listOf(-18f, -6f, 6f, 18f).forEachIndexed { idx, cx ->
            floor(cx - 2.4f, 9f, cx + 2.4f, 14f, 0.18f, woodDeck, 0xA67B50, SurfaceType.WOOD)
            box(cx - 2.6f, 2.8f, 8.8f, cx + 2.6f, 3.2f, 14.2f, if (idx % 2 == 0) 0xFF8C52 else 0x22B5B0, SurfaceType.WOOD)
            curtain("r_cab_c$idx", "Beach Cabana ${idx + 1}", cx, 0.18f, 10.2f, facingZ = 1f, color = 0xFFF2DC)
            bed("r_cab_b$idx", "Beach Cabana ${idx + 1}", cx, 0.18f, 12.6f, if (idx % 2 == 0) 0x2CE5D9 else 0xFFB84D)
        }

        // Resort Hotel Wing (North)
        floor(-22f, -22f, 22f, -10f, 0.2f, 0xEDE8DE, 0xDCD6C8, SurfaceType.TILE, 0.25f)
        wall(-22f, -22f, 22f, -21.4f, 0.2f, 4.4f, whiteWall)
        wall(-22f, -22f, -21.4f, -10f, 0.2f, 4.4f, whiteWall)
        wall(21.4f, -22f, 22f, -10f, 0.2f, 4.4f, whiteWall)
        wardrobe("r_hotel_w1", "Resort Suite", -16f, 0.2f, -19.5f, facingZ = 1f, woodColor = 0x9C724A, doorColor = 0xC4966A)
        wardrobe("r_hotel_w2", "Resort Suite", 16f, 0.2f, -19.5f, facingZ = 1f, woodColor = 0x9C724A, doorColor = 0xC4966A)
        table("r_rest_1", "Restaurant", -5f, 0.2f, -15.5f, 2.2f, 1.0f, whiteWall)
        table("r_rest_2", "Restaurant", 5f, 0.2f, -15.5f, 2.2f, 1.0f, whiteWall)
        cabinet("r_towel", "Towel Room", 0f, 0.2f, -20f, "Towel Closet", 0xD6ECEF, 0xB6DFE6, facingZ = 1f)

        // Tropical Palms & Bushes
        listOf(-18f to 0f, 18f to 0f, -24f to 10f, 24f to 10f, -15f to -6f, 15f to -6f).forEachIndexed { idx, (tx, tz) ->
            tree("r_palm_$idx", "Tropical Garden", tx, 0f, tz, 0x7D5B3B, 0x2F9950)
        }
        bush("r_bush_1", "Poolside", -13.5f, 0f, 2f, 0x2B8F4C)
        bush("r_bush_2", "Poolside", 13.5f, 0f, 2f, 0x2B8F4C)
        crates("r_stor", "Storage", -22f, 0f, -6f)

        // Seeker Waiting Box
        wall(16f, -16f, 21.4f, -15.6f, 0.2f, 3.6f, 0x22B5B0)
        seekerBox(Vec3(19f, 0.2f, -12.5f), Vec3(14f, 0.2f, -12.5f), Aabb(16f, 0.2f, -15.6f, 16.4f, 3.4f, -10f), 0xFF6B57)

        // Pool marble coping, beach umbrellas & Tiki Bar hiding nook!
        box(-7.5f, 0.10f, -2.4f, 7.5f, 0.20f, -2.0f, 0xF5F1E8, SurfaceType.TILE, solid = false, gloss = 0.4f)
        box(-7.5f, 0.10f, 3.8f, 7.5f, 0.20f, 4.2f, 0xF5F1E8, SurfaceType.TILE, solid = false, gloss = 0.4f)
        listOf(-12f, 0f, 12f).forEachIndexed { idx, ux ->
            box(ux - 0.1f, 0f, 16.5f - 0.1f, ux + 0.1f, 2.6f, 16.5f + 0.1f, woodDeck, SurfaceType.WOOD)
            box(ux - 1.6f, 2.5f, 15.0f, ux + 1.6f, 2.82f, 18.0f, if (idx == 1) 0xFFE066 else 0xFF6B6B, SurfaceType.CARPET)
        }
        // Tiki Bar + secret locker
        box(-14.5f, 0f, -7.8f, -10.0f, 1.15f, -6.2f, woodDeck, SurfaceType.WOOD)
        box(-14.8f, 2.8f, -8.2f, -9.7f, 3.25f, -5.8f, 0xD4A65A, SurfaceType.WOOD)
        secretSpot("r_tiki", "Behind Tiki Bar", "Tiki Bar", Vec3(-12.2f, 0f, -8.5f), Vec3(-12.2f, 0f, -5.4f))
        cabinet("r_surf", "Surf Shack", 12.2f, 0f, -7.5f, "Surfboard Locker", 0x22B5B0, 0xF2EFE9, facingZ = 1f)

        light(0f, 6f, 0f, 0xFFF2CC, 1.1f, 26f)
        light(0f, 3.8f, -16f, 0xFFE3A8, 1.0f, 20f)

        spawn(-10f, 0.1f, 0f); spawn(10f, 0.1f, 0f); spawn(-12f, 0.2f, -14f); spawn(12f, 0.2f, -14f)
        spawn(-18f, 0f, 16f); spawn(0f, 0f, 16f); spawn(18f, 0f, 16f); spawn(0f, 0.2f, -8f)
    }.build()

    /**
     * MAP 6 — OLD FORTRESS
     * Thick stone rooms, towers, courtyard, underground tunnels, secret chambers, armory!
     */
    fun buildOldFortress(): MapDefinition = MapBuilder(
        mapId = MapId.FORTRESS,
        theme = MapTheme(
            skyTopRgb = 0x1A1E29,
            skyBottomRgb = 0x424756,
            fogColorRgb = 0x262B38,
            fogDensity = 0.015f,
            sunDir = Vec3(-0.5f, 0.72f, 0.4f),
            sunColorRgb = 0xD8E0F0,
            ambientSkyRgb = 0x5C6782,
            ambientGroundRgb = 0x292522,
        ),
        bounds = Aabb(-26f, -4.5f, -24f, 26f, 12f, 24f),
    ).apply {
        val stone = 0x6D7078
        val darkStone = 0x4E5159
        val wood = 0x5C3F28

        floor(-25f, -23f, 25f, 23f, 0f, 0x5F636B, 0x52565E, SurfaceType.STONE, 0.35f)
        wall(-25f, -23f, 25f, -22f, 0f, 5.2f, stone)
        wall(-25f, 22f, 25f, 23f, 0f, 5.2f, stone)
        wall(-25f, -23f, -24f, 23f, 0f, 5.2f, stone)
        wall(24f, -23f, 25f, 23f, 0f, 5.2f, stone)

        // Central Stone Keep
        floor(-10f, -10f, 10f, 10f, 0.15f, 0x6E675C, 0x5E584F, SurfaceType.STONE, 0.2f)
        wall(-10f, -10f, 10f, -9.2f, 0.15f, 5.6f, darkStone)
        wall(-10f, 9.2f, -2.5f, 10f, 0.15f, 5.6f, darkStone)
        wall(2.5f, 9.2f, 10f, 10f, 0.15f, 5.6f, darkStone)
        wall(-10f, -10f, -9.2f, 10f, 0.15f, 5.6f, darkStone)
        wall(9.2f, -10f, 10f, 10f, 0.15f, 5.6f, darkStone)

        // Keep Furniture & Secret Chamber
        table("f_war_tbl", "War Room", 0f, 0.15f, 0f, 2.8f, 1.4f, wood)
        secretBookcase("f_sec_stone", "Secret Chamber", -6f, 0.15f, -7.8f, facingZ = 1f, frameColor = stone)
        wardrobe("f_arm_1", "Armory", 6.5f, 0.15f, -6.5f, facingZ = 1f, woodColor = darkStone, doorColor = wood)
        curtain("f_banner_1", "Great Hall", -6.5f, 0.15f, 7.2f, facingZ = -1f, color = 0x7A2424)
        curtain("f_banner_2", "Great Hall", 6.5f, 0.15f, 7.2f, facingZ = -1f, color = 0x243F7A)

        // Corner Watchtowers with climbable ramps!
        listOf(-20f to -18f, 20f to -18f, -20f to 18f, 20f to 18f).forEachIndexed { idx, (tx, tz) ->
            floor(tx - 3.6f, tz - 3.6f, tx + 3.6f, tz + 3.6f, 3.8f, stone, darkStone, SurfaceType.STONE)
            rampZ(tx - 1.2f, tx + 1.2f, if (tz < 0) tz + 3.6f else tz - 9.2f, if (tz < 0) tz + 9.2f else tz - 3.6f, 0f, 3.8f, ascending = (tz > 0), color = wood, altColor = darkStone)
            crates("f_tower_box$idx", "Tower ${idx + 1}", tx, 3.8f, tz, 0x6F5135)
        }

        // Courtyard Pillars, Crates & Underground Tunnel
        crates("f_court_1", "Courtyard", -14f, 0f, 0f)
        crates("f_court_2", "Courtyard", 14f, 0f, 0f)
        floor(-16f, -4f, 16f, 4f, -3.5f, darkStone, 0x3D4047, SurfaceType.STONE)
        rampX(-16f, -11f, -2f, 2f, -3.5f, 0f, ascending = true, color = darkStone, altColor = stone)
        secretSpot("f_tunnel_mid", "Tunnel Alcove", "Underground Tunnel", Vec3(0f, -3.5f, 0f), Vec3(0f, -3.5f, 1.5f))
        bush("f_ivy_1", "Courtyard", -14f, 0f, 12f, 0x2E5C3E)
        bush("f_ivy_2", "Courtyard", 14f, 0f, -12f, 0x2E5C3E)

        // Seeker Dungeon Gate
        wall(-4f, 16f, 4f, 16.5f, 0f, 3.4f, darkStone)
        seekerBox(Vec3(0f, 0f, 19.5f), Vec3(0f, 0f, 13.5f), Aabb(-1.8f, 0f, 16f, 1.8f, 3.2f, 16.5f), 0x3D3A36)

        // Fortress stone battlements, royal Great Hall carpet, throne & courtyard braziers!
        for (bx in -24..24 step 4) {
            box(bx - 0.9f, 5.2f, -23.0f, bx + 0.9f, 6.2f, -22.0f, stone, SurfaceType.STONE)
            box(bx - 0.9f, 5.2f, 22.0f, bx + 0.9f, 6.2f, 23.0f, stone, SurfaceType.STONE)
        }
        box(-2.1f, 0.155f, -7.8f, 2.1f, 0.19f, 9.0f, 0x7A2424, SurfaceType.CARPET, solid = false, blocksSight = false, gloss = 0.04f)
        box(-1.6f, 0.15f, -8.5f, 1.6f, 1.85f, -6.9f, 0x4A3A2C, SurfaceType.WOOD, gloss = 0.35f) // Royal Throne
        secretSpot("f_throne", "Behind Throne", "Great Hall", Vec3(0f, 0.15f, -9.0f), Vec3(0f, 0.15f, -6.0f))
        listOf(-7f to 13f, 7f to 13f, -7f to -13f, 7f to -13f).forEach { (tx, tz) ->
            box(tx - 0.45f, 0f, tz - 0.45f, tx + 0.45f, 1.15f, tz + 0.45f, 0x2F3138, SurfaceType.STONE, gloss = 0.5f)
            box(tx - 0.28f, 1.15f, tz - 0.28f, tx + 0.28f, 1.55f, tz + 0.28f, 0xFF8C2B, SurfaceType.STONE, solid = false, blocksSight = false, gloss = 0.9f)
        }

        light(0f, 4.5f, 0f, 0xFF9F4A, 1.2f, 20f)
        light(0f, -1.2f, 0f, 0xFF7B33, 1.0f, 16f)
        light(-20f, 5.5f, -18f, 0xFFC06E, 0.8f, 14f)
        light(20f, 5.5f, 18f, 0xFFC06E, 0.8f, 14f)

        spawn(-14f, 0f, 6f); spawn(14f, 0f, 6f); spawn(-14f, 0f, -6f); spawn(14f, 0f, -6f)
        spawn(-20f, 3.8f, -18f); spawn(20f, 3.8f, -18f); spawn(0f, 0.15f, -4f); spawn(0f, -3.5f, 0f)
    }.build()
}
