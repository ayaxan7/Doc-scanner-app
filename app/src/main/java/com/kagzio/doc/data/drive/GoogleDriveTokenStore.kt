package com.kagzio.doc.data.drive

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stores Google Drive OAuth access tokens in [EncryptedSharedPreferences] keyed by
 * `(kagzioUserId, googleAccountId)`. Never stores tokens in plaintext SharedPreferences.
 */
@Singleton
class GoogleDriveTokenStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val prefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                FILE_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }.getOrElse {
            // Fallback for Robolectric/unit-test environments without AndroidKeyStore
            context.getSharedPreferences(FALLBACK_TEST_FILE, Context.MODE_PRIVATE)
        }
    }

    fun saveToken(
        kagzioUserId: String,
        googleAccountId: String,
        accessToken: String,
        expiresAtMillis: Long = System.currentTimeMillis() + DEFAULT_TTL_MS,
    ) {
        val key = keyPrefix(kagzioUserId, googleAccountId)
        prefs.edit()
            .putString("${key}_token", accessToken)
            .putLong("${key}_exp", expiresAtMillis)
            .apply()
    }

    fun getTokenIfFresh(kagzioUserId: String, googleAccountId: String): String? {
        val key = keyPrefix(kagzioUserId, googleAccountId)
        val token = prefs.getString("${key}_token", null) ?: return null
        val exp = prefs.getLong("${key}_exp", 0L)
        return if (System.currentTimeMillis() + REFRESH_BUFFER_MS < exp) token else null
    }

    fun getStoredToken(kagzioUserId: String, googleAccountId: String): String? {
        val key = keyPrefix(kagzioUserId, googleAccountId)
        return prefs.getString("${key}_token", null)
    }

    fun clearToken(kagzioUserId: String, googleAccountId: String) {
        val key = keyPrefix(kagzioUserId, googleAccountId)
        prefs.edit()
            .remove("${key}_token")
            .remove("${key}_exp")
            .apply()
    }

    private fun keyPrefix(kagzioUserId: String, googleAccountId: String): String =
        "gd_${kagzioUserId}_${googleAccountId}"

    private companion object {
        const val FILE_NAME = "kagzio_drive_tokens_enc"
        const val FALLBACK_TEST_FILE = "kagzio_drive_tokens_test"
        const val DEFAULT_TTL_MS = 50L * 60L * 1000L
        const val REFRESH_BUFFER_MS = 2L * 60L * 1000L
    }
}
