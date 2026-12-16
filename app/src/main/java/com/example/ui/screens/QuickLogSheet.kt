package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BankAccountEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.SpendTag
import com.example.domain.BudgetMathEngine
import com.example.domain.LedgerDateUtils
import com.example.ui.components.AddCategoryDialog
import com.example.ui.components.WrapRow
import com.example.ui.components.iconForKey
import com.example.ui.theme.LedgerHeroNumberStyle
import com.example.ui.theme.LedgerMonoAmountStyle
import com.example.ui.theme.LocalLeakColors
import java.util.Calendar
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickLogSheet(
  categories: List<CategoryEntity>,
  bankAccounts: List<BankAccountEntity>,
  recentMerchants: List<String>,
  incomePaise: Long,
  workHoursPerMonth: Int,
  impulseThresholdPaise: Long,
  defaultWaitHours: Int,
  selectedYearMonth: String,
  onDismiss: () -> Unit,
  onAddCategory: (name: String, iconKey: String, colorHex: Long, isSavings: Boolean) -> Unit,
  onLogExpense: (
    amountPaise: Long,
    categoryId: Long,
    accountId: Long,
    paidForPrimary: Boolean,
    tag: SpendTag,
    merchant: String,
    note: String,
    timestampMillis: Long,
  ) -> Unit,
  onParkOnWishlist: (
    title: String,
    amountPaise: Long,
    categoryId: Long,
    intendedTag: SpendTag,
    waitHours: Int,
  ) -> Unit,
) {
  val leakColors = LocalLeakColors.current
  val haptics = LocalHapticFeedback.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var rawAmount by remember { mutableStateOf("") }
  var selectedTimestamp by remember { mutableStateOf(System.currentTimeMillis()) }
  var showDatePicker by remember { mutableStateOf(false) }
  var selectedCategoryId by remember(categories) {
    mutableStateOf(
      categories.firstOrNull { !it.isSavingsEnvelope }?.id ?: categories.firstOrNull()?.id ?: 0L
    )
  }
  var selectedAccountId by remember(bankAccounts) {
    mutableStateOf(
      bankAccounts.firstOrNull { it.isPrimary }?.id ?: bankAccounts.firstOrNull()?.id ?: 1L
    )
  }
  var paidForPrimary by remember { mutableStateOf(true) }
  var selectedTag by remember { mutableStateOf(SpendTag.NEED) }
  var merchant by remember { mutableStateOf("") }
  var note by remember { mutableStateOf("") }
  var showImpulseGate by remember { mutableStateOf(false) }
  var showAddCategoryDialog by remember { mutableStateOf(false) }
  var chosenWaitHours by remember { mutableIntStateOf(defaultWaitHours) }

  val selectedAccount = bankAccounts.firstOrNull { it.id == selectedAccountId }
  val isNonPrimarySelected = selectedAccount != null && !selectedAccount.isPrimary
  val effectivePaidForPrimary = isNonPrimarySelected && paidForPrimary

  val amountPaise =
    ((rawAmount.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
  val hoursOfWork = BudgetMathEngine.computeHoursOfWork(amountPaise, incomePaise, workHoursPerMonth)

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
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (showImpulseGate) {
        // Cooling-off Impulse Gate
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.HourglassTop,
            contentDescription = "Cooling-off timer",
            tint = leakColors.amber,
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = "IMPULSE COOLING-OFF GATE",
            style = MaterialTheme.typography.labelSmall,
            color = leakColors.amber,
          )
        }
        Text(
          text =
            "Pause ${BudgetMathEngine.formatRupees(amountPaise)} for 24–72 hours?",
          style = MaterialTheme.typography.headlineMedium,
        )
        Text(
          text =
            "This ${selectedTag.name.lowercase()} exceeds your ${BudgetMathEngine.formatRupees(impulseThresholdPaise)} threshold" +
              if (hoursOfWork > 0.0) " (${BudgetMathEngine.formatHoursOfWork(hoursOfWork)})." else ".",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(24, 48, 72).forEach { hrs ->
            val selected = chosenWaitHours == hrs
            Surface(
              onClick = { chosenWaitHours = hrs },
              shape = RoundedCornerShape(12.dp),
              color = if (selected) leakColors.amberContainer else leakColors.surfaceRaised,
              border =
                BorderStroke(1.dp, if (selected) leakColors.amber else leakColors.border),
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 12.dp)) {
                Text(
                  text = "${hrs}h wait",
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) leakColors.amber else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
        Button(
          onClick = {
            onParkOnWishlist(
              merchant.ifBlank { "Impulse Purchase" },
              amountPaise,
              selectedCategoryId,
              selectedTag,
              chosenWaitHours,
            )
            onDismiss()
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = leakColors.amber,
              contentColor = MaterialTheme.colorScheme.onSecondary,
            ),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("park_wishlist_button"),
        ) {
          Text("Park on Wishlist (${chosenWaitHours}h)", fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
          onClick = {
            onLogExpense(
              amountPaise,
              selectedCategoryId,
              selectedAccountId,
              effectivePaidForPrimary,
              selectedTag,
              merchant,
              note,
              selectedTimestamp,
            )
            onDismiss()
          },
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("override_impulse_button"),
        ) {
          Text("Already bought — Log now")
        }
        TextButton(
          onClick = { showImpulseGate = false },
          modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
          Text("Back to edit")
        }
      } else {
        // 3-Tap Expense Logger
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "3-TAP LOGGER",
              style = MaterialTheme.typography.labelSmall,
              color = leakColors.mint,
            )
            Text(
              text = if (rawAmount.isEmpty()) "₹0" else "₹$rawAmount",
              style = LedgerHeroNumberStyle,
              color =
                when (selectedTag) {
                  SpendTag.NEED -> leakColors.mint
                  SpendTag.WANT -> leakColors.amber
                  SpendTag.WASTE -> leakColors.coral
                },
              modifier = Modifier.testTag("quick_log_amount_display"),
            )
          }
          if (selectedTag != SpendTag.NEED && hoursOfWork > 0.0) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = leakColors.amberContainer,
              border = BorderStroke(1.dp, leakColors.amber.copy(alpha = 0.5f)),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  Icons.Filled.WorkHistory,
                  contentDescription = "Hours of work",
                  tint = leakColors.amber,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = BudgetMathEngine.formatHoursOfWork(hoursOfWork),
                  style = MaterialTheme.typography.labelSmall,
                  color = leakColors.amber,
                )
              }
            }
          }
        }

        // Category Picker + "+ New" chip
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          contentPadding = PaddingValues(vertical = 2.dp),
        ) {
          items(categories, key = { it.id }) { cat ->
            val selected = cat.id == selectedCategoryId
            val catColor = Color(cat.colorHex)
            Surface(
              onClick = { selectedCategoryId = cat.id },
              shape = RoundedCornerShape(12.dp),
              color = if (selected) catColor.copy(alpha = 0.22f) else leakColors.surfaceRaised,
              border = BorderStroke(1.dp, if (selected) catColor else leakColors.border),
              modifier = Modifier.minimumInteractiveComponentSize().testTag("quick_cat_${cat.id}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = iconForKey(cat.iconKey),
                  contentDescription = cat.name,
                  tint = catColor,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = cat.name,
                  style = MaterialTheme.typography.labelLarge,
                  color =
                    if (selected) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
          item {
            Surface(
              onClick = { showAddCategoryDialog = true },
              shape = RoundedCornerShape(12.dp),
              color = leakColors.surfaceRaised,
              border = BorderStroke(1.dp, leakColors.mint.copy(alpha = 0.6f)),
              modifier = Modifier.minimumInteractiveComponentSize().testTag("quick_log_add_category"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Filled.Add,
                  contentDescription = "Add category",
                  tint = leakColors.mint,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                  text = "New",
                  style = MaterialTheme.typography.labelLarge,
                  color = leakColors.mint,
                )
              }
            }
          }
        }

        // Bank Account Picker
        if (bankAccounts.isNotEmpty()) {
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
          ) {
            items(bankAccounts, key = { it.id }) { acc ->
              val selected = acc.id == selectedAccountId
              Surface(
                onClick = { selectedAccountId = acc.id },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) leakColors.mintContainer else leakColors.surfaceRaised,
                border = BorderStroke(1.dp, if (selected) leakColors.mint else leakColors.border),
                modifier = Modifier.minimumInteractiveComponentSize().testTag("quick_bank_${acc.id}"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Filled.AccountBalance,
                    contentDescription = acc.name,
                    tint = if (selected) leakColors.mint else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                  )
                  Spacer(Modifier.width(6.dp))
                  Text(
                    text = acc.name,
                    style = MaterialTheme.typography.labelLarge,
                    color =
                      if (selected) leakColors.mint else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }

          if (isNonPrimarySelected) {
            Surface(
              onClick = { paidForPrimary = !paidForPrimary },
              shape = RoundedCornerShape(12.dp),
              color =
                if (paidForPrimary) leakColors.amberContainer.copy(alpha = 0.45f)
                else leakColors.surfaceRaised,
              border =
                BorderStroke(
                  1.dp,
                  if (paidForPrimary) leakColors.amber else leakColors.border,
                ),
              modifier = Modifier.fillMaxWidth().testTag("paid_for_primary_toggle"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = paidForPrimary,
                  onCheckedChange = { paidForPrimary = it },
                )
                Spacer(Modifier.width(4.dp))
                Text(
                  text = "Paid on behalf of Primary account (track to repay)",
                  style = MaterialTheme.typography.bodyMedium,
                  color =
                    if (paidForPrimary) leakColors.amber
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        // Transaction Date with Calendar Icon Picker
        Surface(
          onClick = { showDatePicker = true },
          shape = RoundedCornerShape(12.dp),
          color = leakColors.surfaceRaised,
          border = BorderStroke(1.dp, leakColors.border),
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("date_picker_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Filled.CalendarMonth,
              contentDescription = "Select date",
              tint = leakColors.mint,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "TRANSACTION DATE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = if (LedgerDateUtils.isToday(selectedTimestamp)) {
                  "Today (${LedgerDateUtils.formatDateShort(selectedTimestamp)})"
                } else {
                  LedgerDateUtils.formatDateShort(selectedTimestamp)
                },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        if (showDatePicker) {
          val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedTimestamp)
          DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
              TextButton(
                onClick = {
                  datePickerState.selectedDateMillis?.let { millis ->
                    selectedTimestamp = millis
                  }
                  showDatePicker = false
                }
              ) {
                Text("OK")
              }
            },
            dismissButton = {
              TextButton(onClick = { showDatePicker = false }) {
                Text("Cancel")
              }
            }
          ) {
            DatePicker(state = datePickerState)
          }
        }

        // Need / Want / Waste Tag
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          SpendTag.entries.forEach { tag ->
            val selected = tag == selectedTag
            val (fg, bg) =
              when (tag) {
                SpendTag.NEED -> leakColors.mint to leakColors.mintContainer
                SpendTag.WANT -> leakColors.amber to leakColors.amberContainer
                SpendTag.WASTE -> leakColors.coral to leakColors.coralContainer
              }
            Surface(
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedTag = tag
              },
              shape = RoundedCornerShape(12.dp),
              color = if (selected) bg else leakColors.surfaceRaised,
              border = BorderStroke(1.dp, if (selected) fg else leakColors.border),
              modifier =
                Modifier.weight(1f).minimumInteractiveComponentSize().testTag("tag_pill_${tag.name}"),
            ) {
              Box(
                modifier = Modifier.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = tag.name,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) fg else MaterialTheme.colorScheme.onSurfaceVariant,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }

        OutlinedTextField(
          value = merchant,
          onValueChange = { merchant = it },
          label = { Text("Merchant / item (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("quick_log_merchant_input"),
        )

        if (recentMerchants.isNotEmpty()) {
          WrapRow(
            horizontalGap = 6.dp,
            verticalGap = 6.dp,
          ) {
            recentMerchants.take(5).forEach { m ->
              Surface(
                onClick = { merchant = m },
                shape = RoundedCornerShape(8.dp),
                color = leakColors.surfaceRaised,
                border = BorderStroke(1.dp, leakColors.border),
              ) {
                Text(
                  text = m,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                )
              }
            }
          }
        }

        // Custom Numeric Keypad
        val keys =
          listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf(".", "0", "DEL"),
          )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          keys.forEach { row ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              row.forEach { key ->
                Surface(
                  onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    when (key) {
                      "DEL" -> if (rawAmount.isNotEmpty()) rawAmount = rawAmount.dropLast(1)
                      "." ->
                        if (!rawAmount.contains(".")) {
                          rawAmount = if (rawAmount.isEmpty()) "0." else "$rawAmount."
                        }
                      else -> {
                        val dotIndex = rawAmount.indexOf('.')
                        val decimalsOk = dotIndex == -1 || rawAmount.length - dotIndex <= 2
                        if (decimalsOk && rawAmount.length < 9) {
                          rawAmount = if (rawAmount == "0") key else rawAmount + key
                        }
                      }
                    }
                  },
                  shape = RoundedCornerShape(12.dp),
                  color = leakColors.surfaceRaised,
                  modifier =
                    Modifier.weight(1f)
                      .height(48.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .testTag("keypad_$key"),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    if (key == "DEL") {
                      Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Backspace",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                      )
                    } else {
                      Text(
                        text = key,
                        style = LedgerMonoAmountStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                    }
                  }
                }
              }
            }
          }
        }

        Button(
          onClick = {
            if (selectedTag != SpendTag.NEED && amountPaise > impulseThresholdPaise) {
              showImpulseGate = true
            } else {
              onLogExpense(
                amountPaise,
                selectedCategoryId,
                selectedAccountId,
                effectivePaidForPrimary,
                selectedTag,
                merchant,
                note,
                selectedTimestamp,
              )
              onDismiss()
            }
          },
          enabled = amountPaise > 0L && selectedCategoryId > 0L,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = leakColors.mint,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("submit_quick_log_button"),
        ) {
          Text(
            text =
              if (selectedTag != SpendTag.NEED && amountPaise > impulseThresholdPaise) {
                "Review Impulse Buy"
              } else {
                "Log Expense"
              },
            fontWeight = FontWeight.Bold,
          )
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
}
