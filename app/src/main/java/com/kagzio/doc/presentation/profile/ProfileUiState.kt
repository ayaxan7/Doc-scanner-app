package com.kagzio.doc.presentation.profile

data class ProfileUiState(
    val userName: String = "Rohan Gaikwad",
    val userEmail: String = "rohangaikwad@gmail.com",
    val isPremium: Boolean = true,
    val documentCount: Int = 0,
    val pageCount: Int = 0,
    val storageBytes: Long = 0L,
    val appVersion: String = "",
    val isLoading: Boolean = true,
)
