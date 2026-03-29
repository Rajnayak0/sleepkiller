package com.madan.sleepkiller

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.min
import kotlin.math.sqrt

class HellTunnelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Number of tunnel rings visible at once
    private val ringCount = 14

    // Speed: how fast rings move outward per ms (fraction of screen width per second)
    private val speedPerSecond = 0.7f  // 0.7 = rush fast

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }

    private val bgPaint = Paint().apply {
        style = Paint.Style.FILL
        color = Color.BLACK
    }

    private var startTime = SystemClock.elapsedRealtime()

    init {
        // Hardware accelerated rendering for smooth animation
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w == 0f || h == 0f) return

        val cx = w / 2f
        val cy = h / 2f
        val maxRadius = sqrt((w * w + h * h).toDouble()).toFloat() / 2f * 1.1f

        // Black background
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Draw radial background gradient (deep red glow from center)
        val radialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, maxRadius,
                intArrayOf(Color.parseColor("#3A0000"), Color.parseColor("#000000")),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, radialPaint)

        // Compute phase offset from elapsed time
        val elapsed = (SystemClock.elapsedRealtime() - startTime) / 1000f
        val phase = (elapsed * speedPerSecond) % (1f / ringCount)

        // Draw tunnel perspective lines (radial, like walls of a tunnel)
        val lineCount = 16
        val lineAlpha = 50
        for (i in 0 until lineCount) {
            val angle = (i.toFloat() / lineCount) * 2 * Math.PI
            val ex = cx + maxRadius * Math.cos(angle).toFloat()
            val ey = cy + maxRadius * Math.sin(angle).toFloat()
            linePaint.color = Color.argb(lineAlpha, 180, 0, 0)
            linePaint.strokeWidth = 1f
            canvas.drawLine(cx, cy, ex, ey, linePaint)
        }

        // Draw animated concentric rings rushing outward
        for (i in 0 until ringCount) {
            val fraction = (i.toFloat() / ringCount + phase * ringCount) % 1f
            val radius = fraction * maxRadius

            // Alpha: fades near center (0) and near edge (maxRadius)
            val alpha = when {
                fraction < 0.15f -> (fraction / 0.15f * 200).toInt()
                fraction > 0.75f -> ((1f - fraction) / 0.25f * 200).toInt()
                else -> 200
            }
            if (alpha <= 0) continue

            // Color: dark red at center → bright red → orange-red tint at edges
            val redIntensity = when {
                fraction < 0.5f -> (fraction * 2 * 200 + 30).toInt().coerceIn(30, 255)
                else -> ((1f - fraction) * 2 * 200 + 30).toInt().coerceIn(30, 255)
            }
            val greenIntensity = (redIntensity * 0.05f).toInt()

            // Stroke width thickens as rings get bigger (perspective)
            val strokeWidth = 1.5f + fraction * 7f
            ringPaint.strokeWidth = strokeWidth
            ringPaint.color = Color.argb(alpha, redIntensity, greenIntensity, 0)

            // Draw ellipse ring (slightly wider than tall for perspective tunnel feel)
            val rx = radius
            val ry = radius * 0.7f   // Squish vertically — perspective ellipse
            val rect = RectF(cx - rx, cy - ry, cx + rx, cy + ry)
            canvas.drawOval(rect, ringPaint)

            // Glow halo on select rings
            if (i % 3 == 0 && fraction in 0.1f..0.85f) {
                glowPaint.strokeWidth = strokeWidth + 4f
                glowPaint.color = Color.argb((alpha * 0.3f).toInt(), 255, 50, 0)
                canvas.drawOval(rect, glowPaint)
            }
        }

        // Re-draw constantly
        postInvalidateOnAnimation()
    }
}
