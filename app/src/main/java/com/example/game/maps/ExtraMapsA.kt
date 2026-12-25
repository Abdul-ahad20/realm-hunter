package com.example.game.maps

import com.example.game.model.Aabb
import com.example.game.model.MapDefinition
import com.example.game.model.MapId
import com.example.game.model.MapTheme
import com.example.game.model.SurfaceType
import com.example.game.model.Vec3

object ExtraMapsA {
    /**
     * MAP 2 — ABANDONED HOTEL
     * Reception, corridors, 4 guest rooms, kitchen, laundry, storage, basement boiler, rooftop!
     */
    fun buildAbandonedHotel(): MapDefinition = MapBuilder(
        mapId = MapId.HOTEL,
        theme = MapTheme(
            skyTopRgb = 0x1A1E2E,
            skyBottomRgb = 0x3A3F54,
            fogColorRgb = 0x222638,
            fogDensity = 0.017f,
            sunDir = Vec3(-0.35f, 0.72f, 0.55f),
            sunColorRgb = 0xBFD0FF,
            ambientSkyRgb = 0x4E5B7D,
            ambientGroundRgb = 0x26201C,
        ),
        bounds = Aabb(-24f, -4.5f, -20f, 24f, 12f, 20f),
    ).apply {
        val plaster = 0xABA69B
        val carpet = 0x6E2E35
        val tile = 0x8F9499
        val steel = 0x565C66

        // Ground Lobby, Reception, Corridors, Kitchen, Laundry
        floor(-22f, -18f, 22f, 18f, 0f, tile, 0x7A7E85, SurfaceType.TILE, 0.3f)
        floor(-6f, -16f, 6f, 16f, 0.05f, carpet, 0x5E242B, SurfaceType.CARPET, 0.1f)
        wall(-22f, -18f, 22f, -17.4f, 0f, 7.8f, plaster, SurfaceType.STONE)
        wall(-22f, 17.4f, 22f, 18f, 0f, 7.8f, plaster, SurfaceType.STONE)
        wall(-22f, -18f, -21.4f, 18f, 0f, 7.8f, plaster, SurfaceType.STONE)
        wall(21.4f, -18f, 22f, 18f, 0f, 7.8f, plaster, SurfaceType.STONE)

        // Reception Desk & Seeker Waiting Room
        box(-4f, 0f, 8.5f, 4f, 1.15f, 9.8f, 0x523627, SurfaceType.WOOD)
        secretSpot("h_desk", "Behind Reception", "Reception", Vec3(0f, 0f, 7.6f), Vec3(0f, 0f, 10.6f))
        wall(12f, 12f, 21.4f, 12.4f, 0f, 3.6f, steel)
        wall(12f, 12f, 12.4f, 17.4f, 0f, 3.6f, steel)
        seekerBox(
            Vec3(16.5f, 0f, 15f), Vec3(10.5f, 0f, 14.5f),
            Aabb(12.0f, 0f, 13.5f, 12.4f, 3.2f, 16.5f), 0x8F2D3A
        )

        // Corridors & 4 Guest Rooms (ground + upper floor)
        for (i in 0..1) {
            val zOff = if (i == 0) -10f else 1f
            wall(-21.4f, zOff - 4.5f, -7.2f, zOff - 4.1f, 0f, 3.6f, plaster)
            wall(-7.2f, zOff - 4.5f, -6.8f, zOff - 1.2f, 0f, 3.6f, plaster)
            bed("h_gbed_w$i", "Room 10${i + 1}", -17.5f, 0f, zOff, 0x5B4A6E)
            wardrobe("h_gward_w$i", "Room 10${i + 1}", -11.0f, 0f, zOff - 2.6f, facingZ = 1f)
            curtain("h_gcurt_w$i", "Room 10${i + 1}", -19.8f, 0f, zOff + 2.5f, facingZ = -1f, color = 0x52313A)

            wall(7.2f, zOff - 4.5f, 21.4f, zOff - 4.1f, 0f, 3.6f, plaster)
            wall(6.8f, zOff - 4.5f, 7.2f, zOff - 1.2f, 0f, 3.6f, plaster)
            bed("h_gbed_e$i", "Room 10${i + 3}", 17.5f, 0f, zOff, 0x3D5A6E)
            wardrobe("h_gward_e$i", "Room 10${i + 3}", 11.0f, 0f, zOff - 2.6f, facingZ = 1f)
        }

        // Kitchen & Laundry
        cabinet("h_kit_cab", "Kitchen", -15f, 0f, 14f, "Freezer Door", 0xBCC5D1, 0x9CA7B5, facingZ = -1f)
        cabinet("h_laund_1", "Laundry", -9f, 0f, 14.5f, "Dryer Chute", 0xD0D4D9, 0xAEB3BA, facingZ = -1f)
        crates("h_stor", "Storage", 0f, 0f, -15f, 0x6F5C4A)

        // Basement Boiler Room (y = -3.4)
        floor(-12f, -14f, 12f, -4f, -3.4f, 0x45474D, 0x3A3C42, SurfaceType.STONE)
        rampX(-12f, -5.5f, -13f, -10.5f, -3.4f, 0f, ascending = true, color = steel, altColor = 0x434852)
        crates("h_boiler_c1", "Boiler Room", 6f, -3.4f, -11f, 0x6E4934)
        cabinet("h_boiler_cab", "Boiler Room", 0f, -3.4f, -12f, "Boiler Locker", steel, 0x414752, facingZ = 1f)

        // Rooftop Terrace (y = 4.0)
        floor(-22f, -18f, 22f, -2f, 4.0f, 0x5C606B, 0x4E525C, SurfaceType.STONE)
        floor(-22f, 3f, 22f, 18f, 4.0f, 0x5C606B, 0x4E525C, SurfaceType.STONE)
        rampZ(-2f, 2f, -2.5f, 3.5f, 0f, 4.0f, ascending = false, color = 0x705044, altColor = 0x543B32)
        box(-14f, 4f, -12f, -10f, 5.8f, -9f, steel, SurfaceType.STONE) // AC Unit
        secretSpot("h_ac_1", "Behind AC Unit", "Rooftop", Vec3(-12f, 4f, -13.1f), Vec3(-12f, 4f, -7.8f))
        secretBookcase("h_secret_wall", "Penthouse", 14f, 4f, -14f, facingZ = 1f)
        crates("h_roof_box", "Rooftop", 8f, 4f, 12f)
        wardrobe("h_roof_shed", "Service Shed", -15f, 4f, 12f, facingZ = -1f)

        // Hotel architectural storytelling & clever extra spots
        // Grand lobby velvet rug trim + brass stanchions
        box(-5.5f, 0.055f, 3.0f, 5.5f, 0.09f, 15.5f, 0x8F2B38, SurfaceType.CARPET, solid = false, blocksSight = false, gloss = 0.06f)
        box(-5.1f, 0.06f, 3.4f, 5.1f, 0.095f, 15.1f, 0xC69A4B, SurfaceType.CARPET, solid = false, blocksSight = false, gloss = 0.06f)
        box(-4.7f, 0.065f, 3.8f, 4.7f, 0.10f, 14.7f, 0x5E1F28, SurfaceType.CARPET, solid = false, blocksSight = false, gloss = 0.06f)
        // Brass luggage cart + lobby palms
        box(-5.4f, 0f, 11.4f, -4.4f, 0.95f, 12.6f, 0xC49C4C, SurfaceType.WOOD, gloss = 0.72f)
        box(-5.2f, 0.18f, 11.6f, -4.6f, 0.78f, 12.4f, 0x4A2E20, SurfaceType.WOOD, solid = false)
        bush("h_palm_1", "Lobby", -6.2f, 0f, 15.2f, 0x2B6B44)
        bush("h_palm_2", "Lobby", 6.2f, 0f, 15.2f, 0x2B6B44)
        // Hidden Elevator Shaft Alcove (North-West Corner)
        wall(-5.8f, -17.4f, -3.2f, -17.0f, 0f, 3.6f, steel)
        wardrobe("h_elev_shaft", "Old Elevator", -4.5f, 0f, -16.1f, facingZ = 1f, woodColor = 0x3D434D, doorColor = 0x626A78)
        // Rooftop guardrail trim
        wall(-22f, 17.6f, 22f, 18f, 4.0f, 4.95f, steel)
        wall(-22f, -18f, 22f, -17.6f, 4.0f, 4.95f, steel)

        light(0f, 5.0f, 4f, 0xFFD99E, 1.15f, 20f)
        light(-14f, 3.2f, -10f, 0xFFB778, 0.8f, 14f)
        light(0f, -1.0f, -9f, 0xFF824A, 1.0f, 13f)
        light(0f, 7.0f, 10f, 0x99C0FF, 0.85f, 18f)

        spawn(-3f, 0f, 13f); spawn(3f, 0f, 4f); spawn(-14f, 0f, -2f); spawn(14f, 0f, -2f)
        spawn(-12f, 4f, 8f); spawn(12f, 4f, 8f); spawn(0f, 4f, -10f); spawn(2f, -3.4f, -8f)
    }.build()

