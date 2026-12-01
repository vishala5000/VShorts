package com.vshorts.singsong.audio

import com.vshorts.singsong.AudioData
import com.vshorts.singsong.ProcessingSettings
import kotlin.math.max
import kotlin.math.abs

object Mixer {
    fun mix(vocal: AudioData, music: AudioData, settings: ProcessingSettings): AudioData {
        val frames = kotlin.math.min(vocal.samples.size / 2, music.samples.size / 2)
        val out = FloatArray(frames * 2)
        var vocalEnv = 0f
        
        for (i in 0 until frames) {
            val vL = if (i * 2 < vocal.samples.size) vocal.samples[i * 2] / 32768f else 0f
            val vR = if (i * 2 + 1 < vocal.samples.size) vocal.samples[i * 2 + 1] / 32768f else 0f
            
            // Vocal is the star. Boost it heavily.
            val vocalGain = 1.5f 
            
            // Sidechain ducking on music
            val vocalLevel = max(abs(vL), abs(vR))
            vocalEnv = if (vocalLevel > vocalEnv) vocalLevel else vocalEnv * 0.995f // Fast attack, slow release
            
            // When vocal is singing, duck the music heavily (down to 12% volume)
            val duckAmount = (vocalEnv * 4f).coerceIn(0f, 0.88f) 
            val musicGain = 0.6f * (1f - duckAmount)
            
            val musicL = if (i * 2 < music.samples.size) music.samples[i * 2] / 32768f * musicGain else 0f
            val musicR = if (i * 2 + 1 < music.samples.size) music.samples[i * 2 + 1] / 32768f * musicGain else musicL
            
            out[i * 2] = vL * vocalGain + musicL
            out[i * 2 + 1] = vR * vocalGain + musicR
        }
        
        var mixed = Dsp.truePeakLimiter(out, 0.95f)
        return AudioData(Dsp.toShort(mixed), vocal.sampleRate, 2)
    }
}
