package com.example.data.repo

import com.example.data.db.LeakDao
import com.example.data.model.AlertStatus
import com.example.data.model.CapturedAlertEntity
import com.example.data.model.CategoryAllocationEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.MonthlyConfigEntity
import com.example.data.model.RecurringRuleEntity
import com.example.data.model.SpendTag
import com.example.data.model.SundayReviewEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionSource
import com.example.data.model.WishlistItemEntity
import com.example.data.model.WishlistStatus
import com.example.data.model.WorthItStatus
import com.example.domain.LedgerDateUtils
import com.example.domain.SundayReviewGenerator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class LeakRepository(
  private val dao: LeakDao,
  private val onDataMutated: suspend () -> Unit = {},
) {

  val categories: Flow<List<CategoryEntity>> = dao.observeCategories()
  val allMonthlyConfigs: Flow<List<MonthlyConfigEntity>> = dao.observeAllMonthlyConfigs()
  val allAllocations: Flow<List<CategoryAllocationEntity>> = dao.observeAllAllocations()
  val allTransactions: Flow<List<TransactionEntity>> = dao.observeAllTransactions()
  val pendingAlerts: Flow<List<CapturedAlertEntity>> = dao.observePendingAlerts()
  val wishlistItems: Flow<List<WishlistItemEntity>> = dao.observeWishlistItems()
  val recurringRules: Flow<List<RecurringRuleEntity>> = dao.observeRecurringRules()
  val sundayReviews: Flow<List<SundayReviewEntity>> = dao.observeSundayReviews()
  val recentMerchants: Flow<List<String>> = dao.observeRecentMerchants()

  fun observeMonthlyConfig(yearMonth: String): Flow<MonthlyConfigEntity?> =
    dao.observeMonthlyConfig(yearMonth)

  fun observeAllocations(yearMonth: String): Flow<List<CategoryAllocationEntity>> =
    dao.observeAllocations(yearMonth)

  fun observeTransactionsForMonth(yearMonth: String): Flow<List<TransactionEntity>> =
    dao.observeTransactionsForMonth(yearMonth)

  fun observeDueWorthIt(nowMillis: Long = System.currentTimeMillis()): Flow<List<TransactionEntity>> =
    dao.observeDueWorthItTransactions(nowMillis)

  suspend fun ensureStarterCategoriesIfEmpty(): List<CategoryEntity> {
    val existing = dao.getAllCategories()
    if (existing.isNotEmpty()) return existing
    val starters =
      listOf(
        CategoryEntity(
          name = "Rent & Bills",
          iconKey = "home",
          colorHex = 0xFF34D399L,
          sortOrder = 0,
        ),
        CategoryEntity(
          name = "Groceries",
          iconKey = "shopping_basket",
          colorHex = 0xFF38BDF8L,
          sortOrder = 1,
        ),
        CategoryEntity(
          name = "Dining & Tea",
          iconKey = "restaurant",
          colorHex = 0xFFFBBF24L,
          sortOrder = 2,
        ),
        CategoryEntity(
          name = "Transport & Fuel",
          iconKey = "directions_car",
          colorHex = 0xFFA78BFAL,
          sortOrder = 3,
        ),
        CategoryEntity(
          name = "Shopping & Impulse",
          iconKey = "shopping_bag",
          colorHex = 0xFFFB7185L,
          sortOrder = 4,
        ),
        CategoryEntity(
          name = "Health & Care",
          iconKey = "favorite",
          colorHex = 0xFF2DD4BFL,
          sortOrder = 5,
        ),
        CategoryEntity(
          name = "Savings & SIP",
          iconKey = "savings",
          colorHex = 0xFF10B981L,
          sortOrder = 6,
          isSavingsEnvelope = true,
        ),
      )
    dao.insertCategories(starters)
    return dao.getAllCategories()
  }

  suspend fun saveMonthlyPlan(
    yearMonth: String,
    incomePaise: Long,
    workHoursPerMonth: Int,
    allocations: Map<Long, Long>,
  ) {
    dao.upsertMonthlyConfig(
      MonthlyConfigEntity(
        yearMonth = yearMonth,
        incomePaise = incomePaise,
        workHoursPerMonth = workHoursPerMonth,
      )
    )
    val entities =
      allocations.map { (catId, amount) ->
        CategoryAllocationEntity(
          yearMonth = yearMonth,
          categoryId = catId,
          allocatedPaise = amount.coerceAtLeast(0L),
        )
      }
    dao.upsertAllocations(entities)
    onDataMutated()
  }

  suspend fun copyPreviousPlanToMonth(targetYearMonth: String): Boolean {
    val prevYm = LedgerDateUtils.previousYearMonth(targetYearMonth)
    val prevConfig = dao.observeMonthlyConfig(prevYm).first() ?: return false
    val prevAllocs = dao.observeAllocations(prevYm).first()
    dao.upsertMonthlyConfig(prevConfig.copy(yearMonth = targetYearMonth))
    dao.upsertAllocations(prevAllocs.map { it.copy(yearMonth = targetYearMonth) })
    onDataMutated()
    return true
  }

  suspend fun addCategory(name: String, iconKey: String, colorHex: Long, isSavings: Boolean): Long {
    val current = dao.getAllCategories()
    val id =
      dao.insertCategory(
        CategoryEntity(
          name = name.trim(),
          iconKey = iconKey,
          colorHex = colorHex,
          sortOrder = current.size,
          isSavingsEnvelope = isSavings,
        )
      )
    onDataMutated()
    return id
  }

  suspend fun logTransaction(
    amountPaise: Long,
    categoryId: Long,
    tag: SpendTag,
    merchantName: String,
    note: String = "",
    timestampMillis: Long = System.currentTimeMillis(),
    source: TransactionSource = TransactionSource.MANUAL,
  ): Long {
    val needsWorthIt = tag != SpendTag.NEED
    val threeDaysMillis = 3L * 24L * 60L * 60L * 1000L
    val id =
      dao.insertTransaction(
        TransactionEntity(
          amountPaise = amountPaise,
          categoryId = categoryId,
          tag = tag,
          merchantName = merchantName.trim().ifBlank { "Cash / UPI" },
          note = note.trim(),
          timestampMillis = timestampMillis,
          yearMonth = LedgerDateUtils.yearMonthFromMillis(timestampMillis),
          source = source,
          worthItStatus = if (needsWorthIt) WorthItStatus.PENDING else WorthItStatus.NONE,
          worthItDueMillis = if (needsWorthIt) timestampMillis + threeDaysMillis else null,
        )
      )
    onDataMutated()
    return id
  }

  suspend fun deleteTransaction(id: Long) {
    dao.deleteTransactionById(id)
    onDataMutated()
  }

  suspend fun answerWorthIt(transactionId: Long, status: WorthItStatus) {
    dao.updateWorthItStatus(transactionId, status)
    onDataMutated()
  }

  suspend fun addToWishlist(
    title: String,
    amountPaise: Long,
    categoryId: Long,
    intendedTag: SpendTag,
    waitHours: Int,
    nowMillis: Long = System.currentTimeMillis(),
  ): Long {
    val unlockMillis = nowMillis + waitHours * 60L * 60L * 1000L
    val id =
      dao.insertWishlistItem(
        WishlistItemEntity(
          title = title.trim().ifBlank { "Impulse Item" },
          amountPaise = amountPaise,
          categoryId = categoryId,
          intendedTag = intendedTag,
          waitHours = waitHours,
          createdAtMillis = nowMillis,
          unlockAtMillis = unlockMillis,
          status = WishlistStatus.COOLING,
        )
      )
    onDataMutated()
    return id
  }

  suspend fun refreshReadyWishlistItems(nowMillis: Long = System.currentTimeMillis()): Int {
    val unlocked = dao.getUnlockedCoolingItems(nowMillis)
    unlocked.forEach { dao.updateWishlistStatus(it.id, WishlistStatus.READY) }
    if (unlocked.isNotEmpty()) onDataMutated()
    return unlocked.size
  }

  suspend fun resolveWishlistBuy(item: WishlistItemEntity) {
    dao.updateWishlistStatus(item.id, WishlistStatus.BOUGHT)
    logTransaction(
      amountPaise = item.amountPaise,
      categoryId = item.categoryId,
      tag = item.intendedTag,
      merchantName = item.title,
      note = "Bought after ${item.waitHours}h cooling-off",
      source = TransactionSource.WISHLIST,
    )
  }

  suspend fun resolveWishlistSkip(itemId: Long) {
    dao.updateWishlistStatus(itemId, WishlistStatus.SKIPPED)
    onDataMutated()
  }

  suspend fun enqueueCapturedAlert(
    packageName: String,
    rawTitle: String,
    rawText: String,
    amountPaise: Long,
    merchantName: String,
    nowMillis: Long = System.currentTimeMillis(),
  ): Boolean {
    val fingerprint = "$packageName|$amountPaise|${merchantName.lowercase()}"
    val recentDup = dao.findRecentAlertByFingerprint(fingerprint, nowMillis - 120_000L)
    if (recentDup != null) return false

    val suggestedCat =
      dao.findLastCategoryForMerchant(merchantName)
        ?: dao.getAllCategories().firstOrNull { !it.isSavingsEnvelope }?.id

    dao.insertAlert(
      CapturedAlertEntity(
        packageName = packageName,
        rawTitle = rawTitle,
        rawText = rawText,
        parsedAmountPaise = amountPaise,
        parsedMerchant = merchantName,
        suggestedCategoryId = suggestedCat,
        receivedAtMillis = nowMillis,
        status = AlertStatus.PENDING,
        fingerprint = fingerprint,
      )
    )
    onDataMutated()
    return true
  }

  suspend fun confirmAlert(
    alert: CapturedAlertEntity,
    categoryId: Long,
    tag: SpendTag,
    merchantOverride: String = alert.parsedMerchant,
  ) {
    dao.updateAlertStatus(alert.id, AlertStatus.CONFIRMED)
    logTransaction(
      amountPaise = alert.parsedAmountPaise,
      categoryId = categoryId,
      tag = tag,
      merchantName = merchantOverride,
      note = "Auto-captured from alert",
      timestampMillis = alert.receivedAtMillis,
      source = TransactionSource.NOTIFICATION,
    )
  }

  suspend fun dismissAlert(alertId: Long) {
    dao.updateAlertStatus(alertId, AlertStatus.DISMISSED)
  }

  suspend fun saveRecurringRule(rule: RecurringRuleEntity): Long {
    val id = dao.upsertRecurringRule(rule)
    processDueRecurringRules()
    return id
  }

  suspend fun deleteRecurringRule(id: Long) {
    dao.deleteRecurringRule(id)
  }

  suspend fun processDueRecurringRules(nowMillis: Long = System.currentTimeMillis()): Int {
    val currentYm = LedgerDateUtils.currentYearMonth(nowMillis)
    val today = LedgerDateUtils.dayOfMonth(nowMillis)
    val active = dao.getActiveRecurringRules()
    var count = 0
    for (rule in active) {
      if (rule.lastPostedYearMonth != currentYm && today >= rule.dayOfMonth) {
        logTransaction(
          amountPaise = rule.amountPaise,
          categoryId = rule.categoryId,
          tag = rule.tag,
          merchantName = rule.title,
          note = "Recurring entry",
          timestampMillis = nowMillis,
          source = TransactionSource.RECURRING,
        )
        dao.upsertRecurringRule(rule.copy(lastPostedYearMonth = currentYm))
        count++
      }
    }
    return count
  }

  suspend fun generateOrGetSundayReview(
    nowMillis: Long = System.currentTimeMillis(),
    forceRefresh: Boolean = false,
  ): SundayReviewEntity {
    val weekKey = LedgerDateUtils.currentWeekKey(nowMillis)
    if (!forceRefresh) {
      val existing = dao.getSundayReview(weekKey)
      if (existing != null) return existing
    }
    val ym = LedgerDateUtils.currentYearMonth(nowMillis)
    val prevYm = LedgerDateUtils.previousYearMonth(ym)
    val categories = dao.getAllCategories()
    val allocs = dao.observeAllocations(ym).first()
    val txns = dao.getTransactionsForMonth(ym)
    val prevTxns = dao.getTransactionsForMonth(prevYm)
    val wishlist = dao.getAllWishlistItems()

    val generated =
      SundayReviewGenerator.generate(
        weekKey = weekKey,
        yearMonth = ym,
        categories = categories,
        allocations = allocs,
        monthTransactions = txns,
        prevMonthTransactions = prevTxns,
        wishlistItems = wishlist,
        nowMillis = nowMillis,
      )
    dao.upsertSundayReview(generated)
    return generated
  }

  suspend fun applySundayReviewAction(review: SundayReviewEntity) {
    if (review.applied || review.suggestedCategoryId == null || review.suggestedDeltaPaise == 0L) {
      dao.markSundayReviewApplied(review.weekKey)
      return
    }
    val nextYm = LedgerDateUtils.nextYearMonth(LedgerDateUtils.currentYearMonth())
    val currentYm = LedgerDateUtils.currentYearMonth()
    // Ensure next month has allocations cloned if not yet initialized
    val nextAllocs = dao.observeAllocations(nextYm).first()
    val baseAllocs =
      if (nextAllocs.isNotEmpty()) nextAllocs
      else {
        val curConfig = dao.observeMonthlyConfig(currentYm).first()
        if (curConfig != null) dao.upsertMonthlyConfig(curConfig.copy(yearMonth = nextYm))
        dao.observeAllocations(currentYm).first().map { it.copy(yearMonth = nextYm) }
      }

    val categories = dao.getAllCategories()
    val savingsCat = categories.firstOrNull { it.isSavingsEnvelope }
    val mutableMap = baseAllocs.associate { it.categoryId to it.allocatedPaise }.toMutableMap()

    val targetCur = mutableMap[review.suggestedCategoryId] ?: 0L
    val newTarget = (targetCur + review.suggestedDeltaPaise).coerceAtLeast(0L)
    val actualSavedDelta = targetCur - newTarget
    mutableMap[review.suggestedCategoryId] = newTarget

    if (savingsCat != null && actualSavedDelta > 0L) {
      mutableMap[savingsCat.id] = (mutableMap[savingsCat.id] ?: 0L) + actualSavedDelta
    }

    dao.upsertAllocations(
      mutableMap.map { (catId, amount) ->
        CategoryAllocationEntity(yearMonth = nextYm, categoryId = catId, allocatedPaise = amount)
      }
    )
    dao.markSundayReviewApplied(review.weekKey)
    onDataMutated()
  }
}
