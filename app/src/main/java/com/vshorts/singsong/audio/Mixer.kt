package com.vshorts.singsong.audio

import com.vshorts.singsong.AudioData
import com.vshorts.singsong.ProcessingSettings
import kotlin.math.max

object Mixer {

    fun mix(
        vocal: AudioData,
        music: AudioData,
        settings: ProcessingSettings
    ): AudioData {
        val frames = max(vocal.samples.size, music.samples.size / 2)
        val out = FloatArray(frames * 2)
        val delaySamples = (0.012f * vocal.sampleRate).toInt().coerceAtLeast(1)

        for (i in 0 until frames) {
            val v = if (i < vocal.samples.size) vocal.samples[i] / 32768f * settings.vocalVolume else 0f
            val delayed = if (i - delaySamples >= 0 && i - delaySamples < vocal.samples.size) {
                vocal.samples[i - delaySamples] / 32768f * settings.vocalVolume
            } else {
                0f
            }

            val width = settings.width
            val vocalLeft = v * (1f - width * 0.5f) + delayed * width * 0.5f
            val vocalRight = delayed * (1f - width * 0.5f) + v * width * 0.5f

            val musicLeft = if (music.channels == 2 && 2 * i < music.samples.size) {
                music.samples[2 * i] / 32768f
            } else {
                0f
            }
            val musicRight = if (music.channels == 2 && 2 * i + 1 < music.samples.size) {
                music.samples[2 * i + 1] / 32768f
            } else {
                musicLeft
            }

            out[2 * i] = vocalLeft + musicLeft
            out[2 * i + 1] = vocalRight + musicRight
        }

        var mixed = Dsp.compress(out, vocal.sampleRate, 0.40f)
        mixed = Dsp.limiter(mixed, 0.98f)
        mixed = Dsp.normalize(mixed, settings.loudness)
        return AudioData(Dsp.toShort(mixed), vocal.sampleRate, 2)
    }
}
