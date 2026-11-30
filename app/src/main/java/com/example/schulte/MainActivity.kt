package com.example.schulte

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity() {

    private val ACCENT = Color.parseColor("#4F7CFF")
    private val BG = Color.parseColor("#F5F7FB")
    private val TEXT = Color.parseColor("#2B3445")
    private val SUB = Color.parseColor("#8A94A8")
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    // 难度：格子数量不同（3×3 / 4×4 / 5×5）
    private val sizes = intArrayOf(3, 4, 5)
    private val names = arrayOf("简单", "普通", "困难")

    private lateinit var prefs: SharedPreferences
    private lateinit var board: SchulteBoardView
    private lateinit var confetti: ConfettiView
    private lateinit var overlay: FrameLayout
    private lateinit var card: LinearLayout
    private lateinit var bestTv: TextView
    private lateinit var timeTv: TextView
    private lateinit var nextTv: TextView
    private lateinit var resultTitle: TextView
    private lateinit var resultTime: TextView
    private lateinit var resultRecord: TextView
    private val chips = ArrayList<TextView>()

    private val handler = Handler(Looper.getMainLooper())
    private var level = 0
    private var playing = false
    private var paused = false
    private var startAt = 0L
    private var pausedElapsed = 0L

    private val tick = object : Runnable {
        override fun run() {
            if (playing && !paused) {
                timeTv.text = fmt(SystemClock.elapsedRealtime() - startAt, 1)
                handler.postDelayed(this, 50)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = BG
        if (Build.VERSION.SDK_INT >= 23) {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        prefs = getSharedPreferences("schulte", MODE_PRIVATE)
        level = prefs.getInt("level", 0).coerceIn(0, sizes.size - 1)
        buildUi()
        startGame() // 打开即按上次难度开始
    }

    override fun onPause() {
        super.onPause()
        if (playing && !paused) {
            pausedElapsed = SystemClock.elapsedRealtime() - startAt
            paused = true
            handler.removeCallbacks(tick)
        }
    }

    override fun onResume() {
        super.onResume()
        if (playing && paused) {
            startAt = SystemClock.elapsedRealtime() - pausedElapsed
            paused = false
            handler.post(tick)
        }
    }

    // ---------------- UI ----------------
    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun label(t: String, sp: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t
        textSize = sp
        setTextColor(color)
        gravity = Gravity.CENTER
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun statBlock(parent: LinearLayout, title: String, sp: Float, color: Int): TextView {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        col.addView(label(title, 13f, SUB))
        val v = label("--", sp, color, true)
        col.addView(v)
        parent.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        return v
    }

    private fun button(t: String, primary: Boolean, onClick: () -> Unit) = label(
        t, 17f, if (primary) Color.WHITE else Color.parseColor("#5A667A"), true
    ).apply {
        background = rounded(if (primary) ACCENT else Color.parseColor("#E6EAF2"), 16)
        setPadding(dp(12), dp(13), dp(12), dp(13))
        setOnClickListener { onClick() }
    }

    private fun buildUi() {
        val root = FrameLayout(this)
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(16))
        }

        // 难度选择
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (i in sizes.indices) {
            val tv = label("${names[i]}\n${sizes[i]}×${sizes[i]}", 15f, TEXT, true).apply {
                setPadding(0, dp(10), 0, dp(10))
                setOnClickListener { selectLevel(i) }
            }
            val lp = LinearLayout.LayoutParams(0, WRAP, 1f)
            if (i > 0) lp.leftMargin = dp(10)
            chipRow.addView(tv, lp)
            chips.add(tv)
        }
        main.addView(chipRow, LinearLayout.LayoutParams(MATCH, WRAP))

        // 数据栏
        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bestTv = statBlock(stats, "最佳(秒)", 20f, SUB)
        timeTv = statBlock(stats, "用时(秒)", 36f, ACCENT)
        nextTv = statBlock(stats, "请点", 28f, TEXT)
        main.addView(stats, LinearLayout.LayoutParams(MATCH, WRAP).apply {
            topMargin = dp(14); bottomMargin = dp(14)
        })

        // 棋盘
        board = SchulteBoardView(this)
        board.listener = object : SchulteBoardView.Listener {
            override fun onCorrect(next: Int) { nextTv.text = next.toString() }
            override fun onFinished() { finishGame() }
        }
        main.addView(board, LinearLayout.LayoutParams(MATCH, 0, 1f))

        // 重新开始
        main.addView(button("重新开始", false) { startGame() },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })

        // 结果弹层
        overlay = FrameLayout(this).apply {
            setBackgroundColor(0x99000000.toInt())
            visibility = View.GONE
            isClickable = true
        }
        card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = rounded(Color.WHITE, 28)
            setPadding(dp(24), dp(28), dp(24), dp(24))
        }
        resultTitle = label("🎉 太棒了!", 28f, TEXT, true)
        resultTime = label("", 46f, ACCENT, true)
        resultRecord = label("", 16f, SUB)
        card.addView(resultTitle)
        card.addView(resultTime, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(8) })
        card.addView(resultRecord, LinearLayout.LayoutParams(WRAP, WRAP).apply { bottomMargin = dp(22) })
        val btns = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        btns.addView(button("换难度", false) {
            confetti.stop(); overlay.visibility = View.GONE
        }, LinearLayout.LayoutParams(0, WRAP, 1f))
        btns.addView(button("再来一次", true) { startGame() },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(12) })
        card.addView(btns, LinearLayout.LayoutParams(MATCH, WRAP))
        overlay.addView(card, FrameLayout.LayoutParams(dp(300), WRAP, Gravity.CENTER))

        confetti = ConfettiView(this)

        root.addView(main, FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(overlay, FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(confetti, FrameLayout.LayoutParams(MATCH, MATCH))
        setContentView(root)
    }

    private fun updateChips() {
        for (i in chips.indices) {
            val sel = i == level
            chips[i].background = rounded(if (sel) ACCENT else Color.parseColor("#E6EAF2"), 14)
            chips[i].setTextColor(if (sel) Color.WHITE else Color.parseColor("#5A667A"))
        }
    }

    // ---------------- 游戏逻辑 ----------------
    private fun selectLevel(i: Int) {
        level = i
        prefs.edit().putInt("level", i).apply()
        startGame()
    }

    private fun bestOf(l: Int) = prefs.getLong("best_$l", 0L)

    private fun refreshBest() {
        val b = bestOf(level)
        bestTv.text = if (b == 0L) "--" else fmt(b, 2)
    }

    private fun startGame() {
        confetti.stop()
        overlay.visibility = View.GONE
        updateChips()
        board.reset(sizes[level])
        refreshBest()
        nextTv.text = "1"
        timeTv.text = "0.0"
        playing = true
        paused = false
        startAt = SystemClock.elapsedRealtime()
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    private fun finishGame() {
        playing = false
        handler.removeCallbacks(tick)
        val elapsed = SystemClock.elapsedRealtime() - startAt
        timeTv.text = fmt(elapsed, 2)
        nextTv.text = "✓"

        val old = bestOf(level)
        val isNew = old == 0L || elapsed < old
        if (isNew) prefs.edit().putLong("best_$level", elapsed).apply()
        refreshBest()

        resultTime.text = fmt(elapsed, 2) + " 秒"
        resultRecord.text = if (isNew) "🏆 新纪录!" else "最佳纪录 ${fmt(old, 2)} 秒"
        resultRecord.setTextColor(if (isNew) Color.parseColor("#F08C00") else SUB)

        card.scaleX = 0.6f; card.scaleY = 0.6f; card.alpha = 0f
        overlay.visibility = View.VISIBLE
        card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(350)
            .setInterpolator(OvershootInterpolator()).start()
        confetti.post { confetti.burst() }
    }

    private fun fmt(ms: Long, digits: Int) =
        String.format(Locale.US, "%." + digits + "f", ms / 1000.0)
}
