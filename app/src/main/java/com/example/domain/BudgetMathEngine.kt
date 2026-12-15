package com.example.domain

import com.example.data.model.AccountTransferEntity
import com.example.data.model.BankAccountEntity
import com.example.data.model.CategoryAllocationEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.MonthlyAccountBalanceEntity
import com.example.data.model.MonthlyConfigEntity
import com.example.data.model.SpendTag
import com.example.data.model.TransactionEntity
import kotlin.math.abs
import kotlin.math.roundToLong

data class AccountBalanceSummary(
  val account: BankAccountEntity,
  val openingBalancePaise: Long,
  val isCarriedForward: Boolean,
  val spentPaise: Long,
  val transferInPaise: Long,
  val transferOutPaise: Long,
  val currentBalancePaise: Long,
  val paidForPrimaryPaise: Long,
)

data class CategoryBudgetSummary(
  val category: CategoryEntity,
  val allocatedPaise: Long,
  val spentPaise: Long,
  val needPaise: Long,
  val wantPaise: Long,
  val wastePaise: Long,
  val transactionCount: Int,
) {
  val remainingPaise: Long get() = allocatedPaise - spentPaise
  val utilizationRatio: Float
    get() = if (allocatedPaise <= 0L) 0f else (spentPaise.toFloat() / allocatedPaise.toFloat())
}

data class BurnDownSeries(
  val days: List<Int>,
  val actualRemainingRupees: List<Float>,
  val idealRemainingRupees: List<Float>,
)

data class MonthTrendPoint(
  val yearMonth: String,
  val label: String,
  val budgetRupees: Float,
  val actualRupees: Float,
)

data class MerchantSpend(
  val merchantName: String,
  val totalPaise: Long,
  val count: Int,
  val dominantTag: SpendTag,
)

data class MonthSuccessMetrics(
  val totalIncomePaise: Long,
  val totalAllocatedPaise: Long,
  val unassignedPaise: Long,
  val spendableBudgetPaise: Long,
  val totalSpentPaise: Long,
  val todaySpentPaise: Long,
  val safeToSpendTodayPaise: Long,
  val daysLeft: Int,
  val needPaise: Long,
  val wantPaise: Long,
  val wastePaise: Long,
  val wantPlusWasteSharePercent: Float,
  val savingsRatePercent: Float,
  val prevWantPlusWasteSharePercent: Float?,
  val prevSavingsRatePercent: Float?,
)

object BudgetMathEngine {

  fun formatRupees(
    paise: Long,
    includeDecimalsIfWhole: Boolean = false,
    showPlusSign: Boolean = false,
  ): String {
    val negative = paise < 0
    val absPaise = abs(paise)
    val rupees = absPaise / 100L
    val remPaise = (absPaise % 100L).toInt()
    val grouped = formatIndianGrouping(rupees)
    val sign =
      when {
        negative -> "-"
        showPlusSign && paise > 0 -> "+"
        else -> ""
      }
    return if (remPaise != 0 || includeDecimalsIfWhole) {
      String.format("%s₹%s.%02d", sign, grouped, remPaise)
    } else {
      "${sign}₹$grouped"
    }
  }

  fun formatIndianGrouping(rupees: Long): String {
    val raw = rupees.toString()
    if (raw.length <= 3) return raw
    val lastThree = raw.takeLast(3)
    var rest = raw.dropLast(3)
    val chunks = mutableListOf<String>()
    while (rest.length > 2) {
      chunks.add(0, rest.takeLast(2))
      rest = rest.dropLast(2)
    }
    if (rest.isNotEmpty()) chunks.add(0, rest)
    return chunks.joinToString(",") + "," + lastThree
  }

  fun computePaisePerWorkHour(incomePaise: Long, workHoursPerMonth: Int): Long {
    if (incomePaise <= 0L || workHoursPerMonth <= 0) return 0L
    return (incomePaise.toDouble() / workHoursPerMonth.toDouble()).roundToLong()
  }

  fun computeHoursOfWork(amountPaise: Long, incomePaise: Long, workHoursPerMonth: Int): Double {
    val hourlyPaise = computePaisePerWorkHour(incomePaise, workHoursPerMonth)
    if (hourlyPaise <= 0L || amountPaise <= 0L) return 0.0
    return amountPaise.toDouble() / hourlyPaise.toDouble()
  }

  fun formatHoursOfWork(hours: Double): String {
    if (hours <= 0.0) return "0 mins"
    return if (hours < 1.0) {
      val mins = (hours * 60.0).roundToLong().coerceAtLeast(1L)
      "$mins mins of work"
    } else {
      String.format(java.util.Locale.US, "%.1f hrs of work", hours)
    }
  }

