package com.example.worker

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.LeakAppGraph
import com.example.domain.BudgetMathEngine
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

class LeakHabitWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val graph = LeakAppGraph.get(applicationContext)
    val repo = graph.repository
    val settings = graph.settingsRepository.settingsFlow.first()
    val now = System.currentTimeMillis()

    // 1. Recurring rules & storage maintenance
    repo.processDueRecurringRules(now)
    repo.pruneOldResolvedAlerts(now)

    // 2. Cooling-off wishlist timer unlock check
    val newlyUnlocked = repo.refreshReadyWishlistItems(now)
    if (newlyUnlocked > 0) {
      LeakNotificationHelper.postHabitNotification(
        context = applicationContext,
        notificationId = 3101,
        title = "Cooling-off timer finished",
        body =
          "$newlyUnlocked impulse item(s) waited out the timer. Decide whether to buy or bank the savings.",
        target = LeakNotificationHelper.TARGET_HABITS,
      )
    }

    // 3. 3-day "Worth it?" check-in prompt
    val dueWorthIt = graph.database.leakDao().getDueWorthItTransactions(now)
    if (dueWorthIt.isNotEmpty()) {
      val firstItem = dueWorthIt.first()
      LeakNotificationHelper.postHabitNotification(
        context = applicationContext,
        notificationId = 3102,
        title = "Worth it? (${dueWorthIt.size} check-in)",
        body =
          "3 days ago you spent ${BudgetMathEngine.formatRupees(firstItem.amountPaise)} at ${firstItem.merchantName}. Was it worth it?",
        target = LeakNotificationHelper.TARGET_HABITS,
      )
    }

    // 4. 2-minute Sunday Review reminder
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    if (settings.sundayReminderEnabled && cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
      val review = repo.generateOrGetSundayReview(now)
      if (!review.applied) {
        LeakNotificationHelper.postHabitNotification(
          context = applicationContext,
          notificationId = 3103,
          title = "2-Minute Sunday Review Ready",
          body = "See your biggest leak, one win, and one action for next month's budget.",
          target = LeakNotificationHelper.TARGET_HABITS,
        )
      }
    }

    // 5. Periodic auto-backup to SAF folder if configured and > 24h since last backup
    val treeUriStr = settings.backupTreeUri
    val lastBackup = settings.lastBackupMillis ?: 0L
    if (!treeUriStr.isNullOrBlank() && now - lastBackup > 24L * 60L * 60L * 1000L) {
      runCatching {
        val treeUri = Uri.parse(treeUriStr)
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val dirUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        val fileUri =
          DocumentsContract.createDocument(
            applicationContext.contentResolver,
            dirUri,
            "application/json",
            "leak_auto_backup.json",
          )
        if (fileUri != null) {
          graph.backupManager.exportJsonToUri(fileUri).onSuccess {
            graph.settingsRepository.setLastBackupMillis(now)
          }
        }
      }
    }

    return Result.success()
  }
}

object LeakScheduler {
  private const val WORK_NAME = "leak_habit_periodic_worker"

  fun schedulePeriodicHabits(context: Context) {
    val constraints = Constraints.Builder().setRequiresBatteryNotLow(true).build()
    val request =
      PeriodicWorkRequestBuilder<LeakHabitWorker>(24, TimeUnit.HOURS)
        .setConstraints(constraints)
        .build()
    WorkManager.getInstance(context.applicationContext)
      .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
  }
}
