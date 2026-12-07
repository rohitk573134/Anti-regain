package com.example

import android.app.Application
import com.example.data.RegainRepository
import com.example.data.db.RegainDatabase
import com.example.data.prefs.RegainPreferencesRepository
import com.example.data.system.InstalledAppsRepository
import com.example.data.system.UsageStatsRepository

class RegainApplication : Application() {
    val database by lazy { RegainDatabase.getInstance(this) }
    val prefsRepository by lazy { RegainPreferencesRepository(this) }
    val installedAppsRepository by lazy { InstalledAppsRepository(this) }
    val usageStatsRepository by lazy { UsageStatsRepository(this, installedAppsRepository) }
    val regainRepository by lazy { RegainRepository(database.regainDao(), prefsRepository) }
}
