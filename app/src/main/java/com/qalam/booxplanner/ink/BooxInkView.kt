package com.qalam.booxplanner.ink

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.onyx.android.sdk.data.note.TouchPoint
import com.onyx.android.sdk.pen.RawInputCallback
import com.onyx.android.sdk.pen.TouchHelper
import com.onyx.android.sdk.pen.data.TouchPointList
import com.qalam.booxplanner.model.EraserMode
import com.qalam.booxplanner.model.InkStroke
import com.qalam.booxplanner.model.PaperTemplate
import com.qalam.booxplanner.model.PenTool
import com.qalam.booxplanner.model.StrokePoint
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Ultra-fast BOOX Note Air 6C (300 PPI Kaleido 3 E-Ink + Wacom EMR) native handwriting SurfaceView.
 *
 * Architecture engineered for zero-lag writing AND zero-lag erasing:
 * 1. **Onyx BOOX Hardware Raw Pen SDK (`TouchHelper`)**:
 *    - Pure opaque Kaleido 3 ink (pure `Color.BLACK` 0xFF000000 to prevent green subpixel fringing).
 *    - Hardware `STROKE_STYLE_DASH` for **Selection Lasso Eraser** (~15ms hardware trail, zero software
 *      redraws while circling; single localized clean clear on pen-up!).
 *    - Localized `onPenUpRefresh(refreshRect)` blitting (never blits the full 4.6MP canvas mid-writing).
 *    - `setFilterRepeatMovePoint(true)` to eliminate redundant stationary samples.
 * 2. **Localized Clipped Dirty-Rect DU Eraser (Regular Partial & Whole-Stroke)**:
 *    - Cached per-stroke bounding boxes (`strokeBounds`) for O(1) spatial culling.
 *    - Swept segment-capsule hit testing so fast eraser drags never skip thin strokes.
 *    - Coalesced 35ms dirty-rect clipped redraws (clears & redraws ONLY the tiny erased box, NEVER the
 *      whole page, and NEVER tears down Onyx raw input mid-drag!) + ultra-fast `UpdateMode.DU` refresh.
 */
class BooxInkView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : SurfaceView(context, attrs, defStyleAttr), SurfaceHolder.Callback {

    // Active tool configuration (pure Color.BLACK default for crisp Kaleido 3 ink)
    private var activeTool: PenTool = PenTool.PEN
    private var activeColorInt: Int = Color.BLACK
    private var activeWidthDp: Float = 2.8f
    private var activeEraserMode: EraserMode = EraserMode.REGULAR
    private var activeEraserWidthDp: Float = 20f
    private var paperTemplate: PaperTemplate = PaperTemplate.ARABIC_RULED
    private var isRtlLayout: Boolean = false
    private var stylusOnly: Boolean = false

    // Backing offscreen bitmaps
    private var templateBitmap: Bitmap? = null
    private var templateCanvas: Canvas? = null
    private var inkBitmap: Bitmap? = null
    private var inkCanvas: Canvas? = null
    private var isSurfaceReady = false

    // Strokes, cached bounding boxes (1:1 with strokes), & Undo/Redo stacks
    private val strokes = mutableListOf<InkStroke>()
    private val strokeBounds = mutableListOf<StrokeEraserEngine.BoundsBox?>()
    private val undoStack = ArrayDeque<List<InkStroke>>()
    private val redoStack = ArrayDeque<List<InkStroke>>()

    // Active fallback touch state
    private var isDrawing = false
    private var effectiveTool: PenTool = PenTool.PEN
    private var activePointerId: Int = MotionEvent.INVALID_POINTER_ID
    private val currentPoints = ArrayList<StrokePoint>(128)
    private var lastX = 0f
    private var lastY = 0f
    private var lastMidX = 0f
    private var lastMidY = 0f
    private var smoothedPressure = 0.5f

    // Fallback software Selection Lasso state (non-BOOX devices only)
    private val fallbackLassoPoints = ArrayList<Pair<Float, Float>>(128)
    private val fallbackLassoPath = Path()
    private var isFallbackLassoActive = false
    private var lastFallbackLassoBlitMs = 0L
    private var pendingFallbackLassoRect: Rect? = null

    // Onyx BOOX Hardware Native Raw Pen SDK state
    private var touchHelper: TouchHelper? = null
    private var isOnyxRawActive = false
    private var isOverlayPaused = false
    private var isImeVisible = false
    private var hasWindowFocusState = true
    private val maxOnyxPressure: Float = BooxEpdHelper.getMaxTouchPressure()
    private val rawStrokeBuffer = ArrayList<StrokePoint>(256)
    private val lastAppliedLimitRect = Rect()

    // Thread-safe raw Lasso buffer (used while Onyx hardware renders STROKE_STYLE_DASH at 15ms!)
    private val rawLassoLock = Any()
    private val rawLassoPoints = ArrayList<Pair<Float, Float>>(256)
    @Volatile
    private var isRawLassoActive = false

    // Coalesced high-speed Regular/Stroke Eraser batching (zero full-page redraws!)
    private val eraseQueueLock = Any()
    private val pendingEraseSamples = ArrayList<Pair<Float, Float>>(64)
    private var eraseFlushScheduled = false
    private var isHardwareTailEraseGesture = false
    private var hasLastErasePos = false
    private var lastEraseX = 0f
    private var lastEraseY = 0f
    private var erasedInCurrentGesture = false
    private var gestureEraseUnionRect: Rect? = null

    private val density: Float = resources.displayMetrics.density.coerceAtLeast(1f)

