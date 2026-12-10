package com.kagzio.doc.data.worker

import android.content.Context
import androidx.work.*
import com.kagzio.doc.data.auth.*
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface JobStatsEntryPoint {
    fun api(): AuthApi
    fun users(): AuthUserStore
}

class JobStatsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, JobStatsEntryPoint::class.java)
        val owner = inputData.getString("owner") ?: return Result.failure()
        if (deps.users().user.value?.id != owner) {
            android.util.Log.i("JobStats", "Completion report deferred: original account is not signed in")
            return Result.retry()
        }
        return try {
            android.util.Log.i("JobStats", "Sending completion report; attempt=$runAttemptCount")
            val response = deps.api().reportJobCompletion(JobCompletionRequest(
                inputData.getString("operation")!!, inputData.getString("tool")!!,
                inputData.getLong("bytes", 0), owner))
            response.body()?.close()
            response.errorBody()?.close()
            android.util.Log.i("JobStats", "Completion report HTTP ${response.code()}")
            when {
                response.isSuccessful -> Result.success()
                response.code() == 400 || response.code() == 409 -> Result.failure()
                else -> Result.retry()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("JobStats", "Completion report failed; will retry", e)
            Result.retry()
        }
    }
}

object JobStatsScheduler {
    fun enqueue(context: Context, owner: String, operation: String, tool: String, bytes: Long): androidx.work.Operation =
        WorkManager.getInstance(context).enqueueUniqueWork("job-stats-$operation", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<JobStatsWorker>()
                .setInputData(workDataOf("owner" to owner, "operation" to operation, "tool" to tool, "bytes" to bytes))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build())
}
