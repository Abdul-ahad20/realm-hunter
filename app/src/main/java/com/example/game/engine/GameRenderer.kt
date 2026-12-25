package com.example.game.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.model.Aabb
import com.example.game.model.AnimState
import com.example.game.model.GraphicsQuality
import com.example.game.model.HidingKind
import com.example.game.model.HidingSpotDef
import com.example.game.model.MapDefinition
import com.example.game.model.RoomPhase
import com.example.game.model.SurfaceType
import com.example.game.model.Vec3
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class RenderPlayer(
    val userId: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawDeg: Float,
    val colorRgb: Int,
    val anim: AnimState,
    val isSeeker: Boolean,
    val isHidden: Boolean,
    val isCaught: Boolean,
    val accessoryIndex: Int = 0,
)

data class PropAnimState(
    val openProgress: Float = 0f,
    val swayPhase: Float = 0f,
    val rustleAmount: Float = 0f,
)

class RenderFrameState {
    @Volatile var localX: Float = 0f
    @Volatile var localY: Float = 0f
    @Volatile var localZ: Float = 0f
    @Volatile var localYawDeg: Float = 0f
    @Volatile var localAnim: AnimState = AnimState.IDLE
    @Volatile var localColorRgb: Int = 0x00ACC1
    @Volatile var localIsSeeker: Boolean = false
    @Volatile var localIsHidden: Boolean = false
    @Volatile var localIsCaught: Boolean = false
    @Volatile var localUserId: String = ""
    @Volatile var camYawDeg: Float = 0f
    @Volatile var camPitchDeg: Float = 18f
    @Volatile var camDistance: Float = 4.6f
    @Volatile var phase: RoomPhase = RoomPhase.HIDING
    @Volatile var graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM
    @Volatile var remotePlayers: List<RenderPlayer> = emptyList()
    @Volatile var propStates: Map<String, PropAnimState> = emptyMap()
    @Volatile var spectatorTarget: Vec3? = null
}

/**
 * Full-screen OpenGL ES 2.0 3D game renderer with collision-aware third-person camera,
 * organic multi-cluster foliage, sculpted multi-part hiding doors/curtains/bookcases,
 * animated rippling water, ACES filmic lighting, and grounded contact shading.
 */
