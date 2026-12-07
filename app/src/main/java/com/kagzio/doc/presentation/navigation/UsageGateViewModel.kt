package com.kagzio.doc.presentation.navigation

import androidx.lifecycle.ViewModel
import com.kagzio.doc.data.auth.UsageStatusResponse
import com.kagzio.doc.data.billing.BillingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class UsageGateViewModel @Inject constructor(
    private val billingRepository: BillingRepository,
) : ViewModel() {
    private var pendingTool: String? = null

    suspend fun precheck(tool: String): Result<UsageStatusResponse> =
        billingRepository.getUsage().onSuccess { usage ->
            if (usage.allowed) pendingTool = tool
        }

    suspend fun complete(tool: String): Result<Unit> {
        if (pendingTool != tool) return Result.success(Unit)
        return billingRepository.consumeUsage(tool).map {
            pendingTool = null
        }
    }
}
