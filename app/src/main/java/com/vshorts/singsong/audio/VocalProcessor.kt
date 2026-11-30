package com.vshorts.singsong.audio

import com.vshorts.singsong.AudioData
import com.vshorts.singsong.ProcessingSettings

object VocalProcessor {

    fun process(
        audio: AudioData,
        settings: ProcessingSettings,
        onProgress: (Float, String) -> Unit
    ): AudioData {
        onProgress(0.05f, "Preparing vocals")
        var samples = Dsp.toFloat(audio.samples)

        onProgress(0.12f, "High-pass filtering")
        samples = Dsp.highPass(samples, audio.sampleRate, 80f)

        onProgress(0.20f, "Reducing noise")
        samples = Dsp.noiseReduction(samples, settings.noiseReduction)

        onProgress(0.28f, "De-essing")
        samples = Dsp.deEss(samples, audio.sampleRate, settings.deEsser)

        onProgress(0.38f, "Correcting pitch")
        val scale = if (settings.scaleIndex == 0) {
            intArrayOf(0, 2, 4, 5, 7, 9, 11)
        } else {
            intArrayOf(0, 2, 3, 5, 7, 8, 10)
        }
        val strength = if (settings.aggressive) {
            settings.correction.coerceAtLeast(0.85f)
        } else {
            settings.correction * 0.70f
        }
        samples = Dsp.pitchCorrect(samples, audio.sampleRate, settings.keyIndex, scale, strength)

        onProgress(0.56f, "Shaping EQ")
        samples = Dsp.applyEq(samples, audio.sampleRate, settings.lowGain, settings.midGain, settings.highGain)

        onProgress(0.68f, "Compressing")
        samples = Dsp.compress(samples, audio.sampleRate, settings.compression)

        onProgress(0.80f, "Adding reverb and delay")
        val dry = samples
        val wetReverb = Dsp.reverb(samples, audio.sampleRate, settings.reverb)
        val wetDelay = Dsp.delay(samples, audio.sampleRate, settings.delay)
        samples = FloatArray(samples.size) { i ->
            dry[i] * 0.85f + wetReverb[i] * 0.75f + wetDelay[i] * 0.55f
        }

        onProgress(0.92f, "Limiting and normalizing")
        samples = Dsp.limiter(samples, 0.98f)
        samples = Dsp.normalize(samples, settings.loudness)

        onProgress(1f, "Done")
        return AudioData(Dsp.toShort(samples), audio.sampleRate, 1)
    }
}
