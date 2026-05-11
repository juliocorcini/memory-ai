package com.memoryai.core.network

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.util.Log
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.core.datastore.UserSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@Singleton
class BetaCheckInManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val apiService: MemoryAiApiService,
    private val userPreferences: UserPreferences,
    private val dispatchers: AppDispatchers
) {

    suspend fun sendStartupCheckInIfDue(): Boolean = withContext(dispatchers.io) {
        val settings = userPreferences.settings.first()
        if (!settings.hasBetaTesterInfo()) return@withContext false
        sendCheckIn(settings = settings, force = false)
    }

    suspend fun saveTesterAndCheckIn(name: String, email: String): Boolean = withContext(dispatchers.io) {
        val now = System.currentTimeMillis()
        userPreferences.updateBetaTesterInfo(
            name = name,
            email = email,
            consentAtMillis = now
        )
        sendCheckIn(settings = userPreferences.settings.first(), force = true)
    }

    private suspend fun sendCheckIn(settings: UserSettings, force: Boolean): Boolean {
        val now = System.currentTimeMillis()
        if (!force && now - settings.betaCheckInLastSentAtMillis < MIN_CHECKIN_INTERVAL_MS) {
            return false
        }

        val installId = settings.betaCheckInInstallId.ifBlank {
            userPreferences.ensureBetaCheckInInstallId()
        }
        if (installId.isBlank()) {
            Log.w(TAG, "Beta check-in skipped: install_id unavailable")
            return false
        }

        val request = BetaCheckInRequest(
            installId = installId,
            name = settings.betaTesterName.trim(),
            email = settings.betaTesterEmail.trim(),
            device = BetaDeviceDto(
                manufacturer = Build.MANUFACTURER.orUnknown(),
                model = Build.MODEL.orUnknown(),
                androidSdk = Build.VERSION.SDK_INT,
                androidRelease = Build.VERSION.RELEASE.orUnknown()
            ),
            app = buildAppDto(),
            locale = Locale.getDefault().toLanguageTag(),
            timezone = TimeZone.getDefault().id,
            consentAt = settings.betaTesterConsentAtMillis
                .takeIf { it > 0L }
                ?.let { Instant.ofEpochMilli(it).toString() },
            checkedInAt = Instant.ofEpochMilli(now).toString()
        )

        return try {
            val response = apiService.betaCheckIn(request)
            userPreferences.updateBetaCheckInLastSentAt(now)
            if (!response.isSuccessful) {
                Log.w(TAG, "Beta check-in HTTP ${response.code()} at ${BetaCheckInEndpoint.PATH}")
            }
            response.isSuccessful
        } catch (e: Exception) {
            Log.w(TAG, "Beta check-in failed at ${BetaCheckInEndpoint.PATH}: ${e.javaClass.simpleName}")
            false
        }
    }

    private fun buildAppDto(): BetaAppDto {
        val packageInfo = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull()
        val versionCode = packageInfo?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                it.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                it.versionCode.toLong()
            }
        } ?: 0L

        return BetaAppDto(
            applicationId = context.packageName,
            versionName = packageInfo?.versionName ?: "unknown",
            versionCode = versionCode,
            buildType = if (context.isDebuggable()) "debug" else "release"
        )
    }

    private fun UserSettings.hasBetaTesterInfo(): Boolean =
        betaTesterName.isNotBlank() && betaTesterEmail.isNotBlank()

    private fun Context.isDebuggable(): Boolean =
        (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private fun String?.orUnknown(): String =
        this?.trim()?.takeIf { it.isNotBlank() } ?: "unknown"

    private companion object {
        private const val TAG = "BetaCheckIn"
        private const val MIN_CHECKIN_INTERVAL_MS = 24L * 60L * 60L * 1000L
    }
}
