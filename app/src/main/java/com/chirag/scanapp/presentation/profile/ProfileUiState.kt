package com.chirag.scanapp.presentation.profile

data class ProfileUiState(
    val documentCount: Int = 0,
    val pageCount: Int = 0,
    val storageBytes: Long = 0L,
    val appVersion: String = "",
    val isLoading: Boolean = true,
)
