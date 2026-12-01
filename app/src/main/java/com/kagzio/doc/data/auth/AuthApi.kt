package com.kagzio.doc.data.auth

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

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

interface AuthApi {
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
}
