@file:OptIn(ExperimentalTime::class)

package com.garam.shared.notification

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** 24시간제 알림 시각. */
data class NotificationTime(val hour: Int, val minute: Int) {
    init {
        require(hour in 0..23) { "hour must be in 0..23: $hour" }
        require(minute in 0..59) { "minute must be in 0..59: $minute" }
    }
}

/**
 * 저장 형식 `오전/오후 h:mm` 과 24시간제 사이의 단일 변환 지점.
 * 최초 설정·설정 화면·수신 후 재예약·부팅 복구가 모두 이 객체를 사용한다.
 */
object NotificationTimeFormat {

    const val AM = "오전"
    const val PM = "오후"
    const val DEFAULT_TIME_TEXT = "오전 09:00"
    val DEFAULT_TIME = NotificationTime(9, 0)

    private val timeRegex = Regex("""^(\d{1,2}):(\d{2})$""")

    /** 유효하지 않으면 null. 예외를 던지지 않는다. */
    fun parse(text: String?): NotificationTime? {
        if (text.isNullOrBlank()) return null
        val parts = text.trim().split(Regex("\\s+"))
        if (parts.size != 2) return null
        val (amPm, clock) = parts
        if (amPm != AM && amPm != PM) return null
        val match = timeRegex.matchEntire(clock) ?: return null
        val hour12 = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        if (hour12 !in 1..12 || minute !in 0..59) return null
        val base = hour12 % 12 // 12시 → 0
        val hour24 = if (amPm == AM) base else base + 12
        return NotificationTime(hour24, minute)
    }

    fun format(time: NotificationTime): String {
        val amPm = if (time.hour < 12) AM else PM
        val hour12 = if (time.hour % 12 == 0) 12 else time.hour % 12
        return "$amPm ${hour12.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
    }

    /** `오전 9:00` → `오전 09:00`. 유효하지 않으면 null. */
    fun normalize(text: String?): String? = parse(text)?.let(::format)

    fun isValid(text: String?): Boolean = parse(text) != null
}

/**
 * [time] 의 다음 발생 시각(epoch millis)을 계산한다.
 * 결과는 항상 [notBeforeMillis] 보다 엄격히 늦다. 오늘 시각이 이미 지났거나 같으면 다음 날 같은 현지 시각이 된다.
 */
fun nextTriggerAtMillis(
    time: NotificationTime,
    nowMillis: Long,
    timeZone: TimeZone,
    notBeforeMillis: Long = nowMillis,
): Long {
    val threshold = maxOf(nowMillis, notBeforeMillis)
    var date = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(timeZone).date
    val localTime = LocalTime(time.hour, time.minute)
    // 시간대 전환이 있어도 며칠 안에 반드시 끝난다.
    repeat(MAX_DAY_SEARCH) {
        val candidate = LocalDateTime(date, localTime).toInstant(timeZone).toEpochMilliseconds()
        if (candidate > threshold) return candidate
        date = date.plus(1, DateTimeUnit.DAY)
    }
    error("Unable to compute next trigger for $time")
}

private const val MAX_DAY_SEARCH = 400
