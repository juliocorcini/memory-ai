package com.memoryai.di

import android.content.Context
import com.memoryai.R
import com.memoryai.core.worker.PipelineOrchestrator
import com.memoryai.core.worker.UnifiedAnalysisEnqueuer
import com.memoryai.features.capture.data.AudioRecorder
import com.memoryai.features.capture.data.CacheRecordingOutputFileFactory
import com.memoryai.features.capture.data.DefaultAudioRecorder
import com.memoryai.features.capture.data.RecordingOutputFileFactory
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CaptureBindModule {

    @Binds
    @Singleton
    abstract fun bindAudioRecorder(impl: DefaultAudioRecorder): AudioRecorder

    @Binds
    @Singleton
    abstract fun bindRecordingOutputFileFactory(
        impl: CacheRecordingOutputFileFactory
    ): RecordingOutputFileFactory

    @Binds
    @Singleton
    abstract fun bindUnifiedAnalysisEnqueuer(
        impl: PipelineOrchestrator
    ): UnifiedAnalysisEnqueuer
}

@Module
@InstallIn(SingletonComponent::class)
object CaptureProvideModule {
    @Provides
    @Singleton
    @Named("voice_capture_placeholder")
    fun provideVoiceCapturePlaceholder(@ApplicationContext context: Context): String =
        context.getString(R.string.voice_capture_placeholder)
}
