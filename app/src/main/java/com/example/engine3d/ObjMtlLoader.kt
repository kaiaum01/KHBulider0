package com.example.engine3d

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.example.data.model.CatalogItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

data class MaterialDef(
    val name: String,
    val diffuseR: Float = 0.78f,
    val diffuseG: Float = 0.76f,
    val diffuseB: Float = 0.73f,
    val specular: Float = 0.25f,
    val shininess: Float = 24f,
    val alpha: Float = 1f,
    val textureAssetPath: String? = null,
)

class SubMeshData(
    val material: MaterialDef,
    val vertexCount: Int,
    val positions: FloatBuffer,
    val normals: FloatBuffer,
    val texCoords: FloatBuffer,
    val textureBitmap: Bitmap?,
)

class LoadedModelData(
    val modelId: String,
    val subMeshes: List<SubMeshData>,
    val widthM: Float,
    val depthM: Float,
    val heightM: Float,
    val maxDimM: Float,
    val materials: List<MaterialDef>,
)

object ObjMtlLoader {

    private val modelCache = object : LruCache<String, LoadedModelData>(28) {}

    fun getCached(modelId: String): LoadedModelData? = modelCache.get(modelId)

    suspend fun loadModel(
        assets: AssetManager,
        item: CatalogItem,
    ): LoadedModelData? {
        modelCache.get(item.id)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                parseModel(assets, item)
            }.getOrNull()?.also { loaded ->
                modelCache.put(item.id, loaded)
            }
        }
    }

    private fun parseModel(assets: AssetManager, item: CatalogItem): LoadedModelData {
        val modelDir = item.modelDir
        val dirFiles = runCatching { assets.list(modelDir)?.toSet() ?: emptySet() }
            .getOrDefault(emptySet())

        val posList = ArrayList<Float>(1024 * 3)
        val normList = ArrayList<Float>(1024 * 3)
        val uvList = ArrayList<Float>(1024 * 2)

        val materials = LinkedHashMap<String, MaterialDef>()
        val defaultMat = MaterialDef(name = "default")
        materials["default"] = defaultMat

        // Material name -> list of packed vertex floats (px,py,pz, nx,ny,nz, u,v)
        val buckets = LinkedHashMap<String, FloatListBuilder>()
        var currentMatName = "default"

        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY

        val faceV = IntArray(64)
        val faceVt = IntArray(64)
        val faceVn = IntArray(64)

        assets.open(item.modelPath).use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8), 32768).use { reader ->
                var rawLine: String? = reader.readLine()
                while (rawLine != null) {
                    val line = rawLine.trim()
                    if (line.isNotEmpty() && line[0] != '#') {
                        when {
                            line.startsWith("v ") -> {
                                val t = splitWhitespace(line, 1)
                                if (t.size >= 3) {
                                    val x = t[0].toFloatOrNull() ?: 0f
                                    val y = t[1].toFloatOrNull() ?: 0f
                                    val z = t[2].toFloatOrNull() ?: 0f
                                    posList.add(x)
                                    posList.add(y)
                                    posList.add(z)
                                    if (x < minX) minX = x
                                    if (x > maxX) maxX = x
                                    if (y < minY) minY = y
                                    if (y > maxY) maxY = y
                                    if (z < minZ) minZ = z
                                    if (z > maxZ) maxZ = z
                                }
                            }
                            line.startsWith("vn ") -> {
                                val t = splitWhitespace(line, 2)
                                if (t.size >= 3) {
                                    normList.add(t[0].toFloatOrNull() ?: 0f)
                                    normList.add(t[1].toFloatOrNull() ?: 1f)
                                    normList.add(t[2].toFloatOrNull() ?: 0f)
                                }
                            }
                            line.startsWith("vt ") -> {
                                val t = splitWhitespace(line, 2)
                                if (t.size >= 2) {
                                    uvList.add(t[0].toFloatOrNull() ?: 0f)
                                    uvList.add(t[1].toFloatOrNull() ?: 0f)
                                }
                            }
                            line.startsWith("mtllib ") -> {
                                val mtlName = line.substring(7).trim()
                                val mtlFile = mtlName.substringAfterLast('/').substringAfterLast('\\')
                                if (dirFiles.contains(mtlFile)) {
                                    parseMtl(assets, "$modelDir/$mtlFile", modelDir, dirFiles, materials)
                                }
                            }
                            line.startsWith("usemtl ") -> {
                                val matName = line.substring(7).trim()
                                currentMatName = if (materials.containsKey(matName)) matName else "default"
                            }
                            line.startsWith("f ") -> {
                                val t = splitWhitespace(line, 1)
                                val count = t.size.coerceAtMost(faceV.size)
                                if (count >= 3) {
                                    val vTotal = posList.size / 3
                                    val vtTotal = uvList.size / 2
                                    val vnTotal = normList.size / 3
                                    for (i in 0 until count) {
                                        val token = t[i]
                                        val s1 = token.indexOf('/')
                                        if (s1 < 0) {
                                            faceV[i] = resolveIndex(token.toIntOrNull() ?: 0, vTotal)
                                            faceVt[i] = -1
                                            faceVn[i] = -1
                                        } else {
                                            val s2 = token.indexOf('/', s1 + 1)
                                            faceV[i] = resolveIndex(token.substring(0, s1).toIntOrNull() ?: 0, vTotal)
                                            if (s2 < 0) {
                                                val vtStr = token.substring(s1 + 1)
                                                faceVt[i] = if (vtStr.isNotEmpty()) resolveIndex(vtStr.toIntOrNull() ?: 0, vtTotal) else -1
                                                faceVn[i] = -1
                                            } else {
                                                val vtStr = token.substring(s1 + 1, s2)
                                                val vnStr = token.substring(s2 + 1)
                                                faceVt[i] = if (vtStr.isNotEmpty()) resolveIndex(vtStr.toIntOrNull() ?: 0, vtTotal) else -1
                                                faceVn[i] = if (vnStr.isNotEmpty()) resolveIndex(vnStr.toIntOrNull() ?: 0, vnTotal) else -1
                                            }
                                        }
                                    }

                                    val bucket = buckets.getOrPut(currentMatName) { FloatListBuilder() }
                                    for (i in 1 until count - 1) {
                                        val i0 = faceV[0]
                                        val i1 = faceV[i]
                                        val i2 = faceV[i + 1]
                                        if (i0 < 0 || i1 < 0 || i2 < 0) continue

                                        val x0 = posList[i0 * 3]; val y0 = posList[i0 * 3 + 1]; val z0 = posList[i0 * 3 + 2]
                                        val x1 = posList[i1 * 3]; val y1 = posList[i1 * 3 + 1]; val z1 = posList[i1 * 3 + 2]
                                        val x2 = posList[i2 * 3]; val y2 = posList[i2 * 3 + 1]; val z2 = posList[i2 * 3 + 2]

                                        // Fallback flat normal if missing
                                        val e1x = x1 - x0; val e1y = y1 - y0; val e1z = z1 - z0
                                        val e2x = x2 - x0; val e2y = y2 - y0; val e2z = z2 - z0
                                        var fnx = e1y * e2z - e1z * e2y
                                        var fny = e1z * e2x - e1x * e2z
                                        var fnz = e1x * e2y - e1y * e2x
                                        val flen = sqrt(fnx * fnx + fny * fny + fnz * fnz)
                                        if (flen > 1e-6f) {
                                            fnx /= flen; fny /= flen; fnz /= flen
                                        } else {
                                            fnx = 0f; fny = 1f; fnz = 0f
                                        }

                                        appendVertex(bucket, x0, y0, z0, faceVn[0], normList, fnx, fny, fnz, faceVt[0], uvList)
                                        appendVertex(bucket, x1, y1, z1, faceVn[i], normList, fnx, fny, fnz, faceVt[i], uvList)
                                        appendVertex(bucket, x2, y2, z2, faceVn[i + 1], normList, fnx, fny, fnz, faceVt[i + 1], uvList)
                                    }
                                }
                            }
                        }
                    }
                    rawLine = reader.readLine()
                }
            }
        }

        if (!minX.isFinite() || !maxX.isFinite()) {
            return LoadedModelData(item.id, emptyList(), item.widthM, item.depthM, item.heightM, item.heightM, emptyList())
        }

        val rawW = (maxX - minX).coerceAtLeast(0.001f)
        val rawH = (maxY - minY).coerceAtLeast(0.001f)
        val rawD = (maxZ - minZ).coerceAtLeast(0.001f)
        val centerX = (minX + maxX) * 0.5f
        val baseY = minY
        val centerZ = (minZ + maxZ) * 0.5f

        // Uniform scale to match real-world catalog dimensions (meters)
        val targetMax = max(item.widthM, max(item.heightM, item.depthM))
        val rawMax = max(rawW, max(rawH, rawD))
        val scale = targetMax / rawMax

        val finalW = rawW * scale
        val finalH = rawH * scale
        val finalD = rawD * scale

        val texCache = HashMap<String, Bitmap?>()
        val subMeshes = ArrayList<SubMeshData>(buckets.size)

        for ((matName, builder) in buckets) {
            val vertCount = builder.size / 8
            if (vertCount == 0) continue
            val mat = materials[matName] ?: defaultMat
            val data = builder.data

            val posBuf = allocateFloatBuffer(vertCount * 3)
            val normBuf = allocateFloatBuffer(vertCount * 3)
            val uvBuf = allocateFloatBuffer(vertCount * 2)

            var idx = 0
            for (v in 0 until vertCount) {
                posBuf.put((data[idx] - centerX) * scale)
                posBuf.put((data[idx + 1] - baseY) * scale)
                posBuf.put((data[idx + 2] - centerZ) * scale)
                normBuf.put(data[idx + 3])
                normBuf.put(data[idx + 4])
                normBuf.put(data[idx + 5])
                uvBuf.put(data[idx + 6])
                uvBuf.put(data[idx + 7])
                idx += 8
            }
            posBuf.position(0)
            normBuf.position(0)
            uvBuf.position(0)

            val bitmap = mat.textureAssetPath?.let { path ->
                texCache.getOrPut(path) { decodeScaledBitmap(assets, path) }
            }

            subMeshes.add(
                SubMeshData(
                    material = mat,
                    vertexCount = vertCount,
                    positions = posBuf,
                    normals = normBuf,
                    texCoords = uvBuf,
                    textureBitmap = bitmap,
                )
            )
        }

        // Draw opaque sub-meshes first, transparent later
        val sortedSubMeshes = subMeshes.sortedByDescending { it.material.alpha }

        return LoadedModelData(
            modelId = item.id,
            subMeshes = sortedSubMeshes,
            widthM = finalW,
            depthM = finalD,
            heightM = finalH,
            maxDimM = max(finalW, max(finalH, finalD)),
            materials = sortedSubMeshes.map { it.material }.distinctBy { it.name },
        )
    }

    private fun appendVertex(
        bucket: FloatListBuilder,
        x: Float,
        y: Float,
        z: Float,
        vnIndex: Int,
        normList: ArrayList<Float>,
        fnx: Float,
        fny: Float,
        fnz: Float,
        vtIndex: Int,
        uvList: ArrayList<Float>,
    ) {
        val nx: Float
        val ny: Float
        val nz: Float
        if (vnIndex >= 0 && vnIndex * 3 + 2 < normList.size) {
            val ax = normList[vnIndex * 3]
            val ay = normList[vnIndex * 3 + 1]
            val az = normList[vnIndex * 3 + 2]
            val len = sqrt(ax * ax + ay * ay + az * az)
            if (len > 1e-5f) {
                nx = ax / len; ny = ay / len; nz = az / len
            } else {
                nx = fnx; ny = fny; nz = fnz
            }
        } else {
            nx = fnx; ny = fny; nz = fnz
        }

        val u: Float
        val v: Float
        if (vtIndex >= 0 && vtIndex * 2 + 1 < uvList.size) {
            u = uvList[vtIndex * 2]
            v = 1.0f - uvList[vtIndex * 2 + 1]
        } else {
            u = 0f
            v = 0f
        }

        bucket.add8(x, y, z, nx, ny, nz, u, v)
    }

    private fun parseMtl(
        assets: AssetManager,
        mtlPath: String,
        modelDir: String,
        dirFiles: Set<String>,
        out: MutableMap<String, MaterialDef>,
    ) {
        runCatching {
            assets.open(mtlPath).use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                    var currentName: String? = null
                    var kdR = 0.78f; var kdG = 0.76f; var kdB = 0.73f
                    var ks = 0.22f
                    var ns = 24f
                    var d = 1f
                    var texPath: String? = null

                    fun flush() {
                        currentName?.let { name ->
                            out[name] = MaterialDef(
                                name = name,
                                diffuseR = kdR,
                                diffuseG = kdG,
                                diffuseB = kdB,
                                specular = ks,
                                shininess = ns.coerceIn(4f, 128f),
                                alpha = d.coerceIn(0.15f, 1f),
                                textureAssetPath = texPath,
                            )
                        }
                    }

                    var rawLine = reader.readLine()
                    while (rawLine != null) {
                        val line = rawLine.trim()
                        when {
                            line.startsWith("newmtl ") -> {
                                flush()
                                currentName = line.substring(7).trim()
                                kdR = 0.78f; kdG = 0.76f; kdB = 0.73f
                                ks = 0.22f; ns = 24f; d = 1f; texPath = null
                            }
                            line.startsWith("Kd ") -> {
                                val t = splitWhitespace(line, 2)
                                if (t.size >= 3) {
                                    kdR = (t[0].toFloatOrNull() ?: 0.75f).coerceIn(0f, 1f)
                                    kdG = (t[1].toFloatOrNull() ?: 0.75f).coerceIn(0f, 1f)
                                    kdB = (t[2].toFloatOrNull() ?: 0.75f).coerceIn(0f, 1f)
                                }
                            }
                            line.startsWith("Ks ") -> {
                                val t = splitWhitespace(line, 2)
                                if (t.size >= 3) {
                                    ks = ((t[0].toFloatOrNull() ?: 0.2f) +
                                        (t[1].toFloatOrNull() ?: 0.2f) +
                                        (t[2].toFloatOrNull() ?: 0.2f)) / 3f
                                }
                            }
                            line.startsWith("Ns ") -> {
                                ns = line.substring(3).trim().toFloatOrNull() ?: 24f
                            }
                            line.startsWith("d ") -> {
                                d = line.substring(2).trim().toFloatOrNull() ?: 1f
                            }
                            line.startsWith("Tr ") -> {
                                val tr = line.substring(3).trim().toFloatOrNull() ?: 0f
                                d = 1f - tr
                            }
                            line.startsWith("map_Kd ", ignoreCase = true) -> {
                                val rawTex = line.substring(7).trim()
                                // Ignore absolute Windows paths; match exact filename in dirFiles
                                val fileName = rawTex.substringAfterLast('/').substringAfterLast('\\')
                                if (fileName.isNotEmpty() && dirFiles.contains(fileName)) {
                                    texPath = "$modelDir/$fileName"
                                }
                            }
                        }
                        rawLine = reader.readLine()
                    }
                    flush()
                }
            }
        }
    }

    private fun decodeScaledBitmap(assets: AssetManager, assetPath: String): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }

    private fun resolveIndex(raw: Int, total: Int): Int {
        if (raw == 0 || total == 0) return -1
        val idx = if (raw > 0) raw - 1 else total + raw
        return if (idx in 0 until total) idx else -1
    }

    private fun splitWhitespace(s: String, startOffset: Int): List<String> {
        val result = ArrayList<String>(8)
        var i = startOffset
        val n = s.length
        while (i < n) {
            while (i < n && s[i] <= ' ') i++
            if (i >= n) break
            val start = i
            while (i < n && s[i] > ' ') i++
            result.add(s.substring(start, i))
        }
        return result
    }

    fun allocateFloatBuffer(count: Int): FloatBuffer {
        return ByteBuffer.allocateDirect(count * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
    }

    private class FloatListBuilder(initialCapacity: Int = 8192) {
        var data = FloatArray(initialCapacity)
        var size = 0

        fun add8(
            a: Float, b: Float, c: Float, d: Float,
            e: Float, f: Float, g: Float, h: Float,
        ) {
            if (size + 8 > data.size) {
                data = data.copyOf(data.size * 2)
            }
            data[size] = a
            data[size + 1] = b
            data[size + 2] = c
            data[size + 3] = d
            data[size + 4] = e
            data[size + 5] = f
            data[size + 6] = g
            data[size + 7] = h
            size += 8
        }
    }
}
