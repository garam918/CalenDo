package com.garam.shared.notification

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AndroidSchedulingPolicyTest {

    @Test
    fun exactPermissionUsesExactAlarm() {
        val calls = mutableListOf<String>()
        val mode = scheduleWithExactFallback(true, { calls += "exact" }, { calls += "inexact" })
        assertEquals(AlarmScheduleMode.EXACT, mode)
        assertEquals(listOf("exact"), calls)
    }

    @Test
    fun missingExactPermissionFallsBackWithoutCallingExact() {
        val calls = mutableListOf<String>()
        val mode = scheduleWithExactFallback(false, { calls += "exact" }, { calls += "inexact" })
        assertEquals(AlarmScheduleMode.INEXACT, mode)
        assertEquals(listOf("inexact"), calls)
    }

    @Test
    fun securityExceptionFallsBackToInexact() {
        val calls = mutableListOf<String>()
        var rejected: SecurityException? = null
        val mode = scheduleWithExactFallback(
            canScheduleExact = true,
            scheduleExact = { calls += "exact"; throw SecurityException("revoked") },
            scheduleInexact = { calls += "inexact" },
            onExactRejected = { rejected = it },
        )
        assertEquals(AlarmScheduleMode.INEXACT, mode)
        assertEquals(listOf("exact", "inexact"), calls)
        assertEquals("revoked", rejected?.message)
    }

    @Test
    fun nonSecurityExceptionsAreNotSwallowed() {
        assertFailsWith<IllegalStateException> {
            scheduleWithExactFallback(true, { throw IllegalStateException() }, {})
        }
    }

    @Test
    fun notificationPermissionMatrix() {
        val p = AndroidNotificationPermissions
        // Android 13+: 런타임 권한과 앱 알림 설정 모두 필요
        assertTrue(p.notificationsAllowed(33, postNotificationsGranted = true, notificationsEnabledInSystem = true))
        assertFalse(p.notificationsAllowed(33, postNotificationsGranted = false, notificationsEnabledInSystem = true))
        assertFalse(p.notificationsAllowed(34, postNotificationsGranted = true, notificationsEnabledInSystem = false))
        // Android 12 이하: 런타임 권한은 없지만 시스템에서 앱 알림을 차단할 수 있다
        assertTrue(p.notificationsAllowed(31, postNotificationsGranted = false, notificationsEnabledInSystem = true))
        assertFalse(p.notificationsAllowed(32, postNotificationsGranted = true, notificationsEnabledInSystem = false))
    }

    @Test
    fun legacyAlarmeeCleanupCancelsBothIdsIndependently() {
        val cancelled = mutableListOf<String>()
        val result = AndroidNotificationSync.cancelLegacyAlarms { id ->
            if (id == "TodoNoti") throw IllegalStateException("boom")
            cancelled += id
        }
        assertEquals(mapOf("TodoNoti" to false, "PlanNoti" to true), result)
        assertEquals(listOf("PlanNoti"), cancelled)
    }

    @Test
    fun typeLookupKeepsExistingIdsAndKeys() {
        assertEquals(NotificationType.TODO, NotificationType.from("Todo"))
        assertEquals(NotificationType.PLAN, NotificationType.from("Plan"))
        assertEquals(null, NotificationType.from(null))
        assertEquals("TodoNoti", NotificationType.TODO.alarmId)
        assertEquals("PlanNoti", NotificationType.PLAN.alarmId)
        assertEquals("todo_noti" to "todo_noti_time", NotificationType.TODO.enabledKey to NotificationType.TODO.timeKey)
        assertEquals("plan_noti" to "plan_noti_time", NotificationType.PLAN.enabledKey to NotificationType.PLAN.timeKey)
        assertEquals("com.garam.todolist.DAILY_NOTIFICATION", AndroidNotificationScheduler.ACTION_DAILY_NOTIFICATION)
    }
}