  fun computeMonthMetrics(
    yearMonth: String,
    config: MonthlyConfigEntity?,
    categories: List<CategoryEntity>,
    allocations: List<CategoryAllocationEntity>,
    monthTransactions: List<TransactionEntity>,
    prevMonthConfig: MonthlyConfigEntity?,
    prevMonthTransactions: List<TransactionEntity>,
    nowMillis: Long = System.currentTimeMillis(),
  ): MonthSuccessMetrics {
    val incomePaise = config?.incomePaise ?: 0L
    val allocationMap = allocations.associateBy { it.categoryId }
    val savingsIds = categories.filter { it.isSavingsEnvelope }.map { it.id }.toSet()

    val totalAllocated = allocations.sumOf { it.allocatedPaise }
    val unassigned = incomePaise - totalAllocated

    // Spendable budget excludes explicit Savings envelopes; falls back to income if no savings split
    val spendableAllocated =
      allocations.filter { it.categoryId !in savingsIds }.sumOf { it.allocatedPaise }
    val spendableBudget =
      when {
        spendableAllocated > 0L -> spendableAllocated
        incomePaise > 0L -> incomePaise
        else -> 0L
      }

    // Only non-savings transactions count against daily spendable budget
    val spendingTxns = monthTransactions.filter { it.categoryId !in savingsIds }
    val totalSpent = spendingTxns.sumOf { it.amountPaise }
    val todaySpent =
      spendingTxns
        .filter { LedgerDateUtils.isToday(it.timestampMillis, nowMillis) }
        .sumOf { it.amountPaise }

    val daysLeft = LedgerDateUtils.daysLeftInclusive(yearMonth, nowMillis)
    val remainingSpendable = spendableBudget - totalSpent
    // Safe to spend today = (remaining budget including today) / daysLeft
    val remainingBeforeToday = spendableBudget - (totalSpent - todaySpent)
    val dailyAllowanceAtStartOfDay =
      if (spendableBudget <= 0L) 0L else (remainingBeforeToday / daysLeft).coerceAtLeast(0L)
    val safeToday =
      if (spendableBudget <= 0L) 0L
      else if (remainingSpendable <= 0L) 0L
      else (dailyAllowanceAtStartOfDay - todaySpent).coerceAtLeast(0L)

    val needPaise = spendingTxns.filter { it.tag == SpendTag.NEED }.sumOf { it.amountPaise }
    val wantPaise = spendingTxns.filter { it.tag == SpendTag.WANT }.sumOf { it.amountPaise }
    val wastePaise = spendingTxns.filter { it.tag == SpendTag.WASTE }.sumOf { it.amountPaise }

    val wantWasteShare =
      if (totalSpent > 0L) ((wantPaise + wastePaise).toFloat() / totalSpent.toFloat()) * 100f
      else 0f

    val savingsRate =
      if (incomePaise > 0L) {
        val savedPaise = (incomePaise - totalSpent).coerceAtLeast(0L)
        (savedPaise.toFloat() / incomePaise.toFloat()) * 100f
      } else 0f

    val prevSpendingTxns = prevMonthTransactions.filter { it.categoryId !in savingsIds }
    val prevTotalSpent = prevSpendingTxns.sumOf { it.amountPaise }
    val prevWantWasteShare =
      if (prevTotalSpent > 0L) {
        val pw =
          prevSpendingTxns
            .filter { it.tag == SpendTag.WANT || it.tag == SpendTag.WASTE }
            .sumOf { it.amountPaise }
        (pw.toFloat() / prevTotalSpent.toFloat()) * 100f
      } else null

    val prevIncome = prevMonthConfig?.incomePaise ?: 0L
    val prevSavingsRate =
      if (prevIncome > 0L && prevMonthTransactions.isNotEmpty()) {
        val saved = (prevIncome - prevTotalSpent).coerceAtLeast(0L)
        (saved.toFloat() / prevIncome.toFloat()) * 100f
      } else null

    return MonthSuccessMetrics(
      totalIncomePaise = incomePaise,
      totalAllocatedPaise = totalAllocated,
      unassignedPaise = unassigned,
      spendableBudgetPaise = spendableBudget,
      totalSpentPaise = totalSpent,
      todaySpentPaise = todaySpent,
      safeToSpendTodayPaise = safeToday,
      daysLeft = daysLeft,
      needPaise = needPaise,
      wantPaise = wantPaise,
      wastePaise = wastePaise,
      wantPlusWasteSharePercent = wantWasteShare,
      savingsRatePercent = savingsRate,
      prevWantPlusWasteSharePercent = prevWantWasteShare,
      prevSavingsRatePercent = prevSavingsRate,
    )
  }

