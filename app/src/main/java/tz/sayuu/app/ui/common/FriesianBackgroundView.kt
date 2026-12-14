package tz.sayuu.app.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import tz.sayuu.app.R
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders subtle, softly blurred organic Friesian cow-spot shapes in asymmetrical positions
 * over a clean surface. Spots are pre-rendered into an offscreen half-resolution bitmap on
 * size changes for smooth zero-allocation drawing across all API levels.
 */
class FriesianBackgroundView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    enum class Intensity {
        SUBTLE,
        PROMINENT,
        HERO_DARK
    }

    var intensity: Intensity = Intensity.SUBTLE
        set(value) {
            if (field != value) {
                field = value
                rebuildBitmap(width, height)
                invalidate()
            }
        }

    private var cachedBitmap: Bitmap? = null
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val destRect = Rect()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildBitmap(w, h)
    }

    override fun onDetachedFromWindow() {
        cachedBitmap?.recycle()
        cachedBitmap = null
        super.onDetachedFromWindow()
    }

    private fun rebuildBitmap(w: Int, h: Int) {
        cachedBitmap?.recycle()
        cachedBitmap = null
        if (w <= 0 || h <= 0) return

        val bw = (w / 2).coerceAtLeast(1)
        val bh = (h / 2).coerceAtLeast(1)
        val bmp = createBitmap(bw, bh)
        val c = Canvas(bmp)

        val baseColor = when (intensity) {
            Intensity.HERO_DARK -> ContextCompat.getColor(context, R.color.white)
            else -> ContextCompat.getColor(context, R.color.friesian_spot_color)
        }

        val blurRadius = (bw.coerceAtMost(bh) * 0.085f).coerceAtLeast(12f)
        val spotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            style = Paint.Style.FILL
            maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
        }

        data class SpotSpec(
            val cxNorm: Float,
            val cyNorm: Float,
            val rxNorm: Float,
            val ryNorm: Float,
            val seed: Int,
            val alphaInt: Int
        )

        val spots = when (intensity) {
            Intensity.PROMINENT -> listOf(
                SpotSpec(0.10f, 0.08f, 0.24f, 0.16f, 1, 28),
                SpotSpec(0.88f, 0.16f, 0.28f, 0.20f, 2, 24),
                SpotSpec(0.22f, 0.46f, 0.18f, 0.12f, 3, 16),
                SpotSpec(0.84f, 0.72f, 0.30f, 0.22f, 4, 26),
                SpotSpec(0.12f, 0.88f, 0.22f, 0.15f, 5, 20)
            )
            Intensity.HERO_DARK -> listOf(
                SpotSpec(0.86f, 0.22f, 0.30f, 0.34f, 2, 22),
                SpotSpec(0.14f, 0.80f, 0.22f, 0.26f, 5, 16)
            )
            Intensity.SUBTLE -> listOf(
                SpotSpec(0.88f, 0.12f, 0.22f, 0.14f, 2, 18),
                SpotSpec(0.08f, 0.34f, 0.18f, 0.13f, 1, 14),
                SpotSpec(0.80f, 0.78f, 0.24f, 0.16f, 4, 16)
            )
        }

        spots.forEach { spec ->
            spotPaint.alpha = spec.alphaInt
            val path = buildOrganicSpotPath(
                cx = spec.cxNorm * bw,
                cy = spec.cyNorm * bh,
                rx = spec.rxNorm * bw,
                ry = spec.ryNorm * bh,
                seed = spec.seed
            )
            c.drawPath(path, spotPaint)
        }

        cachedBitmap = bmp
    }

    private fun buildOrganicSpotPath(
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        seed: Int
    ): Path {
        val points = 10
        val xs = FloatArray(points)
        val ys = FloatArray(points)
        val angleStep = (2.0 * Math.PI) / points

        for (i in 0 until points) {
            val angle = i * angleStep + seed * 0.43
            val wobble = 1f +
                0.24f * sin((i * 2.0 + seed * 1.7)).toFloat() +
                0.14f * cos((i * 3.0 - seed * 0.9)).toFloat()
            xs[i] = cx + cos(angle).toFloat() * rx * wobble
            ys[i] = cy + sin(angle).toFloat() * ry * wobble
        }

        val path = Path()
        val startMidX = (xs[points - 1] + xs[0]) * 0.5f
        val startMidY = (ys[points - 1] + ys[0]) * 0.5f
        path.moveTo(startMidX, startMidY)
        for (i in 0 until points) {
            val next = (i + 1) % points
            val midX = (xs[i] + xs[next]) * 0.5f
            val midY = (ys[i] + ys[next]) * 0.5f
            path.quadTo(xs[i], ys[i], midX, midY)
        }
        path.close()
        return path
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bmp = cachedBitmap ?: return
        destRect.set(0, 0, width, height)
        canvas.drawBitmap(bmp, null, destRect, bitmapPaint)
    }
}
