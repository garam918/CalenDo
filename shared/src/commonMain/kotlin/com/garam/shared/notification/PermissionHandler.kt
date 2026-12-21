package com.garam.shared.notification

import androidx.compose.runtime.Composable

interface PermissionHandler {

    suspend fun checkPermissionStatus(): PermissionStatus
    fun askPermission()

    fun openAppSettings()

    /** OS 수준에서 앱 알림이 표시 가능한지. 기본 구현은 권한 상태를 따른다. */
    suspend fun areNotificationsEnabled(): Boolean = checkPermissionStatus() == PermissionStatus.GRANTED

    /** 정확한 알람 예약 가능 여부. 해당 개념이 없는 플랫폼은 true. */
    fun canScheduleExactAlarms(): Boolean = true

    /** 정확한 알람 권한 설정 화면을 연다. 해당 개념이 없는 플랫폼은 아무것도 하지 않는다. */
    fun openExactAlarmSettings() {}
}

// 2. 플랫폼별로 PermissionHandler를 만들어주는 Composable 함수
// onResult: 사용자가 권한을 허용했는지(true) 거부했는지(false) 결과를 돌려받는 콜백
@Composable
expect fun rememberPermissionHandler(onResult: (PermissionStatus) -> Unit): PermissionHandler

enum class PermissionStatus {
    GRANTED,        // 허용됨
    DENIED,         // 거부됨 (설정 화면으로 가야 함)
    NOT_DETERMINED  // 아직 결정 안 됨 (시스템 팝업 띄워야 함)
}