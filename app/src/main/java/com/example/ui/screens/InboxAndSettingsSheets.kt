package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BankAccountEntity
import com.example.data.model.CapturedAlertEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.SpendTag
import com.example.data.prefs.UserSettings
import com.example.domain.BudgetMathEngine
import com.example.domain.LedgerDateUtils
import com.example.service.UpiNotificationListenerService
import com.example.ui.components.LedgerCard
import com.example.ui.theme.LedgerMonoAmountStyle
import com.example.ui.theme.LocalLeakColors
import com.example.worker.LeakNotificationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertInboxSheet(
  alerts: List<CapturedAlertEntity>,
  categories: List<CategoryEntity>,
  bankAccounts: List<BankAccountEntity>,
  onConfirmAlert: (CapturedAlertEntity, Long, Long, Boolean, SpendTag, String) -> Unit,
  onDismissAlert: (Long) -> Unit,
  onOpenSettings: () -> Unit,
  onDismiss: () -> Unit,
) {
  val leakColors = LocalLeakColors.current
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val listenerEnabled = UpiNotificationListenerService.isAccessGranted(context)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text("UPI & BANK ALERT INBOX", style = MaterialTheme.typography.labelSmall, color = leakColors.mint)
          Text("1-Tap Confirmation", style = MaterialTheme.typography.headlineMedium)
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Filled.Close, contentDescription = "Close inbox")
        }
      }

      if (!listenerEnabled) {
        LedgerCard(borderColor = leakColors.amber.copy(alpha = 0.5f)) {
          Text(
            "Notification Listener is off",
            style = MaterialTheme.typography.titleMedium,
            color = leakColors.amber,
          )
          Spacer(Modifier.height(4.dp))
          Text(
            "Grant Notification Access to automatically capture GPay, PhonePe, Paytm, and bank debit alerts offline without SMS permissions.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(10.dp))
          OutlinedButton(
            onClick = {
              UpiNotificationListenerService.openAccessSettings(context)
            },
            modifier = Modifier.testTag("inbox_grant_listener_button"),
          ) {
            Text("Enable Notification Access")
          }
        }
      }

      if (alerts.isEmpty()) {
        LedgerCard {
          Text("Inbox is clear", style = MaterialTheme.typography.titleMedium)
          Spacer(Modifier.height(4.dp))
          Text(
            "Incoming UPI and bank debit notifications will queue here automatically for one-tap Need / Want / Waste confirmation.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(alerts, key = { it.id }) { alert ->
            AlertInboxItemCard(
              alert = alert,
              categories = categories,
              bankAccounts = bankAccounts,
              onConfirm = { catId, accountId, paidForPrimary, tag ->
                onConfirmAlert(
                  alert,
                  catId,
                  accountId,
                  paidForPrimary,
                  tag,
                  alert.parsedMerchant,
                )
              },
              onDismiss = { onDismissAlert(alert.id) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AlertInboxItemCard(
  alert: CapturedAlertEntity,
  categories: List<CategoryEntity>,
  bankAccounts: List<BankAccountEntity>,
  onConfirm: (Long, Long, Boolean, SpendTag) -> Unit,
  onDismiss: () -> Unit,
) {
  val leakColors = LocalLeakColors.current
  var selectedCatId by remember(alert.id) {
    mutableStateOf(
      alert.suggestedCategoryId
        ?: categories.firstOrNull { !it.isSavingsEnvelope }?.id
        ?: categories.firstOrNull()?.id
        ?: 0L
    )
  }
  var selectedAccountId by remember(alert.id, bankAccounts) {
    mutableStateOf(
      bankAccounts.firstOrNull { it.isPrimary }?.id ?: bankAccounts.firstOrNull()?.id ?: 1L
    )
  }
  var paidForPrimary by remember(alert.id) { mutableStateOf(true) }
  val selectedAccount = bankAccounts.firstOrNull { it.id == selectedAccountId }
  val isNonPrimary = selectedAccount != null && !selectedAccount.isPrimary

  LedgerCard(containerColor = leakColors.surfaceRaised) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(alert.parsedMerchant, style = MaterialTheme.typography.titleMedium)
        Text(
          LedgerDateUtils.formatDateTimeShort(alert.receivedAtMillis),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = BudgetMathEngine.formatRupees(alert.parsedAmountPaise),
        style = LedgerMonoAmountStyle,
        color = leakColors.amber,
      )
      IconButton(onClick = onDismiss) {
        Icon(Icons.Filled.Close, contentDescription = "Dismiss alert", tint = leakColors.mutedText)
      }
    }

    Spacer(Modifier.height(8.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      items(categories, key = { it.id }) { cat ->
        val selected = cat.id == selectedCatId
        Surface(
          onClick = { selectedCatId = cat.id },
          shape = RoundedCornerShape(8.dp),
          color = if (selected) leakColors.mintContainer else MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, if (selected) leakColors.mint else leakColors.border),
        ) {
          Text(
            text = cat.name,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) leakColors.mint else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }
    }

    if (bankAccounts.isNotEmpty()) {
      Spacer(Modifier.height(6.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(bankAccounts, key = { it.id }) { acc ->
          val selected = acc.id == selectedAccountId
          Surface(
            onClick = { selectedAccountId = acc.id },
            shape = RoundedCornerShape(8.dp),
            color = if (selected) leakColors.mintContainer else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, if (selected) leakColors.mint else leakColors.border),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                Icons.Filled.AccountBalance,
                contentDescription = acc.name,
                tint = if (selected) leakColors.mint else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(
                text = acc.name,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) leakColors.mint else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
      if (isNonPrimary) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Checkbox(checked = paidForPrimary, onCheckedChange = { paidForPrimary = it })
          Text(
            text = "Paid for Primary account",
            style = MaterialTheme.typography.bodySmall,
            color = leakColors.amber,
          )
        }
      }
    }

    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      SpendTag.entries.forEach { tag ->
        val (fg, bg) =
          when (tag) {
            SpendTag.NEED -> leakColors.mint to leakColors.mintContainer
            SpendTag.WANT -> leakColors.amber to leakColors.amberContainer
            SpendTag.WASTE -> leakColors.coral to leakColors.coralContainer
          }
        Surface(
          onClick = {
            onConfirm(
              selectedCatId,
              selectedAccountId,
              isNonPrimary && paidForPrimary,
              tag,
            )
          },
          shape = RoundedCornerShape(10.dp),
          color = bg,
          border = BorderStroke(1.dp, fg.copy(alpha = 0.5f)),
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(tag.name, style = MaterialTheme.typography.labelLarge, color = fg)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndBackupSheet(
  settings: UserSettings,
  onToggleDailyBalances: (Boolean) -> Unit,
  onToggleDarkTheme: (Boolean?) -> Unit,
  onSetImpulseThreshold: (Long) -> Unit,
  onSetDefaultWaitHours: (Int) -> Unit,
  onSetAutoCapture: (Boolean) -> Unit,
  onSetSundayReminder: (Boolean) -> Unit,
  onExportJson: (Uri) -> Unit,
  onImportJson: (Uri) -> Unit,
  onExportCsv: (Uri) -> Unit,
  onSelectAutoBackupTree: (Uri?) -> Unit,
  onDismiss: () -> Unit,
) {
  val leakColors = LocalLeakColors.current
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val listenerGranted = UpiNotificationListenerService.isAccessGranted(context)
  var notifGranted by remember {
    mutableStateOf(LeakNotificationHelper.hasNotificationPermission(context))
  }

  val notifLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      notifGranted = it
    }
  val exportJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) onExportJson(uri)
    }
  val importJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onImportJson(uri)
    }
  val exportCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      if (uri != null) onExportCsv(uri)
    }
  val folderPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) {
        val flags =
          Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        onSelectAutoBackupTree(uri)
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text("DISPLAY & AUTOMATION", style = MaterialTheme.typography.labelSmall, color = leakColors.mint)
          Text("Settings & Backups", style = MaterialTheme.typography.headlineMedium)
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Filled.Close, contentDescription = "Close settings")
        }
      }

      // Private Offline Status
      LedgerCard(borderColor = leakColors.mint.copy(alpha = 0.4f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.Shield, contentDescription = null, tint = leakColors.mint)
          Spacer(Modifier.width(10.dp))
          Column {
            Text("Private Offline Storage", style = MaterialTheme.typography.titleMedium)
            Text(
              "All balances, accounts, and ledger entries stay strictly on your device.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Notification Listener, Daily Balances & Habit Reminders
      LedgerCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = leakColors.amber)
          Spacer(Modifier.width(8.dp))
          Text("Display, Auto-Capture & Reminders", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Show daily bank balances on Today", style = MaterialTheme.typography.bodyLarge)
          Switch(checked = settings.showDailyBalances, onCheckedChange = onToggleDailyBalances)
        }
        Spacer(Modifier.height(8.dp))
        Column(modifier = Modifier.fillMaxWidth()) {
          Text("App Theme", style = MaterialTheme.typography.bodyLarge)
          Spacer(Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            val themeOptions = listOf(
              "System" to null,
              "Light" to false,
              "Dark" to true,
            )
            themeOptions.forEach { (label, value) ->
              val isSelected = settings.useDarkTheme == value
              Surface(
                onClick = { onToggleDarkTheme(value) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) leakColors.mintContainer else leakColors.surfaceRaised,
                border = BorderStroke(1.dp, if (isSelected) leakColors.mint else leakColors.border),
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("theme_option_$label"),
              ) {
                Box(
                  modifier = Modifier.padding(vertical = 10.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) leakColors.mint else MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }
          Text(
            text = when (settings.useDarkTheme) {
              null -> "Default: automatically follows your phone's system theme"
              true -> "Always dark appearance"
              false -> "Always light appearance"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, start = 2.dp),
          )
        }
        Spacer(Modifier.height(4.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Auto-capture UPI notifications", style = MaterialTheme.typography.bodyLarge)
          Switch(checked = settings.autoCaptureEnabled, onCheckedChange = onSetAutoCapture)
        }
        OutlinedButton(
          onClick = {
            UpiNotificationListenerService.openAccessSettings(context)
          },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            if (listenerGranted) "Notification Access: Granted"
            else "Grant Notification Listener Access"
          )
        }
        Spacer(Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("2-min Sunday Review reminder", style = MaterialTheme.typography.bodyLarge)
          Switch(checked = settings.sundayReminderEnabled, onCheckedChange = onSetSundayReminder)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifGranted) {
          OutlinedButton(
            onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Allow Post Notifications")
          }
        }
      }

      // Impulse Cooling-Off Settings
      LedgerCard {
        val thresholdRupees = (settings.impulseThresholdPaise / 100L).toFloat()
        Text(
          text = "Impulse Threshold: ${BudgetMathEngine.formatRupees(settings.impulseThresholdPaise)}",
          style = MaterialTheme.typography.titleMedium,
        )
        Slider(
          value = thresholdRupees.coerceIn(500f, 10000f),
          onValueChange = { value ->
            val rounded = ((value / 100f).toInt() * 100L) * 100L
            onSetImpulseThreshold(rounded)
          },
          valueRange = 500f..10000f,
        )
        Text("Default Cooling-Off Wait", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(24, 48, 72).forEach { hrs ->
            val selected = settings.defaultWaitHours == hrs
            Surface(
              onClick = { onSetDefaultWaitHours(hrs) },
              shape = RoundedCornerShape(10.dp),
              color = if (selected) leakColors.amberContainer else leakColors.surfaceRaised,
              border = BorderStroke(1.dp, if (selected) leakColors.amber else leakColors.border),
              modifier = Modifier.weight(1f),
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                Text("${hrs}h", color = if (selected) leakColors.amber else MaterialTheme.colorScheme.onSurface)
              }
            }
          }
        }
      }

      // Backups (SAF)
      LedgerCard {
        Text("Local Backups (Storage Access Framework)", style = MaterialTheme.typography.titleMedium)
        settings.lastBackupMillis?.let { ts ->
          Text(
            "Last backup: ${LedgerDateUtils.formatDateTimeShort(ts)}",
            style = MaterialTheme.typography.bodyMedium,
            color = leakColors.mint,
          )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = { exportJsonLauncher.launch("leak_backup.json") },
            colors = ButtonDefaults.buttonColors(containerColor = leakColors.mint, contentColor = MaterialTheme.colorScheme.onPrimary),
            modifier = Modifier.weight(1f).testTag("export_json_button"),
          ) {
            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Export JSON", fontWeight = FontWeight.Bold)
          }
          OutlinedButton(
            onClick = { importJsonLauncher.launch(arrayOf("application/json")) },
            modifier = Modifier.weight(1f).testTag("import_json_button"),
          ) {
            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Restore")
          }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = { exportCsvLauncher.launch("leak_transactions.csv") },
            modifier = Modifier.weight(1f),
          ) {
            Text("Export CSV")
          }
          OutlinedButton(
            onClick = { folderPickerLauncher.launch(null) },
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (settings.backupTreeUri != null) "Auto-Folder Set" else "Auto-Backup Dir")
          }
        }
      }
    }
  }
}
