package com.garam.shared.analytics


import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

class AndroidAnalyticsLogger (
    private val firebaseAnalytics: FirebaseAnalytics
) : AnalyticsLogger {
    override fun logEvent(eventName: String, params: Map<String, String>) {
        val bundle = Bundle().apply {
            params.forEach { (key, value) ->
                putString(key, value)
            }
        }
        // 실제 Android Firebase SDK에 이벤트 전달
        firebaseAnalytics.logEvent(eventName, bundle)
    }
}