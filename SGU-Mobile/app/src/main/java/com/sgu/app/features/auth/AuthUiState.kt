package com.sgu.app.features.auth

import androidx.compose.runtime.Immutable

/** Immutable UI state for Login and Register screens. */
@Immutable
data class AuthUiState(
    val isLoading: Boolean = false,
    val authError: String? = null,
    val isOffline: Boolean = false,
)