  fun buildCategorySummaries(
    categories: List<CategoryEntity>,
    allocations: List<CategoryAllocationEntity>,
    monthTransactions: List<TransactionEntity>,
  ): List<CategoryBudgetSummary> {
    val allocByCat = allocations.associateBy { it.categoryId }
    val txByCat = monthTransactions.groupBy { it.categoryId }
    return categories.map { cat ->
      val alloc = allocByCat[cat.id]?.allocatedPaise ?: 0L
      val txns = txByCat[cat.id].orEmpty()
      CategoryBudgetSummary(
        category = cat,
        allocatedPaise = alloc,
        spentPaise = txns.sumOf { it.amountPaise },
        needPaise = txns.filter { it.tag == SpendTag.NEED }.sumOf { it.amountPaise },
        wantPaise = txns.filter { it.tag == SpendTag.WANT }.sumOf { it.amountPaise },
        wastePaise = txns.filter { it.tag == SpendTag.WASTE }.sumOf { it.amountPaise },
        transactionCount = txns.size,
      )
    }
  }

  fun buildBurnDownSeries(
    allocatedPaise: Long,
    categoryTransactions: List<TransactionEntity>,
    yearMonth: String,
    nowMillis: Long = System.currentTimeMillis(),
  ): BurnDownSeries {
    val totalDays = LedgerDateUtils.daysInMonth(yearMonth)
    val currentYm = LedgerDateUtils.currentYearMonth(nowMillis)
    val cutoffDay =
      if (yearMonth == currentYm) LedgerDateUtils.dayOfMonth(nowMillis) else totalDays

    val spendByDay = LongArray(totalDays + 1)
    for (tx in categoryTransactions) {
      val d = LedgerDateUtils.dayOfMonth(tx.timestampMillis).coerceIn(1, totalDays)
      spendByDay[d] += tx.amountPaise
    }

    val days = (1..totalDays).toList()
    val ideal = mutableListOf<Float>()
    val actual = mutableListOf<Float>()
    var cumulativeSpent = 0L
    val allocatedRupees = allocatedPaise / 100f

    for (d in 1..totalDays) {
      cumulativeSpent += spendByDay[d]
      val idealRem = allocatedRupees * ((totalDays - d).toFloat() / totalDays.toFloat())
      ideal.add(idealRem.coerceAtLeast(0f))
      if (d <= cutoffDay) {
        val rem = (allocatedPaise - cumulativeSpent) / 100f
        actual.add(rem)
      }
    }

    return BurnDownSeries(
      days = days,
      actualRemainingRupees = actual,
      idealRemainingRupees = ideal,
    )
  }

  fun buildSixMonthTrend(
    categoryId: Long?,
    endYearMonth: String,
    allTransactions: List<TransactionEntity>,
    allAllocations: List<CategoryAllocationEntity>,
  ): List<MonthTrendPoint> {
    val months = LedgerDateUtils.trailingMonths(endYearMonth, 6)
    return months.map { ym ->
      val budgetPaise =
        allAllocations
          .filter { it.yearMonth == ym && (categoryId == null || it.categoryId == categoryId) }
          .sumOf { it.allocatedPaise }
      val actualPaise =
        allTransactions
          .filter { it.yearMonth == ym && (categoryId == null || it.categoryId == categoryId) }
          .sumOf { it.amountPaise }
      MonthTrendPoint(
        yearMonth = ym,
        label = LedgerDateUtils.formatShortMonth(ym),
        budgetRupees = budgetPaise / 100f,
        actualRupees = actualPaise / 100f,
      )
    }
  }

  fun buildTopMerchants(transactions: List<TransactionEntity>, limit: Int = 5): List<MerchantSpend> {
    return transactions
      .groupBy { it.merchantName.ifBlank { "Unnamed Merchant" } }
      .map { (name, txns) ->
        val dominant =
          txns
            .groupingBy { it.tag }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key ?: SpendTag.NEED
        MerchantSpend(
          merchantName = name,
          totalPaise = txns.sumOf { it.amountPaise },
          count = txns.size,
          dominantTag = dominant,
        )
      }
      .sortedByDescending { it.totalPaise }
      .take(limit)
  }

