package com.example.engine3d

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.AssetManager
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.FloorLevel
import com.example.data.model.LightingPreset
import com.example.data.model.RoomProject
import com.example.data.model.WallOpening
import com.example.data.model.WallSegment
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Composable
fun RoomBuilderGLView(
    project: RoomProject,
    loadedModels: Map<String, LoadedModelData>,
    selectedInstanceId: String?,
    lightingPreset: LightingPreset,
    showAllLevels: Boolean,
    resetTrigger: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val darkTheme = isSystemInDarkTheme()
    val glView = remember { RoomSurfaceView(context) }

    LaunchedEffect(project, loadedModels, selectedInstanceId, lightingPreset, showAllLevels, darkTheme) {
        glView.renderer.updateScene(
            project = project,
            models = loadedModels,
            selectedId = selectedInstanceId,
            preset = lightingPreset,
            showAllLevels = showAllLevels,
            darkTheme = darkTheme,
        )
    }

    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) glView.renderer.resetCamera()
    }

    DisposableEffect(glView) {
        onDispose { glView.onPause() }
    }

    AndroidView(
        factory = { glView },
        update = { it.onResume() },
        modifier = modifier,
    )
}

@SuppressLint("ClickableViewAccessibility")
private class RoomSurfaceView(context: Context) : GLSurfaceView(context) {
    val renderer = RoomSceneRenderer(context.assets)
    private var lastX = 0f
    private var lastY = 0f
    private var isScaling = false

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                isScaling = true
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                renderer.zoomBy(1f / detector.scaleFactor.coerceIn(0.6f, 1.5f))
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                isScaling = false
            }
        }
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                renderer.resetCamera()
                return true
            }
        }
    )

    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!isScaling && event.pointerCount == 1) {
                    val dx = event.x - lastX
                    val dy = event.y - lastY
                    renderer.orbitBy(dx * 0.42f, dy * 0.35f)
                }
                lastX = event.x
                lastY = event.y
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }
}

private class RoomSceneRenderer(private val assets: AssetManager) : GLSurfaceView.Renderer {
    private val handles = GLProgramHandles()
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    @Volatile private var sceneProject: RoomProject? = null
    @Volatile private var loadedModels: Map<String, LoadedModelData> = emptyMap()
    @Volatile private var selectedId: String? = null
    @Volatile private var lightingPreset = LightingPreset.STUDIO
    @Volatile private var showAllLevels = false
    @Volatile private var darkTheme = false

    @Volatile private var yawDeg = 35f
    @Volatile private var pitchDeg = 31f
    @Volatile private var distanceFactor = 1.52f

    private var cachedFloorKey = ""
    private var floorSlab: SimpleMeshBuffers? = null
    private var roomGrid: LineBuffers? = null
    private val wallMeshCache = HashMap<String, SimpleMeshBuffers>()
    private val unitBox by lazy { GeometryBuilder.createBox(1f, 0.01f, 1f, 0f) }
    private val selectionLineCache = HashMap<String, LineBuffers>()

    fun updateScene(
        project: RoomProject,
        models: Map<String, LoadedModelData>,
        selectedId: String?,
        preset: LightingPreset,
        showAllLevels: Boolean,
        darkTheme: Boolean,
    ) {
        this.sceneProject = project
        this.loadedModels = models
        this.selectedId = selectedId
        this.lightingPreset = preset
        this.showAllLevels = showAllLevels
        this.darkTheme = darkTheme
    }

    fun orbitBy(dYaw: Float, dPitch: Float) {
        yawDeg = (yawDeg - dYaw) % 360f
        pitchDeg = (pitchDeg + dPitch).coerceIn(8f, 84f)
    }

    fun zoomBy(factor: Float) {
        distanceFactor = (distanceFactor * factor).coerceIn(0.65f, 3.2f)
    }

