@file:OptIn(ExperimentalTime::class)

package com.garam.shared.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.garam.shared.data.AppPreferences
import com.garam.shared.data.Todo
import com.garam.shared.data.source.local.TodoDao
import com.garam.shared.data.toExternal
import com.garam.shared.util.functions.filterTodosByDate
import com.google.firebase.auth.FirebaseAuth
import com.kizitonwose.calendar.core.now
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import kotlin.time.ExperimentalTime

class AlarmReceiver : BroadcastReceiver(), KoinComponent {

    private val todoDao: TodoDao by inject()

    override fun onReceive(context: Context, intent: Intent) {
        AppPreferences.ensureInitialized(context)

        val scheduler = AndroidNotificationScheduler(context)
        val handler = AlarmReceiveHandler(
            settings = NotificationSettings(AppPreferencesNotificationStore),
            loadTodayItems = { type -> loadTodayItems(type) },
            showNotification = { type, todoList ->
                showNotification(context = context, todoList = todoList, type = type.typeName)
            },
            scheduleNext = { type, triggerAtMillis ->
                scheduler.scheduleDailyNotificationAt(type.alarmId, type.typeName, triggerAtMillis)
            },
            nowMillis = { System.currentTimeMillis() },
            timeZone = TimeZone.currentSystemDefault(),
        )

        val scheduledAt = intent.getLongExtra(AndroidNotificationScheduler.EXTRA_TRIGGER_AT, -1L)
            .takeIf { it > 0L }
        handler.handle(intent.getStringExtra(AndroidNotificationScheduler.EXTRA_TYPE), scheduledAt)
    }

    /** 로그인 정보가 없으면 DB 를 조회하지 않고 빈 목록을 돌려준다. */
    private fun loadTodayItems(type: NotificationType): List<Todo> {
        val uid = FirebaseAuth.getInstance().uid ?: return emptyList()

        val flow = todoDao.getAllTodoList(uid)
        val todos = runBlocking {
            withContext(Dispatchers.IO) {
                flow.first()
            }
        }

        return filterTodosByDate(todos.toExternal(), LocalDate.now())
            .filter { if (type == NotificationType.TODO) it.categoryId != null else it.categoryId == null }
    }

    fun showNotification(context: Context, todoList: List<Todo>, type: String) {
        if (todoList.isEmpty()) return

        val title = when (type) {
            "Todo" -> "오늘의 할일을 알려드려요"
            "Plan" -> "오늘의 일정을 알려드려요"
            else -> "오늘의 할일을 알려드려요"
        }

        val message = when (type) {
            "Todo" -> "${todoList.maxBy { it.savedTime }.title} 외 ${todoList.size - 1}개의 할일이 있습니다"
            "Plan" -> "${todoList.maxBy { it.savedTime }.title} 외 ${todoList.size - 1}개의 일정이 있습니다"
            else -> "${todoList.maxBy { it.savedTime }.title} 외 ${todoList.size - 1}개의 할일이 있습니다"
        }


        // 알림 클릭 시 Activity 실행 해야됨
//        val intent = Intent(context, MainActivity::class.java)
//
//        val pendingIntent = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val builder = NotificationCompat.Builder(context, "todo_channel_id")
            .setSmallIcon(

                android.R.drawable.ic_dialog_info
            ) // 아이콘 설정 필수
//            .setFullScreenIntent()
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        // 앱 알림이 차단되어 있으면 notify 를 호출하지 않는다(SecurityException 로그 방지).
        if (!AndroidNotificationPermissions.areAppNotificationsEnabled(context)) return

        try {
            NotificationManagerCompat.from(context)
                .notify(System.currentTimeMillis().toInt(), builder.build())
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }
}