    // Pre-allocated drawing objects
    private val penPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val highlighterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val lassoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFFB71C1C.toInt()
        strokeWidth = 2.2f * density
        pathEffect = DashPathEffect(floatArrayOf(8f * density, 6f * density), 0f)
    }
    private val tempSegmentPath = Path()
    private val qalamRibbonPath = Path()
    private val activeHighlighterPath = Path()
    private val dirtyRect = Rect()
    private val srcRect = Rect()
    private val dstRect = Rect()

    // Qalam 38-degree oblique Arabic reed nib unit vector
    private val qalamCos = cos(Math.toRadians(38.0)).toFloat()
    private val qalamSin = sin(Math.toRadians(38.0)).toFloat()

    // Debounced save machinery
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingSaveRunnable: Runnable? = null
    private var hasUnsavedChanges = false
    private var currentPageKey: String = ""
    private var lastFingerHintMs: Long = 0L
    @Volatile
    private var lastStylusActivityMs: Long = 0L

    // Callbacks
    var onToolbarStateChanged: ((canUndo: Boolean, canRedo: Boolean, strokeCount: Int) -> Unit)? = null
    var onDebouncedSave: ((pageKey: String, template: PaperTemplate, strokesSnapshot: List<InkStroke>) -> Unit)? = null
    var onFingerRejectedHint: (() -> Unit)? = null
    var onHardwareInkStatusChanged: ((active: Boolean) -> Unit)? = null

    private val eraseFlushRunnable = Runnable {
        eraseFlushScheduled = false
        flushPendingEraseSamples(finalFlush = false)
    }

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        holder.addCallback(this)
        holder.setFormat(PixelFormat.OPAQUE)
        BooxEpdHelper.clearStaleTransientState()
        BooxEpdHelper.setFastDrawMode(this)

        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            val imeOpen = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (isImeVisible != imeOpen) {
                isImeVisible = imeOpen
                syncOnyxRawDrawingState()
            }
            insets
        }
    }

    fun configureTool(
        tool: PenTool,
        colorInt: Int,
        widthDp: Float,
        eraserMode: EraserMode = activeEraserMode,
        eraserWidthDp: Float = activeEraserWidthDp
    ) {
        val changed = activeTool != tool ||
            activeColorInt != colorInt ||
            activeWidthDp != widthDp ||
            activeEraserMode != eraserMode ||
            activeEraserWidthDp != eraserWidthDp

        activeTool = tool
        activeColorInt = colorInt
        activeWidthDp = widthDp
        activeEraserMode = eraserMode
        activeEraserWidthDp = eraserWidthDp
        if (changed) {
            applyOnyxToolConfig()
        }
    }

    fun setStylusOnly(enabled: Boolean) {
        if (stylusOnly != enabled) {
            stylusOnly = enabled
            runCatching { touchHelper?.enableFingerTouch(!enabled) }
        }
    }

    fun setRtlLayout(rtl: Boolean) {
        if (isRtlLayout != rtl) {
            isRtlLayout = rtl
            redrawTemplateBitmap()
            renderFullSurfaceAndResumeRaw(qualityRefresh = false)
        }
    }

    fun setPaperTemplate(template: PaperTemplate, triggerSave: Boolean = true) {
        if (paperTemplate != template) {
            paperTemplate = template
            redrawTemplateBitmap()
            renderFullSurfaceAndResumeRaw(qualityRefresh = true)
            if (triggerSave) {
                hasUnsavedChanges = true
                scheduleDebouncedSave()
            }
        }
    }

    fun setOverlayPaused(paused: Boolean) {
        if (isOverlayPaused == paused) return
        isOverlayPaused = paused
        syncOnyxRawDrawingState()
    }

    fun getPaperTemplate(): PaperTemplate = paperTemplate

    fun loadPage(pageKey: String, template: PaperTemplate, loadedStrokes: List<InkStroke>) {
        if (currentPageKey == pageKey && !hasUnsavedChanges && paperTemplate == template && strokes.size == loadedStrokes.size) {
            return
        }
        flushPendingSave()
        currentPageKey = pageKey
        paperTemplate = template
        strokes.clear()
        strokes.addAll(loadedStrokes)
        rebuildStrokeBounds()
        undoStack.clear()
        redoStack.clear()
        hasUnsavedChanges = false
        redrawTemplateBitmap()
        redrawAllInkToBitmap()
        renderFullSurfaceAndResumeRaw(qualityRefresh = true)
        notifyToolbarState()
    }

    fun getStrokesSnapshot(): List<InkStroke> = strokes.toList()

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.addLast(strokes.toList())
        if (redoStack.size > MAX_UNDO_STEPS) redoStack.removeFirst()
        val prev = undoStack.removeLast()
        strokes.clear()
        strokes.addAll(prev)
        rebuildStrokeBounds()
        redrawAllInkToBitmap()
        renderFullSurfaceAndResumeRaw(qualityRefresh = true)
        markDirtyAndScheduleSave()
        notifyToolbarState()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.addLast(strokes.toList())
        if (undoStack.size > MAX_UNDO_STEPS) undoStack.removeFirst()
        val next = redoStack.removeLast()
        strokes.clear()
        strokes.addAll(next)
        rebuildStrokeBounds()
        redrawAllInkToBitmap()
        renderFullSurfaceAndResumeRaw(qualityRefresh = true)
        markDirtyAndScheduleSave()
        notifyToolbarState()
    }

    fun clearPage() {
        if (strokes.isEmpty()) return
        pushUndoSnapshot()
        strokes.clear()
        strokeBounds.clear()
        redrawAllInkToBitmap()
        renderFullSurfaceAndResumeRaw(qualityRefresh = true)
        markDirtyAndScheduleSave()
        notifyToolbarState()
    }

    fun refreshScreenClean() {
        pauseRawDrawingInternal()
        redrawTemplateBitmap()
        redrawAllInkToBitmap()
        blitFullSurface()
        BooxEpdHelper.refreshFullClean(this)
        mainHandler.postDelayed({ syncOnyxRawDrawingState() }, 120L)
    }

    fun flushPendingSave() {
        pendingSaveRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingSaveRunnable = null
        if (hasUnsavedChanges && currentPageKey.isNotEmpty()) {
            hasUnsavedChanges = false
            onDebouncedSave?.invoke(currentPageKey, paperTemplate, strokes.toList())
        }
    }

    private fun rebuildStrokeBounds() {
        strokeBounds.clear()
        for (s in strokes) {
            strokeBounds.add(StrokeEraserEngine.computeStrokeBounds(s, density))
        }
    }

    // --- SurfaceHolder.Callback & Layout ---

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (changed) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && width > 0 && height > 0) {
                val band = (48f * density).toInt().coerceAtMost(width / 3)
                val bottomBand = (56f * density).toInt().coerceAtMost(height / 3)
                systemGestureExclusionRects = listOf(
                    Rect(0, height - bottomBand, width, height),
                    Rect(0, (height - 200 * density).toInt().coerceAtLeast(0), band, height),
                    Rect((width - band).coerceAtLeast(0), (height - 200 * density).toInt().coerceAtLeast(0), width, height)
                )
            }
            if (isSurfaceReady && isOnyxRawActive) {
                post { pushLimitRectAndResume() }
            }
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        isSurfaceReady = true
        if (width > 0 && height > 0) {
            ensureBitmaps(width, height)
            blitFullSurface()
            post { initOnyxRawDrawingIfSupported() }
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        isSurfaceReady = true
        if (width > 0 && height > 0) {
            ensureBitmaps(width, height)
            blitFullSurface()
            post { initOnyxRawDrawingIfSupported() }
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        isSurfaceReady = false
        mainHandler.removeCallbacks(eraseFlushRunnable)
        releaseOnyxRawDrawing()
        flushPendingSave()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        hasWindowFocusState = hasWindowFocus
        syncOnyxRawDrawingState()
    }

    override fun onDetachedFromWindow() {
        mainHandler.removeCallbacks(eraseFlushRunnable)
        releaseOnyxRawDrawing()
        flushPendingSave()
        super.onDetachedFromWindow()
    }

    // --- Onyx BOOX Native Hardware Raw Pen SDK Integration ---

    private fun computeCurrentLimitRect(): Rect {
        val r = Rect()
        val ok = getLocalVisibleRect(r)
        if (!ok || r.width() <= 0 || r.height() <= 0) {
            r.set(0, 0, width.coerceAtLeast(1), height.coerceAtLeast(1))
        }
        return r
    }

    private fun initOnyxRawDrawingIfSupported() {
        if (!BooxEpdHelper.isBooxDevice) {
            onHardwareInkStatusChanged?.invoke(false)
            return
        }
        if (width <= 0 || height <= 0 || !isSurfaceReady) return

        runCatching {
            val existing = touchHelper
            val limit = computeCurrentLimitRect()
            if (existing != null && isOnyxRawActive) {
                if (limit != lastAppliedLimitRect) pushLimitRectAndResume()
                onHardwareInkStatusChanged?.invoke(true)
                return
            }

            val helper = existing ?: TouchHelper.create(this, onyxRawCallback).also {
                touchHelper = it
            }
            lastAppliedLimitRect.set(limit)
            helper.setLimitRect(limit, emptyList())
            helper.enableSideBtnErase(true)
            helper.enableFingerTouch(!stylusOnly)
            helper.setFilterRepeatMovePoint(true)
            @Suppress("DEPRECATION")
            helper.setPenUpRefreshEnabled(true)
            helper.setPenUpRefreshTimeMs(1100)
            helper.openRawDrawing()
            isOnyxRawActive = true
            onHardwareInkStatusChanged?.invoke(true)
            syncOnyxRawDrawingState()
        }.onFailure {
            isOnyxRawActive = false
            touchHelper = null
            onHardwareInkStatusChanged?.invoke(false)
        }
    }

    private fun pushLimitRectAndResume() {
        val helper = touchHelper ?: return
        if (!isOnyxRawActive || !isSurfaceReady) return
        runCatching {
            val limit = computeCurrentLimitRect()
            lastAppliedLimitRect.set(limit)
            pauseRawDrawingInternal()
            helper.setLimitRect(limit, emptyList())
            syncOnyxRawDrawingState()
        }
    }

    /**
     * Pure opaque ARGB (0xFF000000 for black) so Kaleido 3 renders crisp monochrome black
     * with zero green CFA subpixel fringing.
     */
    private fun sanitizeOnyxOpaqueColor(colorInt: Int): Int {
        val rgb = colorInt and 0x00FFFFFF
        return if (rgb == 0x111111 || rgb == 0x000000) Color.BLACK else (rgb or (0xFF shl 24))
    }

    private fun applyOnyxToolConfig() {
        val helper = touchHelper ?: return
        runCatching {
            when (activeTool) {
                PenTool.PEN -> {
                    helper.setStrokeStyle(TouchHelper.STROKE_STYLE_FOUNTAIN)
                    helper.setStrokeColor(sanitizeOnyxOpaqueColor(activeColorInt))
                    helper.setStrokeWidth((activeWidthDp * density).coerceAtLeast(2.0f))
                    helper.setRawDrawingRenderEnabled(true)
                }
                PenTool.QALAM -> {
                    helper.setStrokeStyle(TouchHelper.STROKE_STYLE_SQUARE_PEN)
                    helper.setStrokeColor(sanitizeOnyxOpaqueColor(activeColorInt))
                    helper.setStrokeWidth((activeWidthDp * density).coerceAtLeast(3.5f))
                    helper.setRawDrawingRenderEnabled(true)
                }
                PenTool.HIGHLIGHTER -> {
                    helper.setStrokeStyle(TouchHelper.STROKE_STYLE_MARKER)
                    helper.setStrokeColor(sanitizeOnyxOpaqueColor(activeColorInt))
                    helper.setStrokeWidth((activeWidthDp * density).coerceAtLeast(10f))
                    helper.setRawDrawingRenderEnabled(true)
                }
                PenTool.ERASER -> {
                    if (activeEraserMode == EraserMode.SELECTION) {
                        // ZERO-LATENCY HARDWARE DASHED LASSO directly on BOOX EPD!
                        // Zero lockCanvas or software redraws while circling!
                        helper.setStrokeStyle(TouchHelper.STROKE_STYLE_DASH)
                        helper.setStrokeColor(0xFFB71C1C.toInt())
                        helper.setStrokeWidth((2.2f * density).coerceAtLeast(2.5f))
                        helper.setRawDrawingRenderEnabled(true)
                    } else {
                        // Regular / Whole-Stroke Eraser: no ink mark; localized DU clear handles visual feedback
                        helper.setRawDrawingRenderEnabled(false)
                    }
                }
            }
            helper.enableFingerTouch(!stylusOnly)
        }
    }

    private fun syncOnyxRawDrawingState() {
        val helper = touchHelper ?: return
        val shouldEnable = isOnyxRawActive && isSurfaceReady && hasWindowFocusState && !isOverlayPaused && !isImeVisible
        runCatching {
            if (shouldEnable) {
                val limit = computeCurrentLimitRect()
                if (limit != lastAppliedLimitRect) {
                    lastAppliedLimitRect.set(limit)
                    helper.setLimitRect(limit, emptyList())
                }
                helper.setRawDrawingEnabled(true)
                helper.setRawInputReaderEnable(true)
                applyOnyxToolConfig()
            } else {
                pauseRawDrawingInternal()
                blitFullSurface()
            }
        }
    }

    private fun pauseRawDrawingInternal() {
        val helper = touchHelper ?: return
        runCatching {
            helper.setRawDrawingRenderEnabled(false)
            helper.setRawInputReaderEnable(false)
            helper.setRawDrawingEnabled(false)
        }
    }

    private fun renderFullSurfaceAndResumeRaw(qualityRefresh: Boolean) {
        pauseRawDrawingInternal()
        blitFullSurface()
        if (qualityRefresh) {
            BooxEpdHelper.refreshQuality(this)
        }
        if (isOnyxRawActive && isSurfaceReady && hasWindowFocusState && !isOverlayPaused && !isImeVisible) {
            mainHandler.postDelayed({ syncOnyxRawDrawingState() }, 25L)
        }
    }

    /**
     * Localized clean clear + resume for Selection Lasso completion:
     * pauses raw drawing to dismiss the temporary hardware dashed trail, blits ONLY the
     * affected rect, polishes it cleanly, and resumes raw drawing immediately (no full-screen flash!).
     */
    private fun clearHardwareTrailInRectAndResume(region: Rect) {
        pauseRawDrawingInternal()
        val safeRect = clampRectToView(region)
        if (!safeRect.isEmpty) {
            blitDirtyRect(safeRect, refreshMode = DirtyRefreshMode.HANDWRITING_CLEAN)
        } else {
            blitFullSurface()
            BooxEpdHelper.refreshQuality(this)
        }
        if (isOnyxRawActive && isSurfaceReady && hasWindowFocusState && !isOverlayPaused && !isImeVisible) {
            mainHandler.postDelayed({ syncOnyxRawDrawingState() }, 20L)
        }
    }

    private fun releaseOnyxRawDrawing() {
        val helper = touchHelper ?: return
        runCatching {
            pauseRawDrawingInternal()
            helper.closeRawDrawing()
        }
        touchHelper = null
        isOnyxRawActive = false
        onHardwareInkStatusChanged?.invoke(false)
    }

    private val onyxRawCallback = object : RawInputCallback() {
        override fun onBeginRawDrawing(b: Boolean, touchPoint: TouchPoint?) {
            lastStylusActivityMs = System.currentTimeMillis()
            rawStrokeBuffer.clear()
            if (activeTool == PenTool.ERASER) {
                if (activeEraserMode == EraserMode.SELECTION) {
                    isRawLassoActive = true
                    synchronized(rawLassoLock) {
                        rawLassoPoints.clear()
                        touchPoint?.let { rawLassoPoints.add(it.x to it.y) }
                    }
                } else {
                    mainHandler.post { beginRubEraseGesture(isTailButton = false) }
                    touchPoint?.let { enqueueEraseSample(it.x, it.y) }
                }
                return
            }
            touchPoint?.let { rawStrokeBuffer.add(toStrokePoint(it)) }
        }

        override fun onRawDrawingTouchPointMoveReceived(touchPoint: TouchPoint?) {
            lastStylusActivityMs = System.currentTimeMillis()
            touchPoint ?: return
            if (activeTool == PenTool.ERASER) {
                if (activeEraserMode == EraserMode.SELECTION) {
                    if (isRawLassoActive) {
                        synchronized(rawLassoLock) {
                            val prev = rawLassoPoints.lastOrNull()
                            if (prev == null || hypot(touchPoint.x - prev.first, touchPoint.y - prev.second) >= 5f) {
                                rawLassoPoints.add(touchPoint.x to touchPoint.y)
                            }
                        }
                    }
                } else {
                    enqueueEraseSample(touchPoint.x, touchPoint.y)
                }
                return
            }
            rawStrokeBuffer.add(toStrokePoint(touchPoint))
        }

        override fun onRawDrawingTouchPointListReceived(plist: TouchPointList?) {
            lastStylusActivityMs = System.currentTimeMillis()
            val pts = plist?.points ?: return
            if (pts.isEmpty()) return

            if (activeTool == PenTool.ERASER) {
                if (activeEraserMode == EraserMode.SELECTION) {
                    // Capture full hardware-sampled polygon (highest fidelity, zero lag!)
                    synchronized(rawLassoLock) {
                        if (pts.size >= rawLassoPoints.size) {
                            rawLassoPoints.clear()
                            var lastPx = Float.NaN
                            var lastPy = Float.NaN
                            for (p in pts) {
                                if (lastPx.isNaN() || hypot(p.x - lastPx, p.y - lastPy) >= 4f) {
                                    rawLassoPoints.add(p.x to p.y)
                                    lastPx = p.x
                                    lastPy = p.y
                                }
                            }
                        }
                    }
                } else {
                    // Ensure any remaining points in the final hardware packet are queued
                    for (p in pts) enqueueEraseSample(p.x, p.y)
                }
                return
            }

            val captured = pts.map { toStrokePoint(it) }
            val toolSnap = activeTool
            val colorSnap = activeColorInt
            val widthSnap = activeWidthDp

            mainHandler.post {
                if (captured.isEmpty()) return@post
                pushUndoSnapshot()
                val stroke = InkStroke(
                    tool = toolSnap,
                    colorInt = colorSnap,
                    widthDp = widthSnap,
                    points = captured
                )
                strokes.add(stroke)
                strokeBounds.add(StrokeEraserEngine.computeStrokeBounds(stroke, density))
                inkCanvas?.let { drawFullStroke(it, stroke) }
                markDirtyAndScheduleSave()
                notifyToolbarState()
            }
        }

        override fun onEndRawDrawing(b: Boolean, touchPoint: TouchPoint?) {
            lastStylusActivityMs = System.currentTimeMillis()
            if (activeTool == PenTool.ERASER) {
                if (activeEraserMode == EraserMode.SELECTION) {
                    isRawLassoActive = false
                    val poly = synchronized(rawLassoLock) {
                        touchPoint?.let { rawLassoPoints.add(it.x to it.y) }
                        val copy = rawLassoPoints.toList()
                        rawLassoPoints.clear()
                        copy
                    }
                    mainHandler.post { finishRawSelectionLasso(poly) }
                } else {
                    touchPoint?.let { enqueueEraseSample(it.x, it.y) }
                    mainHandler.post { finishRubEraseGesture() }
                }
                return
            }

            if (rawStrokeBuffer.size == 1) {
                val singleDot = rawStrokeBuffer.toList()
                val toolSnap = activeTool
                val colorSnap = activeColorInt
                val widthSnap = activeWidthDp
                rawStrokeBuffer.clear()
                mainHandler.post {
                    val last = strokes.lastOrNull()
                    val alreadyAdded = last != null && last.points.size == 1 &&
                        hypot(last.points[0].x - singleDot[0].x, last.points[0].y - singleDot[0].y) < 2f
                    if (!alreadyAdded) {
                        pushUndoSnapshot()
                        val stroke = InkStroke(
                            tool = toolSnap,
                            colorInt = colorSnap,
                            widthDp = widthSnap,
                            points = singleDot
                        )
                        strokes.add(stroke)
                        strokeBounds.add(StrokeEraserEngine.computeStrokeBounds(stroke, density))
                        inkCanvas?.let { drawFullStroke(it, stroke) }
                        markDirtyAndScheduleSave()
                        notifyToolbarState()
                    }
                }
            } else {
                rawStrokeBuffer.clear()
            }
        }

        // Wacom Tail / Side-Button Hardware Eraser callbacks
        override fun onBeginRawErasing(b: Boolean, touchPoint: TouchPoint?) {
            lastStylusActivityMs = System.currentTimeMillis()
            mainHandler.post { beginRubEraseGesture(isTailButton = true) }
            touchPoint?.let { enqueueEraseSample(it.x, it.y) }
        }

        override fun onRawErasingTouchPointMoveReceived(touchPoint: TouchPoint?) {
            lastStylusActivityMs = System.currentTimeMillis()
            touchPoint ?: return
            enqueueEraseSample(touchPoint.x, touchPoint.y)
        }

        override fun onRawErasingTouchPointListReceived(plist: TouchPointList?) {
            lastStylusActivityMs = System.currentTimeMillis()
            val pts = plist?.points ?: return
            for (p in pts) enqueueEraseSample(p.x, p.y)
        }

        override fun onEndRawErasing(b: Boolean, touchPoint: TouchPoint?) {
            lastStylusActivityMs = System.currentTimeMillis()
            touchPoint?.let { enqueueEraseSample(it.x, it.y) }
            mainHandler.post { finishRubEraseGesture() }
        }

        override fun onPenUpRefresh(refreshRect: RectF?) {
            mainHandler.post {
                if (!isSurfaceReady || isDrawing || isFallbackLassoActive || isRawLassoActive) return@post
                if (refreshRect != null && !refreshRect.isEmpty && width > 0 && height > 0) {
                    val pad = (16f * density).toInt()
                    val r = clampRectToView(
                        Rect(
                            floor(refreshRect.left).toInt() - pad,
                            floor(refreshRect.top).toInt() - pad,
                            ceil(refreshRect.right).toInt() + pad,
                            ceil(refreshRect.bottom).toInt() + pad
                        )
                    )
                    if (!r.isEmpty) {
                        blitDirtyRect(r, refreshMode = DirtyRefreshMode.NONE)
                        return@post
                    }
                }
                blitFullSurface()
            }
        }
    }

    // --- Fast Coalesced Eraser Pipeline (Regular / Whole-Stroke / Hardware Lasso) ---

    private fun finishRawSelectionLasso(poly: List<Pair<Float, Float>>) {
        if (poly.isEmpty()) {
            renderFullSurfaceAndResumeRaw(qualityRefresh = false)
            return
        }
        // Compute polygon bounds so we ALWAYS clear the temporary hardware dashed lasso line
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for ((px, py) in poly) {
            if (px < minX) minX = px
            if (py < minY) minY = py
            if (px > maxX) maxX = px
            if (py > maxY) maxY = py
        }
        val trailPad = (16f * density).toInt()
        val clearRect = Rect(
            floor(minX).toInt() - trailPad,
            floor(minY).toInt() - trailPad,
            ceil(maxX).toInt() + trailPad,
            ceil(maxY).toInt() + trailPad
        )

        if (poly.size >= 3) {
            val res = StrokeEraserEngine.eraseInsideLasso(strokes, poly, density, strokeBounds)
            if (res.changed) {
                pushUndoSnapshot()
                strokes.clear()
                strokes.addAll(res.strokes)
                rebuildStrokeBounds()
                res.dirtyBounds?.let { b ->
                    clearRect.union(boundsToRect(b, padPx = (14f * density).toInt()))
                }
                val safeRect = clampRectToView(clearRect)
                if (!safeRect.isEmpty) {
                    redrawInkInClipRect(safeRect)
                } else {
                    redrawAllInkToBitmap()
                }
                markDirtyAndScheduleSave()
                notifyToolbarState()
            }
        }
        clearHardwareTrailInRectAndResume(clearRect)
    }

    private fun beginRubEraseGesture(isTailButton: Boolean) {
        isHardwareTailEraseGesture = isTailButton
        hasLastErasePos = false
        erasedInCurrentGesture = false
        gestureEraseUnionRect = null
        synchronized(eraseQueueLock) {
            pendingEraseSamples.clear()
        }
    }

    private fun enqueueEraseSample(x: Float, y: Float) {
        var shouldSchedule = false
        synchronized(eraseQueueLock) {
            val last = pendingEraseSamples.lastOrNull()
            if (last == null || hypot(x - last.first, y - last.second) >= 3f) {
                pendingEraseSamples.add(x to y)
            }
            if (!eraseFlushScheduled) {
                eraseFlushScheduled = true
                shouldSchedule = true
            }
        }
        if (shouldSchedule) {
            mainHandler.postDelayed(eraseFlushRunnable, ERASE_BLIT_INTERVAL_MS)
        }
    }

    private fun flushPendingEraseSamples(finalFlush: Boolean) {
        val batch: List<Pair<Float, Float>> = synchronized(eraseQueueLock) {
            if (pendingEraseSamples.isEmpty()) return
            val copy = pendingEraseSamples.toList()
            pendingEraseSamples.clear()
            copy
        }

        val effectiveMode = if (isHardwareTailEraseGesture && activeEraserMode == EraserMode.SELECTION) {
            EraserMode.REGULAR
        } else {
            activeEraserMode
        }
        if (effectiveMode == EraserMode.SELECTION) return

        val radiusPx = (activeEraserWidthDp * 0.5f * density).coerceAtLeast(6f * density)
        var batchDirtyRect: Rect? = null

        for ((x, y) in batch) {
            val x0 = if (hasLastErasePos) lastEraseX else x
            val y0 = if (hasLastErasePos) lastEraseY else y
            hasLastErasePos = true
            lastEraseX = x
            lastEraseY = y

            val res = when (effectiveMode) {
                EraserMode.REGULAR -> StrokeEraserEngine.erasePartialPointsAlongSegment(
                    strokes, x0, y0, x, y, radiusPx, density, strokeBounds
                )
                EraserMode.STROKE -> StrokeEraserEngine.eraseWholeStrokesAlongSegment(
                    strokes, x0, y0, x, y, radiusPx, density, strokeBounds
                )
                EraserMode.SELECTION -> continue
            }

            if (res.changed) {
                if (!erasedInCurrentGesture) {
                    pushUndoSnapshot()
                    erasedInCurrentGesture = true
                }
                strokes.clear()
                strokes.addAll(res.strokes)
                rebuildStrokeBounds()

                res.dirtyBounds?.let { b ->
                    val r = boundsToRect(b, padPx = (10f * density).toInt())
                    batchDirtyRect = if (batchDirtyRect == null) Rect(r) else batchDirtyRect!!.apply { union(r) }
                    gestureEraseUnionRect = if (gestureEraseUnionRect == null) Rect(r) else gestureEraseUnionRect!!.apply { union(r) }
                }
            }
        }

        val dirty = batchDirtyRect?.let { clampRectToView(it) }
        if (dirty != null && !dirty.isEmpty) {
            redrawInkInClipRect(dirty)
            // During active drag: fast DU partial clear WITHOUT pausing Onyx raw input!
            blitDirtyRect(
                dirty,
                refreshMode = if (finalFlush) DirtyRefreshMode.HANDWRITING_CLEAN else DirtyRefreshMode.FAST_DU
            )
        }
    }

    private fun finishRubEraseGesture() {
        mainHandler.removeCallbacks(eraseFlushRunnable)
        eraseFlushScheduled = false
        flushPendingEraseSamples(finalFlush = true)
        hasLastErasePos = false
        isHardwareTailEraseGesture = false

        if (erasedInCurrentGesture) {
            erasedInCurrentGesture = false
            val unionRect = gestureEraseUnionRect?.let { clampRectToView(it) }
            gestureEraseUnionRect = null
            if (unionRect != null && !unionRect.isEmpty) {
                // Single crisp localized polish over the erased region — NO full-screen flash!
                BooxEpdHelper.invalidateHandwritingRegion(this, unionRect.left, unionRect.top, unionRect.right, unionRect.bottom)
            }
            markDirtyAndScheduleSave()
            notifyToolbarState()
        }
    }

    private fun toStrokePoint(tp: TouchPoint): StrokePoint {
        val normP = if (tp.pressure > 1.0f) {
            (tp.pressure / maxOnyxPressure).coerceIn(0.05f, 1.0f)
        } else {
            tp.pressure.coerceIn(0.05f, 1.0f)
        }
        return StrokePoint(x = tp.x, y = tp.y, pressure = normP, timestamp = tp.timestamp)
    }

    // --- High-Speed Fallback Touch Handling (Finger & Non-BOOX Devices) ---

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val pointerIndex = event.actionIndex
        val toolType = event.getToolType(pointerIndex)

        if (toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER) {
            lastStylusActivityMs = System.currentTimeMillis()
        }

        // Smart palm rejection: silently ignore palms & touches while writing
        if (action == MotionEvent.ACTION_DOWN) {
            if (stylusOnly && toolType != MotionEvent.TOOL_TYPE_STYLUS && toolType != MotionEvent.TOOL_TYPE_ERASER) {
                if (toolType == MotionEvent.TOOL_TYPE_FINGER) {
                    val now = System.currentTimeMillis()
                    val isLikelyPalm = event.pointerCount > 1 ||
                        event.getTouchMajor(pointerIndex) > 34f * density ||
                        event.getSize(pointerIndex) > 0.14f
                    val recentlyUsedStylus = (now - lastStylusActivityMs) < 5000L
                    if (!isLikelyPalm && !recentlyUsedStylus && (now - lastFingerHintMs) > 25_000L) {
                        lastFingerHintMs = now
                        onFingerRejectedHint?.invoke()
                    }
                }
                return false
            }
        }

        // If Onyx hardware raw drawing handles stylus, never double-process stylus MotionEvents
        if (isOnyxRawActive && !isOverlayPaused &&
            (toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER)
        ) {
            return true
        }

        if (action == MotionEvent.ACTION_DOWN) {
            requestUnbufferedDispatch(event)
            parent?.requestDisallowInterceptTouchEvent(true)
        }

        when (action) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                val isHardwareEraser = toolType == MotionEvent.TOOL_TYPE_ERASER ||
                    (event.buttonState and MotionEvent.BUTTON_STYLUS_PRIMARY) != 0 ||
                    (event.buttonState and MotionEvent.BUTTON_STYLUS_SECONDARY) != 0

                effectiveTool = if (isHardwareEraser) PenTool.ERASER else activeTool
                isDrawing = true

                val x = event.x
                val y = event.y
                val rawPressure = extractPressure(event, 0)
                smoothedPressure = rawPressure

                if (effectiveTool == PenTool.ERASER) {
                    if (activeEraserMode == EraserMode.SELECTION && !isHardwareEraser) {
                        isFallbackLassoActive = true
                        fallbackLassoPoints.clear()
                        fallbackLassoPoints.add(x to y)
                        fallbackLassoPath.reset()
                        fallbackLassoPath.moveTo(x, y)
                        pendingFallbackLassoRect = null
                        lastFallbackLassoBlitMs = System.currentTimeMillis()
                    } else {
                        beginRubEraseGesture(isTailButton = isHardwareEraser)
                        enqueueEraseSample(x, y)
                    }
                } else {
                    currentPoints.clear()
                    currentPoints.add(StrokePoint(x, y, rawPressure))
                    lastX = x
                    lastY = y
                    lastMidX = x
                    lastMidY = y

                    when (effectiveTool) {
                        PenTool.PEN -> drawPenStartingDot(x, y, rawPressure)
                        PenTool.QALAM -> drawQalamStartingDab(x, y, rawPressure)
                        PenTool.HIGHLIGHTER -> {
                            configureHighlighterPaint(activeColorInt, activeWidthDp)
                            activeHighlighterPath.reset()
                            activeHighlighterPath.moveTo(x, y)
                            activeHighlighterPath.lineTo(x + 0.1f, y + 0.1f)
                            blitDirtySegment(x, y, x, y, activeWidthDp * density)
                        }
                        PenTool.ERASER -> Unit
                    }
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isDrawing) return false
                val idx = event.findPointerIndex(activePointerId)
                if (idx < 0) return false

                val hwEraser = event.getToolType(idx) == MotionEvent.TOOL_TYPE_ERASER ||
                    (event.buttonState and MotionEvent.BUTTON_STYLUS_PRIMARY) != 0 ||
                    (event.buttonState and MotionEvent.BUTTON_STYLUS_SECONDARY) != 0

                if (effectiveTool == PenTool.ERASER || hwEraser) {
                    if (isFallbackLassoActive) {
                        val hSize = event.historySize
                        for (h in 0 until hSize) {
                            appendFallbackLassoPoint(event.getHistoricalX(idx, h), event.getHistoricalY(idx, h))
                        }
                        appendFallbackLassoPoint(event.getX(idx), event.getY(idx))
                        maybeFlushFallbackLassoBlit()
                    } else {
                        val hSize = event.historySize
                        for (h in 0 until hSize) {
                            enqueueEraseSample(event.getHistoricalX(idx, h), event.getHistoricalY(idx, h))
                        }
                        enqueueEraseSample(event.getX(idx), event.getY(idx))
                    }
                    return true
                }

                var dirtyMinX = Float.MAX_VALUE
                var dirtyMinY = Float.MAX_VALUE
                var dirtyMaxX = -Float.MAX_VALUE
                var dirtyMaxY = -Float.MAX_VALUE
                var maxStrokePx = activeWidthDp * density

                val historySize = event.historySize
                for (h in 0 until historySize) {
                    val hx = event.getHistoricalX(idx, h)
                    val hy = event.getHistoricalY(idx, h)
                    val hp = normalizePressure(event.getHistoricalPressure(idx, h))
                    val px = processMoveSampleToBitmap(hx, hy, hp)
                    if (px > 0f) {
                        dirtyMinX = min(dirtyMinX, min(lastX, hx))
                        dirtyMinY = min(dirtyMinY, min(lastY, hy))
                        dirtyMaxX = max(dirtyMaxX, max(lastX, hx))
                        dirtyMaxY = max(dirtyMaxY, max(lastY, hy))
                        maxStrokePx = max(maxStrokePx, px)
                    }
                }
                val cx = event.getX(idx)
                val cy = event.getY(idx)
                val cp = extractPressure(event, idx)
                val prevXBefore = lastX
                val prevYBefore = lastY
                val px = processMoveSampleToBitmap(cx, cy, cp)
                if (px > 0f) {
                    dirtyMinX = min(dirtyMinX, min(prevXBefore, cx))
                    dirtyMinY = min(dirtyMinY, min(prevYBefore, cy))
                    dirtyMaxX = max(dirtyMaxX, max(prevXBefore, cx))
                    dirtyMaxY = max(dirtyMaxY, max(prevYBefore, cy))
                    maxStrokePx = max(maxStrokePx, px)
                }

                if (dirtyMinX != Float.MAX_VALUE) {
                    blitDirtySegment(dirtyMinX, dirtyMinY, dirtyMaxX, dirtyMaxY, maxStrokePx)
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!isDrawing) return false
                parent?.requestDisallowInterceptTouchEvent(false)
                isDrawing = false
                activePointerId = MotionEvent.INVALID_POINTER_ID

                if (effectiveTool == PenTool.ERASER) {
                    if (isFallbackLassoActive) {
                        isFallbackLassoActive = false
                        val poly = fallbackLassoPoints.toList()
                        fallbackLassoPoints.clear()
                        fallbackLassoPath.reset()
                        pendingFallbackLassoRect = null
                        finishFallbackSelectionLasso(poly)
                    } else {
                        finishRubEraseGesture()
                    }
                } else if (currentPoints.isNotEmpty()) {
                    pushUndoSnapshot()
                    val stroke = InkStroke(
                        tool = effectiveTool,
                        colorInt = activeColorInt,
                        widthDp = activeWidthDp,
                        points = currentPoints.toList()
                    )
                    strokes.add(stroke)
                    strokeBounds.add(StrokeEraserEngine.computeStrokeBounds(stroke, density))

                    if (effectiveTool == PenTool.HIGHLIGHTER) {
                        inkCanvas?.drawPath(activeHighlighterPath, highlighterPaint)
                        activeHighlighterPath.reset()
                        blitFullSurface()
                    }
                    currentPoints.clear()
                    markDirtyAndScheduleSave()
                    notifyToolbarState()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun appendFallbackLassoPoint(x: Float, y: Float) {
        val prev = fallbackLassoPoints.lastOrNull()
        if (prev == null || hypot(x - prev.first, y - prev.second) >= 6f) {
            fallbackLassoPoints.add(x to y)
            fallbackLassoPath.lineTo(x, y)
            if (prev != null) {
                val pad = (8f * density).toInt()
                val seg = Rect(
                    floor(min(prev.first, x)).toInt() - pad,
                    floor(min(prev.second, y)).toInt() - pad,
                    ceil(max(prev.first, x)).toInt() + pad,
                    ceil(max(prev.second, y)).toInt() + pad
                )
                pendingFallbackLassoRect = pendingFallbackLassoRect?.apply { union(seg) } ?: seg
            }
        }
    }

    private fun maybeFlushFallbackLassoBlit() {
        val now = System.currentTimeMillis()
        val rect = pendingFallbackLassoRect ?: return
        if (now - lastFallbackLassoBlitMs >= ERASE_BLIT_INTERVAL_MS) {
            lastFallbackLassoBlitMs = now
            pendingFallbackLassoRect = null
            val safe = clampRectToView(rect)
            if (!safe.isEmpty) {
                blitDirtyRect(safe, refreshMode = DirtyRefreshMode.FAST_DU)
            }
        }
    }

    private fun finishFallbackSelectionLasso(poly: List<Pair<Float, Float>>) {
        if (poly.size >= 3) {
            val res = StrokeEraserEngine.eraseInsideLasso(strokes, poly, density, strokeBounds)
            if (res.changed) {
                pushUndoSnapshot()
                strokes.clear()
                strokes.addAll(res.strokes)
                rebuildStrokeBounds()
                res.dirtyBounds?.let { b ->
                    val safe = clampRectToView(boundsToRect(b, (14f * density).toInt()))
                    if (!safe.isEmpty) redrawInkInClipRect(safe) else redrawAllInkToBitmap()
                } ?: redrawAllInkToBitmap()
                markDirtyAndScheduleSave()
                notifyToolbarState()
            }
        }
        blitFullSurface()
        BooxEpdHelper.refreshQuality(this)
    }

    private fun processMoveSampleToBitmap(x: Float, y: Float, pressure: Float): Float {
        val dist = hypot(x - lastX, y - lastY)
        if (dist < 1.2f) return 0f

        smoothedPressure = smoothedPressure * 0.65f + pressure * 0.35f
        currentPoints.add(StrokePoint(x, y, smoothedPressure))

        val midX = (lastX + x) * 0.5f
        val midY = (lastY + y) * 0.5f
        var strokePx = activeWidthDp * density

        when (effectiveTool) {
            PenTool.PEN -> {
                strokePx = penStrokePx(activeWidthDp, smoothedPressure)
                penPaint.color = activeColorInt
                penPaint.strokeWidth = strokePx
                tempSegmentPath.reset()
                tempSegmentPath.moveTo(lastMidX, lastMidY)
                tempSegmentPath.quadTo(lastX, lastY, midX, midY)
                inkCanvas?.drawPath(tempSegmentPath, penPaint)
            }

            PenTool.QALAM -> {
                strokePx = qalamNibPx(activeWidthDp, smoothedPressure)
                drawQalamSegment(inkCanvas, lastX, lastY, x, y, strokePx, activeColorInt)
            }

            PenTool.HIGHLIGHTER -> {
                activeHighlighterPath.quadTo(lastX, lastY, midX, midY)
                strokePx = activeWidthDp * density
            }

            PenTool.ERASER -> Unit
        }

        lastMidX = midX
        lastMidY = midY
        lastX = x
        lastY = y
        return strokePx
    }

    private fun drawPenStartingDot(x: Float, y: Float, pressure: Float) {
        val diameterPx = penStrokePx(activeWidthDp, max(0.55f, pressure))
        val radius = max(1.6f * density, diameterPx * 0.52f)
        fillPaint.color = activeColorInt
        inkCanvas?.drawCircle(x, y, radius, fillPaint)
        blitDirtySegment(x, y, x, y, radius * 2.2f)
    }

    private fun drawQalamStartingDab(x: Float, y: Float, pressure: Float) {
        val nibPx = qalamNibPx(activeWidthDp, max(0.6f, pressure))
        val dx = qalamCos * nibPx * 0.5f
        val dy = -qalamSin * nibPx * 0.5f
        val thickness = max(1.4f * density, nibPx * 0.28f)
        val nx = qalamSin * thickness * 0.5f
        val ny = qalamCos * thickness * 0.5f

        qalamRibbonPath.reset()
        qalamRibbonPath.moveTo(x - dx - nx, y - dy - ny)
        qalamRibbonPath.lineTo(x + dx - nx, y + dy - ny)
        qalamRibbonPath.lineTo(x + dx + nx, y + dy + ny)
        qalamRibbonPath.lineTo(x - dx + nx, y - dy + ny)
        qalamRibbonPath.close()

        fillPaint.color = activeColorInt
        inkCanvas?.drawPath(qalamRibbonPath, fillPaint)
        blitDirtySegment(x, y, x, y, nibPx * 1.4f)
    }

    private fun drawQalamSegment(
        canvas: Canvas?,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        nibPx: Float,
        colorInt: Int
    ) {
        canvas ?: return
        val halfDx = qalamCos * nibPx * 0.5f
        val halfDy = -qalamSin * nibPx * 0.5f

        qalamRibbonPath.reset()
        qalamRibbonPath.moveTo(x0 - halfDx, y0 - halfDy)
        qalamRibbonPath.lineTo(x0 + halfDx, y0 + halfDy)
        qalamRibbonPath.lineTo(x1 + halfDx, y1 + halfDy)
        qalamRibbonPath.lineTo(x1 - halfDx, y1 - halfDy)
        qalamRibbonPath.close()

        fillPaint.color = colorInt
        canvas.drawPath(qalamRibbonPath, fillPaint)

        penPaint.color = colorInt
        penPaint.strokeWidth = max(1.1f * density, nibPx * 0.16f)
        canvas.drawLine(x0, y0, x1, y1, penPaint)
    }

    // --- Direct SurfaceView Blitting & Clipped Partial Redraws ---

    private enum class DirtyRefreshMode {
        NONE,
        FAST_DU,
        FAST_GU,
        HANDWRITING_CLEAN
    }

    private fun ensureBitmaps(w: Int, h: Int) {
        if (templateBitmap?.width == w && templateBitmap?.height == h && inkBitmap != null) return
        templateBitmap?.recycle()
        inkBitmap?.recycle()
        templateBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        templateCanvas = Canvas(templateBitmap!!)
        inkBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        inkCanvas = Canvas(inkBitmap!!)
        redrawTemplateBitmap()
        redrawAllInkToBitmap()
    }

    private fun boundsToRect(b: StrokeEraserEngine.BoundsBox, padPx: Int): Rect = Rect(
        floor(b.minX).toInt() - padPx,
        floor(b.minY).toInt() - padPx,
        ceil(b.maxX).toInt() + padPx,
        ceil(b.maxY).toInt() + padPx
    )

    private fun clampRectToView(r: Rect): Rect = Rect(
        r.left.coerceIn(0, width.coerceAtLeast(0)),
        r.top.coerceIn(0, height.coerceAtLeast(0)),
        r.right.coerceIn(0, width.coerceAtLeast(0)),
        r.bottom.coerceIn(0, height.coerceAtLeast(0))
    )

    private fun blitFullSurface() {
        if (!isSurfaceReady) return
        val tpl = templateBitmap ?: return
        val ink = inkBitmap ?: return
        val canvas = runCatching { holder.lockCanvas() }.getOrNull() ?: return
        try {
            canvas.drawBitmap(tpl, 0f, 0f, null)
            canvas.drawBitmap(ink, 0f, 0f, null)
            if (isDrawing && effectiveTool == PenTool.HIGHLIGHTER && !activeHighlighterPath.isEmpty) {
                canvas.drawPath(activeHighlighterPath, highlighterPaint)
            }
            if (isFallbackLassoActive && !fallbackLassoPath.isEmpty) {
                canvas.drawPath(fallbackLassoPath, lassoPaint)
            }
        } finally {
            runCatching { holder.unlockCanvasAndPost(canvas) }
        }
    }

    private fun blitDirtyRect(rect: Rect, refreshMode: DirtyRefreshMode) {
        if (!isSurfaceReady || rect.isEmpty) return
        val tpl = templateBitmap ?: return
        val ink = inkBitmap ?: return
        dirtyRect.set(rect)
        val canvas = runCatching { holder.lockCanvas(dirtyRect) }.getOrNull() ?: return
        try {
            srcRect.set(dirtyRect)
            dstRect.set(dirtyRect)
            canvas.drawBitmap(tpl, srcRect, dstRect, null)
            canvas.drawBitmap(ink, srcRect, dstRect, null)
            if (isDrawing && effectiveTool == PenTool.HIGHLIGHTER && !activeHighlighterPath.isEmpty) {
                canvas.save()
                canvas.clipRect(dirtyRect)
                canvas.drawPath(activeHighlighterPath, highlighterPaint)
                canvas.restore()
            }
            if (isFallbackLassoActive && !fallbackLassoPath.isEmpty) {
                canvas.save()
                canvas.clipRect(dirtyRect)
                canvas.drawPath(fallbackLassoPath, lassoPaint)
                canvas.restore()
            }
        } finally {
            runCatching { holder.unlockCanvasAndPost(canvas) }
        }
        when (refreshMode) {
            DirtyRefreshMode.NONE -> Unit
            DirtyRefreshMode.FAST_DU -> BooxEpdHelper.invalidateDirtyDu(this, dirtyRect.left, dirtyRect.top, dirtyRect.right, dirtyRect.bottom)
            DirtyRefreshMode.FAST_GU -> BooxEpdHelper.invalidateDirtyFast(this, dirtyRect.left, dirtyRect.top, dirtyRect.right, dirtyRect.bottom)
            DirtyRefreshMode.HANDWRITING_CLEAN -> BooxEpdHelper.invalidateHandwritingRegion(this, dirtyRect.left, dirtyRect.top, dirtyRect.right, dirtyRect.bottom)
        }
    }

    private fun blitDirtySegment(minX: Float, minY: Float, maxX: Float, maxY: Float, strokePx: Float) {
        val pad = strokePx + 10f
        val r = clampRectToView(
            Rect(
                floor(minX - pad).toInt(),
                floor(minY - pad).toInt(),
                ceil(maxX + pad).toInt(),
                ceil(maxY + pad).toInt()
            )
        )
        if (!r.isEmpty) {
            blitDirtyRect(r, refreshMode = DirtyRefreshMode.FAST_GU)
        }
    }

    private fun redrawTemplateBitmap() {
        val c = templateCanvas ?: return
        val bmp = templateBitmap ?: return
        PaperTemplateRenderer.drawTemplate(
            canvas = c,
            width = bmp.width,
            height = bmp.height,
            density = density,
            template = paperTemplate,
            isRtl = isRtlLayout
        )
    }

    /**
     * Ultra-fast clipped ink redraw: clears ONLY [clip] on the offscreen inkBitmap and redraws
     * ONLY the strokes whose cached bounding boxes intersect [clip].
     */
    private fun redrawInkInClipRect(clip: Rect) {
        val c = inkCanvas ?: return
        if (clip.isEmpty) return
        val clipBox = StrokeEraserEngine.BoundsBox(
            clip.left.toFloat(),
            clip.top.toFloat(),
            clip.right.toFloat(),
            clip.bottom.toFloat()
        )
        c.save()
        c.clipRect(clip)
        c.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        for (i in strokes.indices) {
            val b = strokeBounds.getOrNull(i)
            if (b == null || b.intersects(clipBox)) {
                drawFullStroke(c, strokes[i])
            }
        }
        c.restore()
    }

    private fun redrawAllInkToBitmap() {
        val c = inkCanvas ?: return
        c.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        for (stroke in strokes) {
            drawFullStroke(c, stroke)
        }
    }

    private fun drawFullStroke(canvas: Canvas, stroke: InkStroke) {
        val pts = stroke.points
        if (pts.isEmpty()) return

        when (stroke.tool) {
            PenTool.PEN -> {
                if (pts.size == 1) {
                    val p = pts[0]
                    val radius = max(1.6f * density, penStrokePx(stroke.widthDp, max(0.55f, p.pressure)) * 0.52f)
                    fillPaint.color = stroke.colorInt
                    canvas.drawCircle(p.x, p.y, radius, fillPaint)
                    return
                }
                val first = pts[0]
                fillPaint.color = stroke.colorInt
                canvas.drawCircle(
                    first.x,
                    first.y,
                    max(1.5f * density, penStrokePx(stroke.widthDp, max(0.5f, first.pressure)) * 0.48f),
                    fillPaint
                )

                var prevX = first.x
                var prevY = first.y
                var prevMidX = first.x
                var prevMidY = first.y
                penPaint.color = stroke.colorInt

                for (i in 1 until pts.size) {
                    val cur = pts[i]
                    val midX = (prevX + cur.x) * 0.5f
                    val midY = (prevY + cur.y) * 0.5f
                    penPaint.strokeWidth = penStrokePx(stroke.widthDp, cur.pressure)
                    tempSegmentPath.reset()
                    tempSegmentPath.moveTo(prevMidX, prevMidY)
                    tempSegmentPath.quadTo(prevX, prevY, midX, midY)
                    canvas.drawPath(tempSegmentPath, penPaint)
                    prevMidX = midX
                    prevMidY = midY
                    prevX = cur.x
                    prevY = cur.y
                }
            }

            PenTool.QALAM -> {
                val first = pts[0]
                val dabNib = qalamNibPx(stroke.widthDp, max(0.6f, first.pressure))
                drawQalamSegment(canvas, first.x, first.y, first.x + 0.5f, first.y + 0.5f, dabNib, stroke.colorInt)
                for (i in 1 until pts.size) {
                    val p0 = pts[i - 1]
                    val p1 = pts[i]
                    val nibPx = qalamNibPx(stroke.widthDp, p1.pressure)
                    drawQalamSegment(canvas, p0.x, p0.y, p1.x, p1.y, nibPx, stroke.colorInt)
                }
            }

            PenTool.HIGHLIGHTER -> {
                configureHighlighterPaint(stroke.colorInt, stroke.widthDp)
                tempSegmentPath.reset()
                tempSegmentPath.moveTo(pts[0].x, pts[0].y)
                if (pts.size == 1) {
                    tempSegmentPath.lineTo(pts[0].x + 0.5f, pts[0].y + 0.5f)
                } else {
                    var px = pts[0].x
                    var py = pts[0].y
                    for (i in 1 until pts.size) {
                        val c = pts[i]
                        tempSegmentPath.quadTo(px, py, (px + c.x) * 0.5f, (py + c.y) * 0.5f)
                        px = c.x
                        py = c.y
                    }
                    tempSegmentPath.lineTo(px, py)
                }
                canvas.drawPath(tempSegmentPath, highlighterPaint)
            }

            PenTool.ERASER -> Unit
        }
    }

    private fun configureHighlighterPaint(colorInt: Int, widthDp: Float) {
        val translucent = (colorInt and 0x00FFFFFF) or (0x62 shl 24)
        highlighterPaint.color = translucent
        highlighterPaint.strokeWidth = widthDp * density
    }

    private fun penStrokePx(widthDp: Float, pressure: Float): Float {
        val factor = 0.55f + pressure.coerceIn(0.05f, 1.0f) * 0.85f
        return max(1.2f * density, widthDp * density * factor)
    }

    private fun qalamNibPx(widthDp: Float, pressure: Float): Float {
        val factor = 0.72f + pressure.coerceIn(0.05f, 1.0f) * 0.55f
        return max(2.8f * density, widthDp * density * factor)
    }

    private fun extractPressure(event: MotionEvent, pointerIndex: Int): Float =
        normalizePressure(event.getPressure(pointerIndex))

    private fun normalizePressure(raw: Float): Float {
        if (raw.isNaN() || raw <= 0f) return 0.5f
        return raw.coerceIn(0.05f, 1.0f)
    }

    private fun pushUndoSnapshot() {
        undoStack.addLast(strokes.toList())
        if (undoStack.size > MAX_UNDO_STEPS) undoStack.removeFirst()
        redoStack.clear()
    }

    private fun markDirtyAndScheduleSave() {
        hasUnsavedChanges = true
        scheduleDebouncedSave()
    }

    private fun scheduleDebouncedSave() {
        pendingSaveRunnable?.let { mainHandler.removeCallbacks(it) }
        val pageKeySnapshot = currentPageKey
        val runnable = Runnable {
            pendingSaveRunnable = null
            if (hasUnsavedChanges && currentPageKey == pageKeySnapshot && pageKeySnapshot.isNotEmpty()) {
                hasUnsavedChanges = false
                onDebouncedSave?.invoke(pageKeySnapshot, paperTemplate, strokes.toList())
            }
        }
        pendingSaveRunnable = runnable
        mainHandler.postDelayed(runnable, SAVE_DEBOUNCE_MS)
    }

    private fun notifyToolbarState() {
        onToolbarStateChanged?.invoke(undoStack.isNotEmpty(), redoStack.isNotEmpty(), strokes.size)
    }

    companion object {
        private const val MAX_UNDO_STEPS = 60
        private const val SAVE_DEBOUNCE_MS = 750L
        private const val ERASE_BLIT_INTERVAL_MS = 35L
    }
}