    fun resetCamera() {
        yawDeg = 35f
        pitchDeg = 31f
        distanceFactor = 1.52f
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        handles.init()
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        cachedFloorKey = ""
        wallMeshCache.clear()
        selectionLineCache.clear()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(projMatrix, 0, 44f, ratio, 0.1f, 90f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val project = sceneProject ?: return
        val rig = lightingPreset.toRig(darkTheme, project.compassAngleDeg)
        GLES20.glClearColor(rig.bgR, rig.bgG, rig.bgB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val floorKey = "${project.widthM}_${project.depthM}_${project.floorStyle.tileSizeM}_${project.outline.hashCode()}"
        if (floorKey != cachedFloorKey) {
            cachedFloorKey = floorKey
            floorSlab = if (project.outline.size >= 3) {
                GeometryBuilder.createFloor(project.outline, project.floorStyle.tileSizeM)
            } else GeometryBuilder.createBox(
                project.widthM + 0.28f,
                0.14f,
                project.depthM + 0.28f,
                yBase = -0.14f,
                tileSizeM = project.floorStyle.tileSizeM,
            )
            roomGrid = if (project.outline.isEmpty()) GeometryBuilder.createGrid(project.widthM, project.depthM, 0.5f, y = 0.005f) else null
        }

        val levelsToDraw = if (showAllLevels) {
            project.resolvedLevels()
        } else {
            listOf(project.activeLevel())
        }
        val targetY = if (showAllLevels && levelsToDraw.size > 1) {
            (levelsToDraw.maxOf { it.elevationM + it.heightM }) * 0.42f
        } else {
            0.7f
        }

        val roomSpan = max(project.widthM, project.depthM) * (if (showAllLevels && levelsToDraw.size > 1) 1.25f else 1f)
        val camDist = roomSpan * distanceFactor
        val yawRad = Math.toRadians(yawDeg.toDouble())
        val pitchRad = Math.toRadians(pitchDeg.toDouble())
        val camX = (cos(pitchRad) * sin(yawRad) * camDist).toFloat()
        val camY = (sin(pitchRad) * camDist + targetY).toFloat()
        val camZ = (cos(pitchRad) * cos(yawRad) * camDist).toFloat()

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, targetY, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(handles.meshProgram)
        handles.applyLightingRig(rig, camX, camY, camZ)

        val (fr, fg, fb) = colorLongToRgb(project.floorStyle.baseHex)
        val (wr, wg, wb) = colorLongToRgb(project.wallStyle.baseHex)
        val (tr, tg, tb) = colorLongToRgb(project.wallStyle.trimHex)

        // Draw opaque floor slabs, walls, door frames, and real 3D furniture
        val glassQueue = ArrayList<Pair<FloatArray, SimpleMeshBuffers>>()

        for (lvl in levelsToDraw) {
            val baseElev = if (showAllLevels) lvl.elevationM else 0f

            // Level Floor Slab with real Sweet Home 3D seamless texture
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, baseElev, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            floorSlab?.let {
                handles.drawSimpleMesh(
                    it, mvpMatrix, modelMatrix,
                    fr, fg, fb, 1f, 0.09f, 14f, 0f,
                    assetTexturePath = if (rig.blueprintMode > 0.5f) null else project.floorStyle.texturePath,
                    assets = assets,
                )
            }

            // Freeform walls + real 3D doors & windows
            drawLevelWallsAndOpenings(
                project = project,
                level = lvl,
                baseElev = baseElev,
                camX = camX,
                camZ = camZ,
                wr = wr, wg = wg, wb = wb,
                tr = tr, tg = tg, tb = tb,
                blueprint = rig.blueprintMode > 0.5f,
                allowCutaway = !showAllLevels || levelsToDraw.size == 1,
                glassQueue = glassQueue,
            )

            // Real 3D furniture models placed on this level
            val modelsSnap = loadedModels
            for (item in lvl.items) {
                val isSelected = item.instanceId == selectedId
                val loaded = modelsSnap[item.modelId]
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, item.x, baseElev + item.yOffset, item.z)
                Matrix.rotateM(modelMatrix, 0, item.rotationDeg, 0f, 1f, 0f)
                if (item.scale != 1f) {
                    Matrix.scaleM(modelMatrix, 0, item.scale, item.scale, item.scale)
                }
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

                if (loaded != null) {
                    handles.drawLoadedModel(loaded, mvpMatrix, modelMatrix, if (isSelected) 0.18f else 0f)
                } else {
                    handles.drawSimpleMesh(
                        unitBox, mvpMatrix, modelMatrix,
                        if (isSelected) 0.85f else 0.65f,
                        if (isSelected) 0.43f else 0.68f,
                        if (isSelected) 0.25f else 0.70f,
                        0.5f,
                    )
                }
            }
        }

        // Draw translucent window glass panes last so interiors remain clearly visible
        if (glassQueue.isNotEmpty()) {
            GLES20.glDepthMask(false)
            for ((matCopy, pane) in glassQueue) {
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, matCopy, 0)
                handles.drawSimpleMesh(
                    pane, mvpMatrix, matCopy,
                    0.56f, 0.80f, 0.90f, 0.36f,
                    specular = 0.65f, shininess = 48f,
                )
            }
            GLES20.glDepthMask(true)
        }

        // Floor architectural grid on active ground elevation
        val activeBase = if (showAllLevels) project.activeLevel().elevationM else 0f
        val (gr, gg, gb) = colorLongToRgb(project.floorStyle.gridHex)
        roomGrid?.let {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, activeBase, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            handles.drawLines(
                it, mvpMatrix,
                if (rig.blueprintMode > 0.5f) rig.gridR else gr,
                if (rig.blueprintMode > 0.5f) rig.gridG else gg,
                if (rig.blueprintMode > 0.5f) rig.gridB else gb,
                if (rig.blueprintMode > 0.5f) 0.35f else 0.28f,
                1.5f,
            )
        }

        // Selection brackets around active piece
        val activeLevel = project.activeLevel()
        val selItem = activeLevel.items.firstOrNull { it.instanceId == selectedId }
        if (selItem != null) {
            val loaded = loadedModels[selItem.modelId]
            val w = (loaded?.widthM ?: 0.7f) * selItem.scale
            val d = (loaded?.depthM ?: 0.7f) * selItem.scale
            val selKey = "${String.format("%.2f", w)}_${String.format("%.2f", d)}"
            val brackets = selectionLineCache.getOrPut(selKey) {
                GeometryBuilder.createSelectionBrackets(w, d, y = 0.018f)
            }
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, selItem.x, activeBase + selItem.yOffset, selItem.z)
            Matrix.rotateM(modelMatrix, 0, selItem.rotationDeg, 0f, 1f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            handles.drawLines(brackets, mvpMatrix, 0.88f, 0.38f, 0.20f, 0.98f, 4.0f)
        }
    }

