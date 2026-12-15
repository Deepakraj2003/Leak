package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.example.LeakAppGraph
import com.example.domain.UpiNotificationParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class UpiNotificationListenerService : NotificationListenerService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    val notification = sbn?.notification ?: return
    val pkg = sbn.packageName ?: return
    if (pkg == packageName) return

    // Battery optimization: quick synchronous filter before extracting extras or waking DB
    val extras = notification.extras ?: return
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
    val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
    val text = (bigText ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()).orEmpty()
    if (title.isEmpty() && text.isEmpty()) return

    val parsed = UpiNotificationParser.parse(pkg, title, text) ?: return

    serviceScope.launch {
      val graph = LeakAppGraph.get(applicationContext)
      val settings = graph.settingsRepository.settingsFlow.first()
      if (!settings.autoCaptureEnabled) return@launch
      graph.repository.enqueueCapturedAlert(
        packageName = pkg,
        rawTitle = title,
        rawText = text,
        amountPaise = parsed.amountPaise,
        merchantName = parsed.merchantName,
        nowMillis = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis(),
      )
    }
  }

  override fun onDestroy() {
    serviceScope.cancel()
    super.onDestroy()
  }

  companion object {
    fun isAccessGranted(context: Context): Boolean {
      val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
      if (enabledPackages.contains(context.packageName)) return true
      val flat =
        Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
          .orEmpty()
      val cn = ComponentName(context, UpiNotificationListenerService::class.java)
      return flat.contains(cn.flattenToString()) || flat.contains(context.packageName)
    }

    fun openAccessSettingsIntent(): Intent =
      Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }

    fun openAccessSettings(context: Context) {
      runCatching { context.startActivity(openAccessSettingsIntent()) }
        .onFailure {
          runCatching {
            val fallback =
              Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
              ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(fallback)
          }
        }
    }
  }
}
