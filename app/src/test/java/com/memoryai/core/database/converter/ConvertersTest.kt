package com.memoryai.core.database.converter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConvertersTest {

    private val converters = Converters()

    @Test
    fun `string list round-trip`() {
        val original = listOf("hello", "world", "test")
        val encoded = converters.fromStringList(original)
        val back = converters.toStringList(encoded)
        assertEquals(original, back)
    }

    @Test
    fun `string list null handling`() {
        assertNull(converters.fromStringList(null))
        assertNull(converters.toStringList(null))
    }

    @Test
    fun `empty string list round-trip`() {
        val original = emptyList<String>()
        val encoded = converters.fromStringList(original)
        val back = converters.toStringList(encoded)
        assertEquals(original, back)
    }

    @Test
    fun `single element list round-trip`() {
        val original = listOf("only one")
        val encoded = converters.fromStringList(original)
        val back = converters.toStringList(encoded)
        assertEquals(original, back)
    }
}
