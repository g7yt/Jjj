package com.example.data.security

import android.content.Context
import com.example.data.model.ProviderId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ProviderQuotaInfo(
    val provider: ProviderId,
    val requestsToday: Int,
    val rateLimitHits: Int,
    val documentedFreeLimit: String,
    val restrictionNote: String
)

/**
 * Tracks local daily request counts and rate-limit events transparently so
 * users always see realistic quota constraints for each free-tier provider.
 */
class SessionQuotaTracker(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _quotas = MutableStateFlow(buildSnapshot())
    val quotas: StateFlow<Map<ProviderId, ProviderQuotaInfo>> = _quotas.asStateFlow()

    fun recordRequest(provider: ProviderId) {
        ensureToday()
        val key = "req_${provider.name}"
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
        _quotas.value = buildSnapshot()
    }

    fun recordRateLimit(provider: ProviderId) {
        ensureToday()
        val key = "rl_${provider.name}"
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
        _quotas.value = buildSnapshot()
    }

    fun resetToday() {
        prefs.edit().clear().putString(KEY_DATE, todayStamp()).apply()
        _quotas.value = buildSnapshot()
    }

    private fun ensureToday() {
        val today = todayStamp()
        if (prefs.getString(KEY_DATE, "") != today) {
            prefs.edit().clear().putString(KEY_DATE, today).apply()
        }
    }

    private fun buildSnapshot(): Map<ProviderId, ProviderQuotaInfo> {
        ensureToday()
        return ProviderId.entries.associateWith { provider ->
            ProviderQuotaInfo(
                provider = provider,
                requestsToday = prefs.getInt("req_${provider.name}", 0),
                rateLimitHits = prefs.getInt("rl_${provider.name}", 0),
                documentedFreeLimit = provider.documentedLimit,
                restrictionNote = provider.restrictionSummary
            )
        }
    }

    private fun todayStamp(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    companion object {
        private const val PREFS_NAME = "openforge_quota_tracker"
        private const val KEY_DATE = "quota_day"
    }
}
