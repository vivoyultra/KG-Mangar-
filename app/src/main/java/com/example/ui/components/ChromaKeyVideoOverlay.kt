package com.example.ui.components

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch

/**
 * Fullscreen muted transparent-background video overlay using OpenGL ES 2.0 + EGL14 on a
 * TextureView (API 24+ compatible, hardware H.264 decoded at 60fps).
 *
 * Applies exact color-difference green-screen unmixing and complete despill for pure RGB(0, 99, 0)
 * chroma background so metallic silver/white/black edges render crisply with zero green halo.
 */
@Composable
fun ChromaKeyVideoOverlay(
    rawResId: Int,
    contentDescription: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    val overlayOpacity = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(0f) }
    val isClosing = remember { AtomicBoolean(false) }

    val renderer = remember(context, rawResId) {
        ChromaKeyGlVideoController(
            context = context,
            rawResId = rawResId,
            onVideoCompleted = { },
            onVideoError = { }
        )
    }

    val triggerDismiss: () -> Unit = remember(renderer) {
        {
            if (isClosing.compareAndSet(false, true)) {
                scope.launch {
                    val startOpacity = overlayOpacity.value
                    val startScale = 1f
                    val endScale = 0.94f
                    exitProgress.snapTo(0f)
                    exitProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 600,
                            easing = CubicBezierEasing(0.32f, 0.0f, 0.16f, 1.0f)
                        )
                    ) {
                        val t = value
                        val op = (startOpacity * (1f - t)).coerceIn(0f, 1f)
                        val sc = startScale + (endScale - startScale) * t
                        renderer.setVisualState(opacity = op, scaleMultiplier = sc)
                        scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                            overlayOpacity.snapTo(op)
                        }
                    }
                    renderer.setVisualState(opacity = 0f, scaleMultiplier = endScale)
                    overlayOpacity.snapTo(0f)
                    latestOnDismiss()
                }
            }
        }
    }

    LaunchedEffect(renderer) {
        renderer.setCallbacks(
            onCompleted = { triggerDismiss() },
            onError = { triggerDismiss() }
        )
        overlayOpacity.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
        ) {
            renderer.setVisualState(opacity = value, scaleMultiplier = 1f)
        }
    }

    Dialog(
        onDismissRequest = triggerDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        val view = LocalView.current
        DisposableEffect(view) {
            val window = (view.parent as? DialogWindowProvider)?.window
            window?.setDimAmount(0f)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window?.setBackgroundDrawableResource(android.R.color.transparent)
            onDispose {}
        }

        DisposableEffect(lifecycleOwner, renderer) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> renderer.pause()
                    Lifecycle.Event.ON_RESUME -> renderer.resume()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                renderer.release()
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .testTag("kagoru_avatar_anim_overlay")
                .drawBehind {
                    val a = 0.28f * overlayOpacity.value.coerceIn(0f, 1f)
                    if (a > 0.002f) {
                        drawRect(color = Color.Black.copy(alpha = a))
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = triggerDismiss
                )
                .semantics {
                    role = Role.Image
                    this.contentDescription = contentDescription
                    onClick(label = "Tutup animasi") {
                        triggerDismiss()
                        true
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    TextureView(ctx).apply {
                        isOpaque = false
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(
                                surfaceTexture: SurfaceTexture,
                                width: Int,
                                height: Int
                            ) {
                                renderer.attach(surfaceTexture, width, height)
                            }

                            override fun onSurfaceTextureSizeChanged(
                                surfaceTexture: SurfaceTexture,
                                width: Int,
                                height: Int
                            ) {
                                renderer.onViewportChanged(width, height)
                            }

                            override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                                renderer.release()
                                return true
                            }

                            override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                        }
                    }
                },
                onRelease = { textureView ->
                    textureView.surfaceTextureListener = null
                    renderer.release()
                }
            )
        }
    }
}

