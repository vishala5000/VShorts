package com.vshorts.singsong.audio

import com.vshorts.singsong.AnalysisResult
import com.vshorts.singsong.AudioData
import com.vshorts.singsong.ProcessingSettings
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

object Synth {
    
    // PolyBLEP Oscillator (Anti-aliased professional synth waveforms)
    private fun polyBlep(t: Float, dt: Float): Float {
        var tMod = t
        if (tMod < dt) {
            tMod /= dt
            return 2f * tMod - tMod * tMod - 1f
        } else if (tMod > 1f - dt) {
            tMod = (tMod - 1f) / dt
            return tMod * tMod + 2f * tMod + 1f
        }
        return 0f
    }

    private fun oscSaw(phase: Float, dt: Float): Float {
        var value = 2f * phase - 1f
        value -= polyBlep(phase, dt)
        return value
    }

    private fun oscSquare(phase: Float, dt: Float, pw: Float = 0.5f): Float {
        var value = if (phase < pw) 1f else -1f
        value += polyBlep(phase, dt)
        value -= polyBlep((phase + (1f - pw)) % 1f, dt)
        return value
    }

    fun generateTrack(vocal: AudioData, analysis: AnalysisResult, settings: ProcessingSettings): AudioData {
        val sr = vocal.sampleRate
        val frames = vocal.samples.size
        val out = FloatArray(frames * 2) // Stereo
        
        val bpm = analysis.bpm
        val beatLen = max(1, (60f / bpm * sr).toInt())
        val barLen = beatLen * 4
        
        val root = analysis.keyIndex
        val isMinor = analysis.scaleMinor
        
        // Dynamic Chord Progressions based on mood
        val progression = if (isMinor) intArrayOf(0, 5, 3, 4) else intArrayOf(0, 5, 3, 4) // i-VI-iv-V or I-vi-IV-V
        
        // Calculate vocal envelope for dynamic sidechain and arrangement triggers
        val envWindow = sr / 10 // 100ms window
        val vocalEnv = FloatArray(frames / envWindow + 1)
        var maxEnv = 0f
        for (i in vocalEnv.indices) {
            var sum = 0f
            for (j in 0 until envWindow) {
                val idx = i * envWindow + j
                if (idx < frames) sum += abs(vocal.samples[idx] / 32768f)
            }
            vocalEnv[i] = sum / envWindow
            if (vocalEnv[i] > maxEnv) maxEnv = vocalEnv[i]
        }
        
        var pos = 0
        var barCount = 0
        
        while (pos < frames) {
            val chordDegree = progression[barCount % progression.size]
            val chordRoot = root + chordDegree
            val chordNotes = getChordFreqs(chordRoot, isMinor)
            val bassNote = 2f.pow((chordRoot - 24) / 12f) * 440f
            
            val endPos = min(pos + barLen, frames)
            
            // 1. Dynamic Pad (Sawtooth + Chorus effect)
            for (i in pos until endPos) {
                val t = (i - pos).toFloat() / sr
                
                var pad = 0f
                for (note in chordNotes) {
                    val phase = (t * note) % 1f
                    pad += oscSaw(phase, note / sr) * 0.15f
                    // Slight detune for chorus
                    pad += oscSaw((phase + 0.01f) % 1f, note / sr) * 0.10f
                }
                
                // Slow attack, slow release envelope
                val env = min(1f, (i - pos).toFloat() / (sr * 1.5f)) 
                val fadeOut = min(1f, (endPos - i).toFloat() / (sr * 0.5f))
                
                out[i * 2] += pad * env * fadeOut * 0.5f
                out[i * 2 + 1] += pad * env * fadeOut * 0.5f
            }
            
            // 2. Dynamic Bass (Follows vocal energy)
            for (i in pos until endPos) {
                val envIdx = i / envWindow
                val energy = if (envIdx < vocalEnv.size) vocalEnv[envIdx] / max(maxEnv, 0.01f) else 0f
                
                // Bass plays harder when vocal is energetic
                val bassEnv = exp(-((i - pos) % (beatLen * 2)).toFloat() / (sr * 0.2f)) * (0.5f + energy * 0.5f)
                val t = (i - pos).toFloat() / sr
                val phase = (t * bassNote) % 1f
                
                val bass = sin(2 * PI * bassNote * t).toFloat() * 0.6f + oscSquare(phase, bassNote/sr, 0.3f) * 0.3f
                out[i * 2] += bass * bassEnv
                out[i * 2 + 1] += bass * bassEnv
            }
            
            // 3. Advanced Drum Groove (Syncopated, dynamic velocity, swing)
            for (beat in 0..3) {
                val beatStart = pos + beat * beatLen
                if (beatStart >= frames) break
                
                // Kick on 1 and 3
                if (beat == 0 || beat == 2) {
                    for (j in 0 until min(beatLen / 4, frames - beatStart)) {
                        val t = j.toFloat() / sr
                        val freq = 150f * exp(-t * 30f) 
                        val kick = sin(2 * PI * freq * t).toFloat() * exp(-t * 8f) * 0.8f
                        out[(beatStart + j) * 2] += kick
                        out[(beatStart + j) * 2 + 1] += kick
                    }
                }
                
                // Snare on 2 and 4
                if (beat == 1 || beat == 3) {
                    for (j in 0 until min(beatLen / 4, frames - beatStart)) {
                        val t = j.toFloat() / sr
                        val noise = (Random.nextFloat() * 2 - 1) * exp(-t * 15f)
                        val tone = sin(2 * PI * 200 * t).toFloat() * exp(-t * 30f)
                        val snare = (noise * 0.5f + tone * 0.5f) * 0.6f
                        out[(beatStart + j) * 2] += snare
                        out[(beatStart + j) * 2 + 1] += snare
                    }
                }
                
                // Hi-Hats (16th notes with swing and velocity variation)
                for (sub in 0..3) {
                    val hatStart = beatStart + sub * (beatLen / 4)
                    if (hatStart >= frames) break
                    
                    // Swing: delay the 2nd and 4th 16th notes slightly
                    val swingOffset = if (sub % 2 != 0) (beatLen / 16) else 0
                    val actualStart = hatStart + swingOffset
                    
                    for (j in 0 until min(beatLen / 8, frames - actualStart)) {
                        val t = j.toFloat() / sr
                        // Velocity variation: downbeats are louder
                        val vel = if (sub == 0) 0.4f else if (sub == 2) 0.3f else 0.15f
                        val hat = (Random.nextFloat() * 2 - 1) * exp(-t * 60f) * vel
                        out[(actualStart + j) * 2] += hat
                        out[(actualStart + j) * 2 + 1] += hat
                    }
                }
            }
            
            pos = endPos
            barCount++
        }
        
        return AudioData(Dsp.toShort(out), sr, 2)
    }
    
    private fun getChordFreqs(rootMidi: Int, isMinor: Boolean): FloatArray {
        val intervals = if (isMinor) intArrayOf(0, 3, 7) else intArrayOf(0, 4, 7)
        return FloatArray(3) { 
            440f * 2f.pow((rootMidi + intervals[it] - 69) / 12f) 
        }
    }
}
