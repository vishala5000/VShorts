package com.vshorts.singsong.audio

import com.vshorts.singsong.AudioData
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.cos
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

class Biquad {
    var b0 = 0f; var b1 = 0f; var b2 = 0f
    var a1 = 0f; var a2 = 0f
    var x1 = 0f; var x2 = 0f; var y1 = 0f; var y2 = 0f

    fun process(x: Float): Float {
        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2 = x1; x1 = x
        y2 = y1; y1 = y
        return y
    }

    companion object {
        fun peakingEq(sr: Int, freq: Float, q: Float, gainDb: Float): Biquad {
            val a = Math.pow(10.0, gainDb / 40.0).toFloat()
            val w0 = 2f * Math.PI.toFloat() * freq / sr
            val alpha = sin(w0) / (2f * q)
            val b0 = 1f + alpha * a
            val b1 = -2f * cos(w0)
            val b2 = 1f - alpha * a
            val a0 = 1f + alpha / a
            val a1 = -2f * cos(w0)
            val a2 = 1f - alpha / a
            val f = Biquad()
            f.b0 = b0/a0; f.b1 = b1/a0; f.b2 = b2/a0
            f.a1 = a1/a0; f.a2 = a2/a0
            return f
        }
        fun highShelf(sr: Int, freq: Float, q: Float, gainDb: Float): Biquad {
            val a = Math.pow(10.0, gainDb / 40.0).toFloat()
            val w0 = 2f * Math.PI.toFloat() * freq / sr
            val alpha = sin(w0) / (2f * q)
            val b0 = a * ((a + 1) + (a - 1) * cos(w0) + 2 * sqrt(a) * alpha)
            val b1 = -2 * a * ((a - 1) + (a + 1) * cos(w0))
            val b2 = a * ((a + 1) + (a - 1) * cos(w0) - 2 * sqrt(a) * alpha)
            val a0 = (a + 1) - (a - 1) * cos(w0) + 2 * sqrt(a) * alpha
            val a1 = 2 * ((a - 1) - (a + 1) * cos(w0))
            val a2 = (a + 1) - (a - 1) * cos(w0) - 2 * sqrt(a) * alpha
            val f = Biquad()
            f.b0 = b0/a0; f.b1 = b1/a0; f.b2 = b2/a0
            f.a1 = a1/a0; f.a2 = a2/a0
            return f
        }
        fun highPass(sr: Int, freq: Float, q: Float = 0.707f): Biquad {
            val w0 = 2f * Math.PI.toFloat() * freq / sr
            val alpha = sin(w0) / (2f * q)
            val b0 = (1 + cos(w0)) / 2
            val b1 = -(1 + cos(w0))
            val b2 = (1 + cos(w0)) / 2
            val a0 = 1 + alpha
            val a1 = -2 * cos(w0)
            val a2 = 1 - alpha
            val f = Biquad()
            f.b0 = b0/a0; f.b1 = b1/a0; f.b2 = b2/a0
            f.a1 = a1/a0; f.a2 = a2/a0
            return f
        }
    }
}

object Dsp {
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

