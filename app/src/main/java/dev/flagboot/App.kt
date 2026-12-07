package dev.flagboot

import android.app.Application
import dev.flagboot.data.Store
import dev.flagboot.system.ShizukuBridge
import dev.flagboot.system.UpdateScheduler

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        ShizukuBridge.start()
        UpdateScheduler.schedule(this, Store(this).loadSettings().autoUpdate)
    }
}
