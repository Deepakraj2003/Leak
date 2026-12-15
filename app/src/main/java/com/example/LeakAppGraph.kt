package com.example

import android.content.Context
import com.example.data.backup.BackupManager
import com.example.data.db.LeakDatabase
import com.example.data.prefs.SettingsRepository
import com.example.data.repo.LeakRepository
import com.example.data.security.KeystoreCipherManager
import com.example.widget.SafeToSpendGlanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class LeakAppGraph private constructor(private val appContext: Context) {

  val settingsRepository = SettingsRepository(appContext)
  private val cipherManager = KeystoreCipherManager()
  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  val database: LeakDatabase by lazy {
    val passphrase = runBlocking(Dispatchers.IO) {
      settingsRepository.getOrCreateDbPassphrase(cipherManager)
    }
    LeakDatabase.createEncrypted(appContext, passphrase)
  }

  val backupManager: BackupManager by lazy { BackupManager(appContext, database.leakDao()) }

  val repository: LeakRepository by lazy {
    LeakRepository(
      dao = database.leakDao(),
      onDataMutated = {
        appScope.launch { SafeToSpendGlanceWidget.refreshAll(appContext) }
      },
    )
  }

  companion object {
    @Volatile private var instance: LeakAppGraph? = null

    fun get(context: Context): LeakAppGraph {
      return instance
        ?: synchronized(this) {
          instance ?: LeakAppGraph(context.applicationContext).also { instance = it }
        }
    }
  }
}
