package com.memoryai.core.common

import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Test

class AppDispatchersTest {

    @Test
    fun `DefaultAppDispatchers provides non-null dispatchers`() {
        val dispatchers = DefaultAppDispatchers()
        assertNotNull(dispatchers.main)
        assertNotNull(dispatchers.io)
        assertNotNull(dispatchers.default)
    }

    @Test
    fun `TestAppDispatchers uses single test dispatcher`() {
        val testDispatcher = StandardTestDispatcher()
        val dispatchers = TestAppDispatchers(testDispatcher)
        assertSame(testDispatcher, dispatchers.main)
        assertSame(testDispatcher, dispatchers.io)
        assertSame(testDispatcher, dispatchers.default)
    }
}
