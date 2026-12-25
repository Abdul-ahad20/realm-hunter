package com.example.game.maps

import com.example.game.model.Aabb
import com.example.game.model.MapDefinition
import com.example.game.model.MapId
import com.example.game.model.MapTheme
import com.example.game.model.SurfaceType
import com.example.game.model.Vec3

/**
 * MAP 1 — LUXURY MANSION (Showcase Map)
 * Includes:
 * - Ground Floor: Grand entrance, living room, dining room, kitchen, guest bedroom,
 *   bathroom, storage room, hallway, grand staircase, garden entrance.
 * - First Floor (y = 3.8): Master bedroom, 2 additional bedrooms, bathroom, balcony,
 *   walk-in closet, upper hallway.
 * - Outdoor: Swimming pool, manicured garden, trees, bushes, outdoor furniture, garage.
 * - Secret Areas: Basement, secret passage behind fake bookcase, concealed vault room,
 *   hidden attic alcove, hidden storage.
 * - 42+ clever, interactive hiding locations!
 */
object LuxuryMansionMap {
    fun build(): MapDefinition = MapBuilder(
        mapId = MapId.MANSION,
        theme = MapTheme(
            skyTopRgb = 0x162140,
            skyBottomRgb = 0x2F3F6B,
            fogColorRgb = 0x1C2847,
            fogDensity = 0.014f,
            sunDir = Vec3(0.45f, 0.80f, 0.50f),
            sunColorRgb = 0xFFE2B0,
            ambientSkyRgb = 0x6277AD,
            ambientGroundRgb = 0x2E2620,
            waterRgb = 0x22D6E6,
        ),
        bounds = Aabb(-30f, -4.5f, -26f, 30f, 12f, 28f),
    ).apply {
        val cream = 0xEAE0CE
        val warmPlaster = 0xDFD2BC
        val oak = 0x7E5233
        val darkOak = 0x4D301E
        val marbleA = 0xEAE6DE
        val marbleB = 0xC9C2B6
        val lawn = 0x2F6E42
        val lawnAlt = 0x2A633B
        val stone = 0x9C988F
        val roofSlate = 0x353E54

        // ===== OUTDOOR GROUNDS =====
        floor(-30f, -26f, 30f, 28f, 0f, lawn, lawnAlt, SurfaceType.GRASS, 0.4f)
        // Outer estate perimeter stone walls
        wall(-30f, -26f, 30f, -25.2f, 0f, 3.2f, stone, SurfaceType.STONE)
        wall(-30f, 27.2f, 30f, 28f, 0f, 3.2f, stone, SurfaceType.STONE)
        wall(-30f, -26f, -29.2f, 28f, 0f, 3.2f, stone, SurfaceType.STONE)
        wall(29.2f, -26f, 30f, 28f, 0f, 3.2f, stone, SurfaceType.STONE)

        // Swimming Pool Deck (South Garden: z = 14..24)
        floor(-12f, 13.5f, 12f, 25f, 0.08f, marbleA, marbleB, SurfaceType.TILE, 0.14f)
        water(-7.5f, 16f, 7.5f, 22.5f, 0.09f, 0x22D4E8)
        // Poolside loungers
        box(-10.6f, 0.08f, 16.5f, -9.2f, 0.58f, 18.8f, 0xF0E6D6, SurfaceType.CARPET)
        box(-10.6f, 0.08f, 20.0f, -9.2f, 0.58f, 22.3f, 0xF0E6D6, SurfaceType.CARPET)
        secretSpot("m_lounger", "Behind Lounger", "Pool Deck", Vec3(-11.2f, 0.08f, 19.2f), Vec3(-10.8f, 0.08f, 18.2f))

        // Garden Gazebo (West Lawn)
        floor(-26f, 14f, -18f, 22f, 0.12f, 0xB89364, 0xA47F52, SurfaceType.WOOD, 0.15f)
        box(-26f, 0.12f, 14f, -25.4f, 3.4f, 14.6f, cream, SurfaceType.STONE)
        box(-18.6f, 0.12f, 14f, -18f, 3.4f, 14.6f, cream, SurfaceType.STONE)
        box(-26f, 0.12f, 21.4f, -25.4f, 3.4f, 22f, cream, SurfaceType.STONE)
        box(-18.6f, 0.12f, 21.4f, -18f, 3.4f, 22f, cream, SurfaceType.STONE)
        box(-26.3f, 3.4f, 13.7f, -17.7f, 4.0f, 22.3f, roofSlate, SurfaceType.STONE)
        bush("m_gz_bush", "Garden Gazebo", -22f, 0.12f, 18f, 0x2A7844)

        // Outdoor Trees, Bushes & Rocks
        tree("m_tree_1", "Garden", -15f, 0f, 17f)
        tree("m_tree_2", "Garden", 15f, 0f, 18f)
        tree("m_tree_3", "Garden", -25f, 0f, -16f)
        tree("m_tree_4", "Garden", 25f, 0f, -14f)
        tree(null, "Garden", 24f, 0f, 21f)
        bush("m_bush_1", "Pool Garden", -13.5f, 0f, 22f)
        bush("m_bush_2", "Pool Garden", 13.5f, 0f, 22f)
        bush("m_bush_3", "West Garden", -22f, 0f, 6f)
        bush("m_bush_4", "North Hedge", -8f, 0f, -21f)
        bush("m_bush_5", "North Hedge", 8f, 0f, -21f)
        bush("m_bush_6", "East Hedge", 22f, 0f, 10f)
        // Decorative garden rocks
        box(-22f, 0f, -22f, -19.5f, 1.5f, -19.8f, 0x7A7E86, SurfaceType.STONE)
        secretSpot("m_rock_1", "Behind Boulder", "North Garden", Vec3(-20.8f, 0f, -22.9f), Vec3(-19.0f, 0f, -21.2f))

        // Garage (East Wing: x = 18..27, z = -4..8)
        floor(18f, -4f, 27f, 8f, 0.05f, 0x676B73, 0x5E626A, SurfaceType.STONE, 0.1f)
        wall(18f, -4f, 27f, -3.5f, 0f, 3.6f, 0x9498A0, SurfaceType.STONE)
        wall(26.5f, -4f, 27f, 8f, 0f, 3.6f, 0x9498A0, SurfaceType.STONE)
        wall(18f, 7.5f, 21.5f, 8f, 0f, 3.6f, 0x9498A0, SurfaceType.STONE)
        wall(24.5f, 7.5f, 27f, 8f, 0f, 3.6f, 0x9498A0, SurfaceType.STONE)
        // Garage roof
        box(17.8f, 3.6f, -4.2f, 27.2f, 4.0f, 8.2f, roofSlate, SurfaceType.STONE)
        // Parked stylized coupe
        box(21.2f, 0.05f, -0.5f, 24.4f, 1.15f, 4.5f, 0xC83E4D, SurfaceType.STONE, gloss = 0.65f)
        box(21.45f, 1.15f, 0.4f, 24.15f, 1.85f, 3.1f, 0x2A3242, SurfaceType.TILE, gloss = 0.75f)
        secretSpot("m_car", "Behind Car", "Garage", Vec3(22.8f, 0.05f, -1.6f), Vec3(22.8f, 0.05f, -2.0f))
        crates("m_gar_box1", "Garage", 19.6f, 0.05f, -1.8f)
        cabinet("m_gar_cab", "Garage", 25.4f, 0.05f, 5.8f, "Tool Cabinet", 0x5B6678, 0x3D4655, facingZ = -1f)

        // ===== MANSION GROUND FLOOR (x = -17..17, z = -15..11) =====
        // Interior flooring zones
        floor(-6f, 0f, 6f, 11f, 0.1f, marbleA, marbleB, SurfaceType.TILE, 0.2f) // Grand Entrance
        floor(-17f, 0f, -6f, 11f, 0.1f, oak, 0x71472A, SurfaceType.WOOD, 0.2f) // Living Room
        floor(6f, 0f, 17f, 11f, 0.1f, oak, 0x744B2F, SurfaceType.WOOD, 0.2f) // Dining Room
        floor(6f, -15f, 17f, 0f, 0.1f, 0xDCE0E6, 0xC0C6CE, SurfaceType.TILE, 0.2f) // Kitchen
        floor(-17f, -15f, -6f, 0f, 0.1f, 0x8F5E48, 0x7D503D, SurfaceType.CARPET, 0.2f) // Guest Bedroom
        floor(-6f, -15f, 6f, 0f, 0.1f, marbleA, marbleB, SurfaceType.TILE, 0.2f) // North Hallway & Bath/Storage

        // Mansion Outer Walls (with generous arched doorways to garden/pool!)
        wall(-17f, -15f, 17f, -14.5f, 0f, 7.6f, cream, SurfaceType.STONE) // North exterior
        wall(-17f, -15f, -16.5f, 11f, 0f, 7.6f, cream, SurfaceType.STONE) // West exterior
        wall(16.5f, -15f, 17f, 11f, 0f, 7.6f, cream, SurfaceType.STONE) // East exterior
        // South facade with wide Grand Garden Entrance (-2.5..2.5 open)
        wall(-17f, 10.5f, -2.5f, 11f, 0f, 7.6f, cream, SurfaceType.STONE)
        wall(2.5f, 10.5f, 17f, 11f, 0f, 7.6f, cream, SurfaceType.STONE)
        box(-2.5f, 3.3f, 10.5f, 2.5f, 7.6f, 11f, cream, SurfaceType.STONE)

        // Interior ground floor room dividers (with wide doorways)
        wall(-6.2f, 4.5f, -5.8f, 10.5f, 0.1f, 3.7f, warmPlaster) // Living / Entrance
        wall(-6.2f, 0f, -5.8f, 1.8f, 0.1f, 3.7f, warmPlaster)
        wall(5.8f, 4.5f, 6.2f, 10.5f, 0.1f, 3.7f, warmPlaster) // Dining / Entrance
        wall(5.8f, 0f, 6.2f, 1.8f, 0.1f, 3.7f, warmPlaster)
        wall(-16.5f, -0.2f, -10.5f, 0.2f, 0.1f, 3.7f, warmPlaster) // Living / Guest Bed
        wall(10.5f, -0.2f, 16.5f, 0.2f, 0.1f, 3.7f, warmPlaster) // Dining / Kitchen
        wall(-6.2f, -14.5f, -5.8f, -4.5f, 0.1f, 3.7f, warmPlaster) // Guest Bed / Hall
        wall(5.8f, -14.5f, 6.2f, -4.5f, 0.1f, 3.7f, warmPlaster) // Kitchen / Hall

        // Ground Bathroom + Storage partition inside North-Center (-5.8..5.8, z=-14.5..-7)
        wall(-0.2f, -14.5f, 0.2f, -7.2f, 0.1f, 3.7f, warmPlaster)
        wall(-5.8f, -7.4f, -3.5f, -7.0f, 0.1f, 3.7f, warmPlaster)
        wall(3.5f, -7.4f, 5.8f, -7.0f, 0.1f, 3.7f, warmPlaster)

        // Grand Staircase leading up to First Floor (y = 0.1 -> y = 3.8!)
        rampZ(-2.2f, 2.2f, -6.2f, 2.5f, 0.1f, 3.8f, ascending = false, color = 0x8F613E, altColor = 0x6F492C, surface = SurfaceType.WOOD)
        // Under-staircase dark hiding alcove
        secretSpot("m_under_stairs", "Under Stairs", "Grand Entrance", Vec3(0f, 0.1f, -4.8f), Vec3(0f, 0.1f, -2.5f), 0f)

        // Seeker Waiting Alcove inside Grand Entrance North-East corner until 30s ends
        wall(2.6f, 7.6f, 5.8f, 8.0f, 0.1f, 3.4f, darkOak)
        wall(2.6f, 7.6f, 3.0f, 10.5f, 0.1f, 3.4f, darkOak)
        seekerBox(
            waitingPos = Vec3(4.3f, 0.1f, 9.2f),
            releasePos = Vec3(4.3f, 0.1f, 6.2f),
            gateAabb = Aabb(3.0f, 0.1f, 7.5f, 5.8f, 3.2f, 7.8f),
            gateColor = 0x9C2F43,
        )

        // Living Room Furniture & Clever Hiding Spots
        sofa("m_liv_sofa1", "Living Room", -11.5f, 0.1f, 6.2f, color = 0x8C2D42, facingZ = -1f)
        sofa("m_liv_sofa2", "Living Room", -11.5f, 0.1f, 2.8f, color = 0x355C7D, facingZ = 1f)
        table("m_liv_table", "Living Room", -11.5f, 0.1f, 4.5f, 1.3f, 0.7f, darkOak)
        curtain("m_liv_curt1", "Living Room", -15.6f, 0.1f, 8.8f, facingZ = -1f, color = 0x7A203A)
        curtain("m_liv_curt2", "Living Room", -14.2f, 0.1f, 1.1f, facingZ = 1f, color = 0x7A203A)
        wardrobe("m_liv_ward", "Living Room", -8.0f, 0.1f, 9.6f, facingZ = -1f)

        // SECRET PASSAGE BEHIND FAKE BOOKCASE -> Concealed Vault Room!
        secretBookcase("m_secret_book", "Living Room", -13.2f, 0.1f, -0.25f, facingZ = 1f)
        wall(-16.5f, -3.5f, -10.5f, -3.1f, 0.1f, 3.7f, darkOak)
        secretSpot("m_vault_corner", "Concealed Vault", "Secret Passage", Vec3(-15.2f, 0.1f, -1.8f), Vec3(-13.2f, 0.1f, -1.8f), 90f)
        light(-13.8f, 2.8f, -1.8f, 0xFF9E44, 0.8f, 8f)

        // Dining Room
        table("m_din_table", "Dining Room", 11.5f, 0.1f, 5.4f, 2.8f, 1.25f, darkOak)
        curtain("m_din_curt", "Dining Room", 15.2f, 0.1f, 9.5f, facingZ = -1f, color = 0x2F5D50)
        cabinet("m_din_cab", "Dining Room", 15.4f, 0.1f, 2.2f, "China Cabinet", 0x6F4A30, 0x8E6445, facingZ = -1f)
        wardrobe("m_din_ward", "Dining Room", 8.0f, 0.1f, 9.6f, facingZ = -1f)

        // Kitchen (with Refrigerator, Pantry Cupboard, Island!)
        box(10.0f, 0.1f, -8.5f, 13.4f, 1.05f, -6.2f, 0x434957, SurfaceType.TILE) // Island
        cabinet("m_kit_fridge", "Kitchen", 15.5f, 0.1f, -12.8f, "Behind Fridge", 0xC8D0DB, 0xB3BCC9, facingZ = 1f)
        cabinet("m_kit_pantry", "Kitchen", 8.2f, 0.1f, -13.3f, "Pantry Cupboard", 0xB58D63, 0x99734C, facingZ = 1f)
        cabinet("m_kit_cab2", "Kitchen", 12.2f, 0.1f, -13.3f, "Kitchen Cabinet", 0xECE7DE, 0xD2CBBF, facingZ = 1f)
        secretSpot("m_kit_island", "Behind Island", "Kitchen", Vec3(11.7f, 0.1f, -9.2f), Vec3(11.7f, 0.1f, -5.5f))

        // Guest Bedroom
        bed("m_guest_bed", "Guest Bedroom", -13.6f, 0.1f, -10.8f, blanketColor = 0x3D6E70)
        wardrobe("m_guest_ward", "Guest Bedroom", -8.0f, 0.1f, -13.4f, facingZ = 1f)
        curtain("m_guest_curt", "Guest Bedroom", -15.3f, 0.1f, -6.4f, facingZ = 1f, color = 0x483D6B)

        // Ground Bathroom & Storage Room
        cabinet("m_gbath_cab", "Ground Bathroom", -3.0f, 0.1f, -13.4f, "Bath Cabinet", 0xD6E4EA, 0xB8D1DC, facingZ = 1f)
        box(-4.8f, 0.1f, -11.4f, -2.5f, 0.78f, -10.0f, 0xF0F4F8, SurfaceType.TILE) // Bathtub
        crates("m_stor_box1", "Storage Room", 3.4f, 0.1f, -12.6f)
        cabinet("m_stor_cab", "Storage Room", 1.8f, 0.1f, -9.6f, "Hidden Storage", 0x6A513B, 0x553F2D, facingZ = 1f)

        // ===== ARCHITECTURAL POLISH & CLEVER EXTRA HIDING ALCOVES =====
        // Plush Persian rugs anchoring grand entrance, living & dining rooms
        box(-3.2f, 0.105f, 3.0f, 3.2f, 0.13f, 8.8f, 0x7A2438, SurfaceType.CARPET, solid = false, blocksSight = false, gloss = 0.04f)
        box(-2.9f, 0.108f, 3.3f, 2.9f, 0.135f, 8.5f, 0xC69A4B, SurfaceType.CARPET, solid = false, blocksSight = false, gloss = 0.04f)
        box(-2.6f, 0.111f, 3.6f, 2.6f, 0.139f, 8.2f, 0x611B2B, SurfaceType.CARPET, solid = false, blocksSight = false, gloss = 0.04f)
        box(-14.2f, 0.105f, 1.8f, -8.8f, 0.13f, 7.6f, 0x26445B, SurfaceType.CARPET, solid = false, blocksSight = false, gloss = 0.04f)
        box(8.8f, 0.105f, 2.4f, 14.5f, 0.13f, 8.2f, 0x2A4F42, SurfaceType.CARPET, solid = false, blocksSight = false, gloss = 0.04f)

        // Pool marble coping border & glowing water trim
        box(-8.0f, 0.08f, 15.6f, 8.0f, 0.18f, 16.0f, 0xEFECE6, SurfaceType.TILE, solid = false, gloss = 0.35f)
        box(-8.0f, 0.08f, 22.5f, 8.0f, 0.18f, 22.9f, 0xEFECE6, SurfaceType.TILE, solid = false, gloss = 0.35f)
        box(-8.0f, 0.08f, 15.6f, -7.5f, 0.18f, 22.9f, 0xEFECE6, SurfaceType.TILE, solid = false, gloss = 0.35f)
        box(7.5f, 0.08f, 15.6f, 8.0f, 0.18f, 22.9f, 0xEFECE6, SurfaceType.TILE, solid = false, gloss = 0.35f)

        // Grand stone fireplace on West Living Room wall with warm ember hearth & flue nook!
        box(-16.5f, 0.1f, 3.3f, -15.3f, 2.9f, 5.7f, 0x5C5854, SurfaceType.STONE, gloss = 0.12f)
        box(-15.9f, 0.25f, 3.7f, -15.22f, 1.35f, 5.3f, 0xFF7B29, SurfaceType.STONE, solid = false, blocksSight = false, gloss = 0.85f)
        box(-16.5f, 2.85f, 3.1f, -15.1f, 3.12f, 5.9f, darkOak, SurfaceType.WOOD, gloss = 0.28f)
        secretSpot("m_chimney_nook", "Fireplace Flue", "Living Room", Vec3(-15.9f, 0.1f, 4.5f), Vec3(-14.6f, 0.1f, 4.5f), 90f)

        // Framed gallery paintings on Mansion walls for upscale realism
        box(-16.45f, 1.75f, 6.9f, -16.36f, 2.85f, 8.6f, 0xB8934A, SurfaceType.WOOD, solid = false, blocksSight = false, gloss = 0.5f)
        box(-16.42f, 1.85f, 7.02f, -16.33f, 2.75f, 8.48f, 0x264B6E, SurfaceType.TILE, solid = false, blocksSight = false, gloss = 0.3f)
        box(16.36f, 1.75f, 4.5f, 16.45f, 2.85f, 6.4f, 0xB8934A, SurfaceType.WOOD, solid = false, blocksSight = false, gloss = 0.5f)
        box(16.33f, 1.85f, 4.62f, 16.42f, 2.75f, 6.28f, 0x7A2F3D, SurfaceType.TILE, solid = false, blocksSight = false, gloss = 0.3f)

        // Grand piano & clever alcove in South-East corner of Entrance/Dining
        box(11.6f, 0.1f, 9.0f, 13.8f, 1.08f, 10.35f, 0x181B22, SurfaceType.WOOD, gloss = 0.88f)
        box(11.6f, 0.72f, 8.65f, 13.8f, 0.90f, 9.0f, 0xEAE6DE, SurfaceType.TILE, solid = false, blocksSight = false, gloss = 0.4f)
        secretSpot("m_piano_nook", "Behind Piano", "Dining Room", Vec3(12.7f, 0.1f, 8.45f), Vec3(12.7f, 0.1f, 7.65f), 0f)

        // Outdoor Garden Shed Closet near Gazebo
        floor(-27.2f, 6.0f, -23.0f, 9.6f, 0.08f, 0x6E5132, 0x5C4228, SurfaceType.WOOD, 0.12f)
        wall(-27.2f, 6.0f, -23.0f, 6.3f, 0.08f, 2.9f, 0x593E2A, SurfaceType.WOOD)
        wall(-27.2f, 9.3f, -23.0f, 9.6f, 0.08f, 2.9f, 0x593E2A, SurfaceType.WOOD)
        wall(-27.2f, 6.0f, -26.9f, 9.6f, 0.08f, 2.9f, 0x593E2A, SurfaceType.WOOD)
        box(-27.4f, 2.9f, 5.8f, -22.8f, 3.25f, 9.8f, roofSlate, SurfaceType.STONE)
        wardrobe("m_shed_locker", "Garden Shed", -25.8f, 0.08f, 7.8f, facingZ = 1f, woodColor = 0x4A3A2C, doorColor = 0x664F3B)
        light(-24.8f, 2.4f, 7.8f, 0xFFB85C, 0.85f, 9f)


        // ===== SECRET BASEMENT (y = -3.6, accessed from hidden kitchen ramp!) =====
        floor(-12f, -14f, 12f, -2f, -3.6f, 0x4A4C55, 0x3F414A, SurfaceType.STONE, 0.3f)
        wall(-12f, -14f, 12f, -13.6f, -3.6f, 0.05f, 0x3B3E47, SurfaceType.STONE)
        wall(-12f, -2.4f, 12f, -2.0f, -3.6f, 0.05f, 0x3B3E47, SurfaceType.STONE)
        wall(-12f, -14f, -11.6f, -2f, -3.6f, 0.05f, 0x3B3E47, SurfaceType.STONE)
        wall(11.6f, -14f, 12f, -2f, -3.6f, 0.05f, 0x3B3E47, SurfaceType.STONE)
        rampX(4.2f, 9.5f, -5.2f, -3.0f, -3.6f, 0.1f, ascending = true, color = 0x5E626E, altColor = 0x4A4E59)
        crates("m_base_box1", "Basement", -9.5f, -3.6f, -11.2f, 0x6E5132)
        crates("m_base_box2", "Basement", -3.0f, -3.6f, -12.0f, 0x5B4329)
        wardrobe("m_base_ward", "Basement", 9.6f, -3.6f, -11.8f, facingZ = 1f, woodColor = 0x3D3530, doorColor = 0x524841)
        secretSpot("m_base_shadow", "Dark Corner", "Basement", Vec3(-10.8f, -3.6f, -3.5f), Vec3(-9.5f, -3.6f, -4.5f))

        // ===== FIRST FLOOR (y = 3.8) =====
        // Upper floor slabs leaving stairwell opening (-2.2..2.2, z = -2.5..2.5)
        floor(-17f, -15f, -2.2f, 11f, 3.8f, oak, 0x734B2D, SurfaceType.WOOD, 0.22f)
        floor(2.2f, -15f, 17f, 11f, 3.8f, oak, 0x734B2D, SurfaceType.WOOD, 0.22f)
        floor(-2.2f, -15f, 2.2f, -6.2f, 3.8f, marbleA, marbleB, SurfaceType.TILE, 0.22f)
        floor(-2.2f, 2.5f, 2.2f, 11f, 3.8f, marbleA, marbleB, SurfaceType.TILE, 0.22f)
        // Grand Balcony overlooking the swimming pool (z = 11..14.8)
        floor(-8f, 11f, 8f, 14.8f, 3.8f, stone, 0x8F8A80, SurfaceType.STONE, 0.2f)
        wall(-8f, 14.5f, 8f, 14.8f, 3.8f, 4.9f, cream, SurfaceType.STONE)
        wall(-8f, 11f, -7.7f, 14.8f, 3.8f, 4.9f, cream, SurfaceType.STONE)
        wall(7.7f, 11f, 8f, 14.8f, 3.8f, 4.9f, cream, SurfaceType.STONE)
        bush("m_balc_plant", "Balcony", -6.5f, 3.8f, 13.0f, 0x2F7848)
        bush("m_balc_plant2", "Balcony", 6.5f, 3.8f, 13.0f, 0x2F7848)

        // First floor room dividers
        wall(-6.2f, 0f, -5.8f, 10.5f, 3.8f, 7.5f, warmPlaster) // Master Bed wing
        wall(5.8f, 0f, 6.2f, 10.5f, 3.8f, 7.5f, warmPlaster) // Bedroom 2 wing
        wall(-16.5f, -0.2f, -10.5f, 0.2f, 3.8f, 7.5f, warmPlaster) // Walk-in closet
        wall(10.5f, -0.2f, 16.5f, 0.2f, 3.8f, 7.5f, warmPlaster) // Bedroom 3
        wall(-6.2f, -14.5f, -5.8f, -4.5f, 3.8f, 7.5f, warmPlaster)
        wall(5.8f, -14.5f, 6.2f, -4.5f, 3.8f, 7.5f, warmPlaster)

        // Master Bedroom (SW Upper)
        bed("m_master_bed", "Master Bedroom", -12.8f, 3.8f, 6.5f, blanketColor = 0x8F2D56)
        wardrobe("m_master_ward1", "Master Bedroom", -15.0f, 3.8f, 2.0f, facingZ = 1f)
        wardrobe("m_master_ward2", "Master Bedroom", -8.0f, 3.8f, 9.2f, facingZ = -1f)
        curtain("m_master_curt", "Master Bedroom", -11.5f, 3.8f, 9.9f, facingZ = -1f, color = 0x6D1F40)

        // Walk-in Closet (NW Upper)
        wardrobe("m_closet_ward", "Walk-in Closet", -14.2f, 3.8f, -12.8f, facingZ = 1f)
        wardrobe("m_closet_ward2", "Walk-in Closet", -10.2f, 3.8f, -12.8f, facingZ = 1f)
        crates("m_closet_box", "Walk-in Closet", -14.6f, 3.8f, -6.5f)

        // Bedroom 2 (SE Upper)
        bed("m_bed2", "Bedroom 2", 12.8f, 3.8f, 6.2f, blanketColor = 0x2F5F8F)
        wardrobe("m_bed2_ward", "Bedroom 2", 8.2f, 3.8f, 9.2f, facingZ = -1f)
        table("m_bed2_desk", "Bedroom 2", 14.2f, 3.8f, 1.8f, 1.2f, 0.65f, oak)

        // Bedroom 3 (NE Upper)
        bed("m_bed3", "Bedroom 3", 12.8f, 3.8f, -10.5f, blanketColor = 0x3D8059)
        wardrobe("m_bed3_ward", "Bedroom 3", 8.2f, 3.8f, -13.2f, facingZ = 1f)
        secretBookcase("m_bed3_book", "Bedroom 3", 14.8f, 3.8f, -6.5f, facingZ = -1f)

        // Upstairs Bathroom & Hidden Attic Corner
        cabinet("m_ubath_cab", "Upstairs Bathroom", -2.2f, 3.8f, -13.2f, "Vanity Cabinet", 0xDCE5EB, 0xBCCBD6, facingZ = 1f)
        secretSpot("m_attic_nook", "Attic Alcove", "Hidden Attic", Vec3(2.8f, 3.8f, -13.5f), Vec3(2.8f, 3.8f, -11.5f))
        crates("m_attic_box", "Hidden Attic", 4.2f, 3.8f, -13.0f)

        // Decorative Pillars in Grand Hall
        box(-4.2f, 0.1f, 3.2f, -3.5f, 3.8f, 3.9f, marbleA, SurfaceType.STONE)
        box(3.5f, 0.1f, 3.2f, 4.2f, 3.8f, 3.9f, marbleA, SurfaceType.STONE)
        secretSpot("m_pillar_l", "Behind Pillar", "Grand Entrance", Vec3(-3.8f, 0.1f, 2.3f), Vec3(-3.8f, 0.1f, 4.4f))

        // Warm atmospheric point lights
        light(0f, 5.2f, 5.5f, 0xFFCA7A, 1.15f, 20f) // Grand Chandelier
        light(-11.5f, 3.2f, 4.5f, 0xFFB067, 0.85f, 15f) // Living Room
        light(0f, 1.2f, 19.2f, 0x33E6F0, 0.95f, 16f) // Pool Glow
        light(11.5f, 3.2f, -8.0f, 0xFFE6C2, 0.80f, 15f) // Kitchen

        // Spawn points for up to 12 players (all clear of Seeker Waiting Alcove!)
        spawn(-2f, 0.1f, 7.5f)
        spawn(-10f, 0.1f, 7.5f)
        spawn(10f, 0.1f, 7.5f)
        spawn(-12f, 0.1f, -5.5f)
        spawn(11f, 0.1f, -4.5f)
        spawn(-10f, 3.8f, 5.0f)
        spawn(10f, 3.8f, 5.0f)
        spawn(-10f, 3.8f, -8.0f)
        spawn(10f, 3.8f, -8.0f)
        spawn(0f, 0.1f, 15.0f)
        spawn(-20f, 0.1f, 17.5f)
    }.build()
}
