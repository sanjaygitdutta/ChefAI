package com.chefai.app

import android.app.Application
import com.chefai.app.data.local.ChefDatabase
import com.chefai.app.data.local.UserPreferencesRepository
import com.chefai.app.data.repository.ChefRepository
import com.chefai.app.service.TimerHub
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

        appScope.launch {
            repository.seedRecipesIfEmpty()
        }
    }
}
