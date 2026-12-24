package com.example.engine3d

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.data.model.LightingPreset
import kotlin.math.cos
import kotlin.math.sin

data class LightingRig(
    val bgR: Float, val bgG: Float, val bgB: Float,
    val gridR: Float, val gridG: Float, val gridB: Float, val gridA: Float,
    val plinthR: Float, val plinthG: Float, val plinthB: Float,
    val lightDir: FloatArray,
    val lightColor: FloatArray,
    val fillDir: FloatArray,
    val fillColor: FloatArray,
    val skyColor: FloatArray,
    val groundColor: FloatArray,
    val blueprintMode: Float,
)

fun LightingPreset.toRig(darkTheme: Boolean, compassAngleDeg: Float = 0f): LightingRig {
    val rad = Math.toRadians((compassAngleDeg + 35f).toDouble())
    val sunX = (cos(rad) * 0.72).toFloat()
    val sunZ = (sin(rad) * 0.72).toFloat()

    return when (this) {
        LightingPreset.STUDIO -> if (darkTheme) {
            LightingRig(
                bgR = 0.09f, bgG = 0.125f, bgB = 0.165f,
                gridR = 0.42f, gridG = 0.76f, gridB = 0.85f, gridA = 0.16f,
                plinthR = 0.14f, plinthG = 0.19f, plinthB = 0.25f,
                lightDir = floatArrayOf(sunX, 0.85f, sunZ),
                lightColor = floatArrayOf(0.95f, 0.96f, 1.0f),
                fillDir = floatArrayOf(-sunX, 0.45f, -sunZ),
                fillColor = floatArrayOf(0.32f, 0.42f, 0.52f),
                skyColor = floatArrayOf(0.40f, 0.46f, 0.55f),
                groundColor = floatArrayOf(0.18f, 0.17f, 0.16f),
                blueprintMode = 0f,
            )
        } else {
            LightingRig(
                bgR = 0.945f, bgG = 0.925f, bgB = 0.886f,
                gridR = 0.52f, gridG = 0.48f, gridB = 0.42f, gridA = 0.24f,
                plinthR = 0.89f, plinthG = 0.86f, plinthB = 0.80f,
                lightDir = floatArrayOf(sunX, 0.88f, sunZ),
                lightColor = floatArrayOf(0.92f, 0.91f, 0.88f),
                fillDir = floatArrayOf(-sunX, 0.40f, -sunZ),
                fillColor = floatArrayOf(0.36f, 0.42f, 0.48f),
                skyColor = floatArrayOf(0.48f, 0.50f, 0.53f),
                groundColor = floatArrayOf(0.28f, 0.25f, 0.21f),
                blueprintMode = 0f,
            )
        }
        LightingPreset.WARM -> LightingRig(
            bgR = 0.95f, bgG = 0.90f, bgB = 0.83f,
            gridR = 0.65f, gridG = 0.44f, gridB = 0.30f, gridA = 0.22f,
            plinthR = 0.89f, plinthG = 0.81f, plinthB = 0.72f,
            lightDir = floatArrayOf(sunX, 0.55f, sunZ),
            lightColor = floatArrayOf(1.0f, 0.85f, 0.65f),
            fillDir = floatArrayOf(-sunX, 0.35f, -sunZ),
            fillColor = floatArrayOf(0.32f, 0.34f, 0.46f),
            skyColor = floatArrayOf(0.52f, 0.45f, 0.38f),
            groundColor = floatArrayOf(0.32f, 0.21f, 0.14f),
            blueprintMode = 0f,
        )
        LightingPreset.DAYLIGHT -> LightingRig(
            bgR = 0.88f, bgG = 0.93f, bgB = 0.96f,
            gridR = 0.26f, gridG = 0.45f, gridB = 0.55f, gridA = 0.20f,
            plinthR = 0.82f, plinthG = 0.88f, plinthB = 0.91f,
            lightDir = floatArrayOf(sunX * 0.8f, 0.95f, sunZ * 0.8f),
            lightColor = floatArrayOf(0.98f, 0.98f, 0.95f),
            fillDir = floatArrayOf(-sunX, 0.50f, -sunZ),
            fillColor = floatArrayOf(0.38f, 0.48f, 0.58f),
            skyColor = floatArrayOf(0.50f, 0.58f, 0.68f),
            groundColor = floatArrayOf(0.28f, 0.27f, 0.24f),
            blueprintMode = 0f,
        )
        LightingPreset.BLUEPRINT -> LightingRig(
            bgR = 0.06f, bgG = 0.18f, bgB = 0.26f,
            gridR = 0.55f, gridG = 0.85f, gridB = 0.95f, gridA = 0.28f,
            plinthR = 0.08f, plinthG = 0.24f, plinthB = 0.34f,
            lightDir = floatArrayOf(sunX, 0.9f, sunZ),
            lightColor = floatArrayOf(0.75f, 0.95f, 1.0f),
            fillDir = floatArrayOf(-sunX, 0.4f, -sunZ),
            fillColor = floatArrayOf(0.25f, 0.45f, 0.60f),
            skyColor = floatArrayOf(0.30f, 0.52f, 0.66f),
            groundColor = floatArrayOf(0.08f, 0.20f, 0.28f),
            blueprintMode = 1f,
        )
    }
}

