package com.memoryai.features.capture

sealed interface CaptureUiState {
    data object Idle : CaptureUiState
    data class Recording(val durationMs: Long, val amplitudeRms: Float) : CaptureUiState
    data object Saving : CaptureUiState
    data object Saved : CaptureUiState
    data class Error(val message: String) : CaptureUiState
}
