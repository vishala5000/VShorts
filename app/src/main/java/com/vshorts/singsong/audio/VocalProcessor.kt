package com.vshorts.singsong.audio

import com.vshorts.singsong.AudioData
import com.vshorts.singsong.AnalysisResult

object VocalProcessor {
    fun processFilmVocal(audio: AudioData, analysis: AnalysisResult, onProgress: (Float, String) -> Unit): AudioData {
        onProgress(0.1f, "Cleaning & Transparent Tuning")
        var mono = Dsp.toFloat(audio.samples)
        mono = Dsp.highPass(mono, audio.sampleRate, 80f)
        mono = Dsp.noiseReduction(mono, 0.3f)
        
        val scale = if (analysis.scaleMinor) intArrayOf(0, 2, 3, 5, 7, 8, 10) else intArrayOf(0, 2, 4, 5, 7, 9, 11)
        mono = Dsp.transparentPitchCorrect(mono, audio.sampleRate, analysis.keyIndex, scale)
        
        onProgress(0.3f, "Cinematic EQ")
        val hp = Biquad.highPass(audio.sampleRate, 80f)
        val mudCut = Biquad.peakingEq(audio.sampleRate, 250f, 1.5f, -3f)
        val presence = Biquad.peakingEq(audio.sampleRate, 3000f, 1.0f, 4f)
        val air = Biquad.highShelf(audio.sampleRate, 10000f, 0.7f, 5f)
        for (i in mono.indices) {
            mono[i] = hp.process(mono[i])
            mono[i] = mudCut.process(mono[i])
            mono[i] = presence.process(mono[i])
            mono[i] = air.process(mono[i])
        }
        
        onProgress(0.5f, "Compression")
        mono = Dsp.compress(mono, audio.sampleRate, 0.6f)
        
        var stereo = FloatArray(mono.size * 2)
        for (i in mono.indices) { stereo[i * 2] = mono[i]; stereo[i * 2 + 1] = mono[i] }
        
        onProgress(0.7f, "Vocal Doubling & Width")
        stereo = Dsp.vocalDoubler(stereo, audio.sampleRate, 0.6f)
        
        onProgress(0.8f, "Ping-Pong Delay")
        stereo = Dsp.pingPongDelay(stereo, audio.sampleRate, analysis.bpm, 0.25f)
        
        onProgress(0.9f, "Lush Reverb")
        stereo = Dsp.lushReverb(stereo, audio.sampleRate, 0.35f, 20)
        
        onProgress(1.0f, "Mastering Limiter")
        stereo = Dsp.truePeakLimiter(stereo, 0.95f)
        
        return AudioData(Dsp.toShort(stereo), audio.sampleRate, 2)
    }
}
