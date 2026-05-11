package com.memoryai.features.capture.data

import android.content.Context
import android.media.MediaRecorder
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

interface AudioRecorder {
    fun start(outputFile: File)
    fun stop()
    fun release()
    fun getMaxAmplitude(): Int
}

@Singleton
@Suppress("UnusedParameter")
class DefaultAudioRecorder @Inject constructor(
    @ApplicationContext context: Context
) : AudioRecorder {

    private var mediaRecorder: MediaRecorder? = null

    override fun start(outputFile: File) {
        release()
        val recorder = MediaRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(128_000)
            setAudioSamplingRate(44_100)
            setOutputFile(outputFile.absolutePath)
            prepare()
            start()
        }
        mediaRecorder = recorder
    }

    override fun stop() {
        val recorder = mediaRecorder ?: return
        try {
            recorder.stop()
        } catch (_: RuntimeException) {
            // stop() can throw if recording was too short
        } finally {
            release()
        }
    }

    override fun release() {
        mediaRecorder?.release()
        mediaRecorder = null
    }

    override fun getMaxAmplitude(): Int = mediaRecorder?.maxAmplitude ?: 0
}
