package com.memoryai.features.capture.ui

import android.content.Context
import com.memoryai.core.common.TestAppDispatchers
import com.memoryai.core.common.TestUuidGenerator
import com.memoryai.core.datastore.UserSettings
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.core.location.LocationProvider
import com.memoryai.core.model.Memory
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.repository.MemoryRepository
import com.memoryai.core.worker.UnifiedAnalysisEnqueuer
import com.memoryai.features.capture.CaptureUiState
import com.memoryai.features.capture.data.AudioRecorder
import com.memoryai.features.capture.data.RecordingOutputFileFactory
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class CaptureViewModelTest {

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `idle to recording to saving to saved`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val temp = File.createTempFile("cap", ".m4a")
        val recorder = FakeAudioRecorder()
        val repo = FakeMemoryRepository()
        val enqueuedIds = mutableListOf<String>()
        val userPreferences = mockk<UserPreferences>(relaxed = true) {
            every { settings } returns flowOf(UserSettings(locationEnabled = false))
        }
        val locationProvider = mockk<LocationProvider>(relaxed = true)
        val appContext = mockk<Context>(relaxed = true)
        val vm = CaptureViewModel(
            context = appContext,
            audioRecorder = recorder,
            memoryRepository = repo,
            uuidGenerator = TestUuidGenerator("mem-1"),
            dispatchers = TestAppDispatchers(dispatcher),
            analysisEnqueuer = UnifiedAnalysisEnqueuer { enqueuedIds.add(it) },
            recordingOutputFileFactory = RecordingOutputFileFactory { temp },
            locationProvider = locationProvider,
            userPreferences = userPreferences,
            voicePlaceholder = "Voice note"
        )

        vm.startRecording()
        // Don't use advanceUntilIdle() here — the ticker loop uses
        // System.currentTimeMillis() so it never naturally completes.
        testScheduler.advanceTimeBy(500)
        testScheduler.runCurrent()
        assertTrue(vm.uiState.value is CaptureUiState.Recording)

        vm.stopRecording()
        // stopRecording cancels the ticker; advance enough for the
        // IO-dispatched save coroutine to run through.
        testScheduler.advanceTimeBy(500)
        testScheduler.runCurrent()

        assertTrue(vm.uiState.value is CaptureUiState.Saved)
        assertTrue(repo.memories.value.any { it.id == "mem-1" })
        assertTrue(enqueuedIds.contains("mem-1"))
    }
}

private class FakeAudioRecorder : AudioRecorder {
    override fun start(outputFile: File) {}
    override fun stop() {}
    override fun release() {}
    override fun getMaxAmplitude(): Int = 2000
}

private class FakeMemoryRepository : MemoryRepository {
    val memories = MutableStateFlow<List<Memory>>(emptyList())

    override fun observeFeed(limit: Int, offset: Int): Flow<List<Memory>> =
        memories.map { it.drop(offset).take(limit) }

    override suspend fun getById(id: String): Memory? = memories.value.find { it.id == id }

    override suspend fun insert(memory: Memory) {
        memories.value = memories.value + memory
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
