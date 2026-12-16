package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BankAccountEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.SpendTag
import com.example.data.model.TransactionEntity
import com.example.domain.BudgetMathEngine
import com.example.domain.LedgerDateUtils
import com.example.ui.LeakUiState
import com.example.ui.TransactionDrillDownFilter
import com.example.ui.charts.BudgetVsActualVicoChart
import com.example.ui.charts.BurnDownPaceVicoChart
import com.example.ui.charts.SixMonthTrendVicoChart
import com.example.ui.components.EditTransactionDialog
import com.example.ui.components.LedgerCard
import com.example.ui.components.TagPill
import com.example.ui.components.TransactionRow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.ui.theme.LedgerMonoAmountStyle
import com.example.ui.theme.LocalLeakColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDetailSheet(
  category: CategoryEntity,
  state: LeakUiState,
  onOpenDrillDown: (String, String, List<TransactionEntity>) -> Unit,
  onDismiss: () -> Unit,
) {
  val leakColors = LocalLeakColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val summary = state.categorySummaries.firstOrNull { it.category.id == category.id }
  val allocatedPaise = summary?.allocatedPaise ?: 0L
  val spentPaise = summary?.spentPaise ?: 0L
  val catMonthTxns = state.monthTransactions.filter { it.categoryId == category.id }
  val burnDown =
    BudgetMathEngine.buildBurnDownSeries(
      allocatedPaise = allocatedPaise,
      categoryTransactions = catMonthTxns,
      yearMonth = state.selectedYearMonth,
    )
  val sixMonthTrend =
    BudgetMathEngine.buildSixMonthTrend(
      categoryId = category.id,
      endYearMonth = state.selectedYearMonth,
      allTransactions = state.allTransactions,
      allAllocations = state.allAllocations,
    )
  val topMerchants = BudgetMathEngine.buildTopMerchants(catMonthTxns)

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
          Text(
            text = "CATEGORY ANALYTICS · TAP ANY CHART",
            style = MaterialTheme.typography.labelSmall,
            color = leakColors.mint,
          )
          Text(category.name, style = MaterialTheme.typography.headlineMedium)
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Filled.Close, contentDescription = "Close category analytics")
        }
      }

      // 1. Budget vs Actual
      LedgerCard(
        onClick = {
          onOpenDrillDown(
            category.name,
            "${LedgerDateUtils.formatMonthLabel(state.selectedYearMonth)} · ${catMonthTxns.size} transactions",
            catMonthTxns,
          )
        }
      ) {
        Text("Budget vs Actual", style = MaterialTheme.typography.titleMedium)
        Text(
          text =
            "Cap ${BudgetMathEngine.formatRupees(allocatedPaise)} · Spent ${BudgetMathEngine.formatRupees(spentPaise)}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        BudgetVsActualVicoChart(
          labels = listOf(category.name),
          budgetRupees = listOf(allocatedPaise / 100f),
          actualRupees = listOf(spentPaise / 100f),
          onBarTap = {
            onOpenDrillDown(
              category.name,
              "Budget vs Actual · ${catMonthTxns.size} transactions",
              catMonthTxns,
            )
          },
        )
      }

      // 2. Burn-down vs Ideal Pace
      LedgerCard {
        Text("Burn-Down vs Ideal Pace", style = MaterialTheme.typography.titleMedium)
        Text(
          text = "Mint: Actual remaining · Slate: Ideal daily pace (tap point for day ledger)",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        BurnDownPaceVicoChart(
          burnDown = burnDown,
          onDayPointTap = { day ->
            val dayTxns =
              catMonthTxns.filter { LedgerDateUtils.dayOfMonth(it.timestampMillis) <= day }
            onOpenDrillDown(
              "${category.name} · Through Day $day",
              "Cumulative transactions up to day $day",
              dayTxns,
            )
          },
        )
      }

      // 3. 6-Month Trend
      LedgerCard {
        Text("6-Month Category Trend", style = MaterialTheme.typography.titleMedium)
        Text(
          text = "Tap any month bar to open its transactions",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        SixMonthTrendVicoChart(
          points = sixMonthTrend,
          onMonthTap = { index ->
            val point = sixMonthTrend.getOrNull(index) ?: return@SixMonthTrendVicoChart
            val txns =
              state.allTransactions.filter {
                it.categoryId == category.id && it.yearMonth == point.yearMonth
              }
            onOpenDrillDown(
              "${category.name} · ${LedgerDateUtils.formatMonthLabel(point.yearMonth)}",
              "${txns.size} transactions",
              txns,
            )
          },
        )
      }

      // 4. Top Merchants
      LedgerCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.Storefront, contentDescription = null, tint = leakColors.mint)
          Spacer(Modifier.width(8.dp))
          Text("Top Merchants", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        if (topMerchants.isEmpty()) {
          Text(
            "No merchants logged in ${category.name} this month.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            topMerchants.forEach { m ->
              Surface(
                onClick = {
                  val filtered =
                    catMonthTxns.filter {
                      it.merchantName.equals(m.merchantName, ignoreCase = true)
                    }
                  onOpenDrillDown(
                    m.merchantName,
                    "${category.name} · ${m.count} purchase(s)",
                    filtered,
                  )
                },
                shape = RoundedCornerShape(12.dp),
                color = leakColors.surfaceRaised,
                border = BorderStroke(1.dp, leakColors.border),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(m.merchantName, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(8.dp))
                    TagPill(m.dominantTag)
                  }
                  Text(
                    BudgetMathEngine.formatRupees(m.totalPaise),
                    style = LedgerMonoAmountStyle,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDrillDownSheet(
  filter: TransactionDrillDownFilter,
  categories: List<CategoryEntity>,
  bankAccounts: List<BankAccountEntity>,
  incomePaise: Long,
  workHoursPerMonth: Int,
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
  onDismiss: () -> Unit,
) {
  val leakColors = LocalLeakColors.current
  val categoryMap = categories.associateBy { it.id }
  val accountMap = bankAccounts.associateBy { it.id }
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp)
          .testTag("transaction_drilldown_sheet"),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("TRANSACTIONS", style = MaterialTheme.typography.labelSmall, color = leakColors.mint)
          Text(filter.title, style = MaterialTheme.typography.headlineMedium)
          Text(
            filter.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Filled.Close, contentDescription = "Close transactions")
        }
      }

      if (filter.transactions.isEmpty()) {
        LedgerCard {
          Text(
            "No transactions recorded for this selection.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        val total = filter.transactions.sumOf { it.amountPaise }
        Box(modifier = Modifier.fillMaxWidth()) {
          Text(
            "Total: ${BudgetMathEngine.formatRupees(total)}",
            style = LedgerMonoAmountStyle,
            color = leakColors.mint,
          )
        }
        LazyColumn(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(filter.transactions, key = { it.id }) { tx ->
            TransactionRow(
              transaction = tx,
              category = categoryMap[tx.categoryId],
              account = accountMap[tx.accountId],
              incomePaise = incomePaise,
              workHoursPerMonth = workHoursPerMonth,
              onEdit = { editingTransaction = tx },
              onDelete = { onDeleteTransaction(tx.id) },
            )
          }
        }
      }
    }
  }

  editingTransaction?.let { txToEdit ->
    EditTransactionDialog(
      transaction = txToEdit,
      categories = categories,
      bankAccounts = bankAccounts,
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
}
