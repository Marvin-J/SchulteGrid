package com.example.schulte

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator

class Haptics(ctx: Context) {

    @Suppress("DEPRECATION")
    private val vib: Vibrator? = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    var enabled = true

    @Suppress("DEPRECATION")
    private fun once(ms: Long) {
        val v = vib ?: return
        if (!enabled || !v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                v.vibrate(ms)
            }
        } catch (e: Exception) { }
    }

    @Suppress("DEPRECATION")
    private fun pattern(p: LongArray) {
        val v = vib ?: return
        if (!enabled || !v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                v.vibrate(VibrationEffect.createWaveform(p, -1))
            } else {
                v.vibrate(p, -1)
            }
        } catch (e: Exception) { }
    }

    fun tap() = once(20)
    fun wrong() = pattern(longArrayOf(0, 50, 60, 50))
    fun win() = pattern(longArrayOf(0, 80, 70, 80, 70, 80, 70, 300))
}
