package com.tenge.budget

import android.app.Application
import com.tenge.budget.di.AppContainer
import com.tenge.budget.work.WorkScheduler

class TengeApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container.notificationHelper.createChannels()
        WorkScheduler.schedulePeriodicSync(this)
    }
}
