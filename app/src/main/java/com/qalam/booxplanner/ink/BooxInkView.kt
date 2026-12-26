package com.qalam.booxplanner.ink

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.onyx.android.sdk.data.note.TouchPoint
import com.onyx.android.sdk.pen.RawInputCallback
import com.onyx.android.sdk.pen.TouchHelper
import com.onyx.android.sdk.pen.data.TouchPointList
import com.qalam.booxplanner.model.EraserButtonAction
import com.qalam.booxplanner.model.EraserMode
import com.qalam.booxplanner.model.InkStroke
import com.qalam.booxplanner.model.LassoMode
import com.qalam.booxplanner.model.PaperTemplate
import com.qalam.booxplanner.model.PenTool
import com.qalam.booxplanner.model.StrokePoint
import com.qalam.booxplanner.model.TaskCheckbox
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Rock-solid BOOX Note Air 6C (300 PPI Kaleido 3 E-Ink + Wacom EMR) native handwriting View.
 *
 * Key stability & speed fixes:
 * - Standard `android.view.View` (NOT `SurfaceView`!) so Jetpack Compose never suffers SurfaceView
 *   hole-punching, horizontal/vertical template lines leaking outside bounds, or screen jitter.
 * - `loadPage()` ONLY resets strokes when `pageKey` actually changes — never wipes mid-stroke
 *   handwriting or flashes the screen when debounced saves trigger Compose recomposition.
 * - Smooth vertical viewport scrolling (`scrollOffsetY`) with two-finger drag up/down (works even
 *   with Stylus-Only palm rejection enabled!) so long DayNotes pages and tall notes pan seamlessly.
 * - Kaleido-3-safe crisp monochrome `STROKE_STYLE_PENCIL` + `UpdateMode.REGAL` default (no green
 *   `GU_FAST` dithering tint!).
 * - Suppresses focus highlights and hover pointer ripples (no frozen transparent circle on screen).
 * - Zero-latency BOOX hardware `STROKE_STYLE_DASH` Selection Lasso + localized clipped DU erasing.
 */
