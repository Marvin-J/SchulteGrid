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
    private val CHIP_OFF = Color.parseColor("#E6EAF2")
    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private class Level(val name: String, val cols: Int, val rows: Int)

    // 难度：格子数量不同；竖屏手机上用 列×行，格子保持正方形
    private val levels = listOf(
        Level("入门", 2, 3),   // 6 格
        Level("简单", 3, 3),   // 9 格
        Level("普通", 4, 4),   // 16 格
        Level("进阶", 4, 5),   // 20 格
        Level("困难", 5, 5)    // 25 格
    )

    private lateinit var prefs: SharedPreferences
    private lateinit var sfx: SoundFx
    private lateinit var haptics: Haptics
    private lateinit var board: SchulteBoardView
    private lateinit var bar: BarView
    private lateinit var confetti: ConfettiView
    private lateinit var overlay: FrameLayout
    private lateinit var card: LinearLayout
    private lateinit var bestTv: TextView
    private lateinit var timeTv: TextView
    private lateinit var nextTv: TextView
    private lateinit var hintTv: TextView
    private lateinit var soundBtn: TextView
    private lateinit var vibeBtn: TextView
    private lateinit var resultStars: TextView
    private lateinit var resultTime: TextView
    private lateinit var resultRecord: TextView
    private lateinit var resultWrong: TextView
    private val chips = ArrayList<TextView>()

    private val handler = Handler(Looper.getMainLooper())
    private var level = 1
    private var running = false      // 计时中
    private var paused = false
    private var startAt = 0L
    private var pausedElapsed = 0L
    private var wrongCount = 0

    private val tick = object : Runnable {
        override fun run() {
            if (running && !paused) {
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
        sfx = SoundFx(this)
        haptics = Haptics(this)
        sfx.enabled = prefs.getBoolean("sound", true)
        haptics.enabled = prefs.getBoolean("vibe", true)
        level = prefs.getInt("level_v2", 1).coerceIn(0, levels.size - 1)
        buildUi()
        startGame() // 打开即按上次难度开始
    }

    override fun onPause() {
        super.onPause()
        if (running && !paused) {
            pausedElapsed = SystemClock.elapsedRealtime() - startAt
            paused = true
            handler.removeCallbacks(tick)
        }
    }

    override fun onResume() {
        super.onResume()
        if (running && paused) {
            startAt = SystemClock.elapsedRealtime() - pausedElapsed
            paused = false
            handler.post(tick)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(tick)
        sfx.release()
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
        background = rounded(if (primary) ACCENT else CHIP_OFF, 16)
        setPadding(dp(12), dp(13), dp(12), dp(13))
        setOnClickListener { onClick() }
    }

    private fun toggle(onClick: () -> Unit) = label("", 20f, TEXT).apply {
        background = rounded(Color.WHITE, 14)
        setPadding(dp(12), dp(6), dp(12), dp(6))
        setOnClickListener { onClick() }
    }

    private fun buildUi() {
        val root = FrameLayout(this)
        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(16))
        }

        // 顶部：标题 + 音效/震动开关
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(
            label("舒尔特方格", 18f, TEXT, true).apply { gravity = Gravity.CENTER_VERTICAL },
            LinearLayout.LayoutParams(0, WRAP, 1f)
        )
        soundBtn = toggle {
            sfx.enabled = !sfx.enabled
            prefs.edit().putBoolean("sound", sfx.enabled).apply()
            updateToggles()
            sfx.note(4)
        }
        vibeBtn = toggle {
            haptics.enabled = !haptics.enabled
            prefs.edit().putBoolean("vibe", haptics.enabled).apply()
            updateToggles()
            haptics.tap()
        }
        header.addView(soundBtn, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(8) })
        header.addView(vibeBtn, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(8) })
        main.addView(header, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(10) })

        // 难度选择
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (i in levels.indices) {
            val lv = levels[i]
            val tv = label("${lv.name}\n${lv.cols}×${lv.rows}", 13f, TEXT, true).apply {
                setPadding(0, dp(8), 0, dp(8))
                setOnClickListener { selectLevel(i) }
            }
            val lp = LinearLayout.LayoutParams(0, WRAP, 1f)
            if (i > 0) lp.leftMargin = dp(6)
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
            topMargin = dp(10); bottomMargin = dp(8)
        })

        // 提示 + 进度条
        hintTv = label("", 14f, SUB)
        main.addView(hintTv, LinearLayout.LayoutParams(MATCH, WRAP))
        bar = BarView(this)
        main.addView(bar, LinearLayout.LayoutParams(MATCH, dp(6)).apply {
            topMargin = dp(6); bottomMargin = dp(8)
        })

        // 棋盘（占满剩余空间，格子保持正方形并居中）
        board = SchulteBoardView(this)
        board.listener = object : SchulteBoardView.Listener {
            override fun onStart() { beginTiming() }
            override fun onCorrect(next: Int) { handleCorrect(next) }
            override fun onWrong() { handleWrong() }
            override fun onFinished() { finishGame() }
        }
        main.addView(board, LinearLayout.LayoutParams(MATCH, 0, 1f))

        // 重新开始
        main.addView(button("重新开始", false) { startGame() },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })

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
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        resultStars = label("", 38f, Color.parseColor("#F59F00"), true)
        resultTime = label("", 44f, ACCENT, true)
        resultRecord = label("", 16f, SUB, true)
        resultWrong = label("", 15f, SUB)
        card.addView(resultStars)
        card.addView(resultTime)
        card.addView(resultRecord, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(4) })
        card.addView(resultWrong, LinearLayout.LayoutParams(WRAP, WRAP).apply {
            topMargin = dp(2); bottomMargin = dp(20)
        })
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
        updateToggles()
    }

    private fun updateToggles() {
        soundBtn.text = if (sfx.enabled) "🔊" else "🔇"
        soundBtn.alpha = if (sfx.enabled) 1f else 0.5f
        vibeBtn.text = if (haptics.enabled) "📳" else "📴"
        vibeBtn.alpha = if (haptics.enabled) 1f else 0.5f
    }

    private fun updateChips() {
        for (i in chips.indices) {
            val sel = i == level
            chips[i].background = rounded(if (sel) ACCENT else CHIP_OFF, 14)
            chips[i].setTextColor(if (sel) Color.WHITE else Color.parseColor("#5A667A"))
        }
    }

    // ---------------- 游戏逻辑 ----------------
    private fun lv() = levels[level]
    private fun bestKey() = "best_${lv().cols}x${lv().rows}"
    private fun bestOf() = prefs.getLong(bestKey(), 0L)

    private fun selectLevel(i: Int) {
        level = i
        prefs.edit().putInt("level_v2", i).apply()
        startGame()
    }

    private fun refreshBest() {
        val b = bestOf()
        bestTv.text = if (b == 0L) "--" else fmt(b, 2)
    }

    private fun startGame() {
        confetti.stop()
        overlay.visibility = View.GONE
        updateChips()
        board.reset(lv().cols, lv().rows)
        refreshBest()
        handler.removeCallbacks(tick)
        running = false
        paused = false
        wrongCount = 0
        nextTv.text = "1"
        timeTv.text = "0.0"
        bar.progress = 0f
        hintTv.text = "轻点格子开始计时 · 从 1 找起"
    }

    // 第一次点击格子才开始计时
    private fun beginTiming() {
        running = true
        paused = false
        startAt = SystemClock.elapsedRealtime()
        hintTv.text = "0 / ${board.total}"
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    private fun handleCorrect(next: Int) {
        nextTv.text = next.toString()
        hintTv.text = "${next - 1} / ${board.total}"
        bar.progress = (next - 1).toFloat() / board.total
        sfx.note(next - 2)
        haptics.tap()
    }

    private fun handleWrong() {
        wrongCount++
        sfx.wrong()
        haptics.wrong()
    }

    private fun finishGame() {
        val elapsed = SystemClock.elapsedRealtime() - startAt
        running = false
        handler.removeCallbacks(tick)
        timeTv.text = fmt(elapsed, 2)
        nextTv.text = "✓"
        hintTv.text = "${board.total} / ${board.total}"
        bar.progress = 1f

        val old = bestOf()
        val isNew = old == 0L || elapsed < old
        if (isNew) prefs.edit().putLong(bestKey(), elapsed).apply()
        refreshBest()

        // 星级：破纪录 3 颗；接近纪录(120% 以内) 2 颗；其余 1 颗
        val stars = when {
            isNew -> 3
            elapsed <= old * 1.2 -> 2
            else -> 1
        }
        resultStars.text = "★".repeat(stars) + "☆".repeat(3 - stars)
        resultTime.text = fmt(elapsed, 2) + " 秒"
        resultRecord.text = if (isNew) "🏆 新纪录!" else "最佳纪录 ${fmt(old, 2)} 秒"
        resultRecord.setTextColor(if (isNew) Color.parseColor("#F08C00") else SUB)
        resultWrong.text = if (wrongCount == 0) "零失误 👏" else "点错 $wrongCount 次"

        sfx.win(isNew)
        haptics.win()

        card.scaleX = 0.6f; card.scaleY = 0.6f; card.alpha = 0f
        overlay.visibility = View.VISIBLE
        card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(350)
            .setInterpolator(OvershootInterpolator()).start()
        confetti.post { confetti.burst() }
    }

    private fun fmt(ms: Long, digits: Int) =
        String.format(Locale.US, "%." + digits + "f", ms / 1000.0)
}
