package com.vshorts.singsong.audio

import com.vshorts.singsong.AudioData
import com.vshorts.singsong.AnalysisResult
import kotlin.math.pow
import kotlin.math.abs
import kotlin.math.max

object VocalProcessor {
    fun processFilmVocal(audio: AudioData, analysis: AnalysisResult, onProgress: (Float, String) -> Unit): AudioData {
        onProgress(0.1f, "Cleaning & Transparent Tuning")
        var mono = Dsp.toFloat(audio.samples)
        
        // High Pass Filter
        val hpf = Dsp.Biquad.highPass(audio.sampleRate, 80f)
        for (i in mono.indices) mono[i] = hpf.process(mono[i])
        
        // Transparent Pitch Correction (Overlap-Add)
        val scale = if (analysis.scaleMinor) intArrayOf(0, 2, 3, 5, 7, 8, 10) else intArrayOf(0, 2, 4, 5, 7, 9, 11)
        val frame = 2048; val hop = 1024
        val out = FloatArray(mono.size)
        val window = FloatArray(frame) { (0.5 - 0.5 * Math.cos(2.0 * Math.PI * it / (frame - 1))).toFloat() }
        var start = 0
        while (start + frame <= mono.size) {
            val chunk = mono.copyOfRange(start, start + frame)
            val freq = Pitch.detect(chunk, audio.sampleRate)
            var processed = chunk
            if (freq > 60f && freq < 1200f) {
                val midi = Pitch.midiFromFreq(freq)
                val target = Pitch.nearestScaleMidi(midi, analysis.keyIndex, scale)
                val diff = target - midi
                if (abs(diff) > 0.25f) {
                    val ratio = 2f.pow(diff * 0.85f / 12f)
                    processed = Dsp.granularPitchShift(chunk, ratio, audio.sampleRate)
                }
            }
            for (i in 0 until frame) {
                if (start + i < out.size) out[start + i] += processed[i] * window[i]
            }
            start += hop
        }
        mono = out
        
        onProgress(0.4f, "Studio EQ (Presence & Air)")
        val presence = Dsp.Biquad.peaking(audio.sampleRate, 3000f, 1.0f, 4f)
        val air = Dsp.Biquad.peaking(audio.sampleRate, 10000f, 0.7f, 3f)
        for (i in mono.indices) {
            mono[i] = presence.process(mono[i])
            mono[i] = air.process(mono[i])
        }
        
        onProgress(0.6f, "Compression")
        var maxPeak = 0f
        for (s in mono) maxPeak = max(maxPeak, abs(s))
        if (maxPeak > 0.1f) {
            val compGain = 0.8f / maxPeak
            for (i in mono.indices) mono[i] *= compGain
        }
        
        onProgress(0.8f, "Stereo Reverb")
        var stereo = FloatArray(mono.size * 2)
        for (i in mono.indices) { stereo[i * 2] = mono[i]; stereo[i * 2 + 1] = mono[i] }
        stereo = Dsp.stereoReverb(stereo, audio.sampleRate, 0.35f)
        
        onProgress(1.0f, "Mastering Limiter")
        stereo = Dsp.truePeakLimiter(stereo, 0.95f)
        
        return AudioData(Dsp.toShort(stereo), audio.sampleRate, 2)
    }
}
