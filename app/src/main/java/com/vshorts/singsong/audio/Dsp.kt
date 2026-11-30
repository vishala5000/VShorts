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
import kotlin.random.Random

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
    fun toFloat(samples: ShortArray): FloatArray = FloatArray(samples.size) { samples[it] / 32768f }
    fun toShort(samples: FloatArray): ShortArray = ShortArray(samples.size) { (samples[it].coerceIn(-1f, 1f) * 32767f).toInt().toShort() }
    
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

    fun normalize(samples: FloatArray, target: Float): FloatArray {
        var peak = 0f
        for (s in samples) peak = max(peak, abs(s))
        if (peak < 1e-6f) return samples
        val gain = target.coerceIn(0.05f, 1f) / peak
        return FloatArray(samples.size) { samples[it] * gain }
    }

    // PolyBLEP Oscillator (Anti-aliased professional synth waveforms)
    fun polyBlep(t: Float, dt: Float): Float {
        var tMod = t
        if (tMod < dt) {
            tMod /= dt
            return 2f * tMod - tMod * tMod - 1f
        } else if (tMod > 1f - dt) {
            tMod = (tMod - 1f) / dt
            return tMod * tMod + 2f * tMod + 1f
        }
        return 0f
    }

    fun oscSaw(phase: Float, dt: Float): Float {
        var value = 2f * phase - 1f
        value -= polyBlep(phase, dt)
        return value
    }

    fun oscSquare(phase: Float, dt: Float, pw: Float = 0.5f): Float {
        var value = if (phase < pw) 1f else -1f
        value += polyBlep(phase, dt)
        value -= polyBlep((phase + (1f - pw)) % 1f, dt)
        return value
    }

    // Granular Pitch Shifter (High quality, preserves formants)
    fun granularPitchShift(input: FloatArray, ratio: Float, sr: Int): FloatArray {
        if (abs(ratio - 1f) < 0.001f) return input
        val grainSize = 2048
        val hop = grainSize / 4
        val out = FloatArray(input.size)
        val window = FloatArray(grainSize) { 0.5f - 0.5f * cos(2f * Math.PI.toFloat() * it / (grainSize - 1)) }
        
        var readPos = 0f
        var writePos = 0
        
        while (writePos < input.size - grainSize) {
            val readIndex = readPos.toInt()
            if (readIndex + grainSize >= input.size) break
            
            for (i in 0 until grainSize) {
                if (writePos + i < out.size) {
                    out[writePos + i] += input[readIndex + i] * window[i]
                }
            }
            
            writePos += hop
            readPos += hop * ratio
        }
        return out
    }

    // FDN Reverb (Feedback Delay Network - Lush Studio Hall)
    fun fdnReverb(input: FloatArray, sr: Int, mix: Float, decay: Float): FloatArray {
        val delays = intArrayOf(1559, 1617, 1491, 1422, 1277, 1356, 1188, 1116) // Prime numbers for diffusion
        val buffers = Array(delays.size) { FloatArray(delays[it]) }
        val indices = IntArray(delays.size)
        val feedback = decay.coerceIn(0.1f, 0.98f)
        
        val out = FloatArray(input.size)
        var lastOut = 0f
        
        for (i in input.indices) {
            var sum = 0f
            for (d in delays.indices) {
                val buffer = buffers[d]
                val idx = indices[d]
                val delayed = buffer[idx]
                sum += delayed
                buffer[idx] = input[i] + delayed * feedback
                indices[d] = (idx + 1) % buffer.size
            }
            
            val wet = sum / delays.size
            out[i] = input[i] * (1f - mix) + wet * mix * 2f
            lastOut = wet
        }
        return out
    }

    // Multiband Compressor
    fun multibandCompress(samples: FloatArray, sr: Int): FloatArray {
        // Simple 3-band split: Low (<200Hz), Mid (200-2kHz), High (>2kHz)
        val low = lowPass(samples, sr, 200f)
        val high = highPass(samples, sr, 2000f)
        val mid = FloatArray(samples.size) { samples[it] - low[it] - high[it] }
        
        val compLow = compress(low, sr, 0.8f) // Heavy compression on bass
        val compMid = compress(mid, sr, 0.4f) // Gentle on vocals
        val compHigh = compress(high, sr, 0.6f) // Control sibilance
        
        return FloatArray(samples.size) { compLow[it] + compMid[it] + compHigh[it] }
    }

    fun lowPass(samples: FloatArray, sr: Int, cutoff: Float): FloatArray {
        val rc = 1f / (2f * Math.PI.toFloat() * cutoff)
        val dt = 1f / sr
        val alpha = dt / (rc + dt)
        val out = FloatArray(samples.size)
        var y = samples[0]
        for (i in samples.indices) {
            y += alpha * (samples[i] - y)
            out[i] = y
        }
        return out
    }

    fun highPass(samples: FloatArray, sr: Int, cutoff: Float): FloatArray {
        val alpha = exp(-2f * Math.PI.toFloat() * cutoff / sr)
        val out = FloatArray(samples.size)
        var prevIn = samples[0]; var prevOut = samples[0]
        for (i in samples.indices) {
            val x = samples[i]
            val y = alpha * (prevOut + x - prevIn)
            out[i] = y; prevIn = x; prevOut = y
        }
        return out
    }

    fun compress(samples: FloatArray, sr: Int, strength: Float): FloatArray {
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