    /**
     * MAP 3 — HAUNTED SCHOOL
     * Classrooms, library, laboratory, cafeteria, gym, hallways, storage, courtyard!
     */
    fun buildHauntedSchool(): MapDefinition = MapBuilder(
        mapId = MapId.SCHOOL,
        theme = MapTheme(
            skyTopRgb = 0x151B2B,
            skyBottomRgb = 0x2B3854,
            fogColorRgb = 0x1B2438,
            fogDensity = 0.015f,
            sunDir = Vec3(0.4f, 0.75f, -0.45f),
            sunColorRgb = 0xCFE0FF,
            ambientSkyRgb = 0x52658C,
            ambientGroundRgb = 0x23242D,
        ),
        bounds = Aabb(-26f, -1f, -22f, 26f, 10f, 22f),
    ).apply {
        val brick = 0x8F6A5E
        val linoleum = 0xC8C4B4
        val locker = 0x3D5F8A
        val chalkGreen = 0x2B5240

        floor(-25f, -21f, 25f, 21f, 0f, linoleum, 0xB4B0A0, SurfaceType.TILE, 0.3f)
        // Courtyard grass core
        floor(-7f, -6f, 7f, 6f, 0.04f, 0x326940, 0x2B5C37, SurfaceType.GRASS, 0.1f)
        wall(-25f, -21f, 25f, -20.4f, 0f, 5.2f, brick, SurfaceType.STONE)
        wall(-25f, 20.4f, 25f, 21f, 0f, 5.2f, brick, SurfaceType.STONE)
        wall(-25f, -21f, -24.4f, 21f, 0f, 5.2f, brick, SurfaceType.STONE)
        wall(24.4f, -21f, 25f, 21f, 0f, 5.2f, brick, SurfaceType.STONE)

        // Courtyard trees & bushes
        tree("s_tree_1", "Courtyard", -3.5f, 0.04f, -3f)
        tree("s_tree_2", "Courtyard", 3.5f, 0.04f, 3f)
        bush("s_bush_1", "Courtyard", 3.5f, 0.04f, -3.5f)
        bush("s_bush_2", "Courtyard", -3.5f, 0.04f, 3.5f)

        // Seeker Principal's Office Gate (South-West corner)
        wall(-24.4f, 13f, -16f, 13.4f, 0f, 3.6f, brick)
        wall(-16f, 13f, -15.6f, 20.4f, 0f, 3.6f, brick)
        seekerBox(
            Vec3(-20f, 0f, 17f), Vec3(-13f, 0f, 17f),
            Aabb(-16f, 0f, 15f, -15.6f, 3.2f, 18.5f), 0x8C3B2B
        )

        // Classrooms (West Wing) with desks & tall lockers
        wall(-11.5f, -20.4f, -11.1f, -8f, 0f, 3.8f, brick)
        wall(-24.4f, -8f, -15f, -7.6f, 0f, 3.8f, brick)
        box(-24.2f, 0.8f, -19.8f, -15f, 2.8f, -19.5f, chalkGreen, SurfaceType.WOOD)
        table("s_desk_1", "Classroom A", -19f, 0f, -14f, 1.8f, 0.8f, 0x7A5434)
        table("s_desk_2", "Classroom A", -14f, 0f, -14f, 1.5f, 0.8f, 0x7A5434)
        cabinet("s_lock_1", "West Hallway", -12.5f, 0f, -2f, "Locker 12", locker, 0x2F4B6E, facingZ = 1f)
        cabinet("s_lock_2", "West Hallway", -12.5f, 0f, 4f, "Locker 19", locker, 0x2F4B6E, facingZ = 1f)

        // Grand Library (North Wing) with secret bookcase!
        secretBookcase("s_lib_sec1", "Library", -4f, 0f, -15f, facingZ = 1f)
        secretBookcase("s_lib_sec2", "Library", 4f, 0f, -15f, facingZ = 1f)
        wardrobe("s_lib_ward", "Library", 0f, 0f, -18.8f, facingZ = 1f)
        table("s_lib_tbl", "Library", 0f, 0f, -11.5f, 2.6f, 0.9f, 0x5E3A24)

        // Science Lab (North-East)
        wall(11.1f, -20.4f, 11.5f, -8f, 0f, 3.8f, brick)
        table("s_lab_1", "Science Lab", 16f, 0f, -15f, 2.2f, 0.8f, 0x3D414A)
        cabinet("s_lab_cab", "Science Lab", 22f, 0f, -18f, "Chem Cabinet", 0x9AA6B2, 0x7C8894, facingZ = 1f)
        curtain("s_lab_curt", "Science Lab", 19f, 0f, -11f, facingZ = 1f, color = 0x314D4A)

        // Gymnasium & Bleachers (East Wing)
        floor(11.5f, -7f, 24.4f, 19f, 0.08f, 0xB8824B, 0xA6723F, SurfaceType.WOOD, 0.14f)
        box(21.5f, 0.08f, -4f, 24.2f, 1.4f, 14f, 0x8F6239, SurfaceType.WOOD) // Bleachers
        secretSpot("s_bleach", "Under Bleachers", "Gymnasium", Vec3(20.6f, 0.08f, 5f), Vec3(19.5f, 0.08f, 5f))
        crates("s_gym_box", "Gym Storage", 15f, 0.08f, 15.5f)
        wardrobe("s_gym_lock", "Locker Room", 19f, 0.08f, 16.5f, facingZ = -1f)

        // Cafeteria (South Wing)
        table("s_caf_1", "Cafeteria", -4f, 0f, 14.5f, 2.5f, 0.9f, 0xD0C8B8)
        table("s_caf_2", "Cafeteria", 4f, 0f, 14.5f, 2.5f, 0.9f, 0xD0C8B8)
        cabinet("s_caf_pantry", "Cafeteria", 0f, 0f, 18.8f, "Cafeteria Pantry", 0x9CA4AF, 0x7C848F, facingZ = -1f)

        // School courtyard fountain, gym stage curtain, library shelves & trophy case
        floor(-2.2f, -2.2f, 2.2f, 2.2f, 0.42f, 0xCFCAC0, 0xB8B2A6, SurfaceType.STONE, 0.42f)
        water(-1.7f, -1.7f, 1.7f, 1.7f, 0.44f, 0x26C6DA)
        box(-0.4f, 0.42f, -0.4f, 0.4f, 1.45f, 0.4f, 0xDFDBD2, SurfaceType.STONE)
        // Gym center court stripe & stage curtain
        box(13.0f, 0.085f, -5.0f, 20.8f, 0.11f, 13.0f, 0x9E693A, SurfaceType.WOOD, solid = false, blocksSight = false, gloss = 0.25f)
        curtain("s_gym_curt", "Gym Stage", 17.5f, 0.08f, -5.8f, facingZ = 1f, color = 0x7A2432)
        // Trophy cabinet in South corridor
        cabinet("s_trophy", "Main Hall", -6f, 0f, 19.2f, "Trophy Case", 0x5C3D28, 0x8BA5B8, facingZ = -1f)
        // Behind scoreboard secret spot
        box(22.8f, 2.2f, 3.0f, 24.3f, 4.0f, 7.0f, 0x1E2633, SurfaceType.STONE, gloss = 0.4f)
        secretSpot("s_score", "Behind Scoreboard", "Gymnasium", Vec3(22.2f, 0.08f, 5.0f), Vec3(20.6f, 0.08f, 5.0f))

        light(0f, 5.5f, 0f, 0xBBD4FF, 1.05f, 24f)
        light(0f, 4.0f, -14f, 0xFFCA80, 1.0f, 18f)
        light(18f, 4.0f, 5f, 0xFFE5B4, 0.95f, 18f)
        light(-18f, 3.8f, -14f, 0xA8C8FF, 0.8f, 15f)

        spawn(-4f, 0f, 10f); spawn(4f, 0f, 10f); spawn(-18f, 0f, -2f); spawn(16f, 0f, 4f)
        spawn(-18f, 0f, -17f); spawn(0f, 0f, -13f); spawn(18f, 0f, -12f); spawn(0f, 0.04f, 0f)
    }.build()
}
