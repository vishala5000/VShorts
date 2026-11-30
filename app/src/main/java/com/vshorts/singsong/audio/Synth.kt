package com.vshorts.singsong.audio

import com.vshorts.singsong.AudioData
import com.vshorts.singsong.AnalysisResult
import com.vshorts.singsong.ProcessingSettings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

object Synth {
    fun generateTrack(analysis: AnalysisResult, durationMs: Long, sr: Int): AudioData {
        val frames = (durationMs / 1000f * sr).toInt()
        val out = FloatArray(frames * 2) // Stereo
        
        val bpm = analysis.bpm
        val beatLen = (60f / bpm * sr).toInt()
        val barLen = beatLen * 4
        
        // Chord Progression based on Key
        val root = analysis.keyIndex
        val progression = if (analysis.scaleMinor) intArrayOf(0, 3, 5, 4) else intArrayOf(0, 5, 3, 4) // i-iv-VI-v or I-vi-IV-V
        
        var pos = 0
        var barCount = 0
        
        while (pos < frames) {
            val chordDegree = progression[barCount % progression.size]
            val chordRoot = root + chordDegree
            val chordNotes = getChordFreqs(chordRoot, analysis.scaleMinor)
            
            val endPos = min(pos + barLen, frames)
            
            // 1. Pad (Sawtooth + LowPass)
            for (i in pos until endPos) {
                val t = (i - pos).toFloat() / sr
                var pad = 0f
                for (note in chordNotes) {
                    val phase = (t * note) % 1f
                    val dt = note / sr
                    pad += Dsp.oscSaw(phase, dt) * 0.2f
                }
                // Simple envelope
                val env = min(1f, (i - pos).toFloat() / (sr * 0.5f)) 
                out[i * 2] += pad * env * 0.4f
                out[i * 2 + 1] += pad * env * 0.4f
            }
            
            // 2. Bass (Sine + Square sub)
            val bassNote = 2f.pow((chordRoot - 24) / 12f) * 440f // 2 octaves down
            for (i in pos until min(pos + beatLen * 2, endPos)) { // Bass plays half notes
                val t = (i - pos).toFloat() / sr
                val phase = (t * bassNote) % 1f
                val bass = sin(2 * PI * bassNote * t).toFloat() * 0.6f + Dsp.oscSquare(phase, bassNote/sr) * 0.2f
                val env = exp(-t * 2f) // Pluck decay
                out[i * 2] += bass * env
                out[i * 2 + 1] += bass * env
            }
            
            // 3. Drums (Kick, Snare, Hat)
            for (beat in 0..3) {
                val beatStart = pos + beat * beatLen
                if (beatStart >= frames) break
                
                // Kick on 1 and 3
                if (beat == 0 || beat == 2) {
                    for (j in 0 until min(beatLen / 4, frames - beatStart)) {
                        val t = j.toFloat() / sr
                        val freq = 150f * exp(-t * 30f) // Pitch drop
                        val kick = sin(2 * PI * freq * t).toFloat() * exp(-t * 8f)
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
                        val snare = noise * 0.5f + tone * 0.5f
                        out[(beatStart + j) * 2] += snare
                        out[(beatStart + j) * 2 + 1] += snare
                    }
                }
                
                // Hat on every 8th
                for (sub in 0..1) {
                    val hatStart = beatStart + sub * (beatLen / 2)
                    if (hatStart >= frames) break
                    for (j in 0 until min(beatLen / 16, frames - hatStart)) {
                        val t = j.toFloat() / sr
                        val hat = (Random.nextFloat() * 2 - 1) * exp(-t * 40f) * 0.3f
                        out[(hatStart + j) * 2] += hat
                        out[(hatStart + j) * 2 + 1] += hat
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
