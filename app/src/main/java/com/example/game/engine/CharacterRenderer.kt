package com.example.game.engine

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.game.model.Aabb
import com.example.game.model.AnimState
import kotlin.math.abs
import kotlin.math.sin

/**
 * High-end stylized 3D mobile game character renderer.
 * Features a smooth sculpted ellipsoid head, expressive glossy eyes with catchlights,
 * sporty hoodie collar, explorer backpack with accent light, rounded arms with gloves,
 * sculpted legs with white-soled sneakers, grounded shadow, and 8 fluid animations.
 */
class CharacterRenderer {
    // Smooth high-segment head
    private val headMesh: MeshData = MeshBuilder(2048).apply {
        addEllipsoid(0f, 0f, 0f, 0.305f, 0.285f, 0.295f, 0xFFFFFF, segments = 16, rings = 10, gloss = 0.34f)
    }.build()

    // Expressive face details (never tinted)
    private val faceMesh: MeshData = MeshBuilder(2048).apply {
        // Soft recessed eye sockets / whites
        addEllipsoid(-0.105f, 0.042f, 0.258f, 0.056f, 0.068f, 0.032f, 0xFAFAFC, segments = 10, rings = 7, gloss = 0.65f)
        addEllipsoid(0.105f, 0.042f, 0.258f, 0.056f, 0.068f, 0.032f, 0xFAFAFC, segments = 10, rings = 7, gloss = 0.65f)
        // Dark pupils
        addEllipsoid(-0.102f, 0.038f, 0.286f, 0.032f, 0.040f, 0.020f, 0x131722, segments = 10, rings = 6, gloss = 0.92f)
        addEllipsoid(0.102f, 0.038f, 0.286f, 0.032f, 0.040f, 0.020f, 0x131722, segments = 10, rings = 6, gloss = 0.92f)
        // Bright specular catchlight glints in eyes for lively personality
        addSphere(-0.114f, 0.056f, 0.302f, 0.012f, 0xFFFFFF, segments = 6, rings = 5, gloss = 1.0f)
        addSphere(0.090f, 0.056f, 0.302f, 0.012f, 0xFFFFFF, segments = 6, rings = 5, gloss = 1.0f)
        // Subtle rosy cheeks
        addEllipsoid(-0.165f, -0.030f, 0.238f, 0.036f, 0.020f, 0.018f, 0xFF8C9E, segments = 8, rings = 5, gloss = 0.1f)
        addEllipsoid(0.165f, -0.030f, 0.238f, 0.036f, 0.020f, 0.018f, 0xFF8C9E, segments = 8, rings = 5, gloss = 0.1f)
        // Friendly subtle eyebrows
        addBox(Aabb(-0.145f, 0.125f, 0.258f, -0.068f, 0.145f, 0.282f), 0x222638, gloss = 0.1f)
        addBox(Aabb(0.068f, 0.125f, 0.258f, 0.145f, 0.145f, 0.282f), 0x222638, gloss = 0.1f)
        // Cheerful curved smile (3-segment arc)
        addBox(Aabb(-0.065f, -0.072f, 0.264f, -0.025f, -0.052f, 0.288f), 0x23273A, gloss = 0.12f)
        addBox(Aabb(-0.030f, -0.084f, 0.268f, 0.030f, -0.064f, 0.292f), 0x23273A, gloss = 0.12f)
        addBox(Aabb(0.025f, -0.072f, 0.264f, 0.065f, -0.052f, 0.288f), 0x23273A, gloss = 0.12f)
    }.build()

    // Smooth tapered capsule torso + hoodie collar
    private val torsoMesh: MeshData = MeshBuilder(2048).apply {
        addCylinder(0f, -0.32f, 0f, 0.22f, 0.255f, 0.56f, 0xFFFFFF, segments = 16, gloss = 0.28f)
        addEllipsoid(0f, 0.24f, 0f, 0.255f, 0.16f, 0.23f, 0xFFFFFF, segments = 14, rings = 7, gloss = 0.28f)
        addEllipsoid(0f, -0.32f, 0f, 0.225f, 0.15f, 0.205f, 0xFFFFFF, segments = 14, rings = 7, gloss = 0.24f)
    }.build()

