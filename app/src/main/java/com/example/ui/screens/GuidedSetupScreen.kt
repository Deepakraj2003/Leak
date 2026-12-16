package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BankAccountEntity
import com.example.data.model.CategoryEntity
import com.example.domain.BudgetMathEngine
import com.example.domain.LedgerDateUtils
import com.example.service.UpiNotificationListenerService
import com.example.ui.components.AddBankAccountDialog
import com.example.ui.components.AddCategoryDialog
import com.example.ui.components.LedgerCard
import com.example.ui.components.iconForKey
import com.example.ui.theme.LedgerMonoAmountStyle
import com.example.ui.theme.LocalLeakColors
import com.example.worker.LeakNotificationHelper

@Composable
fun GuidedSetupScreen(
  yearMonth: String,
  categories: List<CategoryEntity>,
  bankAccounts: List<BankAccountEntity>,
  onAddCategory: (name: String, iconKey: String, colorHex: Long, isSavings: Boolean) -> Unit,
  onAddBankAccount: (name: String, isPrimary: Boolean, openingBalancePaise: Long) -> Unit,
  onCompleteSetup: (
    incomePaise: Long,
    workHours: Int,
    allocations: Map<Long, Long>,
    accountOpeningBalances: Map<Long, Long>,
    accountNames: Map<Long, String>,
    autoCaptureEnabled: Boolean,
  ) -> Unit,
) {
  val context = LocalContext.current
  val leakColors = LocalLeakColors.current
  var step by remember { mutableIntStateOf(0) }
  var incomeRupeesInput by remember { mutableStateOf("") }
  var workHoursInput by remember { mutableStateOf("160") }
  var showAddCategoryDialog by remember { mutableStateOf(false) }
  var showAddBankDialog by remember { mutableStateOf(false) }

  val allocationRupees = remember { mutableStateMapOf<Long, String>() }
  LaunchedEffect(categories) {
    categories.forEach { cat ->
      if (!allocationRupees.containsKey(cat.id)) allocationRupees[cat.id] = ""
    }
  }

  val accountNames = remember { mutableStateMapOf<Long, String>() }
  val accountOpeningRupees = remember { mutableStateMapOf<Long, String>() }
  LaunchedEffect(bankAccounts) {
    bankAccounts.forEach { acc ->
      if (!accountNames.containsKey(acc.id)) accountNames[acc.id] = acc.name
      if (!accountOpeningRupees.containsKey(acc.id)) accountOpeningRupees[acc.id] = ""
    }
  }

  var listenerGranted by remember {
    mutableStateOf(UpiNotificationListenerService.isAccessGranted(context))
  }
  var notifPermissionGranted by remember {
    mutableStateOf(LeakNotificationHelper.hasNotificationPermission(context))
  }
  val notifPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      notifPermissionGranted = granted
    }

  val incomePaise = (incomeRupeesInput.toDoubleOrNull() ?: 0.0).let { (it * 100.0).toLong() }
  val workHours = workHoursInput.toIntOrNull()?.coerceIn(20, 400) ?: 160
  val allocatedMapPaise =
    categories.associate { cat ->
      val rupees = allocationRupees[cat.id]?.toDoubleOrNull() ?: 0.0
      cat.id to (rupees * 100.0).toLong().coerceAtLeast(0L)
    }
  val openingBalanceMapPaise =
    bankAccounts.associate { acc ->
      val rupees = accountOpeningRupees[acc.id]?.toDoubleOrNull() ?: 0.0
      acc.id to (rupees * 100.0).toLong().coerceAtLeast(0L)
    }
  val totalAllocatedPaise = allocatedMapPaise.values.sum()
  val unassignedPaise = incomePaise - totalAllocatedPaise

  Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 20.dp),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = 600.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 20.dp),
      ) {
        Text(
          text = "LEAK · ${LedgerDateUtils.formatMonthLabel(yearMonth).uppercase()}",
          style = MaterialTheme.typography.labelSmall,
          color = leakColors.mint,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text =
            when (step) {
              0 -> "Income & starting balances"
              1 -> "Zero-based category split"
              else -> "Auto-capture & reminders"
            },
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(14.dp))

        AnimatedContent(targetState = step, label = "setup_step") { currentStep ->
          when (currentStep) {
            0 -> {
              Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Image(
                  painter = painterResource(id = R.drawable.img_empty_ledger),
                  contentDescription = "Leak offline ledger illustration",
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(148.dp)
                      .clip(RoundedCornerShape(18.dp)),
                  contentScale = ContentScale.Crop,
                )
                LedgerCard {
                  Text(
                    text = "100% offline. Private on-device ledger.",
                    style = MaterialTheme.typography.titleMedium,
                    color = leakColors.mint,
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text =
                      "Enter your monthly take-home income, work hours, and month-start balances across your bank accounts.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(modifier = Modifier.height(14.dp))
                  OutlinedTextField(
                    value = incomeRupeesInput,
                    onValueChange = { v ->
                      if (v.all { it.isDigit() || it == '.' }) incomeRupeesInput = v
                    },
                    label = { Text("Monthly income (₹)") },
                    placeholder = { Text("e.g. 60000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("setup_income_input"),
                  )
                  Spacer(modifier = Modifier.height(10.dp))
                  OutlinedTextField(
                    value = workHoursInput,
                    onValueChange = { v -> if (v.all { it.isDigit() }) workHoursInput = v },
                    label = { Text("Work hours per month") },
                    placeholder = { Text("160") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("setup_work_hours_input"),
                  )
                  if (incomePaise > 0L) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val hourly = BudgetMathEngine.computePaisePerWorkHour(incomePaise, workHours)
                    Text(
                      text = "1 hour of your work ≈ ${BudgetMathEngine.formatRupees(hourly)}",
                      style = MaterialTheme.typography.labelLarge,
                      color = leakColors.mint,
                    )
                  }
                }

                var isBankAccountsExpanded by remember { mutableStateOf(false) }
                LedgerCard {
                  Row(
                    modifier =
                      Modifier.fillMaxWidth().clickable {
                        isBankAccountsExpanded = !isBankAccountsExpanded
                      },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      modifier = Modifier.weight(1f),
                    ) {
                      Icon(
                        Icons.Filled.AccountBalance,
                        contentDescription = null,
                        tint = leakColors.mint,
                      )
                      Spacer(Modifier.width(8.dp))
                      Column {
                        Text(
                          "Bank Accounts & Opening Balance",
                          style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                          text =
                            if (isBankAccountsExpanded) "Tap to collapse"
                            else "${bankAccounts.size} accounts · Tap to expand & edit balances",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                    IconButton(
                      onClick = { isBankAccountsExpanded = !isBankAccountsExpanded },
                      modifier = Modifier.testTag("toggle_setup_bank_accounts_expanded"),
                    ) {
                      Icon(
                        imageVector =
                          if (isBankAccountsExpanded) Icons.Filled.ExpandLess
                          else Icons.Filled.ExpandMore,
                        contentDescription =
                          if (isBankAccountsExpanded) "Collapse accounts" else "Expand accounts",
                        tint = leakColors.mint,
                      )
                    }
                  }

                  AnimatedVisibility(visible = isBankAccountsExpanded) {
                    Column {
                      Spacer(Modifier.height(6.dp))
                      Text(
                        "Track daily balances and see how much other accounts pay for your primary spend account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Spacer(Modifier.height(10.dp))
                      bankAccounts.forEach { acc ->
                        Row(
                          modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                          horizontalArrangement = Arrangement.spacedBy(8.dp),
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          OutlinedTextField(
                            value = accountNames[acc.id].orEmpty(),
                            onValueChange = { accountNames[acc.id] = it },
                            label = {
                              Text(if (acc.isPrimary) "Primary Account" else "Other Bank")
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f),
                          )
                          OutlinedTextField(
                            value = accountOpeningRupees[acc.id].orEmpty(),
                            onValueChange = { v ->
                              if (v.all { it.isDigit() || it == '.' }) accountOpeningRupees[acc.id] = v
                            },
                            label = { Text("Balance (₹)") },
                            placeholder = { Text("0") },
                            singleLine = true,
                            textStyle = LedgerMonoAmountStyle,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                          )
                        }
                      }
                      Spacer(Modifier.height(8.dp))
                      OutlinedButton(
                        onClick = { showAddBankDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("setup_add_bank_button"),
                      ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Another Bank Account")
                      }
                    }
                  }
                }

                Button(
                  onClick = { step = 1 },
                  enabled = incomePaise > 0L,
                  modifier =
                    Modifier.fillMaxWidth().height(52.dp).testTag("setup_next_step_1"),
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = leakColors.mint,
                      contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                  Text("Assign Categories", fontWeight = FontWeight.Bold)
                }
              }
            }

            1 -> {
              Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val isZero = unassignedPaise == 0L
                val isOver = unassignedPaise < 0L
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(16.dp),
                  color =
                    when {
                      isZero -> leakColors.mintContainer
                      isOver -> leakColors.coralContainer
                      else -> leakColors.surfaceRaised
                    },
                  border =
                    BorderStroke(
                      1.dp,
                      when {
                        isZero -> leakColors.mint
                        isOver -> leakColors.coral
                        else -> leakColors.border
                      },
                    ),
                ) {
                  Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column {
                      Text(
                        text =
                          when {
                            isZero -> "ZERO-BASED READY"
                            isOver -> "OVER-ALLOCATED"
                            else -> "LEFT TO ASSIGN"
                          },
                        style = MaterialTheme.typography.labelSmall,
                        color =
                          when {
                            isZero -> leakColors.mint
                            isOver -> leakColors.coral
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                          },
                      )
                      Text(
                        text = BudgetMathEngine.formatRupees(unassignedPaise),
                        style = MaterialTheme.typography.headlineMedium,
                        color =
                          when {
                            isZero -> leakColors.mint
                            isOver -> leakColors.coral
                            else -> MaterialTheme.colorScheme.onSurface
                          },
                      )
                    }
                    if (unassignedPaise > 0L) {
                      val savingsCat = categories.firstOrNull { it.isSavingsEnvelope }
                      if (savingsCat != null) {
                        TextButton(
                          onClick = {
                            val current =
                              (allocationRupees[savingsCat.id]?.toDoubleOrNull() ?: 0.0)
                            val add = unassignedPaise / 100.0
                            allocationRupees[savingsCat.id] =
                              String.format(java.util.Locale.US, "%.0f", current + add)
                          },
                          modifier = Modifier.testTag("auto_assign_savings_button"),
                        ) {
                          Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = "Auto assign to savings",
                            tint = leakColors.mint,
                            modifier = Modifier.size(16.dp),
                          )
                          Spacer(Modifier.width(4.dp))
                          Text("Send to Savings", color = leakColors.mint)
                        }
                      }
                    }
                  }
                }

                categories.forEach { cat ->
                  val catColor = Color(cat.colorHex)
                  Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, leakColors.border),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Box(
                        modifier =
                          Modifier.size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(catColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                      ) {
                        Icon(
                          imageVector = iconForKey(cat.iconKey),
                          contentDescription = cat.name,
                          tint = catColor,
                          modifier = Modifier.size(18.dp),
                        )
                      }
                      Spacer(modifier = Modifier.width(12.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(cat.name, style = MaterialTheme.typography.titleMedium)
                        if (cat.isSavingsEnvelope) {
                          Text(
                            "Savings envelope",
                            style = MaterialTheme.typography.labelSmall,
                            color = leakColors.mint,
                          )
                        }
                      }
                      OutlinedTextField(
                        value = allocationRupees[cat.id].orEmpty(),
                        onValueChange = { v ->
                          if (v.all { it.isDigit() || it == '.' }) allocationRupees[cat.id] = v
                        },
                        prefix = { Text("₹") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        textStyle = LedgerMonoAmountStyle,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(128.dp).testTag("alloc_input_${cat.id}"),
                      )
                    }
                  }
                }

                OutlinedButton(
                  onClick = { showAddCategoryDialog = true },
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("setup_add_category"),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Add Custom Category")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                  OutlinedButton(
                    onClick = { step = 0 },
                    modifier = Modifier.weight(1f).height(50.dp),
                  ) {
                    Text("Back")
                  }
                  Button(
                    onClick = { step = 2 },
                    enabled = unassignedPaise == 0L,
                    modifier =
                      Modifier.weight(1.6f).height(50.dp).testTag("setup_next_step_2"),
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = leakColors.mint,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                      ),
                  ) {
                    Text(
                      if (unassignedPaise == 0L) "Continue" else "Assign ₹0 Left",
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }

            else -> {
              Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                LedgerCard {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                      imageVector = Icons.Filled.NotificationsActive,
                      contentDescription = "UPI Notification Capture",
                      tint = leakColors.mint,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                      "Optional UPI Alert Inbox",
                      style = MaterialTheme.typography.titleMedium,
                    )
                  }
                  Spacer(Modifier.height(8.dp))
                  Text(
                    text =
                      "Leak never requests SMS permissions. You can optionally let it queue UPI & bank debit notifications locally for 1-tap confirmation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(Modifier.height(12.dp))
                  OutlinedButton(
                    onClick = {
                      UpiNotificationListenerService.openAccessSettings(context)
                      listenerGranted = UpiNotificationListenerService.isAccessGranted(context)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("enable_listener_button"),
                  ) {
                    if (listenerGranted) {
                      Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = "Enabled",
                        tint = leakColors.mint,
                      )
                      Spacer(Modifier.width(6.dp))
                      Text("Notification Access Enabled", color = leakColors.mint)
                    } else {
                      Text("Enable Notification Listener (Optional)")
                    }
                  }

                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                      onClick = {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                      },
                      modifier = Modifier.fillMaxWidth().testTag("enable_notif_button"),
                    ) {
                      Text(
                        if (notifPermissionGranted) "Habit Reminders Enabled"
                        else "Allow Habit & Wishlist Reminders"
                      )
                    }
                  }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                  OutlinedButton(
                    onClick = { step = 1 },
                    modifier = Modifier.weight(1f).height(52.dp),
                  ) {
                    Text("Back")
                  }
                  Button(
                    onClick = {
                      listenerGranted = UpiNotificationListenerService.isAccessGranted(context)
                      onCompleteSetup(
                        incomePaise,
                        workHours,
                        allocatedMapPaise,
                        openingBalanceMapPaise,
                        accountNames.toMap(),
                        listenerGranted,
                      )
                    },
                    modifier =
                      Modifier.weight(1.6f).height(52.dp).testTag("finish_setup_button"),
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = leakColors.mint,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                      ),
                  ) {
                    Text("Open My Ledger", fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showAddCategoryDialog) {
    AddCategoryDialog(
      onDismiss = { showAddCategoryDialog = false },
      onConfirm = { name, iconKey, colorHex, isSavings ->
        onAddCategory(name, iconKey, colorHex, isSavings)
        showAddCategoryDialog = false
      },
    )
  }

  if (showAddBankDialog) {
    AddBankAccountDialog(
      onDismiss = { showAddBankDialog = false },
      onConfirm = { name, isPrimary, openingBalancePaise ->
        onAddBankAccount(name, isPrimary, openingBalancePaise)
        showAddBankDialog = false
      },
    )
  }
}
