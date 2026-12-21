package com.garam.shared.notification

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PermissionRestoreTrackerTest {

    @Test
    fun initialObservationAllowedDoesNotSync() {
        val tracker = PermissionRestoreTracker()
        assertFalse(tracker.shouldSyncOnResume(notificationsAllowed = true, canScheduleExactAlarms = true))
    }

    @Test
    fun initialObservationBlockedDoesNotSync() {
        val tracker = PermissionRestoreTracker()
        assertFalse(tracker.shouldSyncOnResume(notificationsAllowed = false, canScheduleExactAlarms = false))
    }

    @Test
    fun notificationsFalseToTrueSyncs() {
        val tracker = PermissionRestoreTracker()
        tracker.record(notificationsAllowed = false, canScheduleExactAlarms = true)
        assertTrue(tracker.shouldSyncOnResume(notificationsAllowed = true, canScheduleExactAlarms = true))
    }

    @Test
    fun unchangedAllowedResumeIsNoOp() {
        val tracker = PermissionRestoreTracker()
        tracker.record(notificationsAllowed = true, canScheduleExactAlarms = true)
        assertFalse(tracker.shouldSyncOnResume(notificationsAllowed = true, canScheduleExactAlarms = true))
        assertFalse(tracker.shouldSyncOnResume(notificationsAllowed = true, canScheduleExactAlarms = true))
    }

    @Test
    fun restoredOnlyOncePerTransition() {
        val tracker = PermissionRestoreTracker()
        tracker.record(notificationsAllowed = false, canScheduleExactAlarms = true)
        assertTrue(tracker.shouldSyncOnResume(notificationsAllowed = true, canScheduleExactAlarms = true))
        assertFalse(tracker.shouldSyncOnResume(notificationsAllowed = true, canScheduleExactAlarms = true))
    }

    @Test
    fun trueToFalseToTrueResyncs() {
        val tracker = PermissionRestoreTracker()
        tracker.record(notificationsAllowed = true, canScheduleExactAlarms = true)
        assertFalse(tracker.shouldSyncOnResume(notificationsAllowed = false, canScheduleExactAlarms = true))
        assertTrue(tracker.shouldSyncOnResume(notificationsAllowed = true, canScheduleExactAlarms = true))
    }

    @Test
    fun exactAlarmFalseToTrueWhileNotificationsAllowedSyncs() {
        val tracker = PermissionRestoreTracker()
        tracker.record(notificationsAllowed = true, canScheduleExactAlarms = false)
        assertTrue(tracker.shouldSyncOnResume(notificationsAllowed = true, canScheduleExactAlarms = true))
    }

    @Test
    fun exactAlarmFalseToTrueWhileNotificationsBlockedDoesNotSync() {
        val tracker = PermissionRestoreTracker()
        tracker.record(notificationsAllowed = false, canScheduleExactAlarms = false)
        assertFalse(tracker.shouldSyncOnResume(notificationsAllowed = false, canScheduleExactAlarms = true))
        // 이후 알림만 허용되면 알림 전환으로 동기화된다.
        assertTrue(tracker.shouldSyncOnResume(notificationsAllowed = true, canScheduleExactAlarms = true))
    }

    @Test
    fun exactAlarmRevokedWhileAllowedDoesNotSync() {
        val tracker = PermissionRestoreTracker()
        tracker.record(notificationsAllowed = true, canScheduleExactAlarms = true)
        assertFalse(tracker.shouldSyncOnResume(notificationsAllowed = true, canScheduleExactAlarms = false))
    }
}
