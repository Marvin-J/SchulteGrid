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

/** 舒尔特方格：按 1、2、3… 的顺序依次点击。格子始终为正方形，整体居中并尽量铺满可用空间 */
class SchulteBoardView(context: Context) : View(context) {

    interface Listener {
        fun onStart()              // 第一次点击格子（开始计时）
        fun onCorrect(next: Int)   // 点对了，next 为下一个要找的数字
        fun onWrong()
        fun onFinished()
    }

    var listener: Listener? = null

    private var cols = 3
    private var rows = 3
    private var numbers = IntArray(9)
    private var next = 1
    private var started = false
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

    val total get() = cols * rows

    fun reset(c: Int, r: Int) {
        cols = c
        rows = r
        var list = (1..total).shuffled()
        while (list == list.sorted()) list = (1..total).shuffled()
        numbers = list.toIntArray()
        next = 1
        started = false
        finished = false
        wrongIndex = -1
        removeCallbacks(clearWrong)
        invalidate()
    }

    private val gap get() = 8f * d

    // 正方形格子：宽高两个方向取较小者
    private fun cell(): Float {
        val cw = (width - gap * (cols - 1)) / cols
        val ch = (height - gap * (rows - 1)) / rows
        return min(cw, ch)
    }

    private fun gridW(c: Float) = c * cols + gap * (cols - 1)
    private fun gridH(c: Float) = c * rows + gap * (rows - 1)

    override fun onDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return
        val c = cell()
        val g = gap
        val left = (width - gridW(c)) / 2f
        val top = (height - gridH(c)) / 2f
        val radius = c * 0.2f
        val lift = 3f * d
        text.textSize = c * 0.46f
        val fm = text.fontMetrics

        for (i in 0 until total) {
            val r = i / cols
            val col = i % cols
            val x = left + col * (c + g)
            val y = top + r * (c + g)
            val num = numbers[i]
            val done = num < next
            val wrong = i == wrongIndex

            fill.color = Color.parseColor("#D5DCEA")
            rect.set(x, y + lift, x + c, y + c + lift)
            canvas.drawRoundRect(rect, radius, radius, fill)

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
        val c = cell()
        val step = c + gap
        val fx = px - (width - gridW(c)) / 2f
        val fy = py - (height - gridH(c)) / 2f
        if (fx < 0 || fy < 0) return -1
        val col = floor(fx / step).toInt()
        val row = floor(fy / step).toInt()
        if (col !in 0 until cols || row !in 0 until rows) return -1
        return row * cols + col
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val a = e.actionMasked
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) {
            if (finished) return true
            val idx = hit(e.getX(e.actionIndex), e.getY(e.actionIndex))
            if (idx < 0) return true
            val num = numbers[idx]
            if (num < next) return true // 已经找到的格子，忽略

            if (!started) {
                started = true
                listener?.onStart()
            }
            if (num == next) {
                next++
                invalidate()
                if (next > total) {
                    finished = true
                    listener?.onFinished()
                } else {
                    listener?.onCorrect(next)
                }
            } else {
                wrongIndex = idx
                invalidate()
                removeCallbacks(clearWrong)
                postDelayed(clearWrong, 250)
                listener?.onWrong()
            }
        }
        return true
    }
}
