package com.vshorts.singsong.audio

import com.vshorts.singsong.AnalysisResult
import com.vshorts.singsong.AudioData
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sqrt
import kotlin.math.pow

object Pitch {

    private val keyNames = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    fun detect(samples: FloatArray, sampleRate: Int): Float {
        if (samples.size < 512) return 0f

        var rms = 0f
        for (s in samples) rms += s * s
        rms = sqrt(rms / samples.size)
        if (rms < 0.015f) return 0f

        val minLag = max(32, sampleRate / 1000)
        val maxLag = min(samples.size - 2, sampleRate / 60)
        if (maxLag <= minLag) return 0f

        var bestLag = -1
        var best = 0f

        var lag = minLag
        while (lag <= maxLag) {
            var corr = 0f
            var norm1 = 0f
            var norm2 = 0f
            var i = 0
            while (i + lag < samples.size) {
                val a = samples[i]
                val b = samples[i + lag]
                corr += a * b
                norm1 += a * a
                norm2 += b * b
                i += 2
            }
            if (norm1 > 0f && norm2 > 0f) {
                val c = corr / sqrt(norm1 * norm2)
                if (c > best) {
                    best = c
                    bestLag = lag
                }
            }
            lag += 2
        }

        if (best < 0.25f || bestLag <= 0) return 0f
        return sampleRate.toFloat() / bestLag.toFloat()
    }

    fun midiFromFreq(freq: Float): Float {
        if (freq <= 0f) return 0f
        return 69f + 12f * (ln(freq / 440f) / ln(2f))
    }

    fun freqFromMidi(midi: Float): Float {
        return 440f * 2f.pow((midi - 69f) / 12f)
    }

    fun nearestScaleMidi(midi: Float, key: Int, scale: IntArray): Float {
        val base = round(midi / 12f) * 12f
        var best = midi
        var bestDist = Float.MAX_VALUE

        for (octave in -2..2) {
            val root = base + octave * 12f + key
            for (interval in scale) {
                val candidate = root + interval
                val dist = kotlin.math.abs(candidate - midi)
                if (dist < bestDist) {
                    bestDist = dist
                    best = candidate
                }
            }
        }
        return best
    }

    fun analyze(audio: AudioData): AnalysisResult {
        val frameSize = 2048
        val hop = 1024
        val pitchClasses = DoubleArray(12)
        var voicedFrames = 0
        var freqSum = 0f
        var energySum = 0f
        var frameCount = 0
        var peaks = 0
        var prevEnergy = 0f

        var start = 0
        while (start + frameSize <= audio.samples.size) {
            val frame = FloatArray(frameSize) { audio.samples[start + it] / 32768f }
            var rms = 0f
            for (v in frame) rms += v * v
            rms = sqrt(rms / frameSize)

            energySum += rms
            frameCount++

            if (rms > 0.02f) {
                val freq = detect(frame, audio.sampleRate)
                if (freq > 60f && freq < 1200f) {
                    val midi = midiFromFreq(freq)
                    val midiInt = round(midi.toDouble()).toInt()
                    val pc = ((midiInt % 12) + 12) % 12
                    pitchClasses[pc] += rms.toDouble()
                    freqSum += freq
                    voicedFrames++
                }
            }

            if (rms > prevEnergy * 1.5f && rms > 0.04f) peaks++
            prevEnergy = rms
            start += hop
        }

        val majorProfile = doubleArrayOf(6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88)
        val minorProfile = doubleArrayOf(6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17)

        var bestKey = 0
        var bestScore = -Double.MAX_VALUE
        var isMinor = false

        for (k in 0..11) {
            var majorScore = 0.0
            var minorScore = 0.0
            for (i in 0..11) {
                majorScore += pitchClasses[(k + i) % 12] * majorProfile[i]
                minorScore += pitchClasses[(k + i) % 12] * minorProfile[i]
            }
            if (majorScore > bestScore) {
                bestScore = majorScore
                bestKey = k
                isMinor = false
            }
            if (minorScore > bestScore) {
                bestScore = minorScore
                bestKey = k
                isMinor = true
            }
        }

        val durationSec = audio.durationMs / 1000f
        var bpm = if (durationSec > 1f) ((peaks.toFloat() / durationSec) * 60f).toInt() else 90
        bpm = bpm.coerceIn(60, 180)

        val avgEnergy = if (frameCount > 0) energySum / frameCount else 0f
        val avgPitch = if (voicedFrames > 0) freqSum / voicedFrames else 0f
        val mood = if (avgEnergy > 0.08f && !isMinor) "Uplifting" else if (isMinor) "Emotional" else "Calm"

        return AnalysisResult(
            keyIndex = bestKey,
            scaleMinor = isMinor,
            keyName = keyNames[bestKey] + if (isMinor) " minor" else " major",
            bpm = bpm,
            avgPitchHz = avgPitch,
            energy = avgEnergy,
            mood = mood,
            durationMs = audio.durationMs
        )
    }
}
