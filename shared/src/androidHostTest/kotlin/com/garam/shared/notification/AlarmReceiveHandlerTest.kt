@file:OptIn(ExperimentalTime::class)

package com.garam.shared.notification

import com.garam.shared.data.Todo
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime

class AlarmReceiveHandlerTest {

    private val zone = TimeZone.of("Asia/Seoul")
    private fun millis(d: Int, h: Int, m: Int, s: Int = 0) =
        LocalDateTime(2026, 12, d, h, m, s).toInstant(zone).toEpochMilliseconds()

    private class Harness(
        val store: InMemoryNotificationStore,
        items: List<Todo> = listOf(todo("1", "cat")),
        var now: Long,
        zone: TimeZone,
        val onShow: (Harness) -> Unit = {},
        val loadThrows: Boolean = false,
    ) {
        val loaded = mutableListOf<NotificationType>()
        val shown = mutableListOf<Pair<NotificationType, List<Todo>>>()
        val scheduled = mutableListOf<Pair<NotificationType, Long>>()
        val handler = AlarmReceiveHandler(
            settings = NotificationSettings(store),
            loadTodayItems = { type ->
                loaded += type
                if (loadThrows) error("db down")
                items
            },
            showNotification = { type, list -> shown += type to list; onShow(this) },
            scheduleNext = { type, at -> scheduled += type to at },
            nowMillis = { now },
            timeZone = zone,
        )
    }

    private fun enabledStore(time: String = "오전 09:00") =
        InMemoryNotificationStore(mapOf("todo_noti" to true, "todo_noti_time" to time, "plan_noti" to true, "plan_noti_time" to time))

    @Test
    fun unsupportedOrNullTypeDoesNothing() {
        listOf(null, "", "null", "todo", "Other").forEach { type ->
            val h = Harness(enabledStore(), now = millis(21, 9, 0), zone = zone)
            assertEquals(AlarmReceiveResult.UNSUPPORTED_TYPE, h.handler.handle(type, null))
            assertTrue(h.loaded.isEmpty() && h.shown.isEmpty() && h.scheduled.isEmpty())
        }
    }

    @Test
    fun disabledTypeReturnsBeforeQueryingDb() {
        val store = InMemoryNotificationStore(mapOf("todo_noti" to false, "todo_noti_time" to "오전 09:00"))
        val h = Harness(store, now = millis(21, 9, 0), zone = zone)

        assertEquals(AlarmReceiveResult.DISABLED, h.handler.handle("Todo", millis(21, 9, 0)))
        assertTrue(h.loaded.isEmpty())
        assertTrue(h.shown.isEmpty())
        assertTrue(h.scheduled.isEmpty())
    }

    @Test
    fun enabledWithItemsShowsAndSchedulesNextDay() {
        val h = Harness(enabledStore(), now = millis(21, 9, 0), zone = zone)

        assertEquals(AlarmReceiveResult.SHOWN_AND_RESCHEDULED, h.handler.handle("Todo", millis(21, 9, 0)))
        assertEquals(1, h.shown.size)
        assertEquals(listOf(NotificationType.TODO to millis(22, 9, 0)), h.scheduled)
    }

    @Test
    fun emptyListShowsNothingButStillSchedulesNextDay() {
        val h = Harness(enabledStore(), items = emptyList(), now = millis(21, 9, 0), zone = zone)

        assertEquals(AlarmReceiveResult.EMPTY_AND_RESCHEDULED, h.handler.handle("Plan", millis(21, 9, 0)))
        assertTrue(h.shown.isEmpty())
        assertEquals(listOf(NotificationType.PLAN to millis(22, 9, 0)), h.scheduled)
    }

    @Test
    fun slightlyEarlyDeliveryDoesNotRetriggerToday() {
        val h = Harness(enabledStore(), now = millis(21, 8, 59, 30), zone = zone)
        h.handler.handle("Todo", millis(21, 9, 0))
        assertEquals(millis(22, 9, 0), h.scheduled.single().second)
    }

    @Test
    fun lateDeliveryAndMissingScheduledExtraStillTargetNextOccurrence() {
        val late = Harness(enabledStore(), now = millis(21, 9, 40), zone = zone)
        late.handler.handle("Todo", millis(21, 9, 0))
        assertEquals(millis(22, 9, 0), late.scheduled.single().second)

        val noExtra = Harness(enabledStore(), now = millis(21, 9, 0, 10), zone = zone)
        noExtra.handler.handle("Todo", null)
        assertEquals(millis(22, 9, 0), noExtra.scheduled.single().second)
    }

    @Test
    fun midnightSettingIsRescheduledForNextMidnight() {
        val h = Harness(enabledStore("오전 12:00"), now = millis(21, 0, 0, 5), zone = zone)
        h.handler.handle("Todo", millis(21, 0, 0))
        assertEquals(millis(22, 0, 0), h.scheduled.single().second)
    }

    @Test
    fun turnedOffBeforeShowSkipsShowAndReschedule() {
        val store = enabledStore()
        val h = AlarmReceiveHandler(
            settings = NotificationSettings(store),
            loadTodayItems = {
                store.values["todo_noti"] = false // DB 조회 중 사용자가 끔
                listOf(todo("1", "cat"))
            },
            showNotification = { _, _ -> error("must not show") },
            scheduleNext = { _, _ -> error("must not reschedule") },
            nowMillis = { millis(21, 9, 0) },
            timeZone = zone,
        )
        assertEquals(AlarmReceiveResult.DISABLED_DURING_HANDLING, h.handle("Todo", null))
    }

    @Test
    fun turnedOffAfterShowSkipsReschedule() {
        val store = enabledStore()
        val h = Harness(store, now = millis(21, 9, 0), zone = zone, onShow = { it.store.values["todo_noti"] = false })

        assertEquals(AlarmReceiveResult.DISABLED_DURING_HANDLING, h.handler.handle("Todo", null))
        assertEquals(1, h.shown.size)
        assertTrue(h.scheduled.isEmpty())
    }

    @Test
    fun dbFailureStillReschedulesWhenEnabled() {
        val h = Harness(enabledStore(), now = millis(21, 9, 0), zone = zone, loadThrows = true)
        assertEquals(AlarmReceiveResult.EMPTY_AND_RESCHEDULED, h.handler.handle("Todo", null))
        assertEquals(1, h.scheduled.size)
    }

    @Test
    fun showFailureStillReschedules() {
        val store = enabledStore()
        val scheduled = mutableListOf<Long>()
        val h = AlarmReceiveHandler(
            settings = NotificationSettings(store),
            loadTodayItems = { listOf(todo("1", null)) },
            showNotification = { _, _ -> throw SecurityException("no permission") },
            scheduleNext = { _, at -> scheduled += at },
            nowMillis = { millis(21, 9, 0) },
            timeZone = zone,
        )
        assertEquals(AlarmReceiveResult.EMPTY_AND_RESCHEDULED, h.handle("Plan", null))
        assertEquals(listOf(millis(22, 9, 0)), scheduled)
    }

    @Test
    fun usesLatestSavedTimeForReschedule() {
        val store = enabledStore("오후 1:30")
        val h = Harness(store, now = millis(21, 13, 30), zone = zone)
        h.handler.handle("Todo", millis(21, 13, 30))
        assertEquals(millis(22, 13, 30), h.scheduled.single().second)
    }
}
