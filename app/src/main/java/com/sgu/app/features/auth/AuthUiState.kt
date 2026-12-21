package com.sgu.app.features.auth

import androidx.compose.runtime.Immutable

@Immutable
data class AuthUiState(
    val isLoading: Boolean = false,
    val authError: String? = null,
    val isOffline: Boolean = false,
)
