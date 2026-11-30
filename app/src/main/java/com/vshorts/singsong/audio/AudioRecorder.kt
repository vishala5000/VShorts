package com.vshorts.singsong.audio

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.vshorts.singsong.AudioData
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AudioRecorder {

    enum class State { IDLE, RECORDING, PAUSED }

    private val sampleRate = 44100
    private var audioRecord: AudioRecord? = null
    private var thread: Thread? = null
    private val buffer = ByteArrayOutputStream()

    @Volatile
    private var running = false

    @Volatile
    private var paused = false

    private var startTime = 0L
    private var accumulatedMs = 0L

    private val _ampFlow = MutableStateFlow(0f)
    val ampFlow: StateFlow<Float> = _ampFlow

    private val _waveFlow = MutableStateFlow<List<Float>>(emptyList())
    val waveFlow: StateFlow<List<Float>> = _waveFlow

    private val wave = ArrayDeque<Float>()

    val elapsedMs: Long
        get() = if (running && !paused) {
            accumulatedMs + (System.currentTimeMillis() - startTime)
        } else {
            accumulatedMs
        }

    fun start(): Boolean {
        if (running) return true

        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) return false

        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuffer * 2
        )

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return false
        }

        buffer.reset()
        wave.clear()
        accumulatedMs = 0L
        startTime = System.currentTimeMillis()
        running = true
        paused = false
        audioRecord = record

        record.startRecording()

        thread = Thread {
            val frame = ShortArray(minBuffer / 2)
            while (running) {
                val read = record.read(frame, 0, frame.size)
                if (read > 0) {
                    var sum = 0f
                    for (i in 0 until read) sum += abs(frame[i].toFloat())
                    val amp = (sum / read) / 32768f
                    _ampFlow.value = amp

                    synchronized(wave) {
                        wave.addLast(amp)
                        if (wave.size > 72) wave.removeFirst()
                    }
                    _waveFlow.value = wave.toList()

                    if (!paused) {
                        val bytes = ByteArray(read * 2)
                        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(frame, 0, read)
                        synchronized(buffer) {
                            buffer.write(bytes)
                        }
                    }
                }
            }
        }.also { it.start() }

        return true
    }

    fun pause() {
        if (running && !paused) {
            paused = true
            accumulatedMs += System.currentTimeMillis() - startTime
        }
    }

    fun resume() {
        if (running && paused) {
            paused = false
            startTime = System.currentTimeMillis()
        }
    }

    fun stop(): AudioData? {
        if (!running) return null
        running = false
        try {
            thread?.join(500)
        } catch (_: Exception) {
        }

        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }
        try {
            audioRecord?.release()
        } catch (_: Exception) {
        }
        audioRecord = null
        thread = null

        val bytes = synchronized(buffer) {
            buffer.toByteArray()
        }
        buffer.reset()

        return if (bytes.isEmpty()) {
            null
        } else {
            AudioData(bytesToShortsLE(bytes), sampleRate, 1)
        }
    }
}