    // Crisp white/dark gear accents: chest belt, collar ring, explorer backpack
    private val torsoGearMesh: MeshData = MeshBuilder(2048).apply {
        // Hoodie collar rim
        addCylinder(0f, 0.285f, 0f, 0.22f, 0.205f, 0.075f, 0xECEFF6, segments = 16, gloss = 0.22f)
        // Utility waist belt + golden buckle
        addCylinder(0f, -0.24f, 0f, 0.236f, 0.236f, 0.065f, 0x1E263B, segments = 16, gloss = 0.45f)
        addBox(Aabb(-0.055f, -0.245f, 0.215f, 0.055f, -0.17f, 0.258f), 0xF5C451, gloss = 0.85f)
        // Compact explorer backpack on -Z back
        addBox(Aabb(-0.175f, -0.16f, -0.34f, 0.175f, 0.18f, -0.18f), 0x222C42, gloss = 0.35f)
        addBox(Aabb(-0.155f, 0.10f, -0.355f, 0.155f, 0.15f, -0.325f), 0x18D1E6, gloss = 0.72f)
        addEllipsoid(0f, -0.10f, -0.34f, 0.10f, 0.06f, 0.03f, 0x354361, segments = 8, rings = 5, gloss = 0.35f)
    }.build()

    // Sleek arm mesh + rounded hand mitten
    private val armMesh: MeshData = MeshBuilder(1024).apply {
        addCylinder(0f, -0.30f, 0f, 0.068f, 0.082f, 0.32f, 0xFFFFFF, segments = 10, gloss = 0.22f)
        addSphere(0f, 0.02f, 0f, 0.084f, 0xFFFFFF, segments = 10, rings = 6, gloss = 0.22f)
    }.build()
    private val handMesh: MeshData = MeshBuilder(512).apply {
        addSphere(0f, -0.33f, 0f, 0.072f, 0xF4F6FA, segments = 10, rings = 6, gloss = 0.32f)
    }.build()

    // Sleek leg + stylish white-soled sneaker!
    private val legMesh: MeshData = MeshBuilder(1024).apply {
        addCylinder(0f, -0.32f, 0f, 0.074f, 0.090f, 0.34f, 0xFFFFFF, segments = 10, gloss = 0.20f)
    }.build()
    private val shoeMesh: MeshData = MeshBuilder(1024).apply {
        addEllipsoid(0f, -0.355f, 0.045f, 0.092f, 0.068f, 0.132f, 0x202A3E, segments = 10, rings = 6, gloss = 0.40f)
        addBox(Aabb(-0.088f, -0.415f, -0.075f, 0.088f, -0.375f, 0.162f), 0xF4F6FA, gloss = 0.30f)
    }.build()

    // Soft layered ground shadow disc
    private val shadowCore: MeshData = MeshBuilder(256).apply {
        addDisc(0f, 0.022f, 0f, 0.34f, 0x050811, segments = 18)
    }.build()
    private val shadowOuter: MeshData = MeshBuilder(256).apply {
        addDisc(0f, 0.018f, 0f, 0.50f, 0x050811, segments = 20)
    }.build()

    // Seeker glowing ground ring & detailed golden crown
    private val seekerHaloMesh: MeshData = MeshBuilder(512).apply {
        addRing(0f, 0.036f, 0f, 0.50f, 0.64f, 0xFF4252, segments = 24)
    }.build()

    private val crownMesh: MeshData = MeshBuilder(1024).apply {
        addCylinder(0f, 0f, 0f, 0.185f, 0.175f, 0.105f, 0xFFD24D, segments = 12, gloss = 0.85f)
        addCone(-0.12f, 0.09f, 0f, 0.052f, 0.115f, 0xFFD24D, segments = 6, gloss = 0.85f)
        addCone(0f, 0.09f, 0.12f, 0.052f, 0.145f, 0xFFE680, segments = 6, gloss = 0.90f)
        addCone(0.12f, 0.09f, 0f, 0.052f, 0.115f, 0xFFD24D, segments = 6, gloss = 0.85f)
        addCone(0f, 0.09f, -0.12f, 0.052f, 0.115f, 0xFFD24D, segments = 6, gloss = 0.85f)
        addSphere(0f, 0.055f, 0.18f, 0.028f, 0xFF4A5E, segments = 8, rings = 6, gloss = 0.95f)
    }.build()

    private val capMesh: MeshData = MeshBuilder(512).apply {
        addEllipsoid(0f, 0.04f, 0f, 0.255f, 0.115f, 0.255f, 0xFFFFFF, segments = 12, rings = 6, gloss = 0.35f)
        addBox(Aabb(-0.195f, -0.01f, 0.14f, 0.195f, 0.028f, 0.37f), 0xFFFFFF, gloss = 0.38f)
    }.build()

