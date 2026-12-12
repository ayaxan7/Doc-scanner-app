package com.kagzio.doc.data.billing

import com.google.gson.Gson
import com.kagzio.doc.data.auth.ApiErrorBody
import com.kagzio.doc.data.auth.AuthApi
import com.kagzio.doc.data.auth.BillingMeResponse
import com.kagzio.doc.data.auth.BillingOrder
import com.kagzio.doc.data.auth.BillingPlansResponse
import com.kagzio.doc.data.auth.ConsumeUsageRequest
import com.kagzio.doc.data.auth.CreateOrderRequest
import com.kagzio.doc.data.auth.UsageStatusResponse
import com.kagzio.doc.data.auth.VerifyPaymentRequest
import com.kagzio.doc.data.auth.VerifyPaymentResponse
import java.io.IOException
import javax.inject.Inject

class BillingRepository @Inject constructor(
    private val api: AuthApi,
    private val gson: Gson,
) {
    suspend fun getPlans(): Result<BillingPlansResponse> = call { api.billingPlans() }.mapCatching { response ->
        require(!response.plans.isNullOrEmpty() && response.plans.all {
            !it.id.isNullOrBlank() && !it.label.isNullOrBlank() && it.amount > 0 && it.days > 0
        }) { "Subscription plans are unavailable. Please try again later." }
        response
    }
    suspend fun getSubscription(): Result<BillingMeResponse> = call { api.billingMe() }
    suspend fun getUsage(tool: String? = null): Result<UsageStatusResponse> = call { api.usageStatus(tool) }
    suspend fun consumeUsage(tool: String): Result<UsageStatusResponse> =
        call { api.consumeUsage(ConsumeUsageRequest(tool)) }
    suspend fun createOrder(plan: String): Result<BillingOrder> = call {
        val isPlanId = runCatching { java.util.UUID.fromString(plan) }.isSuccess
        api.createBillingOrder(if (isPlanId) CreateOrderRequest(planId = plan) else CreateOrderRequest(plan = plan))
    }
    suspend fun verifyPayment(orderId: String, paymentId: String, signature: String): Result<VerifyPaymentResponse> =
        call { api.verifyBillingPayment(VerifyPaymentRequest(orderId, paymentId, signature)) }

    private suspend fun <T> call(request: suspend () -> retrofit2.Response<T>): Result<T> = runCatching {
        try {
            val response = request()
            if (response.isSuccessful) {
                response.body() ?: throw BillingException("Something went wrong on our end. Please try again.")
            } else {
                val message = response.errorBody()?.string()?.let { body ->
                    runCatching { gson.fromJson(body, ApiErrorBody::class.java).error?.message }.getOrNull()
                }
                throw BillingException(message ?: friendlyMessage(response.code()))
            }
        } catch (error: BillingException) {
            throw error
        } catch (_: IOException) {
            throw BillingException("We couldn't connect right now. Check your internet connection and try again.")
        } catch (_: Exception) {
            throw BillingException("Something went wrong on our end. Please try again.")
        }
    }

    private fun friendlyMessage(code: Int): String = when {
        code == 401 -> "Please sign in again to continue."
        code == 503 -> "Payments are unavailable right now. Please try again later."
        code in 500..599 -> "Something went wrong on our end. Please try again."
        else -> "We couldn't complete that request. Please try again."
    }

    class BillingException(message: String) : Exception(message)
}
