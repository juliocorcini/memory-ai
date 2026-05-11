package com.memoryai.core.common

import java.util.UUID
import javax.inject.Inject

interface UuidGenerator {
    fun generate(): String
}

class DefaultUuidGenerator @Inject constructor() : UuidGenerator {
    override fun generate(): String = UUID.randomUUID().toString()
}

class TestUuidGenerator(private val ids: Iterator<String>) : UuidGenerator {
    constructor(vararg ids: String) : this(ids.iterator())
    override fun generate(): String = ids.next()
}
