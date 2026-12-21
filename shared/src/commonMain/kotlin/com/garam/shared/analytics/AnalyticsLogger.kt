package com.garam.shared.analytics

interface AnalyticsLogger {
    fun logEvent(eventName: String, params: Map<String, String> = emptyMap())
}