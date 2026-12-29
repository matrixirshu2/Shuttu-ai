package com.shuttu.ai.voice

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

object Audio {
    /** Gemini returns WAV; wrap raw 24 kHz mono PCM if it ever doesn't. */
    fun asWav(data: ByteArray): ByteArray {
        if (data.size > 44 && String(data, 0, 4) == "RIFF") return data
        val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()).putInt(36 + data.size).put("WAVEfmt ".toByteArray())
        h.putInt(16).putShort(1).putShort(1).putInt(24000).putInt(48000).putShort(2).putShort(16)
        h.put("data".toByteArray()).putInt(data.size)
        return h.array() + data
    }

    /** Loudness (0..1) for each slice of a 16-bit mono WAV, used to move the mouth. */
    fun levels(wav: ByteArray, sliceMs: Int = 50): FloatArray {
        if (wav.size <= 44) return FloatArray(0)
        val b = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        val rate = b.getInt(24)
        val samples = (wav.size - 44) / 2
        val per = maxOf(1, rate * sliceMs / 1000)
        val out = FloatArray((samples + per - 1) / per)
        for (i in out.indices) {
            var sum = 0.0
            val end = minOf(samples, (i + 1) * per)
            for (n in i * per until end) { val v = b.getShort(44 + n * 2) / 32768.0; sum += v * v }
            out[i] = sqrt(sum / (end - i * per)).toFloat()
        }
        val peak = out.maxOrNull() ?: 0f
        if (peak > 0f) for (i in out.indices) out[i] /= peak
        return out
    }
}
