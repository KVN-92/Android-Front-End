package com.kvn92.androidfrontend

import android.app.Application
import com.kvn92.androidfrontend.core.di.AppContainer

class ConsoleLauncherApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.systemBridge.startMonitoring()
        container.dualScreenEngine.startListening()
    }
}
