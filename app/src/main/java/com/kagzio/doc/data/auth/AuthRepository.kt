package com.kagzio.doc.data.auth

import android.util.Log
import androidx.room.withTransaction
import com.google.gson.Gson
import com.kagzio.doc.BuildConfig
import java.io.IOException
import javax.inject.Inject

class AuthRepository @Inject constructor(
    private val api: AuthApi,
    private val gson: Gson,
    private val userStore: AuthUserStore,
    private val cookieJar: PersistentCookieJar,
    private val database: com.kagzio.doc.data.local.ScanDatabase,
    private val settings: com.kagzio.doc.data.local.SettingsPreferences,
    @param:dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
) {
    suspend fun requestOtp(phone: String, signUp: Boolean): Result<OtpRequestResponse> = call {
        api.requestOtp(OtpRequest(phone, if (signUp) "signup" else "login"))
    }

    suspend fun verifyOtp(phone: String, name: String, otp: String, signUp: Boolean): Result<AuthResponse> = call {
        api.verifyOtp(OtpVerifyRequest(phone, if (signUp) "signup" else "login", otp, name.takeIf { signUp }))
    }.mapCatching { response -> adoptGuestData(response); response }

    suspend fun restoreSession(): Result<AuthResponse> = call {
        val current = api.me()
        if (current.isSuccessful) current else api.refresh().let { refreshed ->
            if (refreshed.isSuccessful) api.me() else {
                if (refreshed.code() == 401) {
                    cookieJar.clear()
                    userStore.clear()
                    com.kagzio.doc.data.worker.CloudSyncScheduler.disable(context)
                }
                refreshed
            }
        }
    }.onSuccess(::saveUserSafely)

    suspend fun signOut() {
        com.kagzio.doc.data.worker.CloudSyncScheduler.disable(context)
        settings.setCloudSyncEnabled(false)
        com.kagzio.doc.presentation.document.components.SavedSignaturesStore(context).clearAll()
        runCatching { api.logout() }
        cookieJar.clear()
        userStore.clear()
    }

    private suspend fun adoptGuestData(response: AuthResponse) {
        database.withTransaction {
            database.documentDao().adoptLegacyDocuments(response.user.id)
            database.folderDao().adoptLegacyFolders(response.user.id)
            database.trashDao().adoptLegacyTrash(response.user.id)
            database.syncTombstoneDao().adoptLegacy(response.user.id)
            database.drivePendingOpDao().adoptLegacy(response.user.id)
        }
        userStore.save(response.user)
        val linkedAccount = database.driveAccountDao().getAccount(response.user.id)
        if (linkedAccount != null) {
            settings.setCloudSyncEnabled(true)
            com.kagzio.doc.data.worker.CloudSyncScheduler.enable(context, response.user.id, linkedAccount.googleAccountId)
        } else {
            settings.setCloudSyncEnabled(false)
        }
    }

    private suspend fun <T> call(request: suspend () -> retrofit2.Response<T>): Result<T> = runCatching {
        try {
            val response = request()
            if (response.isSuccessful) {
                val body = response.body()
                    ?: throw AuthRequestException("We couldn't complete that request. Please try again.")
                logResponse(response, gson.toJson(body))
                body
            } else {
                val code = response.errorBody()?.string()?.let { body ->
                    logResponse(response, body)
                    runCatching { gson.fromJson(body, ApiErrorBody::class.java).error?.code }.getOrNull()
                }
                throw AuthRequestException(userMessage(code, response.code()), response.headers()["Retry-After"]?.toIntOrNull())
            }
        } catch (_: IOException) {
            throw AuthRequestException("We couldn't connect right now. Check your internet connection and try again.")
        } catch (error: AuthRequestException) {
            throw error
        } catch (_: Exception) {
            throw AuthRequestException("Something went wrong on our end. Please try again.")
        }
    }

    private fun logResponse(response: retrofit2.Response<*>, body: String) {
        if (BuildConfig.LOG_AUTH_RESPONSES) {
            Log.d("KagzioAuth", "${response.raw().request.method} ${response.raw().request.url.encodedPath} ${response.code()} response=$body")
        }
    }

    private fun saveUserSafely(response: AuthResponse) {
        runCatching { userStore.save(response.user) }
            .onFailure { Log.e("KagzioAuth", "Could not persist authenticated user", it) }
    }

    private fun userMessage(errorCode: String?, statusCode: Int): String = when (errorCode) {
        "OTP_INVALID" -> "That OTP is incorrect. Please try again."
        "OTP_EXPIRED" -> "That OTP has expired. Request a new one."
        "OTP_MAX_ATTEMPTS", "OTP_SEND_LIMIT", "RATE_LIMITED" -> "Too many attempts. Please wait a moment and try again."
        "OTP_COOLDOWN" -> "Please wait a moment before requesting another OTP."
        "ACCOUNT_NOT_FOUND" -> "We couldn't find an account for this number. Please sign up."
        "ACCOUNT_EXISTS" -> "An account already exists with this mobile number. Please select Sign-In to continue."
        "VALIDATION_ERROR" -> "Please check the details you entered and try again."
        else -> when (statusCode) {
            429 -> "Too many attempts. Please wait a moment and try again."
            in 500..599 -> "Something went wrong on our end. Please try again."
            else -> "We couldn't complete that request. Please try again."
        }
    }

    class AuthRequestException(message: String, val retryAfterSec: Int? = null) : Exception(message)
}
