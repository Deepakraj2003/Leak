package com.example.domain

import com.example.data.model.CategoryAllocationEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.SpendTag
import com.example.data.model.SundayReviewEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.WishlistItemEntity
import com.example.data.model.WishlistStatus
import com.example.data.model.WorthItStatus

object SundayReviewGenerator {

  fun generate(
    weekKey: String,
    yearMonth: String,
    categories: List<CategoryEntity>,
    allocations: List<CategoryAllocationEntity>,
    monthTransactions: List<TransactionEntity>,
    prevMonthTransactions: List<TransactionEntity>,
    wishlistItems: List<WishlistItemEntity>,
    nowMillis: Long = System.currentTimeMillis(),
  ): SundayReviewEntity {
    val categoryMap = categories.associateBy { it.id }
    val allocMap = allocations.associateBy { it.categoryId }
    val spendableCategories = categories.filter { !it.isSavingsEnvelope }
    val savingsCategory = categories.firstOrNull { it.isSavingsEnvelope }

    val weekAgoMillis = nowMillis - 7L * 24L * 60L * 60L * 1000L
    val recentTxns = monthTransactions.filter { it.timestampMillis >= weekAgoMillis }
    val sourceTxns = recentTxns.ifEmpty { monthTransactions }

    // 1. Biggest Leak: highest Waste/Regret spend, else largest overspent category
    val wasteByCat =
      sourceTxns
        .filter { it.tag == SpendTag.WASTE || it.worthItStatus == WorthItStatus.NO }
        .groupBy { it.categoryId }
        .mapValues { (_, list) -> list.sumOf { it.amountPaise } }

    val topWasteEntry = wasteByCat.maxByOrNull { it.value }
    val biggestLeakCat: CategoryEntity?
    val biggestLeakPaise: Long
    val biggestLeakTitle: String

    if (topWasteEntry != null && topWasteEntry.value > 0L) {
      biggestLeakCat = categoryMap[topWasteEntry.key]
      biggestLeakPaise = topWasteEntry.value
      biggestLeakTitle =
        "${biggestLeakCat?.name ?: "Uncategorized"} (${BudgetMathEngine.formatRupees(biggestLeakPaise)} tagged Waste/Regret)"
    } else {
      val overPace =
        spendableCategories
          .map { cat ->
            val alloc = allocMap[cat.id]?.allocatedPaise ?: 0L
            val spent = monthTransactions.filter { it.categoryId == cat.id }.sumOf { it.amountPaise }
            cat to (spent - alloc)
          }
          .maxByOrNull { it.second }
      if (overPace != null && overPace.second > 0L) {
        biggestLeakCat = overPace.first
        biggestLeakPaise = overPace.second
        biggestLeakTitle =
          "${biggestLeakCat.name} (+${BudgetMathEngine.formatRupees(biggestLeakPaise)} over cap)"
      } else {
        val topWant =
          sourceTxns
            .filter { it.tag == SpendTag.WANT }
            .groupBy { it.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.amountPaise } }
            .maxByOrNull { it.value }
        biggestLeakCat = topWant?.key?.let { categoryMap[it] }
        biggestLeakPaise = topWant?.value ?: 0L
        biggestLeakTitle =
          if (biggestLeakPaise > 0L) {
            "${biggestLeakCat?.name ?: "Wants"} (${BudgetMathEngine.formatRupees(biggestLeakPaise)} in Wants)"
          } else {
            "No leaks detected yet this week"
          }
      }
    }

    // 2. One Win
    val skippedItems = wishlistItems.filter { it.status == WishlistStatus.SKIPPED }
    val skippedSavedPaise = skippedItems.sumOf { it.amountPaise }
    val curTotal = monthTransactions.sumOf { it.amountPaise }
    val curWW =
      monthTransactions
        .filter { it.tag == SpendTag.WANT || it.tag == SpendTag.WASTE }
        .sumOf { it.amountPaise }
    val prevTotal = prevMonthTransactions.sumOf { it.amountPaise }
    val prevWW =
      prevMonthTransactions
        .filter { it.tag == SpendTag.WANT || it.tag == SpendTag.WASTE }
        .sumOf { it.amountPaise }

    val curShare = if (curTotal > 0L) curWW * 100f / curTotal else 0f
    val prevShare = if (prevTotal > 0L) prevWW * 100f / prevTotal else null

    val winSummary =
      when {
        skippedSavedPaise > 0L ->
          "Resisted ${skippedItems.size} impulse buy(s) via cooling-off, saving ${BudgetMathEngine.formatRupees(skippedSavedPaise)}."
        prevShare != null && curTotal > 0L && curShare < prevShare ->
          String.format(
            "Want + Waste share dropped from %.0f%% to %.0f%% vs last month.",
            prevShare,
            curShare,
          )
        monthTransactions.any { it.tag == SpendTag.NEED } && wasteByCat.isEmpty() ->
          "Zero Waste entries logged across your active categories so far."
        else ->
          "Every rupee logged brings clearer visibility—keep tagging Need, Want & Waste."
      }

    // 3. One Action for next month's budget
    val suggestedDelta =
      if (biggestLeakCat != null && biggestLeakPaise >= 20_000L) {
        val trim = ((biggestLeakPaise / 10L) / 10_000L).coerceAtLeast(1L) * 10_000L
        -trim
      } else 0L

    val actionText =
      if (biggestLeakCat != null && suggestedDelta < 0L) {
        val trimAbs = -suggestedDelta
        val targetName = savingsCategory?.name ?: "Savings"
        "Trim ${biggestLeakCat.name} by ${BudgetMathEngine.formatRupees(trimAbs)} next month and route it to $targetName."
      } else {
        "Keep next month's zero-based envelopes locked and route any unspent buffer into Savings."
      }

    return SundayReviewEntity(
      weekKey = weekKey,
      generatedAtMillis = nowMillis,
      biggestLeakCategoryId = biggestLeakCat?.id,
      biggestLeakTitle = biggestLeakTitle,
      biggestLeakPaise = biggestLeakPaise,
      winSummary = winSummary,
      recommendedActionText = actionText,
      suggestedCategoryId = biggestLeakCat?.id,
      suggestedDeltaPaise = suggestedDelta,
      applied = false,
    )
  }
}
