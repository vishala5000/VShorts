package com.vshorts.singsong.audio

import com.vshorts.singsong.AnalysisResult
import com.vshorts.singsong.AudioData
import com.vshorts.singsong.ProcessingSettings

object Accompaniment {
    fun generate(vocal: AudioData, analysis: AnalysisResult, settings: ProcessingSettings): AudioData {
        return Synth.generateTrack(analysis, vocal.durationMs, vocal.sampleRate)
    }
}
