package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.SpendTag
import com.example.data.model.TransactionEntity
import com.example.domain.BudgetMathEngine
import com.example.domain.LedgerDateUtils
import com.example.ui.LeakUiState
import com.example.ui.charts.BudgetVsActualVicoChart
import com.example.ui.charts.DonutSlice
import com.example.ui.charts.SixMonthTrendVicoChart
import com.example.ui.charts.SpendDonutChart
import com.example.ui.charts.SpendingHeatmapCanvas
import com.example.ui.components.LedgerCard
import com.example.ui.components.MonthSwitcherBar
import com.example.ui.theme.LedgerMonoAmountStyle
import com.example.ui.theme.LocalLeakColors

@Composable
fun InsightsScreen(
  state: LeakUiState,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onOpenCategoryDetail: (Long) -> Unit,
  onOpenDrillDown: (String, String, List<TransactionEntity>) -> Unit,
) {
  val leakColors = LocalLeakColors.current
  val metrics = state.metrics
  var donutByTag by remember { mutableStateOf(true) }

  val nonSavingsSummaries =
    remember(state.categorySummaries) {
      state.categorySummaries.filter { !it.category.isSavingsEnvelope }
    }
  val dailySpendMap =
    remember(state.selectedYearMonth, state.monthTransactions) {
      BudgetMathEngine.buildDailySpendMap(state.selectedYearMonth, state.monthTransactions)
    }
  val sixMonthOverall =
    remember(state.selectedYearMonth, state.allTransactions, state.allAllocations) {
      BudgetMathEngine.buildSixMonthTrend(
        categoryId = null,
        endYearMonth = state.selectedYearMonth,
        allTransactions = state.allTransactions,
        allAllocations = state.allAllocations,
      )
    }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Column {
          Text(
            text = "ANALYTICS & LEAKS",
            style = MaterialTheme.typography.labelSmall,
            color = leakColors.mint,
          )
          Text("Insights", style = MaterialTheme.typography.headlineMedium)
        }
      }

      item {
        MonthSwitcherBar(
          yearMonth = state.selectedYearMonth,
          onPrevious = onPreviousMonth,
          onNext = onNextMonth,
        )
      }

      // MoM Success KPI Cards: Want+Waste Share Falling & Savings Rate Rising
      item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          val wwDelta =
            metrics.prevWantPlusWasteSharePercent?.let {
              metrics.wantPlusWasteSharePercent - it
            }
          val wwImproving = wwDelta == null || wwDelta <= 0f
          LedgerCard(
            modifier = Modifier.weight(1f),
            borderColor =
              if (wwImproving) leakColors.mint.copy(alpha = 0.4f)
              else leakColors.coral.copy(alpha = 0.4f),
          ) {
            Text(
              "WANT + WASTE",
              style = MaterialTheme.typography.labelSmall,
              color = if (wwImproving) leakColors.mint else leakColors.coral,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                String.format("%.0f%%", metrics.wantPlusWasteSharePercent),
                style = MaterialTheme.typography.headlineMedium,
              )
              if (wwDelta != null) {
                Spacer(Modifier.width(6.dp))
                Icon(
                  imageVector =
                    if (wwDelta <= 0f) Icons.AutoMirrored.Filled.TrendingDown
                    else Icons.AutoMirrored.Filled.TrendingUp,
                  contentDescription = "Month over month change",
                  tint = if (wwDelta <= 0f) leakColors.mint else leakColors.coral,
                )
              }
            }
            Text(
              text =
                wwDelta?.let {
                  String.format("%+.0f pts vs last mo", it)
                } ?: "Goal: fall month-over-month",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          val srDelta =
            metrics.prevSavingsRatePercent?.let { metrics.savingsRatePercent - it }
          val srImproving = srDelta == null || srDelta >= 0f
          LedgerCard(
            modifier = Modifier.weight(1f),
            borderColor =
              if (srImproving) leakColors.mint.copy(alpha = 0.4f)
              else leakColors.amber.copy(alpha = 0.4f),
          ) {
            Text(
              "SAVINGS RATE",
              style = MaterialTheme.typography.labelSmall,
              color = if (srImproving) leakColors.mint else leakColors.amber,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                String.format("%.0f%%", metrics.savingsRatePercent),
                style = MaterialTheme.typography.headlineMedium,
              )
              if (srDelta != null) {
                Spacer(Modifier.width(6.dp))
                Icon(
                  imageVector =
                    if (srDelta >= 0f) Icons.AutoMirrored.Filled.TrendingUp
                    else Icons.AutoMirrored.Filled.TrendingDown,
                  contentDescription = "Savings rate change",
                  tint = if (srDelta >= 0f) leakColors.mint else leakColors.coral,
                )
              }
            }
            Text(
              text =
                srDelta?.let { String.format("%+.0f pts vs last mo", it) }
                  ?: "Goal: rise month-over-month",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Custom Canvas Donut (Tap slice -> Transactions)
      item {
        LedgerCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text("Spend Breakdown", style = MaterialTheme.typography.titleMedium)
              Text(
                "Tap any slice to open transactions",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              ToggleMiniPill("Tags", donutByTag) { donutByTag = true }
              ToggleMiniPill("Categories", !donutByTag) { donutByTag = false }
            }
          }
          Spacer(Modifier.height(12.dp))

          val slices =
            if (donutByTag) {
              listOf(
                DonutSlice("NEED", "Need", metrics.needPaise, leakColors.mint),
                DonutSlice("WANT", "Want", metrics.wantPaise, leakColors.amber),
                DonutSlice("WASTE", "Waste", metrics.wastePaise, leakColors.coral),
              )
            } else {
              nonSavingsSummaries.map { s ->
                DonutSlice(
                  id = s.category.id.toString(),
                  label = s.category.name,
                  amountPaise = s.spentPaise,
                  color = Color(s.category.colorHex),
                )
              }
            }

          SpendDonutChart(
            slices = slices,
            centerTitle = BudgetMathEngine.formatRupees(metrics.totalSpentPaise),
            centerSubtitle = if (donutByTag) "TOTAL SPENT" else "BY ENVELOPE",
            onSliceTap = { slice ->
              if (donutByTag) {
                val tag = SpendTag.valueOf(slice.id)
                val txns = state.monthTransactions.filter { it.tag == tag }
                onOpenDrillDown(
                  "${tag.name} Expenses",
                  "${LedgerDateUtils.formatMonthLabel(state.selectedYearMonth)} · ${txns.size} entries",
                  txns,
                )
              } else {
                val catId = slice.id.toLongOrNull() ?: return@SpendDonutChart
                val txns = state.monthTransactions.filter { it.categoryId == catId }
                onOpenDrillDown(
                  slice.label,
                  "${LedgerDateUtils.formatMonthLabel(state.selectedYearMonth)} · ${txns.size} entries",
                  txns,
                )
              }
            },
          )
        }
      }

      // Custom Canvas Daily Spending Heatmap (Tap day -> Transactions)
      item {
        LedgerCard {
          Text("Daily Spending Heatmap", style = MaterialTheme.typography.titleMedium)
          Text(
            "Mint = on pace · Amber = warm · Coral = spike (tap any day)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(12.dp))
          val days = LedgerDateUtils.daysInMonth(state.selectedYearMonth).coerceAtLeast(1)
          val dailyTarget = metrics.spendableBudgetPaise / days
          SpendingHeatmapCanvas(
            yearMonth = state.selectedYearMonth,
            dailySpendPaise = dailySpendMap,
            dailyPaceTargetPaise = dailyTarget,
            onDayTap = { day ->
              val dayTxns =
                state.monthTransactions.filter {
                  LedgerDateUtils.dayOfMonth(it.timestampMillis) == day
                }
              onOpenDrillDown(
                "Day $day · ${LedgerDateUtils.formatShortMonth(state.selectedYearMonth)}",
                "${dayTxns.size} transaction(s)",
                dayTxns,
              )
            },
          )
        }
      }

      // Budget vs Actual (Vico Bar Chart)
      item {
        LedgerCard {
          Text("Budget vs Actual by Category", style = MaterialTheme.typography.titleMedium)
          Text(
            "Tap a bar to open category transactions",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(10.dp))
          BudgetVsActualVicoChart(
            labels = nonSavingsSummaries.map { it.category.name },
            budgetRupees = nonSavingsSummaries.map { it.allocatedPaise / 100f },
            actualRupees = nonSavingsSummaries.map { it.spentPaise / 100f },
            onBarTap = { index ->
              val summary = nonSavingsSummaries.getOrNull(index) ?: return@BudgetVsActualVicoChart
              val txns = state.monthTransactions.filter { it.categoryId == summary.category.id }
              onOpenDrillDown(
                summary.category.name,
                "Budget ${BudgetMathEngine.formatRupees(summary.allocatedPaise)} vs Actual ${BudgetMathEngine.formatRupees(summary.spentPaise)}",
                txns,
              )
            },
          )
        }
      }

      // 6-Month Trend (Vico)
      item {
        LedgerCard {
          Text("6-Month Spending Trend", style = MaterialTheme.typography.titleMedium)
          Text(
            "Tap any month bar to view its transactions",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(10.dp))
          SixMonthTrendVicoChart(
            points = sixMonthOverall,
            onMonthTap = { idx ->
              val pt = sixMonthOverall.getOrNull(idx) ?: return@SixMonthTrendVicoChart
              val txns = state.allTransactions.filter { it.yearMonth == pt.yearMonth }
              onOpenDrillDown(
                LedgerDateUtils.formatMonthLabel(pt.yearMonth),
                "${txns.size} transaction(s)",
                txns,
              )
            },
          )
        }
      }

      // Category Drill-down List
      item {
        Text(
          "Category Deep-Dives",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }

      items(nonSavingsSummaries, key = { it.category.id }) { summary ->
        LedgerCard(
          onClick = { onOpenCategoryDetail(summary.category.id) },
          modifier = Modifier.testTag("insights_category_row_${summary.category.id}"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(summary.category.name, style = MaterialTheme.typography.titleMedium)
              Text(
                "${summary.transactionCount} entries · Burn-down, 6-mo trend & merchants",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(
                BudgetMathEngine.formatRupees(summary.spentPaise),
                style = LedgerMonoAmountStyle,
                color =
                  if (summary.allocatedPaise > 0L && summary.spentPaise > summary.allocatedPaise) {
                    leakColors.coral
                  } else leakColors.mint,
              )
              if (summary.allocatedPaise > 0L) {
                Text(
                  "of ${BudgetMathEngine.formatRupees(summary.allocatedPaise)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ToggleMiniPill(label: String, selected: Boolean, onClick: () -> Unit) {
  val leakColors = LocalLeakColors.current
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(8.dp),
    color = if (selected) leakColors.mintContainer else leakColors.surfaceRaised,
    border = BorderStroke(1.dp, if (selected) leakColors.mint else leakColors.border),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (selected) leakColors.mint else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
    )
  }
}
