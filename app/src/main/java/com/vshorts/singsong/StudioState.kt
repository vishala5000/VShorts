package com.vshorts.singsong

import android.net.Uri

data class AudioData(
    val samples: ShortArray,
    val sampleRate: Int,
    val channels: Int
) {
    val durationMs: Long
        get() = if (sampleRate <= 0 || channels <= 0) {
            0L
        } else {
            samples.size.toLong() * 1000L / (sampleRate.toLong() * channels.toLong())
        }
}

data class ProcessingSettings(
    val keyIndex: Int = 0,
    val scaleIndex: Int = 0,
    val correction: Float = 0.65f,
    val aggressive: Boolean = false,
    val reverb: Float = 0.25f,
    val delay: Float = 0.12f,
    val lowGain: Float = 0.10f,
    val midGain: Float = 0.25f,
    val highGain: Float = 0.20f,
    val compression: Float = 0.55f,
    val noiseReduction: Float = 0.35f,
    val deEsser: Float = 0.35f,
    val width: Float = 0.35f,
    val vocalVolume: Float = 0.90f,
    val musicVolume: Float = 0.60f,
    val loudness: Float = 0.90f
)

data class AnalysisResult(
    val keyIndex: Int,
    val scaleMinor: Boolean,
    val keyName: String,
    val bpm: Int,
    val avgPitchHz: Float,
    val energy: Float,
    val mood: String,
    val durationMs: Long
)

object Studio {
    var original: AudioData? = null
    var processed: AudioData? = null
    var music: AudioData? = null
    var mixed: AudioData? = null
    var analysis: AnalysisResult? = null
    var settings = ProcessingSettings()
    var sourceName: String = ""
    var lastSavedUri: Uri? = null
    val savedSongs = mutableListOf<String>()
}
