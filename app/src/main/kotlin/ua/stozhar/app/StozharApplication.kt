package ua.stozhar.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import ua.stozhar.app.report.AppLog

@HiltAndroidApp
class StozharApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLog.init(this)
        AppLog.info("app started")
    }
}
