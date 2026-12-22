package com.example

import android.app.Application
import com.example.data.db.EyeDDatabase
import com.example.data.prefs.PreferencesRepository
import com.example.data.repository.SessionRepository
import com.example.notifications.NotificationHelper

class AppContainer(application: Application) {
    private val database: EyeDDatabase = EyeDDatabase.getInstance(application)
    val sessionRepository: SessionRepository = SessionRepository(database.sessionDao())
    val preferencesRepository: PreferencesRepository = PreferencesRepository(application)
    val notificationHelper: NotificationHelper = NotificationHelper(application)
}

class EyeDApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.createChannels()
    }
}
