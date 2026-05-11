package com.memoryai.core.database.mapper

import com.memoryai.core.database.entity.ActionItemEntity
import com.memoryai.core.database.entity.EntityEntity
import com.memoryai.core.database.entity.MemoryEntity
import com.memoryai.core.database.entity.PersonEntity
import com.memoryai.core.database.entity.TimelineEventEntity
import com.memoryai.core.model.ActionItem
import com.memoryai.core.model.ActionStatus
import com.memoryai.core.model.Entity
import com.memoryai.core.model.EntityType
import com.memoryai.core.model.Memory
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.model.TimelineEvent
import com.memoryai.core.model.MemoryIntent
import com.memoryai.core.model.MemorySource
import com.memoryai.core.model.MemoryStatus
import com.memoryai.core.model.MemoryType
import com.memoryai.core.model.Person
import com.memoryai.core.model.ProcessingMode
import com.memoryai.core.model.ProcessingStatus
import com.memoryai.core.model.Sentiment
import com.memoryai.core.model.SyncStatus
import com.memoryai.core.model.Urgency

object MemoryMapper {

    fun toDomain(entity: MemoryEntity): Memory = Memory(
        id = entity.id,
        parentSessionId = entity.parentSessionId,
        rawText = entity.rawText,
        processedText = entity.processedText,
        title = entity.title,
        category = MemoryCategory.fromJson(entity.category),
        categoryConfidence = entity.categoryConfidence,
        secondaryCategory = entity.secondaryCategory?.let { MemoryCategory.fromJson(it) },
        source = MemorySource.fromJson(entity.source),
        sourceApp = entity.sourceApp,
        sourceUrl = entity.sourceUrl,
        status = MemoryStatus.fromJson(entity.status),
        supersededBy = entity.supersededBy,
        intent = entity.intent?.let { MemoryIntent.fromJson(it) },
        urgency = Urgency.fromJson(entity.urgency),
        sentiment = entity.sentiment?.let { Sentiment.fromJson(it) },
        hasActions = entity.hasActions,
        audioPath = entity.audioPath,
        audioDurationMs = entity.audioDurationMs,
        photoPath = entity.photoPath,
        ocrText = entity.ocrText,
        latitude = entity.latitude,
        longitude = entity.longitude,
        locationAccuracy = entity.locationAccuracy,
        locationName = entity.locationName,
        memoryType = MemoryType.fromJson(entity.memoryType),
        meetingSummary = entity.meetingSummary,
        meetingDurationMin = entity.meetingDurationMin,
        processingMode = ProcessingMode.fromJson(entity.processingMode),
        aiModelUsed = entity.aiModelUsed,
        processingStatus = ProcessingStatus.fromJson(entity.processingStatus),
        syncStatus = SyncStatus.fromJson(entity.syncStatus),
        createdAt = entity.createdAt,
        updatedAt = entity.updatedAt,
        processedAt = entity.processedAt,
        deletedAt = entity.deletedAt
    )

    fun toEntity(domain: Memory): MemoryEntity = MemoryEntity(
        id = domain.id,
        parentSessionId = domain.parentSessionId,
        rawText = domain.rawText,
        processedText = domain.processedText,
        title = domain.title,
        category = domain.category.jsonKey,
        categoryConfidence = domain.categoryConfidence,
        secondaryCategory = domain.secondaryCategory?.jsonKey,
        source = domain.source.jsonKey,
        sourceApp = domain.sourceApp,
        sourceUrl = domain.sourceUrl,
        status = domain.status.jsonKey,
        supersededBy = domain.supersededBy,
        intent = domain.intent?.jsonKey,
        urgency = domain.urgency.jsonKey,
        sentiment = domain.sentiment?.jsonKey,
        hasActions = domain.hasActions,
        audioPath = domain.audioPath,
        audioDurationMs = domain.audioDurationMs,
        photoPath = domain.photoPath,
        ocrText = domain.ocrText,
        latitude = domain.latitude,
        longitude = domain.longitude,
        locationAccuracy = domain.locationAccuracy,
        locationName = domain.locationName,
        memoryType = domain.memoryType.jsonKey,
        meetingSummary = domain.meetingSummary,
        meetingDurationMin = domain.meetingDurationMin,
        processingMode = domain.processingMode.jsonKey,
        aiModelUsed = domain.aiModelUsed,
        processingStatus = domain.processingStatus.jsonKey,
        syncStatus = domain.syncStatus.jsonKey,
        createdAt = domain.createdAt,
        updatedAt = domain.updatedAt,
        processedAt = domain.processedAt,
        deletedAt = domain.deletedAt
    )

    fun timelineEventToDomain(entity: TimelineEventEntity): TimelineEvent = TimelineEvent(
        id = entity.id,
        memoryId = entity.memoryId,
        title = entity.title,
        eventDate = entity.eventDate,
        eventEndDate = entity.eventEndDate,
        isAllDay = entity.isAllDay,
        reminderOffset = entity.reminderOffset,
        reminderSent = entity.reminderSent,
        status = entity.status,
        createdAt = entity.createdAt
    )

    fun actionItemToDomain(entity: ActionItemEntity): ActionItem = ActionItem(
        id = entity.id,
        memoryId = entity.memoryId,
        text = entity.text,
        status = ActionStatus.fromJson(entity.status),
        waitingOn = entity.waitingOn,
        dueDate = entity.dueDate,
        completedAt = entity.completedAt,
        createdAt = entity.createdAt,
        updatedAt = entity.updatedAt
    )

    fun actionItemToEntity(domain: ActionItem): ActionItemEntity = ActionItemEntity(
        id = domain.id,
        memoryId = domain.memoryId,
        text = domain.text,
        status = domain.status.jsonKey,
        waitingOn = domain.waitingOn,
        dueDate = domain.dueDate,
        completedAt = domain.completedAt,
        createdAt = domain.createdAt,
        updatedAt = domain.updatedAt
    )

    fun entityToDomain(entity: EntityEntity): Entity = Entity(
        id = entity.id,
        memoryId = entity.memoryId,
        type = EntityType.fromJson(entity.type),
        value = entity.value,
        normalized = entity.normalized,
        startPos = entity.startPos,
        endPos = entity.endPos,
        confidence = entity.confidence,
        createdAt = entity.createdAt
    )

    fun personToDomain(entity: PersonEntity): Person = Person(
        id = entity.id,
        name = entity.name,
        aliases = entity.aliases?.let { parseAliasesList(it) } ?: emptyList(),
        relationship = entity.relationship,
        photoUri = entity.photoUri,
        notes = entity.notes,
        memoryCount = entity.memoryCount,
        createdAt = entity.createdAt,
        updatedAt = entity.updatedAt
    )

    fun personToEntity(domain: Person): PersonEntity = PersonEntity(
        id = domain.id,
        name = domain.name,
        aliases = if (domain.aliases.isEmpty()) null
                  else domain.aliases.joinToString(separator = "\u001F"),
        relationship = domain.relationship,
        photoUri = domain.photoUri,
        notes = domain.notes,
        memoryCount = domain.memoryCount,
        createdAt = domain.createdAt,
        updatedAt = domain.updatedAt
    )

    private fun parseAliasesList(raw: String): List<String> =
        if (raw.isEmpty()) emptyList() else raw.split("\u001F")
}
