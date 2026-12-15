package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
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
import com.example.data.model.WishlistStatus
import com.example.data.model.WorthItStatus
import com.example.domain.BudgetMathEngine
import com.example.ui.LeakUiState
import com.example.ui.components.LedgerCard
import com.example.ui.components.MonthSwitcherBar
import com.example.ui.components.TransactionRow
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
  onAnswerWorthIt: (Long, WorthItStatus) -> Unit,
  onDeleteTransaction: (Long) -> Unit,
) {
  val leakColors = LocalLeakColors.current
  val categoryMap = state.categories.associateBy { it.id }
  val metrics = state.metrics
  val incomePaise = state.currentMonthConfig?.incomePaise ?: 0L
  val workHours = state.currentMonthConfig?.workHoursPerMonth ?: 160
  val readyWishlistCount = state.wishlistItems.count { it.status == WishlistStatus.READY }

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
            incomePaise = incomePaise,
            workHoursPerMonth = workHours,
            onDelete = { onDeleteTransaction(tx.id) },
          )
        }
      }
    }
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
