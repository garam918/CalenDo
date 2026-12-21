package com.garam.shared.notification

import com.garam.shared.notification.RecordingScheduler.Call
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NotificationControllerTest {

    private val todo = NotificationType.TODO
    private val plan = NotificationType.PLAN

    private fun controller(store: InMemoryNotificationStore, scheduler: RecordingScheduler) =
        NotificationController(NotificationSettings(store), scheduler)

    // ---- 최초 권한 요청

    @Test
    fun grantedInitializesUnsetTypesAndSchedulesWithAndroidIds() {
        val store = InMemoryNotificationStore()
        val scheduler = RecordingScheduler()

        val initialized = controller(store, scheduler).onInitialPermissionResult(PermissionStatus.GRANTED)

        assertEquals(listOf(todo, plan), initialized)
        assertEquals<Any?>(true, store.values["todo_noti"])
        assertEquals<Any?>(true, store.values["plan_noti"])
        assertEquals<Any?>("오전 09:00", store.values["todo_noti_time"])
        assertEquals<Any?>("오전 09:00", store.values["plan_noti_time"])
        assertEquals(
            listOf<Call>(Call.Daily("TodoNoti", "Todo", 9, 0), Call.Daily("PlanNoti", "Plan", 9, 0)),
            scheduler.calls,
        )
    }

    @Test
    fun deniedOrNotDeterminedDoesNotWriteOrSchedule() {
        listOf(PermissionStatus.DENIED, PermissionStatus.NOT_DETERMINED).forEach { status ->
            val store = InMemoryNotificationStore()
            val scheduler = RecordingScheduler()
            assertTrue(controller(store, scheduler).onInitialPermissionResult(status).isEmpty())
            assertTrue(store.values.isEmpty())
            assertTrue(scheduler.calls.isEmpty())
        }
    }

    @Test
    fun grantedKeepsExplicitUserChoices() {
        val store = InMemoryNotificationStore(
            mapOf("todo_noti" to false, "todo_noti_time" to "오후 03:00", "plan_noti" to true, "plan_noti_time" to "오후 08:30")
        )
        val scheduler = RecordingScheduler()

        val initialized = controller(store, scheduler).onInitialPermissionResult(PermissionStatus.GRANTED)

        assertTrue(initialized.isEmpty())
        assertEquals<Any?>(false, store.values["todo_noti"])
        assertEquals<Any?>("오후 03:00", store.values["todo_noti_time"])
        assertEquals(listOf<Call>(Call.Daily("PlanNoti", "Plan", 20, 30)), scheduler.calls)
    }

    // ---- 시간 변경

    @Test
    fun savingTimeWhileEnabledReplacesSchedule() {
        val store = InMemoryNotificationStore(mapOf("todo_noti" to true, "todo_noti_time" to "오전 09:00"))
        val scheduler = RecordingScheduler()

        val state = controller(store, scheduler).updateTime(todo, "오전 12:15", notificationsAllowed = true)

        assertEquals(NotificationTypeState(true, "오전 12:15"), state)
        assertEquals(listOf<Call>(Call.Daily("TodoNoti", "Todo", 0, 15)), scheduler.calls)
    }

    @Test
    fun savingTimeWhileDisabledNeverTurnsOn() {
        val store = InMemoryNotificationStore(mapOf("plan_noti" to false, "plan_noti_time" to "오전 09:00"))
        val scheduler = RecordingScheduler()

        val state = controller(store, scheduler).updateTime(plan, "오후 1:00", notificationsAllowed = true)

        assertEquals(NotificationTypeState(false, "오후 01:00"), state)
        assertEquals<Any?>(false, store.values["plan_noti"])
        assertTrue(scheduler.calls.isEmpty())
    }

    @Test
    fun invalidTimeIsRejected() {
        val store = InMemoryNotificationStore(mapOf("todo_noti" to true, "todo_noti_time" to "오전 09:00"))
        val scheduler = RecordingScheduler()
        assertNull(controller(store, scheduler).updateTime(todo, "오전 13:00", notificationsAllowed = true))
        assertEquals<Any?>("오전 09:00", store.values["todo_noti_time"])
        assertTrue(scheduler.calls.isEmpty())
    }

    @Test
    fun savingTimeWhileOsBlockedPersistsButDefersScheduling() {
        val store = InMemoryNotificationStore(mapOf("todo_noti" to true, "todo_noti_time" to "오전 09:00"))
        val scheduler = RecordingScheduler()
        controller(store, scheduler).updateTime(todo, "오후 09:00", notificationsAllowed = false)
        assertEquals<Any?>("오후 09:00", store.values["todo_noti_time"])
        assertTrue(scheduler.calls.isEmpty())
    }

    // ---- 스위치

    @Test
    fun turningOnUsesLastValidTime() {
        val store = InMemoryNotificationStore(mapOf("todo_noti" to false, "todo_noti_time" to "오후 06:45"))
        val scheduler = RecordingScheduler()

        val state = controller(store, scheduler).setEnabled(todo, true, notificationsAllowed = true)

        assertEquals(NotificationTypeState(true, "오후 06:45"), state)
        assertEquals(listOf<Call>(Call.Daily("TodoNoti", "Todo", 18, 45)), scheduler.calls)
    }

    @Test
    fun turningOnWithoutValidTimeUsesDefault() {
        val store = InMemoryNotificationStore(mapOf("todo_noti_time" to "broken"))
        val scheduler = RecordingScheduler()

        val state = controller(store, scheduler).setEnabled(todo, true, notificationsAllowed = true)

        assertEquals(NotificationTypeState(true, "오전 09:00"), state)
        assertEquals<Any?>("오전 09:00", store.values["todo_noti_time"])
        assertEquals(listOf<Call>(Call.Daily("TodoNoti", "Todo", 9, 0)), scheduler.calls)
    }

    @Test
    fun turningOffPersistsFalseBeforeCancellingAndKeepsTime() {
        val store = InMemoryNotificationStore(mapOf("plan_noti" to true, "plan_noti_time" to "오후 12:00"))
        val events = mutableListOf<String>()
        val scheduler = object : NotificationScheduler by RecordingScheduler() {
            override fun cancelNotification(id: String) {
                events += "cancel:$id:enabled=${store.values["plan_noti"]}"
            }
        }

        val state = NotificationController(NotificationSettings(store), scheduler).setEnabled(plan, false, true)

        assertEquals(NotificationTypeState(false, "오후 12:00"), state)
        assertEquals(listOf("cancel:PlanNoti:enabled=false"), events)
        assertEquals<Any?>("오후 12:00", store.values["plan_noti_time"])
    }

    @Test
    fun rapidTogglesEndInLastSelection() {
        val store = InMemoryNotificationStore(mapOf("todo_noti" to true, "todo_noti_time" to "오전 09:00"))
        val scheduler = RecordingScheduler()
        val c = controller(store, scheduler)

        c.setEnabled(todo, false, true)
        c.setEnabled(todo, true, true)
        c.updateTime(todo, "오후 02:00", true)
        c.updateTime(todo, "오후 03:00", true)
        c.setEnabled(todo, false, true)

        assertFalse(c.state(todo).enabled)
        assertEquals("오후 03:00", c.state(todo).timeText)
        assertEquals(Call.Cancel("TodoNoti"), scheduler.calls.last())
    }

    @Test
    fun turningOnWhileOsBlockedPersistsButDoesNotSchedule() {
        val store = InMemoryNotificationStore()
        val scheduler = RecordingScheduler()
        val state = controller(store, scheduler).setEnabled(plan, true, notificationsAllowed = false)
        assertTrue(state.enabled)
        assertTrue(scheduler.calls.isEmpty())
    }

    @Test
    fun nullSchedulerOnlyPersistsState() {
        val store = InMemoryNotificationStore()
        val c = NotificationController(NotificationSettings(store), scheduler = null)
        c.setEnabled(todo, true, true)
        c.updateTime(todo, "오후 05:00", true)
        c.syncEnabled(true)
        assertEquals<Any?>(true, store.values["todo_noti"])
        assertEquals<Any?>("오후 05:00", store.values["todo_noti_time"])
    }

    // ---- 동기화(재진입·앱 시작·부팅 복구)

    @Test
    fun syncSchedulesOnlyEnabledTypes() {
        val store = InMemoryNotificationStore(
            mapOf("todo_noti" to false, "todo_noti_time" to "오전 09:00", "plan_noti_time" to "오후 12:00")
        )
        val scheduler = RecordingScheduler()

        val result = controller(store, scheduler).syncEnabled(notificationsAllowed = true)

        assertEquals(NotificationSyncResult.CANCELLED, result[todo])
        assertEquals(NotificationSyncResult.SCHEDULED, result[plan])
        assertEquals(listOf<Call>(Call.Daily("PlanNoti", "Plan", 12, 0)), scheduler.daily)
        assertEquals(listOf<Call>(Call.Cancel("TodoNoti")), scheduler.cancels)
    }

    @Test
    fun syncSkipsSchedulingWhenOsBlockedAndPreservesSettings() {
        val store = InMemoryNotificationStore(mapOf("todo_noti" to true, "todo_noti_time" to "오전 09:00"))
        val scheduler = RecordingScheduler()

        val result = controller(store, scheduler).syncEnabled(notificationsAllowed = false)

        assertEquals(NotificationSyncResult.SKIPPED_BLOCKED, result[todo])
        assertTrue(scheduler.daily.isEmpty())
        assertEquals<Any?>(true, store.values["todo_noti"])
    }

    @Test
    fun corruptedTypeDoesNotStopRestoringOtherType() {
        val store = InMemoryNotificationStore(mapOf("plan_noti" to true, "plan_noti_time" to "오후 10:00"))
        store.failingKeys += "todo_noti_time"
        val scheduler = RecordingScheduler()

        val result = controller(store, scheduler).syncEnabled(notificationsAllowed = true)

        assertEquals(NotificationSyncResult.FAILED, result[todo])
        assertEquals(NotificationSyncResult.SCHEDULED, result[plan])
        assertEquals(listOf<Call>(Call.Daily("PlanNoti", "Plan", 22, 0)), scheduler.daily)
    }

    @Test
    fun badTimeOnEnabledTypeRestoresDefaultAndOtherTypeStillRestores() {
        val store = InMemoryNotificationStore(
            mapOf("todo_noti" to true, "todo_noti_time" to "", "plan_noti" to true, "plan_noti_time" to "오전 12:05")
        )
        val scheduler = RecordingScheduler()

        controller(store, scheduler).syncEnabled(notificationsAllowed = true)

        assertEquals(
            listOf<Call>(Call.Daily("TodoNoti", "Todo", 9, 0), Call.Daily("PlanNoti", "Plan", 0, 5)),
            scheduler.daily,
        )
    }

    @Test
    fun schedulerFailureOnOneTypeIsIsolated() {
        val store = InMemoryNotificationStore(
            mapOf("todo_noti" to true, "todo_noti_time" to "오전 09:00", "plan_noti" to true, "plan_noti_time" to "오전 10:00")
        )
        val recorded = RecordingScheduler()
        val scheduler = object : NotificationScheduler by recorded {
            override fun scheduleDailyNotification(id: String, type: String, hour: Int, minute: Int) {
                if (id == "TodoNoti") throw SecurityException("boom")
                recorded.scheduleDailyNotification(id, type, hour, minute)
            }
        }

        val result = NotificationController(NotificationSettings(store), scheduler).syncEnabled(true)

        assertEquals(NotificationSyncResult.FAILED, result[todo])
        assertEquals(NotificationSyncResult.SCHEDULED, result[plan])
        assertEquals(listOf<Call>(Call.Daily("PlanNoti", "Plan", 10, 0)), recorded.daily)
    }

    @Test
    fun legacyTimeOnlyUserIsRestoredAfterUpgrade() {
        // 이전 버전: 시간만 저장. 업데이트 후 앱 시작/부팅 시 켜짐으로 이전되어 예약된다.
        val store = InMemoryNotificationStore(mapOf("todo_noti_time" to "오전 09:00", "plan_noti_time" to "오전 09:00"))
        val scheduler = RecordingScheduler()
        controller(store, scheduler).syncEnabled(true)
        assertEquals(2, scheduler.daily.size)

        // 반복 동기화해도 유형별로 같은 식별자만 사용한다(예약 교체 → 한 건 유지).
        controller(store, scheduler).syncEnabled(true)
        assertEquals(setOf("TodoNoti", "PlanNoti"), scheduler.daily.map { it.id }.toSet())
    }
}
