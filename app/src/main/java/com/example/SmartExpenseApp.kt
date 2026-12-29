package com.example

import android.app.Application
import com.example.data.db.AppDatabase
import com.example.data.prefs.FinancePreferences
import com.example.data.repo.SmartExpenseRepository

class AppContainer(app: Application) {
    val database: AppDatabase = AppDatabase.getInstance(app)
    val preferences: FinancePreferences = FinancePreferences(app)
    val repository: SmartExpenseRepository = SmartExpenseRepository(app, database, preferences)
}

class SmartExpenseApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
