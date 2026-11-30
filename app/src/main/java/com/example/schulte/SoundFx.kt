package com.example.schulte

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** 程序合成的音效：点对时按五声音阶逐个升高，点错低沉提示，完成时有庆祝旋律 */
class SoundFx(private val ctx: Context) {

    private class Note(val startMs: Int, val freq: Double, val durMs: Int, val vol: Double)

    private val rate = 22050
    private val pool: SoundPool
    private val loaded: MutableSet<Int> = java.util.Collections.synchronizedSet(HashSet<Int>())
    private val noteIds = IntArray(10)
    private var wrongId = 0
    private var winId = 0
    private var recordId = 0
    var enabled = true

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attrs).build()
        pool.setOnLoadCompleteListener { _, id, status -> if (status == 0) loaded.add(id) }
        try {
            // C 大调五声音阶，跨越约一个半八度
            val f = doubleArrayOf(523.25, 587.33, 659.25, 783.99, 880.0,
                1046.5, 1174.66, 1318.5, 1568.0, 1760.0)
            for (i in f.indices) {
                noteIds[i] = load("note$i", render(200, listOf(Note(0, f[i], 190, 0.7))))
            }
            wrongId = load("wrong", render(320, listOf(
                Note(0, 220.0, 130, 0.7), Note(120, 165.0, 190, 0.7))))
            winId = load("win", render(1400, listOf(
                Note(0, 523.25, 300, 0.5), Note(120, 659.25, 300, 0.5),
                Note(240, 783.99, 300, 0.5), Note(360, 1046.5, 350, 0.5),
                Note(520, 1046.5, 850, 0.4), Note(520, 1318.5, 850, 0.4),
                Note(520, 1568.0, 850, 0.4))))
            recordId = load("record", render(1800, listOf(
                Note(0, 523.25, 300, 0.45), Note(100, 659.25, 300, 0.45),
                Note(200, 783.99, 300, 0.45), Note(300, 1046.5, 300, 0.45),
                Note(400, 1318.5, 300, 0.45), Note(500, 1568.0, 300, 0.45),
                Note(650, 1046.5, 1000, 0.35), Note(650, 1318.5, 1000, 0.35),
                Note(650, 1568.0, 1000, 0.35), Note(650, 2093.0, 1000, 0.3))))
        } catch (e: Exception) {
            // 音效失败不影响游戏
        }
    }

    private fun render(totalMs: Int, notes: List<Note>): ShortArray {
        val total = rate * totalMs / 1000
        val buf = DoubleArray(total)
        val atk = rate / 200
        for (n in notes) {
            val s0 = rate * n.startMs / 1000
            val len = rate * n.durMs / 1000
            for (i in 0 until len) {
                val idx = s0 + i
                if (idx >= total) break
                val t = i.toDouble() / rate
                val p = i.toDouble() / len
                val a = if (i < atk) i.toDouble() / atk else 1.0
                val env = a * exp(-4.0 * p) * (1.0 - p)
                val w = sin(2 * PI * n.freq * t) +
                        0.3 * sin(4 * PI * n.freq * t) +
                        0.1 * sin(6 * PI * n.freq * t)
                buf[idx] += w * env * n.vol
            }
        }
        return ShortArray(total) { (buf[it].coerceIn(-1.0, 1.0) * 32767 * 0.8).toInt().toShort() }
    }

    private fun wav(s: ShortArray): ByteArray {
        val dataLen = s.size * 2
        val bb = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray()); bb.putInt(36 + dataLen); bb.put("WAVE".toByteArray())
        bb.put("fmt ".toByteArray()); bb.putInt(16)
        bb.putShort(1); bb.putShort(1); bb.putInt(rate); bb.putInt(rate * 2)
        bb.putShort(2); bb.putShort(16)
        bb.put("data".toByteArray()); bb.putInt(dataLen)
        for (v in s) bb.putShort(v)
        return bb.array()
    }

    private fun load(name: String, samples: ShortArray): Int {
        val f = File(ctx.cacheDir, "$name.wav")
        f.writeBytes(wav(samples))
        return pool.load(f.absolutePath, 1)
    }

    private fun play(id: Int) {
        if (enabled && id != 0 && loaded.contains(id)) pool.play(id, 1f, 1f, 1, 0, 1f)
    }

    fun note(i: Int) = play(noteIds[i % noteIds.size])
    fun wrong() = play(wrongId)
    fun win(newRecord: Boolean) = play(if (newRecord) recordId else winId)
    fun release() = pool.release()
}
