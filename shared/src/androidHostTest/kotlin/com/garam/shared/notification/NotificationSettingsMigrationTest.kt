package com.garam.shared.notification

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotificationSettingsMigrationTest {

    private val todo = NotificationType.TODO
    private val plan = NotificationType.PLAN

    @Test
    fun explicitFalseStaysOffAndPreservesTime() {
        val store = InMemoryNotificationStore(mapOf("todo_noti" to false, "todo_noti_time" to "오후 03:30"))
        val state = NotificationSettings(store).resolve(todo)

        assertEquals(NotificationTypeState(false, "오후 03:30"), state)
        assertEquals<Any?>(false, store.values["todo_noti"])
        assertEquals<Any?>("오후 03:30", store.values["todo_noti_time"])
        assertTrue(store.writes.isEmpty())
    }

    @Test
    fun explicitTrueWithValidTimeStaysOn() {
        val store = InMemoryNotificationStore(mapOf("plan_noti" to true, "plan_noti_time" to "오전 07:15"))
        assertEquals(NotificationTypeState(true, "오전 07:15"), NotificationSettings(store).resolve(plan))
        assertTrue(store.writes.isEmpty())
    }

    @Test
    fun explicitTrueWithMissingTimeRestoresDefault() {
        val store = InMemoryNotificationStore(mapOf("todo_noti" to true))
        assertEquals(NotificationTypeState(true, "오전 09:00"), NotificationSettings(store).resolve(todo))
        assertEquals<Any?>("오전 09:00", store.values["todo_noti_time"])
    }

    @Test
    fun explicitTrueWithInvalidTimeRestoresDefault() {
        val store = InMemoryNotificationStore(mapOf("todo_noti" to true, "todo_noti_time" to "오전 25:99"))
        assertEquals(NotificationTypeState(true, "오전 09:00"), NotificationSettings(store).resolve(todo))
        assertEquals<Any?>("오전 09:00", store.values["todo_noti_time"])
    }

    @Test
    fun missingBooleanWithValidTimeBecomesEnabled() {
        val store = InMemoryNotificationStore(mapOf("todo_noti_time" to "오전 09:00"))
        assertEquals(NotificationTypeState(true, "오전 09:00"), NotificationSettings(store).resolve(todo))
        assertEquals<Any?>(true, store.values["todo_noti"])
    }

    @Test
    fun missingBooleanWithInvalidOrMissingTimeIsOffAndStaysUnset() {
        val missing = InMemoryNotificationStore()
        val settings = NotificationSettings(missing)
        assertFalse(settings.resolve(todo).enabled)
        assertTrue(settings.isUnset(todo))
        assertFalse("todo_noti" in missing.values)

        val invalid = InMemoryNotificationStore(mapOf("plan_noti_time" to "nonsense"))
        val settings2 = NotificationSettings(invalid)
        assertFalse(settings2.resolve(plan).enabled)
        assertTrue(settings2.isUnset(plan))
        assertEquals("nonsense", invalid.values["plan_noti_time"])
    }

    @Test
    fun migrationIsIdempotent() {
        val initial = mapOf<String, Any>(
            "todo_noti_time" to "오전 09:00",
            "plan_noti" to false,
            "plan_noti_time" to "오후 12:00",
        )
        val store = InMemoryNotificationStore(initial)
        val settings = NotificationSettings(store)

        val first = NotificationType.entries.map(settings::resolve)
        val snapshot = store.values.toMap()
        val writesAfterFirst = store.writes.size
        repeat(3) { NotificationType.entries.forEach(settings::resolve) }

        assertEquals(first, NotificationType.entries.map(settings::resolve))
        assertEquals(snapshot, store.values)
        assertEquals(writesAfterFirst, store.writes.size)
    }

    @Test
    fun migrationDoesNotOverwriteLaterUserChoice() {
        val store = InMemoryNotificationStore(mapOf("todo_noti_time" to "오전 09:00"))
        val settings = NotificationSettings(store)
        settings.resolve(todo) // 이전 처리: 켜짐 기록

        settings.setEnabled(todo, false) // 사용자가 끔
        settings.resolve(todo) // 재시작 후 재시도

        assertFalse(settings.isEnabled(todo))
        assertEquals<Any?>("오전 09:00", store.values["todo_noti_time"])
    }

    @Test
    fun typesAreIndependent() {
        val store = InMemoryNotificationStore(mapOf("todo_noti" to false, "plan_noti_time" to "오후 09:00"))
        val settings = NotificationSettings(store)
        assertFalse(settings.isEnabled(todo))
        assertTrue(settings.isEnabled(plan))
    }
}
