package com.example

import android.app.Application
import com.example.ble.HaloBleManager
import com.example.data.local.HaloDatabase
import com.example.data.local.UserPreferences
import com.example.data.repository.HaloRepository

class AppContainer(application: Application) {
    private val database by lazy { HaloDatabase.getInstance(application) }
    val preferences by lazy { UserPreferences(application) }
    val bleManager by lazy { HaloBleManager(application) }
    val repository by lazy {
        HaloRepository(
            dao = database.haloDao(),
            preferences = preferences,
            bleManager = bleManager,
        )
    }
}

class HaloApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
