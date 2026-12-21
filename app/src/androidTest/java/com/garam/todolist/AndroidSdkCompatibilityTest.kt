package com.garam.todolist

import androidx.lifecycle.Lifecycle
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.garam.shared.data.TodoStatus
import com.garam.shared.data.source.local.LocalTodo
import com.garam.shared.data.source.local.TodoDatabase
import com.garam.shared.data.source.local.getTodoDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AndroidSdkCompatibilityTest {
    @Test
    fun mainActivityStartsAndSurvivesRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            assertEquals(Lifecycle.State.RESUMED, scenario.state)

            scenario.recreate()
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            scenario.onActivity { activity ->
                assertTrue(activity.window.decorView.isAttachedToWindow)
            }
        }
    }

    @Test
    fun todoDataSurvivesDatabaseReopenWithBundledSqlite() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "sdk-compatibility-${UUID.randomUUID()}.db"
        val todo = LocalTodo(
            id = "sdk-compatibility-todo",
            categoryId = "sdk-compatibility-category",
            title = "할일 저장 확인",
            startDate = "2026-10-03",
            endDate = "2026-10-03",
            repeatRule = null,
            status = mutableMapOf("2026-10-03" to TodoStatus.IN_PROGRESS),
            priority = true,
            memo = "SDK 업데이트 후에도 내용과 완료 상태를 유지합니다.",
            icon = null,
            color = "#123456",
            startTime = "09:00",
            index = 1,
            userId = "sdk-compatibility-user",
            savedTime = 1_791_000_000_000L
        )

        fun openDatabase() = getTodoDatabase(
            Room.databaseBuilder<TodoDatabase>(context, databaseName)
        )

        try {
            val database = openDatabase()
            try {
                withTimeout(10_000) {
                    database.todoDao().saveTodo(todo)
                }
            } finally {
                database.close()
            }

            val reopenedDatabase = openDatabase()
            try {
                val storedTodos = withTimeout(10_000) {
                    reopenedDatabase.todoDao().getAllTodoList(todo.userId).first()
                }
                assertEquals(listOf(todo), storedTodos)
            } finally {
                reopenedDatabase.close()
            }
        } finally {
            context.deleteDatabase(databaseName)
        }
    }
}
