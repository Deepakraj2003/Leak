package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LeakAppGraph
import com.example.data.model.AccountTransferEntity
import com.example.data.model.BankAccountEntity
import com.example.data.model.CapturedAlertEntity
import com.example.data.model.CategoryAllocationEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.MonthlyAccountBalanceEntity
import com.example.data.model.MonthlyConfigEntity
import com.example.data.model.RecurringRuleEntity
import com.example.data.model.SpendTag
import com.example.data.model.SundayReviewEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.WishlistItemEntity
import com.example.data.model.WorthItStatus
import com.example.data.prefs.UserSettings
import com.example.domain.AccountBalanceSummary
import com.example.domain.BudgetMathEngine
import com.example.domain.CategoryBudgetSummary
import com.example.domain.LedgerDateUtils
import com.example.domain.MonthSuccessMetrics
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
  val bankAccounts: List<BankAccountEntity> = emptyList(),
  val accountOpeningBalances: List<MonthlyAccountBalanceEntity> = emptyList(),
  val accountBalances: List<AccountBalanceSummary> = emptyList(),
  val monthTransfers: List<AccountTransferEntity> = emptyList(),
  val allTransfers: List<AccountTransferEntity> = emptyList(),
  val totalPaidByOtherBanksForPrimaryPaise: Long = 0L,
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

  private val coroutineErrorHandler = CoroutineExceptionHandler { _, throwable ->
    statusMessage.value = throwable.message ?: "Action could not be completed"
    initialized.value = true
  }

  init {
    viewModelScope.launch(coroutineErrorHandler) {
      withContext(Dispatchers.IO) {
        repo.ensureStarterDataIfEmpty()
        repo.refreshReadyWishlistItems()
        repo.processDueRecurringRules()
      }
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

  private val monthAccountBalancesFlow =
    selectedYearMonth.flatMapLatest { ym -> repo.observeAccountBalances(ym) }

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

  private val accountDataFlow =
    combine(
      repo.bankAccounts,
      monthAccountBalancesFlow,
      repo.allAccountBalances,
      repo.allTransfers,
    ) { accounts, monthBalances, allBalances, transfers ->
      AccountBundle(accounts, monthBalances, allBalances, transfers)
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
    combine(coreDataFlow, accountDataFlow, ledgerDataFlow, habitDataFlow, uiModalFlow) {
        core,
        accountBundle,
        ledger,
        habit,
        modals ->
        val ym = core.yearMonth
        val prevYm = LedgerDateUtils.previousYearMonth(ym)
        val monthTxns = ledger.allTransactions.filter { it.yearMonth == ym }
        val prevMonthTxns = ledger.allTransactions.filter { it.yearMonth == prevYm }
        val monthTransfers = accountBundle.allTransfers.filter { it.yearMonth == ym }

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
        val accountBalances =
          BudgetMathEngine.buildAccountBalances(
            yearMonth = ym,
            accounts = accountBundle.accounts,
            allOpeningBalances = accountBundle.allOpeningBalances,
            allTransactions = ledger.allTransactions,
            allTransfers = accountBundle.allTransfers,
          )
        val totalOtherForPrimary = accountBalances.sumOf { it.paidForPrimaryPaise }

        val currentWeekKey = LedgerDateUtils.currentWeekKey()
        val latestReview =
          habit.reviews.firstOrNull { it.weekKey == currentWeekKey }
            ?: habit.reviews.firstOrNull()

        LeakUiState(
          isReady = habit.isReady,
          settings = core.settings,
          selectedYearMonth = ym,
          currentMonthConfig = core.config,
          bankAccounts = accountBundle.accounts,
          accountOpeningBalances = accountBundle.monthOpeningBalances,
          accountBalances = accountBalances,
          monthTransfers = monthTransfers,
          allTransfers = accountBundle.allTransfers,
          totalPaidByOtherBanksForPrimaryPaise = totalOtherForPrimary,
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
    accountOpeningBalances: Map<Long, Long>,
    accountNames: Map<Long, String>,
    autoCaptureEnabled: Boolean,
  ) {
    viewModelScope.launch(coroutineErrorHandler) {
      accountNames.forEach { (id, name) -> repo.renameBankAccount(id, name) }
      repo.saveMonthlyPlan(
        yearMonth = selectedYearMonth.value,
        incomePaise = incomePaise,
        workHoursPerMonth = workHoursPerMonth,
        allocations = allocations,
        accountOpeningBalances = accountOpeningBalances,
      )
      settingsRepo.setAutoCaptureEnabled(autoCaptureEnabled)
      settingsRepo.setOnboardingCompleted(true)
      statusMessage.value = "Monthly budget locked"
    }
  }

  fun saveMonthlyBudget(
    incomePaise: Long,
    workHoursPerMonth: Int,
    allocations: Map<Long, Long>,
    accountOpeningBalances: Map<Long, Long> = emptyMap(),
  ) {
    viewModelScope.launch(coroutineErrorHandler) {
      repo.saveMonthlyPlan(
        yearMonth = selectedYearMonth.value,
        incomePaise = incomePaise,
        workHoursPerMonth = workHoursPerMonth,
        allocations = allocations,
        accountOpeningBalances = accountOpeningBalances,
      )
      statusMessage.value =
        "Budget updated for ${LedgerDateUtils.formatMonthLabel(selectedYearMonth.value)}"
    }
  }

  fun saveBankAccountsAndBalances(
    accountNames: Map<Long, String>,
    openingBalances: Map<Long, Long>,
  ) {
    viewModelScope.launch(coroutineErrorHandler) {
      accountNames.forEach { (id, name) -> repo.renameBankAccount(id, name) }
      repo.saveMonthlyAccountBalances(selectedYearMonth.value, openingBalances)
      statusMessage.value = "Bank account balances saved"
    }
  }

  fun addBankAccount(name: String, isPrimary: Boolean, openingBalancePaise: Long) {
    if (name.isBlank()) return
    viewModelScope.launch(coroutineErrorHandler) {
      repo.addBankAccount(
        name = name,
        isPrimary = isPrimary,
        openingBalancePaise = openingBalancePaise,
        yearMonth = selectedYearMonth.value,
      )
      statusMessage.value = "Added bank account \"$name\""
    }
  }

  fun archiveBankAccount(accountId: Long) {
    viewModelScope.launch(coroutineErrorHandler) {
      val ok = repo.archiveBankAccount(accountId)
      statusMessage.value =
        if (ok) "Bank account removed" else "Primary or last account cannot be removed"
    }
  }

  fun logTransfer(
    fromAccountId: Long,
    toAccountId: Long,
    amountPaise: Long,
    note: String,
  ) {
    viewModelScope.launch(coroutineErrorHandler) {
      val id = repo.logTransfer(fromAccountId, toAccountId, amountPaise, note)
      if (id > 0L) {
        statusMessage.value = "Transferred ${BudgetMathEngine.formatRupees(amountPaise)}"
      }
    }
  }

  fun deleteTransfer(transferId: Long) {
    viewModelScope.launch(coroutineErrorHandler) {
      repo.deleteTransfer(transferId)
      statusMessage.value = "Transfer removed"
    }
  }

  fun copyPreviousMonthPlan() {
    viewModelScope.launch(coroutineErrorHandler) {
      val ok = repo.copyPreviousPlanToMonth(selectedYearMonth.value)
      statusMessage.value =
        if (ok) "Copied last month's envelopes" else "No previous month plan found"
    }
  }

  fun addCategory(name: String, iconKey: String, colorHex: Long, isSavings: Boolean) {
    if (name.isBlank()) return
    viewModelScope.launch(coroutineErrorHandler) {
      repo.addCategory(name, iconKey, colorHex, isSavings)
      statusMessage.value = "Added category \"$name\""
    }
  }

  fun logTransaction(
    amountPaise: Long,
    categoryId: Long,
    accountId: Long,
    paidForPrimary: Boolean,
    tag: SpendTag,
    merchantName: String,
    note: String,
    timestampMillis: Long = System.currentTimeMillis(),
  ) {
    viewModelScope.launch(coroutineErrorHandler) {
      repo.logTransaction(
        amountPaise = amountPaise,
        categoryId = categoryId,
        accountId = accountId,
        paidForPrimary = paidForPrimary,
        tag = tag,
        merchantName = merchantName,
        note = note,
        timestampMillis = timestampMillis,
      )
      statusMessage.value = "Logged ${BudgetMathEngine.formatRupees(amountPaise)}"
    }
  }

  fun deleteTransaction(id: Long) {
    viewModelScope.launch(coroutineErrorHandler) {
      repo.deleteTransaction(id)
      drillDownFilter.value?.let { current ->
        drillDownFilter.value =
          current.copy(transactions = current.transactions.filterNot { it.id == id })
      }
      statusMessage.value = "Transaction removed"
    }
  }

  fun updateTransaction(
    id: Long,
    amountPaise: Long,
    categoryId: Long,
    accountId: Long,
    paidForPrimary: Boolean,
    tag: SpendTag,
    merchantName: String,
    note: String,
    timestampMillis: Long,
  ) {
    viewModelScope.launch(coroutineErrorHandler) {
      repo.updateTransaction(
        id = id,
        amountPaise = amountPaise,
        categoryId = categoryId,
        accountId = accountId,
        paidForPrimary = paidForPrimary,
        tag = tag,
        merchantName = merchantName,
        note = note,
        timestampMillis = timestampMillis,
      )
      drillDownFilter.value?.let { current ->
        val updated = current.transactions.map {
          if (it.id == id) {
            it.copy(
              amountPaise = amountPaise,
              categoryId = categoryId,
              accountId = accountId,
              paidForPrimary = paidForPrimary,
              tag = tag,
              merchantName = merchantName.trim().ifBlank { "Cash / UPI" },
              note = note.trim(),
              timestampMillis = timestampMillis,
              yearMonth = LedgerDateUtils.yearMonthFromMillis(timestampMillis),
            )
          } else it
        }
        drillDownFilter.value = current.copy(transactions = updated)
      }
      statusMessage.value = "Transaction updated"
    }
  }

  fun parkOnWishlist(
    title: String,
    amountPaise: Long,
    categoryId: Long,
    intendedTag: SpendTag,
    waitHours: Int,
  ) {
    viewModelScope.launch(coroutineErrorHandler) {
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

  fun buyWishlistItem(item: WishlistItemEntity, accountId: Long, paidForPrimary: Boolean) {
    viewModelScope.launch(coroutineErrorHandler) {
      repo.resolveWishlistBuy(item, accountId, paidForPrimary)
      statusMessage.value = "Logged ${item.title}"
    }
  }

  fun skipWishlistItem(item: WishlistItemEntity) {
    viewModelScope.launch(coroutineErrorHandler) {
      repo.resolveWishlistSkip(item.id)
      statusMessage.value =
        "Saved ${BudgetMathEngine.formatRupees(item.amountPaise)} by skipping ${item.title}"
    }
  }

  fun answerWorthIt(txId: Long, status: WorthItStatus) {
    viewModelScope.launch(coroutineErrorHandler) {
      repo.answerWorthIt(txId, status)
      statusMessage.value = "Check-in saved"
    }
  }

  fun confirmAlert(
    alert: CapturedAlertEntity,
    categoryId: Long,
    accountId: Long,
    paidForPrimary: Boolean,
    tag: SpendTag,
    merchantName: String,
  ) {
    viewModelScope.launch(coroutineErrorHandler) {
      repo.confirmAlert(alert, categoryId, accountId, paidForPrimary, tag, merchantName)
      statusMessage.value = "Confirmed ${BudgetMathEngine.formatRupees(alert.parsedAmountPaise)}"
    }
  }

  fun dismissAlert(alertId: Long) {
    viewModelScope.launch(coroutineErrorHandler) { repo.dismissAlert(alertId) }
  }

  fun saveRecurringRule(
    title: String,
    amountPaise: Long,
    categoryId: Long,
    accountId: Long,
    tag: SpendTag,
    dayOfMonth: Int,
  ) {
    viewModelScope.launch(coroutineErrorHandler) {
      repo.saveRecurringRule(
        RecurringRuleEntity(
          title = title.trim(),
          amountPaise = amountPaise,
          categoryId = categoryId,
          accountId = accountId,
          tag = tag,
          dayOfMonth = dayOfMonth.coerceIn(1, 28),
        )
      )
      statusMessage.value = "Saved recurring entry \"$title\""
    }
  }

  fun deleteRecurringRule(id: Long) {
    viewModelScope.launch(coroutineErrorHandler) { repo.deleteRecurringRule(id) }
  }

  fun refreshSundayReview() {
    viewModelScope.launch(coroutineErrorHandler) {
      repo.generateOrGetSundayReview(forceRefresh = true)
      statusMessage.value = "Sunday review refreshed"
    }
  }

  fun applySundayReviewAction(review: SundayReviewEntity) {
    viewModelScope.launch(coroutineErrorHandler) {
      repo.applySundayReviewAction(review)
      statusMessage.value = "Updated next month's budget envelopes"
    }
  }

  fun setImpulseThresholdPaise(paise: Long) {
    viewModelScope.launch(coroutineErrorHandler) { settingsRepo.setImpulseThresholdPaise(paise) }
  }

  fun setDefaultWaitHours(hours: Int) {
    viewModelScope.launch(coroutineErrorHandler) { settingsRepo.setDefaultWaitHours(hours) }
  }

  fun setAutoCaptureEnabled(enabled: Boolean) {
    viewModelScope.launch(coroutineErrorHandler) { settingsRepo.setAutoCaptureEnabled(enabled) }
  }

  fun setSundayReminderEnabled(enabled: Boolean) {
    viewModelScope.launch(coroutineErrorHandler) { settingsRepo.setSundayReminderEnabled(enabled) }
  }

  fun toggleShowDailyBalances(show: Boolean) {
    viewModelScope.launch(coroutineErrorHandler) { settingsRepo.setShowDailyBalances(show) }
  }

  fun setUseDarkTheme(dark: Boolean?) {
    viewModelScope.launch(coroutineErrorHandler) { settingsRepo.setUseDarkTheme(dark) }
  }

  fun exportBackupJson(uri: Uri) {
    viewModelScope.launch(coroutineErrorHandler) {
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
    viewModelScope.launch(coroutineErrorHandler) {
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
    viewModelScope.launch(coroutineErrorHandler) {
      backupManager
        .exportCsvToUri(uri)
        .onSuccess { count -> statusMessage.value = "Exported $count rows to CSV" }
        .onFailure { statusMessage.value = "CSV export failed: ${it.message}" }
    }
  }

  fun setBackupFolderUri(uri: Uri?) {
    viewModelScope.launch(coroutineErrorHandler) {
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

  private data class AccountBundle(
    val accounts: List<BankAccountEntity>,
    val monthOpeningBalances: List<MonthlyAccountBalanceEntity>,
    val allOpeningBalances: List<MonthlyAccountBalanceEntity>,
    val allTransfers: List<AccountTransferEntity>,
  )

  private data class HabitBundle(
    val recurring: List<RecurringRuleEntity>,
    val reviews: List<SundayReviewEntity>,
    val merchants: List<String>,
    val dueWorthIt: List<TransactionEntity>,
    val isReady: Boolean,
  )
}
