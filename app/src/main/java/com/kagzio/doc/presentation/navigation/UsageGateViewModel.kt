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
    @param:dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    sessionAuthenticator: com.kagzio.doc.data.auth.SessionAuthenticator,
) : ViewModel() {
    val user = userStore.user
    val sessionExpired = sessionAuthenticator.sessionExpired
    private var pendingTool: String? = null
    private var operationId: String = ""
    private var operationOwner: String? = null
    private val completionMutex = Mutex()

    fun hasPending(tool: String): Boolean = pendingTool == tool

    suspend fun precheck(tool: String): Result<UsageStatusResponse> =
        billingRepository.getUsage(tool).onSuccess { usage ->
            if (usage.allowed) {
                pendingTool = tool
                operationId = java.util.UUID.randomUUID().toString()
                operationOwner = userStore.user.value?.id
            }
        }

    suspend fun complete(
        tool: String,
        bytesProcessed: Long,
        consume: Boolean = true,
    ): Result<UsageStatusResponse?> = completionMutex.withLock {
        if (pendingTool != tool) return@withLock Result.success(null)
        operationOwner?.let { owner ->
            // Persist before returning to the UI; retries retain the same operation ID.
            try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.kagzio.doc.data.worker.JobStatsScheduler.enqueue(context, owner, operationId, tool, bytesProcessed.coerceAtLeast(0)).result.get()
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                return@withLock Result.failure(error)
            }
        }
        if (!consume) {
            pendingTool = null
            return@withLock Result.success(null)
        }
        billingRepository.consumeUsage(tool).map {
            pendingTool = null
            it
        }
    }

    suspend fun recordToolCompletionStats(tool: String, bytesProcessed: Long) {
        val owner = userStore.user.value?.id ?: return
        val opId = java.util.UUID.randomUUID().toString()
        runCatching {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.kagzio.doc.data.worker.JobStatsScheduler.enqueue(
                    context,
                    owner,
                    opId,
                    tool,
                    bytesProcessed.coerceAtLeast(0),
                ).result.get()
            }
        }
    }
}
