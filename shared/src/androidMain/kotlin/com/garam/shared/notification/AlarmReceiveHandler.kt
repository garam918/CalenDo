package com.garam.shared.notification

import com.garam.shared.data.Todo
import kotlinx.datetime.TimeZone

enum class AlarmReceiveResult {
    UNSUPPORTED_TYPE,
    DISABLED,
    SHOWN_AND_RESCHEDULED,
    EMPTY_AND_RESCHEDULED,
    DISABLED_DURING_HANDLING,
}

/**
 * [AlarmReceiver] 의 판단 로직. Android 프레임워크에 의존하지 않아 호스트 테스트가 가능하다.
 *
 * - 지원하지 않는 유형이면 아무것도 하지 않는다.
 * - 꺼져 있으면 목록을 읽기 전에 반환한다.
 * - 표시 직전과 재예약 직전에 다시 확인한다(끄기 이후 도착한 브로드캐스트 대비).
 * - 오늘 항목이 없으면 표시하지 않지만, 켜져 있으면 다음 날 예약은 유지한다.
 * - 다음 예약은 항상 이번 발생 이후 시각이다(이른 전달·지난 시각으로 즉시 재발생하지 않음).
 */
class AlarmReceiveHandler(
    private val settings: NotificationSettings,
    private val loadTodayItems: (NotificationType) -> List<Todo>,
    private val showNotification: (NotificationType, List<Todo>) -> Unit,
    private val scheduleNext: (NotificationType, Long) -> Unit,
    private val nowMillis: () -> Long,
    private val timeZone: TimeZone,
) {

    fun handle(typeName: String?, scheduledAtMillis: Long?): AlarmReceiveResult {
        val type = NotificationType.from(typeName) ?: return AlarmReceiveResult.UNSUPPORTED_TYPE
        if (!settings.isEnabled(type)) return AlarmReceiveResult.DISABLED

        val items = try {
            loadTodayItems(type)
        } catch (e: Exception) {
            println("AlarmReceiver: failed to load items for ${type.typeName}: ${e.message}")
            emptyList()
        }

        var shown = false
        if (items.isNotEmpty() && settings.isEnabled(type)) {
            try {
                showNotification(type, items)
                shown = true
            } catch (e: Exception) {
                // 표시 실패가 다음 날 예약을 막지 않도록 한다.
                println("AlarmReceiver: failed to show ${type.typeName}: ${e.message}")
            }
        }

        if (!settings.isEnabled(type)) return AlarmReceiveResult.DISABLED_DURING_HANDLING
        scheduleNext(type, nextTriggerAfterDelivery(type, scheduledAtMillis))
        return if (shown) AlarmReceiveResult.SHOWN_AND_RESCHEDULED else AlarmReceiveResult.EMPTY_AND_RESCHEDULED
    }

    internal fun nextTriggerAfterDelivery(type: NotificationType, scheduledAtMillis: Long?): Long {
        val now = nowMillis()
        val reference = maxOf(now, scheduledAtMillis ?: now)
        return nextTriggerAtMillis(
            time = settings.resolve(type).time,
            nowMillis = now,
            timeZone = timeZone,
            notBeforeMillis = reference + MIN_RESCHEDULE_GAP_MILLIS,
        )
    }

    companion object {
        /** 이른 전달로 같은 시각에 다시 울리지 않도록 두는 최소 간격. */
        const val MIN_RESCHEDULE_GAP_MILLIS = 60_000L
    }
}
