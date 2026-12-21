@file:OptIn(ExperimentalTime::class)

package com.garam.shared.notification

import com.garam.shared.ui.setting.notificationPresetIndex
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class NotificationTimeTest {

    @Test
    fun midnightAndNoonAreDistinguished() {
        assertEquals(NotificationTime(0, 0), NotificationTimeFormat.parse("오전 12:00"))
        assertEquals(NotificationTime(0, 30), NotificationTimeFormat.parse("오전 12:30"))
        assertEquals(NotificationTime(12, 0), NotificationTimeFormat.parse("오후 12:00"))
        assertEquals(NotificationTime(12, 45), NotificationTimeFormat.parse("오후 12:45"))
    }

    @Test
    fun amPmConversion() {
        assertEquals(NotificationTime(9, 0), NotificationTimeFormat.parse("오전 09:00"))
        assertEquals(NotificationTime(9, 5), NotificationTimeFormat.parse("오전 9:05"))
        assertEquals(NotificationTime(13, 0), NotificationTimeFormat.parse("오후 1:00"))
        assertEquals(NotificationTime(21, 0), NotificationTimeFormat.parse("오후 09:00"))
        assertEquals(NotificationTime(23, 59), NotificationTimeFormat.parse("오후 11:59"))
        assertEquals(NotificationTime(11, 0), NotificationTimeFormat.parse("  오전  11:00 "))
    }

    @Test
    fun invalidStringsReturnNullWithoutThrowing() {
        listOf(
            null, "", " ", "오전", "09:00", "오전 0:00", "오전 13:00", "오후 00:30",
            "오전 09:60", "오전 09:5", "AM 09:00", "오전 aa:bb", "오전 09:00 extra",
            "오전 -1:00", "오전 09-00", "오전 123:00",
        ).forEach { assertNull(NotificationTimeFormat.parse(it), "expected invalid: '$it'") }
    }

    @Test
    fun formatRoundTripsAllTimes() {
        for (h in 0..23) for (m in listOf(0, 1, 30, 59)) {
            val t = NotificationTime(h, m)
            assertEquals(t, NotificationTimeFormat.parse(NotificationTimeFormat.format(t)))
        }
        assertEquals("오전 12:00", NotificationTimeFormat.format(NotificationTime(0, 0)))
        assertEquals("오후 12:00", NotificationTimeFormat.format(NotificationTime(12, 0)))
        assertEquals("오후 01:07", NotificationTimeFormat.format(NotificationTime(13, 7)))
    }

    @Test
    fun normalizePadsCustomPickerOutput() {
        assertEquals("오전 09:00", NotificationTimeFormat.normalize("오전 9:00"))
        assertEquals("오후 03:05", NotificationTimeFormat.normalize("오후 3:05"))
        assertNull(NotificationTimeFormat.normalize("garbage"))
    }

    @Test
    fun presetIndexUsesNormalizedTime() {
        assertEquals(0, notificationPresetIndex("오전 9:00"))
        assertEquals(0, notificationPresetIndex("오전 09:00"))
        assertEquals(1, notificationPresetIndex("오후 12:00"))
        assertEquals(2, notificationPresetIndex("오후 09:00"))
        assertEquals(3, notificationPresetIndex("오전 12:00"))
        assertEquals(3, notificationPresetIndex("오후 03:30"))
    }

    private val seoul = TimeZone.of("Asia/Seoul")

    private fun millis(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int = 0, zone: TimeZone = seoul) =
        LocalDateTime(y, mo, d, h, mi, s).toInstant(zone).toEpochMilliseconds()

    @Test
    fun futureTimeTodayIsKept() {
        val now = millis(2026, 12, 21, 8, 0)
        assertEquals(millis(2026, 12, 21, 9, 0), nextTriggerAtMillis(NotificationTime(9, 0), now, seoul))
    }

    @Test
    fun passedOrEqualTimeAdvancesToNextDay() {
        val passed = millis(2026, 12, 21, 10, 0)
        assertEquals(millis(2026, 12, 22, 9, 0), nextTriggerAtMillis(NotificationTime(9, 0), passed, seoul))

        val equal = millis(2026, 12, 21, 9, 0)
        assertEquals(millis(2026, 12, 22, 9, 0), nextTriggerAtMillis(NotificationTime(9, 0), equal, seoul))
    }

    @Test
    fun midnightTargetsStartOfNextDay() {
        val now = millis(2026, 12, 21, 13, 0)
        assertEquals(millis(2026, 12, 22, 0, 0), nextTriggerAtMillis(NotificationTime(0, 0), now, seoul))
    }

    @Test
    fun yearBoundary() {
        val now = millis(2026, 12, 31, 23, 30)
        assertEquals(millis(2027, 1, 1, 9, 0), nextTriggerAtMillis(NotificationTime(9, 0), now, seoul))
    }

    @Test
    fun notBeforeMovesSlightlyEarlyDeliveryToNextDay() {
        // 09:00 알람이 30초 일찍 전달된 경우에도 오늘 09:00 으로 다시 예약하지 않는다.
        val now = millis(2026, 12, 21, 8, 59, 30)
        val scheduled = millis(2026, 12, 21, 9, 0)
        val next = nextTriggerAtMillis(NotificationTime(9, 0), now, seoul, notBeforeMillis = scheduled + 60_000)
        assertEquals(millis(2026, 12, 22, 9, 0), next)
    }

    @Test
    fun keepsLocalWallClockAcrossDstChange() {
        val ny = TimeZone.of("America/New_York")
        // 2026-03-08 미국 서머타임 시작
        val now = millis(2026, 3, 7, 10, 0, zone = ny)
        val next = nextTriggerAtMillis(NotificationTime(9, 0), now, ny)
        val local = Instant.fromEpochMilliseconds(next).toLocalDateTime(ny)
        assertEquals(LocalDateTime(2026, 3, 8, 9, 0), local)
        assertTrue(next > now)
    }
}
