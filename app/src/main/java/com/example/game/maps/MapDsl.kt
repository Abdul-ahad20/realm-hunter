package com.example.game.maps

import com.example.game.model.Aabb
import com.example.game.model.HidingKind
import com.example.game.model.HidingSpotDef
import com.example.game.model.MapDefinition
import com.example.game.model.MapId
import com.example.game.model.MapLight
import com.example.game.model.MapTheme
import com.example.game.model.SurfaceType
import com.example.game.model.Vec3
import com.example.game.model.WorldBox

/**
 * Concise declarative DSL to craft rich, multi-story, architecturally realistic 3D Hide & Seek maps
 * with organic foliage, detailed hiding furniture, and real animated swinging/sliding doors.
 */
class MapBuilder(
    val mapId: MapId,
    val theme: MapTheme,
    val bounds: Aabb,
) {
    val boxes = mutableListOf<WorldBox>()
    val spots = mutableListOf<HidingSpotDef>()
    val lights = mutableListOf<MapLight>()
    val spawns = mutableListOf<Vec3>()
    var seekerWaitingPos = Vec3(0f, 0f, 0f)
    var seekerReleasePos = Vec3(0f, 0f, 3f)
    var seekerGate: HidingSpotDef? = null
    private var idSeq = 0

    private fun nextId(prefix: String) = "${mapId.id}_${prefix}_${idSeq++}"

    fun floor(
        x0: Float, z0: Float, x1: Float, z1: Float, yTop: Float,
        color: Int, altColor: Int = color, surface: SurfaceType = SurfaceType.WOOD,
        thickness: Float = 0.28f, gloss: Float = 0.14f,
    ) {
        boxes.add(
            WorldBox(
                id = nextId("fl"),
                aabb = Aabb(x0, yTop - thickness, z0, x1, yTop, z1),
                colorRgb = color,
                altColorRgb = altColor,
                checkered = altColor != color,
                surface = surface,
                solid = true,
                walkableTop = true,
                blocksSight = true,
                gloss = gloss,
            )
        )
    }

    fun wall(
        x0: Float, z0: Float, x1: Float, z1: Float, y0: Float, y1: Float,
        color: Int, surface: SurfaceType = SurfaceType.STONE, gloss: Float = 0.08f,
    ) {
        boxes.add(
            WorldBox(
                id = nextId("wl"),
                aabb = Aabb(minOf(x0, x1), y0, minOf(z0, z1), maxOf(x0, x1), y1, maxOf(z0, z1)),
                colorRgb = color,
                surface = surface,
                solid = true,
                walkableTop = true,
                blocksSight = true,
                gloss = gloss,
            )
        )
    }

    fun box(
        x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float,
        color: Int, surface: SurfaceType = SurfaceType.WOOD,
        solid: Boolean = true, blocksSight: Boolean = true, gloss: Float = 0.12f,
    ) {
        boxes.add(
            WorldBox(
                id = nextId("bx"),
                aabb = Aabb(minOf(x0, x1), minOf(y0, y1), minOf(z0, z1), maxOf(x0, x1), maxOf(y0, y1), maxOf(z0, z1)),
                colorRgb = color,
                surface = surface,
                solid = solid,
                walkableTop = solid,
                blocksSight = blocksSight,
                gloss = gloss,
            )
        )
    }

    fun rampZ(
        x0: Float, x1: Float, z0: Float, z1: Float, y0: Float, y1: Float,
        ascending: Boolean, color: Int, altColor: Int = color, surface: SurfaceType = SurfaceType.WOOD,
    ) {
        boxes.add(
            WorldBox(
                id = nextId("st"),
                aabb = Aabb(minOf(x0, x1), minOf(y0, y1), minOf(z0, z1), maxOf(x0, x1), maxOf(y0, y1), maxOf(z0, z1)),
                colorRgb = color,
                altColorRgb = altColor,
                surface = surface,
                solid = true,
                walkableTop = true,
                blocksSight = false,
                isSlopeZ = true,
                slopeAscending = ascending,
                gloss = 0.18f,
            )
        )
    }

    fun rampX(
        x0: Float, x1: Float, z0: Float, z1: Float, y0: Float, y1: Float,
        ascending: Boolean, color: Int, altColor: Int = color, surface: SurfaceType = SurfaceType.WOOD,
    ) {
        boxes.add(
            WorldBox(
                id = nextId("stx"),
                aabb = Aabb(minOf(x0, x1), minOf(y0, y1), minOf(z0, z1), maxOf(x0, x1), maxOf(y0, y1), maxOf(z0, z1)),
                colorRgb = color,
                altColorRgb = altColor,
                surface = surface,
                solid = true,
                walkableTop = true,
                blocksSight = false,
                isSlopeX = true,
                slopeAscending = ascending,
                gloss = 0.18f,
            )
        )
    }

    fun water(x0: Float, z0: Float, x1: Float, z1: Float, yTop: Float, color: Int = 0x1BCAD9) {
        boxes.add(
            WorldBox(
                id = nextId("wt"),
                aabb = Aabb(x0, yTop - 0.18f, z0, x1, yTop, z1),
                colorRgb = color,
                surface = SurfaceType.WATER,
                solid = false,
                walkableTop = true,
                blocksSight = false,
                alpha = 0.70f,
                gloss = 0.90f,
            )
        )
    }

    fun light(x: Float, y: Float, z: Float, color: Int = 0xFFD99A, intensity: Float = 1.0f, radius: Float = 15f) {
        lights.add(MapLight(Vec3(x, y, z), color, intensity, radius))
    }

    fun spawn(x: Float, y: Float, z: Float) {
        spawns.add(Vec3(x, y, z))
    }

    fun seekerBox(waitingPos: Vec3, releasePos: Vec3, gateAabb: Aabb, gateColor: Int) {
        seekerWaitingPos = waitingPos
        seekerReleasePos = releasePos
        val door = WorldBox(nextId("sgate"), gateAabb, gateColor, SurfaceType.WOOD, solid = true, blocksSight = true, gloss = 0.28f)
        seekerGate = HidingSpotDef(
            id = "seeker_gate",
            label = "Seeker Gate",
            kind = HidingKind.DOOR,
            roomName = "Waiting Alcove",
            insidePos = waitingPos,
            exitPos = releasePos,
            interactPos = releasePos,
            facingYaw = 0f,
            animatedDoorBox = door,
            doorPivot = Vec3(gateAabb.minX, gateAabb.centerY, gateAabb.centerZ),
            doorSwingDegrees = -100f,
        )
    }

    /** Ornate wardrobe with plinth base, crown molding, hollow interior & brass-handle swinging door */
    fun wardrobe(id: String, room: String, x: Float, y: Float, z: Float, facingZ: Float = 1f, woodColor: Int = 0x5C3A21, doorColor: Int = 0x7A4E2D) {
        val hw = 0.85f; val d = 0.95f; val h = 2.48f
        val zBack = z - facingZ * d * 0.5f
        val zFront = z + facingZ * d * 0.5f
        val zMin = minOf(zBack, zFront); val zMax = maxOf(zBack, zFront)
        // Hollow side, back, plinth, and crown molding
        box(x - hw, y, zMin, x - hw + 0.14f, y + h, zMax, woodColor, SurfaceType.WOOD, gloss = 0.22f)
        box(x + hw - 0.14f, y, zMin, x + hw, y + h, zMax, woodColor, SurfaceType.WOOD, gloss = 0.22f)
        box(x - hw, y, if (facingZ > 0) zMin else zMax - 0.14f, x + hw, y + h, if (facingZ > 0) zMin + 0.14f else zMax, woodColor, SurfaceType.WOOD, gloss = 0.18f)
        box(x - hw - 0.05f, y + h - 0.18f, zMin - 0.05f, x + hw + 0.05f, y + h + 0.06f, zMax + 0.05f, darken(woodColor, 0.78f), SurfaceType.WOOD, gloss = 0.28f)
        box(x - hw - 0.03f, y, zMin - 0.03f, x + hw + 0.03f, y + 0.10f, zMax + 0.03f, darken(woodColor, 0.75f), SurfaceType.WOOD, gloss = 0.18f)

        val doorZ = if (facingZ > 0) zMax - 0.08f else zMin + 0.08f
        val doorBox = WorldBox(
            "door_$id", Aabb(x - hw + 0.14f, y + 0.10f, doorZ - 0.05f, x + hw - 0.14f, y + h - 0.18f, doorZ + 0.05f),
            doorColor, SurfaceType.WOOD, solid = false, blocksSight = true, gloss = 0.30f
        )
        spots.add(
            HidingSpotDef(
                id = id, label = "Wardrobe", kind = HidingKind.WARDROBE, roomName = room,
                insidePos = Vec3(x, y, z),
                exitPos = Vec3(x, y, z + facingZ * 1.15f),
                interactPos = Vec3(x, y, z + facingZ * 1.05f),
                facingYaw = if (facingZ > 0) 0f else 180f,
                animatedDoorBox = doorBox,
                doorPivot = Vec3(x - hw + 0.14f, y + h * 0.5f, doorZ),
                doorSwingDegrees = if (facingZ > 0) -105f else 105f,
            )
        )
    }

    /** Detailed cozy bed with headboard trim, blanket fold, pillows & real under-bed hiding space */
    fun bed(id: String, room: String, x: Float, y: Float, z: Float, blanketColor: Int = 0x9C2F43, frameColor: Int = 0x62402A) {
        val hw = 1.02f; val hl = 1.38f
        // Four sturdy carved corner legs leaving hollow under-bed clearance
        box(x - hw, y, z - hl, x - hw + 0.18f, y + 0.62f, z - hl + 0.18f, frameColor, SurfaceType.WOOD)
        box(x + hw - 0.18f, y, z - hl, x + hw, y + 0.62f, z - hl + 0.18f, frameColor, SurfaceType.WOOD)
        box(x - hw, y, z + hl - 0.18f, x - hw + 0.18f, y + 0.62f, z + hl, frameColor, SurfaceType.WOOD)
        box(x + hw - 0.18f, y, z + hl - 0.18f, x + hw, y + 0.62f, z + hl, frameColor, SurfaceType.WOOD)
        // Side rail skirt
        box(x - hw, y + 0.44f, z - hl, x + hw, y + 0.62f, z + hl, darken(frameColor, 0.85f), SurfaceType.WOOD, gloss = 0.22f)
        // Crisp mattress & duvet blanket fold
        box(x - hw + 0.04f, y + 0.62f, z - hl + 0.08f, x + hw - 0.04f, y + 0.90f, z + hl - 0.06f, 0xF3EEE6, SurfaceType.CARPET, gloss = 0.06f)
        box(x - hw - 0.02f, y + 0.66f, z - 0.25f, x + hw + 0.02f, y + 0.99f, z + hl - 0.02f, blanketColor, SurfaceType.CARPET, gloss = 0.08f)
        box(x - hw + 0.02f, y + 0.94f, z - 0.32f, x + hw - 0.02f, y + 1.03f, z - 0.05f, 0xEFEAE0, SurfaceType.CARPET, gloss = 0.06f)
        // Ornate headboard + brass finials
        box(x - hw, y + 0.55f, z - hl, x + hw, y + 1.62f, z - hl + 0.16f, frameColor, SurfaceType.WOOD, gloss = 0.25f)
        box(x - hw - 0.05f, y + 1.56f, z - hl - 0.03f, x + hw + 0.05f, y + 1.70f, z - hl + 0.19f, darken(frameColor, 0.78f), SurfaceType.WOOD, gloss = 0.30f)
        // Plush pillows
        box(x - 0.78f, y + 0.90f, z - hl + 0.22f, x - 0.08f, y + 1.16f, z - hl + 0.70f, 0xF6F2EA, SurfaceType.CARPET)
        box(x + 0.08f, y + 0.90f, z - hl + 0.22f, x + 0.78f, y + 1.16f, z - hl + 0.70f, 0xF6F2EA, SurfaceType.CARPET)
        spots.add(
            HidingSpotDef(
                id = id, label = "Under Bed", kind = HidingKind.UNDER_BED, roomName = room,
                insidePos = Vec3(x, y, z),
                exitPos = Vec3(x + hw + 0.65f, y, z),
                interactPos = Vec3(x + hw + 0.55f, y, z),
                facingYaw = 90f,
            )
        )
    }

    /** Tall swaying velvet curtain with golden rod & valance header */
    fun curtain(id: String, room: String, x: Float, y: Float, z: Float, facingZ: Float = 1f, color: Int = 0x7B1F3A) {
        // Golden rod + end finials above curtain
        box(x - 1.18f, y + 2.98f, z - 0.08f, x + 1.18f, y + 3.09f, z + 0.08f, 0xD4AF5A, SurfaceType.STONE, solid = false, blocksSight = false, gloss = 0.72f)
        box(x - 1.02f, y + 2.86f, z - 0.12f, x + 1.02f, y + 3.02f, z + 0.12f, darken(color, 0.78f), SurfaceType.CARPET, solid = false, blocksSight = false, gloss = 0.08f)

        val curtainBox = WorldBox(
            "curt_$id", Aabb(x - 0.95f, y + 0.05f, z - 0.08f, x + 0.95f, y + 2.96f, z + 0.08f),
            color, SurfaceType.CARPET, solid = false, blocksSight = true, gloss = 0.10f
        )
        spots.add(
            HidingSpotDef(
                id = id, label = "Behind Curtain", kind = HidingKind.CURTAIN, roomName = room,
                insidePos = Vec3(x, y, z - facingZ * 0.45f),
                exitPos = Vec3(x, y, z + facingZ * 0.85f),
                interactPos = Vec3(x, y, z + facingZ * 0.78f),
                facingYaw = if (facingZ > 0) 0f else 180f,
                animatedDoorBox = curtainBox,
                doorPivot = Vec3(x - 0.95f, y + 1.5f, z),
                doorSwingDegrees = if (facingZ > 0) -60f else 60f,
                doorSlideOffset = Vec3(0.75f, 0f, 0f),
            )
        )
    }

    /** Fake bookcase packed with richly colored books that pivots open to conceal secret rooms! */
    fun secretBookcase(id: String, room: String, x: Float, y: Float, z: Float, facingZ: Float = 1f, frameColor: Int = 0x4E3220) {
        val caseBox = WorldBox(
            "book_$id", Aabb(x - 1.05f, y, z - 0.25f, x + 1.05f, y + 2.65f, z + 0.25f),
            frameColor, SurfaceType.WOOD, solid = false, blocksSight = true, gloss = 0.22f
        )
        spots.add(
            HidingSpotDef(
                id = id, label = "Secret Bookcase", kind = HidingKind.SECRET_BOOKCASE, roomName = room,
                insidePos = Vec3(x, y, z - facingZ * 1.15f),
                exitPos = Vec3(x, y, z + facingZ * 1.1f),
                interactPos = Vec3(x, y, z + facingZ * 1.0f),
                facingYaw = if (facingZ > 0) 0f else 180f,
                isSecret = true,
                animatedDoorBox = caseBox,
                doorPivot = Vec3(x - 1.05f, y + 1.32f, z),
                doorSwingDegrees = if (facingZ > 0) -92f else 92f,
            )
        )
    }

    /** Plush sofa with armrests, seat cushions & contrast accent pillows */
    fun sofa(id: String, room: String, x: Float, y: Float, z: Float, color: Int = 0x3A5878, facingZ: Float = 1f) {
        val dark = darken(color, 0.78f)
        val light = brighten(color, 1.16f)
        // Base frame + feet
        box(x - 1.40f, y, z - 0.48f, x + 1.40f, y + 0.36f, z + 0.48f, dark, SurfaceType.CARPET, gloss = 0.08f)
        // Seat cushions
        box(x - 1.22f, y + 0.36f, z - 0.44f, x - 0.04f, y + 0.58f, z + 0.46f, light, SurfaceType.CARPET, gloss = 0.06f)
        box(x + 0.04f, y + 0.36f, z - 0.44f, x + 1.22f, y + 0.58f, z + 0.46f, light, SurfaceType.CARPET, gloss = 0.06f)
        // Backrest + armrests
        val backZ0 = if (facingZ > 0) z - 0.48f else z + 0.22f
        val backZ1 = if (facingZ > 0) z - 0.20f else z + 0.48f
        box(x - 1.40f, y + 0.36f, backZ0, x + 1.40f, y + 1.25f, backZ1, color, SurfaceType.CARPET, gloss = 0.08f)
        box(x - 1.45f, y + 0.36f, z - 0.48f, x - 1.18f, y + 0.86f, z + 0.48f, dark, SurfaceType.CARPET, gloss = 0.08f)
        box(x + 1.18f, y + 0.36f, z - 0.48f, x + 1.45f, y + 0.86f, z + 0.48f, dark, SurfaceType.CARPET, gloss = 0.08f)
        // Warm accent pillow
        val pilZ = if (facingZ > 0) z - 0.14f else z + 0.14f
        box(x - 1.12f, y + 0.56f, pilZ - 0.12f, x - 0.72f, y + 0.94f, pilZ + 0.12f, 0xDFB15B, SurfaceType.CARPET, gloss = 0.06f)
        spots.add(
            HidingSpotDef(
                id = id, label = "Behind Sofa", kind = HidingKind.BEHIND_FURNITURE, roomName = room,
                insidePos = Vec3(x, y, z - facingZ * 0.85f),
                exitPos = Vec3(x, y, z + facingZ * 0.95f),
                interactPos = Vec3(x, y, z - facingZ * 0.78f),
                facingYaw = if (facingZ > 0) 0f else 180f,
            )
        )
    }

    fun table(id: String?, room: String, x: Float, y: Float, z: Float, halfW: Float = 1.6f, halfD: Float = 0.85f, color: Int = 0x6B4423) {
        val rim = darken(color, 0.78f)
        box(x - halfW, y + 0.80f, z - halfD, x + halfW, y + 0.94f, z + halfD, color, SurfaceType.WOOD, gloss = 0.34f)
        box(x - halfW + 0.08f, y + 0.68f, z - halfD + 0.08f, x + halfW - 0.08f, y + 0.80f, z + halfD - 0.08f, rim, SurfaceType.WOOD, gloss = 0.22f)
        val leg = 0.13f
        box(x - halfW + 0.08f, y, z - halfD + 0.08f, x - halfW + 0.08f + leg, y + 0.72f, z - halfD + 0.08f + leg, rim, SurfaceType.WOOD)
        box(x + halfW - 0.08f - leg, y, z - halfD + 0.08f, x + halfW - 0.08f, y + 0.72f, z - halfD + 0.08f + leg, rim, SurfaceType.WOOD)
        box(x - halfW + 0.08f, y, z + halfD - 0.08f - leg, x - halfW + 0.08f + leg, y + 0.72f, z + halfD - 0.08f, rim, SurfaceType.WOOD)
        box(x + halfW - 0.08f - leg, y, z + halfD - 0.08f - leg, x + halfW - 0.08f, y + 0.72f, z + halfD - 0.08f, rim, SurfaceType.WOOD)
        if (id != null) {
            spots.add(
                HidingSpotDef(
                    id = id, label = "Under Table", kind = HidingKind.BEHIND_FURNITURE, roomName = room,
                    insidePos = Vec3(x, y, z),
                    exitPos = Vec3(x, y, z + halfD + 0.65f),
                    interactPos = Vec3(x, y, z + halfD + 0.5f),
                    facingYaw = 0f,
                )
            )
        }
    }

    fun cabinet(id: String, room: String, x: Float, y: Float, z: Float, label: String = "Cabinet", color: Int = 0xD8CFC0, doorColor: Int = 0xB8AE9D, facingZ: Float = 1f) {
        val hw = 0.68f; val d = 0.78f; val h = 1.98f
        box(x - hw, y, z - d * 0.5f, x + hw, y + h, z + d * 0.5f, color, SurfaceType.TILE, solid = true, gloss = 0.20f)
        box(x - hw - 0.05f, y + h, z - d * 0.5f - 0.05f, x + hw + 0.05f, y + h + 0.08f, z + d * 0.5f + 0.05f, darken(color, 0.72f), SurfaceType.STONE, gloss = 0.40f)
        val doorZ = if (facingZ > 0) z + d * 0.5f + 0.05f else z - d * 0.5f - 0.05f
        val doorBox = WorldBox(
            "cab_$id", Aabb(x - hw + 0.08f, y + 0.06f, doorZ - 0.04f, x + hw - 0.08f, y + h - 0.08f, doorZ + 0.04f),
            doorColor, SurfaceType.WOOD, solid = false, blocksSight = true, gloss = 0.28f
        )
        spots.add(
            HidingSpotDef(
                id = id, label = label, kind = HidingKind.CABINET, roomName = room,
                insidePos = Vec3(x, y, z),
                exitPos = Vec3(x, y, z + facingZ * 1.05f),
                interactPos = Vec3(x, y, z + facingZ * 0.95f),
                facingYaw = if (facingZ > 0) 0f else 180f,
                animatedDoorBox = doorBox,
                doorPivot = Vec3(x - hw + 0.08f, y + h * 0.5f, doorZ),
                doorSwingDegrees = if (facingZ > 0) -98f else 98f,
            )
        )
    }

    /** Organic bush rendered via sculpted foliage clusters (marked solid=false, blocksSight=true) */
    fun bush(id: String, room: String, x: Float, y: Float, z: Float, color: Int = 0x2E7D47) {
        box(x - 0.92f, y, z - 0.92f, x + 0.92f, y + 1.48f, z + 0.92f, color, SurfaceType.GRASS, solid = false, blocksSight = true)
        spots.add(
            HidingSpotDef(
                id = id, label = "Inside Bush", kind = HidingKind.BUSH, roomName = room,
                insidePos = Vec3(x, y, z),
                exitPos = Vec3(x, y, z + 1.35f),
                interactPos = Vec3(x, y, z + 1.1f),
                facingYaw = 0f,
            )
        )
    }

    /** Organic tree with solid trunk collider and lush multi-sphere canopy */
    fun tree(id: String?, room: String, x: Float, y: Float, z: Float, trunkColor: Int = 0x5D3A22, leafColor: Int = 0x2F7E43) {
        // Only the trunk carries collision; canopy rendered organically by GameRenderer!
        box(x - 0.36f, y, z - 0.36f, x + 0.36f, y + 3.25f, z + 0.36f, trunkColor, SurfaceType.WOOD, solid = true, blocksSight = true)
        // Marker box with non-solid alpha=0f replaced by organic tree mesh in GameRenderer
        boxes.add(
            WorldBox(
                id = "tree_canopy_${nextId("tc")}",
                aabb = Aabb(x - 1.5f, y + 2.8f, z - 1.5f, x + 1.5f, y + 5.2f, z + 1.5f),
                colorRgb = leafColor,
                surface = SurfaceType.GRASS,
                solid = false,
                walkableTop = false,
                blocksSight = true,
                alpha = 0.99f, // marker for organic canopy rendering
            )
        )
        if (id != null) {
            spots.add(
                HidingSpotDef(
                    id = id, label = "Behind Tree", kind = HidingKind.TREE, roomName = room,
                    insidePos = Vec3(x, y, z - 0.85f),
                    exitPos = Vec3(x, y, z + 1.0f),
                    interactPos = Vec3(x, y, z - 0.85f),
                    facingYaw = 0f,
                )
            )
        }
    }

    /** Strapped wooden supply crates for realistic storage/attic/basement cover */
    fun crates(id: String, room: String, x: Float, y: Float, z: Float, color: Int = 0x9E7342) {
        val trim = darken(color, 0.70f)
        box(x - 0.72f, y, z - 0.72f, x + 0.72f, y + 1.35f, z + 0.72f, color, SurfaceType.WOOD, gloss = 0.14f)
        box(x - 0.74f, y + 0.22f, z - 0.74f, x + 0.74f, y + 0.34f, z + 0.74f, trim, SurfaceType.WOOD, solid = false, blocksSight = false)
        box(x - 0.74f, y + 1.02f, z - 0.74f, x + 0.74f, y + 1.14f, z + 0.74f, trim, SurfaceType.WOOD, solid = false, blocksSight = false)
        box(x - 0.55f, y + 1.35f, z - 0.55f, x + 0.55f, y + 2.15f, z + 0.55f, brighten(color, 1.08f), SurfaceType.WOOD, gloss = 0.14f)
        spots.add(
            HidingSpotDef(
                id = id, label = "Behind Boxes", kind = HidingKind.BOXES, roomName = room,
                insidePos = Vec3(x, y, z - 1.05f),
                exitPos = Vec3(x, y, z + 1.1f),
                interactPos = Vec3(x, y, z - 1.05f),
                facingYaw = 0f,
            )
        )
    }

    fun secretSpot(id: String, label: String, room: String, pos: Vec3, exitPos: Vec3, yaw: Float = 0f) {
        spots.add(
            HidingSpotDef(
                id = id, label = label, kind = HidingKind.SECRET_ROOM, roomName = room,
                insidePos = pos, exitPos = exitPos, interactPos = exitPos, facingYaw = yaw, isSecret = true
            )
        )
    }

    fun build(): MapDefinition = MapDefinition(
        mapId = mapId,
        theme = theme,
        bounds = bounds,
        boxes = boxes,
        hidingSpots = spots,
        lights = lights,
        hiderSpawns = spawns.ifEmpty { listOf(Vec3(0f, 0f, 0f)) },
        seekerWaitingPos = seekerWaitingPos,
        seekerReleasePos = seekerReleasePos,
        seekerWaitingDoor = seekerGate,
    )

    companion object {
        private fun darken(rgb: Int, factor: Float): Int {
            val r = (((rgb shr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
            val g = (((rgb shr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
            val b = ((rgb and 0xFF) * factor).toInt().coerceIn(0, 255)
            return (r shl 16) or (g shl 8) or b
        }

        private fun brighten(rgb: Int, factor: Float): Int = darken(rgb, factor)
    }
}
