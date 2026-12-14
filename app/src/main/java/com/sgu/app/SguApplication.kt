package com.sgu.app

import android.app.Application
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.sgu.app.core.network.BackendConfig
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SguApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val enableTelemetry = !BuildConfig.DEBUG
        runCatching {
            val crashlytics = FirebaseCrashlytics.getInstance()
            crashlytics.setCrashlyticsCollectionEnabled(enableTelemetry)
            crashlytics.setCustomKey("app_channel", BackendConfig.APP_CHANNEL)
            crashlytics.setCustomKey("app_version", BackendConfig.APP_VERSION_NAME)
        }
        runCatching {
            FirebaseAnalytics.getInstance(this).setAnalyticsCollectionEnabled(enableTelemetry)
        }
    }
}
