package com.kagzio.doc.presentation.profile

data class ProfileUiState(
    val isAuthenticated: Boolean = false,
    val userName: String = "",
    val userPhone: String = "",
    val googlePhotoUrl: String? = null,
    val isPremium: Boolean = false,
    val documentCount: Int = 0,
    val pageCount: Int = 0,
    val storageBytes: Long = 0L,
    val appVersion: String = "",
    val isLoading: Boolean = true,
)
