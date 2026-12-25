package com.example.game.model

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun distanceTo(o: Vec3): Float {
        val dx = x - o.x
        val dy = y - o.y
        val dz = z - o.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }
}

data class Aabb(
    val minX: Float,
    val minY: Float,
    val minZ: Float,
    val maxX: Float,
    val maxY: Float,
    val maxZ: Float,
) {
    val centerX: Float get() = (minX + maxX) * 0.5f
    val centerY: Float get() = (minY + maxY) * 0.5f
    val centerZ: Float get() = (minZ + maxZ) * 0.5f
    val sizeX: Float get() = maxX - minX
    val sizeY: Float get() = maxY - minY
    val sizeZ: Float get() = maxZ - minZ

    fun intersectsSphereXz(x: Float, y: Float, z: Float, radius: Float, height: Float): Boolean {
        if (y + height <= minY + 0.04f || y >= maxY - 0.04f) return false
        val cx = max(minX, min(x, maxX))
        val cz = max(minZ, min(z, maxZ))
        val dx = x - cx
        val dz = z - cz
        return dx * dx + dz * dz < radius * radius
    }

    fun containsPoint(x: Float, y: Float, z: Float): Boolean =
        x in minX..maxX && y in minY..maxY && z in minZ..maxZ

    /** Slab ray-AABB intersection returning entry t in [0, 1] or null */
    fun intersectSegment(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): Float? {
        var tMin = 0f
        var tMax = 1f

        val pairs = arrayOf(
            Triple(ox, dx, minX to maxX),
            Triple(oy, dy, minY to maxY),
            Triple(oz, dz, minZ to maxZ),
        )
        for ((origin, dir, bounds) in pairs) {
            if (kotlin.math.abs(dir) < 1e-6f) {
                if (origin < bounds.first || origin > bounds.second) return null
            } else {
                val inv = 1f / dir
                var t1 = (bounds.first - origin) * inv
                var t2 = (bounds.second - origin) * inv
                if (t1 > t2) {
                    val tmp = t1; t1 = t2; t2 = tmp
                }
                tMin = max(tMin, t1)
                tMax = min(tMax, t2)
                if (tMin > tMax) return null
            }
        }
        return tMin
    }
}

data class WorldBox(
    val id: String,
    val aabb: Aabb,
    val colorRgb: Int,
    val surface: SurfaceType = SurfaceType.STONE,
    val solid: Boolean = true,
    val walkableTop: Boolean = true,
    val blocksSight: Boolean = true,
    val alpha: Float = 1f,
    val gloss: Float = 0.08f,
    val checkered: Boolean = false,
    val altColorRgb: Int = colorRgb,
    val isSlopeX: Boolean = false,
    val isSlopeZ: Boolean = false,
    val slopeAscending: Boolean = true,
) {
    /** Computes exact floor height on a ramp or flat top */
    fun surfaceYAt(x: Float, z: Float): Float {
        if (isSlopeZ) {
            val t = ((z - aabb.minZ) / max(0.01f, aabb.sizeZ)).coerceIn(0f, 1f)
            val f = if (slopeAscending) t else (1f - t)
            return aabb.minY + aabb.sizeY * f
        }
        if (isSlopeX) {
            val t = ((x - aabb.minX) / max(0.01f, aabb.sizeX)).coerceIn(0f, 1f)
            val f = if (slopeAscending) t else (1f - t)
            return aabb.minY + aabb.sizeY * f
        }
        return aabb.maxY
    }
}

data class HidingSpotDef(
    val id: String,
    val label: String,
    val kind: HidingKind,
    val roomName: String,
    val insidePos: Vec3,
    val exitPos: Vec3,
    val interactPos: Vec3,
    val facingYaw: Float,
    val isSecret: Boolean = false,
    val animatedDoorBox: WorldBox? = null,
    val doorPivot: Vec3? = null,
    val doorSwingDegrees: Float = 95f,
    val doorSlideOffset: Vec3? = null,
)

data class MapLight(
    val position: Vec3,
    val colorRgb: Int,
    val intensity: Float,
    val radius: Float,
)

data class MapTheme(
    val skyTopRgb: Int,
    val skyBottomRgb: Int,
    val fogColorRgb: Int,
    val fogDensity: Float,
    val sunDir: Vec3,
    val sunColorRgb: Int,
    val ambientSkyRgb: Int,
    val ambientGroundRgb: Int,
    val waterRgb: Int = 0x1CC9D4,
)

data class MapDefinition(
    val mapId: MapId,
    val theme: MapTheme,
    val bounds: Aabb,
    val boxes: List<WorldBox>,
    val hidingSpots: List<HidingSpotDef>,
    val lights: List<MapLight>,
    val hiderSpawns: List<Vec3>,
    val seekerWaitingPos: Vec3,
    val seekerReleasePos: Vec3,
    val seekerWaitingDoor: HidingSpotDef? = null,
)
