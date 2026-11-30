package com.vshorts.singsong.audio

import com.vshorts.singsong.AudioData
import com.vshorts.singsong.AnalysisResult
import kotlin.math.pow
import kotlin.math.abs

object VocalProcessor {
    fun processFilmVocal(audio: AudioData, analysis: AnalysisResult, onProgress: (Float, String) -> Unit): AudioData {
        onProgress(0.1f, "Cleaning & Transparent Tuning")
        var mono = Dsp.toFloat(audio.samples)
        mono = Dsp.highPass(mono, audio.sampleRate, 80f)
        
        // Granular Pitch Correction (Formant Preserving)
        val scale = if (analysis.scaleMinor) intArrayOf(0, 2, 3, 5, 7, 8, 10) else intArrayOf(0, 2, 4, 5, 7, 9, 11)
        val frame = 2048; val hop = 1024
        val out = FloatArray(mono.size)
        var start = 0
        while (start + frame <= mono.size) {
            val chunk = mono.copyOfRange(start, start + frame)
            val freq = Pitch.detect(chunk, audio.sampleRate)
            var processed = chunk
            if (freq > 60f && freq < 1200f) {
                val midi = Pitch.midiFromFreq(freq)
                val target = Pitch.nearestScaleMidi(midi, analysis.keyIndex, scale)
                val diff = target - midi
                if (abs(diff) > 0.20f) {
                    val ratio = 2f.pow(diff * 0.9f / 12f)
                    processed = Dsp.granularPitchShift(chunk, ratio, audio.sampleRate)
                }
            }
            for (i in 0 until frame) {
                if (start + i < out.size) out[start + i] = processed[i]
            }
            start += hop
        }
        mono = out
        
        onProgress(0.4f, "Cinematic EQ & Compression")
        mono = Dsp.multibandCompress(mono, audio.sampleRate)
        
        onProgress(0.7f, "Lush FDN Reverb")
        // Convert to stereo for reverb
        var stereo = FloatArray(mono.size * 2)
        for (i in mono.indices) { stereo[i * 2] = mono[i]; stereo[i * 2 + 1] = mono[i] }
        stereo = Dsp.fdnReverb(stereo, audio.sampleRate, 0.35f, 0.85f)
        
        onProgress(1.0f, "Mastering Limiter")
        stereo = Dsp.truePeakLimiter(stereo, 0.95f)
        
        return AudioData(Dsp.toShort(stereo), audio.sampleRate, 2)
    }
}
