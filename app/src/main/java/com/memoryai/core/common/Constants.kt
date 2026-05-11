package com.memoryai.core.common

object Constants {
    const val DATABASE_NAME = "memory_ai_db"
    const val DATABASE_VERSION = 1

    const val MAX_AUDIO_DURATION_MS = 30_000L
    const val FEED_PAGE_SIZE = 50

    const val DATASTORE_NAME = "memory_ai_preferences"

    object Categories {
        const val TASK = "task"
        const val IDEA = "idea"
        const val PERSON = "person"
        const val EVENT = "event"
        const val HEALTH = "health"
        const val FINANCIAL = "financial"
        const val SHOPPING = "shopping"
        const val LOCATION = "location"
        const val LEARNING = "learning"
        const val GENERAL = "general"
    }
}
