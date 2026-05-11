package com.memoryai.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppResultTest {

    @Test
    fun `Success wraps data`() {
        val result: AppResult<Int> = AppResult.Success(42)
        assertTrue(result is AppResult.Success)
        assertEquals(42, (result as AppResult.Success).data)
    }

    @Test
    fun `Error wraps message and cause`() {
        val ex = RuntimeException("test")
        val result: AppResult<Int> = AppResult.Error("fail", ex)
        assertTrue(result is AppResult.Error)
        assertEquals("fail", (result as AppResult.Error).message)
        assertEquals(ex, result.cause)
    }

    @Test
    fun `map transforms Success`() {
        val result = AppResult.Success(5).map { it * 2 }
        assertEquals(10, (result as AppResult.Success).data)
    }

    @Test
    fun `map preserves Error`() {
        val result: AppResult<Int> = AppResult.Error("bad")
        val mapped = result.map { it * 2 }
        assertTrue(mapped is AppResult.Error)
    }

    @Test
    fun `onSuccess callback fires for Success`() {
        var captured = 0
        AppResult.Success(7).onSuccess { captured = it }
        assertEquals(7, captured)
    }

    @Test
    fun `onError callback fires for Error`() {
        var captured = ""
        AppResult.Error("oops").onError { msg, _ -> captured = msg }
        assertEquals("oops", captured)
    }
}
