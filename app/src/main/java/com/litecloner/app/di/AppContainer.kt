package com.litecloner.app.di

import android.content.Context
import com.litecloner.app.data.AppIconLoader
import com.litecloner.app.data.InstalledAppsRepository
import com.litecloner.core.database.LiteClonerDatabase
import com.litecloner.core.engine.CloneEngine
import com.litecloner.core.model.CloneMode
import com.litecloner.core.platform.AndroidDeviceEnvironmentInspector
import com.litecloner.core.platform.CapabilityEngine
import com.litecloner.engine.repackage.RepackageEngine
import com.litecloner.engine.virtual.VirtualEngine
import com.litecloner.engine.workprofile.WorkProfileEngine

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: LiteClonerDatabase by lazy { LiteClonerDatabase.getInstance(appContext) }
    val themePreferences: ThemePreferences by lazy { ThemePreferences(appContext) }
    val iconLoader: AppIconLoader by lazy { AppIconLoader(appContext.packageManager) }
    val installedAppsRepository: InstalledAppsRepository by lazy {
        InstalledAppsRepository(appContext.packageManager, appContext.packageName)
    }
    val capabilityEngine: CapabilityEngine by lazy { CapabilityEngine() }
    val environmentInspector: AndroidDeviceEnvironmentInspector by lazy {
        AndroidDeviceEnvironmentInspector(appContext)
    }
    val workProfileEngine: WorkProfileEngine by lazy {
        WorkProfileEngine(
            context = appContext,
            cloneDao = database.cloneDao(),
            capabilityEngine = capabilityEngine,
            environmentInspector = environmentInspector
        )
    }
    val repackageEngine: RepackageEngine by lazy {
        RepackageEngine(
            context = appContext,
            cloneDao = database.cloneDao(),
            capabilityEngine = capabilityEngine,
            environmentInspector = environmentInspector
        )
    }
    val virtualEngine: VirtualEngine by lazy {
        VirtualEngine(
            context = appContext,
            cloneDao = database.cloneDao(),
            capabilityEngine = capabilityEngine,
            environmentInspector = environmentInspector
        )
    }

    val engines: Map<CloneMode, CloneEngine> by lazy {
        mapOf(
            CloneMode.WORK_PROFILE to workProfileEngine,
            CloneMode.REPACKAGE to repackageEngine,
            CloneMode.VIRTUAL to virtualEngine
        )
    }
}
