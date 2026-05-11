package com.memoryai.core.system

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.memoryai.core.model.AiProcessingMode
import com.memoryai.core.model.AiTaskType
import com.memoryai.core.model.MemoryCategory
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppStateMonitor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val appLifecycleState: AppLifecycleState
        get() {
            return try {
                val lifecycle = ProcessLifecycleOwner.get().lifecycle
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
                    AppLifecycleState.FOREGROUND
                else
                    AppLifecycleState.BACKGROUND
            } catch (_: Exception) {
                AppLifecycleState.BACKGROUND
            }
        }

    val networkState: NetworkState
        get() {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
                as ConnectivityManager
            val network = cm.activeNetwork ?: return NetworkState.OFFLINE
            val caps = cm.getNetworkCapabilities(network) ?: return NetworkState.OFFLINE
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
                return NetworkState.OFFLINE
            return if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
                NetworkState.ONLINE
            else
                NetworkState.METERED
        }

    val batteryState: BatteryState
        get() {
            val intent = context.registerReceiver(
                null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            ) ?: return BatteryState.NORMAL
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL
            if (isCharging) return BatteryState.CHARGING
            val pct = if (scale > 0) (level * 100 / scale) else 50
            return if (pct <= 15) BatteryState.LOW else BatteryState.NORMAL
        }

    fun buildContext(
        userMode: AiProcessingMode,
        isGemmaReady: Boolean,
        isWhisperReady: Boolean,
        isCloudEnabled: Boolean,
        memoryCategory: MemoryCategory?,
        taskType: AiTaskType,
        textLength: Int,
        isUserWaiting: Boolean
    ): AiExecutionContext {
        return AiExecutionContext(
            appState = appLifecycleState,
            networkState = networkState,
            batteryState = batteryState,
            isGemmaReady = isGemmaReady,
            isWhisperReady = isWhisperReady,
            isCloudEnabled = isCloudEnabled,
            userMode = userMode,
            memoryCategory = memoryCategory,
            taskType = taskType,
            textLength = textLength,
            isUserWaiting = isUserWaiting,
        )
    }
}
