package com.garam.shared.data

import androidx.room.Room
import com.garam.shared.data.source.local.TodoDatabase
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL

object WidgetDatabaseHelper {
    fun getDatabase(): TodoDatabase {
        // 1. App Group의 공유 디렉토리 경로 가져오기
        val fileManager = NSFileManager.defaultManager
        val appGroupUrl: NSURL? = fileManager.containerURLForSecurityApplicationGroupIdentifier("group.com.garam.todolist")

        // 2. DB 파일 경로 설정
        val dbFilePath = appGroupUrl?.path + "/todo.db"

        // 3. Room 데이터베이스 빌더 생성 및 반환
        return Room.databaseBuilder<TodoDatabase>(
            name = dbFilePath
//            factory = { TodoDatabase::class.instantiateImpl() } // iOS 필수 설정
        ).setDriver(androidx.sqlite.driver.bundled.BundledSQLiteDriver()).build()
    }
}