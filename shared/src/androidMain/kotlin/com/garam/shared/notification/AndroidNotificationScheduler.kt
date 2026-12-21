package com.garam.shared.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.garam.shared.AppContext
import com.garam.shared.data.source.TodoRepository
import kotlinx.datetime.TimeZone

actual fun createNotificationScheduler(todoRepository: TodoRepository): NotificationScheduler {
    return AndroidNotificationScheduler(AppContext.get())
}

enum class AlarmScheduleMode { EXACT, INEXACT }

/**
 * 정확한 알람 권한이 있으면 정확 예약을, 없거나 권한 관련 [SecurityException] 이 발생하면 같은 PendingIntent 로 부정확 예약을 사용한다.
 */
internal fun scheduleWithExactFallback(
    canScheduleExact: Boolean,
    scheduleExact: () -> Unit,
    scheduleInexact: () -> Unit,
    onExactRejected: (SecurityException) -> Unit = {},
): AlarmScheduleMode {
    if (!canScheduleExact) {
        scheduleInexact()
        return AlarmScheduleMode.INEXACT
    }
    return try {
        scheduleExact()
        AlarmScheduleMode.EXACT
    } catch (e: SecurityException) {
        onExactRejected(e)
        scheduleInexact()
        AlarmScheduleMode.INEXACT
    }
}

class AndroidNotificationScheduler(context: Context) : NotificationScheduler {
    private val context: Context = context.applicationContext ?: context
    private val alarmManager = this.context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun scheduleNotification(id: String, title: String, message: String, triggerAtMillis: Long) {
        val pendingIntent = createPendingIntent(id, title, triggerAtMillis)
        setAlarm(triggerAtMillis, pendingIntent)
    }

    override fun scheduleDailyNotification(id: String, type: String, hour: Int, minute: Int) {
        val triggerAt = nextTriggerAtMillis(
            time = NotificationTime(hour, minute),
            nowMillis = System.currentTimeMillis(),
            timeZone = TimeZone.currentSystemDefault(),
        )
        scheduleDailyNotificationAt(id, type, triggerAt)
    }

    /** 계산된 시각으로 예약한다. 같은 [id] 의 기존 예약은 교체된다. */
    fun scheduleDailyNotificationAt(id: String, type: String, triggerAtMillis: Long): AlarmScheduleMode {
        val pendingIntent = createPendingIntent(id, type, triggerAtMillis)
        return setAlarm(triggerAtMillis, pendingIntent)
    }

    override fun cancelNotification(id: String) {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            baseIntent(),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    override fun cancelAllNotifications() {
        NotificationType.entries.forEach { cancelNotification(it.alarmId) }
    }

    private fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    private fun setAlarm(triggerAtMillis: Long, pendingIntent: PendingIntent): AlarmScheduleMode =
        scheduleWithExactFallback(
            canScheduleExact = canScheduleExactAlarms(),
            scheduleExact = {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            },
            scheduleInexact = {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            },
            onExactRejected = { Log.w(TAG, "Exact alarm rejected, falling back to inexact", it) },
        )

    private fun baseIntent(): Intent = Intent(context, AlarmReceiver::class.java).apply {
        action = ACTION_DAILY_NOTIFICATION
    }

    private fun createPendingIntent(id: String, type: String, triggerAtMillis: Long): PendingIntent {
        val intent = baseIntent().apply {
            putExtra(EXTRA_TYPE, type)
            putExtra(EXTRA_TRIGGER_AT, triggerAtMillis)
        }
        // id.hashCode()로 유형별 알림을 구분한다. 같은 id 로 다시 예약하면 기존 알람이 교체된다.
        return PendingIntent.getBroadcast(
            context, id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_DAILY_NOTIFICATION = "com.garam.todolist.DAILY_NOTIFICATION"
        const val EXTRA_TYPE = "type"
        const val EXTRA_TRIGGER_AT = "trigger_at"
    }
}

private const val TAG = "NotificationScheduler"
