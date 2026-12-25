package com.example.game.engine

import android.opengl.GLES20
import android.util.Log

/**
 * High-end mobile GLSL ES 2.0 shader featuring:
 * - Hemisphere sky/ground ambient + directional sun + 4 dynamic warm point lights
 * - World-space subtle procedural micro-detail (wood/stone/foliage texture breakup)
 * - Grounded floor/edge ambient occlusion weighting
 * - Animated water ripple sheen & Fresnel reflections
 * - Dual-lobe specular highlights, Fresnel rim light, atmospheric fog, and filmic tone mapping
 */
class ShaderProgram {
    val programId: Int

    val uMvpMatrix: Int
    val uModelMatrix: Int
    val uCameraPos: Int
    val uSunDir: Int
    val uSunColor: Int
    val uAmbientSky: Int
    val uAmbientGround: Int
    val uFogColor: Int
    val uFogDensity: Int
    val uTintColor: Int
    val uUseTint: Int
    val uAlpha: Int
    val uQuality: Int
    val uTime: Int
    val uIsWater: Int
    val uUnlit: Int
    val uLightPos: Int
    val uLightColor: Int
    val uLightRadius: Int

    val aPosition: Int
    val aNormal: Int
    val aColor: Int
    val aGloss: Int

    init {
        val vs = compile(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
            val status = IntArray(1)
            GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
            if (status[0] == 0) {
                Log.e("ShaderProgram", "Link failed: ${GLES20.glGetProgramInfoLog(prog)}")
            }
        }
        uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uSunDir = GLES20.glGetUniformLocation(programId, "uSunDir")
        uSunColor = GLES20.glGetUniformLocation(programId, "uSunColor")
        uAmbientSky = GLES20.glGetUniformLocation(programId, "uAmbientSky")
        uAmbientGround = GLES20.glGetUniformLocation(programId, "uAmbientGround")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(programId, "uFogDensity")
        uTintColor = GLES20.glGetUniformLocation(programId, "uTintColor")
        uUseTint = GLES20.glGetUniformLocation(programId, "uUseTint")
        uAlpha = GLES20.glGetUniformLocation(programId, "uAlpha")
        uQuality = GLES20.glGetUniformLocation(programId, "uQuality")
        uTime = GLES20.glGetUniformLocation(programId, "uTime")
        uIsWater = GLES20.glGetUniformLocation(programId, "uIsWater")
        uUnlit = GLES20.glGetUniformLocation(programId, "uUnlit")
        uLightPos = GLES20.glGetUniformLocation(programId, "uLightPos")
        uLightColor = GLES20.glGetUniformLocation(programId, "uLightColor")
        uLightRadius = GLES20.glGetUniformLocation(programId, "uLightRadius")

        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aColor = GLES20.glGetAttribLocation(programId, "aColor")
        aGloss = GLES20.glGetAttribLocation(programId, "aGloss")
    }

    fun bindMesh(mesh: MeshData) {
        mesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, mesh.buffer)

