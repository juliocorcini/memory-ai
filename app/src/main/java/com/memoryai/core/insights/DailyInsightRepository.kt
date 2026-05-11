package com.memoryai.core.insights

import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.database.dao.DailyInsightDao
import com.memoryai.core.database.entity.DailyInsightEntity
import com.memoryai.core.database.mapper.DailyInsightMapper
import com.memoryai.core.model.DailyInsight
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class DailyInsightRepository @Inject constructor(
    private val dailyInsightDao: DailyInsightDao,
    private val dispatchers: AppDispatchers
) {
    fun observeActiveInsights(now: Long): Flow<List<DailyInsight>> =
        dailyInsightDao.observeActive(now).map { entities ->
            entities.map(DailyInsightMapper::toDomain)
        }

    suspend fun getLatestBatch(): List<DailyInsight> = withContext(dispatchers.io) {
        dailyInsightDao.getLatestBatch().map(DailyInsightMapper::toDomain)
    }

    suspend fun insertBatch(insights: List<DailyInsightEntity>) = withContext(dispatchers.io) {
        if (insights.isNotEmpty()) {
            dailyInsightDao.insertAll(insights)
        }
    }

    suspend fun getLatestGeneratedAt(): Long? = withContext(dispatchers.io) {
        dailyInsightDao.getLatestGeneratedAt()
    }
}
