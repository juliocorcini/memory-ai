package com.memoryai.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionsTest {

    @Test
    fun `capitalizeFirst capitalizes first char`() {
        assertEquals("Hello", "hello".capitalizeFirst())
        assertEquals("A", "a".capitalizeFirst())
        assertEquals("Already", "Already".capitalizeFirst())
    }

    @Test
    fun `capitalizeFirst handles empty string`() {
        assertEquals("", "".capitalizeFirst())
    }

    @Test
    fun `truncate does nothing when under limit`() {
        assertEquals("short", "short".truncate(10))
    }

    @Test
    fun `truncate adds ellipsis when over limit`() {
        assertEquals("hello ...", "hello world test".truncate(9))
    }

    @Test
    fun `toRelativeTime returns just now for recent timestamps`() {
        val now = System.currentTimeMillis()
        val result = now.toRelativeTime()
        assertEquals("just now", result)
    }

    @Test
    fun `toRelativeTime returns minutes ago`() {
        val fiveMinAgo = System.currentTimeMillis() - 5 * 60 * 1000
        val result = fiveMinAgo.toRelativeTime()
        assertTrue(result.contains("m ago"))
    }

    @Test
    fun `toFormattedDate formats correctly`() {
        val result = 0L.toFormattedDate("yyyy")
        assertTrue(result.isNotEmpty())
    }
}
