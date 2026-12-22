package com.maditrade.app

import android.app.Application
import com.maditrade.app.di.AppContainer
import com.maditrade.app.service.NotificationChannels
import com.maditrade.app.work.WorkScheduler

class MadiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationChannels.ensureCreated(this)
        WorkScheduler.scheduleAll(this)
    }
}
