package com.kagzio.doc.data.auth

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import com.google.gson.Gson
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import javax.inject.Inject
import javax.inject.Singleton
import androidx.core.content.edit

@Singleton
class PersistentCookieJar @Inject constructor(@ApplicationContext context: Context) : CookieJar {
    private val prefs = context.getSharedPreferences("auth_cookies", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val lock = Any()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) = synchronized(lock) {
        val current = load().associateBy { it.name }.toMutableMap()
        cookies.forEach { cookie ->
            if (cookie.expiresAt <= System.currentTimeMillis()) current.remove(cookie.name)
            else current[cookie.name] = StoredCookie.from(cookie)
        }
        save(current.values.toList())
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(lock) {
        val now = System.currentTimeMillis()
        val valid = load().filter { it.expiresAt > now }
        save(valid)
        valid.mapNotNull { it.toCookie() }.filter { it.matches(url) }
    }

    fun clear() = synchronized(lock) {
        prefs.edit { remove("cookies") }
    }

    private fun load(): List<StoredCookie> = prefs.getString("cookies", null)?.let {
        gson.fromJson(it, Array<StoredCookie>::class.java).toList()
    }.orEmpty()

    private fun save(cookies: List<StoredCookie>) {
        prefs.edit { putString("cookies", gson.toJson(cookies)) }
    }

    private data class StoredCookie(
        val name: String, val value: String, val domain: String, val path: String,
        val expiresAt: Long, val secure: Boolean, val httpOnly: Boolean,
    ) {
        fun toCookie(): Cookie? = runCatching {
            Cookie.Builder().name(name).value(value).domain(domain).path(path).expiresAt(expiresAt)
                .apply { if (secure) secure(); if (httpOnly) httpOnly() }.build()
        }.getOrNull()
        companion object {
            fun from(cookie: Cookie) = StoredCookie(cookie.name, cookie.value, cookie.domain, cookie.path, cookie.expiresAt, cookie.secure, cookie.httpOnly)
        }
    }
}