    private fun drawLevelWallsAndOpenings(
        project: RoomProject,
        level: FloorLevel,
        baseElev: Float,
        camX: Float,
        camZ: Float,
        wr: Float, wg: Float, wb: Float,
        tr: Float, tg: Float, tb: Float,
        blueprint: Boolean,
        allowCutaway: Boolean,
        glassQueue: MutableList<Pair<FloatArray, SimpleMeshBuffers>>,
    ) {
        val openingsByWall = level.openings.groupBy { it.wallId }
        val wallTex = if (blueprint) null else project.wallStyle.texturePath

        for (wall in level.walls) {
            val len = wall.length
            if (len < 0.1f) continue

            // Smart cutaway only for perimeter-like outer walls facing away from camera
            if (allowCutaway && isWallObstructingCamera(wall, project, camX, camZ)) {
                continue
            }

            val angleDeg = Math.toDegrees(wall.angleRad.toDouble()).toFloat()
            val ops = openingsByWall[wall.id].orEmpty().sortedBy { it.t }

            if (ops.isEmpty()) {
                drawWallBox(
                    cx = wall.centerX,
                    cz = wall.centerZ,
                    angleDeg = angleDeg,
                    yBase = baseElev,
                    localCenterOffset = 0f,
                    segLen = len,
                    segH = wall.height,
                    thick = wall.thickness,
                    r = wr, g = wg, b = wb,
                    texPath = wallTex,
                    tileSize = project.wallStyle.tileSizeM,
                )
                drawWallBox(
                    cx = wall.centerX,
                    cz = wall.centerZ,
                    angleDeg = angleDeg,
                    yBase = baseElev,
                    localCenterOffset = 0f,
                    segLen = len,
                    segH = 0.09f,
                    thick = wall.thickness + 0.024f,
                    r = tr, g = tg, b = tb,
                    texPath = null,
                    tileSize = 1f,
                )
            } else {
                // Split wall cleanly into solid segments around doors and windows!
                var cursor = 0f
                for (op in ops) {
                    val halfOp = op.widthM * 0.5f
                    val opCenter = (op.t * len).coerceIn(halfOp + 0.06f, len - halfOp - 0.06f)
                    val opStart = (opCenter - halfOp).coerceAtLeast(cursor)
                    val opEnd = (opCenter + halfOp).coerceAtMost(len)

                    // Left solid piece
                    if (opStart - cursor > 0.04f) {
                        val sLen = opStart - cursor
                        val mid = (cursor + opStart) * 0.5f - len * 0.5f
                        drawWallBox(wall.centerX, wall.centerZ, angleDeg, baseElev, mid, sLen, wall.height, wall.thickness, wr, wg, wb, wallTex, project.wallStyle.tileSizeM)
                        drawWallBox(wall.centerX, wall.centerZ, angleDeg, baseElev, mid, sLen, 0.09f, wall.thickness + 0.024f, tr, tg, tb, null, 1f)
                    }

                    val opWidth = (opEnd - opStart).coerceAtLeast(0.2f)
                    val opMid = (opStart + opEnd) * 0.5f - len * 0.5f
                    val topY = (op.elevationM + op.heightM).coerceAtMost(wall.height)

                    // Bottom sill piece (for windows)
                    if (op.elevationM > 0.04f) {
                        drawWallBox(wall.centerX, wall.centerZ, angleDeg, baseElev, opMid, opWidth, op.elevationM, wall.thickness, wr, wg, wb, wallTex, project.wallStyle.tileSizeM)
                    }
                    // Header lintel above opening
                    if (wall.height - topY > 0.04f) {
                        drawWallBox(wall.centerX, wall.centerZ, angleDeg, baseElev + topY, opMid, opWidth, wall.height - topY, wall.thickness, wr, wg, wb, wallTex, project.wallStyle.tileSizeM)
                    }

                    // Architectural frame & leaf / translucent glass pane
                    drawOpeningAssembly(
                        wall = wall,
                        angleDeg = angleDeg,
                        baseElev = baseElev,
                        op = op,
                        opMid = opMid,
                        opWidth = opWidth,
                        glassQueue = glassQueue,
                    )

                    cursor = opEnd
                }
                // Trailing right solid piece
                if (len - cursor > 0.04f) {
                    val sLen = len - cursor
                    val mid = (cursor + len) * 0.5f - len * 0.5f
                    drawWallBox(wall.centerX, wall.centerZ, angleDeg, baseElev, mid, sLen, wall.height, wall.thickness, wr, wg, wb, wallTex, project.wallStyle.tileSizeM)
                    drawWallBox(wall.centerX, wall.centerZ, angleDeg, baseElev, mid, sLen, 0.09f, wall.thickness + 0.024f, tr, tg, tb, null, 1f)
                }
            }
        }
    }

