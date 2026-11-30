package com.example.schulte

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import kotlin.math.floor
import kotlin.math.min

/** 舒尔特方格：按 1、2、3… 的顺序依次点击 */
class SchulteBoardView(context: Context) : View(context) {

    interface Listener {
        fun onCorrect(next: Int)
        fun onFinished()
    }

    var listener: Listener? = null

    private var n = 3
    private var numbers = IntArray(9)
    private var next = 1
    private var finished = false
    private var wrongIndex = -1

    private val d = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * d
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val rect = RectF()
    private val clearWrong = Runnable { wrongIndex = -1; invalidate() }

    fun reset(size: Int) {
        n = size
        val total = n * n
        var list = (1..total).shuffled()
        while (list == list.sorted()) list = (1..total).shuffled()
        numbers = list.toIntArray()
        next = 1
        finished = false
        wrongIndex = -1
        removeCallbacks(clearWrong)
        invalidate()
    }

    private val gap get() = 8f * d
    private fun side() = min(width, height).toFloat()
    private fun left() = (width - side()) / 2f
    private fun top() = (height - side()) / 2f
    private fun cell() = (side() - gap * (n - 1)) / n

    override fun onDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return
        val c = cell()
        val g = gap
        val radius = c * 0.2f
        val lift = 3f * d
        text.textSize = c * 0.46f
        val fm = text.fontMetrics

        for (i in 0 until n * n) {
            val r = i / n
            val col = i % n
            val x = left() + col * (c + g)
            val y = top() + r * (c + g)
            val num = numbers[i]

            val done = num < next
            val wrong = i == wrongIndex

            // 底部阴影
            fill.color = Color.parseColor("#D5DCEA")
            rect.set(x, y + lift, x + c, y + c + lift)
            canvas.drawRoundRect(rect, radius, radius, fill)

            // 格子
            fill.color = when {
                wrong -> Color.parseColor("#FFE0E0")
                done -> Color.parseColor("#DDF5E3")
                else -> Color.WHITE
            }
            rect.set(x, y, x + c, y + c)
            canvas.drawRoundRect(rect, radius, radius, fill)

            stroke.color = when {
                wrong -> Color.parseColor("#FF6B6B")
                done -> Color.parseColor("#9AD5AB")
                else -> Color.parseColor("#E3E8F2")
            }
            canvas.drawRoundRect(rect, radius, radius, stroke)

            text.color = when {
                wrong -> Color.parseColor("#E03131")
                done -> Color.parseColor("#9AD5AB")
                else -> Color.parseColor("#2B3445")
            }
            val cy = y + c / 2f - (fm.ascent + fm.descent) / 2f
            canvas.drawText(num.toString(), x + c / 2f, cy, text)
        }
    }

    private fun hit(px: Float, py: Float): Int {
        val step = cell() + gap
        val fx = px - left()
        val fy = py - top()
        if (fx < 0 || fy < 0) return -1
        val col = floor(fx / step).toInt()
        val row = floor(fy / step).toInt()
        if (col !in 0 until n || row !in 0 until n) return -1
        return row * n + col
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val a = e.actionMasked
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) {
            if (finished) return true
            val idx = hit(e.getX(e.actionIndex), e.getY(e.actionIndex))
            if (idx < 0) return true
            val num = numbers[idx]
            if (num == next) {
                next++
                invalidate()
                if (next > n * n) {
                    finished = true
                    listener?.onFinished()
                } else {
                    listener?.onCorrect(next)
                }
            } else if (num > next) {
                wrongIndex = idx
                invalidate()
                removeCallbacks(clearWrong)
                postDelayed(clearWrong, 250)
            }
        }
        return true
    }
}