class GameRenderer(
    private var mapDef: MapDefinition,
    val frameState: RenderFrameState,
) : GLSurfaceView.Renderer {

    private lateinit var shader: ShaderProgram
    private lateinit var characterRenderer: CharacterRenderer
    private lateinit var worldMesh: MeshData
    private lateinit var waterMesh: MeshData
    private lateinit var fixtureMesh: MeshData
    private lateinit var skyDomeMesh: MeshData
    private lateinit var fireflyMesh: MeshData
    private val propMeshes = HashMap<String, MeshData>()
    private val lightPosBuf = FloatArray(12)
    private val lightColorBuf = FloatArray(12)
    private val lightRadiusBuf = FloatArray(4)
    private data class FireflySeed(
        val x: Float,
        val y: Float,
        val z: Float,
        val phase: Float,
        val speed: Float,
        val amp: Float,
        val scale: Float,
    )
    private val fireflies = ArrayList<FireflySeed>(28)

    @Volatile private var pendingMapDef: MapDefinition? = null

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var surfaceAspect = 16f / 9f
    private var currentFov = 56f
    private var smoothCamX = 0f
    private var smoothCamY = 3f
    private var smoothCamZ = 8f
    private var camInitialized = false

    private var startTimeNs = System.nanoTime()
    private var lastFrameNs = System.nanoTime()
    var onTickFrame: ((dtSec: Float) -> Unit)? = null

    fun setMap(newMap: MapDefinition) {
        pendingMapDef = newMap
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        shader = ShaderProgram()
        characterRenderer = CharacterRenderer()
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        fireflyMesh = MeshBuilder(512).apply {
            addSphere(0f, 0f, 0f, 0.085f, 0xFFFFFF, segments = 6, rings = 4, gloss = 0f)
        }.build()
        rebuildMapMeshes(mapDef)
        startTimeNs = System.nanoTime()
        lastFrameNs = startTimeNs
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        surfaceAspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, currentFov, surfaceAspect, 0.2f, 145f)
    }

    private fun rebuildMapMeshes(map: MapDefinition) {
        val solidBuilder = MeshBuilder(24576)
        val waterBuilder = MeshBuilder(1024)
        for (box in map.boxes) {
            when {
                box.surface == SurfaceType.WATER -> {
                    waterBuilder.addBox(box.aabb, box.colorRgb, gloss = 0.92f)
                }
                box.id.startsWith("tree_canopy_") -> {
                    val cx = box.aabb.centerX
                    val cz = box.aabb.centerZ
                    val y0 = box.aabb.minY - 2.8f
                    solidBuilder.addOrganicTree(cx, y0, cz, 0x5D3A22, box.colorRgb)
                }
                box.surface == SurfaceType.GRASS && !box.solid && box.blocksSight -> {
                    // Render organic sculpted bush clusters!
                    solidBuilder.addOrganicBush(box.aabb.centerX, box.aabb.minY, box.aabb.centerZ, box.colorRgb)
                }
                else -> {
                    solidBuilder.addWorldBox(box)
                }
            }
        }
        worldMesh = solidBuilder.build()
        waterMesh = waterBuilder.build()

        // Build glowing architectural chandeliers / sconces at every map light location
        val fixtureBuilder = MeshBuilder(1024)
        for (l in map.lights.take(6)) {
            val lp = l.position
            // Brass hanging stem & warm lantern globe
            fixtureBuilder.addCylinder(lp.x, lp.y + 0.22f, lp.z, 0.04f, 0.04f, 0.65f, 0x9C7C38, segments = 8, gloss = 0.78f)
            fixtureBuilder.addCylinder(lp.x, lp.y + 0.14f, lp.z, 0.30f, 0.14f, 0.08f, 0xC6A24C, segments = 12, gloss = 0.85f)
            fixtureBuilder.addSphere(lp.x, lp.y, lp.z, 0.20f, l.colorRgb, segments = 10, rings = 8, gloss = 0.95f)
        }
        fixtureMesh = fixtureBuilder.build()
        skyDomeMesh = buildSkyDomeMesh(map.theme.skyTopRgb, map.theme.skyBottomRgb, map.theme.sunColorRgb, map.theme.sunDir)

        // Populate deterministic ambient 3D fireflies / floating dust motes across the map
        fireflies.clear()
        val spanX = (map.bounds.maxX - map.bounds.minX).coerceAtLeast(10f)
        val spanZ = (map.bounds.maxZ - map.bounds.minZ).coerceAtLeast(10f)
        val baseY = map.bounds.minY + 1.1f
        for (i in 0 until 28) {
            val h1 = ((i * 73 + 19) % 97) / 97f
            val h2 = ((i * 41 + 53) % 89) / 89f
            val h3 = ((i * 29 + 11) % 71) / 71f
            fireflies.add(
                FireflySeed(
                    x = map.bounds.minX + 2f + h1 * (spanX - 4f),
                    y = baseY + h3 * 6.8f,
                    z = map.bounds.minZ + 2f + h2 * (spanZ - 4f),
                    phase = i * 1.13f,
                    speed = 0.65f + (i % 5) * 0.16f,
                    amp = 0.35f + (i % 4) * 0.15f,
                    scale = 0.72f + (i % 3) * 0.28f,
                )
            )
        }
        camInitialized = false

        propMeshes.clear()
        for (spot in map.hidingSpots) {
            val door = spot.animatedDoorBox ?: continue
            val pivot = spot.doorPivot ?: Vec3(door.aabb.centerX, door.aabb.centerY, door.aabb.centerZ)
            val shifted = Aabb(
                door.aabb.minX - pivot.x, door.aabb.minY - pivot.y, door.aabb.minZ - pivot.z,
                door.aabb.maxX - pivot.x, door.aabb.maxY - pivot.y, door.aabb.maxZ - pivot.z,
            )
            propMeshes[spot.id] = buildDetailedPropMesh(spot.kind, shifted, door.colorRgb, door.gloss)
        }
        map.seekerWaitingDoor?.let { gate ->
            val door = gate.animatedDoorBox ?: return@let
            val pivot = gate.doorPivot ?: Vec3(door.aabb.centerX, door.aabb.centerY, door.aabb.centerZ)
            val shifted = Aabb(
                door.aabb.minX - pivot.x, door.aabb.minY - pivot.y, door.aabb.minZ - pivot.z,
                door.aabb.maxX - pivot.x, door.aabb.maxY - pivot.y, door.aabb.maxZ - pivot.z,
            )
            propMeshes[gate.id] = buildDetailedPropMesh(HidingKind.DOOR, shifted, door.colorRgb, door.gloss)
        }

        lightPosBuf.fill(0f)
        lightColorBuf.fill(0f)
        lightRadiusBuf.fill(1f)
        map.lights.take(4).forEachIndexed { idx, l ->
            lightPosBuf[idx * 3] = l.position.x
            lightPosBuf[idx * 3 + 1] = l.position.y
            lightPosBuf[idx * 3 + 2] = l.position.z
            lightColorBuf[idx * 3] = (((l.colorRgb shr 16) and 0xFF) / 255f) * l.intensity
            lightColorBuf[idx * 3 + 1] = (((l.colorRgb shr 8) and 0xFF) / 255f) * l.intensity
            lightColorBuf[idx * 3 + 2] = ((l.colorRgb and 0xFF) / 255f) * l.intensity
            lightRadiusBuf[idx] = l.radius
        }
    }

    /** Crafts realistic multi-part doors, pleated velvet curtains, and library bookcases */
    private fun buildDetailedPropMesh(kind: HidingKind, b: Aabb, rgb: Int, gloss: Float): MeshData =
        MeshBuilder(1024).apply {
            val trim = MeshBuilder.brighten(rgb, 0.76f)
            val brass = 0xE1BE65
            when (kind) {
                HidingKind.SECRET_BOOKCASE -> {
                    // Rich bookcase frame with recessed shelf backing and varied colorful book rows
                    addBox(b, rgb, gloss)
                    val bookPalette = intArrayOf(0x8E2F3D, 0x2F5475, 0x3D6E48, 0xB38B3F, 0x5A3D6B, 0xA85832)
                    val shelves = 4
                    val shelfH = b.sizeY / (shelves + 0.4f)
                    for (row in 0 until shelves) {
                        val sy0 = b.minY + 0.16f + row * shelfH
                        val sy1 = sy0 + shelfH * 0.62f
                        // Shelf ledge
                        addBox(Aabb(b.minX + 0.05f, sy0 - 0.05f, b.minZ - 0.03f, b.maxX - 0.05f, sy0, b.maxZ + 0.03f), trim, 0.25f)
                        // Books protruding slightly on both faces so they read crisply
                        val bookCount = 6
                        val bw = (b.sizeX - 0.18f) / bookCount
                        for (bi in 0 until bookCount) {
                            val bx0 = b.minX + 0.09f + bi * bw
                            val col = bookPalette[(row * 3 + bi) % bookPalette.size]
                            val bh = sy1 - ((bi * 7 + row * 3) % 3) * 0.04f
                            addBox(Aabb(bx0 + 0.02f, sy0, b.minZ - 0.04f, bx0 + bw - 0.02f, bh, b.maxZ + 0.04f), col, 0.18f)
                        }
                    }
                }
                HidingKind.CURTAIN -> {
                    // Sculpted pleated velvet folds
                    val pleats = 6
                    val pw = b.sizeX / pleats
                    for (i in 0 until pleats) {
                        val px0 = b.minX + i * pw
                        val depthOffset = if (i % 2 == 0) 0.05f else -0.02f
                        val pleatColor = if (i % 2 == 0) MeshBuilder.brighten(rgb, 1.08f) else trim
                        addBox(Aabb(px0, b.minY, b.minZ + depthOffset, px0 + pw * 0.96f, b.maxY, b.maxZ + depthOffset), pleatColor, 0.12f)
                    }
                }
                HidingKind.WARDROBE, HidingKind.CABINET, HidingKind.DOOR -> {
                    addBox(b, rgb, gloss)
                    // Raised decorative trim panels
                    val mx = b.centerX
                    val my = b.centerY
                    addBox(Aabb(b.minX + 0.12f, my + 0.08f, b.minZ - 0.025f, mx - 0.08f, b.maxY - 0.14f, b.maxZ + 0.025f), trim, gloss + 0.05f)
                    addBox(Aabb(mx + 0.08f, my + 0.08f, b.minZ - 0.025f, b.maxX - 0.12f, b.maxY - 0.14f, b.maxZ + 0.025f), trim, gloss + 0.05f)
                    addBox(Aabb(b.minX + 0.12f, b.minY + 0.14f, b.minZ - 0.025f, mx - 0.08f, my - 0.08f, b.maxZ + 0.025f), trim, gloss + 0.05f)
                    addBox(Aabb(mx + 0.08f, b.minY + 0.14f, b.minZ - 0.025f, b.maxX - 0.12f, my - 0.08f, b.maxZ + 0.025f), trim, gloss + 0.05f)
                    // Metallic brass doorknob
                    addSphere(b.maxX - 0.16f, b.centerY - 0.06f, b.maxZ + 0.055f, 0.052f, brass, segments = 8, rings = 6, gloss = 0.85f)
                    addSphere(b.maxX - 0.16f, b.centerY - 0.06f, b.minZ - 0.055f, 0.052f, brass, segments = 8, rings = 6, gloss = 0.85f)
                }
                else -> addBox(b, rgb, gloss)
            }
        }.build()

    /** Builds a smooth inverted sky dome blending horizon to zenith plus a subtle solar glow halo */
    private fun buildSkyDomeMesh(topRgb: Int, bottomRgb: Int, sunRgb: Int, sunDir: Vec3): MeshData {
        val builder = MeshBuilder(4096)
        val radius = 108f
        val segs = 20
        val rings = 8
        val tr = ((topRgb shr 16) and 0xFF) / 255f
        val tg = ((topRgb shr 8) and 0xFF) / 255f
        val tb = (topRgb and 0xFF) / 255f
        val br = ((bottomRgb shr 16) and 0xFF) / 255f
        val bg = ((bottomRgb shr 8) and 0xFF) / 255f
        val bb = (bottomRgb and 0xFF) / 255f
        val sr = ((sunRgb shr 16) and 0xFF) / 255f
        val sg = ((sunRgb shr 8) and 0xFF) / 255f
        val sb = (sunRgb and 0xFF) / 255f
        val sLen = kotlin.math.sqrt(sunDir.x * sunDir.x + sunDir.y * sunDir.y + sunDir.z * sunDir.z).coerceAtLeast(0.001f)
        val sx = sunDir.x / sLen; val sy = sunDir.y / sLen; val sz = sunDir.z / sLen

        fun skyVertex(px: Float, py: Float, pz: Float) {
            val h = py.coerceIn(0f, 1f)
            val grad = h * h * (3f - 2f * h)
            val sunDot = (px * sx + py * sy + pz * sz).coerceIn(0f, 1f)
            val halo = sunDot * sunDot * sunDot * sunDot * 0.42f
            val r = (br + (tr - br) * grad + sr * halo).coerceIn(0f, 1f)
            val g = (bg + (tg - bg) * grad + sg * halo).coerceIn(0f, 1f)
            val b = (bb + (tb - bb) * grad + sb * halo).coerceIn(0f, 1f)
            builder.vertex(px * radius, py * radius, pz * radius, 0f, 1f, 0f, r, g, b, 0f)
        }

        for (iy in 0 until rings) {
            val phi0 = -0.30f + (PI.toFloat() * 0.5f + 0.30f) * (iy.toFloat() / rings)
            val phi1 = -0.30f + (PI.toFloat() * 0.5f + 0.30f) * ((iy + 1).toFloat() / rings)
            val cp0 = cos(phi0); val sp0 = sin(phi0)
            val cp1 = cos(phi1); val sp1 = sin(phi1)
            for (ix in 0 until segs) {
                val t0 = 2f * PI.toFloat() * (ix.toFloat() / segs)
                val t1 = 2f * PI.toFloat() * ((ix + 1).toFloat() / segs)
                val p0x = cp0 * cos(t0); val p0y = sp0; val p0z = cp0 * sin(t0)
                val p1x = cp0 * cos(t1); val p1y = sp0; val p1z = cp0 * sin(t1)
                val p2x = cp1 * cos(t1); val p2y = sp1; val p2z = cp1 * sin(t1)
                val p3x = cp1 * cos(t0); val p3y = sp1; val p3z = cp1 * sin(t0)
                skyVertex(p0x, p0y, p0z); skyVertex(p2x, p2y, p2z); skyVertex(p1x, p1y, p1z)
                skyVertex(p0x, p0y, p0z); skyVertex(p3x, p3y, p3z); skyVertex(p2x, p2y, p2z)
            }
        }
        return builder.build()
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dtSec = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs
        val timeSec = (nowNs - startTimeNs) / 1_000_000_000f

        pendingMapDef?.let {
            mapDef = it
            rebuildMapMeshes(it)
            pendingMapDef = null
        }

        onTickFrame?.invoke(dtSec)

        val theme = mapDef.theme
        GLES20.glClearColor(
            ((theme.skyTopRgb shr 16) and 0xFF) / 255f,
            ((theme.skyTopRgb shr 8) and 0xFF) / 255f,
            (theme.skyTopRgb and 0xFF) / 255f,
            1f,
        )
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val s = frameState
        // Dynamic sprint FOV kick for thrilling speed feel!
        val targetFov = when {
            s.localIsHidden -> 52f
            s.localAnim == AnimState.RUN -> 64f
            s.localAnim == AnimState.CROUCH -> 53f
            else -> 57f
        }
        currentFov += (targetFov - currentFov) * (dtSec * 7.5f).coerceAtMost(1f)
        Matrix.perspectiveM(projMatrix, 0, currentFov, surfaceAspect, 0.18f, 145f)

        val yawRad = s.camYawDeg * PI.toFloat() / 180f
        val pitchRad = s.camPitchDeg.coerceIn(-25f, 60f) * PI.toFloat() / 180f

        val camX: Float
        val camY: Float
        val camZ: Float
        val lookX: Float
        val lookY: Float
        val lookZ: Float

        if (s.localIsHidden && !s.localIsCaught) {
            // First-person stealth PEEK from inside the hiding object looking outward!
            val eyeX = s.localX
            val eyeY = s.localY + 1.28f
            val eyeZ = s.localZ
            val forwardX = -sin(yawRad) * cos(pitchRad)
            val forwardY = -sin(pitchRad) * 0.6f
            val forwardZ = -cos(yawRad) * cos(pitchRad)
            camX = eyeX + forwardX * 0.25f
            camY = eyeY
            camZ = eyeZ + forwardZ * 0.25f
            lookX = eyeX + forwardX * 5.0f
            lookY = eyeY + forwardY * 5.0f
            lookZ = eyeZ + forwardZ * 5.0f
            smoothCamX = camX; smoothCamY = camY; smoothCamZ = camZ
            camInitialized = true
        } else {
            val bob = if (s.localAnim == AnimState.RUN) sin(timeSec * 12f) * 0.06f
            else if (s.localAnim == AnimState.WALK) sin(timeSec * 8f) * 0.03f
            else 0f
            val focus = s.spectatorTarget ?: Vec3(
                s.localX,
                s.localY + (if (s.localAnim == AnimState.CROUCH) 1.15f else 1.52f) + bob,
                s.localZ
            )
            val desiredDist = if (s.localIsCaught) 6.2f else s.camDistance
            val camDx = sin(yawRad) * cos(pitchRad) * desiredDist
            val camDy = sin(pitchRad) * desiredDist + 0.35f
            val camDz = cos(yawRad) * cos(pitchRad) * desiredDist

            var hitT = 1f
            for (box in mapDef.boxes) {
                if (!box.solid || box.surface == SurfaceType.WATER) continue
                val t = box.aabb.intersectSegment(focus.x, focus.y, focus.z, camDx, camDy, camDz)
                if (t != null && t > 0.08f && t < hitT) {
                    hitT = (t - 0.14f).coerceAtLeast(0.18f)
                }
            }
            val targetCamX = focus.x + camDx * hitT
            val targetCamY = (focus.y + camDy * hitT).coerceAtLeast(mapDef.bounds.minY + 0.55f)
            val targetCamZ = focus.z + camDz * hitT
            if (!camInitialized) {
                smoothCamX = targetCamX; smoothCamY = targetCamY; smoothCamZ = targetCamZ
                camInitialized = true
            } else {
                val lerp = (dtSec * 14f).coerceAtMost(1f)
                smoothCamX += (targetCamX - smoothCamX) * lerp
                smoothCamY += (targetCamY - smoothCamY) * lerp
                smoothCamZ += (targetCamZ - smoothCamZ) * lerp
            }
            camX = smoothCamX; camY = smoothCamY; camZ = smoothCamZ
            lookX = focus.x; lookY = focus.y; lookZ = focus.z
        }

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(shader.programId)
        GLES20.glUniform3f(shader.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(shader.uSunDir, theme.sunDir.x, theme.sunDir.y, theme.sunDir.z)
        GLES20.glUniform3f(
            shader.uSunColor,
            ((theme.sunColorRgb shr 16) and 0xFF) / 255f,
            ((theme.sunColorRgb shr 8) and 0xFF) / 255f,
            (theme.sunColorRgb and 0xFF) / 255f,
        )
        GLES20.glUniform3f(
            shader.uAmbientSky,
            ((theme.ambientSkyRgb shr 16) and 0xFF) / 255f,
            ((theme.ambientSkyRgb shr 8) and 0xFF) / 255f,
            (theme.ambientSkyRgb and 0xFF) / 255f,
        )
        GLES20.glUniform3f(
            shader.uAmbientGround,
            ((theme.ambientGroundRgb shr 16) and 0xFF) / 255f,
            ((theme.ambientGroundRgb shr 8) and 0xFF) / 255f,
            (theme.ambientGroundRgb and 0xFF) / 255f,
        )
        GLES20.glUniform3f(
            shader.uFogColor,
            ((theme.fogColorRgb shr 16) and 0xFF) / 255f,
            ((theme.fogColorRgb shr 8) and 0xFF) / 255f,
            (theme.fogColorRgb and 0xFF) / 255f,
        )
        GLES20.glUniform1f(shader.uFogDensity, theme.fogDensity)
        GLES20.glUniform1f(shader.uUseTint, 0f)
        GLES20.glUniform1f(shader.uAlpha, 1f)
        GLES20.glUniform1f(shader.uTime, timeSec)
        GLES20.glUniform1f(shader.uIsWater, 0f)
        GLES20.glUniform1f(shader.uUnlit, 0f)
        GLES20.glUniform1f(
            shader.uQuality,
            when (s.graphicsQuality) {
                GraphicsQuality.LOW -> 0f
                GraphicsQuality.MEDIUM -> 1f
                GraphicsQuality.HIGH -> 2f
            }
        )
        GLES20.glUniform3fv(shader.uLightPos, 4, lightPosBuf, 0)
        GLES20.glUniform3fv(shader.uLightColor, 4, lightColorBuf, 0)
        GLES20.glUniform1fv(shader.uLightRadius, 4, lightRadiusBuf, 0)

        // Draw radiant horizon-to-zenith gradient sky dome centered on camera
        GLES20.glDepthMask(false)
        GLES20.glUniform1f(shader.uUnlit, 1f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camX, camY - 2f, camZ)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        shader.bindMesh(skyDomeMesh)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, skyDomeMesh.vertexCount)
        GLES20.glUniform1f(shader.uUnlit, 0f)
        GLES20.glDepthMask(true)

        // Draw static world geometry
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        shader.bindMesh(worldMesh)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, worldMesh.vertexCount)

        // Draw glowing warm chandeliers / lanterns
        if (fixtureMesh.vertexCount > 0) {
            shader.bindMesh(fixtureMesh)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, fixtureMesh.vertexCount)
        }

        // Draw detailed animated hiding doors, curtains, secret bookcases
        for (spot in mapDef.hidingSpots) {
            drawDynamicProp(spot, s.propStates[spot.id], timeSec)
        }
        mapDef.seekerWaitingDoor?.let { gate ->
            val gateOpen = if (s.phase == RoomPhase.SEEKING || s.phase == RoomPhase.RESULTS) 1f else 0f
            drawDynamicProp(gate, PropAnimState(openProgress = gateOpen), timeSec)
        }

        // Draw local player character (hidden from own first-person peek camera!)
        if (!s.localIsCaught && !s.localIsHidden) {
            characterRenderer.drawCharacter(
                shader = shader,
                vpMatrix = vpMatrix,
                x = s.localX,
                y = s.localY,
                z = s.localZ,
                yawDeg = s.localYawDeg,
                colorRgb = s.localColorRgb,
                anim = s.localAnim,
                timeSec = timeSec,
                isSeeker = s.localIsSeeker,
                alpha = 1f,
            )
        }

        // Draw remote players — STRICT fairness
        for (rp in s.remotePlayers) {
            if (rp.isCaught) continue
            if (s.localIsSeeker && s.phase == RoomPhase.HIDING && !rp.isSeeker) continue
            if (rp.isHidden && s.localIsSeeker) continue
            characterRenderer.drawCharacter(
                shader = shader,
                vpMatrix = vpMatrix,
                x = rp.x,
                y = rp.y,
                z = rp.z,
                yawDeg = rp.yawDeg,
                colorRgb = rp.colorRgb,
                anim = rp.anim,
                timeSec = timeSec,
                isSeeker = rp.isSeeker,
                accessoryIndex = rp.accessoryIndex,
                alpha = if (rp.isHidden) 0.45f else 1f,
            )
        }

        // Draw translucent animated water surface last
        if (waterMesh.vertexCount > 0) {
            GLES20.glUniform1f(shader.uUseTint, 0f)
            GLES20.glUniform1f(shader.uIsWater, 1f)
            GLES20.glUniform1f(shader.uAlpha, 0.72f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
            shader.bindMesh(waterMesh)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, waterMesh.vertexCount)
            GLES20.glUniform1f(shader.uIsWater, 0f)
            GLES20.glUniform1f(shader.uAlpha, 1f)
        }

        // Draw gently drifting atmospheric 3D fireflies / floating dust motes (Medium & High quality)
        if (s.graphicsQuality != GraphicsQuality.LOW && fireflies.isNotEmpty()) {
            val moteRgb = mapDef.lights.firstOrNull()?.colorRgb ?: 0xFFE699
            val mr = (((moteRgb shr 16) and 0xFF) / 255f * 0.7f + 0.3f).coerceIn(0f, 1f)
            val mg = (((moteRgb shr 8) and 0xFF) / 255f * 0.7f + 0.3f).coerceIn(0f, 1f)
            val mb = ((moteRgb and 0xFF) / 255f * 0.55f + 0.32f).coerceIn(0f, 1f)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(shader.uUnlit, 1f)
            GLES20.glUniform1f(shader.uUseTint, 1f)
            GLES20.glUniform3f(shader.uTintColor, mr, mg, mb)
            shader.bindMesh(fireflyMesh)
            for (f in fireflies) {
                val fx = f.x + sin(timeSec * f.speed + f.phase) * f.amp
                val fy = f.y + sin(timeSec * f.speed * 0.75f + f.phase * 1.4f) * (f.amp * 0.65f)
                val fz = f.z + cos(timeSec * f.speed * 0.85f + f.phase * 0.9f) * f.amp
                val pulse = 0.36f + 0.44f * ((sin(timeSec * (f.speed * 2.1f) + f.phase) * 0.5f) + 0.5f)
                GLES20.glUniform1f(shader.uAlpha, pulse)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, fx, fy, fz)
                val sc = f.scale * (0.8f + pulse * 0.45f)
                Matrix.scaleM(modelMatrix, 0, sc, sc, sc)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
                GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, fireflyMesh.vertexCount)
            }
            GLES20.glUniform1f(shader.uUnlit, 0f)
            GLES20.glUniform1f(shader.uUseTint, 0f)
            GLES20.glUniform1f(shader.uAlpha, 1f)
            GLES20.glDepthMask(true)
        }
    }

    private fun drawDynamicProp(spot: HidingSpotDef, anim: PropAnimState?, timeSec: Float) {
        val mesh = propMeshes[spot.id] ?: return
        val door = spot.animatedDoorBox ?: return
        val pivot = spot.doorPivot ?: Vec3(door.aabb.centerX, door.aabb.centerY, door.aabb.centerZ)
        val open = anim?.openProgress ?: 0f
        val rustle = anim?.rustleAmount ?: 0f
        val sway = sin(timeSec * 5.2f + (anim?.swayPhase ?: 0f)) * rustle * 7.5f

        Matrix.setIdentityM(modelMatrix, 0)
        val slide = spot.doorSlideOffset
        if (slide != null) {
            Matrix.translateM(modelMatrix, 0, pivot.x + slide.x * open, pivot.y + slide.y * open, pivot.z + slide.z * open)
        } else {
            Matrix.translateM(modelMatrix, 0, pivot.x, pivot.y, pivot.z)
        }
        val rotY = open * spot.doorSwingDegrees + sway
        if (rotY != 0f) {
            Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        }
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(shader.uUseTint, 0f)
        GLES20.glUniform1f(shader.uAlpha, door.alpha)
        shader.bindMesh(mesh)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES20.glUniform1f(shader.uAlpha, 1f)
    }
}

