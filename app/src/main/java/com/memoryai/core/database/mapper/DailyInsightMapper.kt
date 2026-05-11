package com.memoryai.core.database.mapper

import com.memoryai.core.database.entity.DailyInsightEntity
import com.memoryai.core.model.DailyInsight

object DailyInsightMapper {

    fun toDomain(entity: DailyInsightEntity): DailyInsight = DailyInsight(
        id = entity.id,
        batchId = entity.batchId,
        cycleKey = entity.cycleKey,
        rank = entity.rank,
        title = entity.title,
        body = entity.body,
        actionLabel = entity.actionLabel,
        sourceMemoryIdsJson = entity.sourceMemoryIdsJson,
        inputSignature = entity.inputSignature,
        memoryCount = entity.memoryCount,
        latestMemoryUpdatedAt = entity.latestMemoryUpdatedAt,
        generatedAt = entity.generatedAt,
        staleAfterAt = entity.staleAfterAt,
        expiresAt = entity.expiresAt,
        dismissedAt = entity.dismissedAt
    )

    fun toEntity(domain: DailyInsight): DailyInsightEntity = DailyInsightEntity(
        id = domain.id,
        batchId = domain.batchId,
        cycleKey = domain.cycleKey,
        rank = domain.rank,
        title = domain.title,
        body = domain.body,
        actionLabel = domain.actionLabel,
        sourceMemoryIdsJson = domain.sourceMemoryIdsJson,
        inputSignature = domain.inputSignature,
        memoryCount = domain.memoryCount,
        latestMemoryUpdatedAt = domain.latestMemoryUpdatedAt,
        generatedAt = domain.generatedAt,
        staleAfterAt = domain.staleAfterAt,
        expiresAt = domain.expiresAt,
        dismissedAt = domain.dismissedAt
    )
}
