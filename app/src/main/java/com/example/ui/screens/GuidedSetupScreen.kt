package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import com.example.data.model.CategoryEntity
import com.example.domain.BudgetMathEngine
import com.example.domain.LedgerDateUtils
import com.example.service.UpiNotificationListenerService
import com.example.ui.components.LedgerCard
import com.example.ui.components.iconForKey
import com.example.ui.theme.LedgerMonoAmountStyle
import com.example.ui.theme.LocalLeakColors
import com.example.worker.LeakNotificationHelper

@Composable
fun GuidedSetupScreen(
  yearMonth: String,
  categories: List<CategoryEntity>,
  onCompleteSetup: (
    incomePaise: Long,
    workHours: Int,
    allocations: Map<Long, Long>,
    autoCaptureEnabled: Boolean,
  ) -> Unit,
) {
  val context = LocalContext.current
  val leakColors = LocalLeakColors.current
  var step by remember { mutableIntStateOf(0) }
  var incomeRupeesInput by remember { mutableStateOf("") }
  var workHoursInput by remember { mutableStateOf("160") }

  val allocationRupees = remember { mutableStateMapOf<Long, String>() }
  LaunchedEffect(categories) {
    categories.forEach { cat ->
      if (!allocationRupees.containsKey(cat.id)) allocationRupees[cat.id] = ""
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
  val totalAllocatedPaise = allocatedMapPaise.values.sum()
  val unassignedPaise = incomePaise - totalAllocatedPaise

  Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 20.dp),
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
              0 -> "Give every rupee a job"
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
              Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Image(
                  painter = painterResource(id = R.drawable.img_empty_ledger),
                  contentDescription = "Leak offline ledger illustration",
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(160.dp)
                      .clip(RoundedCornerShape(18.dp)),
                  contentScale = ContentScale.Crop,
                )
                LedgerCard {
                  Text(
                    text = "100% offline. SQLCipher encrypted.",
                    style = MaterialTheme.typography.titleMedium,
                    color = leakColors.mint,
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text =
                      "Start with your monthly take-home income and working hours. Leak translates every impulse Want into hours of work so leaks stand out immediately.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(modifier = Modifier.height(16.dp))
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
                  Spacer(modifier = Modifier.height(12.dp))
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
                    Spacer(modifier = Modifier.height(10.dp))
                    val hourly = BudgetMathEngine.computePaisePerWorkHour(incomePaise, workHours)
                    Text(
                      text = "1 hour of your work ≈ ${BudgetMathEngine.formatRupees(hourly)}",
                      style = MaterialTheme.typography.labelLarge,
                      color = leakColors.mint,
                    )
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
                      "Play Store-Compliant UPI Inbox",
                      style = MaterialTheme.typography.titleMedium,
                    )
                  }
                  Spacer(Modifier.height(8.dp))
                  Text(
                    text =
                      "Leak never requests SMS permissions. Instead, it optionally listens to UPI & bank push notifications locally so you can confirm expenses in 1 tap.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(Modifier.height(12.dp))
                  OutlinedButton(
                    onClick = {
                      context.startActivity(UpiNotificationListenerService.openAccessSettingsIntent())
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
}
