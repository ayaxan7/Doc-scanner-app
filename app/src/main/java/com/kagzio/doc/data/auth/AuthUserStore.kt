package com.kagzio.doc.data.auth

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class AuthUserStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("authenticated_user", Context.MODE_PRIVATE)
    private val _user = MutableStateFlow(readUser())
    val user: StateFlow<AuthUser?> = _user.asStateFlow()

    fun save(user: AuthUser) {
        prefs.edit()
            .putString(KEY_ID, user.id)
            .putString(KEY_NAME, user.name)
            .putString(KEY_PHONE, user.phone)
            .apply()
        _user.value = user
    }

    fun clear() {
        prefs.edit().clear().apply()
        _user.value = null
    }

    private fun readUser(): AuthUser? {
        val id = prefs.getString(KEY_ID, null)
        val name = prefs.getString(KEY_NAME, null)
        val phone = prefs.getString(KEY_PHONE, null)
        return if (id.isNullOrBlank() || name.isNullOrBlank() || phone.isNullOrBlank()) null else AuthUser(id, name, phone)
    }

    private companion object {
        const val KEY_ID = "user_id"
        const val KEY_NAME = "name"
        const val KEY_PHONE = "phone"
    }
}
