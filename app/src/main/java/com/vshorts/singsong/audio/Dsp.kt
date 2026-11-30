package com.vshorts.singsong.audio

import com.vshorts.singsong.AudioData
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.pow

fun AudioData.toBytes(): ByteArray {
    val buffer = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
    buffer.asShortBuffer().put(samples)
    return buffer.array()
}

fun bytesToShortsLE(bytes: ByteArray): ShortArray {
    val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    val shorts = ShortArray(bytes.size / 2)
    buffer.asShortBuffer().get(shorts)
    return shorts
}

object Dsp {

    fun toFloat(samples: ShortArray): FloatArray {
        return FloatArray(samples.size) { samples[it] / 32768f }
    }

    fun toShort(samples: FloatArray): ShortArray {
        return ShortArray(samples.size) {
            val v = samples[it].coerceIn(-1f, 1f)
            (v * 32767f).toInt().toShort()
        }
    }

    fun normalize(samples: FloatArray, target: Float): FloatArray {
        var peak = 0f
        for (s in samples) peak = max(peak, abs(s))
        if (peak < 1e-6f) return samples
        val gain = target.coerceIn(0.05f, 1f) / peak
        return FloatArray(samples.size) { samples[it] * gain }
    }

    fun highPass(samples: FloatArray, sampleRate: Int, cutoff: Float): FloatArray {
        if (samples.isEmpty()) return samples
        val alpha = exp(-2f * Math.PI.toFloat() * cutoff / sampleRate)
        val out = FloatArray(samples.size)
        var prevIn = samples[0]
        var prevOut = samples[0]
        for (i in samples.indices) {
            val x = samples[i]
            val y = alpha * (prevOut + x - prevIn)
            out[i] = y
            prevIn = x
            prevOut = y
        }
        return out
    }

    fun lowPass(samples: FloatArray, sampleRate: Int, cutoff: Float): FloatArray {
        if (samples.isEmpty()) return samples
        val rc = 1f / (2f * Math.PI.toFloat() * cutoff)
        val dt = 1f / sampleRate
        val alpha = dt / (rc + dt)
        val out = FloatArray(samples.size)
        var y = samples[0]
        for (i in samples.indices) {
            y += alpha * (samples[i] - y)
            out[i] = y
        }
        return out
    }

    fun applyEq(samples: FloatArray, sampleRate: Int, lowGain: Float, midGain: Float, highGain: Float): FloatArray {
        if (samples.isEmpty()) return samples
        val low = lowPass(samples, sampleRate, 200f)
        val high = highPass(samples, sampleRate, 3500f)
        val out = FloatArray(samples.size)
        for (i in samples.indices) {
            val mid = samples[i] - low[i] - high[i]
            out[i] = low[i] * (1f + lowGain) + mid * (1f + midGain) + high[i] * (1f + highGain)
        }
        return out
    }

    fun compress(samples: FloatArray, sampleRate: Int, strength: Float): FloatArray {
        if (samples.isEmpty() || strength <= 0f) return samples
        val attack = 0.003f
        val release = 0.120f
        var env = 0f
        var gain = 1f
        val out = FloatArray(samples.size)
        val threshold = 0.35f - strength * 0.15f

        for (i in samples.indices) {
            val absIn = abs(samples[i])
            val coef = if (absIn > env) attack else release
            env = env + coef * (absIn - env)

            val targetGain = if (env > threshold) {
                val reduction = (env - threshold) * (2f + strength * 8f)
                1f / (1f + reduction)
            } else {
                1f
            }
            gain = gain + 0.02f * (targetGain - gain)
            out[i] = samples[i] * gain
        }
        return out
    }

    fun noiseReduction(samples: FloatArray, strength: Float): FloatArray {
        if (samples.isEmpty() || strength <= 0f) return samples
        val threshold = 0.010f + strength * 0.035f
        var env = 0f
        val out = FloatArray(samples.size)
        for (i in samples.indices) {
            env = env * 0.995f + abs(samples[i]) * 0.005f
            val gate = if (env < threshold) (env / threshold).coerceIn(0f, 1f) else 1f
            out[i] = samples[i] * gate
        }
        return out
    }

    fun deEss(samples: FloatArray, sampleRate: Int, strength: Float): FloatArray {
        if (samples.isEmpty() || strength <= 0f) return samples
        val sibilance = highPass(samples, sampleRate, 5000f)
        var env = 0f
        val out = FloatArray(samples.size)
        for (i in samples.indices) {
            env = env * 0.99f + abs(sibilance[i]) * 0.01f
            val gain = 1f - min(1f, env * 12f) * strength
            out[i] = samples[i] * gain
        }
        return out
    }

