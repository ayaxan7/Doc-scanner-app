package com.kagzio.doc.data.time

import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.domain.time.CloudTimeProvider
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Fetches authoritative cloud UTC time from Firebase / Google servers via HTTP Date header,
 * falling back to device clock only when offline or unreachable.
 */
@Singleton
class FirebaseCloudTimeProvider @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val dispatchers: AppDispatchers,
) : CloudTimeProvider {

    override suspend fun nowMillis(): Long = withContext(dispatchers.io) {
        fetchFirebaseServerTimeMillis() ?: System.currentTimeMillis()
    }

    private fun fetchFirebaseServerTimeMillis(): Long? = runCatching {
        val request = Request.Builder()
            .url(FIREBASE_TIME_ENDPOINT)
            .head()
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            val dateHeader = response.header("Date") ?: return@use null
            parseHttpDateMillis(dateHeader)
        }
    }.getOrNull()

    private fun parseHttpDateMillis(header: String): Long? {
        val format = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("GMT")
        }
        return runCatching { format.parse(header)?.time }.getOrNull()
    }

    private companion object {
        const val FIREBASE_TIME_ENDPOINT = "https://firebase.googleapis.com"
    }
}
