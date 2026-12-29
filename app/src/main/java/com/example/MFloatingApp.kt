package com.example

import android.app.Application
import com.example.data.ConfigRepository
import com.example.data.InstalledAppsRepository
import com.example.system.ShizukuFreeformEngine

class MFloatingApp : Application() {
    lateinit var configRepository: ConfigRepository
        private set

    lateinit var installedAppsRepository: InstalledAppsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        configRepository = ConfigRepository(this)
        installedAppsRepository = InstalledAppsRepository(this)
        ShizukuFreeformEngine.init(this)
    }
}
