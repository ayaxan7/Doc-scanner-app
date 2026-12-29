package com.kagzio.doc.data.drive

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.Scope
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.kagzio.doc.data.auth.AuthUserStore
import com.kagzio.doc.data.local.DriveAccountDao
import com.kagzio.doc.data.local.DriveAccountEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class DriveLinkException(message: String) : Exception(message)
class DriveAuthRevokedException(message: String) : Exception(message)

sealed interface DriveAuthorizationStep {
    data class Linked(val account: DriveAccountEntity) : DriveAuthorizationStep
    data class NeedsConsent(val intentSender: android.app.PendingIntent) : DriveAuthorizationStep
}

private data class GoogleUserInfoDto(
    @SerializedName("sub") val sub: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("picture") val picture: String? = null,
)

@Singleton
class GoogleDriveAuthManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val authUserStore: AuthUserStore,
    private val driveAccountDao: DriveAccountDao,
    private val tokenStore: GoogleDriveTokenStore,
) {
    private val requestedScopes = listOf(
        Scope(DRIVE_FILE_SCOPE),
        Scope(DRIVE_APP_DATA_SCOPE),
        Scope("openid"),
        Scope("email"),
        Scope("profile"),
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val gson = Gson()

    fun observeLinkedAccount(): Flow<DriveAccountEntity?> =
        authUserStore.user.flatMapLatest { user ->
            val uid = user?.id
            if (uid.isNullOrBlank()) flowOf(null) else driveAccountDao.observeAccount(uid)
        }

    suspend fun getLinkedAccount(kagzioUserId: String): DriveAccountEntity? =
        driveAccountDao.getAccount(kagzioUserId)

    /**
     * Starts Google Drive authorization using Google Identity [AuthorizationClient].
     * Requests `drive.file` for visible Kagzio files and `drive.appdata` for
     * the private synchronization index, plus the identity scopes.
     */
    suspend fun beginAuthorization(): DriveAuthorizationStep = withContext(Dispatchers.IO) {
        val kagzioUserId = authUserStore.user.value?.id
            ?: throw DriveLinkException("Please sign in to Kagzio first.")

        val authResult = awaitTask(
            Identity.getAuthorizationClient(context)
                .authorize(
                    AuthorizationRequest.builder()
                        .setRequestedScopes(requestedScopes)
                        .setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT)
                        .build(),
                ),
        )

        if (authResult.hasResolution()) {
            val pendingIntent = authResult.pendingIntent
                ?: throw DriveLinkException("Google Drive authorization consent is required.")
            return@withContext DriveAuthorizationStep.NeedsConsent(pendingIntent)
        }

        val token = authResult.accessToken
            ?: throw DriveLinkException("Google Drive permission was not granted.")

        val linked = completeLinkWithToken(kagzioUserId, token, authResult)
        DriveAuthorizationStep.Linked(linked)
    }

    suspend fun handleAuthorizationConsentResult(data: Intent?): DriveAccountEntity = withContext(Dispatchers.IO) {
        val kagzioUserId = authUserStore.user.value?.id
            ?: throw DriveLinkException("Please sign in to Kagzio first.")
        val result: AuthorizationResult = Identity.getAuthorizationClient(context)
            .getAuthorizationResultFromIntent(data)
        val token = result.accessToken
            ?: throw DriveLinkException("Google Drive permission was not granted.")
        completeLinkWithToken(kagzioUserId, token, result)
    }

    private suspend fun completeLinkWithToken(
        kagzioUserId: String,
        accessToken: String,
        authResult: AuthorizationResult,
    ): DriveAccountEntity {
        requireDriveScopes(authResult.grantedScopes)
        val userInfo = fetchUserInfo(accessToken)
        val acct = authResult.toGoogleSignInAccount()
        val googleId = userInfo?.sub?.takeIf { it.isNotBlank() }
            ?: acct?.id?.takeIf { it.isNotBlank() }
            ?: userInfo?.email?.takeIf { it.isNotBlank() }
            ?: acct?.email?.takeIf { it.isNotBlank() }
            ?: throw DriveLinkException("Could not verify Google account identity.")

        val email = userInfo?.email?.takeIf { it.isNotBlank() } ?: acct?.email.orEmpty()
        val displayName = userInfo?.name?.takeIf { it.isNotBlank() }
            ?: acct?.displayName?.takeIf { it.isNotBlank() }
            ?: email
        val photoUrl = userInfo?.picture?.takeIf { it.isNotBlank() } ?: acct?.photoUrl?.toString()

        val linked = validateAndLinkAccount(
            kagzioUserId = kagzioUserId,
            googleAccountId = googleId,
            email = email,
            displayName = displayName,
            photoUrl = photoUrl,
        )
        tokenStore.saveToken(kagzioUserId, googleId, accessToken)
        return linked
    }

    private fun fetchUserInfo(accessToken: String): GoogleUserInfoDto? = runCatching {
        val req = Request.Builder()
            .url("https://www.googleapis.com/oauth2/v3/userinfo")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            gson.fromJson(resp.body?.string().orEmpty(), GoogleUserInfoDto::class.java)
        }
    }.getOrNull()

    /**
     * Enforces: one Kagzio phone account can link to only ONE Google account.
     * Reopening the same Google account reuses the existing link.
     * Attempting a different Google account throws [DriveLinkException].
     */
    internal suspend fun validateAndLinkAccount(
        kagzioUserId: String,
        googleAccountId: String,
        email: String,
        displayName: String,
        photoUrl: String?,
    ): DriveAccountEntity {
        val existing = driveAccountDao.getAccount(kagzioUserId)
        if (existing != null) {
            if (existing.googleAccountId != googleAccountId) {
                throw DriveLinkException(
                    "This Kagzio account is already linked to another Google account (${existing.email}).",
                )
            }
            val updated = existing.copy(
                email = email.ifBlank { existing.email },
                displayName = displayName.ifBlank { existing.displayName },
                photoUrl = photoUrl ?: existing.photoUrl,
                syncError = null,
            )
            driveAccountDao.upsert(updated)
            return updated
        }

        val created = DriveAccountEntity(
            kagzioUserId = kagzioUserId,
            googleAccountId = googleAccountId,
            email = email,
            displayName = displayName,
            photoUrl = photoUrl,
            linkedAt = System.currentTimeMillis(),
        )
        driveAccountDao.upsert(created)
        return created
    }

    suspend fun getValidAccessToken(kagzioUserId: String): String = withContext(Dispatchers.IO) {
        val account = driveAccountDao.getAccount(kagzioUserId)
            ?: throw DriveAuthRevokedException("Google Drive is not connected.")

        tokenStore.getTokenIfFresh(kagzioUserId, account.googleAccountId)?.let { return@withContext it }

        val authResult = runCatching {
            awaitTask(
                Identity.getAuthorizationClient(context)
                    .authorize(
                        backgroundAuthorizationRequest(account.email),
                    ),
            )
        }.getOrNull()

        if (authResult != null) {
            if (authResult.hasResolution()) {
                val msg = "Google Drive needs permission to sync. Reconnect your linked Google account and allow both Drive permissions."
                driveAccountDao.updateSyncError(kagzioUserId, msg)
                throw DriveAuthRevokedException(msg)
            }
            val token = authResult.accessToken
            if (!token.isNullOrBlank()) {
                requireDriveScopes(authResult.grantedScopes)
                tokenStore.saveToken(kagzioUserId, account.googleAccountId, token)
                return@withContext token
            }
        }

        fetchAndStoreTokenViaAuthUtil(kagzioUserId, account.googleAccountId, account.email)
    }

    internal fun backgroundAuthorizationRequest(email: String): AuthorizationRequest {
        if (email.isBlank()) throw DriveLinkException("Reconnect Google Drive to verify your linked account.")
        return AuthorizationRequest.builder()
            .setAccount(Account(email, "com.google"))
            .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE), Scope(DRIVE_APP_DATA_SCOPE)))
            .build()
    }

    internal fun requireDriveScopes(grantedScopes: List<String>) {
        if (!grantedScopes.containsAll(listOf(DRIVE_FILE_SCOPE, DRIVE_APP_DATA_SCOPE))) {
            throw DriveLinkException("Allow both Google Drive permissions to enable sync, then try again.")
        }
    }

    suspend fun invalidateToken(kagzioUserId: String) {
        val account = driveAccountDao.getAccount(kagzioUserId) ?: return
        val old = tokenStore.getStoredToken(kagzioUserId, account.googleAccountId)
        tokenStore.clearToken(kagzioUserId, account.googleAccountId)
        if (!old.isNullOrBlank()) {
            runCatching {
                withTimeoutOrNull(2500L) {
                    awaitTask(
                        Identity.getAuthorizationClient(context)
                            .clearToken(ClearTokenRequest.builder().setToken(old).build()),
                    )
                }
            }
            runCatching { GoogleAuthUtil.clearToken(context, old) }
        }
    }

    suspend fun disconnect(kagzioUserId: String): String? = withContext(Dispatchers.IO) {
        val account = driveAccountDao.getAccount(kagzioUserId)
        val googleId = account?.googleAccountId
        invalidateToken(kagzioUserId)
        if (account != null && account.email.isNotBlank()) {
            runCatching {
                withTimeoutOrNull(2500L) {
                    awaitTask(
                        Identity.getAuthorizationClient(context)
                            .revokeAccess(
                                RevokeAccessRequest.builder()
                                    .setAccount(Account(account.email, "com.google"))
                                    .setScopes(requestedScopes)
                                    .build(),
                            ),
                    )
                }
            }
        }
        driveAccountDao.deleteAccount(kagzioUserId)
        googleId
    }

    private suspend fun fetchAndStoreTokenViaAuthUtil(
        kagzioUserId: String,
        googleId: String,
        email: String,
    ): String {
        if (email.isBlank()) {
            val msg = "Google Drive authorization is missing. Please reconnect your linked Google account."
            driveAccountDao.updateSyncError(kagzioUserId, msg)
            return throwRevoked(msg)
        }
        return try {
            val token = GoogleAuthUtil.getToken(
                context,
                Account(email, "com.google"),
                "oauth2:$DRIVE_FILE_SCOPE $DRIVE_APP_DATA_SCOPE",
            )
            tokenStore.saveToken(kagzioUserId, googleId, token)
            token
        } catch (e: UserRecoverableAuthException) {
            val msg = "Google Drive authorization was revoked. Please re-authorize your linked Google account."
            throw DriveAuthRevokedException(msg)
        } catch (e: Exception) {
            val msg = e.message ?: "Unable to obtain Google Drive authorization."
            throw DriveAuthRevokedException(msg)
        }
    }

    private fun throwRevoked(msg: String): Nothing = throw DriveAuthRevokedException(msg)

    private suspend fun <T> awaitTask(task: com.google.android.gms.tasks.Task<T>): T =
        suspendCancellableCoroutine { cont ->
            task.addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }.addOnFailureListener { err ->
                if (cont.isActive) cont.resumeWithException(err)
            }.addOnCanceledListener {
                cont.cancel()
            }
        }

    companion object {
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        const val DRIVE_APP_DATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    }
}