/**
 * Premium rotating 3D character showcase turntable with glowing pedestal ring & studio 3-point lighting!
 */
class CharacterPreviewRenderer : GLSurfaceView.Renderer {
    @Volatile var colorIndex: Int = 0
    @Volatile var previewAnim: AnimState = AnimState.IDLE
    private lateinit var shader: ShaderProgram
    private lateinit var characterRenderer: CharacterRenderer
    private lateinit var pedestalMesh: MeshData
    private lateinit var pedestalRing: MeshData
    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val idMat = FloatArray(16)
    private val mvp = FloatArray(16)
    private var startNs = System.nanoTime()

    private val studioLightPos = floatArrayOf(
        2.2f, 2.8f, 2.6f,
        -2.5f, 1.8f, -1.6f,
        0f, 3.2f, -2.5f,
        0f, 0.2f, 2.8f,
    )
    private val studioLightColor = floatArrayOf(
        1.0f, 0.88f, 0.72f,
        0.45f, 0.78f, 1.0f,
        0.95f, 0.65f, 1.0f,
        0.35f, 0.85f, 0.90f,
    )
    private val studioLightRad = floatArrayOf(9f, 9f, 9f, 8f)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        shader = ShaderProgram()
        characterRenderer = CharacterRenderer()
        pedestalMesh = MeshBuilder(1024).apply {
            addCylinder(0f, -0.22f, 0f, 1.08f, 0.96f, 0.22f, 0x162038, segments = 28, gloss = 0.65f)
            addCylinder(0f, -0.28f, 0f, 1.24f, 1.10f, 0.08f, 0x0D1426, segments = 28, gloss = 0.45f)
        }.build()
        pedestalRing = MeshBuilder(512).apply {
            addRing(0f, 0.008f, 0f, 0.88f, 0.95f, 0x00D1E0, segments = 32)
        }.build()
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        startNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(proj, 0, 40f, aspect, 0.2f, 20f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val t = (System.nanoTime() - startNs) / 1_000_000_000f
        GLES20.glClearColor(0.055f, 0.08f, 0.155f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        Matrix.setLookAtM(view, 0, 0f, 1.48f, 3.85f, 0f, 0.86f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        GLES20.glUseProgram(shader.programId)
        GLES20.glUniform3f(shader.uCameraPos, 0f, 1.48f, 3.85f)
        GLES20.glUniform3f(shader.uSunDir, 0.55f, 0.85f, 0.65f)
        GLES20.glUniform3f(shader.uSunColor, 1f, 0.96f, 0.90f)
        GLES20.glUniform3f(shader.uAmbientSky, 0.60f, 0.72f, 1.0f)
        GLES20.glUniform3f(shader.uAmbientGround, 0.24f, 0.20f, 0.30f)
        GLES20.glUniform3f(shader.uFogColor, 0.055f, 0.08f, 0.155f)
        GLES20.glUniform1f(shader.uFogDensity, 0.01f)
        GLES20.glUniform1f(shader.uQuality, 2f)
        GLES20.glUniform1f(shader.uTime, t)
        GLES20.glUniform1f(shader.uIsWater, 0f)
        GLES20.glUniform1f(shader.uUnlit, 0f)
        GLES20.glUniform1f(shader.uUseTint, 0f)
        GLES20.glUniform1f(shader.uAlpha, 1f)
        GLES20.glUniform3fv(shader.uLightPos, 4, studioLightPos, 0)
        GLES20.glUniform3fv(shader.uLightColor, 4, studioLightColor, 0)
        GLES20.glUniform1fv(shader.uLightRadius, 4, studioLightRad, 0)

        // Draw glossy turntable pedestal + glowing accent ring matching player's color
        Matrix.setIdentityM(idMat, 0)
        Matrix.multiplyMM(mvp, 0, vp, 0, idMat, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, idMat, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvp, 0)
        shader.bindMesh(pedestalMesh)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, pedestalMesh.vertexCount)

        val rgb = CharacterRenderer.resolvedColorRgb(colorIndex, 0)
        GLES20.glUniform1f(shader.uUseTint, 1f)
        GLES20.glUniform3f(
            shader.uTintColor,
            ((rgb shr 16) and 0xFF) / 255f,
            ((rgb shr 8) and 0xFF) / 255f,
            (rgb and 0xFF) / 255f,
        )
        GLES20.glUniform1f(shader.uAlpha, 0.88f)
        shader.bindMesh(pedestalRing)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, pedestalRing.vertexCount)
        GLES20.glUniform1f(shader.uUseTint, 0f)
        GLES20.glUniform1f(shader.uAlpha, 1f)

        characterRenderer.drawCharacter(
            shader = shader,
            vpMatrix = vp,
            x = 0f,
            y = 0f,
            z = 0f,
            yawDeg = sin(t * 0.7f) * 38f + t * 28f,
            colorRgb = rgb,
            anim = previewAnim,
            timeSec = t,
            isSeeker = false,
        )
    }
}
