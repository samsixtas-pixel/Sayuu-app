package tz.sayuu.app.ui.common

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import tz.sayuu.app.R

class AnimatedCheckmarkView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var progress = 1f
    private var animator: ValueAnimator? = null

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.status_paid_bg)
        style = Paint.Style.FILL
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.status_paid)
        style = Paint.Style.STROKE
    }
    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.status_paid)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val fullPath = Path()
    private val drawnPath = Path()
    private val pathMeasure = PathMeasure()

    fun play() {
        animator?.cancel()
        if (!UiAnimations.animationsEnabled()) {
            progress = 1f
            scaleX = 1f
            scaleY = 1f
            invalidate()
            return
        }
        progress = 0f
        scaleX = 0.84f
        scaleY = 0.84f
        animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(460L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 480L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = (w.coerceAtMost(h) * 0.44f)
        ringPaint.strokeWidth = (r * 0.08f).coerceAtLeast(3f)
        checkPaint.strokeWidth = (r * 0.14f).coerceAtLeast(5f)

        fullPath.reset()
        fullPath.moveTo(cx - r * 0.36f, cy + r * 0.02f)
        fullPath.lineTo(cx - r * 0.08f, cy + r * 0.28f)
        fullPath.lineTo(cx + r * 0.38f, cy - r * 0.24f)
        pathMeasure.setPath(fullPath, false)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width * 0.5f
        val cy = height * 0.5f
        val r = (width.coerceAtMost(height) * 0.44f)
        canvas.drawCircle(cx, cy, r, bgPaint)
        canvas.drawCircle(cx, cy, r, ringPaint)

        drawnPath.reset()
        val stop = pathMeasure.length * progress.coerceIn(0f, 1f)
        if (stop > 0f) {
            pathMeasure.getSegment(0f, stop, drawnPath, true)
            canvas.drawPath(drawnPath, checkPaint)
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}
