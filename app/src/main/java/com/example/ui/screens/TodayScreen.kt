package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SpendTag
import com.example.data.model.TransactionEntity
import com.example.data.model.WishlistStatus
import com.example.data.model.WorthItStatus
import com.example.domain.BudgetMathEngine
import com.example.domain.LedgerDateUtils
import com.example.ui.LeakUiState
import com.example.ui.components.AddBankAccountDialog
import com.example.ui.components.EditTransactionDialog
import com.example.ui.components.LedgerCard
import com.example.ui.components.MonthSwitcherBar
import com.example.ui.components.TransactionRow
import com.example.ui.components.TransferMoneyDialog
import com.example.ui.theme.LedgerHeroNumberStyle
import com.example.ui.theme.LedgerMonoAmountStyle
import com.example.ui.theme.LocalLeakColors

@Composable
fun TodayScreen(
  state: LeakUiState,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onOpenQuickLog: () -> Unit,
  onOpenInbox: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenHabits: () -> Unit,
  onOpenBudget: () -> Unit,
  onToggleDailyBalances: (Boolean) -> Unit,
  onAddBankAccount: (name: String, isPrimary: Boolean, openingBalancePaise: Long) -> Unit,
  onLogTransfer: (fromId: Long, toId: Long, amountPaise: Long, note: String) -> Unit,
  onDeleteTransfer: (Long) -> Unit,
  onOpenDrillDown: (String, String, List<TransactionEntity>) -> Unit,
  onAnswerWorthIt: (Long, WorthItStatus) -> Unit,
  onDeleteTransaction: (Long) -> Unit,
  onUpdateTransaction: (
    id: Long,
    amountPaise: Long,
    categoryId: Long,
    accountId: Long,
    paidForPrimary: Boolean,
    tag: SpendTag,
    merchantName: String,
    note: String,
    timestampMillis: Long,
  ) -> Unit,
) {
  val leakColors = LocalLeakColors.current
  val categoryMap = state.categories.associateBy { it.id }
  val accountMap = state.bankAccounts.associateBy { it.id }
  val metrics = state.metrics
  val incomePaise = state.currentMonthConfig?.incomePaise ?: 0L
  val workHours = state.currentMonthConfig?.workHoursPerMonth ?: 160
  val readyWishlistCount = state.wishlistItems.count { it.status == WishlistStatus.READY }
  var showTransferDialog by remember { mutableStateOf(false) }
  var showAddBankDialog by remember { mutableStateOf(false) }
  var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "LEAK LEDGER",
              style = MaterialTheme.typography.labelSmall,
              color = leakColors.mint,
            )
            Text(
              text = "Daily Pacing",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { onToggleDailyBalances(!state.settings.showDailyBalances) },
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("toggle_daily_balances_button"),
            ) {
              Icon(
                imageVector =
                  if (state.settings.showDailyBalances) Icons.Filled.Visibility
                  else Icons.Filled.VisibilityOff,
                contentDescription = "Show or hide daily bank balances",
                tint =
                  if (state.settings.showDailyBalances) leakColors.mint
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = onOpenInbox,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("open_inbox_button"),
            ) {
              BadgedBox(
                badge = {
                  if (state.pendingAlerts.isNotEmpty()) {
                    Badge(containerColor = leakColors.amber) {
                      Text("${state.pendingAlerts.size}")
                    }
                  }
                }
              ) {
                Icon(
                  imageVector = Icons.Filled.Inbox,
                  contentDescription = "Auto-capture alert inbox",
                  tint = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
            IconButton(
              onClick = onOpenSettings,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("open_settings_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "Settings and backup",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      item {
        MonthSwitcherBar(
          yearMonth = state.selectedYearMonth,
          onPrevious = onPreviousMonth,
          onNext = onNextMonth,
        )
      }

      // Hero: Safe to Spend Today
      item {
        val isOverBudget = metrics.spendableBudgetPaise > 0L &&
          metrics.totalSpentPaise > metrics.spendableBudgetPaise
        val heroAccent = if (isOverBudget) leakColors.coral else leakColors.mint
        LedgerCard(
          borderColor = heroAccent.copy(alpha = 0.45f),
          containerColor = MaterialTheme.colorScheme.surface,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.safe_to_spend_label),
              style = MaterialTheme.typography.labelSmall,
              color = heroAccent,
            )
            Text(
              text = "${metrics.daysLeft}d left",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          if (state.currentMonthConfig == null) {
            Text(
              text = "No budget set",
              style = LedgerHeroNumberStyle,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Split your monthly income across categories to unlock daily safe-to-spend.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
              onClick = onOpenBudget,
              modifier = Modifier.testTag("setup_month_budget_cta"),
            ) {
              Text("Plan This Month", color = leakColors.mint)
            }
          } else {
            Text(
              text = BudgetMathEngine.formatRupees(metrics.safeToSpendTodayPaise),
              style = LedgerHeroNumberStyle,
              color = heroAccent,
              modifier = Modifier.testTag("safe_to_spend_hero_amount"),
            )
            Spacer(modifier = Modifier.height(4.dp))
            val remainingPaise = metrics.spendableBudgetPaise - metrics.totalSpentPaise
            Text(
              text =
                if (remainingPaise >= 0L) {
                  "${BudgetMathEngine.formatRupees(remainingPaise)} remaining ÷ ${metrics.daysLeft} days · Spent today ${BudgetMathEngine.formatRupees(metrics.todaySpentPaise)}"
                } else {
                  "Over monthly cap by ${BudgetMathEngine.formatRupees(-remainingPaise)} · Spent today ${BudgetMathEngine.formatRupees(metrics.todaySpentPaise)}"
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            val progress =
              if (metrics.spendableBudgetPaise > 0L) {
                (metrics.totalSpentPaise.toFloat() / metrics.spendableBudgetPaise.toFloat())
                  .coerceIn(0f, 1f)
              } else 0f
            LinearProgressIndicator(
              progress = { progress },
              modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
              color = heroAccent,
              trackColor = leakColors.surfaceHighest,
              strokeCap = StrokeCap.Round,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              MiniSplitStat("Need", metrics.needPaise, leakColors.mint)
              MiniSplitStat("Want", metrics.wantPaise, leakColors.amber)
              MiniSplitStat("Waste", metrics.wastePaise, leakColors.coral)
            }
          }
        }
      }

      // Daily Live Bank Balances Card (shown when enabled via eye toggle or settings)
      if (state.settings.showDailyBalances && state.accountBalances.isNotEmpty()) {
        item {
          LedgerCard(
            borderColor = leakColors.border,
            modifier = Modifier.testTag("daily_bank_balances_card"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Filled.AccountBalance,
                  contentDescription = "Account balances",
                  tint = leakColors.mint,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("ACCOUNT BALANCES TODAY", style = MaterialTheme.typography.labelSmall, color = leakColors.mint)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (state.bankAccounts.size >= 2) {
                  TextButton(
                    onClick = { showTransferDialog = true },
                    modifier = Modifier.testTag("today_transfer_button"),
                  ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(15.dp), tint = leakColors.mint)
                    Spacer(Modifier.width(4.dp))
                    Text("Transfer", color = leakColors.mint)
                  }
                }
                TextButton(
                  onClick = { showAddBankDialog = true },
                  modifier = Modifier.testTag("today_add_bank_button"),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = leakColors.mint)
                  Spacer(Modifier.width(2.dp))
                  Text("Bank", color = leakColors.mint)
                }
              }
            }
            Spacer(Modifier.height(6.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              state.accountBalances.forEach { accSummary ->
                val acc = accSummary.account
                val balColor =
                  if (accSummary.currentBalancePaise < 0L) leakColors.coral
                  else if (acc.isPrimary) leakColors.mint
                  else MaterialTheme.colorScheme.onSurface
                Surface(
                  onClick = {
                    val txns = state.monthTransactions.filter { it.accountId == acc.id }
                    onOpenDrillDown(
                      acc.name,
                      "Opening ${BudgetMathEngine.formatRupees(accSummary.openingBalancePaise)} · Spent ${BudgetMathEngine.formatRupees(accSummary.spentPaise)}",
                      txns,
                    )
                  },
                  shape = RoundedCornerShape(12.dp),
                  color = leakColors.surfaceRaised,
                  border = BorderStroke(1.dp, leakColors.border),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(acc.name, style = MaterialTheme.typography.titleMedium)
                        if (acc.isPrimary) {
                          Spacer(Modifier.width(6.dp))
                          Text(
                            "PRIMARY",
                            style = MaterialTheme.typography.labelSmall,
                            color = leakColors.mint,
                          )
                        }
                      }
                      val carriedTag = if (accSummary.isCarriedForward) " (carried)" else ""
                      val transferInfo =
                        buildString {
                          if (accSummary.transferInPaise > 0L) {
                            append(" · +${BudgetMathEngine.formatRupees(accSummary.transferInPaise)} in")
                          }
                          if (accSummary.transferOutPaise > 0L) {
                            append(" · -${BudgetMathEngine.formatRupees(accSummary.transferOutPaise)} out")
                          }
                        }
                      Text(
                        text =
                          "Start ${BudgetMathEngine.formatRupees(accSummary.openingBalancePaise)}$carriedTag · Paid ${BudgetMathEngine.formatRupees(accSummary.spentPaise)}$transferInfo",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Text(
                      text = BudgetMathEngine.formatRupees(accSummary.currentBalancePaise),
                      style = LedgerMonoAmountStyle,
                      color = balColor,
                    )
                  }
                }
              }
            }

            if (state.totalPaidByOtherBanksForPrimaryPaise > 0L) {
              Spacer(Modifier.height(10.dp))
              val otherBreakdown =
                state.accountBalances
                  .filter { !it.account.isPrimary && it.paidForPrimaryPaise > 0L }
                  .joinToString(" · ") {
                    "${it.account.name}: ${BudgetMathEngine.formatRupees(it.paidForPrimaryPaise)}"
                  }
              Surface(
                onClick = {
                  val coveredTxns =
                    state.monthTransactions.filter { tx ->
                      val acc = accountMap[tx.accountId]
                      tx.paidForPrimary && acc != null && !acc.isPrimary
                    }
                  onOpenDrillDown(
                    "Paid via Other Banks for Primary",
                    "Total to settle back: ${BudgetMathEngine.formatRupees(state.totalPaidByOtherBanksForPrimaryPaise)}",
                    coveredTxns,
                  )
                },
                shape = RoundedCornerShape(12.dp),
                color = leakColors.amberContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, leakColors.amber.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth().testTag("other_bank_for_primary_card"),
              ) {
                Column(modifier = Modifier.padding(12.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      "Paid by other banks for Primary",
                      style = MaterialTheme.typography.labelLarge,
                      color = leakColors.amber,
                    )
                    Text(
                      BudgetMathEngine.formatRupees(state.totalPaidByOtherBanksForPrimaryPaise),
                      style = LedgerMonoAmountStyle,
                      color = leakColors.amber,
                    )
                  }
                  if (otherBreakdown.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                      otherBreakdown,
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }

            if (state.monthTransfers.isNotEmpty()) {
              Spacer(Modifier.height(10.dp))
              Text(
                "BANK TRANSFERS (${state.monthTransfers.size})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(Modifier.height(6.dp))
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.monthTransfers.take(5).forEach { tr ->
                  val fromName = accountMap[tr.fromAccountId]?.name ?: "Account"
                  val toName = accountMap[tr.toAccountId]?.name ?: "Account"
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = leakColors.surfaceRaised,
                    border = BorderStroke(1.dp, leakColors.border),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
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
                        Text("$fromName → $toName", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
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

      // Auto-capture inbox alert banner
      if (state.pendingAlerts.isNotEmpty()) {
        item {
          LedgerCard(
            borderColor = leakColors.amber.copy(alpha = 0.5f),
            containerColor = leakColors.amberContainer.copy(alpha = 0.35f),
            onClick = onOpenInbox,
            modifier = Modifier.testTag("inbox_banner_card"),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = "Pending alerts",
                tint = leakColors.amber,
              )
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${state.pendingAlerts.size} UPI / bank alert(s) waiting",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Tap to confirm with 1 tap and keep your safe-to-spend accurate",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // Cooling-off wishlist ready banner
      if (readyWishlistCount > 0) {
        item {
          LedgerCard(
            borderColor = leakColors.mint.copy(alpha = 0.5f),
            onClick = onOpenHabits,
            modifier = Modifier.testTag("wishlist_ready_banner"),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.HourglassBottom,
                contentDescription = "Wishlist timer complete",
                tint = leakColors.mint,
              )
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "$readyWishlistCount cooling-off item(s) unlocked",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "Buy intentionally or skip to bank the savings",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // 3-Day "Worth It?" Check-In Prompt
      if (state.dueWorthItItems.isNotEmpty()) {
        val promptTx = state.dueWorthItItems.first()
        item {
          LedgerCard(
            borderColor = leakColors.violet.copy(alpha = 0.5f),
            containerColor = leakColors.surfaceRaised,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.Psychology,
                contentDescription = "Worth it check-in",
                tint = leakColors.violet,
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = "3-DAY CHECK-IN · WORTH IT?",
                style = MaterialTheme.typography.labelSmall,
                color = leakColors.violet,
              )
            }
            Spacer(Modifier.height(6.dp))
            Text(
              text =
                "${promptTx.merchantName} — ${BudgetMathEngine.formatRupees(promptTx.amountPaise)}",
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              WorthItChip("Yes", leakColors.mint) {
                onAnswerWorthIt(promptTx.id, WorthItStatus.YES)
              }
              WorthItChip("Mixed", leakColors.amber) {
                onAnswerWorthIt(promptTx.id, WorthItStatus.MIXED)
              }
              WorthItChip("Regret", leakColors.coral) {
                onAnswerWorthIt(promptTx.id, WorthItStatus.NO)
              }
            }
          }
        }
      }

      // Recent Ledger Header
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Recent Ledger",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "${state.monthTransactions.size} entries",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (state.monthTransactions.isEmpty()) {
        item {
          LedgerCard {
            Image(
              painter = painterResource(id = R.drawable.img_empty_ledger),
              contentDescription = "Empty ledger",
              modifier =
                Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(14.dp)),
              contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(12.dp))
            Text(
              text = stringResource(R.string.empty_ledger_title),
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.empty_ledger_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Button(
              onClick = onOpenQuickLog,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = leakColors.mint,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              modifier = Modifier.testTag("empty_state_log_button"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Log First Expense", fontWeight = FontWeight.Bold)
            }
          }
        }
      } else {
        items(state.monthTransactions, key = { it.id }) { tx ->
          TransactionRow(
            transaction = tx,
            category = categoryMap[tx.categoryId],
            account = accountMap[tx.accountId],
            incomePaise = incomePaise,
            workHoursPerMonth = workHours,
            onEdit = { editingTransaction = tx },
            onDelete = { onDeleteTransaction(tx.id) },
          )
        }
      }
    }
  }

  editingTransaction?.let { txToEdit ->
    EditTransactionDialog(
      transaction = txToEdit,
      categories = state.categories,
      bankAccounts = state.bankAccounts,
      onDismiss = { editingTransaction = null },
      onConfirm = { id, amount, catId, accId, paidForPrimary, tag, merchant, note, timestamp ->
        onUpdateTransaction(id, amount, catId, accId, paidForPrimary, tag, merchant, note, timestamp)
        editingTransaction = null
      },
      onDelete = {
        onDeleteTransaction(txToEdit.id)
        editingTransaction = null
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

@Composable
private fun MiniSplitStat(label: String, amountPaise: Long, accent: androidx.compose.ui.graphics.Color) {
  Column {
    Text(
      text = label.uppercase(),
      style = MaterialTheme.typography.labelSmall,
      color = accent,
    )
    Text(
      text = BudgetMathEngine.formatRupees(amountPaise),
      style = LedgerMonoAmountStyle,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun WorthItChip(
  label: String,
  accent: androidx.compose.ui.graphics.Color,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color = accent.copy(alpha = 0.14f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
    modifier = Modifier.minimumInteractiveComponentSize(),
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = accent,
      )
    }
  }
}