    private fun drawOpeningAssembly(
        wall: WallSegment,
        angleDeg: Float,
        baseElev: Float,
        op: WallOpening,
        opMid: Float,
        opWidth: Float,
        glassQueue: MutableList<Pair<FloatArray, SimpleMeshBuffers>>,
    ) {
        val frameR = 0.24f; val frameG = 0.20f; val frameB = 0.17f
        val frameT = 0.055f
        val frameD = wall.thickness + 0.03f
        val opH = op.heightM.coerceAtMost(wall.height - op.elevationM)

        // Left & right jambs
        drawWallBox(wall.centerX, wall.centerZ, angleDeg, baseElev + op.elevationM, opMid - opWidth * 0.5f + frameT * 0.5f, frameT, opH, frameD, frameR, frameG, frameB, null, 1f)
        drawWallBox(wall.centerX, wall.centerZ, angleDeg, baseElev + op.elevationM, opMid + opWidth * 0.5f - frameT * 0.5f, frameT, opH, frameD, frameR, frameG, frameB, null, 1f)
        // Top header frame
        drawWallBox(wall.centerX, wall.centerZ, angleDeg, baseElev + op.elevationM + opH - frameT, opMid, opWidth, frameT, frameD, frameR, frameG, frameB, null, 1f)

        if (op.type.isDoor) {
            val leafR = 0.58f; val leafG = 0.42f; val leafB = 0.28f
            val leafThick = if (op.type.name.contains("SLIDING")) 0.045f else 0.055f
            drawWallBox(
                wall.centerX, wall.centerZ, angleDeg,
                baseElev + op.elevationM,
                opMid,
                (opWidth - frameT * 2f).coerceAtLeast(0.1f),
                (opH - frameT).coerceAtLeast(0.2f),
                leafThick,
                leafR, leafG, leafB, null, 1f,
            )
            // Metallic door handle
            drawWallBox(
                wall.centerX, wall.centerZ, angleDeg,
                baseElev + op.elevationM + 0.96f,
                opMid + opWidth * 0.28f,
                0.08f, 0.035f, leafThick + 0.08f,
                0.82f, 0.78f, 0.68f, null, 1f,
            )
        } else {
            // Window sill & center mullion
            drawWallBox(wall.centerX, wall.centerZ, angleDeg, baseElev + op.elevationM, opMid, opWidth + 0.04f, 0.045f, frameD + 0.05f, 0.88f, 0.86f, 0.82f, null, 1f)
            drawWallBox(wall.centerX, wall.centerZ, angleDeg, baseElev + op.elevationM, opMid, 0.04f, opH, 0.05f, frameR, frameG, frameB, null, 1f)

            // Queue translucent glass pane
            val matCopy = FloatArray(16)
            Matrix.setIdentityM(matCopy, 0)
            Matrix.translateM(matCopy, 0, wall.centerX, baseElev + op.elevationM, wall.centerZ)
            Matrix.rotateM(matCopy, 0, -angleDeg, 0f, 1f, 0f)
            Matrix.translateM(matCopy, 0, opMid, 0f, 0f)
            val glassMesh = getCachedBox(opWidth - frameT * 2f, opH - frameT, 0.02f, 1f)
            glassQueue.add(matCopy to glassMesh)
        }
    }

