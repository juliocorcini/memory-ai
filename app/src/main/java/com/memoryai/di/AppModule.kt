package com.memoryai.di

import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.common.DefaultAppDispatchers
import com.memoryai.core.common.DefaultUuidGenerator
import com.memoryai.core.common.UuidGenerator
import com.memoryai.core.insights.DailyInsightEnqueuer
import com.memoryai.core.insights.DailyInsightWorkEnqueuer
import com.memoryai.core.repository.MemoryRepository
import com.memoryai.core.repository.MemoryRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    @Singleton
    abstract fun bindAppDispatchers(impl: DefaultAppDispatchers): AppDispatchers

    @Binds
    @Singleton
    abstract fun bindUuidGenerator(impl: DefaultUuidGenerator): UuidGenerator

    @Binds
    @Singleton
    abstract fun bindMemoryRepository(impl: MemoryRepositoryImpl): MemoryRepository

    @Binds
    @Singleton
    abstract fun bindDailyInsightEnqueuer(impl: DailyInsightWorkEnqueuer): DailyInsightEnqueuer
}
