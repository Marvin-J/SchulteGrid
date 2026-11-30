package com.example.schulte

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

/** 礼花效果：两侧礼炮 + 从天而降的彩带，不拦截触摸 */
class ConfettiView(context: Context) : View(context) {

    private class P(
        var x: Float, var y: Float,
        var vx: Float, var vy: Float,
        var rot: Float, val vr: Float,
        val w: Float, val h: Float,
        val color: Int,
        var flip: Float, val vf: Float
    )

    private val ps = ArrayList<P>()
    private val rnd = Random()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = resources.displayMetrics.density
    private val colors = intArrayOf(
        Color.parseColor("#FF5C5C"), Color.parseColor("#FFB020"),
        Color.parseColor("#FFE14D"), Color.parseColor("#3DD68C"),
        Color.parseColor("#4F7CFF"), Color.parseColor("#B66DFF"),
        Color.parseColor("#FF6FB5"), Color.parseColor("#2EC4F1")
    )

    private var running = false
    private var startNs = 0L
    private var lastNs = 0L
    private var wave = 0

    init {
        isClickable = false
        isFocusable = false
    }

    fun burst() {
        ps.clear()
        running = true
        startNs = System.nanoTime()
        lastNs = startNs
        wave = 0
        invalidate()
    }

    fun stop() {
        running = false
        ps.clear()
        invalidate()
    }

    private fun make(x: Float, y: Float, vx: Float, vy: Float) = P(
        x, y, vx, vy,
        rnd.nextFloat() * 360f, (rnd.nextFloat() - 0.5f) * 720f,
        d * (6f + rnd.nextFloat() * 6f), d * (3f + rnd.nextFloat() * 3f),
        colors[rnd.nextInt(colors.size)],
        rnd.nextFloat() * 6.28f, 3f + rnd.nextFloat() * 8f
    )

    private fun cannon(fromLeft: Boolean, count: Int) {
        val w = width.toFloat()
        val h = height.toFloat()
        repeat(count) {
            val ang = Math.toRadians(50.0 + rnd.nextDouble() * 30.0)
            val sp = h * (1.4f + rnd.nextFloat() * 1.4f)
            val dir = if (fromLeft) 1f else -1f
            ps.add(
                make(
                    if (fromLeft) 0f else w, h * 0.9f,
                    (cos(ang) * sp).toFloat() * dir,
                    -(sin(ang) * sp).toFloat()
                )
            )
        }
    }

    private fun rain(count: Int) {
        val w = width.toFloat()
        val h = height.toFloat()
        repeat(count) {
            ps.add(
                make(
                    rnd.nextFloat() * w, -rnd.nextFloat() * h * 0.15f,
                    (rnd.nextFloat() - 0.5f) * 200f * d,
                    h * (0.05f + rnd.nextFloat() * 0.2f)
                )
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (!running || width == 0) return
        val now = System.nanoTime()
        var dt = (now - lastNs) / 1e9f
        lastNs = now
        if (dt > 0.05f) dt = 0.05f
        val t = (now - startNs) / 1e9f
        val h = height.toFloat()

        if (wave == 0) { cannon(true, 60); cannon(false, 60); wave = 1 }
        if (wave == 1 && t > 0.6f) { rain(90); wave = 2 }
        if (wave == 2 && t > 1.2f) { cannon(true, 40); cannon(false, 40); wave = 3 }

        val g = h * 0.9f
        val k = 2.6f
        val it = ps.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.vx -= p.vx * k * dt
            p.vy += (g - k * p.vy) * dt
            p.x += (p.vx + sin(p.flip) * 25f * d) * dt
            p.y += p.vy * dt
            p.rot += p.vr * dt
            p.flip += p.vf * dt
            if (p.y > h + 60f && p.vy > 0) { it.remove(); continue }

            paint.color = p.color
            canvas.save()
            canvas.translate(p.x, p.y)
            canvas.rotate(p.rot)
            canvas.scale(1f, cos(p.flip))
            canvas.drawRect(-p.w / 2, -p.h / 2, p.w / 2, p.h / 2, paint)
            canvas.restore()
        }

        if ((wave == 3 && ps.isEmpty()) || t > 7f) {
            running = false
            ps.clear()
        } else {
            postInvalidateOnAnimation()
        }
    }
}