    private val model = FloatArray(16)
    private val part = FloatArray(16)
    private val mvp = FloatArray(16)

    fun drawCharacter(
        shader: ShaderProgram,
        vpMatrix: FloatArray,
        x: Float,
        y: Float,
        z: Float,
        yawDeg: Float,
        colorRgb: Int,
        anim: AnimState,
        timeSec: Float,
        isSeeker: Boolean,
        accessoryIndex: Int = 0,
        alpha: Float = 1f,
    ) {
        val baseR = ((colorRgb shr 16) and 0xFF) / 255f
        val baseG = ((colorRgb shr 8) and 0xFF) / 255f
        val baseB = (colorRgb and 0xFF) / 255f

        val speedMult = when (anim) {
            AnimState.WALK -> 7.2f
            AnimState.RUN -> 12.6f
            AnimState.VICTORY -> 9.2f
            AnimState.IDLE -> 2.3f
            else -> 3.2f
        }
        val phase = timeSec * speedMult
        val swing = when (anim) {
            AnimState.WALK -> 34f * sin(phase)
            AnimState.RUN -> 58f * sin(phase)
            AnimState.JUMP -> -28f
            AnimState.VICTORY -> 142f + 22f * sin(phase)
            AnimState.CAUGHT -> 40f
            else -> 4.5f * sin(phase)
        }
        val bobY = when (anim) {
            AnimState.WALK -> abs(sin(phase)) * 0.085f
            AnimState.RUN -> abs(sin(phase)) * 0.145f
            AnimState.VICTORY -> abs(sin(phase)) * 0.28f
            AnimState.IDLE -> sin(phase) * 0.028f
            AnimState.CROUCH -> -0.32f
            AnimState.HIDE -> -0.38f
            AnimState.CAUGHT -> -0.22f
            AnimState.JUMP -> 0.08f
        }
        val squashY = when (anim) {
            AnimState.CROUCH, AnimState.HIDE -> 0.78f
            AnimState.IDLE -> 1f + sin(phase) * 0.015f
            else -> 1f
        }
        val tiltX = when (anim) {
            AnimState.RUN -> 11f
            AnimState.CROUCH -> 15f
            AnimState.CAUGHT -> -22f
            AnimState.WALK -> 3.5f
            else -> 0f
        }

        // Soft layered contact shadow + Seeker halo ring
        GLES20.glUniform1f(shader.uUseTint, 0f)
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.multiplyMM(mvp, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, model, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvp, 0)

        GLES20.glUniform1f(shader.uAlpha, 0.18f)
        shader.bindMesh(shadowOuter)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, shadowOuter.vertexCount)
        GLES20.glUniform1f(shader.uAlpha, 0.34f)
        shader.bindMesh(shadowCore)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, shadowCore.vertexCount)
        if (isSeeker) {
            GLES20.glUniform1f(shader.uAlpha, 0.78f)
            shader.bindMesh(seekerHaloMesh)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, seekerHaloMesh.vertexCount)
        }

        // Character root transform
        GLES20.glUniform1f(shader.uAlpha, alpha)
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y + 0.80f + bobY, z)
        Matrix.rotateM(model, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(model, 0, tiltX, 1f, 0f, 0f)
        Matrix.scaleM(model, 0, 1f, squashY, 1f)

        // Torso
        GLES20.glUniform1f(shader.uUseTint, 1f)
        GLES20.glUniform3f(shader.uTintColor, baseR, baseG, baseB)
        drawPart(shader, vpMatrix, model, torsoMesh, 0f, 0f, 0f, 0f, 0f)

        // Untinted gear (collar, belt, buckle, explorer backpack)
        GLES20.glUniform1f(shader.uUseTint, 0f)
        drawPart(shader, vpMatrix, model, torsoGearMesh, 0f, 0f, 0f, 0f, 0f)

        // Darker shade for limbs to emphasize silhouette
        GLES20.glUniform1f(shader.uUseTint, 1f)
        GLES20.glUniform3f(shader.uTintColor, baseR * 0.82f, baseG * 0.82f, baseB * 0.82f)
        drawPart(shader, vpMatrix, model, legMesh, -0.125f, -0.34f, 0f, swing, 0f)
        drawPart(shader, vpMatrix, model, legMesh, 0.125f, -0.34f, 0f, -swing, 0f)

        val armZ = if (anim == AnimState.VICTORY) 24f else 11f
        drawPart(shader, vpMatrix, model, armMesh, -0.315f, 0.19f, 0f, -swing * 0.9f, -armZ)
        drawPart(shader, vpMatrix, model, armMesh, 0.315f, 0.19f, 0f, swing * 0.9f, armZ)

        // Untinted crisp sneakers & rounded gloves
        GLES20.glUniform1f(shader.uUseTint, 0f)
        drawPart(shader, vpMatrix, model, shoeMesh, -0.125f, -0.34f, 0f, swing, 0f)
        drawPart(shader, vpMatrix, model, shoeMesh, 0.125f, -0.34f, 0f, -swing, 0f)
        drawPart(shader, vpMatrix, model, handMesh, -0.315f, 0.19f, 0f, -swing * 0.9f, -armZ)
        drawPart(shader, vpMatrix, model, handMesh, 0.315f, 0.19f, 0f, swing * 0.9f, armZ)

        // Smooth rounded head slightly brighter for hero focal pop
        GLES20.glUniform1f(shader.uUseTint, 1f)
        GLES20.glUniform3f(shader.uTintColor, (baseR * 1.08f).coerceAtMost(1f), (baseG * 1.08f).coerceAtMost(1f), (baseB * 1.08f).coerceAtMost(1f))
        val headBob = if (anim == AnimState.IDLE) sin(phase * 0.85f) * 3.5f else 0f
        drawPart(shader, vpMatrix, model, headMesh, 0f, 0.56f, 0f, headBob, 0f)

        // Expressive eyes, catchlights, eyebrows, cheeks & smile
        GLES20.glUniform1f(shader.uUseTint, 0f)
        drawPart(shader, vpMatrix, model, faceMesh, 0f, 0.56f, 0f, headBob, 0f)

        // Seeker crown or duplicate-color distinguishing accessory
        if (isSeeker) {
            drawPart(shader, vpMatrix, model, crownMesh, 0f, 0.80f, 0f, headBob * 0.6f, 0f)
        } else if (accessoryIndex == 1) {
            GLES20.glUniform1f(shader.uUseTint, 1f)
            GLES20.glUniform3f(shader.uTintColor, 1f, 0.72f, 0.30f)
            drawPart(shader, vpMatrix, model, capMesh, 0f, 0.76f, 0f, headBob, 0f)
        } else if (accessoryIndex == 2) {
            drawPart(shader, vpMatrix, model, crownMesh, 0f, 0.80f, 0f, headBob * 0.6f, 0f)
        }

        GLES20.glUniform1f(shader.uUseTint, 0f)
        GLES20.glUniform1f(shader.uAlpha, 1f)
    }

    private fun drawPart(
        shader: ShaderProgram,
        vpMatrix: FloatArray,
        root: FloatArray,
        mesh: MeshData,
        ox: Float,
        oy: Float,
        oz: Float,
        rotX: Float,
        rotZ: Float,
    ) {
        System.arraycopy(root, 0, part, 0, 16)
        Matrix.translateM(part, 0, ox, oy, oz)
        if (rotX != 0f) Matrix.rotateM(part, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(part, 0, rotZ, 0f, 0f, 1f)
        Matrix.multiplyMM(mvp, 0, vpMatrix, 0, part, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, part, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvp, 0)
        shader.bindMesh(mesh)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    companion object {
        val PALETTE_RGB = intArrayOf(
            0xE53935, // 0: Red
            0x1E88E5, // 1: Blue
            0x43A047, // 2: Green
            0xFDD835, // 3: Yellow
            0x8E24AA, // 4: Purple
            0xFB8C00, // 5: Orange
            0xF06292, // 6: Pink
            0x00ACC1, // 7: Cyan
            0xF5F5F5, // 8: White
            0x2E3440, // 9: Black
            0x7CB342, // 10: Lime
            0xD81B60, // 11: Magenta
        )

        fun resolvedColorRgb(colorIndex: Int, duplicateOrder: Int): Int {
            val base = PALETTE_RGB[colorIndex.coerceIn(0, PALETTE_RGB.lastIndex)]
            if (duplicateOrder == 0) return base
            val factor = if (duplicateOrder % 2 == 1) 1.24f else 0.72f
            val r = (((base shr 16) and 0xFF) * factor).toInt().coerceIn(25, 255)
            val g = (((base shr 8) and 0xFF) * factor).toInt().coerceIn(25, 255)
            val b = ((base and 0xFF) * factor).toInt().coerceIn(25, 255)
            return (r shl 16) or (g shl 8) or b
        }
    }
}
