package com.garam.shared.notification

/**
 * 마지막으로 관찰한 (앱 알림 허용, 정확한 알람 권한) 상태를 기억하고,
 * 권한이 "복구"된 순간에만 재동기화가 필요하다고 알려준다.
 *
 * 평소의 앱 복귀(권한 변화 없음)에는 재예약하지 않으므로, 예정 시각 직후 아직 울리지 않은
 * 비정확(inexact) 알람을 덮어써서 오늘 알림이 사라지는 일을 막는다.
 *
 * 메인 스레드에서만 사용한다.
 */
class PermissionRestoreTracker {

    private var lastNotificationsAllowed: Boolean? = null
    private var lastCanScheduleExactAlarms: Boolean? = null

    /** 판단 없이 현재 상태만 기록한다(앱 시작 시 초기 상태 기록용). */
    fun record(notificationsAllowed: Boolean, canScheduleExactAlarms: Boolean) {
        lastNotificationsAllowed = notificationsAllowed
        lastCanScheduleExactAlarms = canScheduleExactAlarms
    }

    /**
     * 현재 상태를 기록하고, 앱 알림이 허용된 상태에서
     * 알림 `false -> true` 또는 정확한 알람 `false -> true` 전환이 있었을 때만 true 를 돌려준다.
     * 이전 상태가 없으면(최초 관찰) 기록만 하고 false 를 돌려준다.
     */
    fun shouldSyncOnResume(notificationsAllowed: Boolean, canScheduleExactAlarms: Boolean): Boolean {
        val notificationsRestored = lastNotificationsAllowed == false && notificationsAllowed
        val exactRestored = lastCanScheduleExactAlarms == false && canScheduleExactAlarms
        record(notificationsAllowed, canScheduleExactAlarms)
        return notificationsAllowed && (notificationsRestored || exactRestored)
    }
}
