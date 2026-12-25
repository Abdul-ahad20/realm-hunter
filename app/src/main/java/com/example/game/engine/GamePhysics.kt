package com.example.game.engine

import com.example.game.model.GameConstants
import com.example.game.model.HidingSpotDef
import com.example.game.model.MapDefinition
import com.example.game.model.RoomPhase
import com.example.game.model.SurfaceType
import com.example.game.model.Vec3
import kotlin.math.abs
import kotlin.math.max

data class MoveStepResult(
    val x: Float,
    val y: Float,
    val z: Float,
    val vy: Float,
    val grounded: Boolean,
    val surface: SurfaceType,
)

/**
 * Collision-accurate 3D physics with staircase step-up, wall sliding, ceiling checks,
 * surface detection for footstep sounds, and line-of-sight occlusion raycasting
 * for fair catch validation and voice wall attenuation.
 */
object GamePhysics {
    private const val STEP_UP_MAX = 0.72f

    fun stepPlayer(
        map: MapDefinition,
        x: Float,
        y: Float,
        z: Float,
        vy: Float,
        moveX: Float,
        moveZ: Float,
        dtSec: Float,
        crouching: Boolean,
        isSeekerLockedInWaiting: Boolean,
        phase: RoomPhase,
    ): MoveStepResult {
        val height = if (crouching) GameConstants.PLAYER_HEIGHT_CROUCH else GameConstants.PLAYER_HEIGHT_STAND
        val r = GameConstants.PLAYER_RADIUS

        var nx = x
        var nz = z
        var ny = y
        var nvy = vy

        // Move X with wall sliding
        val tryX = (x + moveX * dtSec).coerceIn(map.bounds.minX + r, map.bounds.maxX - r)
        if (!collidesHorizontal(map, tryX, ny, nz, r, height, isSeekerLockedInWaiting, phase)) {
            nx = tryX
        }

        // Move Z with wall sliding
        val tryZ = (z + moveZ * dtSec).coerceIn(map.bounds.minZ + r, map.bounds.maxZ - r)
        if (!collidesHorizontal(map, nx, ny, tryZ, r, height, isSeekerLockedInWaiting, phase)) {
            nz = tryZ
        }

        // Vertical gravity & floor/ramp grounding
        nvy -= GameConstants.GRAVITY * dtSec
        val nextY = ny + nvy * dtSec

        var floorY = map.bounds.minY - 2f
        var floorSurface = SurfaceType.STONE
        var foundFloor = false
        for (box in map.boxes) {
            if (!box.solid || !box.walkableTop) continue
            val a = box.aabb
            if (nx + r * 0.65f > a.minX && nx - r * 0.65f < a.maxX &&
                nz + r * 0.65f > a.minZ && nz - r * 0.65f < a.maxZ
            ) {
                val topY = box.surfaceYAt(nx, nz)
                if (topY <= ny + STEP_UP_MAX && topY >= floorY) {
                    floorY = topY
                    floorSurface = box.surface
                    foundFloor = true
                }
            }
        }

        var grounded = false
        if (foundFloor && nextY <= floorY) {
            ny = floorY
            nvy = 0f
            grounded = true
        } else {
            ny = nextY
            // Check ceiling hit when jumping
            if (nvy > 0f) {
                for (box in map.boxes) {
                    if (!box.solid) continue
                    val a = box.aabb
                    if (nx + r * 0.55f > a.minX && nx - r * 0.55f < a.maxX &&
                        nz + r * 0.55f > a.minZ && nz - r * 0.55f < a.maxZ
                    ) {
                        if (ny + height >= a.minY && y + height <= a.minY + 0.2f) {
                            ny = a.minY - height - 0.02f
                            nvy = 0f
                        }
                    }
                }
            }
        }

        if (ny < map.bounds.minY - 6f) {
            val sp = map.hiderSpawns.firstOrNull() ?: Vec3(0f, 0.2f, 0f)
            return MoveStepResult(sp.x, sp.y, sp.z, 0f, true, SurfaceType.STONE)
        }

        return MoveStepResult(nx, ny, nz, nvy, grounded, floorSurface)
    }

    private fun collidesHorizontal(
        map: MapDefinition,
        x: Float,
        y: Float,
        z: Float,
        r: Float,
        height: Float,
        isSeekerLockedInWaiting: Boolean,
        phase: RoomPhase,
    ): Boolean {
        for (box in map.boxes) {
            if (!box.solid || box.surface == SurfaceType.WATER) continue
            val a = box.aabb
            // Allow climbing stairs/ramps smoothly!
            val topHere = box.surfaceYAt(x, z)
            if (box.walkableTop && topHere <= y + STEP_UP_MAX) continue
            if (a.intersectsSphereXz(x, y, z, r, height)) return true
        }
        // Seeker locked behind waiting-room barrier during the 30-second hiding phase!
        if (isSeekerLockedInWaiting && phase == RoomPhase.HIDING) {
            val gate = map.seekerWaitingDoor?.animatedDoorBox
            if (gate != null && gate.aabb.intersectsSphereXz(x, y, z, r, height)) {
                return true
            }
        }
        return false
    }

    /** Returns true if clear line-of-sight exists between two points (walls/furniture block catches!). */
    fun hasLineOfSight(map: MapDefinition, a: Vec3, b: Vec3): Boolean {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val dz = b.z - a.z
        for (box in map.boxes) {
            if (!box.solid || !box.blocksSight || box.surface == SurfaceType.WATER) continue
            val t = box.aabb.intersectSegment(a.x, a.y, a.z, dx, dy, dz)
            if (t != null && t > 0.03f && t < 0.97f) return false
        }
        return true
    }

    /** Counts blocking solid walls between two players for realistic voice attenuation. */
    fun countOccludingWalls(map: MapDefinition, a: Vec3, b: Vec3): Int {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val dz = b.z - a.z
        var hits = 0
        for (box in map.boxes) {
            if (!box.solid || !box.blocksSight) continue
            if (box.aabb.sizeY < 1.8f) continue
            val t = box.aabb.intersectSegment(a.x, a.y, a.z, dx, dy, dz)
            if (t != null && t > 0.04f && t < 0.96f) {
                hits++
                if (hits >= 3) return hits
            }
        }
        return hits
    }

    fun findNearestHidingSpot(map: MapDefinition, pos: Vec3, maxDist: Float = GameConstants.INTERACT_DISTANCE): HidingSpotDef? {
        var best: HidingSpotDef? = null
        var bestDist = maxDist
        for (spot in map.hidingSpots) {
            val d = pos.distanceTo(spot.interactPos)
            val dy = abs(pos.y - spot.interactPos.y)
            if (dy < 2.1f && d < bestDist) {
                bestDist = d
                best = spot
            }
        }
        return best
    }

    fun canCatchPlayer(map: MapDefinition, seekerPos: Vec3, targetPos: Vec3): Boolean {
        val dist = max(seekerPos.distanceTo(targetPos), 0f)
        if (dist > GameConstants.CATCH_DISTANCE) return false
        if (abs(seekerPos.y - targetPos.y) > 1.9f) return false
        return hasLineOfSight(
            map,
            Vec3(seekerPos.x, seekerPos.y + 1.15f, seekerPos.z),
            Vec3(targetPos.x, targetPos.y + 1.0f, targetPos.z),
        )
    }
}