  fun buildDailySpendMap(
    yearMonth: String,
    transactions: List<TransactionEntity>,
  ): Map<Int, Long> {
    val result = mutableMapOf<Int, Long>()
    transactions
      .filter { it.yearMonth == yearMonth }
      .forEach { tx ->
        val day = LedgerDateUtils.dayOfMonth(tx.timestampMillis)
        result[day] = (result[day] ?: 0L) + tx.amountPaise
      }
    return result
  }

  fun buildAccountBalances(
    yearMonth: String,
    accounts: List<BankAccountEntity>,
    allOpeningBalances: List<MonthlyAccountBalanceEntity>,
    allTransactions: List<TransactionEntity>,
    allTransfers: List<AccountTransferEntity>,
  ): List<AccountBalanceSummary> {
    val explicitByAccAndMonth =
      allOpeningBalances.associateBy { it.accountId to it.yearMonth }
    val txByAccAndMonth = allTransactions.groupBy { it.accountId to it.yearMonth }
    val transferOutByAccAndMonth = allTransfers.groupBy { it.fromAccountId to it.yearMonth }
    val transferInByAccAndMonth = allTransfers.groupBy { it.toAccountId to it.yearMonth }

    return accounts.map { acc ->
      val explicitThisMonth = explicitByAccAndMonth[acc.id to yearMonth]
      val (openingPaise, isCarriedForward) =
        if (explicitThisMonth != null) {
          explicitThisMonth.openingBalancePaise to false
        } else {
          computeCarriedForwardOpening(
            targetYearMonth = yearMonth,
            accountId = acc.id,
            allOpeningBalances = allOpeningBalances,
            allTransactions = allTransactions,
            allTransfers = allTransfers,
          )
        }

      val monthTxns = txByAccAndMonth[acc.id to yearMonth].orEmpty()
      val spent = monthTxns.sumOf { it.amountPaise }
      val transferOut = transferOutByAccAndMonth[acc.id to yearMonth].orEmpty().sumOf { it.amountPaise }
      val transferIn = transferInByAccAndMonth[acc.id to yearMonth].orEmpty().sumOf { it.amountPaise }
      val paidForPrimary =
        if (acc.isPrimary) 0L
        else monthTxns.filter { it.paidForPrimary }.sumOf { it.amountPaise }

      AccountBalanceSummary(
        account = acc,
        openingBalancePaise = openingPaise,
        isCarriedForward = isCarriedForward,
        spentPaise = spent,
        transferInPaise = transferIn,
        transferOutPaise = transferOut,
        currentBalancePaise = openingPaise - spent - transferOut + transferIn,
        paidForPrimaryPaise = paidForPrimary,
      )
    }
  }

  private fun computeCarriedForwardOpening(
    targetYearMonth: String,
    accountId: Long,
    allOpeningBalances: List<MonthlyAccountBalanceEntity>,
    allTransactions: List<TransactionEntity>,
    allTransfers: List<AccountTransferEntity>,
  ): Pair<Long, Boolean> {
    val priorExplicit =
      allOpeningBalances
        .filter { it.accountId == accountId && it.yearMonth < targetYearMonth }
        .associateBy { it.yearMonth }

    val priorActivityMonths = buildSet {
      priorExplicit.keys.forEach { add(it) }
      allTransactions
        .filter { it.accountId == accountId && it.yearMonth < targetYearMonth }
        .forEach { add(it.yearMonth) }
      allTransfers
        .filter {
          (it.fromAccountId == accountId || it.toAccountId == accountId) &&
            it.yearMonth < targetYearMonth
        }
        .forEach { add(it.yearMonth) }
    }

    if (priorActivityMonths.isEmpty()) {
      return 0L to false
    }

    val latestExplicitMonth = priorExplicit.keys.maxOrNull()
    val startMonth = latestExplicitMonth ?: priorActivityMonths.minOrNull()!!
    val relevantMonths = priorActivityMonths.filter { it >= startMonth }.sorted()

    var runningBalance = 0L
    for (ym in relevantMonths) {
      val explicit = priorExplicit[ym]
      if (explicit != null) {
        runningBalance = explicit.openingBalancePaise
      }
      val spent =
        allTransactions
          .filter { it.accountId == accountId && it.yearMonth == ym }
          .sumOf { it.amountPaise }
      val outAmt =
        allTransfers
          .filter { it.fromAccountId == accountId && it.yearMonth == ym }
          .sumOf { it.amountPaise }
      val inAmt =
        allTransfers
          .filter { it.toAccountId == accountId && it.yearMonth == ym }
          .sumOf { it.amountPaise }
      runningBalance = runningBalance - spent - outAmt + inAmt
    }

    return runningBalance to true
  }
}
