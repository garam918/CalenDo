package com.garam.shared.di

import com.garam.shared.analytics.AnalyticsLogger
import com.garam.shared.analytics.AndroidAnalyticsLogger
import com.garam.shared.data.getDatabaseBuilder
import com.garam.shared.data.source.local.TodoDatabase
import com.garam.shared.data.source.local.getTodoDatabase
import com.garam.shared.widget.WidgetUpdate
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase
import org.koin.core.module.Module
import org.koin.dsl.module


actual fun platformModule(): Module = module {
    single<TodoDatabase> {
        val builder = getDatabaseBuilder(context = get())
        getTodoDatabase(builder)
    }

    single<AnalyticsLogger> { AndroidAnalyticsLogger(Firebase.analytics) }
}