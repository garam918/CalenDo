package com.garam.shared.notification

import com.garam.shared.data.Todo

class InMemoryNotificationStore(
    initial: Map<String, Any> = emptyMap(),
) : NotificationPreferenceStore {
    val values = initial.toMutableMap()
    val writes = mutableListOf<Pair<String, Any>>()

    /** 이 키를 읽으면 예외를 던진다(손상된 저장값 시뮬레이션). */
    val failingKeys = mutableSetOf<String>()

    private fun check(key: String) {
        if (key in failingKeys) throw ClassCastException("corrupted value for $key")
    }

    override fun getString(key: String): String? {
        check(key); return values[key] as String?
    }

    override fun setString(key: String, value: String) {
        values[key] = value; writes += key to value
    }

    override fun getBoolean(key: String): Boolean {
        check(key); return values[key] as Boolean? ?: false
    }

    override fun setBoolean(key: String, value: Boolean) {
        values[key] = value; writes += key to value
    }

    override fun contains(key: String): Boolean {
        check(key); return key in values
    }
}

class RecordingScheduler : NotificationScheduler {
    sealed interface Call {
        data class Daily(val id: String, val type: String, val hour: Int, val minute: Int) : Call
        data class Cancel(val id: String) : Call
    }

    val calls = mutableListOf<Call>()
    val daily get() = calls.filterIsInstance<Call.Daily>()
    val cancels get() = calls.filterIsInstance<Call.Cancel>()

    override fun scheduleNotification(id: String, title: String, message: String, triggerAtMillis: Long) = Unit

    override fun scheduleDailyNotification(id: String, type: String, hour: Int, minute: Int) {
        calls += Call.Daily(id, type, hour, minute)
    }

    override fun cancelNotification(id: String) {
        calls += Call.Cancel(id)
    }

    override fun cancelAllNotifications() {
        NotificationType.entries.forEach { cancelNotification(it.alarmId) }
    }
}

fun todo(id: String, categoryId: String?) = Todo(
    id = id,
    categoryId = categoryId,
    title = "title-$id",
    startDate = "2026-12-21",
    endDate = "2026-12-21",
    repeatRule = null,
    status = null,
    priority = false,
    memo = "",
    icon = null,
    color = null,
    startTime = null,
    index = null,
    savedTime = 0L,
)
