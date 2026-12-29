package com.kagzio.doc.presentation.chat

import android.content.Context
import com.kagzio.doc.data.auth.AuthUserStore
import com.kagzio.doc.data.billing.BillingRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

const val FREE_CHAT_QUESTIONS_PER_SESSION = 3

interface ChatSessionQuotaStore {
    fun getUsedCount(accountKey: String, sessionInstanceId: String): Int
    fun incrementUsedCount(accountKey: String, sessionInstanceId: String): Int
    fun clearSession(accountKey: String, sessionInstanceId: String)
}

interface ChatEntitlementChecker {
    suspend fun isUnlimited(): Boolean
    fun currentAccountKey(): String
}

@Singleton
class SharedPreferencesChatSessionQuotaStore @Inject constructor(
    @ApplicationContext context: Context,
) : ChatSessionQuotaStore {
    private val prefs = context.getSharedPreferences("kagzio_chat_session_quota", Context.MODE_PRIVATE)

    private fun key(accountKey: String, sessionInstanceId: String): String =
        "$accountKey:$sessionInstanceId"

    override fun getUsedCount(accountKey: String, sessionInstanceId: String): Int =
        prefs.getInt(key(accountKey, sessionInstanceId), 0).coerceAtLeast(0)

    override fun incrementUsedCount(accountKey: String, sessionInstanceId: String): Int {
        val k = key(accountKey, sessionInstanceId)
        val next = (prefs.getInt(k, 0).coerceAtLeast(0)) + 1
        prefs.edit().putInt(k, next).apply()
        return next
    }

    override fun clearSession(accountKey: String, sessionInstanceId: String) {
        prefs.edit().remove(key(accountKey, sessionInstanceId)).apply()
    }
}

@Singleton
class BillingChatEntitlementChecker @Inject constructor(
    private val billingRepository: BillingRepository,
    private val userStore: AuthUserStore,
) : ChatEntitlementChecker {
    override fun currentAccountKey(): String =
        userStore.user.value?.id?.takeIf { it.isNotBlank() } ?: "guest"

    override suspend fun isUnlimited(): Boolean {
        val usage = billingRepository.getUsage().getOrNull() ?: return false
        return usage.unlimited || usage.premium || !usage.paywallEnabled
    }
}
