package com.kagzio.doc.data.auth

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

data class OtpRequest(val phone: String, val purpose: String)
data class OtpVerifyRequest(val phone: String, val purpose: String, val otp: String, val name: String? = null)
data class OtpRequestResponse(val message: String, val ttlSec: Int, val cooldownSec: Int)
data class AuthUser(val id: String, val name: String, val phone: String)
data class AuthResponse(val user: AuthUser)
data class ApiErrorBody(val error: ApiError? = null)
data class ApiError(val code: String? = null, val message: String? = null)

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
