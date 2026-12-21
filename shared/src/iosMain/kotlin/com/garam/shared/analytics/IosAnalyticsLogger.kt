package com.garam.shared.analytics

//import dev.gitlive.firebase.Firebase
//import dev.gitlive.firebase.analytics.analytics
//import cocoapods.FirebaseAnalytics.FIRAnalytics
import kotlinx.cinterop.ExperimentalForeignApi

@OptIn(ExperimentalForeignApi::class)
class IosAnalyticsLogger: AnalyticsLogger {
    override fun logEvent(eventName: String, params: Map<String, String>) {

//        ONDAnalytics
//        FIRAnalytics.logEventWithName(eventName, null)

//        Firebase.analytics.logEvent(eventName, params)

    }
}