package com.memoryai.spike

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AudioRecorderHelper(private val context: Context) {

    private var audioRecord: AudioRecord? = null
    @Volatile
    private var isRecording = false

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    @Suppress("MissingPermission")
    suspend fun recordWav(durationMs: Long, outputFile: File): Boolean = withContext(Dispatchers.IO) {
        val sampleRate = 16000
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val audioFormat = AudioFormat.ENCODING_PCM_16BIT
        val bufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
            .coerceAtLeast(sampleRate * 2)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            channelConfig,
            audioFormat,
            bufferSize
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return@withContext false
        }

        audioRecord = recorder
        isRecording = true

        val totalSamples = (sampleRate * durationMs / 1000).toInt()
        val pcmData = ByteArray(totalSamples * 2)
        var offset = 0

        recorder.startRecording()

        while (isRecording && offset < pcmData.size) {
            val toRead = minOf(bufferSize, pcmData.size - offset)
            val read = recorder.read(pcmData, offset, toRead)
            if (read > 0) offset += read
        }

        recorder.stop()
        recorder.release()
        audioRecord = null
        isRecording = false

        writeWavFile(outputFile, pcmData, offset, sampleRate)
        true
    }

    fun stop() {
        isRecording = false
    }

    private fun writeWavFile(file: File, pcmData: ByteArray, dataSize: Int, sampleRate: Int) {
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8

        RandomAccessFile(file, "rw").use { raf ->
            val buffer = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            buffer.put("RIFF".toByteArray())
            buffer.putInt(36 + dataSize)
            buffer.put("WAVE".toByteArray())
            buffer.put("fmt ".toByteArray())
            buffer.putInt(16)
            buffer.putShort(1)
            buffer.putShort(channels.toShort())
            buffer.putInt(sampleRate)
            buffer.putInt(byteRate)
            buffer.putShort((channels * bitsPerSample / 8).toShort())
            buffer.putShort(bitsPerSample.toShort())
            buffer.put("data".toByteArray())
            buffer.putInt(dataSize)

            raf.write(buffer.array())
            raf.write(pcmData, 0, dataSize)
        }
    }
}
