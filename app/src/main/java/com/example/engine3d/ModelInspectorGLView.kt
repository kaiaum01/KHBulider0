package com.example.engine3d

import android.annotation.SuppressLint
import android.content.Context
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
import com.example.data.model.LightingPreset
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Composable
fun ModelInspectorGLView(
    modelData: LoadedModelData?,
    lightingPreset: LightingPreset,
    autoRotate: Boolean,
    showBounds: Boolean,
    resetTrigger: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val darkTheme = isSystemInDarkTheme()
    val glView = remember { InspectorSurfaceView(context) }

    LaunchedEffect(modelData, lightingPreset, autoRotate, showBounds, darkTheme) {
        glView.renderer.updateState(
            modelData = modelData,
            preset = lightingPreset,
            autoRotate = autoRotate,
            showBounds = showBounds,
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
private class InspectorSurfaceView(context: Context) : GLSurfaceView(context) {
    val renderer = InspectorRenderer()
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

private class InspectorRenderer : GLSurfaceView.Renderer {
    private val handles = GLProgramHandles()
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    @Volatile private var currentModel: LoadedModelData? = null
    @Volatile private var lightingPreset = LightingPreset.STUDIO
    @Volatile private var autoRotate = true
    @Volatile private var showBounds = false
    @Volatile private var darkTheme = false

    @Volatile private var yawDeg = 38f
    @Volatile private var pitchDeg = 22f
    @Volatile private var distanceFactor = 2.0f

    private var plinthDisc: SimpleMeshBuffers? = null
    private var plinthRing: LineBuffers? = null
    private var floorGrid: LineBuffers? = null
    private var boundsCacheModelId: String? = null
    private var boundsLines: LineBuffers? = null

    private var lastFrameNanos = System.nanoTime()

    fun updateState(
        modelData: LoadedModelData?,
        preset: LightingPreset,
        autoRotate: Boolean,
        showBounds: Boolean,
        darkTheme: Boolean,
    ) {
        this.currentModel = modelData
        this.lightingPreset = preset
        this.autoRotate = autoRotate
        this.showBounds = showBounds
        this.darkTheme = darkTheme
    }

    fun orbitBy(dYaw: Float, dPitch: Float) {
        yawDeg = (yawDeg - dYaw) % 360f
        pitchDeg = (pitchDeg + dPitch).coerceIn(-5f, 82f)
    }

    fun zoomBy(factor: Float) {
        distanceFactor = (distanceFactor * factor).coerceIn(1.05f, 4.5f)
    }

    fun resetCamera() {
        yawDeg = 38f
        pitchDeg = 22f
        distanceFactor = 2.0f
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        handles.init()
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        plinthDisc = GeometryBuilder.createCircleDisc(radius = 1.0f, segments = 48, y = -0.004f)
        plinthRing = GeometryBuilder.createCircleRing(radius = 1.02f, segments = 64, y = 0.002f)
        floorGrid = GeometryBuilder.createGrid(width = 6f, depth = 6f, step = 0.5f, y = -0.006f)
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(projMatrix, 0, 42f, ratio, 0.05f, 60f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1e9f).coerceIn(0f, 0.08f)
        lastFrameNanos = now

        if (autoRotate) {
            yawDeg = (yawDeg + dt * 18f) % 360f
        }

        val rig = lightingPreset.toRig(darkTheme)
        GLES20.glClearColor(rig.bgR, rig.bgG, rig.bgB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val model = currentModel
        val focusDim = model?.maxDimM?.coerceAtLeast(0.25f) ?: 1.2f
        val targetY = (model?.heightM ?: 0.8f) * 0.45f
        val camDist = focusDim * distanceFactor

        val yawRad = Math.toRadians(yawDeg.toDouble())
        val pitchRad = Math.toRadians(pitchDeg.toDouble())
        val camX = (cos(pitchRad) * sin(yawRad) * camDist).toFloat()
        val camY = (sin(pitchRad) * camDist + targetY).toFloat().coerceAtLeast(0.12f)
        val camZ = (cos(pitchRad) * cos(yawRad) * camDist).toFloat()

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, targetY, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(handles.meshProgram)
        handles.applyLightingRig(rig, camX, camY, camZ)

        // Studio plinth scaled softly to model footprint
        val plinthScale = max(0.35f, (model?.let { max(it.widthM, it.depthM) } ?: 1f) * 0.78f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.scaleM(modelMatrix, 0, plinthScale, 1f, plinthScale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        plinthDisc?.let {
            handles.drawSimpleMesh(it, mvpMatrix, modelMatrix, rig.plinthR, rig.plinthG, rig.plinthB, 1f, 0.04f, 8f)
        }

        // Actual 3D OBJ model
        if (model != null) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            handles.drawLoadedModel(model, mvpMatrix, modelMatrix, 0f)
        }

        // Architectural lines: floor grid + plinth ring + optional bounding box
        floorGrid?.let {
            val gridScale = max(0.45f, focusDim * 0.9f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.scaleM(modelMatrix, 0, gridScale, 1f, gridScale)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            handles.drawLines(it, mvpMatrix, rig.gridR, rig.gridG, rig.gridB, rig.gridA, 1.5f)
        }

        plinthRing?.let {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.scaleM(modelMatrix, 0, plinthScale, 1f, plinthScale)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            handles.drawLines(it, mvpMatrix, rig.gridR, rig.gridG, rig.gridB, (rig.gridA * 1.8f).coerceAtMost(0.75f), 2.5f)
        }

        if (showBounds && model != null) {
            if (boundsCacheModelId != model.modelId) {
                boundsCacheModelId = model.modelId
                boundsLines = GeometryBuilder.createBoundingBoxLines(model.widthM, model.heightM, model.depthM)
            }
            boundsLines?.let {
                handles.drawLines(it, vpMatrix, 0.78f, 0.39f, 0.24f, 0.92f, 3f)
            }
        }
    }
}
