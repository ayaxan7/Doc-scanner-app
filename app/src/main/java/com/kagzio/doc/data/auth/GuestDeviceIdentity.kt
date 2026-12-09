package com.kagzio.doc.data.auth

import android.content.Context
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** App-scoped trial identity; the server remains authoritative for usage. */
@Singleton
class GuestDeviceIdentity @Inject constructor(@ApplicationContext context: Context) {
    val id: String = run {
        val prefs = context.getSharedPreferences("guest_identity", Context.MODE_PRIVATE)
        val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?.takeIf { it.isNotBlank() && it != "9774d56d682e549c" }
        val fallback = if (androidId == null) {
            prefs.getString("installation_id", null) ?: UUID.randomUUID().toString().also {
                prefs.edit().putString("installation_id", it).commit()
            }
        } else androidId
        MessageDigest.getInstance("SHA-256")
            .digest("${context.packageName}:$fallback".toByteArray())
            .joinToString("") { "%02x".format(it) }
    }
}
