package com.sgu.app.state

import com.sgu.app.core.data.registerPushDevice

import androidx.lifecycle.viewModelScope
import com.sgu.app.core.network.ApiResult
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Domain Action Delegates (SRP coordinators in state/*Actions.kt)

fun SguAppState.registerPushToken(pushToken: String, deviceUuid: String = sessionDeviceId, deviceName: String = "SGU Android") {
    if (deviceUuid.isNotBlank()) {
        sessionDeviceId = deviceUuid
    }
    val service = syncService ?: return
    if (!_uiState.value.isAuthenticated || pushToken.isBlank()) return
    val resolvedUuid = deviceUuid.ifBlank { sessionDeviceId }
    viewModelScope.launch {
        var res = runCatching {
            service.registerPushDevice(
                deviceUuid = resolvedUuid,
                deviceName = deviceName,
                pushToken = pushToken,
            )
        }.getOrNull()
        if (res !is ApiResult.Success) {
            kotlinx.coroutines.delay(2000L)
            res = runCatching {
                service.registerPushDevice(
                    deviceUuid = resolvedUuid,
                    deviceName = deviceName,
                    pushToken = pushToken,
                )
            }.getOrNull()
        }
        when (res) {
            is ApiResult.Success -> {
                android.util.Log.d("SGU_FCM", "Registered FCM device on /devices: ${res.data.public_id ?: res.data.id}")
            }
            is ApiResult.HttpError -> android.util.Log.w("SGU_FCM", "POST /devices failed (${res.statusCode}): ${res.message}")
            is ApiResult.NetworkError -> android.util.Log.w("SGU_FCM", "POST /devices network error: ${res.message}")
            null -> Unit
        }
    }
}