class GLProgramHandles {
    var meshProgram = 0
    var uMvp = 0
    var uModel = 0
    var aPos = 0
    var aNorm = 0
    var aUv = 0
    var uCameraPos = 0
    var uBaseColor = 0
    var uSpecular = 0
    var uShininess = 0
    var uHasTexture = 0
    var uTexture = 0
    var uLightDir = 0
    var uLightColor = 0
    var uFillDir = 0
    var uFillColor = 0
    var uSkyColor = 0
    var uGroundColor = 0
    var uHighlightColor = 0
    var uHighlightStrength = 0
    var uBlueprintMode = 0

    var lineProgram = 0
    var lMvp = 0
    var lPos = 0
    var lColor = 0

    private val textureCache = HashMap<String, Int>()
    private val failedAssetTextures = HashSet<String>()

    fun init() {
        textureCache.clear()
        failedAssetTextures.clear()
        meshProgram = KHGLShaders.compileProgram(
            KHGLShaders.MESH_VERTEX_SHADER,
            KHGLShaders.MESH_FRAGMENT_SHADER,
        )
        uMvp = GLES20.glGetUniformLocation(meshProgram, "uMVPMatrix")
        uModel = GLES20.glGetUniformLocation(meshProgram, "uModelMatrix")
        aPos = GLES20.glGetAttribLocation(meshProgram, "aPosition")
        aNorm = GLES20.glGetAttribLocation(meshProgram, "aNormal")
        aUv = GLES20.glGetAttribLocation(meshProgram, "aTexCoord")
        uCameraPos = GLES20.glGetUniformLocation(meshProgram, "uCameraPos")
        uBaseColor = GLES20.glGetUniformLocation(meshProgram, "uBaseColor")
        uSpecular = GLES20.glGetUniformLocation(meshProgram, "uSpecular")
        uShininess = GLES20.glGetUniformLocation(meshProgram, "uShininess")
        uHasTexture = GLES20.glGetUniformLocation(meshProgram, "uHasTexture")
        uTexture = GLES20.glGetUniformLocation(meshProgram, "uTexture")
        uLightDir = GLES20.glGetUniformLocation(meshProgram, "uLightDir")
        uLightColor = GLES20.glGetUniformLocation(meshProgram, "uLightColor")
        uFillDir = GLES20.glGetUniformLocation(meshProgram, "uFillDir")
        uFillColor = GLES20.glGetUniformLocation(meshProgram, "uFillColor")
        uSkyColor = GLES20.glGetUniformLocation(meshProgram, "uSkyColor")
        uGroundColor = GLES20.glGetUniformLocation(meshProgram, "uGroundColor")
        uHighlightColor = GLES20.glGetUniformLocation(meshProgram, "uHighlightColor")
        uHighlightStrength = GLES20.glGetUniformLocation(meshProgram, "uHighlightStrength")
        uBlueprintMode = GLES20.glGetUniformLocation(meshProgram, "uBlueprintMode")

        lineProgram = KHGLShaders.compileProgram(
            KHGLShaders.LINE_VERTEX_SHADER,
            KHGLShaders.LINE_FRAGMENT_SHADER,
        )
        lMvp = GLES20.glGetUniformLocation(lineProgram, "uMVPMatrix")
        lPos = GLES20.glGetAttribLocation(lineProgram, "aPosition")
        lColor = GLES20.glGetUniformLocation(lineProgram, "uColor")
    }

    fun applyLightingRig(rig: LightingRig, camX: Float, camY: Float, camZ: Float) {
        GLES20.glUniform3f(uCameraPos, camX, camY, camZ)
        GLES20.glUniform3fv(uLightDir, 1, rig.lightDir, 0)
        GLES20.glUniform3fv(uLightColor, 1, rig.lightColor, 0)
        GLES20.glUniform3fv(uFillDir, 1, rig.fillDir, 0)
        GLES20.glUniform3fv(uFillColor, 1, rig.fillColor, 0)
        GLES20.glUniform3fv(uSkyColor, 1, rig.skyColor, 0)
        GLES20.glUniform3fv(uGroundColor, 1, rig.groundColor, 0)
        GLES20.glUniform1f(uBlueprintMode, rig.blueprintMode)
    }

