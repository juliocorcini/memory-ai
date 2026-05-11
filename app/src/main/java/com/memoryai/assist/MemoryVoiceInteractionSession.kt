package com.memoryai.assist

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import com.memoryai.features.capture.ui.CaptureActivity

class MemoryVoiceInteractionSession(
    context: Context
) : VoiceInteractionSession(context) {

    override fun onCreateContentView(): View {
        return FrameLayout(context)
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val intent = Intent(context, CaptureActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            addCategory(Intent.CATEGORY_VOICE)
            putExtra(MemoryVoiceInteractionService.EXTRA_FROM_DIGITAL_ASSISTANT, true)
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch voice capture from assistant session", e)
        }
        finish()
    }

    private companion object {
        const val TAG = "MemoryVoiceSession"
    }
}