    fun reverb(samples: FloatArray, sampleRate: Int, mix: Float): FloatArray {
        if (samples.isEmpty() || mix <= 0f) return samples.copyOf()
        val delays = intArrayOf(
            (0.029f * sampleRate).toInt().coerceAtLeast(64),
            (0.041f * sampleRate).toInt().coerceAtLeast(64),
            (0.053f * sampleRate).toInt().coerceAtLeast(64)
        )
        val buffers = Array(delays.size) { FloatArray(delays[it]) }
        val indexes = IntArray(delays.size)
        val out = FloatArray(samples.size)

        for (i in samples.indices) {
            var wet = 0f
            for (d in delays.indices) {
                val buffer = buffers[d]
                val idx = indexes[d]
                val delayed = buffer[idx]
                wet += delayed
                buffer[idx] = samples[i] + delayed * 0.45f
                indexes[d] = (idx + 1) % buffer.size
            }
            out[i] = samples[i] * (1f - mix * 0.45f) + wet * mix * 0.22f
        }
        return out
    }

    fun delay(samples: FloatArray, sampleRate: Int, mix: Float): FloatArray {
        if (samples.isEmpty() || mix <= 0f) return samples.copyOf()
        val delaySamples = (0.250f * sampleRate).toInt().coerceAtLeast(1)
        val buffer = FloatArray(delaySamples)
        var idx = 0
        val out = FloatArray(samples.size)
        for (i in samples.indices) {
            val delayed = buffer[idx]
            buffer[idx] = samples[i] + delayed * 0.35f
            idx = (idx + 1) % buffer.size
            out[i] = samples[i] * (1f - mix * 0.4f) + delayed * mix * 0.6f
        }
        return out
    }

    fun limiter(samples: FloatArray, threshold: Float): FloatArray {
        val out = FloatArray(samples.size)
        for (i in samples.indices) {
            val x = samples[i]
            val ax = abs(x)
            out[i] = if (ax > threshold) {
                val sign = if (x >= 0f) 1f else -1f
                sign * (threshold + (1f - exp(-(ax - threshold))) * (1f - threshold))
            } else {
                x
            }
        }
        return out
    }

    fun pitchShiftChunk(input: FloatArray, ratio: Float): FloatArray {
        if (abs(ratio - 1f) < 0.001f || input.isEmpty()) return input.copyOf()
        val n = 4096
        val delay = FloatArray(n)
        var write = 0
        var read = 0f
        val grain = 512f
        val out = FloatArray(input.size)

        for (i in input.indices) {
            delay[write] = input[i]
            write = (write + 1) % n

            read += ratio
            while (read >= n) read -= n
            while (read < 0) read += n

            val pos1 = read.toInt() % n
            val pos2 = (pos1 + 256) % n
            val phase = read.rem(grain) / grain
            val w = if (phase < 0.5f) phase * 2f else 2f - phase * 2f
            out[i] = delay[pos1] * (1f - w) + delay[pos2] * w
        }
        return out
    }

    fun pitchCorrect(
        samples: FloatArray,
        sampleRate: Int,
        key: Int,
        scale: IntArray,
        strength: Float
    ): FloatArray {
        if (samples.size < 2048 || strength <= 0.01f) return samples
        val frame = 2048
        val hop = 1024
        val window = FloatArray(frame) {
            val x = it / (frame - 1f)
            (sin(Math.PI.toFloat() * x)).toFloat()
        }
        val out = FloatArray(samples.size)
        val norm = FloatArray(samples.size)

        var start = 0
        while (start + frame <= samples.size) {
            val chunk = FloatArray(frame) { samples[start + it] }
            val freq = Pitch.detect(chunk, sampleRate)
            var processed = chunk

            if (freq > 60f && freq < 1200f) {
                val midi = Pitch.midiFromFreq(freq)
                val target = Pitch.nearestScaleMidi(midi, key, scale)
                val ratio = 2f.pow((target - midi) * strength / 12f)
                if (ratio > 0.85f && ratio < 1.18f) {
                    processed = pitchShiftChunk(chunk, ratio)
                }
            }

            for (i in 0 until frame) {
                val w = window[i]
                out[start + i] += processed[i] * w
                norm[start + i] += w
            }
            start += hop
        }

        for (i in samples.indices) {
            if (norm[i] > 0.001f) {
                out[i] = out[i] / norm[i]
            } else {
                out[i] = samples[i]
            }
        }
        return out
    }

    fun toMono(samples: ShortArray, channels: Int): ShortArray {
        if (channels <= 1 || samples.size < channels) return samples
        val frames = samples.size / channels
        val out = ShortArray(frames)
        for (i in 0 until frames) {
            var sum = 0
            for (c in 0 until channels) sum += samples[i * channels + c]
            out[i] = (sum / channels).toShort()
        }
        return out
    }
}
