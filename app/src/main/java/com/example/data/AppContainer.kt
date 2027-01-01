package com.example.data

import android.content.Context
import com.example.data.db.AppDatabase
import com.example.data.db.LogRepository
import com.example.data.prefs.SettingsRepository
import com.example.engine.DeviceProbeEngine
import com.example.engine.DriversEngine
import com.example.engine.InstallEngine
import com.example.engine.RecoveryEngine
import com.example.engine.RootManager
import com.example.engine.TerminalSessionEngine

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = AppDatabase.getInstance(appContext)

    val logRepository = LogRepository(database.logDao())
    val settingsRepository = SettingsRepository(appContext)
    val rootManager = RootManager()
    val probeEngine = DeviceProbeEngine(appContext)
    val driversEngine = DriversEngine()
    val installEngine = InstallEngine(appContext)
    val recoveryEngine = RecoveryEngine(appContext)
    val terminalEngine = TerminalSessionEngine(rootManager)
}