    fun toFloat(samples: ShortArray): FloatArray = FloatArray(samples.size) { samples[it] / 32768f }
    fun toShort(samples: FloatArray): ShortArray = ShortArray(samples.size) { (samples[it].coerceIn(-1f, 1f) * 32767f).toInt().toShort() }
    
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
        var prevIn = samples[0]; var prevOut = samples[0]
        for (i in samples.indices) {
            val x = samples[i]
            val y = alpha * (prevOut + x - prevIn)
            out[i] = y; prevIn = x; prevOut = y
        }
        return out
    }

    fun compress(samples: FloatArray, sampleRate: Int, strength: Float): FloatArray {
        if (samples.isEmpty() || strength <= 0f) return samples
        val attack = 0.003f; val release = 0.120f
        var env = 0f; var gain = 1f
        val out = FloatArray(samples.size)
        val threshold = 0.35f - strength * 0.15f
        for (i in samples.indices) {
            val absIn = abs(samples[i])
            val coef = if (absIn > env) attack else release
            env = env + coef * (absIn - env)
            val targetGain = if (env > threshold) 1f / (1f + (env - threshold) * (2f + strength * 8f)) else 1f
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

    fun transparentPitchCorrect(samples: FloatArray, sampleRate: Int, key: Int, scale: IntArray): FloatArray {
        if (samples.size < 2048) return samples
        val frame = 2048; val hop = 1024
        val window = FloatArray(frame) { (sin(Math.PI.toFloat() * it / (frame - 1f))).toFloat() }
        val out = FloatArray(samples.size); val norm = FloatArray(samples.size)
        var start = 0
        while (start + frame <= samples.size) {
            val chunk = FloatArray(frame) { samples[start + it] }
            val freq = Pitch.detect(chunk, sampleRate)
            var processed = chunk
            if (freq > 60f && freq < 1200f) {
                val midi = Pitch.midiFromFreq(freq)
                val target = Pitch.nearestScaleMidi(midi, key, scale)
                val diff = target - midi
                if (kotlin.math.abs(diff) > 0.30f) {
                    val ratio = 2f.pow(diff * 0.85f / 12f)
                    if (ratio > 0.85f && ratio < 1.18f) processed = pitchShiftChunk(chunk, ratio)
                }
            }
            for (i in 0 until frame) {
                val w = window[i]
                out[start + i] += processed[i] * w
                norm[start + i] += w
            }
            start += hop
        }
        for (i in samples.indices) out[i] = if (norm[i] > 0.001f) out[i] / norm[i] else samples[i]
        return out
    }

    fun pitchShiftChunk(input: FloatArray, ratio: Float): FloatArray {
        if (kotlin.math.abs(ratio - 1f) < 0.001f || input.isEmpty()) return input.copyOf()
        val n = 4096; val delay = FloatArray(n); var write = 0; var read = 0f
        val grain = 512f; val out = FloatArray(input.size)
        for (i in input.indices) {
            delay[write] = input[i]; write = (write + 1) % n
            read += ratio; while (read >= n) read -= n; while (read < 0) read += n
            val pos1 = read.toInt() % n; val pos2 = (pos1 + 256) % n
            val phase = read.rem(grain) / grain
            val w = if (phase < 0.5f) phase * 2f else 2f - phase * 2f
            out[i] = delay[pos1] * (1f - w) + delay[pos2] * w
        }
        return out
    }

    fun vocalDoubler(stereoSamples: FloatArray, sr: Int, width: Float): FloatArray {
        val out = FloatArray(stereoSamples.size)
        val delaySamples = (12f / 1000f * sr).toInt().coerceAtLeast(1)
        val bufL = FloatArray(delaySamples); val bufR = FloatArray(delaySamples)
        var idxL = 0; var idxR = 0; var lfoPhase = 0f; val lfoInc = 0.5f / sr
        for (i in 0 until stereoSamples.size / 2) {
            val lIn = stereoSamples[i * 2]; val rIn = stereoSamples[i * 2 + 1]
            lfoPhase += lfoInc; if (lfoPhase > 1f) lfoPhase -= 1f
            val lfo = sin(lfoPhase * 2 * Math.PI.toFloat())
            val modL = (idxL - delaySamples + lfo * 10 + delaySamples) % delaySamples
            val modR = (idxR - delaySamples - lfo * 10 + delaySamples) % delaySamples
            val dL = bufL[modL.toInt().coerceIn(0, delaySamples-1)]
            val dR = bufR[modR.toInt().coerceIn(0, delaySamples-1)]
            bufL[idxL] = lIn; bufR[idxR] = rIn
            val center = (lIn + rIn) * 0.5f
            out[i * 2] = center + dL * width
            out[i * 2 + 1] = center + dR * width
            idxL = (idxL + 1) % delaySamples; idxR = (idxR + 1) % delaySamples
        }
        return out
    }

    fun pingPongDelay(samples: FloatArray, sr: Int, bpm: Int, mix: Float): FloatArray {
        if (bpm <= 0) return samples.copyOf()
        val delaySamples = (60f / bpm * sr).toInt().coerceAtLeast(1)
        val leftBuf = FloatArray(delaySamples); val rightBuf = FloatArray(delaySamples)
        var lIdx = 0; var rIdx = 0; val out = FloatArray(samples.size)
        for (i in 0 until samples.size / 2) {
            val inL = samples[i * 2]; val inR = samples[i * 2 + 1]
            val dL = leftBuf[lIdx]; val dR = rightBuf[rIdx]
            leftBuf[lIdx] = inL + dR * 0.45f; rightBuf[rIdx] = inR + dL * 0.45f
            lIdx = (lIdx + 1) % delaySamples; rIdx = (rIdx + 1) % delaySamples
            out[i * 2] = inL + dL * mix; out[i * 2 + 1] = inR + dR * mix
        }
        return out
    }

    fun lushReverb(samples: FloatArray, sr: Int, mix: Float, preDelayMs: Int): FloatArray {
        val preDelaySamples = (preDelayMs / 1000f * sr).toInt().coerceAtLeast(0)
        val preDelayBuffer = FloatArray(preDelaySamples.coerceAtLeast(1)); var pdIdx = 0
        val combLengths = intArrayOf((0.0297f * sr).toInt(), (0.0371f * sr).toInt(), (0.0411f * sr).toInt(), (0.0437f * sr).toInt())
        val combs = Array(4) { FloatArray(combLengths[it]) }; val combIdx = IntArray(4)
        val combGains = floatArrayOf(0.74f, 0.76f, 0.78f, 0.80f)
        val apLengths = intArrayOf((0.005f * sr).toInt(), (0.0017f * sr).toInt())
        val aps = Array(2) { FloatArray(apLengths[it]) }; val apIdx = IntArray(2); val apGain = 0.7f
        val out = FloatArray(samples.size)
        for (i in samples.indices) {
            val input = if (preDelaySamples > 0) {
                val old = preDelayBuffer[pdIdx]; preDelayBuffer[pdIdx] = samples[i]; pdIdx = (pdIdx + 1) % preDelayBuffer.size; old
            } else samples[i]
            var combSum = 0f
            for (c in 0 until 4) {
                val delayed = combs[c][combIdx[c]]; combSum += delayed
                combs[c][combIdx[c]] = input + delayed * combGains[c]; combIdx[c] = (combIdx[c] + 1) % combs[c].size
            }
            combSum /= 4f; var apOut = combSum
            for (a in 0 until 2) {
                val delayed = aps[a][apIdx[a]]; val v = apOut + delayed * apGain
                aps[a][apIdx[a]] = v; apOut = delayed - v * apGain; apIdx[a] = (apIdx[a] + 1) % aps[a].size
            }
            out[i] = samples[i] * (1f - mix) + apOut * mix * 1.5f
        }
        return out
    }

    fun truePeakLimiter(samples: FloatArray, ceiling: Float = 0.95f): FloatArray {
        val out = FloatArray(samples.size); var gain = 1f
        for (i in samples.indices) {
            val peak = abs(samples[i])
            val targetGain = if (peak > ceiling) ceiling / peak else 1f
            gain = if (targetGain < gain) targetGain else gain * 0.999f + 0.001f * 1f
            out[i] = samples[i] * gain
        }
        return out
    }
}
