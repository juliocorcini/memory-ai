package com.memoryai.features.feed.ui

import com.memoryai.core.common.TestAppDispatchers
import com.memoryai.core.common.TestUuidGenerator
import com.memoryai.core.datastore.UserSettings
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.core.insights.DailyInsightEnqueuer
import com.memoryai.core.insights.DailyInsightsUseCase
import com.memoryai.core.location.LocationProvider
import com.memoryai.core.model.Memory
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.model.MemorySource
import com.memoryai.core.model.ProcessingStatus
import com.memoryai.core.repository.MemoryRepository
import com.memoryai.core.worker.UnifiedAnalysisEnqueuer
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelTest {

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `feed emits empty then content after insert`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val repo = FakeMemoryRepository()
        val userPreferences = mockk<UserPreferences>(relaxed = true) {
            every { settings } returns flowOf(UserSettings(locationEnabled = false))
        }
        val dailyInsightsUseCase = mockk<DailyInsightsUseCase> {
            every { observeActiveInsights(any()) } returns flowOf(emptyList())
        }
        val locationProvider = mockk<LocationProvider>(relaxed = true)
        val vm = FeedViewModel(
            memoryRepository = repo,
            uuidGenerator = TestUuidGenerator("id-a", "id-b"),
            analysisEnqueuer = UnifiedAnalysisEnqueuer { },
            dailyInsightsUseCase = dailyInsightsUseCase,
            dailyInsightEnqueuer = DailyInsightEnqueuer { },
            appDispatchers = TestAppDispatchers(dispatcher),
            locationProvider = locationProvider,
            userPreferences = userPreferences
        )
        advanceUntilIdle()
        assertTrue(vm.uiState.value is FeedUiState.Empty)

        val now = System.currentTimeMillis()
        launch {
            repo.insert(
                Memory(
                    id = "m1",
                    rawText = "hello",
                    source = MemorySource.TEXT,
                    processingStatus = ProcessingStatus.PENDING_AI,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        advanceUntilIdle()
        val content = vm.uiState.value as FeedUiState.Content
        assertEquals(1, content.feedItems.size)
        assertTrue(content.feedItems.first() is FeedItem.SingleMemory)
        assertEquals(1, content.memoryCount)
    }

    @Test
    fun `feed groups parent with following derived notes and keeps orphan child visible`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val repo = FakeMemoryRepository()
        val userPreferences = mockk<UserPreferences>(relaxed = true) {
            every { settings } returns flowOf(UserSettings(locationEnabled = false))
        }
        val dailyInsightsUseCase = mockk<DailyInsightsUseCase> {
            every { observeActiveInsights(any()) } returns flowOf(emptyList())
        }
        val vm = FeedViewModel(
            memoryRepository = repo,
            uuidGenerator = TestUuidGenerator("id-a", "id-b"),
            analysisEnqueuer = UnifiedAnalysisEnqueuer { },
            dailyInsightsUseCase = dailyInsightsUseCase,
            dailyInsightEnqueuer = DailyInsightEnqueuer { },
            appDispatchers = TestAppDispatchers(dispatcher),
            locationProvider = mockk(relaxed = true),
            userPreferences = userPreferences
        )

        val now = System.currentTimeMillis()
        repo.replaceAll(
            listOf(
                memory(id = "orphan", parentSessionId = "missing-session", now = now),
                memory(id = "parent", title = "Trip notes", now = now + 1),
                memory(id = "child-1", parentSessionId = "session-1", title = "Hotel", now = now + 2),
                memory(id = "child-2", parentSessionId = "session-1", title = "Tickets", now = now + 3),
                memory(id = "single", title = "Standalone", now = now + 4)
            )
        )
        advanceUntilIdle()

        val content = vm.uiState.value as FeedUiState.Content
        assertEquals(3, content.feedItems.size)
        assertTrue(content.feedItems[0] is FeedItem.SingleMemory)
        val group = content.feedItems[1] as FeedItem.MultiNoteGroup
        assertEquals("parent", group.parent.id)
        assertEquals(listOf("child-1", "child-2"), group.children.map { it.id })
        assertTrue(content.feedItems[2] is FeedItem.SingleMemory)
        assertEquals(5, content.memoryCount)
    }
}

private class FakeMemoryRepository : MemoryRepository {
    private val memories = MutableStateFlow<List<Memory>>(emptyList())

    override fun observeFeed(limit: Int, offset: Int): Flow<List<Memory>> =
        memories.map { list ->
            list.drop(offset).take(limit)
        }

    override suspend fun getById(id: String): Memory? = memories.value.find { it.id == id }

    override suspend fun insert(memory: Memory) {
        memories.value = memories.value + memory
    }

    fun replaceAll(next: List<Memory>) {
        memories.value = next
    }

    override suspend fun update(memory: Memory) {
        memories.value = memories.value.map { if (it.id == memory.id) memory else it }
    }

    override suspend fun softDelete(id: String) {
        memories.value = memories.value.filterNot { it.id == id }
    }

    override fun observeCount(): Flow<Int> = memories.map { it.size }

    override fun search(query: String): Flow<List<Memory>> =
        memories.map { list ->
            val q = query.trim()
            if (q.isEmpty()) list
            else list.filter {
                it.rawText.contains(q, ignoreCase = true) ||
                    (it.processedText?.contains(q, ignoreCase = true) == true)
            }
        }

    override fun getByDateRange(start: Long, end: Long): Flow<List<Memory>> =
        memories.map { list -> list.filter { it.createdAt in start..end } }

    override suspend fun getAll(): List<Memory> = memories.value

    override fun observeByCategory(category: MemoryCategory): Flow<List<Memory>> =
        memories.map { list -> list.filter { it.category == category } }
}

private fun memory(
    id: String,
    title: String = "",
    parentSessionId: String? = null,
    now: Long
) = Memory(
    id = id,
    parentSessionId = parentSessionId,
    title = title,
    rawText = "$id body",
    source = MemorySource.TEXT,
    processingStatus = ProcessingStatus.DONE,
    createdAt = now,
    updatedAt = now
)
