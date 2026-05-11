package com.memoryai.features.capture.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

fun interface RecordingOutputFileFactory {
    fun createRecordingFile(): File
}

@Singleton
class CacheRecordingOutputFileFactory @Inject constructor(
    @ApplicationContext private val context: Context
) : RecordingOutputFileFactory {
    override fun createRecordingFile(): File =
        File.createTempFile("voice_", ".m4a", context.cacheDir)
}
