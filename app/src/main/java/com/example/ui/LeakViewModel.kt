package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LeakAppGraph
import com.example.data.model.CapturedAlertEntity
import com.example.data.model.CategoryAllocationEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.MonthlyConfigEntity
import com.example.data.model.RecurringRuleEntity
import com.example.data.model.SpendTag
import com.example.data.model.SundayReviewEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.WishlistItemEntity
import com.example.data.model.WorthItStatus
import com.example.data.prefs.UserSettings
import com.example.domain.BudgetMathEngine
import com.example.domain.CategoryBudgetSummary
import com.example.domain.LedgerDateUtils
import com.example.domain.MonthSuccessMetrics
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LeakTab {
  TODAY,
  BUDGET,
  INSIGHTS,
  HABITS,
}

data class TransactionDrillDownFilter(
  val title: String,
  val subtitle: String,
  val transactions: List<TransactionEntity>,
)

data class LeakUiState(
  val isReady: Boolean = false,
  val settings: UserSettings = UserSettings(),
  val selectedYearMonth: String = LedgerDateUtils.currentYearMonth(),
  val currentMonthConfig: MonthlyConfigEntity? = null,
  val categories: List<CategoryEntity> = emptyList(),
  val allocations: List<CategoryAllocationEntity> = emptyList(),
  val allAllocations: List<CategoryAllocationEntity> = emptyList(),
  val monthTransactions: List<TransactionEntity> = emptyList(),
  val allTransactions: List<TransactionEntity> = emptyList(),
  val pendingAlerts: List<CapturedAlertEntity> = emptyList(),
  val wishlistItems: List<WishlistItemEntity> = emptyList(),
  val dueWorthItItems: List<TransactionEntity> = emptyList(),
  val recurringRules: List<RecurringRuleEntity> = emptyList(),
  val latestSundayReview: SundayReviewEntity? = null,
  val recentMerchants: List<String> = emptyList(),
  val metrics: MonthSuccessMetrics =
    BudgetMathEngine.computeMonthMetrics(
      yearMonth = LedgerDateUtils.currentYearMonth(),
      config = null,
      categories = emptyList(),
      allocations = emptyList(),
      monthTransactions = emptyList(),
      prevMonthConfig = null,
      prevMonthTransactions = emptyList(),
    ),
  val categorySummaries: List<CategoryBudgetSummary> = emptyList(),
  val selectedCategoryDetailId: Long? = null,
  val drillDownFilter: TransactionDrillDownFilter? = null,
  val statusMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class LeakViewModel(application: Application) : AndroidViewModel(application) {

  private val graph = LeakAppGraph.get(application)
  private val repo = graph.repository
  private val settingsRepo = graph.settingsRepository
  private val backupManager = graph.backupManager

  private val selectedYearMonth = MutableStateFlow(LedgerDateUtils.currentYearMonth())
  private val selectedCategoryDetailId = MutableStateFlow<Long?>(null)
  private val drillDownFilter = MutableStateFlow<TransactionDrillDownFilter?>(null)
  private val statusMessage = MutableStateFlow<String?>(null)
  private val initialized = MutableStateFlow(false)

  init {
    viewModelScope.launch {
      repo.ensureStarterCategoriesIfEmpty()
      repo.refreshReadyWishlistItems()
      repo.processDueRecurringRules()
      initialized.value = true
    }
  }

  private val monthConfigFlow =
    selectedYearMonth.flatMapLatest { ym -> repo.observeMonthlyConfig(ym) }

  private val prevMonthConfigFlow =
    selectedYearMonth.flatMapLatest { ym ->
      repo.observeMonthlyConfig(LedgerDateUtils.previousYearMonth(ym))
    }

  private val monthAllocationsFlow =
    selectedYearMonth.flatMapLatest { ym -> repo.observeAllocations(ym) }

  private val coreDataFlow =
    combine(
      settingsRepo.settingsFlow,
      selectedYearMonth,
      monthConfigFlow,
      prevMonthConfigFlow,
      repo.categories,
    ) { settings, ym, config, prevConfig, categories ->
      CoreBundle(settings, ym, config, prevConfig, categories)
    }

  private val ledgerDataFlow =
    combine(
      monthAllocationsFlow,
      repo.allAllocations,
      repo.allTransactions,
      repo.pendingAlerts,
      repo.wishlistItems,
    ) { monthAllocs, allAllocs, allTxns, alerts, wishlist ->
      LedgerBundle(monthAllocs, allAllocs, allTxns, alerts, wishlist)
    }

  private val habitDataFlow =
    combine(
      repo.recurringRules,
      repo.sundayReviews,
      repo.recentMerchants,
      repo.observeDueWorthIt(),
      initialized,
    ) { recurring, reviews, merchants, dueWorthIt, isReady ->
      HabitBundle(recurring, reviews, merchants, dueWorthIt, isReady)
    }

  private val uiModalFlow =
    combine(selectedCategoryDetailId, drillDownFilter, statusMessage) {
      catId,
      drillDown,
      message ->
      Triple(catId, drillDown, message)
    }

  val uiState: StateFlow<LeakUiState> =
    combine(coreDataFlow, ledgerDataFlow, habitDataFlow, uiModalFlow) {
        core,
        ledger,
        habit,
        modals ->
        val ym = core.yearMonth
        val prevYm = LedgerDateUtils.previousYearMonth(ym)
        val monthTxns = ledger.allTransactions.filter { it.yearMonth == ym }
        val prevMonthTxns = ledger.allTransactions.filter { it.yearMonth == prevYm }

        val metrics =
          BudgetMathEngine.computeMonthMetrics(
            yearMonth = ym,
            config = core.config,
            categories = core.categories,
            allocations = ledger.monthAllocations,
            monthTransactions = monthTxns,
            prevMonthConfig = core.prevConfig,
            prevMonthTransactions = prevMonthTxns,
          )
        val summaries =
          BudgetMathEngine.buildCategorySummaries(
            categories = core.categories,
            allocations = ledger.monthAllocations,
            monthTransactions = monthTxns,
          )

        val currentWeekKey = LedgerDateUtils.currentWeekKey()
        val latestReview =
          habit.reviews.firstOrNull { it.weekKey == currentWeekKey }
            ?: habit.reviews.firstOrNull()

        LeakUiState(
          isReady = habit.isReady,
          settings = core.settings,
          selectedYearMonth = ym,
          currentMonthConfig = core.config,
          categories = core.categories,
          allocations = ledger.monthAllocations,
          allAllocations = ledger.allAllocations,
          monthTransactions = monthTxns,
          allTransactions = ledger.allTransactions,
          pendingAlerts = ledger.alerts,
          wishlistItems = ledger.wishlist,
          dueWorthItItems = habit.dueWorthIt,
          recurringRules = habit.recurring,
          latestSundayReview = latestReview,
          recentMerchants = habit.merchants,
          metrics = metrics,
          categorySummaries = summaries,
          selectedCategoryDetailId = modals.first,
          drillDownFilter = modals.second,
          statusMessage = modals.third,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LeakUiState(),
      )

  fun clearStatusMessage() {
    statusMessage.value = null
  }

  fun selectMonth(yearMonth: String) {
    selectedYearMonth.value = yearMonth
  }

  fun previousMonth() {
    selectedYearMonth.value = LedgerDateUtils.previousYearMonth(selectedYearMonth.value)
  }

  fun nextMonth() {
    selectedYearMonth.value = LedgerDateUtils.nextYearMonth(selectedYearMonth.value)
  }

  fun openCategoryDetail(categoryId: Long?) {
    selectedCategoryDetailId.value = categoryId
  }

  fun openDrillDown(title: String, subtitle: String, transactions: List<TransactionEntity>) {
    drillDownFilter.value = TransactionDrillDownFilter(title, subtitle, transactions)
  }

  fun closeDrillDown() {
    drillDownFilter.value = null
  }

  fun completeGuidedSetup(
    incomePaise: Long,
    workHoursPerMonth: Int,
    allocations: Map<Long, Long>,
    autoCaptureEnabled: Boolean,
  ) {
    viewModelScope.launch {
      repo.saveMonthlyPlan(
        yearMonth = selectedYearMonth.value,
        incomePaise = incomePaise,
        workHoursPerMonth = workHoursPerMonth,
        allocations = allocations,
      )
      settingsRepo.setAutoCaptureEnabled(autoCaptureEnabled)
      settingsRepo.setOnboardingCompleted(true)
      statusMessage.value = "Monthly budget locked with ₹0 unassigned"
    }
  }

  fun saveMonthlyBudget(
    incomePaise: Long,
    workHoursPerMonth: Int,
    allocations: Map<Long, Long>,
  ) {
    viewModelScope.launch {
      repo.saveMonthlyPlan(
        yearMonth = selectedYearMonth.value,
        incomePaise = incomePaise,
        workHoursPerMonth = workHoursPerMonth,
        allocations = allocations,
      )
      statusMessage.value = "Budget updated for ${LedgerDateUtils.formatMonthLabel(selectedYearMonth.value)}"
    }
  }

  fun copyPreviousMonthPlan() {
    viewModelScope.launch {
      val ok = repo.copyPreviousPlanToMonth(selectedYearMonth.value)
      statusMessage.value =
        if (ok) "Copied last month's envelopes" else "No previous month plan found"
    }
  }

  fun addCategory(name: String, iconKey: String, colorHex: Long, isSavings: Boolean) {
    if (name.isBlank()) return
    viewModelScope.launch {
      repo.addCategory(name, iconKey, colorHex, isSavings)
      statusMessage.value = "Added category \"$name\""
    }
  }

  fun logTransaction(
    amountPaise: Long,
    categoryId: Long,
    tag: SpendTag,
    merchantName: String,
    note: String,
  ) {
    viewModelScope.launch {
      repo.logTransaction(
        amountPaise = amountPaise,
        categoryId = categoryId,
        tag = tag,
        merchantName = merchantName,
        note = note,
      )
      statusMessage.value = "Logged ${BudgetMathEngine.formatRupees(amountPaise)}"
    }
  }

  fun deleteTransaction(id: Long) {
    viewModelScope.launch {
      repo.deleteTransaction(id)
      // Also keep drill-down list in sync if open
      drillDownFilter.value?.let { current ->
        drillDownFilter.value =
          current.copy(transactions = current.transactions.filterNot { it.id == id })
      }
      statusMessage.value = "Transaction removed"
    }
  }

  fun parkOnWishlist(
    title: String,
    amountPaise: Long,
    categoryId: Long,
    intendedTag: SpendTag,
    waitHours: Int,
  ) {
    viewModelScope.launch {
      repo.addToWishlist(
        title = title,
        amountPaise = amountPaise,
        categoryId = categoryId,
        intendedTag = intendedTag,
        waitHours = waitHours,
      )
      statusMessage.value = "Parked on ${waitHours}h cooling-off wishlist"
    }
  }

  fun buyWishlistItem(item: WishlistItemEntity) {
    viewModelScope.launch {
      repo.resolveWishlistBuy(item)
      statusMessage.value = "Logged ${item.title}"
    }
  }

  fun skipWishlistItem(item: WishlistItemEntity) {
    viewModelScope.launch {
      repo.resolveWishlistSkip(item.id)
      statusMessage.value =
        "Saved ${BudgetMathEngine.formatRupees(item.amountPaise)} by skipping ${item.title}"
    }
  }

  fun answerWorthIt(txId: Long, status: WorthItStatus) {
    viewModelScope.launch {
      repo.answerWorthIt(txId, status)
      statusMessage.value = "Check-in saved"
    }
  }

  fun confirmAlert(
    alert: CapturedAlertEntity,
    categoryId: Long,
    tag: SpendTag,
    merchantName: String,
  ) {
    viewModelScope.launch {
      repo.confirmAlert(alert, categoryId, tag, merchantName)
      statusMessage.value = "Confirmed ${BudgetMathEngine.formatRupees(alert.parsedAmountPaise)}"
    }
  }

  fun dismissAlert(alertId: Long) {
    viewModelScope.launch { repo.dismissAlert(alertId) }
  }

  fun saveRecurringRule(
    title: String,
    amountPaise: Long,
    categoryId: Long,
    tag: SpendTag,
    dayOfMonth: Int,
  ) {
    viewModelScope.launch {
      repo.saveRecurringRule(
        RecurringRuleEntity(
          title = title.trim(),
          amountPaise = amountPaise,
          categoryId = categoryId,
          tag = tag,
          dayOfMonth = dayOfMonth.coerceIn(1, 28),
        )
      )
      statusMessage.value = "Saved recurring entry \"$title\""
    }
  }

  fun deleteRecurringRule(id: Long) {
    viewModelScope.launch { repo.deleteRecurringRule(id) }
  }

  fun refreshSundayReview() {
    viewModelScope.launch {
      repo.generateOrGetSundayReview(forceRefresh = true)
      statusMessage.value = "Sunday review refreshed"
    }
  }

  fun applySundayReviewAction(review: SundayReviewEntity) {
    viewModelScope.launch {
      repo.applySundayReviewAction(review)
      statusMessage.value = "Updated next month's budget envelopes"
    }
  }

  fun setImpulseThresholdPaise(paise: Long) {
    viewModelScope.launch { settingsRepo.setImpulseThresholdPaise(paise) }
  }

  fun setDefaultWaitHours(hours: Int) {
    viewModelScope.launch { settingsRepo.setDefaultWaitHours(hours) }
  }

  fun setAutoCaptureEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.setAutoCaptureEnabled(enabled) }
  }

  fun setSundayReminderEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.setSundayReminderEnabled(enabled) }
  }

  fun exportBackupJson(uri: Uri) {
    viewModelScope.launch {
      backupManager
        .exportJsonToUri(uri)
        .onSuccess { count ->
          settingsRepo.setLastBackupMillis(System.currentTimeMillis())
          statusMessage.value = "Backed up $count transactions"
        }
        .onFailure { statusMessage.value = "Backup failed: ${it.message}" }
    }
  }

  fun importBackupJson(uri: Uri) {
    viewModelScope.launch {
      backupManager
        .importJsonFromUri(uri)
        .onSuccess { count ->
          settingsRepo.setOnboardingCompleted(true)
          statusMessage.value = "Restored $count transactions"
        }
        .onFailure { statusMessage.value = "Restore failed: ${it.message}" }
    }
  }

  fun exportTransactionsCsv(uri: Uri) {
    viewModelScope.launch {
      backupManager
        .exportCsvToUri(uri)
        .onSuccess { count -> statusMessage.value = "Exported $count rows to CSV" }
        .onFailure { statusMessage.value = "CSV export failed: ${it.message}" }
    }
  }

  fun setBackupFolderUri(uri: Uri?) {
    viewModelScope.launch {
      settingsRepo.setBackupTreeUri(uri?.toString())
      if (uri != null) statusMessage.value = "Auto-backup folder saved"
    }
  }

  private data class CoreBundle(
    val settings: UserSettings,
    val yearMonth: String,
    val config: MonthlyConfigEntity?,
    val prevConfig: MonthlyConfigEntity?,
    val categories: List<CategoryEntity>,
  )

  private data class LedgerBundle(
    val monthAllocations: List<CategoryAllocationEntity>,
    val allAllocations: List<CategoryAllocationEntity>,
    val allTransactions: List<TransactionEntity>,
    val alerts: List<CapturedAlertEntity>,
    val wishlist: List<WishlistItemEntity>,
  )

  private data class HabitBundle(
    val recurring: List<RecurringRuleEntity>,
    val reviews: List<SundayReviewEntity>,
    val merchants: List<String>,
    val dueWorthIt: List<TransactionEntity>,
    val isReady: Boolean,
  )
}
