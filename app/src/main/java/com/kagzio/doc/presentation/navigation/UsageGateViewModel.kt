package com.kagzio.doc.presentation.navigation

import androidx.lifecycle.ViewModel
import com.kagzio.doc.data.auth.UsageStatusResponse
import com.kagzio.doc.data.billing.BillingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@HiltViewModel
class UsageGateViewModel @Inject constructor(
    private val billingRepository: BillingRepository,
    private val userStore: com.kagzio.doc.data.auth.AuthUserStore,
) : ViewModel() {
    val user = userStore.user
    private var pendingTool: String? = null
    private val completionMutex = Mutex()

    suspend fun precheck(tool: String): Result<UsageStatusResponse> =
        billingRepository.getUsage().onSuccess { usage ->
            if (usage.allowed) pendingTool = tool
        }

    suspend fun complete(tool: String): Result<UsageStatusResponse?> = completionMutex.withLock {
        if (pendingTool != tool) return@withLock Result.success(null)
        billingRepository.consumeUsage(tool).map {
            pendingTool = null
            it
        }
    }
}
