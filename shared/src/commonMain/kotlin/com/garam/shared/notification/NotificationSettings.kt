package com.garam.shared.notification

import com.garam.shared.data.AppPreferences

/** 할일/일정 알림 유형과 저장 키, 예약 식별자. */
enum class NotificationType(
    val typeName: String,
    val enabledKey: String,
    val timeKey: String,
    val alarmId: String,
) {
    TODO("Todo", "todo_noti", "todo_noti_time", "TodoNoti"),
    PLAN("Plan", "plan_noti", "plan_noti_time", "PlanNoti");

    companion object {
        fun from(typeName: String?): NotificationType? = entries.firstOrNull { it.typeName == typeName }
    }
}

/** 알림 설정 저장소. 저장된 `false` 와 키 없음을 구분하기 위해 [contains] 가 필요하다. */
interface NotificationPreferenceStore {
    fun getString(key: String): String?
    fun setString(key: String, value: String)
    fun getBoolean(key: String): Boolean
    fun setBoolean(key: String, value: Boolean)
    fun contains(key: String): Boolean
}

object AppPreferencesNotificationStore : NotificationPreferenceStore {
    override fun getString(key: String): String? = AppPreferences.getString(key, null)
    override fun setString(key: String, value: String) = AppPreferences.setString(key, value)
    override fun getBoolean(key: String): Boolean = AppPreferences.getBoolean(key, false)
    override fun setBoolean(key: String, value: Boolean) = AppPreferences.setBoolean(key, value)
    override fun contains(key: String): Boolean = AppPreferences.contains(key)
}

/**
 * 유형별 알림 상태.
 * [timeText] 는 항상 유효한 정규화 문자열이다. 저장된 시간이 없거나 잘못되었으면 기본값(오전 9시)이다.
 */
data class NotificationTypeState(
    val enabled: Boolean,
    val timeText: String,
) {
    val time: NotificationTime get() = NotificationTimeFormat.parse(timeText) ?: NotificationTimeFormat.DEFAULT_TIME
}

/**
 * 저장된 알림 설정을 읽고 쓰며, 이전 버전 상태를 이전(migration)한다.
 *
 * 이전 규칙(멱등):
 * - 명시적 `false`: 꺼짐 유지, 시간 보존.
 * - 명시적 `true`: 켜짐 유지. 시간이 없거나 잘못되었으면 오전 9시로 복구.
 * - 불리언 없음 + 유효한 시간: 켜짐(`true`)을 기록.
 * - 불리언 없음 + 유효한 시간 없음: 꺼짐으로 처리하되 기록하지 않음(최초 권한 허용 시 "미설정"으로 남김).
 */
class NotificationSettings(private val store: NotificationPreferenceStore) {

    fun resolve(type: NotificationType): NotificationTypeState {
        val savedTime = NotificationTimeFormat.normalize(store.getString(type.timeKey))
        if (store.contains(type.enabledKey)) {
            val enabled = store.getBoolean(type.enabledKey)
            if (enabled && savedTime == null) {
                store.setString(type.timeKey, NotificationTimeFormat.DEFAULT_TIME_TEXT)
            }
            return NotificationTypeState(enabled, savedTime ?: NotificationTimeFormat.DEFAULT_TIME_TEXT)
        }
        if (savedTime != null) {
            store.setBoolean(type.enabledKey, true)
            return NotificationTypeState(true, savedTime)
        }
        return NotificationTypeState(false, NotificationTimeFormat.DEFAULT_TIME_TEXT)
    }

    fun isEnabled(type: NotificationType): Boolean = resolve(type).enabled

    /** 이전 처리 후에도 활성 키가 없으면 사용자가 아직 선택하지 않은 유형이다. */
    fun isUnset(type: NotificationType): Boolean {
        resolve(type)
        return !store.contains(type.enabledKey)
    }

    /** 시간만 저장한다. 활성 상태는 바꾸지 않는다. 잘못된 값이면 false. */
    fun saveTime(type: NotificationType, text: String): Boolean {
        val normalized = NotificationTimeFormat.normalize(text) ?: return false
        store.setString(type.timeKey, normalized)
        return true
    }

    /** 켤 때는 마지막 유효 시간을 유지하고, 없으면 기본값을 저장한다. 끌 때는 시간을 보존한다. */
    fun setEnabled(type: NotificationType, enabled: Boolean) {
        if (enabled && NotificationTimeFormat.normalize(store.getString(type.timeKey)) == null) {
            store.setString(type.timeKey, NotificationTimeFormat.DEFAULT_TIME_TEXT)
        }
        store.setBoolean(type.enabledKey, enabled)
    }
}
