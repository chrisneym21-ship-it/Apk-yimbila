package com.example

import android.content.Context
import com.example.data.HymnalRepository
import com.example.data.backup.OfflineBackupManager
import com.example.data.backup.SafBackupStorage
import com.example.data.local.HymnalDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.sync.SyncApiService
import com.example.data.sync.SyncNetworkClient
import com.example.data.sync.SyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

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

    private val _searchIndexReloadSignal = MutableStateFlow(0)
    val searchIndexReloadSignal: StateFlow<Int> = _searchIndexReloadSignal.asStateFlow()

    val syncApiService: SyncApiService by lazy { SyncNetworkClient.createApiService() }
    val syncRepository: SyncRepository by lazy {
        SyncRepository(
            db = database,
            apiService = syncApiService,
            onContentsChanged = { _searchIndexReloadSignal.update { it + 1 } },
        )
    }
}
