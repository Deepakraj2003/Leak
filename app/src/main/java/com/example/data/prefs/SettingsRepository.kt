package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.security.KeystoreCipherManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.leakDataStore: DataStore<Preferences> by preferencesDataStore(name = "leak_settings")

data class UserSettings(
  val onboardingCompleted: Boolean = false,
  val impulseThresholdPaise: Long = 150_000L,
  val defaultWaitHours: Int = 48,
  val autoCaptureEnabled: Boolean = true,
  val sundayReminderEnabled: Boolean = true,
  val showDailyBalances: Boolean = true,
  val useDarkTheme: Boolean? = null,
  val backupTreeUri: String? = null,
  val lastBackupMillis: Long? = null,
)

class SettingsRepository(private val context: Context) {

  private val dataStore = context.applicationContext.leakDataStore

  val settingsFlow: Flow<UserSettings> =
    dataStore.data.map { prefs ->
      UserSettings(
        onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
        impulseThresholdPaise = prefs[KEY_IMPULSE_THRESHOLD_PAISE] ?: 150_000L,
        defaultWaitHours = prefs[KEY_DEFAULT_WAIT_HOURS] ?: 48,
        autoCaptureEnabled = prefs[KEY_AUTO_CAPTURE_ENABLED] ?: true,
        sundayReminderEnabled = prefs[KEY_SUNDAY_REMINDER_ENABLED] ?: true,
        showDailyBalances = prefs[KEY_SHOW_DAILY_BALANCES] ?: true,
        useDarkTheme = prefs[KEY_USE_DARK_THEME],
        backupTreeUri = prefs[KEY_BACKUP_TREE_URI],
        lastBackupMillis = prefs[KEY_LAST_BACKUP_MILLIS],
      )
    }

  data class PassphraseResult(val passphrase: ByteArray, val wasReset: Boolean)

  suspend fun getOrCreateDbPassphrase(cipherManager: KeystoreCipherManager): ByteArray =
    getOrCreateDbPassphraseWithStatus(cipherManager).passphrase

  suspend fun getOrCreateDbPassphraseWithStatus(cipherManager: KeystoreCipherManager): PassphraseResult {
    val prefs = dataStore.data.first()
    val blob = prefs[KEY_DB_PASSPHRASE_BLOB]
    val iv = prefs[KEY_DB_PASSPHRASE_IV]
    if (!blob.isNullOrBlank() && !iv.isNullOrBlank()) {
      val unwrapped = runCatching { cipherManager.unwrapPassphrase(blob, iv) }.getOrNull()
      if (unwrapped != null) {
        return PassphraseResult(unwrapped, wasReset = false)
      }
      val wrapped = cipherManager.generateAndWrapPassphrase()
      saveWrappedPassphrase(wrapped.ciphertextBase64, wrapped.ivBase64)
      return PassphraseResult(wrapped.rawPassphrase, wasReset = true)
    }
    val wrapped = cipherManager.generateAndWrapPassphrase()
    saveWrappedPassphrase(wrapped.ciphertextBase64, wrapped.ivBase64)
    return PassphraseResult(wrapped.rawPassphrase, wasReset = false)
  }

  private suspend fun saveWrappedPassphrase(blob: String, iv: String) {
    dataStore.edit { prefs ->
      prefs[KEY_DB_PASSPHRASE_BLOB] = blob
      prefs[KEY_DB_PASSPHRASE_IV] = iv
    }
  }

  suspend fun setOnboardingCompleted(completed: Boolean) {
    dataStore.edit { it[KEY_ONBOARDING_COMPLETED] = completed }
  }

  suspend fun setImpulseThresholdPaise(paise: Long) {
    dataStore.edit { it[KEY_IMPULSE_THRESHOLD_PAISE] = paise.coerceAtLeast(10_000L) }
  }

  suspend fun setDefaultWaitHours(hours: Int) {
    dataStore.edit { it[KEY_DEFAULT_WAIT_HOURS] = hours.coerceIn(24, 72) }
  }

  suspend fun setAutoCaptureEnabled(enabled: Boolean) {
    dataStore.edit { it[KEY_AUTO_CAPTURE_ENABLED] = enabled }
  }

  suspend fun setSundayReminderEnabled(enabled: Boolean) {
    dataStore.edit { it[KEY_SUNDAY_REMINDER_ENABLED] = enabled }
  }

  suspend fun setShowDailyBalances(show: Boolean) {
    dataStore.edit { it[KEY_SHOW_DAILY_BALANCES] = show }
  }

  suspend fun setUseDarkTheme(dark: Boolean?) {
    dataStore.edit { prefs ->
      if (dark == null) {
        prefs.remove(KEY_USE_DARK_THEME)
      } else {
        prefs[KEY_USE_DARK_THEME] = dark
      }
    }
  }

  suspend fun setBackupTreeUri(uriString: String?) {
    dataStore.edit { prefs ->
      if (uriString == null) prefs.remove(KEY_BACKUP_TREE_URI)
      else prefs[KEY_BACKUP_TREE_URI] = uriString
    }
  }

  suspend fun setLastBackupMillis(millis: Long) {
    dataStore.edit { it[KEY_LAST_BACKUP_MILLIS] = millis }
  }

  private companion object {
    val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val KEY_IMPULSE_THRESHOLD_PAISE = longPreferencesKey("impulse_threshold_paise")
    val KEY_DEFAULT_WAIT_HOURS = intPreferencesKey("default_wait_hours")
    val KEY_AUTO_CAPTURE_ENABLED = booleanPreferencesKey("auto_capture_enabled")
    val KEY_SUNDAY_REMINDER_ENABLED = booleanPreferencesKey("sunday_reminder_enabled")
    val KEY_SHOW_DAILY_BALANCES = booleanPreferencesKey("show_daily_balances")
    val KEY_USE_DARK_THEME = booleanPreferencesKey("use_dark_theme")
    val KEY_BACKUP_TREE_URI = stringPreferencesKey("backup_tree_uri")
    val KEY_LAST_BACKUP_MILLIS = longPreferencesKey("last_backup_millis")
    val KEY_DB_PASSPHRASE_BLOB = stringPreferencesKey("db_passphrase_blob")
    val KEY_DB_PASSPHRASE_IV = stringPreferencesKey("db_passphrase_iv")
  }
}
