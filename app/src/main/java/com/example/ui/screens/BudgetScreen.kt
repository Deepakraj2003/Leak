package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BankAccountEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.SpendTag
import com.example.domain.BudgetMathEngine
import com.example.domain.LedgerDateUtils
import com.example.ui.LeakUiState
import com.example.ui.components.AddBankAccountDialog
import com.example.ui.components.AddCategoryDialog
import com.example.ui.components.LedgerCard
import com.example.ui.components.MonthSwitcherBar
import com.example.ui.components.TagPill
import com.example.ui.components.TransferMoneyDialog
import com.example.ui.components.iconForKey
import com.example.ui.theme.LedgerMonoAmountStyle
import com.example.ui.theme.LocalLeakColors
import kotlin.math.roundToLong

@Composable
fun BudgetScreen(
  state: LeakUiState,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onSaveBudget: (incomePaise: Long, workHours: Int, allocations: Map<Long, Long>) -> Unit,
  onSaveBankAccountsAndBalances: (
    accountNames: Map<Long, String>,
    openingBalances: Map<Long, Long>,
  ) -> Unit,
  onAddBankAccount: (name: String, isPrimary: Boolean, openingBalancePaise: Long) -> Unit,
  onArchiveBankAccount: (Long) -> Unit,
  onLogTransfer: (fromId: Long, toId: Long, amountPaise: Long, note: String) -> Unit,
  onDeleteTransfer: (Long) -> Unit,
  onCopyPreviousMonth: () -> Unit,
  onAddCategory: (name: String, iconKey: String, colorHex: Long, isSavings: Boolean) -> Unit,
  onOpenCategoryDetail: (Long) -> Unit,
  onSaveRecurringRule: (
    title: String,
    amountPaise: Long,
    catId: Long,
    accountId: Long,
    tag: SpendTag,
    day: Int,
  ) -> Unit,
  onDeleteRecurringRule: (Long) -> Unit,
) {
  val leakColors = LocalLeakColors.current

  var incomeText by remember(state.selectedYearMonth, state.currentMonthConfig) {
    mutableStateOf(
      state.currentMonthConfig?.incomePaise?.let {
        if (it > 0L) (it / 100L).toString() else ""
      }.orEmpty()
    )
  }
  var workHoursText by remember(state.selectedYearMonth, state.currentMonthConfig) {
    mutableStateOf((state.currentMonthConfig?.workHoursPerMonth ?: 160).toString())
  }

  val allocInputs = remember(state.selectedYearMonth) { mutableStateMapOf<Long, String>() }
  LaunchedEffect(state.selectedYearMonth, state.allocations, state.categories) {
    val map = state.allocations.associateBy { it.categoryId }
    state.categories.forEach { cat ->
      val paise = map[cat.id]?.allocatedPaise ?: 0L
      if (!allocInputs.containsKey(cat.id) || state.allocations.isNotEmpty()) {
        allocInputs[cat.id] = if (paise > 0L) (paise / 100L).toString() else ""
      }
    }
  }

  val accountNameInputs = remember { mutableStateMapOf<Long, String>() }
  val accountOpeningInputs = remember(state.selectedYearMonth) { mutableStateMapOf<Long, String>() }
  LaunchedEffect(state.selectedYearMonth, state.bankAccounts, state.accountBalances) {
    val summaryByAcc = state.accountBalances.associateBy { it.account.id }
    state.bankAccounts.forEach { acc ->
      if (!accountNameInputs.containsKey(acc.id)) {
        accountNameInputs[acc.id] = acc.name
      }
      val effectiveOpening = summaryByAcc[acc.id]?.openingBalancePaise ?: 0L
      if (!accountOpeningInputs.containsKey(acc.id) || effectiveOpening > 0L) {
        accountOpeningInputs[acc.id] =
          if (effectiveOpening != 0L) (effectiveOpening / 100L).toString() else ""
      }
    }
  }

  var showAddCategoryDialog by remember { mutableStateOf(false) }
  var showAddRecurringDialog by remember { mutableStateOf(false) }
  var showAddBankDialog by remember { mutableStateOf(false) }
  var showTransferDialog by remember { mutableStateOf(false) }

  val incomePaise = ((incomeText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
  val workHours = workHoursText.toIntOrNull()?.coerceIn(20, 400) ?: 160
  val allocMapPaise =
    state.categories.associate { cat ->
      val r = allocInputs[cat.id]?.toDoubleOrNull() ?: 0.0
      cat.id to (r * 100.0).roundToLong().coerceAtLeast(0L)
    }
  val totalAllocated = allocMapPaise.values.sum()
  val unassignedPaise = incomePaise - totalAllocated
  val summaryMap = state.categorySummaries.associateBy { it.category.id }
  val accountMap = state.bankAccounts.associateBy { it.id }

  val totalPlannedTable = state.categories.sumOf { allocMapPaise[it.id] ?: 0L }
  val totalActualTable = state.categories.sumOf { summaryMap[it.id]?.spentPaise ?: 0L }
  val totalDiffTable = totalPlannedTable - totalActualTable

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Column {
          Text(
            text = "ZERO-BASED PLANNER",
            style = MaterialTheme.typography.labelSmall,
            color = leakColors.mint,
          )
          Text(
            text = "Monthly Envelopes",
            style = MaterialTheme.typography.headlineMedium,
          )
        }
      }

      item {
        MonthSwitcherBar(
          yearMonth = state.selectedYearMonth,
          onPrevious = onPreviousMonth,
          onNext = onNextMonth,
        )
      }

      // Excel-style Planned | Actual | Diff. Summary Table
      item {
        LedgerCard(modifier = Modifier.testTag("planned_actual_diff_table")) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                Icons.Filled.TableChart,
                contentDescription = null,
                tint = leakColors.mint,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text("Expenses Sheet (Planned vs Actual)", style = MaterialTheme.typography.titleMedium)
            }
            Text(
              text = "Tap row",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(Modifier.height(10.dp))

          // Column Headers
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              "Category",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1.3f),
            )
            Text(
              "Planned",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.End,
              modifier = Modifier.weight(1f),
            )
            Text(
              "Actual",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.End,
              modifier = Modifier.weight(1f),
            )
            Text(
              "Diff.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.End,
              modifier = Modifier.weight(1f),
            )
          }

          // Totals Row
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(leakColors.surfaceRaised)
                .padding(horizontal = 6.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              "Totals",
              style = MaterialTheme.typography.bodyMedium,
              fontStyle = FontStyle.Italic,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1.3f),
            )
            Text(
              BudgetMathEngine.formatRupees(totalPlannedTable),
              style = MaterialTheme.typography.labelMedium,
              textAlign = TextAlign.End,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            Text(
              BudgetMathEngine.formatRupees(totalActualTable),
              style = MaterialTheme.typography.labelMedium,
              textAlign = TextAlign.End,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            val totalDiffColor =
              when {
                totalDiffTable > 0L -> leakColors.mint
                totalDiffTable < 0L -> leakColors.coral
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              }
            Text(
              formatSignedDiff(totalDiffTable),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.End,
              color = totalDiffColor,
              modifier = Modifier.weight(1f),
            )
          }

          Spacer(Modifier.height(4.dp))
          HorizontalDivider(color = leakColors.border)
          Spacer(Modifier.height(4.dp))

          // Per-category rows
          state.categories.forEachIndexed { idx, cat ->
            val planned = allocMapPaise[cat.id] ?: 0L
            val actual = summaryMap[cat.id]?.spentPaise ?: 0L
            val diff = planned - actual
            val diffColor =
              when {
                diff > 0L -> leakColors.mint
                diff < 0L -> leakColors.coral
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              }
            Surface(
              onClick = { onOpenCategoryDetail(cat.id) },
              color = if (idx % 2 == 0) leakColors.surfaceRaised.copy(alpha = 0.45f) else Color.Transparent,
              shape = RoundedCornerShape(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = cat.name,
                  style = MaterialTheme.typography.bodyMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1.3f),
                )
                Text(
                  text = BudgetMathEngine.formatRupees(planned),
                  style = MaterialTheme.typography.labelMedium,
                  textAlign = TextAlign.End,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = BudgetMathEngine.formatRupees(actual),
                  style = MaterialTheme.typography.labelMedium,
                  textAlign = TextAlign.End,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = formatSignedDiff(diff),
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  textAlign = TextAlign.End,
                  color = diffColor,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }

      // Bank Accounts & Month-Start Opening Balances Card
      if (state.bankAccounts.isNotEmpty()) {
        val balanceSummaryMap = state.accountBalances.associateBy { it.account.id }
        item {
          var isBankAccountsExpanded by remember { mutableStateOf(false) }
          LedgerCard(modifier = Modifier.testTag("bank_accounts_editor_card")) {
            Row(
              modifier =
                Modifier.fillMaxWidth().clickable {
                  isBankAccountsExpanded = !isBankAccountsExpanded
                },
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                  Icons.Filled.AccountBalance,
                  contentDescription = null,
                  tint = leakColors.mint,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column {
                  Text("Bank Accounts & Balances", style = MaterialTheme.typography.titleMedium)
                  Text(
                    text =
                      if (isBankAccountsExpanded) "Tap to collapse"
                      else "${state.bankAccounts.size} accounts · Tap to expand & edit",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              IconButton(
                onClick = { isBankAccountsExpanded = !isBankAccountsExpanded },
                modifier = Modifier.testTag("toggle_budget_bank_accounts_expanded"),
              ) {
                Icon(
                  imageVector =
                    if (isBankAccountsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                  contentDescription =
                    if (isBankAccountsExpanded) "Collapse accounts" else "Expand accounts",
                  tint = leakColors.mint,
                )
              }
            }

            AnimatedVisibility(visible = isBankAccountsExpanded) {
              Column {
                Spacer(Modifier.height(4.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    "Balances carry forward automatically. Edit anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                  )
                  TextButton(
                    onClick = { showAddBankDialog = true },
                    modifier = Modifier.testTag("budget_add_bank_button"),
                  ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = leakColors.mint)
                    Spacer(Modifier.width(2.dp))
                    Text("Add Bank", color = leakColors.mint)
                  }
                }
                Spacer(Modifier.height(8.dp))
                state.bankAccounts.forEach { acc ->
                  val summary = balanceSummaryMap[acc.id]
                  Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      OutlinedTextField(
                        value = accountNameInputs[acc.id].orEmpty(),
                        onValueChange = { accountNameInputs[acc.id] = it },
                        label = { Text(if (acc.isPrimary) "Primary Account" else "Bank Account") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f),
                      )
                      OutlinedTextField(
                        value = accountOpeningInputs[acc.id].orEmpty(),
                        onValueChange = { v ->
                          if (v.all { it.isDigit() || it == '.' || it == '-' }) {
                            accountOpeningInputs[acc.id] = v
                          }
                        },
                        label = {
                          Text(if (summary?.isCarriedForward == true) "Carried (₹)" else "Start (₹)")
                        },
                        placeholder = { Text("0") },
                        singleLine = true,
                        textStyle = LedgerMonoAmountStyle,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                      )
                      if (!acc.isPrimary && state.bankAccounts.size > 1) {
                        IconButton(onClick = { onArchiveBankAccount(acc.id) }) {
                          Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Remove ${acc.name}",
                            tint = leakColors.mutedText,
                          )
                        }
                      }
                    }
                    if (summary != null) {
                      Text(
                        text =
                          if (summary.isCarriedForward) {
                            "Carried from last month · Live today: ${BudgetMathEngine.formatRupees(summary.currentBalancePaise)}"
                          } else {
                            "Live today: ${BudgetMathEngine.formatRupees(summary.currentBalancePaise)}"
                          },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                      )
                    }
                  }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  if (state.bankAccounts.size >= 2) {
                    OutlinedButton(
                      onClick = { showTransferDialog = true },
                      modifier = Modifier.weight(1f).height(48.dp).testTag("budget_transfer_button"),
                    ) {
                      Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(17.dp), tint = leakColors.sky)
                      Spacer(Modifier.width(4.dp))
                      Text("Transfer", color = leakColors.sky)
                    }
                  }
                  Button(
                    onClick = {
                      val names =
                        state.bankAccounts.associate { acc ->
                          acc.id to (accountNameInputs[acc.id]?.takeIf { it.isNotBlank() } ?: acc.name)
                        }
                      val balances =
                        state.bankAccounts.associate { acc ->
                          val r = accountOpeningInputs[acc.id]?.toDoubleOrNull() ?: 0.0
                          acc.id to (r * 100.0).roundToLong()
                        }
                      onSaveBankAccountsAndBalances(names, balances)
                    },
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = leakColors.mint,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                      ),
                    modifier = Modifier.weight(1.3f).height(48.dp).testTag("save_bank_balances_button"),
                  ) {
                    Text("Save Balances", fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
            if (state.monthTransfers.isNotEmpty()) {
              Spacer(Modifier.height(12.dp))
              HorizontalDivider(color = leakColors.border)
              Spacer(Modifier.height(8.dp))
              Text(
                "TRANSFERS THIS MONTH (${state.monthTransfers.size})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(Modifier.height(6.dp))
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.monthTransfers.forEach { tr ->
                  val fromName = accountMap[tr.fromAccountId]?.name ?: "Account"
                  val toName = accountMap[tr.toAccountId]?.name ?: "Account"
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = leakColors.surfaceRaised,
                    border = BorderStroke(1.dp, leakColors.border),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Icon(
                        Icons.Filled.SwapHoriz,
                        contentDescription = null,
                        tint = leakColors.sky,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(Modifier.width(8.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          "$fromName → $toName",
                          style = MaterialTheme.typography.bodyMedium,
                          fontWeight = FontWeight.Medium,
                        )
                        val detail =
                          buildString {
                            append(LedgerDateUtils.formatDateTimeShort(tr.timestampMillis))
                            if (tr.note.isNotBlank()) append(" · ${tr.note}")
                          }
                        Text(
                          detail,
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      Text(
                        BudgetMathEngine.formatRupees(tr.amountPaise),
                        style = LedgerMonoAmountStyle,
                        color = leakColors.sky,
                      )
                      IconButton(onClick = { onDeleteTransfer(tr.id) }) {
                        Icon(
                          Icons.Filled.DeleteOutline,
                          contentDescription = "Delete transfer",
                          tint = leakColors.mutedText,
                          modifier = Modifier.size(18.dp),
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Monthly Income & Work Hours Card
      item {
        LedgerCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Monthly Income & Wage", style = MaterialTheme.typography.titleMedium)
            if (state.currentMonthConfig == null) {
              TextButton(
                onClick = onCopyPreviousMonth,
                modifier = Modifier.testTag("copy_prev_month_button"),
              ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy Last Month", color = leakColors.mint)
              }
            }
          }
          Spacer(Modifier.height(10.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = incomeText,
              onValueChange = { v -> if (v.all { it.isDigit() || it == '.' }) incomeText = v },
              label = { Text("Income (₹)") },
              singleLine = true,
              textStyle = LedgerMonoAmountStyle,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1.4f).testTag("budget_income_input"),
            )
            OutlinedTextField(
              value = workHoursText,
              onValueChange = { v -> if (v.all { it.isDigit() }) workHoursText = v },
              label = { Text("Hrs / mo") },
              singleLine = true,
              textStyle = LedgerMonoAmountStyle,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f).testTag("budget_hours_input"),
            )
          }
        }
      }

      // Unassigned Banner
      item {
        val isZero = incomePaise > 0L && unassignedPaise == 0L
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
                    isZero -> "EVERY RUPEE ASSIGNED"
                    isOver -> "OVER-ASSIGNED"
                    else -> "UNASSIGNED RUPEES"
                  },
                style = MaterialTheme.typography.labelSmall,
                color =
                  when {
                    isZero -> leakColors.mint
                    isOver -> leakColors.coral
                    else -> leakColors.amber
                  },
              )
              Text(
                text = BudgetMathEngine.formatRupees(unassignedPaise),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            if (unassignedPaise > 0L) {
              val savingsCat = state.categories.firstOrNull { it.isSavingsEnvelope }
              if (savingsCat != null) {
                TextButton(
                  onClick = {
                    val cur = allocInputs[savingsCat.id]?.toDoubleOrNull() ?: 0.0
                    val next = cur + (unassignedPaise / 100.0)
                    allocInputs[savingsCat.id] = String.format(java.util.Locale.US, "%.0f", next)
                  }
                ) {
                  Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = leakColors.mint, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("To Savings", color = leakColors.mint)
                }
              }
            }
          }
        }
      }

      // Category Envelopes
      items(state.categories, key = { it.id }) { cat ->
        val summary = summaryMap[cat.id]
        val spent = summary?.spentPaise ?: 0L
        val allocated = allocMapPaise[cat.id] ?: 0L
        val ratio = if (allocated > 0L) (spent.toFloat() / allocated.toFloat()).coerceIn(0f, 1f) else 0f
        val over = allocated > 0L && spent > allocated
        val catColor = Color(cat.colorHex)

        LedgerCard(
          onClick = { onOpenCategoryDetail(cat.id) },
          modifier = Modifier.testTag("budget_category_card_${cat.id}"),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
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
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(cat.name, style = MaterialTheme.typography.titleMedium)
              Text(
                text =
                  "Spent ${BudgetMathEngine.formatRupees(spent)} · Tap for charts",
                style = MaterialTheme.typography.bodyMedium,
                color = if (over) leakColors.coral else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            OutlinedTextField(
              value = allocInputs[cat.id].orEmpty(),
              onValueChange = { v -> if (v.all { it.isDigit() || it == '.' }) allocInputs[cat.id] = v },
              prefix = { Text("₹") },
              placeholder = { Text("0") },
              singleLine = true,
              textStyle = LedgerMonoAmountStyle,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.width(120.dp),
            )
          }
          if (allocated > 0L) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
              progress = { ratio },
              modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
              color = if (over) leakColors.coral else catColor,
              trackColor = leakColors.surfaceHighest,
              strokeCap = StrokeCap.Round,
            )
          }
        }
      }

      item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedButton(
            onClick = { showAddCategoryDialog = true },
            modifier = Modifier.weight(1f).height(48.dp).testTag("add_category_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("New Category")
          }
          Button(
            onClick = { onSaveBudget(incomePaise, workHours, allocMapPaise) },
            enabled = incomePaise > 0L && unassignedPaise == 0L,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = leakColors.mint,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            modifier = Modifier.weight(1.3f).height(48.dp).testTag("save_budget_button"),
          ) {
            Text(
              if (unassignedPaise == 0L && incomePaise > 0L) "Save Plan" else "Balance to ₹0",
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      // Recurring Entries Section
      item {
        Spacer(Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Repeat, contentDescription = null, tint = leakColors.mint)
            Spacer(Modifier.width(8.dp))
            Text("Recurring Monthly Entries", style = MaterialTheme.typography.titleLarge)
          }
          TextButton(
            onClick = { showAddRecurringDialog = true },
            modifier = Modifier.testTag("add_recurring_button"),
          ) {
            Text("+ Add", color = leakColors.mint)
          }
        }
      }

      if (state.recurringRules.isEmpty()) {
        item {
          LedgerCard {
            Text(
              text = "Automate fixed bills like Rent, Wi-Fi, or SIPs so they post automatically on their due day.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        items(state.recurringRules, key = { it.id }) { rule ->
          val cat = state.categories.firstOrNull { it.id == rule.categoryId }
          val acc = accountMap[rule.accountId]
          LedgerCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text(rule.title, style = MaterialTheme.typography.titleMedium)
                  Spacer(Modifier.width(8.dp))
                  TagPill(rule.tag)
                }
                Text(
                  text =
                    buildString {
                      append("Day ${rule.dayOfMonth} · ${cat?.name ?: "Category"}")
                      if (acc != null) append(" · ${acc.name}")
                    },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                text = BudgetMathEngine.formatRupees(rule.amountPaise),
                style = LedgerMonoAmountStyle,
                color = MaterialTheme.colorScheme.onSurface,
              )
              IconButton(onClick = { onDeleteRecurringRule(rule.id) }) {
                Icon(
                  Icons.Filled.DeleteOutline,
                  contentDescription = "Delete recurring rule",
                  tint = leakColors.mutedText,
                )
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

  if (showTransferDialog && state.bankAccounts.size >= 2) {
    TransferMoneyDialog(
      bankAccounts = state.bankAccounts,
      onDismiss = { showTransferDialog = false },
      onConfirm = { fromId, toId, amountPaise, note ->
        onLogTransfer(fromId, toId, amountPaise, note)
        showTransferDialog = false
      },
    )
  }

  if (showAddRecurringDialog && state.categories.isNotEmpty() && state.bankAccounts.isNotEmpty()) {
    AddRecurringDialog(
      categories = state.categories,
      bankAccounts = state.bankAccounts,
      onDismiss = { showAddRecurringDialog = false },
      onConfirm = { title, amountPaise, catId, accountId, tag, day ->
        onSaveRecurringRule(title, amountPaise, catId, accountId, tag, day)
        showAddRecurringDialog = false
      },
    )
  }
}

private fun formatSignedDiff(diffPaise: Long): String {
  return when {
    diffPaise > 0L -> "+${BudgetMathEngine.formatRupees(diffPaise)}"
    diffPaise < 0L -> BudgetMathEngine.formatRupees(diffPaise)
    else -> "₹0"
  }
}

@Composable
private fun AddRecurringDialog(
  categories: List<CategoryEntity>,
  bankAccounts: List<BankAccountEntity>,
  onDismiss: () -> Unit,
  onConfirm: (String, Long, Long, Long, SpendTag, Int) -> Unit,
) {
  var title by remember { mutableStateOf("") }
  var amountText by remember { mutableStateOf("") }
  var dayText by remember { mutableStateOf("1") }
  var selectedCatId by remember { mutableStateOf(categories.first().id) }
  var selectedAccountId by remember {
    mutableStateOf(bankAccounts.firstOrNull { it.isPrimary }?.id ?: bankAccounts.first().id)
  }
  var selectedTag by remember { mutableStateOf(SpendTag.NEED) }

  val amountPaise = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
  val day = dayText.toIntOrNull()?.coerceIn(1, 28) ?: 1

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("New Recurring Entry") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Title (e.g., Rent, SIP)") },
          singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = amountText,
            onValueChange = { v -> if (v.all { it.isDigit() || it == '.' }) amountText = v },
            label = { Text("Amount (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1.4f),
          )
          OutlinedTextField(
            value = dayText,
            onValueChange = { v -> if (v.all { it.isDigit() }) dayText = v },
            label = { Text("Day (1-28)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Text("Category", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(categories, key = { it.id }) { cat ->
            val selected = cat.id == selectedCatId
            Surface(
              onClick = { selectedCatId = cat.id },
              shape = RoundedCornerShape(8.dp),
              color =
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Text(
                cat.name,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              )
            }
          }
        }
        Text("Bank Account", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(bankAccounts, key = { it.id }) { acc ->
            val selected = acc.id == selectedAccountId
            Surface(
              onClick = { selectedAccountId = acc.id },
              shape = RoundedCornerShape(8.dp),
              color =
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Text(
                acc.name,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              )
            }
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          SpendTag.entries.forEach { tag ->
            val selected = tag == selectedTag
            Surface(
              onClick = { selectedTag = tag },
              shape = RoundedCornerShape(8.dp),
              color =
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Text(
                tag.name,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onConfirm(title, amountPaise, selectedCatId, selectedAccountId, selectedTag, day)
        },
        enabled = title.isNotBlank() && amountPaise > 0L,
      ) {
        Text("Save")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
