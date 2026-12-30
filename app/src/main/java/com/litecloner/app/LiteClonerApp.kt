package com.litecloner.app

import android.app.Application
import android.content.Context
import com.litecloner.app.di.AppContainer
import com.litecloner.app.di.ThemePreferences
import com.litecloner.engine.virtual.VirtualEngine

class LiteClonerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        VirtualEngine.attachBaseContext(base)
    }

    override fun onCreate() {
        super.onCreate()
        VirtualEngine.onApplicationCreate()
        container = AppContainer(this)
        ThemePreferences(this).applySavedNightMode()
    }
}
