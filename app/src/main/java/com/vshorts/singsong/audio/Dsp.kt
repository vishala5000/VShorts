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

    class Biquad(val b0: Float, val b1: Float, val b2: Float, val a1: Float, val a2: Float) {
        var x1 = 0f; var x2 = 0f; var y1 = 0f; var y2 = 0f
        fun process(x: Float): Float {
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x; y2 = y1; y1 = y
            return y
        }
        companion object {
            fun peaking(sr: Int, freq: Float, q: Float, gainDb: Float): Biquad {
                val a = 10f.pow(gainDb / 40f)
                val w0 = 2f * Math.PI.toFloat() * freq / sr
                val alpha = sin(w0) / (2f * q)
                val b0 = 1f + alpha * a; val b1 = -2f * cos(w0); val b2 = 1f - alpha * a
                val a0 = 1f + alpha / a; val a1 = -2f * cos(w0); val a2 = 1f - alpha / a
                return Biquad(b0/a0, b1/a0, b2/a0, a1/a0, a2/a0)
            }
            fun highPass(sr: Int, freq: Float): Biquad {
                val w0 = 2f * Math.PI.toFloat() * freq / sr
                val alpha = sin(w0) / (2f * 0.707f)
                val b0 = (1 + cos(w0)) / 2; val b1 = -(1 + cos(w0)); val b2 = (1 + cos(w0)) / 2
                val a0 = 1 + alpha; val a1 = -2 * cos(w0); val a2 = 1 - alpha
                return Biquad(b0/a0, b1/a0, b2/a0, a1/a0, a2/a0)
            }
        }
    }

    fun normalize(samples: FloatArray, target: Float): FloatArray {
        var peak = 0f
        for (s in samples) peak = max(peak, abs(s))
        if (peak < 1e-6f) return samples
        val gain = target.coerceIn(0.05f, 1f) / peak
        return FloatArray(samples.size) { samples[it] * gain }
    }

    // Overlap-Add Granular Pitch Shifter (Formant Preserving)
    fun granularPitchShift(input: FloatArray, ratio: Float, sr: Int): FloatArray {
        if (abs(ratio - 1f) < 0.01f) return input
        val grainSize = 2048
        val hopOut = grainSize / 2
        val hopIn = (hopOut / ratio).toInt().coerceAtLeast(1)
        
        val out = FloatArray(input.size)
        val window = FloatArray(grainSize) { 0.5f - 0.5f * cos(2f * Math.PI.toFloat() * it / (grainSize - 1)) }
        
        var readPos = 0
        var writePos = 0
        
        while (writePos + grainSize < out.size && readPos + grainSize < input.size) {
            for (i in 0 until grainSize) {
                out[writePos + i] += input[readPos + i] * window[i]
            }
            writePos += hopOut
            readPos += hopIn
        }
        return out
    }

    // Stereo Schroeder Reverb
    fun stereoReverb(input: FloatArray, sr: Int, wet: Float): FloatArray {
        val out = FloatArray(input.size)
        val combTuning = floatArrayOf(1116f, 1188f, 1277f, 1356f, 1422f, 1491f, 1557f, 1617f)
        val stereoSpread = 23f
        
        val combsL = Array(combTuning.size) { FloatArray((combTuning[it] * sr / 44100f).toInt().coerceAtLeast(10)) }
        val combsR = Array(combTuning.size) { FloatArray(((combTuning[it] + stereoSpread) * sr / 44100f).toInt().coerceAtLeast(10)) }
        val combIdxL = IntArray(combTuning.size)
        val combIdxR = IntArray(combTuning.size)
        val feedback = 0.85f
        
        val apTuning = floatArrayOf(556f, 441f, 341f)
        val apsL = Array(apTuning.size) { FloatArray((apTuning[it] * sr / 44100f).toInt().coerceAtLeast(10)) }
        val apsR = Array(apTuning.size) { FloatArray(((apTuning[it] + 11) * sr / 44100f).toInt().coerceAtLeast(10)) }
        val apIdxL = IntArray(apTuning.size)
        val apIdxR = IntArray(apTuning.size)
        val apGain = 0.5f
        
        for (i in 0 until input.size / 2) {
            val inL = input[i * 2]; val inR = input[i * 2 + 1]
            var sumL = 0f; var sumR = 0f
            
            for (c in combTuning.indices) {
                val bufL = combsL[c]; val idxL = combIdxL[c]; val dL = bufL[idxL]
                sumL += dL; bufL[idxL] = inL + dL * feedback; combIdxL[c] = (idxL + 1) % bufL.size
                
                val bufR = combsR[c]; val idxR = combIdxR[c]; val dR = bufR[idxR]
                sumR += dR; bufR[idxR] = inR + dR * feedback; combIdxR[c] = (idxR + 1) % bufR.size
            }
            sumL /= combTuning.size; sumR /= combTuning.size
            
            var apOutL = sumL; var apOutR = sumR
            for (a in apTuning.indices) {
                val bufL = apsL[a]; val idxL = apIdxL[a]; val dL = bufL[idxL]
                val vL = apOutL + dL * apGain; bufL[idxL] = vL; apOutL = dL - vL * apGain; apIdxL[a] = (idxL + 1) % bufL.size
                
                val bufR = apsR[a]; val idxR = apIdxR[a]; val dR = bufR[idxR]
                val vR = apOutR + dR * apGain; bufR[idxR] = vR; apOutR = dR - vR * apGain; apIdxR[a] = (idxR + 1) % bufR.size
            }
            
            out[i * 2] = inL * (1f - wet) + apOutL * wet
            out[i * 2 + 1] = inR * (1f - wet) + apOutR * wet
        }
        return out
    }

    fun truePeakLimiter(samples: FloatArray, ceiling: Float = 0.95f): FloatArray {
        var maxPeak = 0f
        for (s in samples) maxPeak = max(maxPeak, abs(s))
        if (maxPeak > ceiling) {
            val limitGain = ceiling / maxPeak
            return FloatArray(samples.size) { samples[it] * limitGain }
        }
        return samples
    }
}
