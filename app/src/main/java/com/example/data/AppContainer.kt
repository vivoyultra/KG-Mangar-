package com.example.data

import android.content.Context
import com.example.data.local.KgDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.media.KgMusicPlayer
import com.example.data.repository.CloudBackupRepository
import com.example.data.repository.StorageRepository
import com.example.data.server.LocalHttpServer
import com.example.data.update.AppReleaseRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database: KgDatabase = KgDatabase.getInstance(appContext)
    val preferencesRepository: PreferencesRepository = PreferencesRepository(appContext)
    val storageRepository: StorageRepository = StorageRepository(
        context = appContext,
        trashDao = database.trashDao(),
        safeVaultDao = database.safeVaultDao()
    )
    val cloudBackupRepository: CloudBackupRepository = CloudBackupRepository(appContext)
    val appReleaseRepository: AppReleaseRepository = AppReleaseRepository(appContext)
    val localHttpServer: LocalHttpServer = LocalHttpServer()
    val musicPlayer: KgMusicPlayer = KgMusicPlayer(appContext)
}