    private fun drawWallBox(
        cx: Float, cz: Float,
        angleDeg: Float,
        yBase: Float,
        localCenterOffset: Float,
        segLen: Float,
        segH: Float,
        thick: Float,
        r: Float, g: Float, b: Float,
        texPath: String?,
        tileSize: Float,
    ) {
        val mesh = getCachedBox(segLen, segH, thick, tileSize)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, cx, yBase, cz)
        Matrix.rotateM(modelMatrix, 0, -angleDeg, 0f, 1f, 0f)
        if (localCenterOffset != 0f) {
            Matrix.translateM(modelMatrix, 0, localCenterOffset, 0f, 0f)
        }
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        handles.drawSimpleMesh(
            mesh, mvpMatrix, modelMatrix,
            r, g, b, 1f,
            specular = 0.04f, shininess = 8f,
            assetTexturePath = texPath, assets = assets,
        )
    }

    private fun getCachedBox(w: Float, h: Float, d: Float, tile: Float): SimpleMeshBuffers {
        val key = "${String.format("%.2f", w)}_${String.format("%.2f", h)}_${String.format("%.2f", d)}_${String.format("%.1f", tile)}"
        return wallMeshCache.getOrPut(key) {
            GeometryBuilder.createBox(w.coerceAtLeast(0.02f), h.coerceAtLeast(0.02f), d.coerceAtLeast(0.02f), 0f, tile)
        }
    }

    private fun isWallObstructingCamera(wall: WallSegment, project: RoomProject, camX: Float, camZ: Float): Boolean {
        val hw = project.widthM * 0.42f
        val hd = project.depthM * 0.42f
        val cx = wall.centerX
        val cz = wall.centerZ
        val isHorizontal = abs(wall.x2 - wall.x1) > abs(wall.z2 - wall.z1)
        if (isHorizontal) {
            if (cz < -hd && camZ < cz - 0.15f) return true
            if (cz > hd && camZ > cz + 0.15f) return true
        } else {
            if (cx < -hw && camX < cx - 0.15f) return true
            if (cx > hw && camX > cx + 0.15f) return true
        }
        return false
    }
}
