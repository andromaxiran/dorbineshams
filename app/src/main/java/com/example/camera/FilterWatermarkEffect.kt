package com.example.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.util.Size
import android.view.Surface
import androidx.camera.core.CameraEffect
import androidx.camera.core.SurfaceOutput
import androidx.camera.core.SurfaceProcessor
import androidx.camera.core.SurfaceRequest
import com.example.core.CameraFilter
import com.example.core.WatermarkCorner
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicReference

/**
 * Real-time GPU OpenGL ES 2.0 SurfaceProcessor for CameraX PREVIEW and VIDEO_CAPTURE.
 * Runs the active 4x5 ColorMatrix shader on the camera OES stream and alpha-blends
 * the Persian Canvas watermark card bitmap directly into both preview and recorded MP4 video.
 */
class FilterWatermarkEffect(
    private val context: Context,
    private val onError: (Throwable) -> Unit,
) : SurfaceProcessor {

    companion object {
        private const val TAG = "FilterWatermarkEffect"

        private const val CAMERA_VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec4 aTexCoord;
            uniform mat4 uTexMatrix;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = (uTexMatrix * aTexCoord).xy;
            }
        """

        private const val CAMERA_FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTexCoord;
            uniform samplerExternalOES uTexture;
            uniform vec3 uRowR;
            uniform vec3 uRowG;
            uniform vec3 uRowB;
            uniform vec3 uOffset;
            void main() {
                vec4 src = texture2D(uTexture, vTexCoord);
                vec3 c = src.rgb;
                float r = clamp(dot(c, uRowR) + uOffset.r, 0.0, 1.0);
                float g = clamp(dot(c, uRowG) + uOffset.g, 0.0, 1.0);
                float b = clamp(dot(c, uRowB) + uOffset.b, 0.0, 1.0);
                gl_FragColor = vec4(r, g, b, 1.0);
            }
        """

        // Lightweight passthrough shader used when NATURAL filter is selected (no matrix math per pixel)
        private const val CAMERA_PASSTHROUGH_FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTexCoord;
            uniform samplerExternalOES uTexture;
            void main() {
                gl_FragColor = texture2D(uTexture, vTexCoord);
            }
        """

        private const val OVERLAY_VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = aTexCoord;
            }
        """

        private const val OVERLAY_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec2 vTexCoord;
            uniform sampler2D uOverlayTex;
            void main() {
                gl_FragColor = texture2D(uOverlayTex, vTexCoord);
            }
        """

        private val FULL_QUAD_COORDS = floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, 1f,
        )

        private val FULL_TEX_COORDS = floatArrayOf(
            0f, 0f,
            1f, 0f,
            0f, 1f,
            1f, 1f,
        )
    }

    private val glThread = HandlerThread("ShamsCamGL").apply { start() }
    val glHandler = Handler(glThread.looper)
    val glExecutor = Executor { command -> glHandler.post(command) }

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglConfig: EGLConfig? = null
    private var pbufferSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    private var cameraProgram = 0
    private var passthroughProgram = 0
    private var overlayProgram = 0
    private var cameraTexId = 0
    private var overlayTexId = 0

    private var aCamPos = 0
    private var aCamTex = 0
    private var uTexMatrix = 0
    private var uRowR = 0
    private var uRowG = 0
    private var uRowB = 0
    private var uOffset = 0

    private var aPassPos = 0
    private var aPassTex = 0
    private var uPassTexMatrix = 0

    private var aOvPos = 0
    private var aOvTex = 0
    private var uOverlayTex = 0

    private val fullQuadBuf: FloatBuffer = createFloatBuffer(FULL_QUAD_COORDS)
    private val fullTexBuf: FloatBuffer = createFloatBuffer(FULL_TEX_COORDS)
    private val overlayQuadBuf: FloatBuffer = createFloatBuffer(FloatArray(8))
    private val overlayTexBuf: FloatBuffer = createFloatBuffer(
        floatArrayOf(
            0f, 1f,
            1f, 1f,
            0f, 0f,
            1f, 0f,
        ),
    )

    private val surfaceTexMatrix = FloatArray(16)
    private val outputTexMatrix = FloatArray(16)

    private var inputSurfaceTexture: SurfaceTexture? = null
    private var inputSurface: Surface? = null
    private val outputSurfaces = mutableMapOf<SurfaceOutput, EGLSurface>()

    @Volatile
    private var currentFilter: CameraFilter = CameraFilter.NATURAL

    @Volatile
    private var watermarkEnabled: Boolean = true

    @Volatile
    private var watermarkCorner: WatermarkCorner = WatermarkCorner.BOTTOM_START

    @Volatile
    private var watermarkScale: Float = 0.85f

    @Volatile
    private var deviceRotationDegrees: Int = 0

    @Volatile
    private var videoSensorToDisplayDeg: Int = 0

    @Volatile
    private var recordingStartDeviceDeg: Int? = null

    @Volatile
    private var recordingBaseSensorToDisplayDeg: Int? = null

    private val pendingWatermarkBitmap = AtomicReference<Bitmap?>(null)

    @Volatile
    private var clearWatermarkPending: Boolean = false
    private var watermarkTexWidth = 0
    private var watermarkTexHeight = 0
    private var lastOverlayKey: String = ""
    private val reusableQuadArray = FloatArray(8)
    private var isInitialized = false
    private var isReleased = false

    fun createCameraEffect(targets: Int = CameraEffect.PREVIEW or CameraEffect.VIDEO_CAPTURE): CameraEffect {
        return object : CameraEffect(
            targets,
            glExecutor,
            this,
            { throwable ->
                Log.e(TAG, "CameraEffect error", throwable)
                onError(throwable)
            },
        ) {}
    }

    fun setFilter(filter: CameraFilter) {
        currentFilter = filter
    }

    fun setWatermarkEnabled(enabled: Boolean, corner: WatermarkCorner) {
        watermarkEnabled = enabled
        watermarkCorner = corner
    }

    fun setWatermarkScale(scale: Float) {
        watermarkScale = scale.coerceIn(0.55f, 1.35f)
    }

    fun setDeviceRotationDegrees(rotationDegrees: Int) {
        deviceRotationDegrees = ((rotationDegrees % 360) + 360) % 360
    }

    fun setVideoSensorToDisplayDegrees(rotationDegrees: Int) {
        videoSensorToDisplayDeg = ((rotationDegrees % 360) + 360) % 360
    }

    fun onRecordingStarted(deviceRotationDeg: Int, sensorToDisplayDeg: Int) {
        val normDevice = ((deviceRotationDeg % 360) + 360) % 360
        val normSensor = ((sensorToDisplayDeg % 360) + 360) % 360
        deviceRotationDegrees = normDevice
        videoSensorToDisplayDeg = normSensor
        recordingStartDeviceDeg = normDevice
        recordingBaseSensorToDisplayDeg = normSensor
    }

    fun onRecordingStopped() {
        recordingStartDeviceDeg = null
        recordingBaseSensorToDisplayDeg = null
    }

    fun updateWatermarkBitmap(bitmap: Bitmap?) {
        if (bitmap == null) {
            clearWatermarkBitmap()
            return
        }
        if (isReleased) {
            bitmap.recycle()
            return
        }
        clearWatermarkPending = false
        val previous = pendingWatermarkBitmap.getAndSet(bitmap)
        if (previous != null && previous !== bitmap && !previous.isRecycled) {
            previous.recycle()
        }
    }

    fun clearWatermarkBitmap() {
        clearWatermarkPending = true
        val previous = pendingWatermarkBitmap.getAndSet(null)
        if (previous != null && !previous.isRecycled) {
            previous.recycle()
        }
    }

    override fun onInputSurface(request: SurfaceRequest) {
        if (isReleased) {
            request.willNotProvideSurface()
            return
        }
        try {
            ensureGlInitialized()
            inputSurfaceTexture?.let { old ->
                old.setOnFrameAvailableListener(null)
                old.release()
                inputSurfaceTexture = null
            }
            inputSurface?.let { old ->
                old.release()
                inputSurface = null
            }
            val resolution: Size = request.resolution
            val st = SurfaceTexture(cameraTexId).apply {
                setDefaultBufferSize(resolution.width, resolution.height)
                setOnFrameAvailableListener({ renderFrame() }, glHandler)
            }
            val surface = Surface(st)
            inputSurfaceTexture = st
            inputSurface = surface
            request.provideSurface(surface, glExecutor) {
                st.setOnFrameAvailableListener(null)
                st.release()
                surface.release()
                if (inputSurfaceTexture === st) inputSurfaceTexture = null
                if (inputSurface === surface) inputSurface = null
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to initialize GL input surface", t)
            request.willNotProvideSurface()
            onError(t)
        }
    }

    override fun onOutputSurface(surfaceOutput: SurfaceOutput) {
        if (isReleased) {
            surfaceOutput.close()
            return
        }
        try {
            ensureGlInitialized()
            val surface = surfaceOutput.getSurface(glExecutor) {
                surfaceOutput.close()
                outputSurfaces.remove(surfaceOutput)?.let { eglSurf ->
                    if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglSurf != EGL14.EGL_NO_SURFACE) {
                        EGL14.eglDestroySurface(eglDisplay, eglSurf)
                    }
                }
            }
            if (!surface.isValid) {
                surfaceOutput.close()
                return
            }
            val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
            val eglSurf = EGL14.eglCreateWindowSurface(eglDisplay, eglConfig, surface, surfaceAttribs, 0)
            if (eglSurf == null || eglSurf == EGL14.EGL_NO_SURFACE) {
                throw IllegalStateException("eglCreateWindowSurface failed: ${EGL14.eglGetError()}")
            }
            outputSurfaces[surfaceOutput] = eglSurf
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to create EGL output surface", t)
            surfaceOutput.close()
            onError(t)
        }
    }

    private fun renderFrame() {
        val st = inputSurfaceTexture ?: return
        if (isReleased || !isInitialized) return
        try {
            st.updateTexImage()
            st.getTransformMatrix(surfaceTexMatrix)

            // Clear or upload refreshed Persian watermark card bitmap (race-free atomic handoff)
            if (clearWatermarkPending) {
                clearWatermarkPending = false
                watermarkTexWidth = 0
                watermarkTexHeight = 0
                lastOverlayKey = ""
            }
            val pending = pendingWatermarkBitmap.getAndSet(null)
            if (pending != null && !pending.isRecycled) {
                uploadOverlayTexture(pending)
                pending.recycle()
            }

            if (outputSurfaces.isEmpty()) return

            val filter = currentFilter
            val usePassthrough = filter == CameraFilter.NATURAL
            val filterMatrix = filter.matrix
            val timestamp = st.timestamp

            for ((output, eglSurface) in outputSurfaces.entries) {
                if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                    continue
                }
                val size = output.size
                GLES20.glViewport(0, 0, size.width, size.height)

                output.updateTransformMatrix(outputTexMatrix, surfaceTexMatrix)

                // Draw filtered (or zero-overhead passthrough) camera stream filling the entire viewport
                GLES20.glDisable(GLES20.GL_BLEND)
                if (usePassthrough) {
                    GLES20.glUseProgram(passthroughProgram)
                    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                    GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTexId)

                    fullQuadBuf.position(0)
                    GLES20.glEnableVertexAttribArray(aPassPos)
                    GLES20.glVertexAttribPointer(aPassPos, 2, GLES20.GL_FLOAT, false, 0, fullQuadBuf)

                    fullTexBuf.position(0)
                    GLES20.glEnableVertexAttribArray(aPassTex)
                    GLES20.glVertexAttribPointer(aPassTex, 2, GLES20.GL_FLOAT, false, 0, fullTexBuf)

                    GLES20.glUniformMatrix4fv(uPassTexMatrix, 1, false, outputTexMatrix, 0)
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

                    GLES20.glDisableVertexAttribArray(aPassPos)
                    GLES20.glDisableVertexAttribArray(aPassTex)
                } else {
                    GLES20.glUseProgram(cameraProgram)
                    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                    GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTexId)

                    fullQuadBuf.position(0)
                    GLES20.glEnableVertexAttribArray(aCamPos)
                    GLES20.glVertexAttribPointer(aCamPos, 2, GLES20.GL_FLOAT, false, 0, fullQuadBuf)

                    fullTexBuf.position(0)
                    GLES20.glEnableVertexAttribArray(aCamTex)
                    GLES20.glVertexAttribPointer(aCamTex, 2, GLES20.GL_FLOAT, false, 0, fullTexBuf)

                    GLES20.glUniformMatrix4fv(uTexMatrix, 1, false, outputTexMatrix, 0)
                    GLES20.glUniform3f(uRowR, filterMatrix[0], filterMatrix[1], filterMatrix[2])
                    GLES20.glUniform3f(uRowG, filterMatrix[5], filterMatrix[6], filterMatrix[7])
                    GLES20.glUniform3f(uRowB, filterMatrix[10], filterMatrix[11], filterMatrix[12])
                    GLES20.glUniform3f(
                        uOffset,
                        filterMatrix[4] / 255f,
                        filterMatrix[9] / 255f,
                        filterMatrix[14] / 255f,
                    )

                    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                    GLES20.glDisableVertexAttribArray(aCamPos)
                    GLES20.glDisableVertexAttribArray(aCamTex)
                }

                // Draw lightweight Persian watermark quad upright on recorded video frames
                val isVideoTarget = (output.targets and CameraEffect.VIDEO_CAPTURE) != 0
                if (isVideoTarget && watermarkEnabled && watermarkTexWidth > 0 && watermarkTexHeight > 0) {
                    val baseRotCw = computeBufferToDisplayCwDegrees(output)
                    drawWatermarkOverlay(size.width, size.height, baseRotCw)
                }

                EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, timestamp)
                EGL14.eglSwapBuffers(eglDisplay, eglSurface)
            }

            if (pbufferSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglMakeCurrent(eglDisplay, pbufferSurface, pbufferSurface, eglContext)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "renderFrame error", t)
        }
    }

    /**
     * Computes the clockwise rotation (0/90/180/270) required to display the output video buffer
     * upright, using CameraX's [SurfaceOutput.getSensorToBufferTransform] and CameraInfo's
     * sensor-to-display rotation angle.
     */
    private fun computeBufferToDisplayCwDegrees(output: SurfaceOutput): Int {
        val sensorToDisplayDeg = recordingBaseSensorToDisplayDeg ?: videoSensorToDisplayDeg
        val rad = Math.toRadians(-sensorToDisplayDeg.toDouble())
        // Unit "DOWN" vector in upright display space mapped back into camera sensor space (Y-down)
        val dx = kotlin.math.cos(rad).toFloat()
        val dy = kotlin.math.sin(rad).toFloat()
        // rotateCW(-theta) applied to (0, 1) -> (sin(theta), cos(theta)) = (-dy, dx)
        val vec = floatArrayOf(-dy, dx)
        output.sensorToBufferTransform.mapVectors(vec)
        val angleDeg = Math.toDegrees(kotlin.math.atan2(vec[1].toDouble(), vec[0].toDouble())) - 90.0
        val snapped = (Math.round(-angleDeg / 90.0).toInt() * 90)
        return ((snapped % 360) + 360) % 360
    }

    private fun drawWatermarkOverlay(
        surfaceWidth: Int,
        surfaceHeight: Int,
        baseOutputRotationCw: Int,
    ) {
        // Combine VideoCapture's locked output rotation with any rotation that happened mid-recording
        val baseRotCw = ((baseOutputRotationCw % 360) + 360) % 360
        val startDeg = recordingStartDeviceDeg
        val extraDelta = if (startDeg != null) {
            ((deviceRotationDegrees - startDeg) + 360) % 360
        } else {
            0
        }
        val rotCw = (baseRotCw + extraDelta) % 360
        val corner = watermarkCorner
        val userScale = watermarkScale.coerceIn(0.55f, 1.35f)
        val overlayKey = "$surfaceWidth|$surfaceHeight|$rotCw|${corner.ordinal}|$userScale|$watermarkTexWidth|$watermarkTexHeight"

        if (overlayKey != lastOverlayKey) {
            lastOverlayKey = overlayKey
            val isSwapped = rotCw == 90 || rotCw == 270
            val displayW = if (isSwapped) surfaceHeight.toFloat() else surfaceWidth.toFloat()
            val displayH = if (isSwapped) surfaceWidth.toFloat() else surfaceHeight.toFloat()
            val shortEdge = displayW.coerceAtMost(displayH)

            // Generous safe margins — extra bottom margin prevents clipping on tall/cropped displays & video players
            val marginSide = (shortEdge * 0.08f).coerceAtLeast(40f)
            val marginTop = (shortEdge * 0.08f).coerceAtLeast(40f)
            val marginBottom = (shortEdge * 0.135f).coerceAtLeast(72f)
            val safeW = (displayW - marginSide * 2f).coerceAtLeast(100f)
            val safeH = (displayH - marginTop - marginBottom).coerceAtLeast(80f)

            val baseCardWidth = if (displayW > displayH) shortEdge * 0.50f else shortEdge * 0.48f
            val aspect = watermarkTexHeight.toFloat() / watermarkTexWidth.toFloat()

            // Clamp strictly within safe inner box (both width and height) even at maximum user scale
            var targetWidthPx = (baseCardWidth * userScale).coerceIn(120f, safeW * 0.80f)
            var targetHeightPx = targetWidthPx * aspect
            val maxAllowedHeight = safeH * 0.34f
            if (targetHeightPx > maxAllowedHeight) {
                val shrink = maxAllowedHeight / targetHeightPx
                targetHeightPx = maxAllowedHeight
                targetWidthPx *= shrink
            }

            // Compute upright display-space rect (origin bottom-left, x right, y up)
            // RTL mapping: START = right side, END = left side
            val rawLeft: Float
            val rawBottom: Float
            when (corner) {
                WatermarkCorner.BOTTOM_START -> {
                    rawLeft = displayW - targetWidthPx - marginSide
                    rawBottom = marginBottom
                }
                WatermarkCorner.BOTTOM_END -> {
                    rawLeft = marginSide
                    rawBottom = marginBottom
                }
                WatermarkCorner.TOP_START -> {
                    rawLeft = displayW - targetWidthPx - marginSide
                    rawBottom = displayH - targetHeightPx - marginTop
                }
                WatermarkCorner.TOP_END -> {
                    rawLeft = marginSide
                    rawBottom = displayH - targetHeightPx - marginTop
                }
            }
            val maxLeft = (displayW - targetWidthPx - marginSide).coerceAtLeast(marginSide)
            val maxBottom = (displayH - targetHeightPx - marginTop).coerceAtLeast(marginBottom)
            val dLeft = rawLeft.coerceIn(marginSide, maxLeft)
            val dBottom = rawBottom.coerceIn(marginBottom, maxBottom)
            val dRight = dLeft + targetWidthPx
            val dTop = dBottom + targetHeightPx

            // Normalize into upright display coordinates [0..1]
            val uL = (dLeft / displayW).coerceIn(0f, 1f)
            val uR = (dRight / displayW).coerceIn(0f, 1f)
            val vB = (dBottom / displayH).coerceIn(0f, 1f)
            val vT = (dTop / displayH).coerceIn(0f, 1f)

            // Map upright display corners (BL, BR, TL, TR) back into raw buffer NDC space
            val pBL = displayToBufferNdc(uL, vB, rotCw)
            val pBR = displayToBufferNdc(uR, vB, rotCw)
            val pTL = displayToBufferNdc(uL, vT, rotCw)
            val pTR = displayToBufferNdc(uR, vT, rotCw)

            reusableQuadArray[0] = pBL.first
            reusableQuadArray[1] = pBL.second
            reusableQuadArray[2] = pBR.first
            reusableQuadArray[3] = pBR.second
            reusableQuadArray[4] = pTL.first
            reusableQuadArray[5] = pTL.second
            reusableQuadArray[6] = pTR.first
            reusableQuadArray[7] = pTR.second
            overlayQuadBuf.position(0)
            overlayQuadBuf.put(reusableQuadArray)
            overlayQuadBuf.position(0)
        }
        overlayQuadBuf.position(0)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        GLES20.glUseProgram(overlayProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, overlayTexId)
        GLES20.glUniform1i(uOverlayTex, 1)

        GLES20.glEnableVertexAttribArray(aOvPos)
        GLES20.glVertexAttribPointer(aOvPos, 2, GLES20.GL_FLOAT, false, 0, overlayQuadBuf)

        overlayTexBuf.position(0)
        GLES20.glEnableVertexAttribArray(aOvTex)
        GLES20.glVertexAttribPointer(aOvTex, 2, GLES20.GL_FLOAT, false, 0, overlayTexBuf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(aOvPos)
        GLES20.glDisableVertexAttribArray(aOvTex)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    /**
     * Converts normalized upright display coordinates (du: left->right, dv: bottom->top)
     * into raw OpenGL buffer NDC [-1..1] accounting for clockwise MP4 playback rotation.
     */
    private fun displayToBufferNdc(du: Float, dv: Float, rotationCwDeg: Int): Pair<Float, Float> {
        val (bu, bv) = when (rotationCwDeg) {
            90 -> (1f - dv) to du
            180 -> (1f - du) to (1f - dv)
            270 -> dv to (1f - du)
            else -> du to dv
        }
        return (bu * 2f - 1f) to (bv * 2f - 1f)
    }

    private fun uploadOverlayTexture(bitmap: Bitmap) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, overlayTexId)
        if (bitmap.width == watermarkTexWidth && bitmap.height == watermarkTexHeight) {
            // Fast path: reuse allocated GPU texture storage when dimensions match
            GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, bitmap)
        } else {
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
            watermarkTexWidth = bitmap.width
            watermarkTexHeight = bitmap.height
        }
    }

    private fun ensureGlInitialized() {
        if (isInitialized) return

        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
            throw IllegalStateException("Unable to get EGL14 display")
        }
        val version = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
            throw IllegalStateException("Unable to initialize EGL14")
        }

        val recordableAttribs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL_RECORDABLE_ANDROID, 1,
            EGL14.EGL_NONE,
        )
        val standardAttribs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        val choseRecordable = EGL14.eglChooseConfig(
            eglDisplay,
            recordableAttribs,
            0,
            configs,
            0,
            1,
            numConfigs,
            0,
        ) && numConfigs[0] > 0 && configs[0] != null
        if (!choseRecordable) {
            val choseStandard = EGL14.eglChooseConfig(
                eglDisplay,
                standardAttribs,
                0,
                configs,
                0,
                1,
                numConfigs,
                0,
            ) && numConfigs[0] > 0 && configs[0] != null
            if (!choseStandard) {
                throw IllegalStateException("Unable to find RGB8888 EGL config")
            }
        }
        eglConfig = configs[0]

        val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
        if (eglContext == EGL14.EGL_NO_CONTEXT) {
            throw IllegalStateException("Unable to create EGL context")
        }

        val pbufAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
        pbufferSurface = EGL14.eglCreatePbufferSurface(eglDisplay, eglConfig, pbufAttribs, 0)
        EGL14.eglMakeCurrent(eglDisplay, pbufferSurface, pbufferSurface, eglContext)

        cameraProgram = linkProgram(CAMERA_VERTEX_SHADER, CAMERA_FRAGMENT_SHADER)
        aCamPos = GLES20.glGetAttribLocation(cameraProgram, "aPosition")
        aCamTex = GLES20.glGetAttribLocation(cameraProgram, "aTexCoord")
        uTexMatrix = GLES20.glGetUniformLocation(cameraProgram, "uTexMatrix")
        uRowR = GLES20.glGetUniformLocation(cameraProgram, "uRowR")
        uRowG = GLES20.glGetUniformLocation(cameraProgram, "uRowG")
        uRowB = GLES20.glGetUniformLocation(cameraProgram, "uRowB")
        uOffset = GLES20.glGetUniformLocation(cameraProgram, "uOffset")

        passthroughProgram = linkProgram(CAMERA_VERTEX_SHADER, CAMERA_PASSTHROUGH_FRAGMENT_SHADER)
        aPassPos = GLES20.glGetAttribLocation(passthroughProgram, "aPosition")
        aPassTex = GLES20.glGetAttribLocation(passthroughProgram, "aTexCoord")
        uPassTexMatrix = GLES20.glGetUniformLocation(passthroughProgram, "uTexMatrix")

        overlayProgram = linkProgram(OVERLAY_VERTEX_SHADER, OVERLAY_FRAGMENT_SHADER)
        aOvPos = GLES20.glGetAttribLocation(overlayProgram, "aPosition")
        aOvTex = GLES20.glGetAttribLocation(overlayProgram, "aTexCoord")
        uOverlayTex = GLES20.glGetUniformLocation(overlayProgram, "uOverlayTex")

        val texIds = IntArray(2)
        GLES20.glGenTextures(2, texIds, 0)
        cameraTexId = texIds[0]
        overlayTexId = texIds[1]

        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTexId)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        isInitialized = true
    }

    private fun linkProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val info = GLES20.glGetProgramInfoLog(prog)
            GLES20.glDeleteProgram(prog)
            throw IllegalStateException("Program link failed: $info")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val info = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw IllegalStateException("Shader compile failed: $info")
        }
        return shader
    }

    private fun createFloatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }

    fun release() {
        isReleased = true
        glHandler.post {
            inputSurfaceTexture?.setOnFrameAvailableListener(null)
            inputSurfaceTexture?.release()
            inputSurfaceTexture = null
            inputSurface?.release()
            inputSurface = null

            for ((out, eglSurf) in outputSurfaces) {
                if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglSurf != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, eglSurf)
                }
                out.close()
            }
            outputSurfaces.clear()

            pendingWatermarkBitmap.getAndSet(null)?.takeIf { !it.isRecycled }?.recycle()

            if (isInitialized && eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(
                    eglDisplay,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT,
                )
                if (pbufferSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, pbufferSurface)
                }
                if (eglContext != EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(eglDisplay, eglContext)
                }
                EGL14.eglTerminate(eglDisplay)
            }
            eglDisplay = EGL14.EGL_NO_DISPLAY
            eglContext = EGL14.EGL_NO_CONTEXT
            pbufferSurface = EGL14.EGL_NO_SURFACE
            isInitialized = false
            glThread.quitSafely()
        }
    }
}

private const val EGL_RECORDABLE_ANDROID = 0x3142
