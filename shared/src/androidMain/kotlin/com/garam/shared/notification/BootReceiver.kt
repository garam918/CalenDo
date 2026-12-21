package com.garam.shared.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * 재부팅 후 켜진 유형만 저장된 시각으로 복구한다.
 * Compose·Activity·로그인 화면에 의존하지 않으며, 앱 알림이 차단되어 있으면 예약하지 않는다(허용 후 동기화 경로에서 복구).
 * 유형별로 독립 처리하므로 한 유형의 잘못된 설정이 다른 유형의 복구를 막지 않는다.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        try {
            val result = AndroidNotificationSync.restoreAfterBoot(context)
            Log.d("BootReceiver", "restore result: $result")
        } catch (e: Exception) {
            Log.e("BootReceiver", "Failed to restore notifications", e)
        }
    }
}
