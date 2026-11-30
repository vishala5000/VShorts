package com.vshorts.singsong.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.vshorts.singsong.AudioData
import kotlin.math.max

class PcmPlayer {

    private var track: AudioTrack? = null
    private var thread: Thread? = null

    @Volatile private var stopped = false
    @Volatile private var paused = false

    var onFinished: (() -> Unit)? = null

    fun play(data: AudioData, startMs: Long = 0L) {
        stop()
        if (data.samples.isEmpty() || data.sampleRate <= 0) return

        val channelMask = if (data.channels == 1) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO
        val minBufferSize = AudioTrack.getMinBufferSize(data.sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT)
        val bufferSize = max(minBufferSize * 2, 8192)

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(data.sampleRate)
            .setChannelMask(channelMask)
            .build()

        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufferSize)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        track = audioTrack
        audioTrack.play()

        val bytes = data.toBytes()
        val bytesPerFrame = data.channels * 2
        val startFrame = ((startMs.toFloat() / 1000f) * data.sampleRate).toInt()
        var offset = (startFrame * bytesPerFrame).coerceIn(0, bytes.size)
        offset -= (offset % bytesPerFrame)

        stopped = false
        paused = false

        thread = Thread {
            while (!stopped && offset < bytes.size) {
                if (!paused) {
                    val chunk = minOf(8192, bytes.size - offset)
                    val written = audioTrack.write(bytes, offset, chunk)
                    if (written > 0) offset += written else break
                } else {
                    Thread.sleep(30)
                }
            }
            if (!stopped) onFinished?.invoke()
        }.also { it.start() }
    }

    fun pause() {
        paused = true
        try { track?.pause() } catch (_: Exception) {}
    }

    fun resume() {
        paused = false
        try { track?.play() } catch (_: Exception) {}
    }

    fun stop() {
        stopped = true
        paused = false
        try { thread?.join(150) } catch (_: Exception) {}
        try { track?.stop() } catch (_: Exception) {}
        try { track?.release() } catch (_: Exception) {}
        track = null
        thread = null
    }
}
