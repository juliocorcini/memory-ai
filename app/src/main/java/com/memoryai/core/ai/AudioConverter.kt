package com.memoryai.core.ai

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

object AudioConverter {

    private const val TARGET_SAMPLE_RATE = 16_000
    private const val TIMEOUT_US = 10_000L

    private data class DecodedPcm(
        val pcmInterleaved: ByteArray,
        val sampleRate: Int,
        val channelCount: Int
    )

    suspend fun convertToWav(inputM4a: File, outputWav: File): Boolean = withContext(Dispatchers.IO) {
        if (!inputM4a.exists()) return@withContext false

        var extractor: MediaExtractor? = null
        try {
            extractor = MediaExtractor()
            extractor.setDataSource(inputM4a.absolutePath)
            val trackIndex = findAudioTrackIndex(extractor) ?: return@withContext false
            val decoded = decodeAudioTrack(extractor, trackIndex) ?: return@withContext false
            if (decoded.pcmInterleaved.isEmpty()) return@withContext false

            val shorts = bytesToShortsLe(decoded.pcmInterleaved)
            val mono = toMono(shorts, decoded.channelCount)
            val resampled = resampleLinear(mono, decoded.sampleRate, TARGET_SAMPLE_RATE)
            val pcmBytes = shortsToLeBytes(resampled)

            if (outputWav.exists()) outputWav.delete()
            writeWavFile(outputWav, pcmBytes, pcmBytes.size, TARGET_SAMPLE_RATE)
            true
        } catch (_: Exception) {
            false
        } finally {
            extractor?.release()
        }
    }

    private fun findAudioTrackIndex(extractor: MediaExtractor): Int? {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return i
        }
        return null
    }

    private fun decodeAudioTrack(extractor: MediaExtractor, trackIndex: Int): DecodedPcm? {
        val format = extractor.getTrackFormat(trackIndex)
        val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
        val codec = try {
            MediaCodec.createDecoderByType(mime)
        } catch (_: Exception) {
            return null
        }

        var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE, 44_100)
        var channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT, 2)

        return try {
            extractor.selectTrack(trackIndex)
            codec.configure(format, null, null, 0)
            codec.start()
            val pcm = decodeLoop(extractor, codec, sampleRate, channelCount) { sr, ch ->
                sampleRate = sr
                channelCount = ch
            }
            DecodedPcm(pcm, sampleRate, channelCount)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { extractor.unselectTrack(trackIndex) }
        }
    }

    private fun decodeLoop(
        extractor: MediaExtractor,
        codec: MediaCodec,
        initialSampleRate: Int,
        initialChannelCount: Int,
        onFormat: (Int, Int) -> Unit
    ): ByteArray {
        var sampleRate = initialSampleRate
        var channelCount = initialChannelCount

        val chunks = ArrayList<ByteArray>(256)
        val bufferInfo = MediaCodec.BufferInfo()
        var inputEos = false
        var outputEos = false

        while (!outputEos) {
            if (!inputEos) {
                val inIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                if (inIndex >= 0) {
                    val inputBuffer = codec.getInputBuffer(inIndex)!!
                    val sampleSize = extractor.readSampleData(inputBuffer, 0)
                    if (sampleSize < 0) {
                        codec.queueInputBuffer(
                            inIndex,
                            0,
                            0,
                            0L,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM
                        )
                        inputEos = true
                    } else {
                        val presentationTimeUs = extractor.sampleTime
                        codec.queueInputBuffer(inIndex, 0, sampleSize, presentationTimeUs, 0)
                        extractor.advance()
                    }
                }
            }

            when (val outIndex = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)) {
                MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val newFormat = codec.outputFormat
                    sampleRate = newFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                    channelCount = newFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT, channelCount)
                    onFormat(sampleRate, channelCount)
                }
                else -> if (outIndex >= 0) {
                    val outputBuffer = codec.getOutputBuffer(outIndex)!!
                    if (bufferInfo.size > 0) {
                        val chunk = ByteArray(bufferInfo.size)
                        outputBuffer.position(bufferInfo.offset)
                        outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                        outputBuffer.get(chunk)
                        chunks.add(chunk)
                    }
                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        outputEos = true
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                }
            }
        }

        val total = chunks.sumOf { it.size }
        if (total == 0) return ByteArray(0)
        val combined = ByteArray(total)
        var offset = 0
        for (c in chunks) {
            System.arraycopy(c, 0, combined, offset, c.size)
            offset += c.size
        }
        return combined
    }

    private fun bytesToShortsLe(pcm: ByteArray): ShortArray {
        if (pcm.isEmpty()) return shortArrayOf()
        val buf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val out = ShortArray(buf.remaining())
        buf.get(out)
        return out
    }

    private fun toMono(shorts: ShortArray, channelCount: Int): ShortArray {
        if (channelCount <= 1) return shorts
        if (shorts.size < channelCount) return shortArrayOf()
        val frames = shorts.size / channelCount
        val mono = ShortArray(frames)
        for (f in 0 until frames) {
            var sum = 0L
            for (c in 0 until channelCount) {
                sum += shorts[f * channelCount + c]
            }
            mono[f] = (sum / channelCount).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return mono
    }

    private fun resampleLinear(mono: ShortArray, srcRate: Int, dstRate: Int): ShortArray {
        if (srcRate == dstRate || mono.isEmpty()) return mono
        val outLen = (mono.size.toLong() * dstRate / srcRate).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        val ratio = srcRate.toDouble() / dstRate
        for (i in 0 until outLen) {
            val srcPos = i * ratio
            val i0 = srcPos.toInt().coerceIn(0, mono.lastIndex)
            val i1 = (i0 + 1).coerceAtMost(mono.lastIndex)
            val frac = srcPos - i0
            val v = mono[i0].toDouble() * (1 - frac) + mono[i1].toDouble() * frac
            out[i] = v.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun shortsToLeBytes(shorts: ShortArray): ByteArray {
        val bb = ByteBuffer.allocate(shorts.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (s in shorts) {
            bb.putShort(s)
        }
        return bb.array()
    }

    private fun writeWavFile(file: File, pcmData: ByteArray, dataSize: Int, sampleRate: Int) {
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8

        RandomAccessFile(file, "rw").use { raf ->
            val buffer = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
            buffer.putInt(36 + dataSize)
            buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
            buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
            buffer.putInt(16)
            buffer.putShort(1)
            buffer.putShort(channels.toShort())
            buffer.putInt(sampleRate)
            buffer.putInt(byteRate)
            buffer.putShort((channels * bitsPerSample / 8).toShort())
            buffer.putShort(bitsPerSample.toShort())
            buffer.put("data".toByteArray(Charsets.US_ASCII))
            buffer.putInt(dataSize)

            raf.write(buffer.array())
            raf.write(pcmData, 0, dataSize)
        }
    }
}
