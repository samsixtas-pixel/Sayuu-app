package tz.sayuu.app.ui.common

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import tz.sayuu.app.R
import java.math.BigDecimal

class SimpleBarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    data class BarItem(val label: String, val valueMl: Long)

    private var bars: List<BarItem> = emptyList()
    private var revealFraction = 1f
    private var revealAnimator: ValueAnimator? = null

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.brand_primary)
        style = Paint.Style.FILL
    }
    private val emptyBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.divider_subtle)
        style = Paint.Style.FILL
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textSize = android.util.TypedValue.applyDimension(
            android.util.TypedValue.COMPLEX_UNIT_SP, 11f, resources.displayMetrics
        )
        textAlign = Paint.Align.CENTER
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_primary)
        textSize = android.util.TypedValue.applyDimension(
            android.util.TypedValue.COMPLEX_UNIT_SP, 10f, resources.displayMetrics
        )
        textAlign = Paint.Align.CENTER
    }
    private val rect = RectF()

    fun setData(items: List<BarItem>) {
        bars = items
        revealAnimator?.cancel()
        if (items.isEmpty() || !UiAnimations.animationsEnabled()) {
            revealFraction = 1f
            invalidate()
            return
        }
        revealFraction = 0f
        revealAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 450L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                revealFraction = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (bars.isEmpty()) return

        val density = resources.displayMetrics.density
        val topPad = 22f * density
        val bottomPad = 24f * density
        val chartHeight = (height - topPad - bottomPad).coerceAtLeast(16f * density)
        val slotWidth = width.toFloat() / bars.size
        val barWidth = (slotWidth * 0.48f).coerceAtMost(30f * density)
        val maxVal = (bars.maxOfOrNull { it.valueMl } ?: 0L).coerceAtLeast(1000L)
        val corner = 7f * density

        bars.forEachIndexed { index, item ->
            val cx = slotWidth * index + slotWidth / 2f
            val ratio = (item.valueMl.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * revealFraction
            val barH = (chartHeight * ratio).coerceAtLeast(4f * density)
            val bottom = topPad + chartHeight
            val top = bottom - barH
            rect.set(cx - barWidth / 2f, top, cx + barWidth / 2f, bottom)
            canvas.drawRoundRect(rect, corner, corner, if (item.valueMl > 0L) barPaint else emptyBarPaint)

            val valueText = if (item.valueMl > 0L) {
                BigDecimal.valueOf(item.valueMl, 3).stripTrailingZeros().toPlainString()
            } else {
                "0"
            }
            valuePaint.alpha = (255 * revealFraction).toInt().coerceIn(0, 255)
            canvas.drawText(valueText, cx, top - 6f * density, valuePaint)
            canvas.drawText(item.label, cx, height - 6f * density, labelPaint)
        }
    }

    override fun onDetachedFromWindow() {
        revealAnimator?.cancel()
        super.onDetachedFromWindow()
    }
}
