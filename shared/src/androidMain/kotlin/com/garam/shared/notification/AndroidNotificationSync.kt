package com.garam.shared.notification

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.garam.shared.data.AppPreferences
import com.tweener.alarmee.createAlarmeeService

/** OS 수준 알림·정확한 알람 권한 상태. 두 권한은 서로 독립적으로 확인한다. */
object AndroidNotificationPermissions {

    /** Android 13+ 의 `POST_NOTIFICATIONS` 와 모든 API 레벨의 앱 알림 차단 여부를 함께 확인한다. */
    fun areAppNotificationsEnabled(context: Context): Boolean {
        val postGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return notificationsAllowed(
            sdkInt = Build.VERSION.SDK_INT,
            postNotificationsGranted = postGranted,
            notificationsEnabledInSystem = NotificationManagerCompat.from(context).areNotificationsEnabled(),
        )
    }

    internal fun notificationsAllowed(
        sdkInt: Int,
        postNotificationsGranted: Boolean,
        notificationsEnabledInSystem: Boolean,
    ): Boolean {
        val runtimePermissionOk = sdkInt < Build.VERSION_CODES.TIRAMISU || postNotificationsGranted
        return runtimePermissionOk && notificationsEnabledInSystem
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return alarmManager.canScheduleExactAlarms()
    }
}

/**
 * Compose, Activity, 로그인 화면에 의존하지 않는 Android 알림 동기화 진입점.
 * 앱 시작([onApplicationCreate])과 부팅 복구([restoreAfterBoot])가 같은 상태 해석과 예약 경로를 사용한다.
 */
object AndroidNotificationSync {

    private const val TAG = "AndroidNotificationSync"

    fun controller(context: Context): NotificationController = NotificationController(
        settings = NotificationSettings(AppPreferencesNotificationStore),
        scheduler = AndroidNotificationScheduler(context),
    )

    /** 프로세스 생존 중 권한 복구(시스템 설정에서 돌아옴)를 감지한다. */
    private val permissionRestoreTracker = PermissionRestoreTracker()

    /** 이전 상태 이전 → 이전 Alarmee 예약 정리 → 켜진 유형 동기화. 여러 번 실행해도 결과가 같다. */
    fun onApplicationCreate(context: Context) {
        val appContext = context.applicationContext ?: context
        try {
            permissionRestoreTracker.record(
                notificationsAllowed = AndroidNotificationPermissions.areAppNotificationsEnabled(appContext),
                canScheduleExactAlarms = AndroidNotificationPermissions.canScheduleExactAlarms(appContext),
            )
            AppPreferences.ensureInitialized(appContext)
            cancelLegacyAlarmeeAlarms()
            syncEnabled(appContext)
        } catch (e: Exception) {
            Log.e(TAG, "Notification initialization failed", e)
        }
    }

    /**
     * `Activity.onResume()` 에서 호출한다. 앱 알림 또는 정확한 알람 권한이 `false -> true` 로
     * 복구된 경우에만 켜진 유형을 다시 예약한다. 권한 변화가 없으면 아무것도 하지 않는다.
     */
    fun syncIfPermissionRestored(context: Context) {
        val appContext = context.applicationContext ?: context
        try {
            val shouldSync = permissionRestoreTracker.shouldSyncOnResume(
                notificationsAllowed = AndroidNotificationPermissions.areAppNotificationsEnabled(appContext),
                canScheduleExactAlarms = AndroidNotificationPermissions.canScheduleExactAlarms(appContext),
            )
            if (!shouldSync) return
            AppPreferences.ensureInitialized(appContext)
            syncEnabled(appContext)
        } catch (e: Exception) {
            Log.e(TAG, "Notification resync after permission restore failed", e)
        }
    }

    /** `BOOT_COMPLETED` 에서 호출한다. 앱 알림이 차단되어 있으면 예약하지 않는다. */
    fun restoreAfterBoot(context: Context): Map<NotificationType, NotificationSyncResult> {
        val appContext = context.applicationContext ?: context
        AppPreferences.ensureInitialized(appContext)
        return syncEnabled(appContext)
    }

    fun syncEnabled(context: Context): Map<NotificationType, NotificationSyncResult> {
        val allowed = AndroidNotificationPermissions.areAppNotificationsEnabled(context)
        return controller(context).syncEnabled(allowed).also {
            Log.d(TAG, "sync (notificationsAllowed=$allowed): $it")
        }
    }

    /** 이전 버전이 Alarmee 로 만든 `TodoNoti`/`PlanNoti` 예약을 정리한다. */
    fun cancelLegacyAlarmeeAlarms() {
        val service = try {
            createAlarmeeService().apply { initialize(createAlarmeePlatformConfiguration()) }
        } catch (e: Throwable) {
            Log.w(TAG, "Alarmee initialization failed; skip legacy cleanup", e)
            return
        }
        cancelLegacyAlarms { id -> service.local.cancel(uuid = id) }
    }

    /** 유형마다 독립적으로 취소한다. 하나가 실패해도 나머지를 계속 취소한다. */
    internal fun cancelLegacyAlarms(cancel: (String) -> Unit): Map<String, Boolean> =
        NotificationType.entries.associate { type ->
            type.alarmId to runCatching { cancel(type.alarmId) }.isSuccess
        }
}
