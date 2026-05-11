package com.memoryai.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

object BetaCheckInEndpoint {
    const val PATH = "api/beta-checkin"
}

interface MemoryAiApiService {

    @POST("api/analyze-memory")
    suspend fun analyzeMemory(
        @Body request: AnalyzeMemoryRequest
    ): Response<AnalyzeMemoryResponse>

    @POST("api/analyze-audio")
    suspend fun analyzeAudio(
        @Body request: AnalyzeAudioRequest
    ): Response<AnalyzeAudioResponse>

    @POST("api/transcribe")
    suspend fun transcribeAudio(
        @Body request: TranscribeRequest
    ): Response<TranscribeResponse>

    @POST("api/chat")
    suspend fun chat(
        @Body request: ChatRequest
    ): Response<ChatResponse>

    @POST("api/daily-insights")
    suspend fun dailyInsights(
        @Body request: DailyInsightsRequest
    ): Response<DailyInsightsResponse>

    @POST(BetaCheckInEndpoint.PATH)
    suspend fun betaCheckIn(
        @Body request: BetaCheckInRequest
    ): Response<BetaCheckInResponse>
}
