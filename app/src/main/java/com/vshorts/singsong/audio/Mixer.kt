package com.vshorts.singsong.audio

import com.vshorts.singsong.AudioData
import com.vshorts.singsong.ProcessingSettings
import kotlin.math.max
import kotlin.math.abs

object Mixer {
    fun mix(vocal: AudioData, music: AudioData, settings: ProcessingSettings): AudioData {
        val frames = max(vocal.samples.size / 2, music.samples.size / 2)
        val out = FloatArray(frames * 2)
        var vocalEnv = 0f
        
        for (i in 0 until frames) {
            val vL = if (i * 2 < vocal.samples.size) vocal.samples[i * 2] / 32768f * 1.2f else 0f
            val vR = if (i * 2 + 1 < vocal.samples.size) vocal.samples[i * 2 + 1] / 32768f * 1.2f else 0f
            
            // Sidechain Ducking (Music ducks when Vocal is loud)
            vocalEnv = max(abs(vL), vocalEnv * 0.995f)
            val duck = 1f - (0.6f * vocalEnv.coerceAtMost(1f))
            
            val musicL = if (music.channels == 2 && 2 * i < music.samples.size) music.samples[2 * i] / 32768f * duck else 0f
            val musicR = if (music.channels == 2 && 2 * i + 1 < music.samples.size) music.samples[2 * i + 1] / 32768f * duck else musicL
            
            out[2 * i] = vL + musicL
            out[2 * i + 1] = vR + musicR
        }
        
        var mixed = Dsp.compress(out, vocal.sampleRate, 0.40f)
        mixed = Dsp.truePeakLimiter(mixed, 0.98f)
        return AudioData(Dsp.toShort(mixed), vocal.sampleRate, 2)
    }
}
