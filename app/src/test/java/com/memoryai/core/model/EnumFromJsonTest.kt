package com.memoryai.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class EnumFromJsonTest {

    @Test
    fun `MemoryCategory fromJson maps valid values`() {
        assertEquals(MemoryCategory.TASK, MemoryCategory.fromJson("task"))
        assertEquals(MemoryCategory.IDEA, MemoryCategory.fromJson("idea"))
        assertEquals(MemoryCategory.SHOPPING, MemoryCategory.fromJson("shopping"))
    }

    @Test
    fun `MemoryCategory fromJson defaults to GENERAL`() {
        assertEquals(MemoryCategory.GENERAL, MemoryCategory.fromJson("unknown"))
        assertEquals(MemoryCategory.GENERAL, MemoryCategory.fromJson(""))
    }

    @Test
    fun `Urgency fromJson maps valid values`() {
        assertEquals(Urgency.HIGH, Urgency.fromJson("high"))
        assertEquals(Urgency.NONE, Urgency.fromJson("none"))
    }

    @Test
    fun `Urgency fromJson defaults to NONE`() {
        assertEquals(Urgency.NONE, Urgency.fromJson("invalid"))
    }

    @Test
    fun `ActionStatus fromJson maps valid values`() {
        assertEquals(ActionStatus.PENDING, ActionStatus.fromJson("pending"))
        assertEquals(ActionStatus.DONE, ActionStatus.fromJson("done"))
        assertEquals(ActionStatus.WAITING, ActionStatus.fromJson("waiting"))
    }

    @Test
    fun `Sentiment fromJson maps valid values`() {
        assertEquals(Sentiment.POSITIVE, Sentiment.fromJson("positive"))
        assertEquals(Sentiment.ANXIOUS, Sentiment.fromJson("anxious"))
    }

    @Test
    fun `EntityType fromJson maps valid values`() {
        assertEquals(EntityType.PERSON, EntityType.fromJson("person"))
        assertEquals(EntityType.AMOUNT, EntityType.fromJson("amount"))
    }

    @Test
    fun `MemorySource fromJson maps valid values`() {
        assertEquals(MemorySource.VOICE, MemorySource.fromJson("voice"))
        assertEquals(MemorySource.TEXT, MemorySource.fromJson("text"))
        assertEquals(MemorySource.SHARE, MemorySource.fromJson("share"))
    }

    @Test
    fun `ProcessingStatus fromJson maps valid values`() {
        assertEquals(ProcessingStatus.DONE, ProcessingStatus.fromJson("done"))
        assertEquals(ProcessingStatus.PENDING_AI, ProcessingStatus.fromJson("pending_ai"))
        assertEquals(ProcessingStatus.FAILED, ProcessingStatus.fromJson("failed"))
    }

    @Test
    fun `MemoryCategory fromJson is case insensitive`() {
        assertEquals(MemoryCategory.TASK, MemoryCategory.fromJson("TASK"))
        assertEquals(MemoryCategory.TASK, MemoryCategory.fromJson("Task"))
    }
}
