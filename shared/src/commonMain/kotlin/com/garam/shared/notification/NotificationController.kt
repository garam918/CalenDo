package com.garam.shared.notification

import com.garam.shared.data.source.TodoRepository
import com.garam.shared.platform

/** 유형별 동기화 결과. */
enum class NotificationSyncResult { SCHEDULED, CANCELLED, SKIPPED_BLOCKED, FAILED }

/**
 * 설정 화면·최초 권한 요청·앱 시작·부팅 복구가 공유하는 알림 상태 전이.
 *
 * [scheduler] 가 null 이면 상태만 저장한다(iOS 는 기존 Alarmee 흐름으로 예약한다).
 * [notificationsAllowed] 는 OS 수준에서 앱 알림이 허용되어 있는지 여부다. 차단되어 있으면 예약을 미루고 설정은 보존한다.
 */
class NotificationController(
    private val settings: NotificationSettings,
    private val scheduler: NotificationScheduler?,
) {

    fun state(type: NotificationType): NotificationTypeState = settings.resolve(type)

    /**
     * 최초 권한 요청 결과. `GRANTED` 일 때만 아직 설정이 없는 유형을 오전 9시·켜짐으로 초기화하고 예약한다.
     * @return 초기화된 유형
     */
    fun onInitialPermissionResult(status: PermissionStatus): List<NotificationType> {
        if (status != PermissionStatus.GRANTED) return emptyList()
        val initialized = mutableListOf<NotificationType>()
        NotificationType.entries.forEach { type ->
            runCatching {
                if (settings.isUnset(type)) {
                    settings.setEnabled(type, true)
                    initialized += type
                }
                if (settings.isEnabled(type)) schedule(type)
            }
        }
        return initialized
    }

    /** 시간을 저장하고, 켜져 있을 때만 같은 유형의 예약을 교체한다. 꺼진 스위치를 켜지 않는다. */
    fun updateTime(type: NotificationType, timeText: String, notificationsAllowed: Boolean): NotificationTypeState? {
        if (!settings.saveTime(type, timeText)) return null
        val state = settings.resolve(type)
        if (state.enabled && notificationsAllowed) schedule(type)
        return state
    }

    /** 켜면 마지막 유효 시간(없으면 오전 9시)으로 예약한다. 끄면 `false` 를 먼저 저장한 뒤 예약을 취소한다. */
    fun setEnabled(type: NotificationType, enabled: Boolean, notificationsAllowed: Boolean): NotificationTypeState {
        settings.setEnabled(type, enabled)
        if (enabled) {
            if (notificationsAllowed) schedule(type)
        } else {
            scheduler?.cancelNotification(type.alarmId)
        }
        return settings.resolve(type)
    }

    /**
     * 저장된 상태를 예약에 반영한다. 켜진 유형만 예약하고 꺼진 유형은 취소한다.
     * 한 유형의 오류가 다른 유형의 복구를 막지 않는다.
     */
    fun syncEnabled(notificationsAllowed: Boolean): Map<NotificationType, NotificationSyncResult> =
        NotificationType.entries.associateWith { type ->
            try {
                val state = settings.resolve(type)
                when {
                    !state.enabled -> {
                        scheduler?.cancelNotification(type.alarmId)
                        NotificationSyncResult.CANCELLED
                    }
                    !notificationsAllowed -> NotificationSyncResult.SKIPPED_BLOCKED
                    else -> {
                        schedule(type)
                        NotificationSyncResult.SCHEDULED
                    }
                }
            } catch (e: Exception) {
                println("Notification sync failed for ${type.typeName}: ${e.message}")
                NotificationSyncResult.FAILED
            }
        }

    private fun schedule(type: NotificationType) {
        val time = settings.resolve(type).time
        scheduler?.scheduleDailyNotification(type.alarmId, type.typeName, time.hour, time.minute)
    }
}

/** 앱 공용 컨트롤러. iOS 는 기존 Alarmee 흐름을 유지하기 위해 상태만 관리한다. */
fun createAppNotificationController(todoRepository: TodoRepository): NotificationController =
    NotificationController(
        settings = NotificationSettings(AppPreferencesNotificationStore),
        scheduler = if (platform() == "iOS") null else createNotificationScheduler(todoRepository),
    )
