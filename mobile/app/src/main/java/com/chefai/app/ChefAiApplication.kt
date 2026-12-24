package com.chefai.app

import android.app.Application
import android.content.ComponentCallbacks2
import com.chefai.app.data.local.ChefDatabase
import com.chefai.app.data.local.UserPreferencesRepository
import com.chefai.app.data.repository.ChefRepository
import com.chefai.app.service.DailyReminderScheduler
import com.chefai.app.service.TimerHub
import com.chefai.app.ui.components.FoodPhotoCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ChefAiApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: ChefDatabase
        private set

    lateinit var repository: ChefRepository
        private set

    lateinit var preferencesRepository: UserPreferencesRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = ChefDatabase.create(this)
        repository = ChefRepository(this, database)
        preferencesRepository = UserPreferencesRepository(this)
        TimerHub.ensureChannels(this)
        DailyReminderScheduler.ensureChannel(this)

        appScope.launch {
            repository.seedRecipesIfEmpty()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            FoodPhotoCache.clear()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        FoodPhotoCache.clear()
    }
}
