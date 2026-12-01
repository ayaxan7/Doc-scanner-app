package com.kagzio.doc.data.auth

import com.google.gson.Gson
import java.io.IOException
import javax.inject.Inject

class AuthRepository @Inject constructor(
    private val api: AuthApi,
    private val gson: Gson,
    private val userStore: AuthUserStore,
    private val cookieJar: PersistentCookieJar,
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

    suspend fun signOut() {
        runCatching { api.logout() }
        cookieJar.clear()
        userStore.clear()
    }

    private suspend fun <T> call(request: suspend () -> retrofit2.Response<T>): Result<T> = runCatching {
        try {
            val response = request()
            if (response.isSuccessful) {
                response.body() ?: throw AuthRequestException("We couldn't complete that request. Please try again.")
            } else {
                val code = response.errorBody()?.string()?.let { body ->
                    runCatching { gson.fromJson(body, ApiErrorBody::class.java).error?.code }.getOrNull()
                }
                throw AuthRequestException(userMessage(code, response.code()))
            }
        } catch (_: IOException) {
            throw AuthRequestException("We couldn't connect right now. Check your internet connection and try again.")
        } catch (error: AuthRequestException) {
            throw error
        } catch (_: Exception) {
            throw AuthRequestException("Something went wrong on our end. Please try again.")
        }
    }

    private fun userMessage(errorCode: String?, statusCode: Int): String = when (errorCode) {
        "OTP_INVALID" -> "That OTP is incorrect. Please try again."
        "OTP_EXPIRED" -> "That OTP has expired. Request a new one."
        "OTP_MAX_ATTEMPTS", "OTP_SEND_LIMIT", "RATE_LIMITED" -> "Too many attempts. Please wait a moment and try again."
        "OTP_COOLDOWN" -> "Please wait a moment before requesting another OTP."
        "ACCOUNT_NOT_FOUND" -> "We couldn't find an account for this number. Please sign up."
        "VALIDATION_ERROR" -> "Please check the details you entered and try again."
        else -> when (statusCode) {
            429 -> "Too many attempts. Please wait a moment and try again."
            in 500..599 -> "Something went wrong on our end. Please try again."
            else -> "We couldn't complete that request. Please try again."
        }
    }

    private class AuthRequestException(message: String) : Exception(message)
}
