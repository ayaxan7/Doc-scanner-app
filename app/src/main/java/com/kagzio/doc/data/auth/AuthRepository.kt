package com.kagzio.doc.data.auth

import com.google.gson.Gson
import javax.inject.Inject

class AuthRepository @Inject constructor(
    private val api: AuthApi,
    private val gson: Gson,
    private val userStore: AuthUserStore,
) {
    suspend fun requestOtp(phone: String, signUp: Boolean): Result<OtpRequestResponse> = call {
        api.requestOtp(OtpRequest(phone, if (signUp) "signup" else "login"))
    }

    suspend fun verifyOtp(phone: String, name: String, otp: String, signUp: Boolean): Result<AuthResponse> = call {
        api.verifyOtp(OtpVerifyRequest(phone, if (signUp) "signup" else "login", otp, name.takeIf { signUp }))
    }.onSuccess { userStore.save(it.user) }

    suspend fun restoreSession(): Result<AuthResponse> = call {
        val current = api.me()
        if (current.isSuccessful) current else api.refresh().let { refreshed -> if (refreshed.isSuccessful) api.me() else refreshed }
    }.onSuccess { userStore.save(it.user) }

    private suspend fun <T> call(request: suspend () -> retrofit2.Response<T>): Result<T> = runCatching {
        val response = request()
        if (response.isSuccessful) response.body() ?: error("Empty server response")
        else {
            val message = response.errorBody()?.string()?.let { body ->
                runCatching { gson.fromJson(body, ApiErrorBody::class.java).error?.message }.getOrNull()
            }
            error(message ?: "Request failed (${response.code()})")
        }
    }
}