class BooxInkView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Active tool configuration (pure Color.BLACK default for crisp Kaleido 3 ink)
    private var activeTool: PenTool = PenTool.PEN
    private var activeColorInt: Int = Color.BLACK
    private var activeWidthDp: Float = 2.8f
    private var activeEraserMode: EraserMode = EraserMode.REGULAR
    private var activeEraserWidthDp: Float = 20f
    private var paperTemplate: PaperTemplate = PaperTemplate.ARABIC_RULED
    private var isRtlLayout: Boolean = false
    private var stylusOnly: Boolean = false

    // Backing offscreen bitmaps (viewport-sized for fast E-Ink rendering & zero OOM on tall pages)
    private var templateBitmap: Bitmap? = null
    private var templateCanvas: Canvas? = null
    private var inkBitmap: Bitmap? = null
    private var inkCanvas: Canvas? = null
    private var isViewReady = false

    // Virtual vertical scroll state (docY = screenY + scrollOffsetY)
    @Volatile
    private var scrollOffsetY: Float = 0f
    private var isTwoFingerScrolling: Boolean = false
    private var twoFingerLastMidY: Float = 0f
    private var lastScrollRedrawMs: Long = 0L
    private var isWaitingForSecondFinger: Boolean = false
    private var waitingFingerWasLikelyPalm: Boolean = false

    // Strokes, cached bounding boxes (1:1 with strokes, in document coordinates), & Undo/Redo stacks
    private val strokes = mutableListOf<InkStroke>()
    private val strokeBounds = mutableListOf<StrokeEraserEngine.BoundsBox?>()
    private val undoStack = ArrayDeque<List<InkStroke>>()
    private val redoStack = ArrayDeque<List<InkStroke>>()

    // Active fallback touch state (finger / non-BOOX devices, stored in document coordinates)
    private var isDrawing = false
    private var effectiveTool: PenTool = PenTool.PEN
    private var activePointerId: Int = MotionEvent.INVALID_POINTER_ID
    private val currentPoints = ArrayList<StrokePoint>(128)
    private var lastX = 0f
    private var lastY = 0f
    private var lastMidX = 0f
    private var lastMidY = 0f
    private var smoothedPressure = 0.5f

    // Fallback software Selection Lasso state (non-BOOX devices only, document coordinates)
    private val fallbackLassoPoints = ArrayList<Pair<Float, Float>>(128)
    private val fallbackLassoPath = Path()
    private var isFallbackLassoActive = false
    private var lastFallbackLassoInvalidateMs = 0L
    private var pendingFallbackLassoRect: Rect? = null

    // Onyx BOOX Hardware Native Raw Pen SDK state
    private var touchHelper: TouchHelper? = null
    private var isOnyxRawActive = false
    private var isOverlayPaused = false
    private var isImeVisible = false
    private var hasWindowFocusState = true
    @Volatile
    private var isRawPenDown = false
    private val maxOnyxPressure: Float = BooxEpdHelper.getMaxTouchPressure()
    private val rawStrokeBuffer = ArrayList<StrokePoint>(256)
    private val lastAppliedLimitRect = Rect()

    // Thread-safe raw Lasso buffer (document coordinates)
    private val rawLassoLock = Any()
    private val rawLassoPoints = ArrayList<Pair<Float, Float>>(256)
    @Volatile
    private var isRawLassoActive = false

    // Coalesced high-speed Regular/Stroke Eraser batching (document coordinates)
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
    private val scrollTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFD0D7DE.toInt()
    }
    private val scrollThumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF2D3A46.toInt()
    }
    private val tempSegmentPath = Path()
    private val qalamRibbonPath = Path()
    private val activeHighlighterPath = Path()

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
    var onAutoReturnToPen: (() -> Unit)? = null
    var onLassoExtractToAppointment: ((pngBytes: ByteArray, isTask: Boolean) -> Unit)? = null
    var onToggleTaskBox: ((boxId: String) -> Unit)? = null
    var onCarryTaskBoxTomorrow: ((boxId: String) -> Unit)? = null
    var onAudioLinkedStrokeTapped: ((offsetMs: Long) -> Unit)? = null
    var onTaskBoxPlaced: ((docX: Float, docY: Float) -> Unit)? = null
    var onSquareDrawnTaskBox: ((docX: Float, docY: Float) -> Unit)? = null
    var onStarDrawn: (() -> Unit)? = null
    var onHashtagDrawn: (() -> Unit)? = null
    var onCancelTaskBox: ((boxId: String) -> Unit)? = null
    var onAtSymbolDrawn: (() -> Unit)? = null
    var onSignalConvertedHint: ((message: String) -> Unit)? = null

    // Guard against Onyx ghost-dot re-creation when onRawDrawingTouchPointListReceived already fired
    @Volatile
    private var listReceivedForCurrentStroke: Boolean = false

    // Tap-to-place task checkbox mode
    private var isPlacingTaskBox: Boolean = false

    fun setTaskBoxPlacementMode(enabled: Boolean) {
        if (isPlacingTaskBox == enabled) return
        isPlacingTaskBox = enabled
        syncOnyxRawDrawingState()
    }

    // v1.7.0 Advanced stylus, gesture, lasso & task checkbox state
    private var pressureSensitivity: Float = 1.0f
    private var scribbleToEraseEnabled: Boolean = true
    private var autoReturnToPenAfterErase: Boolean = false
    private var eraserButtonAction: EraserButtonAction = EraserButtonAction.REGULAR
    private var activeLassoMode: LassoMode = LassoMode.ERASE
    private var recordingStartEpochMs: Long? = null
    private var taskBoxes: List<TaskCheckbox> = emptyList()

    private val taskBoxBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.0f * density
        color = 0xFF1A365D.toInt()
    }
    private val taskBoxFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }
    private val taskBoxLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2D3A46.toInt()
        textSize = 12f * density
        isFakeBoldText = true
    }

    fun setAdvancedPenSettings(
        pressureSensitivity: Float,
        scribbleToEraseEnabled: Boolean,
        autoReturnToPenAfterErase: Boolean,
        eraserButtonAction: EraserButtonAction,
        lassoMode: LassoMode
    ) {
        this.pressureSensitivity = pressureSensitivity.coerceIn(0.5f, 1.6f)
        this.scribbleToEraseEnabled = scribbleToEraseEnabled
        this.autoReturnToPenAfterErase = autoReturnToPenAfterErase
        this.eraserButtonAction = eraserButtonAction
        this.activeLassoMode = lassoMode
    }

    fun setTaskBoxes(boxes: List<TaskCheckbox>) {
        if (taskBoxes != boxes) {
            taskBoxes = boxes
            invalidate()
        }
    }

    fun setRecordingStartEpoch(epochMs: Long?) {
        recordingStartEpochMs = epochMs
    }

    fun getScrollOffsetY(): Float = scrollOffsetY

    private val eraseFlushRunnable = Runnable {
        eraseFlushScheduled = false
        flushPendingEraseSamples(finalFlush = false)
    }

    init {
        // Suppress focus ring & hover ripples (eliminates stray transparent circle artifacts!)
        isFocusable = false
        isFocusableInTouchMode = false
        isClickable = false
        isLongClickable = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            defaultFocusHighlightEnabled = false
        }
        setWillNotDraw(false)
        setBackgroundColor(Color.WHITE)

        BooxEpdHelper.clearStaleTransientState()
        BooxEpdHelper.setCrispKaleidoDefaultMode(this)

        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            val imeOpen = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (isImeVisible != imeOpen) {
                isImeVisible = imeOpen
                syncOnyxRawDrawingState()
            }
            insets
        }
    }

    override fun onHoverEvent(event: MotionEvent): Boolean {
        // Consume Wacom stylus hover cleanly so BOOX/Android doesn't freeze a transparent hover circle on E-Ink
        return true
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
            // Keep capacitive touch enabled so 2-finger vertical scrolling always works;
            // single-finger & palm strokes are rejected in onTouchEvent when stylusOnly is true.
            runCatching { touchHelper?.enableFingerTouch(true) }
        }
    }

    fun setRtlLayout(rtl: Boolean) {
        if (isRtlLayout != rtl) {
            isRtlLayout = rtl
            redrawTemplateBitmap()
            renderFullViewAndResumeRaw(qualityRefresh = false)
        }
    }

    fun setPaperTemplate(template: PaperTemplate, triggerSave: Boolean = true) {
        if (paperTemplate != template) {
            paperTemplate = template
            redrawTemplateBitmap()
            renderFullViewAndResumeRaw(qualityRefresh = true)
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

    private var lastSyncReloadToken: Int = 0

    /**
     * Loads a handwriting page when switching to a DIFFERENT pageKey OR when an explicit
     * [syncReloadToken] increment signals that bidirectional DayNotes sync pulled newer strokes.
     * Normal Compose recompositions from debounced saves keep the same token and NEVER wipe live strokes!
     */
    fun loadPage(
        pageKey: String,
        template: PaperTemplate,
        loadedStrokes: List<InkStroke>,
        syncReloadToken: Int = lastSyncReloadToken
    ) {
        val isSyncPull = syncReloadToken != lastSyncReloadToken
        if (currentPageKey == pageKey && !isSyncPull) {
            return
        }
        if (isSyncPull && isRawPenDown) {
            return
        }
        if (!isSyncPull) {
            flushPendingSave()
            scrollOffsetY = 0f
        }
        lastSyncReloadToken = syncReloadToken
        currentPageKey = pageKey
        paperTemplate = template
        strokes.clear()
        strokes.addAll(loadedStrokes)
        rebuildStrokeBounds()
        scrollOffsetY = scrollOffsetY.coerceIn(0f, computeMaxScrollY())
        undoStack.clear()
        redoStack.clear()
        hasUnsavedChanges = false
        redrawTemplateBitmap()
        redrawAllInkToBitmap()
        renderFullViewAndResumeRaw(qualityRefresh = true)
        notifyToolbarState()
    }

    fun getStrokesSnapshot(): List<InkStroke> = strokes.toList()

    private fun computeContentBottomPx(): Float {
        var bottom = 0f
        for (b in strokeBounds) {
            if (b != null && b.maxY > bottom) bottom = b.maxY
        }
        return bottom
    }

    private fun computeDocumentHeightPx(): Float {
        val viewH = height.toFloat().coerceAtLeast(1f)
        val contentH = computeContentBottomPx() + viewH * 0.75f
        val minScrollableH = viewH * 1.85f
        val currentWindowH = scrollOffsetY + viewH * 1.15f
        return max(viewH, max(minScrollableH, max(contentH, currentWindowH))).coerceAtMost(viewH * 14f)
    }

    private fun computeMaxScrollY(): Float {
        val viewH = height.toFloat().coerceAtLeast(1f)
        return max(0f, computeDocumentHeightPx() - viewH)
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.addLast(strokes.toList())
        if (redoStack.size > MAX_UNDO_STEPS) redoStack.removeFirst()
        val prev = undoStack.removeLast()
        strokes.clear()
        strokes.addAll(prev)
        rebuildStrokeBounds()
        scrollOffsetY = scrollOffsetY.coerceIn(0f, computeMaxScrollY())
        redrawTemplateBitmap()
        redrawAllInkToBitmap()
        renderFullViewAndResumeRaw(qualityRefresh = true)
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
        scrollOffsetY = scrollOffsetY.coerceIn(0f, computeMaxScrollY())
        redrawTemplateBitmap()
        redrawAllInkToBitmap()
        renderFullViewAndResumeRaw(qualityRefresh = true)
        markDirtyAndScheduleSave()
        notifyToolbarState()
    }

    fun clearPage() {
        if (strokes.isEmpty()) return
        pushUndoSnapshot()
        strokes.clear()
        strokeBounds.clear()
        scrollOffsetY = 0f
        redrawTemplateBitmap()
        redrawAllInkToBitmap()
        renderFullViewAndResumeRaw(qualityRefresh = true)
        markDirtyAndScheduleSave()
        notifyToolbarState()
    }

    fun refreshScreenClean() {
        pauseRawDrawingInternal()
        redrawTemplateBitmap()
        redrawAllInkToBitmap()
        invalidate()
        BooxEpdHelper.refreshFullClean(this)
        mainHandler.postDelayed({ syncOnyxRawDrawingState() }, 140L)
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

    // --- Standard View Lifecycle & Drawing (Zero SurfaceView tearing!) ---

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            isViewReady = true
            scrollOffsetY = scrollOffsetY.coerceIn(0f, computeMaxScrollY())
            ensureBitmaps(w, h)
            invalidate()
            post { initOnyxRawDrawingIfSupported() }
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (changed && width > 0 && height > 0) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val band = (48f * density).toInt().coerceAtMost(width / 3)
                val bottomBand = (56f * density).toInt().coerceAtMost(height / 3)
                systemGestureExclusionRects = listOf(
                    Rect(0, height - bottomBand, width, height),
                    Rect(0, (height - 200 * density).toInt().coerceAtLeast(0), band, height),
                    Rect((width - band).coerceAtLeast(0), (height - 200 * density).toInt().coerceAtLeast(0), width, height)
                )
            }
            if (isViewReady && isOnyxRawActive) {
                post { pushLimitRectIfChanged() }
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        val tpl = templateBitmap
        if (tpl != null) {
            canvas.drawBitmap(tpl, 0f, 0f, null)
        } else {
            canvas.drawColor(Color.WHITE)
        }
        val ink = inkBitmap
        if (ink != null) {
            canvas.drawBitmap(ink, 0f, 0f, null)
        }
        if (isDrawing && effectiveTool == PenTool.HIGHLIGHTER && !activeHighlighterPath.isEmpty) {
            canvas.save()
            canvas.translate(0f, -scrollOffsetY)
            canvas.drawPath(activeHighlighterPath, highlighterPaint)
            canvas.restore()
        }
        if (isFallbackLassoActive && !fallbackLassoPath.isEmpty) {
            canvas.save()
            canvas.translate(0f, -scrollOffsetY)
            canvas.drawPath(fallbackLassoPath, lassoPaint)
            canvas.restore()
        }
        drawTaskBoxes(canvas)
        drawVerticalScrollbarIndicator(canvas)
    }

    private fun drawTaskBoxes(canvas: Canvas) {
        if (taskBoxes.isEmpty()) return
        val sy = scrollOffsetY
        val boxSize = 20f * density
        for (box in taskBoxes) {
            val left = box.x
            val top = box.y - sy
            if (top + boxSize < -16f || top > height + 16f) continue
            val right = left + boxSize
            val bottom = top + boxSize
            canvas.drawRoundRect(left, top, right, bottom, 4f * density, 4f * density, taskBoxFillPaint)
            taskBoxBorderPaint.color = when {
                box.checked -> 0xFF1B5E20.toInt()
                box.moved -> 0xFFB45309.toInt()
                box.priority > 0 -> 0xFFB71C1C.toInt()
                else -> 0xFF1A365D.toInt()
            }
            canvas.drawRoundRect(left, top, right, bottom, 4f * density, 4f * density, taskBoxBorderPaint)
            if (box.checked) {
                canvas.drawLine(left + boxSize * 0.22f, top + boxSize * 0.54f, left + boxSize * 0.44f, top + boxSize * 0.76f, taskBoxBorderPaint)
                canvas.drawLine(left + boxSize * 0.44f, top + boxSize * 0.76f, left + boxSize * 0.80f, top + boxSize * 0.26f, taskBoxBorderPaint)
            } else if (box.moved) {
                // Crisp diagonal slash (top-right -> bottom-left): task not done yet
                canvas.drawLine(left + boxSize * 0.78f, top + boxSize * 0.22f, left + boxSize * 0.22f, top + boxSize * 0.78f, taskBoxBorderPaint)
            }
            if (box.label.isNotBlank()) {
                val tx = if (isRtlLayout) left - 6f * density else right + 6f * density
                taskBoxLabelPaint.textAlign = if (isRtlLayout) Paint.Align.RIGHT else Paint.Align.LEFT
                canvas.drawText(box.label.take(36), tx, top + boxSize * 0.76f, taskBoxLabelPaint)
            }
        }
    }

    private fun drawVerticalScrollbarIndicator(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        val docH = computeDocumentHeightPx()
        val maxScroll = max(0f, docH - height.toFloat())
        val hasContentBelowOrScrolled = computeContentBottomPx() > height * 0.92f || scrollOffsetY > 4f || isTwoFingerScrolling
        if (maxScroll <= 24f || !hasContentBelowOrScrolled) return

        val marginV = 12f * density
        val trackH = (height - marginV * 2f).coerceAtLeast(40f * density)
        val thumbW = if (isTwoFingerScrolling) 6f * density else 4f * density
        val edgeInset = 4f * density
        val leftX = if (isRtlLayout) edgeInset else (width - edgeInset - thumbW)
        val rightX = leftX + thumbW
        val radius = thumbW * 0.5f

        // Subtle vertical track
        canvas.drawRoundRect(
            leftX + thumbW * 0.25f,
            marginV,
            rightX - thumbW * 0.25f,
            marginV + trackH,
            radius,
            radius,
            scrollTrackPaint
        )

        val visibleFraction = (height.toFloat() / docH).coerceIn(0.08f, 0.88f)
        val thumbH = (trackH * visibleFraction).coerceAtLeast(28f * density)
        val scrollFraction = (scrollOffsetY / maxScroll).coerceIn(0f, 1f)
        val thumbTop = marginV + (trackH - thumbH) * scrollFraction
        scrollThumbPaint.color = if (isTwoFingerScrolling) Color.BLACK else 0xFF2D3A46.toInt()
        canvas.drawRoundRect(leftX, thumbTop, rightX, thumbTop + thumbH, radius, radius, scrollThumbPaint)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        hasWindowFocusState = hasWindowFocus
        syncOnyxRawDrawingState()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (width > 0 && height > 0) {
            isViewReady = true
            ensureBitmaps(width, height)
            post { initOnyxRawDrawingIfSupported() }
        }
    }

    override fun onDetachedFromWindow() {
        isViewReady = false
        mainHandler.removeCallbacks(eraseFlushRunnable)
        releaseOnyxRawDrawing()
        flushPendingSave()
        super.onDetachedFromWindow()
    }

    // --- Onyx BOOX Native Hardware Raw Pen SDK Integration ---

    /**
     * Strict inset view-local limit rect so Onyx hardware raw ink NEVER bleeds onto
     * surrounding toolbars, borders, or outside the writing box.
     */
    private fun computeCurrentLimitRect(): Rect {
        val r = Rect()
        val ok = getLocalVisibleRect(r)
        if (!ok || r.width() <= 0 || r.height() <= 0) {
            r.set(0, 0, width.coerceAtLeast(1), height.coerceAtLeast(1))
        }
        val inset = (2f * density).toInt()
        if (r.width() > inset * 2 && r.height() > inset * 2) {
            r.inset(inset, inset)
        }
        return r
    }

    private val lastAppliedScreenLoc = IntArray(2)

    private fun initOnyxRawDrawingIfSupported() {
        if (!BooxEpdHelper.isBooxDevice) {
            onHardwareInkStatusChanged?.invoke(false)
            return
        }
        if (width <= 0 || height <= 0 || !isViewReady || !isAttachedToWindow) return

        runCatching {
            val existing = touchHelper
            val limit = computeCurrentLimitRect()
            val loc = IntArray(2).also { getLocationOnScreen(it) }
            if (existing != null && isOnyxRawActive) {
                if (limit != lastAppliedLimitRect || !loc.contentEquals(lastAppliedScreenLoc)) {
                    pushLimitRectIfChanged()
                }
                onHardwareInkStatusChanged?.invoke(true)
                return
            }

            val helper = existing ?: TouchHelper.create(this, onyxRawCallback).also {
                touchHelper = it
            }
            lastAppliedLimitRect.set(limit)
            lastAppliedScreenLoc[0] = loc[0]
            lastAppliedScreenLoc[1] = loc[1]
            helper.setLimitRect(limit, emptyList())
            helper.enableSideBtnErase(true)
            helper.enableFingerTouch(true)
            helper.setFilterRepeatMovePoint(true)
            @Suppress("DEPRECATION")
            helper.setPenUpRefreshEnabled(false)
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

    private fun pushLimitRectIfChanged() {
        val helper = touchHelper ?: return
        if (!isOnyxRawActive || !isViewReady || isRawPenDown) return
        val limit = computeCurrentLimitRect()
        val loc = IntArray(2).also { getLocationOnScreen(it) }
        if (limit == lastAppliedLimitRect && loc.contentEquals(lastAppliedScreenLoc)) return
        runCatching {
            lastAppliedLimitRect.set(limit)
            lastAppliedScreenLoc[0] = loc[0]
            lastAppliedScreenLoc[1] = loc[1]
            // Onyx TouchHelper only honors a new limitRect after closeRawDrawing() + openRawDrawing()
            pauseRawDrawingInternal()
            helper.closeRawDrawing()
            helper.setLimitRect(limit, emptyList())
            helper.openRawDrawing()
            helper.enableSideBtnErase(true)
            @Suppress("DEPRECATION")
            helper.setPenUpRefreshEnabled(false)
            syncOnyxRawDrawingState()
        }
    }

    /**
     * Pure opaque ARGB (0xFF000000 for black) so Kaleido 3 renders pure monochrome black
     * without green CFA subpixel fringing.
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
                    // STROKE_STYLE_PENCIL produces the sharpest, purest monochrome black on Kaleido 3
                    // (avoids the soft gray alpha-fringing that can look greenish in FOUNTAIN mode!)
                    helper.setStrokeStyle(TouchHelper.STROKE_STYLE_PENCIL)
                    helper.setStrokeColor(sanitizeOnyxOpaqueColor(activeColorInt))
                    helper.setStrokeWidth((activeWidthDp * density).coerceAtLeast(2.2f))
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
                        // Zero-latency hardware dashed lasso trail directly on BOOX EPD!
                        helper.setStrokeStyle(TouchHelper.STROKE_STYLE_DASH)
                        helper.setStrokeColor(Color.BLACK)
                        helper.setStrokeWidth((2.2f * density).coerceAtLeast(2.5f))
                        helper.setRawDrawingRenderEnabled(true)
                    } else {
                        helper.setRawDrawingRenderEnabled(false)
                    }
                }
            }
            helper.enableFingerTouch(true)
        }
    }

    private fun syncOnyxRawDrawingState() {
        val helper = touchHelper ?: return
        val shouldEnable = isOnyxRawActive && isViewReady && hasWindowFocusState && !isOverlayPaused && !isImeVisible && !isTwoFingerScrolling && !isPlacingTaskBox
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
                invalidate()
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

    private fun renderFullViewAndResumeRaw(qualityRefresh: Boolean) {
        pauseRawDrawingInternal()
        invalidate()
        if (qualityRefresh) {
            BooxEpdHelper.refreshQuality(this)
        }
        if (isOnyxRawActive && isViewReady && hasWindowFocusState && !isOverlayPaused && !isImeVisible && !isTwoFingerScrolling && !isPlacingTaskBox) {
            mainHandler.postDelayed({ syncOnyxRawDrawingState() }, 30L)
        }
    }

    private fun clearHardwareTrailInRectAndResume(region: Rect) {
        pauseRawDrawingInternal()
        val safeRect = clampRectToView(region)
        if (!safeRect.isEmpty) {
            invalidateDirtyRegion(safeRect, refreshMode = DirtyRefreshMode.HANDWRITING_CLEAN)
        } else {
            invalidate()
            BooxEpdHelper.refreshQuality(this)
        }
        if (isOnyxRawActive && isViewReady && hasWindowFocusState && !isOverlayPaused && !isImeVisible && !isTwoFingerScrolling && !isPlacingTaskBox) {
            mainHandler.postDelayed({ syncOnyxRawDrawingState() }, 25L)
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
        isRawPenDown = false
        onHardwareInkStatusChanged?.invoke(false)
    }

    private val onyxRawCallback = object : RawInputCallback() {
        override fun onBeginRawDrawing(b: Boolean, touchPoint: TouchPoint?) {
            if (isTwoFingerScrolling || isPlacingTaskBox) return
            lastStylusActivityMs = System.currentTimeMillis()
            isRawPenDown = true
            listReceivedForCurrentStroke = false
            rawStrokeBuffer.clear()
            val sy = scrollOffsetY
            if (activeTool == PenTool.ERASER) {
                listReceivedForCurrentStroke = true
                if (activeEraserMode == EraserMode.SELECTION) {
                    isRawLassoActive = true
                    synchronized(rawLassoLock) {
                        rawLassoPoints.clear()
                        touchPoint?.let { rawLassoPoints.add(it.x to (it.y + sy)) }
                    }
                } else {
                    mainHandler.post { beginRubEraseGesture(isTailButton = false) }
                    touchPoint?.let { enqueueEraseSample(it.x, it.y + sy) }
                }
                return
            }
            touchPoint?.let { rawStrokeBuffer.add(toStrokePoint(it, sy)) }
        }

        override fun onRawDrawingTouchPointMoveReceived(touchPoint: TouchPoint?) {
            if (isTwoFingerScrolling || isPlacingTaskBox) return
            lastStylusActivityMs = System.currentTimeMillis()
            touchPoint ?: return
            val sy = scrollOffsetY
            if (activeTool == PenTool.ERASER) {
                if (activeEraserMode == EraserMode.SELECTION) {
                    if (isRawLassoActive) {
                        val dy = touchPoint.y + sy
                        synchronized(rawLassoLock) {
                            val prev = rawLassoPoints.lastOrNull()
                            if (prev == null || hypot(touchPoint.x - prev.first, dy - prev.second) >= 5f) {
                                rawLassoPoints.add(touchPoint.x to dy)
                            }
                        }
                    }
                } else {
                    enqueueEraseSample(touchPoint.x, touchPoint.y + sy)
                }
                return
            }
            rawStrokeBuffer.add(toStrokePoint(touchPoint, sy))
        }

        override fun onRawDrawingTouchPointListReceived(plist: TouchPointList?) {
            if (isTwoFingerScrolling || isPlacingTaskBox) return
            lastStylusActivityMs = System.currentTimeMillis()
            val pts = plist?.points ?: return
            if (pts.isEmpty()) return
            listReceivedForCurrentStroke = true
            rawStrokeBuffer.clear()
            val sy = scrollOffsetY

            if (activeTool == PenTool.ERASER) {
                if (activeEraserMode == EraserMode.SELECTION) {
                    synchronized(rawLassoLock) {
                        if (pts.size >= rawLassoPoints.size) {
                            rawLassoPoints.clear()
                            var lastPx = Float.NaN
                            var lastPy = Float.NaN
                            for (p in pts) {
                                val dy = p.y + sy
                                if (lastPx.isNaN() || hypot(p.x - lastPx, dy - lastPy) >= 4f) {
                                    rawLassoPoints.add(p.x to dy)
                                    lastPx = p.x
                                    lastPy = dy
                                }
                            }
                        }
                    }
                } else {
                    for (p in pts) enqueueEraseSample(p.x, p.y + sy)
                }
                return
            }

            val captured = pts.map { tp ->
                val sp = toStrokePoint(tp, sy)
                val recStart = recordingStartEpochMs
                if (recStart != null && recStart > 0L) {
                    sp.copy(timestamp = System.currentTimeMillis() - recStart)
                } else {
                    sp
                }
            }
            val toolSnap = activeTool
            val colorSnap = activeColorInt
            val widthSnap = activeWidthDp

            mainHandler.post {
                if (captured.isEmpty()) return@post
                handleCompletedPenStroke(captured, toolSnap, colorSnap, widthSnap, sy)
            }
        }

        override fun onEndRawDrawing(b: Boolean, touchPoint: TouchPoint?) {
            lastStylusActivityMs = System.currentTimeMillis()
            val wasDown = isRawPenDown
            val alreadyHandledList = listReceivedForCurrentStroke
            isRawPenDown = false
            listReceivedForCurrentStroke = true
            val sy = scrollOffsetY
            if (activeTool == PenTool.ERASER) {
                rawStrokeBuffer.clear()
                if (activeEraserMode == EraserMode.SELECTION) {
                    isRawLassoActive = false
                    val poly = synchronized(rawLassoLock) {
                        touchPoint?.let { rawLassoPoints.add(it.x to (it.y + sy)) }
                        val copy = rawLassoPoints.toList()
                        rawLassoPoints.clear()
                        copy
                    }
                    mainHandler.post { finishRawSelectionLasso(poly) }
                } else {
                    touchPoint?.let { enqueueEraseSample(it.x, it.y + sy) }
                    mainHandler.post { finishRubEraseGesture() }
                }
                return
            }

            // ONLY add a single-point dot (e.g. Arabic diacritic dot) if NO point list was delivered for this stroke!
            if (wasDown && !alreadyHandledList && rawStrokeBuffer.size == 1 && !isPlacingTaskBox) {
                val singleDot = rawStrokeBuffer.toList()
                val toolSnap = activeTool
                val colorSnap = activeColorInt
                val widthSnap = activeWidthDp
                rawStrokeBuffer.clear()
                mainHandler.post {
                    val last = strokes.lastOrNull()
                    val alreadyAdded = last != null && last.points.size == 1 &&
                        hypot(last.points[0].x - singleDot[0].x, last.points[0].y - singleDot[0].y) < 3f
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
                        drawStrokeToViewportInkCanvas(stroke)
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
            if (isTwoFingerScrolling || isPlacingTaskBox) return
            lastStylusActivityMs = System.currentTimeMillis()
            isRawPenDown = true
            listReceivedForCurrentStroke = true
            rawStrokeBuffer.clear()
            val sy = scrollOffsetY
            mainHandler.post { beginRubEraseGesture(isTailButton = true) }
            touchPoint?.let { enqueueEraseSample(it.x, it.y + sy) }
        }

        override fun onRawErasingTouchPointMoveReceived(touchPoint: TouchPoint?) {
            if (isTwoFingerScrolling) return
            lastStylusActivityMs = System.currentTimeMillis()
            touchPoint ?: return
            enqueueEraseSample(touchPoint.x, touchPoint.y + scrollOffsetY)
        }

        override fun onRawErasingTouchPointListReceived(plist: TouchPointList?) {
            if (isTwoFingerScrolling) return
            lastStylusActivityMs = System.currentTimeMillis()
            val pts = plist?.points ?: return
            val sy = scrollOffsetY
            for (p in pts) enqueueEraseSample(p.x, p.y + sy)
        }

        override fun onEndRawErasing(b: Boolean, touchPoint: TouchPoint?) {
            lastStylusActivityMs = System.currentTimeMillis()
            isRawPenDown = false
            touchPoint?.let { enqueueEraseSample(it.x, it.y + scrollOffsetY) }
            mainHandler.post { finishRubEraseGesture() }
        }

        override fun onPenUpRefresh(refreshRect: RectF?) {
            mainHandler.post {
                // CRITICAL: NEVER invalidate while user is actively writing or scrolling (prevents gaps!)
                if (!isViewReady || isRawPenDown || isDrawing || isFallbackLassoActive || isRawLassoActive || isTwoFingerScrolling) return@post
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
                        invalidateDirtyRegion(r, refreshMode = DirtyRefreshMode.NONE)
                        return@post
                    }
                }
                invalidate()
            }
        }
    }

    // --- Unified Completed Pen Stroke & Quick Signals Pipeline ---

    private fun handleCompletedPenStroke(
        captured: List<StrokePoint>,
        toolSnap: PenTool,
        colorSnap: Int,
        widthSnap: Float,
        sy: Float
    ) {
        val b = InkGestureDetector.computeBounds(captured)
        val trailPad = (18f * density).toInt()
        val strokeClearRect = b?.let {
            Rect(
                floor(it.minX).toInt() - trailPad,
                floor(it.minY - sy).toInt() - trailPad,
                ceil(it.maxX).toInt() + trailPad,
                ceil(it.maxY - sy).toInt() + trailPad
            )
        }

        // 1. Quick task signals (checkmark ✓ / arrow → / X cancel) drawn over an existing task checkbox
        if (taskBoxes.isNotEmpty() && toolSnap == PenTool.PEN && b != null) {
            val hitBox = taskBoxes.firstOrNull { box ->
                val size = 26f * density
                b.centerX in (box.x - 10f * density)..(box.x + size + 10f * density) &&
                    b.centerY in (box.y - 10f * density)..(box.y + size + 10f * density)
            }
            if (hitBox != null) {
                // 1a. Check for '×' (two crossing diagonal strokes) over this box -> cancel/delete task!
                val prevStroke = strokes.lastOrNull()
                if (prevStroke != null && prevStroke.tool == PenTool.PEN &&
                    InkGestureDetector.isCrossOverBox(prevStroke.points, captured, density)
                ) {
                    val pb = InkGestureDetector.computeBounds(prevStroke.points) ?: b
                    val unionRect = Rect(
                        floor(min(pb.minX, b.minX)).toInt() - trailPad,
                        floor(min(pb.minY, b.minY) - sy).toInt() - trailPad,
                        ceil(max(pb.maxX, b.maxX)).toInt() + trailPad,
                        ceil(max(pb.maxY, b.maxY) - sy).toInt() + trailPad
                    )
                    pushUndoSnapshot()
                    strokes.removeAt(strokes.lastIndex)
                    if (strokeBounds.isNotEmpty()) strokeBounds.removeAt(strokeBounds.lastIndex)
                    val safe = clampRectToView(unionRect)
                    if (!safe.isEmpty) redrawInkInClipRect(safe) else redrawAllInkToBitmap()
                    markDirtyAndScheduleSave()
                    notifyToolbarState()
                    onCancelTaskBox?.invoke(hitBox.id)
                    clearHardwareTrailInRectAndResume(unionRect)
                    onSignalConvertedHint?.invoke("×")
                    return
                }

                when (InkGestureDetector.detectQuickTaskSignal(captured, density)) {
                    InkGestureDetector.QuickTaskSignal.CHECK_DONE -> {
                        onToggleTaskBox?.invoke(hitBox.id)
                        strokeClearRect?.let { clearHardwareTrailInRectAndResume(it) }
                        return
                    }
                    InkGestureDetector.QuickTaskSignal.ARROW_CARRY_TOMORROW -> {
                        onCarryTaskBoxTomorrow?.invoke(hitBox.id)
                        strokeClearRect?.let { clearHardwareTrailInRectAndResume(it) }
                        onSignalConvertedHint?.invoke("→")
                        return
                    }
                    // Allow a single diagonal slash inside a box to stay briefly so a second stroke forms '×' (cancel)!
                    InkGestureDetector.QuickTaskSignal.SLASH_CARRY_TOMORROW,
                    InkGestureDetector.QuickTaskSignal.NONE -> Unit
                }
            }
        }

        // 2. Scribble-to-Erase gesture detection (zigzag back-and-forth over existing ink)
        if (scribbleToEraseEnabled && toolSnap != PenTool.HIGHLIGHTER && b != null &&
            InkGestureDetector.isScribbleErase(captured, density)
        ) {
            val poly = listOf(
                b.minX to b.minY,
                b.maxX to b.minY,
                b.maxX to b.maxY,
                b.minX to b.maxY
            )
            val res = StrokeEraserEngine.eraseInsideLasso(strokes, poly, density, strokeBounds)
            val clearRect = strokeClearRect ?: Rect()
            if (res.changed) {
                pushUndoSnapshot()
                strokes.clear()
                strokes.addAll(res.strokes)
                rebuildStrokeBounds()
                res.dirtyBounds?.let { db -> clearRect.union(boundsToScreenRect(db, (14f * density).toInt())) }
                val safe = clampRectToView(clearRect)
                if (!safe.isEmpty) redrawInkInClipRect(safe) else redrawAllInkToBitmap()
                markDirtyAndScheduleSave()
                notifyToolbarState()
                clearHardwareTrailInRectAndResume(clearRect)
                return
            }
        }

        // 3. Standalone Quick Pen Signals (only for normal PEN strokes)
        if (toolSnap == PenTool.PEN && b != null) {
            // 3a. Long flat horizontal line -> snap to crisp perfectly straight underline!
            if (InkGestureDetector.isLongHorizontalUnderline(captured, density)) {
                val avgY = captured.map { it.y }.average().toFloat()
                val startX = captured.first().x
                val endX = captured.last().x
                val straightLine = InkStroke(
                    tool = toolSnap,
                    colorInt = colorSnap,
                    widthDp = widthSnap,
                    points = listOf(
                        StrokePoint(startX, avgY, 0.75f),
                        StrokePoint(endX, avgY, 0.75f)
                    )
                )
                pushUndoSnapshot()
                strokes.add(straightLine)
                val newBounds = StrokeEraserEngine.computeStrokeBounds(straightLine, density)
                strokeBounds.add(newBounds)
                val clearRect = strokeClearRect ?: Rect()
                newBounds?.let { clearRect.union(boundsToScreenRect(it, (12f * density).toInt())) }
                val safe = clampRectToView(clearRect)
                if (!safe.isEmpty) redrawInkInClipRect(safe) else redrawAllInkToBitmap()
                markDirtyAndScheduleSave()
                notifyToolbarState()
                clearHardwareTrailInRectAndResume(clearRect)
                onSignalConvertedHint?.invoke("—")
                return
            }

            // 3b. Circle followed by top-right -> bottom-left diagonal slash (⊘) = NOT DONE YET -> clean angled slash (╱)
            val prevStroke = strokes.lastOrNull()
            if (prevStroke != null && prevStroke.tool == PenTool.PEN &&
                InkGestureDetector.isCircleFollowedBySlashTrBl(prevStroke.points, captured, density)
            ) {
                val cb = InkGestureDetector.computeBounds(prevStroke.points) ?: b
                val unionRect = Rect(
                    floor(min(cb.minX, b.minX)).toInt() - trailPad,
                    floor(min(cb.minY, b.minY) - sy).toInt() - trailPad,
                    ceil(max(cb.maxX, b.maxX)).toInt() + trailPad,
                    ceil(max(cb.maxY, b.maxY) - sy).toInt() + trailPad
                )
                pushUndoSnapshot()
                strokes.removeAt(strokes.lastIndex)
                if (strokeBounds.isNotEmpty()) strokeBounds.removeAt(strokeBounds.lastIndex)

                val cx = cb.centerX
                val cy = cb.centerY
                val half = (max(cb.width, cb.height) * 0.42f).coerceIn(10f * density, 22f * density)
                val cleanSlash = InkStroke(
                    tool = PenTool.PEN,
                    colorInt = 0xFFB45309.toInt(),
                    widthDp = 3.0f,
                    points = listOf(
                        StrokePoint(cx + half, cy - half, 0.8f),
                        StrokePoint(cx - half, cy + half, 0.8f)
                    )
                )
                strokes.add(cleanSlash)
                strokeBounds.add(StrokeEraserEngine.computeStrokeBounds(cleanSlash, density))
                val safe = clampRectToView(unionRect)
                if (!safe.isEmpty) redrawInkInClipRect(safe) else redrawAllInkToBitmap()
                markDirtyAndScheduleSave()
                notifyToolbarState()
                clearHardwareTrailInRectAndResume(unionRect)
                onSignalConvertedHint?.invoke("╱")
                return
            }

            // 3c. Hashtag (#) formed by last 3 strokes + current stroke -> open People list!
            if (strokes.size >= 3) {
                val lastThree = strokes.takeLast(3)
                val candidate = lastThree.map { it.points } + listOf(captured)
                if (InkGestureDetector.isHashtagCluster(candidate, density)) {
                    var uMinX = b.minX
                    var uMinY = b.minY
                    var uMaxX = b.maxX
                    var uMaxY = b.maxY
                    for (s in lastThree) {
                        InkGestureDetector.computeBounds(s.points)?.let { sb ->
                            uMinX = min(uMinX, sb.minX)
                            uMinY = min(uMinY, sb.minY)
                            uMaxX = max(uMaxX, sb.maxX)
                            uMaxY = max(uMaxY, sb.maxY)
                        }
                    }
                    val unionRect = Rect(
                        floor(uMinX).toInt() - trailPad,
                        floor(uMinY - sy).toInt() - trailPad,
                        ceil(uMaxX).toInt() + trailPad,
                        ceil(uMaxY - sy).toInt() + trailPad
                    )
                    pushUndoSnapshot()
                    repeat(3) {
                        if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex)
                        if (strokeBounds.isNotEmpty()) strokeBounds.removeAt(strokeBounds.lastIndex)
                    }
                    val safe = clampRectToView(unionRect)
                    if (!safe.isEmpty) redrawInkInClipRect(safe) else redrawAllInkToBitmap()
                    markDirtyAndScheduleSave()
                    notifyToolbarState()
                    clearHardwareTrailInRectAndResume(unionRect)
                    onHashtagDrawn?.invoke()
                    return
                }
            }

            when (InkGestureDetector.detectStandaloneSignal(captured, density)) {
                InkGestureDetector.StandaloneSignal.AT_SYMBOL -> {
                    strokeClearRect?.let { clearHardwareTrailInRectAndResume(it) }
                    onAtSymbolDrawn?.invoke()
                    return
                }
                InkGestureDetector.StandaloneSignal.STAR -> {
                    strokeClearRect?.let { clearHardwareTrailInRectAndResume(it) }
                    onStarDrawn?.invoke()
                    return
                }
                InkGestureDetector.StandaloneSignal.SQUARE -> {
                    strokeClearRect?.let { clearHardwareTrailInRectAndResume(it) }
                    onSquareDrawnTaskBox?.invoke(b.minX, b.minY)
                    return
                }
                InkGestureDetector.StandaloneSignal.CHECKMARK -> {
                    pushUndoSnapshot()
                    val size = max(b.width, b.height).coerceIn(14f * density, 34f * density)
                    val left = b.centerX - size * 0.45f
                    val top = b.centerY - size * 0.42f
                    val cleanCheck = InkStroke(
                        tool = PenTool.PEN,
                        colorInt = 0xFF1B5E20.toInt(),
                        widthDp = 3.0f,
                        points = listOf(
                            StrokePoint(left, top + size * 0.48f, 0.85f),
                            StrokePoint(left + size * 0.34f, top + size * 0.82f, 0.85f),
                            StrokePoint(left + size * 0.92f, top + size * 0.14f, 0.85f)
                        )
                    )
                    strokes.add(cleanCheck)
                    strokeBounds.add(StrokeEraserEngine.computeStrokeBounds(cleanCheck, density))
                    val clearRect = strokeClearRect ?: Rect()
                    clearRect.union(boundsToScreenRect(StrokeEraserEngine.computeStrokeBounds(cleanCheck, density)!!, (12f * density).toInt()))
                    val safe = clampRectToView(clearRect)
                    if (!safe.isEmpty) redrawInkInClipRect(safe) else redrawAllInkToBitmap()
                    markDirtyAndScheduleSave()
                    notifyToolbarState()
                    clearHardwareTrailInRectAndResume(clearRect)
                    onSignalConvertedHint?.invoke("✓")
                    return
                }
                else -> Unit
            }
        }

        pushUndoSnapshot()
        val stroke = InkStroke(
            tool = toolSnap,
            colorInt = colorSnap,
            widthDp = widthSnap,
            points = captured
        )
        strokes.add(stroke)
        strokeBounds.add(StrokeEraserEngine.computeStrokeBounds(stroke, density))
        drawStrokeToViewportInkCanvas(stroke)
        markDirtyAndScheduleSave()
        notifyToolbarState()
    }

    // --- Fast Coalesced Eraser Pipeline (Regular / Whole-Stroke / Hardware Lasso) ---

    private fun finishRawSelectionLasso(poly: List<Pair<Float, Float>>) {
        if (poly.isEmpty()) {
            renderFullViewAndResumeRaw(qualityRefresh = false)
            return
        }
        val sy = scrollOffsetY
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
            floor(minY - sy).toInt() - trailPad,
            ceil(maxX).toInt() + trailPad,
            ceil(maxY - sy).toInt() + trailPad
        )

        if (poly.size >= 3) {
            if (activeLassoMode == LassoMode.CREATE_EVENT || activeLassoMode == LassoMode.CREATE_TASK) {
                val selectedStrokes = strokes.filterIndexed { idx, s ->
                    val b = strokeBounds.getOrNull(idx)
                    if (b == null) false
                    else b.maxX >= minX && b.minX <= maxX && b.maxY >= minY && b.minY <= maxY
                }
                if (selectedStrokes.isNotEmpty()) {
                    val png = StrokeBitmapExporter.exportCleanWhitePng(selectedStrokes, density)
                    if (png != null) {
                        onLassoExtractToAppointment?.invoke(png, activeLassoMode == LassoMode.CREATE_TASK)
                    }
                }
                clearHardwareTrailInRectAndResume(clearRect)
                return
            }
            val res = StrokeEraserEngine.eraseInsideLasso(strokes, poly, density, strokeBounds)
            if (res.changed) {
                pushUndoSnapshot()
                strokes.clear()
                strokes.addAll(res.strokes)
                rebuildStrokeBounds()
                res.dirtyBounds?.let { b ->
                    clearRect.union(boundsToScreenRect(b, padPx = (14f * density).toInt()))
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
        if (autoReturnToPenAfterErase) {
            onAutoReturnToPen?.invoke()
        }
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
                    val r = boundsToScreenRect(b, padPx = (10f * density).toInt())
                    batchDirtyRect = if (batchDirtyRect == null) Rect(r) else batchDirtyRect!!.apply { union(r) }
                    gestureEraseUnionRect = if (gestureEraseUnionRect == null) Rect(r) else gestureEraseUnionRect!!.apply { union(r) }
                }
            }
        }

        val dirty = batchDirtyRect?.let { clampRectToView(it) }
        if (dirty != null && !dirty.isEmpty) {
            redrawInkInClipRect(dirty)
            invalidateDirtyRegion(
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
                invalidateDirtyRegion(unionRect, refreshMode = DirtyRefreshMode.HANDWRITING_CLEAN)
            }
            markDirtyAndScheduleSave()
            notifyToolbarState()
            if (autoReturnToPenAfterErase && activeTool == PenTool.ERASER) {
                onAutoReturnToPen?.invoke()
            }
        }
    }

    private fun toStrokePoint(tp: TouchPoint, scrollY: Float = scrollOffsetY): StrokePoint {
        val normP = if (tp.pressure > 1.0f) {
            (tp.pressure / maxOnyxPressure).coerceIn(0.05f, 1.0f)
        } else {
            tp.pressure.coerceIn(0.05f, 1.0f)
        }
        return StrokePoint(x = tp.x, y = tp.y + scrollY, pressure = normP, timestamp = tp.timestamp)
    }

    private fun drawStrokeToViewportInkCanvas(stroke: InkStroke) {
        val c = inkCanvas ?: return
        c.save()
        c.translate(0f, -scrollOffsetY)
        drawFullStroke(c, stroke)
        c.restore()
    }

    // --- Two-Finger Vertical Page Scroll & High-Speed Fallback Touch Handling ---

    private fun isStylusToolType(toolType: Int): Boolean =
        toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER

    private fun countNonStylusPointers(event: MotionEvent): Int {
        var count = 0
        for (i in 0 until event.pointerCount) {
            if (!isStylusToolType(event.getToolType(i))) count++
        }
        return count
    }

    private fun averageNonStylusY(event: MotionEvent): Float {
        var sum = 0f
        var count = 0
        for (i in 0 until event.pointerCount) {
            if (!isStylusToolType(event.getToolType(i))) {
                sum += event.getY(i)
                count++
            }
        }
        return if (count > 0) sum / count else event.y
    }

    private fun cancelInProgressFallbackGesture() {
        val hadDrawing = isDrawing || isFallbackLassoActive
        isDrawing = false
        isFallbackLassoActive = false
        activePointerId = MotionEvent.INVALID_POINTER_ID
        currentPoints.clear()
        activeHighlighterPath.reset()
        fallbackLassoPoints.clear()
        fallbackLassoPath.reset()
        pendingFallbackLassoRect = null
        if (hadDrawing) {
            redrawAllInkToBitmap()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val pointerIndex = event.actionIndex
        val toolType = event.getToolType(pointerIndex)

        if (isStylusToolType(toolType)) {
            lastStylusActivityMs = System.currentTimeMillis()
        }

        // 0. Tap-to-place task checkbox mode: next tap places the box right where user tapped!
        if (isPlacingTaskBox) {
            if (action == MotionEvent.ACTION_DOWN) {
                val halfBox = 10f * density
                val docX = (event.x - halfBox).coerceAtLeast(4f * density)
                val docY = (event.y + scrollOffsetY - halfBox).coerceAtLeast(4f * density)
                isPlacingTaskBox = false
                onTaskBoxPlaced?.invoke(docX, docY)
                invalidate()
                mainHandler.postDelayed({ syncOnyxRawDrawingState() }, 40L)
            }
            return true
        }

        // 1. Two-finger vertical scroll (works smoothly EVEN when Stylus-Only palm rejection is ON!)
        if (action == MotionEvent.ACTION_POINTER_DOWN && !isRawPenDown && countNonStylusPointers(event) >= 2) {
            if (!isTwoFingerScrolling) {
                isTwoFingerScrolling = true
                isWaitingForSecondFinger = false
                cancelInProgressFallbackGesture()
                pauseRawDrawingInternal()
                parent?.requestDisallowInterceptTouchEvent(true)
                lastScrollRedrawMs = 0L
            }
            twoFingerLastMidY = averageNonStylusY(event)
            return true
        }

        if (isTwoFingerScrolling) {
            when (action) {
                MotionEvent.ACTION_MOVE -> {
                    if (countNonStylusPointers(event) >= 2) {
                        val midY = averageNonStylusY(event)
                        val dy = midY - twoFingerLastMidY
                        if (abs(dy) >= 1f) {
                            val targetScroll = (scrollOffsetY - dy).coerceIn(0f, computeMaxScrollY())
                            twoFingerLastMidY = midY
                            if (abs(targetScroll - scrollOffsetY) >= 0.5f) {
                                scrollOffsetY = targetScroll
                                val now = System.currentTimeMillis()
                                if (now - lastScrollRedrawMs >= SCROLL_REDRAW_INTERVAL_MS) {
                                    lastScrollRedrawMs = now
                                    redrawTemplateBitmap()
                                    redrawAllInkToBitmap()
                                    invalidate()
                                    if (width > 0 && height > 0) {
                                        BooxEpdHelper.invalidateDirtyErase(this, 0, 0, width, height)
                                    }
                                }
                            }
                        }
                    }
                    return true
                }
                MotionEvent.ACTION_POINTER_UP -> {
                    // Stay in two-finger scroll mode until all fingers lift so the remaining finger never draws
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isTwoFingerScrolling = false
                    parent?.requestDisallowInterceptTouchEvent(false)
                    redrawTemplateBitmap()
                    redrawAllInkToBitmap()
                    renderFullViewAndResumeRaw(qualityRefresh = true)
                    return true
                }
                else -> return true
            }
        }

        // 2. Smart palm rejection when Stylus-Only is enabled:
        //    Accept single-finger ACTION_DOWN silently (without drawing!) ONLY so Android will still
        //    deliver ACTION_POINTER_DOWN if the user places a second finger to scroll the page!
        if (stylusOnly && !isStylusToolType(toolType)) {
            when (action) {
                MotionEvent.ACTION_DOWN -> {
                    isWaitingForSecondFinger = true
                    waitingFingerWasLikelyPalm = event.getTouchMajor(pointerIndex) > 34f * density ||
                        event.getSize(pointerIndex) > 0.14f
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isWaitingForSecondFinger) return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isWaitingForSecondFinger) {
                        isWaitingForSecondFinger = false
                        parent?.requestDisallowInterceptTouchEvent(false)
                        if (action == MotionEvent.ACTION_UP && toolType == MotionEvent.TOOL_TYPE_FINGER) {
                            val now = System.currentTimeMillis()
                            val recentlyUsedStylus = (now - lastStylusActivityMs) < 5000L
                            if (!waitingFingerWasLikelyPalm && !recentlyUsedStylus && (now - lastFingerHintMs) > 25_000L) {
                                lastFingerHintMs = now
                                onFingerRejectedHint?.invoke()
                            }
                        }
                        return true
                    }
                }
            }
            return false
        }

        // If Onyx hardware raw drawing handles stylus, never double-process stylus MotionEvents
        if (isOnyxRawActive && !isOverlayPaused && isStylusToolType(toolType)) {
            return true
        }

        if (action == MotionEvent.ACTION_DOWN) {
            requestUnbufferedDispatch(event)
            parent?.requestDisallowInterceptTouchEvent(true)
        }

        val sy = scrollOffsetY
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                val isHardwareEraser = toolType == MotionEvent.TOOL_TYPE_ERASER ||
                    (event.buttonState and MotionEvent.BUTTON_STYLUS_PRIMARY) != 0 ||
                    (event.buttonState and MotionEvent.BUTTON_STYLUS_SECONDARY) != 0

                effectiveTool = if (isHardwareEraser) PenTool.ERASER else activeTool
                isDrawing = true

                val x = event.x
                val y = event.y + sy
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
                        lastFallbackLassoInvalidateMs = System.currentTimeMillis()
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
                            invalidateDirtySegment(x, y, x, y, activeWidthDp * density)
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
                            appendFallbackLassoPoint(event.getHistoricalX(idx, h), event.getHistoricalY(idx, h) + sy)
                        }
                        appendFallbackLassoPoint(event.getX(idx), event.getY(idx) + sy)
                        maybeFlushFallbackLassoInvalidate()
                    } else {
                        val hSize = event.historySize
                        for (h in 0 until hSize) {
                            enqueueEraseSample(event.getHistoricalX(idx, h), event.getHistoricalY(idx, h) + sy)
                        }
                        enqueueEraseSample(event.getX(idx), event.getY(idx) + sy)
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
                    val hy = event.getHistoricalY(idx, h) + sy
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
                val cy = event.getY(idx) + sy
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
                    invalidateDirtySegment(dirtyMinX, dirtyMinY, dirtyMaxX, dirtyMaxY, maxStrokePx)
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
                        inkCanvas?.let { c ->
                            c.save()
                            c.translate(0f, -scrollOffsetY)
                            c.drawPath(activeHighlighterPath, highlighterPaint)
                            c.restore()
                        }
                        activeHighlighterPath.reset()
                        invalidate()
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
                val sy = scrollOffsetY
                val seg = Rect(
                    floor(min(prev.first, x)).toInt() - pad,
                    floor(min(prev.second, y) - sy).toInt() - pad,
                    ceil(max(prev.first, x)).toInt() + pad,
                    ceil(max(prev.second, y) - sy).toInt() + pad
                )
                pendingFallbackLassoRect = pendingFallbackLassoRect?.apply { union(seg) } ?: seg
            }
        }
    }

    private fun maybeFlushFallbackLassoInvalidate() {
        val now = System.currentTimeMillis()
        val rect = pendingFallbackLassoRect ?: return
        if (now - lastFallbackLassoInvalidateMs >= ERASE_BLIT_INTERVAL_MS) {
            lastFallbackLassoInvalidateMs = now
            pendingFallbackLassoRect = null
            val safe = clampRectToView(rect)
            if (!safe.isEmpty) {
                invalidateDirtyRegion(safe, refreshMode = DirtyRefreshMode.FAST_DU)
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
                    val safe = clampRectToView(boundsToScreenRect(b, (14f * density).toInt()))
                    if (!safe.isEmpty) redrawInkInClipRect(safe) else redrawAllInkToBitmap()
                } ?: redrawAllInkToBitmap()
                markDirtyAndScheduleSave()
                notifyToolbarState()
            }
        }
        invalidate()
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
                inkCanvas?.let { c ->
                    c.save()
                    c.translate(0f, -scrollOffsetY)
                    c.drawPath(tempSegmentPath, penPaint)
                    c.restore()
                }
            }

            PenTool.QALAM -> {
                strokePx = qalamNibPx(activeWidthDp, smoothedPressure)
                inkCanvas?.let { c ->
                    c.save()
                    c.translate(0f, -scrollOffsetY)
                    drawQalamSegment(c, lastX, lastY, x, y, strokePx, activeColorInt)
                    c.restore()
                }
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
        inkCanvas?.let { c ->
            c.save()
            c.translate(0f, -scrollOffsetY)
            c.drawCircle(x, y, radius, fillPaint)
            c.restore()
        }
        invalidateDirtySegment(x, y, x, y, radius * 2.2f)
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
        inkCanvas?.let { c ->
            c.save()
            c.translate(0f, -scrollOffsetY)
            c.drawPath(qalamRibbonPath, fillPaint)
            c.restore()
        }
        invalidateDirtySegment(x, y, x, y, nibPx * 1.4f)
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

    // --- Localized View Invalidation & Clipped Bitmap Redraws ---

    private enum class DirtyRefreshMode {
        NONE,
        FAST_DU,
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

    private fun boundsToScreenRect(b: StrokeEraserEngine.BoundsBox, padPx: Int): Rect {
        val sy = scrollOffsetY
        return Rect(
            floor(b.minX).toInt() - padPx,
            floor(b.minY - sy).toInt() - padPx,
            ceil(b.maxX).toInt() + padPx,
            ceil(b.maxY - sy).toInt() + padPx
        )
    }

    private fun clampRectToView(r: Rect): Rect = Rect(
        r.left.coerceIn(0, width.coerceAtLeast(0)),
        r.top.coerceIn(0, height.coerceAtLeast(0)),
        r.right.coerceIn(0, width.coerceAtLeast(0)),
        r.bottom.coerceIn(0, height.coerceAtLeast(0))
    )

    @Suppress("DEPRECATION")
    private fun invalidateDirtyRegion(rect: Rect, refreshMode: DirtyRefreshMode) {
        if (!isViewReady || rect.isEmpty) return
        invalidate(rect.left, rect.top, rect.right, rect.bottom)
        when (refreshMode) {
            DirtyRefreshMode.NONE -> Unit
            DirtyRefreshMode.FAST_DU -> BooxEpdHelper.invalidateDirtyErase(this, rect.left, rect.top, rect.right, rect.bottom)
            DirtyRefreshMode.HANDWRITING_CLEAN -> BooxEpdHelper.invalidateHandwritingRegion(this, rect.left, rect.top, rect.right, rect.bottom)
        }
    }

    private fun invalidateDirtySegment(minX: Float, minY: Float, maxX: Float, maxY: Float, strokePx: Float) {
        val pad = strokePx + 10f
        val sy = scrollOffsetY
        val r = clampRectToView(
            Rect(
                floor(minX - pad).toInt(),
                floor(minY - sy - pad).toInt(),
                ceil(maxX + pad).toInt(),
                ceil(maxY - sy + pad).toInt()
            )
        )
        if (!r.isEmpty) {
            invalidateDirtyRegion(r, refreshMode = DirtyRefreshMode.NONE)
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
            isRtl = isRtlLayout,
            scrollOffsetY = scrollOffsetY
        )
    }

    private fun redrawInkInClipRect(clip: Rect) {
        val c = inkCanvas ?: return
        if (clip.isEmpty) return
        val sy = scrollOffsetY
        val docClipBox = StrokeEraserEngine.BoundsBox(
            clip.left.toFloat(),
            clip.top.toFloat() + sy,
            clip.right.toFloat(),
            clip.bottom.toFloat() + sy
        )
        c.save()
        c.clipRect(clip)
        c.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        c.translate(0f, -sy)
        for (i in strokes.indices) {
            val b = strokeBounds.getOrNull(i)
            if (b == null || b.intersects(docClipBox)) {
                drawFullStroke(c, strokes[i])
            }
        }
        c.restore()
    }

    private fun redrawAllInkToBitmap() {
        val c = inkCanvas ?: return
        val bmp = inkBitmap ?: return
        val sy = scrollOffsetY
        val visibleDocBox = StrokeEraserEngine.BoundsBox(
            -64f,
            sy - 64f,
            bmp.width.toFloat() + 64f,
            sy + bmp.height.toFloat() + 64f
        )
        c.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        c.save()
        c.translate(0f, -sy)
        for (i in strokes.indices) {
            val b = strokeBounds.getOrNull(i)
            if (b == null || b.intersects(visibleDocBox)) {
                drawFullStroke(c, strokes[i])
            }
        }
        c.restore()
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
        val adjP = (pressure * pressureSensitivity).coerceIn(0.05f, 1.0f)
        val factor = 0.55f + adjP * 0.85f
        return max(1.2f * density, widthDp * density * factor)
    }

    private fun qalamNibPx(widthDp: Float, pressure: Float): Float {
        val adjP = (pressure * pressureSensitivity).coerceIn(0.05f, 1.0f)
        val factor = 0.72f + adjP * 0.55f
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
        private const val SCROLL_REDRAW_INTERVAL_MS = 45L
    }
}
