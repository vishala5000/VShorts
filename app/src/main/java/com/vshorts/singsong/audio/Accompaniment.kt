package com.vshorts.singsong.audio

import com.vshorts.singsong.AnalysisResult
import com.vshorts.singsong.AudioData
import com.vshorts.singsong.ProcessingSettings
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

object Accompaniment {

    fun generate(
        vocal: AudioData,
        analysis: AnalysisResult,
        settings: ProcessingSettings
    ): AudioData {
        val sr = vocal.sampleRate
        val frames = vocal.samples.size
        val out = FloatArray(frames * 2)

        val samplesPerBeat = max(1, (sr * 60f / analysis.bpm.toFloat()).toInt())
        val samplesPerBar = samplesPerBeat * 4

        val scale = if (!analysis.scaleMinor) {
            intArrayOf(0, 2, 4, 5, 7, 9, 11)
        } else {
            intArrayOf(0, 2, 3, 5, 7, 8, 10)
        }

        val progression = if (!analysis.scaleMinor) {
            intArrayOf(0, 5, 3, 4)
        } else {
            intArrayOf(0, 5, 3, 4)
        }

        var bar = 0
        var pos = 0
        var vocalEnv = 0f

        while (pos < frames) {
            val end = min(frames, pos + samplesPerBar)
            val degree = progression[bar % progression.size]
            val chord = chordMidis(48 + analysis.keyIndex, scale, degree)
            val kickLen = max(1, (sr * 0.02f).toInt())

            for (i in pos until end) {
                val t = i / sr.toFloat()
                val beatPhase = ((i - pos) % samplesPerBeat).toFloat() / samplesPerBeat.toFloat()
                val beatIndex = (i - pos) % samplesPerBeat

                var music = 0f

                val bassFreq = Pitch.freqFromMidi((chord[0] - 24).toFloat())
                music += sin(2.0 * Math.PI * bassFreq.toDouble() * t.toDouble()).toFloat() * 0.42f

                var pad = 0f
                for (m in chord) {
                    val f = Pitch.freqFromMidi(m.toFloat())
                    pad += sin(2.0 * Math.PI * f.toDouble() * t.toDouble()).toFloat()
                }
                pad /= chord.size.toFloat()
                music += pad * 0.24f

                if (beatIndex < kickLen) {
                    val env = exp(-beatIndex.toFloat() / (sr * 0.004f))
                    music += (sin(2.0 * Math.PI * 55.0 * t.toDouble()).toFloat() * env * 0.55f)
                }

                if (beatPhase > 0.5f && beatIndex < max(1, samplesPerBeat / 40)) {
                    music += (Random.nextFloat() * 2f - 1f) * 0.035f
                }

                val vocalAbs = kotlin.math.abs(vocal.samples[i] / 32768f)
                vocalEnv = max(vocalAbs, vocalEnv * 0.999f)
                val duck = 1f - (0.55f * vocalEnv.coerceAtMost(1f))

                val gain = settings.musicVolume * duck
                val left = music * gain
                val right = music * gain

                out[2 * i] += left
                out[2 * i + 1] += right
            }

            pos = end
            bar++
        }

        return AudioData(Dsp.toShort(out), sr, 2)
    }

    private fun chordMidis(rootMidi: Int, scale: IntArray, degree: Int): IntArray {
        val notes = IntArray(3)
        for (n in 0..2) {
            val idx = degree + n * 2
            val octave = idx / scale.size
            val note = scale[idx % scale.size]
            notes[n] = rootMidi + octave * 12 + note
        }
        return notes
    }
}
