package com.garam.todolist

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.garam.shared.App
import com.garam.shared.data.AppPreferences
import com.garam.shared.notification.AndroidNotificationSync
import com.garam.shared.ui.login.LoginScreen
import com.garam.shared.ui.onboarding.OnboardingScreen
import com.garam.shared.util.AppInfo
import com.garam.todolist.ui.onboarding.OnboardingActivity
import com.garam.todolist.ui.todoList.TodoListActivity
import com.google.firebase.FirebaseApp

import org.jetbrains.compose.resources.*

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
//        setContentView(R.layout.activity_main)
//        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
//            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
//            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
//            insets
//        }

        // 최초 실행 확인 로직 추가 해야됨

        val prefs: SharedPreferences = getSharedPreferences("AppPrefs", MODE_PRIVATE)
        val isFirstRun = prefs.getBoolean("isFirstRun", true)

//        if (isFirstRun) {
//            // 최초 실행: 온보딩으로 이동
//            startActivity(Intent(this, OnboardingActivity::class.java))
//
//        } else {
//            // 이후 실행: 메인 화면으로 이동
//            startActivity(Intent(this, TodoListActivity::class.java))
//        }
        AppInfo.init(this)
        AppPreferences.init(this)
        setContent {
            App()
        }

//        finish() // 이 액티비티는 종료

//        val intent = Intent(this, OnboardingActivity::class.java)
//        startActivity(intent)
    }

    override fun onResume() {
        super.onResume()
        // 시스템 설정에서 알림/정확한 알람 권한을 다시 허용하고 돌아오면 어느 화면이든 켜진 유형을 재예약한다.
        AndroidNotificationSync.syncIfPermissionRestored(this)
    }
}