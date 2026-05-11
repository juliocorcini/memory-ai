package com.memoryai.assist

import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import com.memoryai.features.capture.ui.CaptureActivity

class MemoryVoiceInteractionService : VoiceInteractionService() {

    override fun onReady() {
        super.onReady()
        setDisabledShowContext(
            VoiceInteractionSession.SHOW_WITH_ASSIST or
                VoiceInteractionSession.SHOW_WITH_SCREENSHOT
        )
    }

    override fun onLaunchVoiceAssistFromKeyguard() {
        startVoiceCapture()
    }

    override fun onPrepareToShowSession(args: Bundle, flags: Int) {
        super.onPrepareToShowSession(args, flags)
    }

    private fun startVoiceCapture() {
        val intent = Intent(this, CaptureActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            addCategory(Intent.CATEGORY_VOICE)
            putExtra(EXTRA_FROM_DIGITAL_ASSISTANT, true)
        }
        startActivity(intent)
    }

    companion object {
        const val EXTRA_FROM_DIGITAL_ASSISTANT = "com.memoryai.extra.FROM_DIGITAL_ASSISTANT"
    }
}
