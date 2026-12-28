package com.kagzio.doc.data.auth

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.PUT
import retrofit2.http.DELETE
import retrofit2.http.Path
import retrofit2.http.Streaming
import okhttp3.ResponseBody
import okhttp3.MultipartBody
import okhttp3.RequestBody
import com.google.gson.JsonObject
import retrofit2.http.Multipart
import retrofit2.http.Part

data class OtpRequest(
    @SerializedName("phone") val phone: String,
    @SerializedName("purpose") val purpose: String,
)
data class OtpVerifyRequest(
    @SerializedName("phone") val phone: String,
    @SerializedName("purpose") val purpose: String,
    @SerializedName("otp") val otp: String,
    @SerializedName("name") val name: String? = null,
)
data class OtpRequestResponse(
    @SerializedName("message") val message: String,
    @SerializedName("ttlSec") val ttlSec: Int,
    @SerializedName("cooldownSec") val cooldownSec: Int,
)
data class AuthUser(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("phone") val phone: String,
)
data class AuthResponse(@SerializedName("user") val user: AuthUser)
data class ApiErrorBody(@SerializedName("error") val error: ApiError? = null)
data class ApiError(
    @SerializedName("code") val code: String? = null,
    @SerializedName("message") val message: String? = null,
)

data class BillingPlan(
    @SerializedName("id") val id: String,
    @SerializedName(value = "name", alternate = ["label"]) val label: String,
    @SerializedName(value = "price", alternate = ["amount"]) val amount: Long,
    @SerializedName(value = "durationDays", alternate = ["days"]) val days: Int,
    @SerializedName("billingCycle") val billingCycle: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("features") val features: List<String>? = null,
    @SerializedName("allTools") val allTools: Boolean? = null,
    @SerializedName("tools") val tools: List<String>? = null,
    @SerializedName("dailyJobs") val dailyJobs: Int? = null,
    @SerializedName("dailyMinutes") val dailyMinutes: Int? = null,
)

data class BillingPlansResponse(
    @SerializedName("configured") val configured: Boolean,
    @SerializedName("currency") val currency: String,
    @SerializedName("plans") val plans: List<BillingPlan>,
)

data class BillingMeResponse(
    @SerializedName("premium") val premium: Boolean,
    @SerializedName("plan") val plan: String? = null,
    @SerializedName("currentPeriodEnd") val currentPeriodEnd: String? = null,
)

data class CreateOrderRequest(
    @SerializedName("plan") val plan: String? = null,
    @SerializedName("planId") val planId: String? = null,
)

data class BillingOrder(
    @SerializedName("orderId") val orderId: String,
    @SerializedName("amount") val amount: Long,
    @SerializedName("currency") val currency: String,
    @SerializedName("keyId") val keyId: String,
    @SerializedName(value = "planId", alternate = ["plan"]) val plan: String,
    @SerializedName("description") val description: String,
)

data class VerifyPaymentRequest(
    @SerializedName("razorpay_order_id") val orderId: String,
    @SerializedName("razorpay_payment_id") val paymentId: String,
    @SerializedName("razorpay_signature") val signature: String,
)

data class VerifyPaymentResponse(
    @SerializedName("ok") val ok: Boolean,
    @SerializedName("plan") val plan: String? = null,
    @SerializedName("premium") val premium: Boolean = false,
    @SerializedName("planId") val planId: String? = null,
    @SerializedName("planName") val planName: String? = null,
)

data class PlanUsage(
    @SerializedName("name") val name: String? = null,
    @SerializedName("limitType") val limitType: String? = null,
    @SerializedName("resetsAt") val resetsAt: String? = null,
    @SerializedName("dailyJobs") val dailyJobs: Int? = null,
    @SerializedName("dailyMinutes") val dailyMinutes: Int? = null,
    @SerializedName("jobsLeft") val jobsLeft: Int? = null,
    @SerializedName("timeLeftSec") val timeLeftSec: Int? = null,
)

data class UsageStatusResponse(
    @SerializedName("paywallEnabled") val paywallEnabled: Boolean,
    @SerializedName("allowed") val allowed: Boolean,
    @SerializedName("unlimited") val unlimited: Boolean,
    @SerializedName("premium") val premium: Boolean = false,
    @SerializedName("tier") val tier: String,
    @SerializedName("used") val used: Int? = null,
    @SerializedName("remaining") val remaining: Int? = null,
    @SerializedName("limit") val limit: Int? = null,
    @SerializedName("window") val window: String? = null,
    @SerializedName("reason") val reason: String? = null,
    @SerializedName("toolNotIncluded") val toolNotIncluded: Boolean = false,
    @SerializedName("plan") val plan: PlanUsage? = null,
    @SerializedName("plans") val plans: List<PlanUsage>? = null,
)

data class ConsumeUsageRequest(@SerializedName("tool") val tool: String)

data class JobCompletionRequest(
    @SerializedName("operationId") val operationId: String,
    @SerializedName("tool") val tool: String,
    @SerializedName("bytesProcessed") val bytesProcessed: Long,
    @SerializedName("expectedUserId") val expectedUserId: String,
)

interface AuthApi {
    @Multipart
    @POST("api/jobs/ocr")
    suspend fun submitOcr(
        @Part file: MultipartBody.Part,
        @Part("options") options: RequestBody,
    ): Response<JsonObject>

    @Multipart
    @POST("api/jobs/ai-signature")
    suspend fun submitAiSignature(
        @Part files: List<MultipartBody.Part>,
        @Part("options") options: RequestBody,
    ): Response<JsonObject>

    @GET("api/jobs/{id}")
    suspend fun getJob(
        @Path("id") id: String,
        @retrofit2.http.Query("wait") wait: Int? = null,
    ): Response<JsonObject>

    @Streaming
    @GET("api/jobs/{id}/files/{fileId}")
    suspend fun downloadJobFile(@Path("id") id: String, @Path("fileId") fileId: String): Response<ResponseBody>

    @GET("api/config/ocr-languages")
    suspend fun ocrLanguages(): Response<JsonObject>

    @POST("api/auth/otp/request")
    suspend fun requestOtp(@Body request: OtpRequest): Response<OtpRequestResponse>

    @POST("api/auth/otp/verify")
    suspend fun verifyOtp(@Body request: OtpVerifyRequest): Response<AuthResponse>

    @POST("api/auth/refresh")
    suspend fun refresh(): Response<AuthResponse>

    @POST("api/auth/logout")
    suspend fun logout(): Response<Unit>

    @GET("api/auth/me")
    suspend fun me(): Response<AuthResponse>

    @GET("api/billing/plans")
    suspend fun billingPlans(): Response<BillingPlansResponse>

    @GET("api/billing/me")
    suspend fun billingMe(): Response<BillingMeResponse>

    @POST("api/billing/orders")
    suspend fun createBillingOrder(@Body request: CreateOrderRequest): Response<BillingOrder>

    @POST("api/billing/verify")
    suspend fun verifyBillingPayment(@Body request: VerifyPaymentRequest): Response<VerifyPaymentResponse>

    @GET("api/usage")
    suspend fun usageStatus(@Query("tool") tool: String? = null): Response<UsageStatusResponse>

    @POST("api/usage/consume")
    suspend fun consumeUsage(@Body request: ConsumeUsageRequest): Response<UsageStatusResponse>

    @POST("api/usage/completed")
    suspend fun reportJobCompletion(@Body request: JobCompletionRequest): Response<okhttp3.ResponseBody>
}
