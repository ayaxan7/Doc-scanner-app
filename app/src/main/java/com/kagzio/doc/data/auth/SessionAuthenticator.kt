package com.kagzio.doc.data.auth

import com.kagzio.doc.BuildConfig
import okhttp3.Authenticator
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Refreshes the cookie session once and retries the request that received 401. */
@Singleton
class SessionAuthenticator internal constructor(
    private val cookieJar: PersistentCookieJar,
    private val userStore: AuthUserStore,
    private val baseUrl: String,
) : Authenticator {
    @Inject
    constructor(cookieJar: PersistentCookieJar, userStore: AuthUserStore) :
        this(cookieJar, userStore, BuildConfig.AUTH_BASE_URL)

    private val _sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionExpired = _sessionExpired.asSharedFlow()
    private val refreshLock = Any()

    private val refreshClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    override fun authenticate(route: Route?, response: Response): Request? = synchronized(refreshLock) {
        if (userStore.user.value == null) return null
        if (response.request.url.encodedPath.endsWith("/api/auth/refresh")) return null
        if (responseCount(response) >= 2) return null

        val refreshUrl = baseUrl.toHttpUrl()
            .newBuilder()
            .addPathSegments("api/auth/refresh")
            .build()
        val refreshRequest = Request.Builder()
            .url(refreshUrl)
            .header("X-Requested-With", "XMLHttpRequest")
            .post(ByteArray(0).toRequestBody(null))
            .build()

        val refreshed = runCatching { refreshClient.newCall(refreshRequest).execute() }
            .getOrNull()
            ?: return null

        refreshed.use {
            if (!it.isSuccessful) {
                // Only an invalid refresh session warrants signing out. A 403 can
                // be a request-policy rejection, not an expired session.
                if (it.code == 401) {
                    cookieJar.clear()
                    userStore.clear()
                    _sessionExpired.tryEmit(Unit)
                }
                return null
            }
        }
        return response.request.newBuilder().build()
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}
