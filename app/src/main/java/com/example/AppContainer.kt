package com.example

import android.content.Context
import com.example.data.HymnalRepository
import com.example.data.backup.OfflineBackupManager
import com.example.data.backup.SafBackupStorage
import com.example.data.local.HymnalDatabase
import com.example.data.local.PreferencesRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: HymnalDatabase by lazy { HymnalDatabase.getInstance(appContext) }
    val repository: HymnalRepository by lazy { HymnalRepository(appContext, database) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(appContext) }
    val backupStorage: SafBackupStorage by lazy { SafBackupStorage(appContext) }
    val backupManager: OfflineBackupManager by lazy {
        OfflineBackupManager(
            context = appContext,
            repository = repository,
            preferencesRepository = preferencesRepository,
            storage = backupStorage
        )
    }
}
