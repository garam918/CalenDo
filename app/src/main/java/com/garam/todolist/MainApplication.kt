package com.garam.todolist

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.garam.shared.AppContext
import com.garam.shared.data.AppPreferences
import com.garam.shared.di.initKoin
import com.garam.shared.notification.AndroidNotificationSync
import com.garam.shared.util.AppInfo
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.crashlytics.ktx.crashlytics
import com.google.firebase.ktx.Firebase
import dagger.hilt.android.HiltAndroidApp
import org.koin.android.ext.koin.androidContext

@HiltAndroidApp
class MainApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        AppInfo.init(this)
        AppPreferences.init(this)

        initKoin(
            appDeclaration = { androidContext(this@MainApplication) },
        )

        val channel = NotificationChannel(
            "todo_channel_id",
            "일정 알림",
            NotificationManager.IMPORTANCE_HIGH
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)

        AppContext.setUp(this)

        FirebaseApp.initializeApp(this)

        // 이전 알림 설정 이전 → 이전 Alarmee 예약 정리 → 켜진 유형을 AlarmReceiver 예약으로 동기화
        AndroidNotificationSync.onApplicationCreate(this)
//        Firebase.crashlytics.setUserId(FirebaseAuth.getInstance().currentUser?.uid.toString())

    }
}
