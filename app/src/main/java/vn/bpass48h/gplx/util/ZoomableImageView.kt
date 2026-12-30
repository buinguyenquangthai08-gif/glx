package vn.bpass48h.gplx.util

import android.content.Context
import android.graphics.Matrix
import android.graphics.PointF
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.appcompat.widget.AppCompatImageView

/**
 * Lightweight pinch-to-zoom, pan, and double-tap zoom ImageView for inspecting sa hình & road signs.
 */
class ZoomableImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {

    private val imgMatrix = Matrix()
    private val lastTouch = PointF()
    private var currentScale = 1f
    private val minScale = 1f
    private val maxScale = 4f
    private var baseFitted = false
    private val matrixValues = FloatArray(9)

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val factor = detector.scaleFactor
                val target = (currentScale * factor).coerceIn(minScale, maxScale)
                val applied = target / currentScale
                currentScale = target
                imgMatrix.postScale(applied, applied, detector.focusX, detector.focusY)
                clampTranslation()
                imageMatrix = imgMatrix
                return true
            }
        }
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (currentScale > 1.2f) {
                    fitCenterReset()
                } else {
                    val target = 2.5f
                    val factor = target / currentScale
                    currentScale = target
                    imgMatrix.postScale(factor, factor, e.x, e.y)
                    clampTranslation()
                    imageMatrix = imgMatrix
                }
                return true
            }
        }
    )

    init {
        scaleType = ScaleType.MATRIX
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (!baseFitted || changed) {
            fitCenterReset()
        }
    }

    fun fitCenterReset() {
        val d = drawable ?: return
        val vw = width.toFloat()
        val vh = height.toFloat()
        val dw = d.intrinsicWidth.toFloat()
        val dh = d.intrinsicHeight.toFloat()
        if (vw <= 0f || vh <= 0f || dw <= 0f || dh <= 0f) return
        val scale = minOf(vw / dw, vh / dh)
        val dx = (vw - dw * scale) * 0.5f
        val dy = (vh - dh * scale) * 0.5f
        imgMatrix.reset()
        imgMatrix.postScale(scale, scale)
        imgMatrix.postTranslate(dx, dy)
        currentScale = 1f
        imageMatrix = imgMatrix
        baseFitted = true
    }

    private fun clampTranslation() {
        val d = drawable ?: return
        imgMatrix.getValues(matrixValues)
        val transX = matrixValues[Matrix.MTRANS_X]
        val transY = matrixValues[Matrix.MTRANS_Y]
        val scaleX = matrixValues[Matrix.MSCALE_X]
        val scaleY = matrixValues[Matrix.MSCALE_Y]
        val contentW = d.intrinsicWidth * scaleX
        val contentH = d.intrinsicHeight * scaleY
        val vw = width.toFloat()
        val vh = height.toFloat()

        val fixX = when {
            contentW <= vw -> (vw - contentW) * 0.5f - transX
            transX > 0f -> -transX
            transX + contentW < vw -> vw - (transX + contentW)
            else -> 0f
        }
        val fixY = when {
            contentH <= vh -> (vh - contentH) * 0.5f - transY
            transY > 0f -> -transY
            transY + contentH < vh -> vh - (transY + contentH)
            else -> 0f
        }
        if (fixX != 0f || fixY != 0f) {
            imgMatrix.postTranslate(fixX, fixY)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> lastTouch.set(event.x, event.y)
            MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress && currentScale > 1f) {
                    val dx = event.x - lastTouch.x
                    val dy = event.y - lastTouch.y
                    imgMatrix.postTranslate(dx, dy)
                    clampTranslation()
                    imageMatrix = imgMatrix
                }
                lastTouch.set(event.x, event.y)
            }
            MotionEvent.ACTION_UP -> performClick()
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
