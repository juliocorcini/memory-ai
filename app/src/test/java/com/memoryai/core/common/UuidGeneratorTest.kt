package com.memoryai.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class UuidGeneratorTest {

    @Test
    fun `DefaultUuidGenerator produces unique UUIDs`() {
        val generator = DefaultUuidGenerator()
        val id1 = generator.generate()
        val id2 = generator.generate()
        assertNotEquals(id1, id2)
    }

    @Test
    fun `TestUuidGenerator returns predetermined IDs`() {
        val generator = TestUuidGenerator("aaa", "bbb", "ccc")
        assertEquals("aaa", generator.generate())
        assertEquals("bbb", generator.generate())
        assertEquals("ccc", generator.generate())
    }
}