    fun drawSimpleMesh(
        mesh: SimpleMeshBuffers,
        mvp: FloatArray,
        model: FloatArray,
        r: Float, g: Float, b: Float, a: Float = 1f,
        specular: Float = 0.06f,
        shininess: Float = 12f,
        highlightStrength: Float = 0f,
        assetTexturePath: String? = null,
        assets: AssetManager? = null,
    ) {
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)
        GLES20.glUniform4f(uBaseColor, r, g, b, a)
        GLES20.glUniform1f(uSpecular, specular)
        GLES20.glUniform1f(uShininess, shininess)
        GLES20.glUniform3f(uHighlightColor, 0.78f, 0.39f, 0.24f)
        GLES20.glUniform1f(uHighlightStrength, highlightStrength)

        val texId = if (assetTexturePath != null && assets != null && mesh.texCoords != null) {
            getOrLoadAssetTexture(assetTexturePath, assets)
        } else 0

        if (texId != 0 && mesh.texCoords != null) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glUniform1i(uTexture, 0)
            GLES20.glUniform1f(uHasTexture, 1f)
            GLES20.glUniform4f(uBaseColor, 1f, 1f, 1f, a)
            GLES20.glEnableVertexAttribArray(aUv)
            GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 0, mesh.texCoords)
        } else {
            GLES20.glUniform1f(uHasTexture, 0f)
            GLES20.glDisableVertexAttribArray(aUv)
        }

        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, mesh.positions)
        GLES20.glEnableVertexAttribArray(aNorm)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, 0, mesh.normals)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    fun drawLoadedModel(
        modelData: LoadedModelData,
        mvp: FloatArray,
        model: FloatArray,
        highlightStrength: Float = 0f,
    ) {
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)
        GLES20.glUniform3f(uHighlightColor, 0.85f, 0.43f, 0.25f)
        GLES20.glUniform1f(uHighlightStrength, highlightStrength)

        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aNorm)

        for (sub in modelData.subMeshes) {
            val mat = sub.material
            val hasAlpha = mat.alpha < 0.98f
            if (hasAlpha) {
                GLES20.glDepthMask(false)
            }
            GLES20.glUniform4f(uBaseColor, mat.diffuseR, mat.diffuseG, mat.diffuseB, mat.alpha)
            GLES20.glUniform1f(uSpecular, mat.specular)
            GLES20.glUniform1f(uShininess, mat.shininess)

            val texId = if (sub.textureBitmap != null && mat.textureAssetPath != null) {
                getOrUploadTexture(mat.textureAssetPath, sub.textureBitmap)
            } else {
                0
            }

            if (texId != 0) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
                GLES20.glUniform1i(uTexture, 0)
                GLES20.glUniform1f(uHasTexture, 1f)
                GLES20.glEnableVertexAttribArray(aUv)
                GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 0, sub.texCoords)
            } else {
                GLES20.glUniform1f(uHasTexture, 0f)
                GLES20.glDisableVertexAttribArray(aUv)
            }

            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, sub.positions)
            GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, 0, sub.normals)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sub.vertexCount)

            if (hasAlpha) {
                GLES20.glDepthMask(true)
            }
        }
    }

    fun drawLines(
        lines: LineBuffers,
        mvp: FloatArray,
        r: Float, g: Float, b: Float, a: Float,
        lineWidth: Float = 2f,
    ) {
        GLES20.glUseProgram(lineProgram)
        GLES20.glLineWidth(lineWidth)
        GLES20.glUniformMatrix4fv(lMvp, 1, false, mvp, 0)
        GLES20.glUniform4f(lColor, r, g, b, a)
        GLES20.glEnableVertexAttribArray(lPos)
        GLES20.glVertexAttribPointer(lPos, 3, GLES20.GL_FLOAT, false, 0, lines.positions)
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, lines.vertexCount)
        GLES20.glDisableVertexAttribArray(lPos)
    }

    private fun getOrLoadAssetTexture(assetPath: String, assets: AssetManager): Int {
        textureCache[assetPath]?.let { return it }
        if (failedAssetTextures.contains(assetPath)) return 0
        val bmp = runCatching {
            assets.open(assetPath).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
        if (bmp == null) {
            failedAssetTextures.add(assetPath)
            return 0
        }
        val id = getOrUploadTexture(assetPath, bmp)
        bmp.recycle()
        return id
    }

    private fun getOrUploadTexture(key: String, bitmap: Bitmap): Int {
        textureCache[key]?.let { return it }
        if (bitmap.isRecycled) return 0
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val texId = ids[0]
        if (texId == 0) return 0
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        textureCache[key] = texId
        return texId
    }
}

fun colorLongToRgb(hex: Long): Triple<Float, Float, Float> {
    val r = ((hex shr 16) and 0xFF) / 255f
    val g = ((hex shr 8) and 0xFF) / 255f
    val b = (hex and 0xFF) / 255f
    return Triple(r, g, b)
}