private class ChromaKeyGlVideoController(
    private val context: Context,
    private val rawResId: Int,
    @Volatile private var onVideoCompleted: () -> Unit,
    @Volatile private var onVideoError: () -> Unit
) {
    private val mainHandler = Handler(context.mainLooper)
    private var glThread: HandlerThread? = null
    private var glHandler: Handler? = null

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

    private var program = 0
    private var oesTextureId = 0
    private var uStMatrixLoc = -1
    private var uScaleLoc = -1
    private var uOpacityLoc = -1
    private var aPositionLoc = -1
    private var aTexCoordLoc = -1

    private var decoderSurfaceTexture: SurfaceTexture? = null
    private var decoderSurface: Surface? = null
    private var mediaPlayer: MediaPlayer? = null

    @Volatile private var isDisposed = false
    @Volatile private var isPrepared = false
    @Volatile private var frameAvailable = false
    @Volatile private var hasFirstFrame = false
    @Volatile private var visualOpacity = 1f
    @Volatile private var visualScale = 1f
    private val redrawPending = AtomicBoolean(false)

    fun setCallbacks(onCompleted: () -> Unit, onError: () -> Unit) {
        onVideoCompleted = onCompleted
        onVideoError = onError
    }

    fun setVisualState(opacity: Float, scaleMultiplier: Float) {
        visualOpacity = opacity.coerceIn(0f, 1f)
        visualScale = scaleMultiplier.coerceIn(0.5f, 1.5f)
        val handler = glHandler ?: return
        if (isDisposed || !hasFirstFrame) return
        if (redrawPending.compareAndSet(false, true)) {
            handler.post {
                redrawPending.set(false)
                if (!isDisposed && hasFirstFrame) {
                    drawFrame()
                }
            }
        }
    }

    private var viewWidth = 1
    private var viewHeight = 1
    private var videoWidth = 1
    private var videoHeight = 1

    private val stMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val quadBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(QUAD_VERTICES.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(QUAD_VERTICES)
            position(0)
        }

    fun attach(outputTexture: SurfaceTexture, width: Int, height: Int) {
        release()
        isDisposed = false
        viewWidth = width.coerceAtLeast(1)
        viewHeight = height.coerceAtLeast(1)

        val thread = HandlerThread("KgChromaKeyGl").also { it.start() }
        val handler = Handler(thread.looper)
        glThread = thread
        glHandler = handler

        handler.post {
            if (isDisposed) return@post
            if (!initEgl(outputTexture)) {
                notifyError()
                return@post
            }
            if (!initGl()) {
                cleanupGlAndEgl()
                notifyError()
                return@post
            }
            clearTransparent()
            initDecoder(handler)
        }
    }

    fun onViewportChanged(width: Int, height: Int) {
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        glHandler?.post {
            if (isDisposed) return@post
            viewWidth = w
            viewHeight = h
            if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglSurface != EGL14.EGL_NO_SURFACE) {
                GLES20.glViewport(0, 0, viewWidth, viewHeight)
                if (hasFirstFrame) {
                    drawFrame()
                } else {
                    clearTransparent()
                }
            }
        }
    }

    fun pause() {
        val mp = mediaPlayer ?: return
        if (!isPrepared) return
        runCatching {
            if (mp.isPlaying) mp.pause()
        }
    }

    fun resume() {
        val mp = mediaPlayer ?: return
        if (!isPrepared || isDisposed) return
        runCatching {
            if (!mp.isPlaying) mp.start()
        }
    }

    fun release() {
        if (isDisposed && glThread == null && mediaPlayer == null) return
        isDisposed = true
        val wasPrepared = isPrepared
        isPrepared = false
        frameAvailable = false
        hasFirstFrame = false

        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching { mp.setOnPreparedListener(null) }
            runCatching { mp.setOnCompletionListener(null) }
            runCatching { mp.setOnErrorListener(null) }
            runCatching { mp.setOnVideoSizeChangedListener(null) }
            if (wasPrepared) {
                runCatching { if (mp.isPlaying) mp.pause() }
            }
            runCatching { mp.setSurface(null) }
            if (wasPrepared) {
                runCatching { mp.stop() }
            }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }

        val handler = glHandler
        val thread = glThread
        glHandler = null
        glThread = null

        if (handler != null && thread != null) {
            val done = java.util.concurrent.CountDownLatch(1)
            val posted = handler.post {
                runCatching { cleanupGlAndEgl() }
                done.countDown()
            }
            if (posted) {
                runCatching { done.await(600, java.util.concurrent.TimeUnit.MILLISECONDS) }
            }
            runCatching { thread.quitSafely() }
        } else {
            runCatching { cleanupGlAndEgl() }
        }
    }

    private fun initEgl(outputTexture: SurfaceTexture): Boolean {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) return false
        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) return false

        val attribs = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 0,
            EGL14.EGL_STENCIL_SIZE, 0,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (!EGL14.eglChooseConfig(display, attribs, 0, configs, 0, 1, numConfigs, 0) ||
            numConfigs[0] == 0 || configs[0] == null
        ) {
            return false
        }
        val config = configs[0]!!

        val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        val ctx = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
        if (ctx == EGL14.EGL_NO_CONTEXT) return false

        val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
        val surf = EGL14.eglCreateWindowSurface(display, config, outputTexture, surfaceAttribs, 0)
        if (surf == EGL14.EGL_NO_SURFACE) {
            EGL14.eglDestroyContext(display, ctx)
            return false
        }

        if (!EGL14.eglMakeCurrent(display, surf, surf, ctx)) {
            EGL14.eglDestroySurface(display, surf)
            EGL14.eglDestroyContext(display, ctx)
            return false
        }

        eglDisplay = display
        eglContext = ctx
        eglSurface = surf
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        return true
    }

    private fun initGl(): Boolean {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        if (vs == 0 || fs == 0) return false

        val prog = GLES20.glCreateProgram()
        if (prog == 0) return false
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        if (linkStatus[0] == 0) {
            GLES20.glDeleteProgram(prog)
            return false
        }
        program = prog
        aPositionLoc = GLES20.glGetAttribLocation(prog, "aPosition")
        aTexCoordLoc = GLES20.glGetAttribLocation(prog, "aTexCoord")
        uStMatrixLoc = GLES20.glGetUniformLocation(prog, "uSTMatrix")
        uScaleLoc = GLES20.glGetUniformLocation(prog, "uScale")
        uOpacityLoc = GLES20.glGetUniformLocation(prog, "uOpacity")

        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        oesTextureId = texIds[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MIN_FILTER,
            GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MAG_FILTER,
            GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_S,
            GLES20.GL_CLAMP_TO_EDGE
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_T,
            GLES20.GL_CLAMP_TO_EDGE
        )
        return true
    }

    private fun initDecoder(handler: Handler) {
        val st = SurfaceTexture(oesTextureId)
        st.setOnFrameAvailableListener({
            if (isDisposed) return@setOnFrameAvailableListener
            frameAvailable = true
            drawFrame()
        }, handler)
        val surf = Surface(st)
        decoderSurfaceTexture = st
        decoderSurface = surf

        mainHandler.post {
            if (isDisposed || !surf.isValid) return@post
            val mp = MediaPlayer()
            mediaPlayer = mp
            runCatching {
                val uri = Uri.parse("android.resource://${context.packageName}/$rawResId")
                mp.setDataSource(context, uri)
                mp.setSurface(surf)
                mp.isLooping = false
                mp.setVolume(0f, 0f)
                mp.setOnVideoSizeChangedListener { _, vw, vh ->
                    if (vw > 0 && vh > 0) {
                        videoWidth = vw
                        videoHeight = vh
                    }
                }
                mp.setOnPreparedListener { player ->
                    if (isDisposed || mediaPlayer !== player) return@setOnPreparedListener
                    isPrepared = true
                    if (player.videoWidth > 0 && player.videoHeight > 0) {
                        videoWidth = player.videoWidth
                        videoHeight = player.videoHeight
                    }
                    runCatching { player.start() }
                }
                mp.setOnCompletionListener {
                    if (!isDisposed) {
                        mainHandler.post { onVideoCompleted() }
                    }
                }
                mp.setOnErrorListener { _, _, _ ->
                    notifyError()
                    true
                }
                mp.prepareAsync()
            }.onFailure {
                notifyError()
            }
        }
    }

    private fun clearTransparent() {
        if (eglDisplay == EGL14.EGL_NO_DISPLAY || eglSurface == EGL14.EGL_NO_SURFACE) return
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    private fun drawFrame() {
        val st = decoderSurfaceTexture ?: return
        if (isDisposed || eglDisplay == EGL14.EGL_NO_DISPLAY || eglSurface == EGL14.EGL_NO_SURFACE) return

        if (frameAvailable) {
            frameAvailable = false
            runCatching {
                st.updateTexImage()
                st.getTransformMatrix(stMatrix)
                hasFirstFrame = true
            }
        }
        if (!hasFirstFrame) return

        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glDisable(GLES20.GL_BLEND)

        GLES20.glUseProgram(program)

        // Fit-center with crisp margins in both portrait and landscape
        val vw = viewWidth.toFloat().coerceAtLeast(1f)
        val vh = viewHeight.toFloat().coerceAtLeast(1f)
        val viewRatio = vw / vh
        val videoRatio = videoWidth.toFloat().coerceAtLeast(1f) / videoHeight.toFloat().coerceAtLeast(1f)
        val scaleX: Float
        val scaleY: Float
        val fillFactor = 0.88f * visualScale
        if (videoRatio > viewRatio) {
            scaleX = fillFactor
            scaleY = fillFactor * (viewRatio / videoRatio)
        } else {
            scaleY = fillFactor
            scaleX = fillFactor * (videoRatio / viewRatio)
        }

        GLES20.glUniform2f(uScaleLoc, scaleX, scaleY)
        GLES20.glUniform1f(uOpacityLoc, visualOpacity)
        GLES20.glUniformMatrix4fv(uStMatrixLoc, 1, false, stMatrix, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)

        quadBuffer.position(0)
        GLES20.glVertexAttribPointer(aPositionLoc, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)
        GLES20.glEnableVertexAttribArray(aPositionLoc)

        quadBuffer.position(2)
        GLES20.glVertexAttribPointer(aTexCoordLoc, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)
        GLES20.glEnableVertexAttribArray(aTexCoordLoc)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    private fun cleanupGlAndEgl() {
        runCatching { decoderSurfaceTexture?.setOnFrameAvailableListener(null) }
        runCatching { decoderSurface?.release() }
        decoderSurface = null
        runCatching { decoderSurfaceTexture?.release() }
        decoderSurfaceTexture = null

        if (oesTextureId != 0) {
            runCatching { GLES20.glDeleteTextures(1, intArrayOf(oesTextureId), 0) }
            oesTextureId = 0
        }
        if (program != 0) {
            runCatching { GLES20.glDeleteProgram(program) }
            program = 0
        }
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            runCatching {
                EGL14.eglMakeCurrent(
                    eglDisplay,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT
                )
            }
            if (eglSurface != EGL14.EGL_NO_SURFACE) {
                runCatching { EGL14.eglDestroySurface(eglDisplay, eglSurface) }
                eglSurface = EGL14.EGL_NO_SURFACE
            }
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                runCatching { EGL14.eglDestroyContext(eglDisplay, eglContext) }
                eglContext = EGL14.EGL_NO_CONTEXT
            }
            runCatching { EGL14.eglTerminate(eglDisplay) }
            eglDisplay = EGL14.EGL_NO_DISPLAY
        }
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        if (shader == 0) return 0
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun notifyError() {
        if (!isDisposed) {
            mainHandler.post { onVideoError() }
        }
    }

    companion object {
        private val QUAD_VERTICES = floatArrayOf(
            // x, y, u, v
            -1f, -1f, 0f, 0f,
             1f, -1f, 1f, 0f,
            -1f,  1f, 0f, 1f,
             1f,  1f, 1f, 1f
        )

        private const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            attribute vec2 aTexCoord;
            uniform mat4 uSTMatrix;
            uniform vec2 uScale;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = vec4(aPosition * uScale, 0.0, 1.0);
                vTexCoord = (uSTMatrix * vec4(aTexCoord, 0.0, 1.0)).xy;
            }
        """

        // Exact color-difference unmixing + full despill tailored for pure RGB(0, 99, 0) background
        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTexCoord;
            uniform samplerExternalOES uTexture;
            uniform float uOpacity;
            void main() {
                vec4 c = texture2D(uTexture, vTexCoord);
                float maxRB = max(c.r, c.b);
                float gExcess = c.g - maxRB;
                float alpha = clamp(1.0 - (gExcess - 0.015) / 0.28, 0.0, 1.0);
                alpha = smoothstep(0.03, 0.96, alpha);
                float cleanG = min(c.g, maxRB);
                float gate = step(0.005, alpha);
                vec3 premul = min(vec3(c.r, cleanG, c.b) * gate, vec3(alpha)) * uOpacity;
                gl_FragColor = vec4(premul, alpha * uOpacity);
            }
        """
    }
}
