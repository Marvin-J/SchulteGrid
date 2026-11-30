package com.example.schulte

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import kotlin.math.max

class BarView(context: Context) : View(context) {

    var progress: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        val w = width.toFloat()
        paint.color = Color.parseColor("#E3E8F2")
        r.set(0f, 0f, w, h)
        canvas.drawRoundRect(r, h / 2, h / 2, paint)
        if (progress > 0f) {
            paint.color = Color.parseColor("#4F7CFF")
            r.set(0f, 0f, max(h, w * progress), h)
            canvas.drawRoundRect(r, h / 2, h / 2, paint)
        }
    }
}