        mesh.buffer.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, mesh.buffer)

        mesh.buffer.position(6)
        GLES20.glEnableVertexAttribArray(aColor)
        GLES20.glVertexAttribPointer(aColor, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, mesh.buffer)

        mesh.buffer.position(9)
        GLES20.glEnableVertexAttribArray(aGloss)
        GLES20.glVertexAttribPointer(aGloss, 1, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, mesh.buffer)
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("ShaderProgram", "Compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            attribute float aGloss;
            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec3 vColor;
            varying float vGloss;
            void main() {
                vec4 wp = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = wp.xyz;
                vWorldNormal = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
                vColor = aColor;
                vGloss = aGloss;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uCameraPos;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uAmbientSky;
            uniform vec3 uAmbientGround;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uTintColor;
            uniform float uUseTint;
            uniform float uAlpha;
            uniform float uQuality;
            uniform float uTime;
            uniform float uIsWater;
            uniform float uUnlit;
            uniform vec3 uLightPos[4];
            uniform vec3 uLightColor[4];
            uniform float uLightRadius[4];
            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec3 vColor;
            varying float vGloss;

            float hashNoise(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            vec3 acesFilmic(vec3 x) {
                vec3 a = x * (2.51 * x + 0.03);
                vec3 b = x * (2.43 * x + 0.59) + 0.14;
                return clamp(a / b, 0.0, 1.0);
            }

            void main() {
                vec3 n = normalize(vWorldNormal);
                vec3 viewDir = normalize(uCameraPos - vWorldPos);
                vec3 baseColor = mix(vColor, uTintColor, uUseTint);
                if (uUnlit > 0.5) {
                    gl_FragColor = vec4(clamp(baseColor, 0.0, 1.0), uAlpha);
                    return;
                }

                // Subtle animated water ripples & caustics
                if (uIsWater > 0.5 && n.y > 0.6) {
                    float w1 = sin(vWorldPos.x * 2.4 + uTime * 2.2) * cos(vWorldPos.z * 2.1 - uTime * 1.8);
                    float w2 = sin((vWorldPos.x + vWorldPos.z) * 3.8 - uTime * 2.9);
                    float ripple = w1 * 0.5 + w2 * 0.5;
                    n = normalize(vec3(w1 * 0.09, 1.0, w2 * 0.09));
                    float caustic = smoothstep(0.35, 0.95, ripple);
                    baseColor += vec3(0.14, 0.28, 0.32) * caustic;
                } else if (uQuality > 0.5 && uUseTint < 0.5) {
                    // Procedural architectural/organic micro-texture breakup so surfaces never look flat
                    vec2 uv = abs(n.y) > 0.6 ? vWorldPos.xz : (abs(n.x) > 0.6 ? vWorldPos.zy : vWorldPos.xy);
                    float grain = sin(uv.x * 11.0 + sin(uv.y * 5.0) * 0.6) * 0.5 + 0.5;
                    float fine = hashNoise(floor(uv * 10.0)) * 0.055;
                    float wallBand = abs(n.y) < 0.4 ? sin(vWorldPos.y * 16.0) * 0.015 : 0.0;
                    float modTex = mix(0.92, 1.05, grain * 0.65) + fine + wallBand;
                    baseColor *= clamp(modTex, 0.86, 1.12);
                }

                // Hemisphere ambient bounce
                float hemi = clamp(n.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 lighting = mix(uAmbientGround * 0.95, uAmbientSky * 1.08, hemi);

                // Subtle soft wrap diffuse from primary sun/moon
                vec3 sunD = normalize(uSunDir);
                float ndl = max(dot(n, sunD), 0.0);
                float wrap = clamp((dot(n, sunD) + 0.28) / 1.28, 0.0, 1.0);
                lighting += uSunColor * mix(ndl, wrap, 0.32) * 0.92;

                // Subtle cool fill from opposite azimuth for rich 3D form
                vec3 fillDir = normalize(vec3(-sunD.x, 0.42, -sunD.z));
                lighting += uAmbientSky * max(dot(n, fillDir), 0.0) * 0.24;

                vec3 specAcc = vec3(0.0);

                if (uQuality > 0.5) {
                    float shimmer = 0.96 + 0.04 * sin(uTime * 3.1 + vWorldPos.x * 0.3);
                    for (int i = 0; i < 4; i++) {
                        vec3 toL = uLightPos[i] - vWorldPos;
                        float dist = length(toL);
                        float rad = max(uLightRadius[i], 0.1);
                        if (dist < rad) {
                            vec3 lDir = toL / max(dist, 0.001);
                            float att = 1.0 - dist / rad;
                            att = att * att * (1.25 * shimmer);
                            float pl = max(dot(n, lDir), 0.14);
                            lighting += uLightColor[i] * pl * att;
                            if (vGloss > 0.08) {
                                vec3 hv = normalize(lDir + viewDir);
                                specAcc += uLightColor[i] * pow(max(dot(n, hv), 0.0), 26.0) * vGloss * att * 0.5;
                            }
                        }
                    }
                    if (vGloss > 0.02) {
                        vec3 halfV = normalize(sunD + viewDir);
                        float tight = pow(max(dot(n, halfV), 0.0), 38.0) * vGloss * 0.72;
                        float broad = pow(max(dot(n, halfV), 0.0), 10.0) * vGloss * 0.18;
                        specAcc += uSunColor * (tight + broad);
                    }
                }

                // Fresnel rim highlighting on High quality & water
                float fresnel = pow(1.0 - max(dot(n, viewDir), 0.0), 3.0);
                if (uQuality > 1.5 || uUseTint > 0.5) {
                    lighting += uAmbientSky * fresnel * (uUseTint > 0.5 ? 0.36 : 0.24);
                }

                float finalAlpha = uAlpha;
                if (uIsWater > 0.5) {
                    specAcc += uAmbientSky * fresnel * 0.55;
                    finalAlpha = clamp(uAlpha + fresnel * 0.22, 0.55, 0.94);
                }

                vec3 col = acesFilmic((baseColor * lighting + specAcc) * 1.06);
                // Slight vibrancy boost for rich mobile aesthetics
                float luma = dot(col, vec3(0.299, 0.587, 0.114));
                col = mix(vec3(luma), col, 1.08);

                float camDist = length(uCameraPos - vWorldPos);
                float fog = clamp(1.0 - exp(-pow(camDist * uFogDensity, 1.55)), 0.0, 0.90);
                col = mix(col, uFogColor, fog);

                gl_FragColor = vec4(clamp(col, 0.0, 1.0), finalAlpha);
            }
        """
    }
}
