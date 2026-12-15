package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.AccountTransferEntity
import com.example.data.model.AlertStatus
import com.example.data.model.BankAccountEntity
import com.example.data.model.CapturedAlertEntity
import com.example.data.model.CategoryAllocationEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.MonthlyAccountBalanceEntity
import com.example.data.model.MonthlyConfigEntity
import com.example.data.model.RecurringRuleEntity
import com.example.data.model.SundayReviewEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.WishlistItemEntity
import com.example.data.model.WishlistStatus
import com.example.data.model.WorthItStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface LeakDao {

  @Query("SELECT * FROM bank_accounts WHERE isArchived = 0 ORDER BY isPrimary DESC, sortOrder ASC, id ASC")
  fun observeBankAccounts(): Flow<List<BankAccountEntity>>

  @Query("SELECT * FROM bank_accounts ORDER BY isPrimary DESC, sortOrder ASC, id ASC")
  suspend fun getAllBankAccounts(): List<BankAccountEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertBankAccounts(accounts: List<BankAccountEntity>): List<Long>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBankAccount(account: BankAccountEntity): Long

  @Query("UPDATE bank_accounts SET name = :name WHERE id = :id")
  suspend fun updateBankAccountName(id: Long, name: String)

  @Query("UPDATE bank_accounts SET isArchived = 1 WHERE id = :id")
  suspend fun archiveBankAccount(id: Long)

  @Query("UPDATE bank_accounts SET isPrimary = 0")
  suspend fun clearPrimaryBankAccounts()

  @Query("UPDATE bank_accounts SET isPrimary = 1 WHERE id = :id")
  suspend fun markPrimaryBankAccount(id: Long)

  @Transaction
  suspend fun setPrimaryBankAccount(id: Long) {
    clearPrimaryBankAccounts()
    markPrimaryBankAccount(id)
  }

  @Query("SELECT * FROM monthly_account_balances WHERE yearMonth = :yearMonth")
  fun observeAccountBalances(yearMonth: String): Flow<List<MonthlyAccountBalanceEntity>>

  @Query("SELECT * FROM monthly_account_balances ORDER BY yearMonth ASC")
  fun observeAllAccountBalances(): Flow<List<MonthlyAccountBalanceEntity>>

  @Query("SELECT * FROM monthly_account_balances")
  suspend fun getAllAccountBalances(): List<MonthlyAccountBalanceEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAccountBalances(balances: List<MonthlyAccountBalanceEntity>)

  @Query("SELECT * FROM account_transfers ORDER BY timestampMillis DESC")
  fun observeAllTransfers(): Flow<List<AccountTransferEntity>>

  @Query("SELECT * FROM account_transfers ORDER BY timestampMillis DESC")
  suspend fun getAllTransfers(): List<AccountTransferEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTransfer(transfer: AccountTransferEntity): Long

  @Query("DELETE FROM account_transfers WHERE id = :id")
  suspend fun deleteTransferById(id: Long)

  @Query("SELECT * FROM categories WHERE isArchived = 0 ORDER BY sortOrder ASC, id ASC")
  fun observeCategories(): Flow<List<CategoryEntity>>

  @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
  suspend fun getAllCategories(): List<CategoryEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCategories(categories: List<CategoryEntity>): List<Long>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCategory(category: CategoryEntity): Long

  @Update suspend fun updateCategory(category: CategoryEntity)

  @Query("SELECT * FROM monthly_configs WHERE yearMonth = :yearMonth LIMIT 1")
  fun observeMonthlyConfig(yearMonth: String): Flow<MonthlyConfigEntity?>

  @Query("SELECT * FROM monthly_configs ORDER BY yearMonth DESC")
  fun observeAllMonthlyConfigs(): Flow<List<MonthlyConfigEntity>>

  @Query("SELECT * FROM monthly_configs ORDER BY yearMonth DESC")
  suspend fun getAllMonthlyConfigs(): List<MonthlyConfigEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMonthlyConfig(config: MonthlyConfigEntity)

  @Query("SELECT * FROM category_allocations WHERE yearMonth = :yearMonth")
  fun observeAllocations(yearMonth: String): Flow<List<CategoryAllocationEntity>>

  @Query("SELECT * FROM category_allocations ORDER BY yearMonth DESC")
  fun observeAllAllocations(): Flow<List<CategoryAllocationEntity>>

  @Query("SELECT * FROM category_allocations")
  suspend fun getAllAllocations(): List<CategoryAllocationEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAllocations(allocations: List<CategoryAllocationEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAllocation(allocation: CategoryAllocationEntity)

  @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC")
  fun observeAllTransactions(): Flow<List<TransactionEntity>>

  @Query("SELECT * FROM transactions WHERE yearMonth = :yearMonth ORDER BY timestampMillis DESC")
  fun observeTransactionsForMonth(yearMonth: String): Flow<List<TransactionEntity>>

  @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC")
  suspend fun getAllTransactions(): List<TransactionEntity>

  @Query("SELECT * FROM transactions WHERE yearMonth = :yearMonth ORDER BY timestampMillis DESC")
  suspend fun getTransactionsForMonth(yearMonth: String): List<TransactionEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTransaction(tx: TransactionEntity): Long

  @Update suspend fun updateTransaction(tx: TransactionEntity)

  @Query("DELETE FROM transactions WHERE id = :id")
  suspend fun deleteTransactionById(id: Long)

  @Query("UPDATE transactions SET worthItStatus = :status WHERE id = :id")
  suspend fun updateWorthItStatus(id: Long, status: WorthItStatus)

  @Query(
    "SELECT * FROM transactions WHERE worthItStatus = 'PENDING' AND worthItDueMillis IS NOT NULL AND worthItDueMillis <= :nowMillis ORDER BY worthItDueMillis ASC"
  )
  fun observeDueWorthItTransactions(nowMillis: Long): Flow<List<TransactionEntity>>

  @Query(
    "SELECT * FROM transactions WHERE worthItStatus = 'PENDING' AND worthItDueMillis IS NOT NULL AND worthItDueMillis <= :nowMillis"
  )
  suspend fun getDueWorthItTransactions(nowMillis: Long): List<TransactionEntity>

  @Query("SELECT * FROM captured_alerts WHERE status = 'PENDING' ORDER BY receivedAtMillis DESC")
  fun observePendingAlerts(): Flow<List<CapturedAlertEntity>>

  @Query(
    "SELECT * FROM captured_alerts WHERE fingerprint = :fingerprint AND receivedAtMillis >= :sinceMillis LIMIT 1"
  )
  suspend fun findRecentAlertByFingerprint(
    fingerprint: String,
    sinceMillis: Long,
  ): CapturedAlertEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAlert(alert: CapturedAlertEntity): Long

  @Query("UPDATE captured_alerts SET status = :status WHERE id = :id")
  suspend fun updateAlertStatus(id: Long, status: AlertStatus)

  @Query("DELETE FROM captured_alerts WHERE status != 'PENDING' AND receivedAtMillis < :olderThanMillis")
  suspend fun pruneOldResolvedAlerts(olderThanMillis: Long)

  @Query("SELECT * FROM wishlist_items ORDER BY createdAtMillis DESC")
  fun observeWishlistItems(): Flow<List<WishlistItemEntity>>

  @Query("SELECT * FROM wishlist_items")
  suspend fun getAllWishlistItems(): List<WishlistItemEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertWishlistItem(item: WishlistItemEntity): Long

  @Query("UPDATE wishlist_items SET status = :status WHERE id = :id")
  suspend fun updateWishlistStatus(id: Long, status: WishlistStatus)

  @Query("SELECT * FROM wishlist_items WHERE status = 'COOLING' AND unlockAtMillis <= :nowMillis")
  suspend fun getUnlockedCoolingItems(nowMillis: Long): List<WishlistItemEntity>

  @Query("SELECT * FROM recurring_rules ORDER BY dayOfMonth ASC, id ASC")
  fun observeRecurringRules(): Flow<List<RecurringRuleEntity>>

  @Query("SELECT * FROM recurring_rules WHERE isActive = 1")
  suspend fun getActiveRecurringRules(): List<RecurringRuleEntity>

  @Query("SELECT * FROM recurring_rules")
  suspend fun getAllRecurringRules(): List<RecurringRuleEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertRecurringRule(rule: RecurringRuleEntity): Long

  @Query("DELETE FROM recurring_rules WHERE id = :id")
  suspend fun deleteRecurringRule(id: Long)

  @Query("SELECT * FROM sunday_reviews ORDER BY generatedAtMillis DESC")
  fun observeSundayReviews(): Flow<List<SundayReviewEntity>>

  @Query("SELECT * FROM sunday_reviews WHERE weekKey = :weekKey LIMIT 1")
  suspend fun getSundayReview(weekKey: String): SundayReviewEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSundayReview(review: SundayReviewEntity)

  @Query("UPDATE sunday_reviews SET applied = 1 WHERE weekKey = :weekKey")
  suspend fun markSundayReviewApplied(weekKey: String)

  @Query("SELECT DISTINCT merchantName FROM transactions WHERE merchantName != '' ORDER BY timestampMillis DESC LIMIT 60")
  fun observeRecentMerchants(): Flow<List<String>>

  @Query(
    "SELECT categoryId FROM transactions WHERE LOWER(merchantName) = LOWER(:merchantName) ORDER BY timestampMillis DESC LIMIT 1"
  )
  suspend fun findLastCategoryForMerchant(merchantName: String): Long?

  @Query("DELETE FROM transactions")
  suspend fun clearTransactions()

  @Query("DELETE FROM category_allocations")
  suspend fun clearAllocations()

  @Query("DELETE FROM monthly_configs")
  suspend fun clearMonthlyConfigs()

  @Query("DELETE FROM categories")
  suspend fun clearCategories()

  @Query("DELETE FROM bank_accounts")
  suspend fun clearBankAccounts()

  @Query("DELETE FROM monthly_account_balances")
  suspend fun clearAccountBalances()

  @Query("DELETE FROM wishlist_items")
  suspend fun clearWishlist()

  @Query("DELETE FROM recurring_rules")
  suspend fun clearRecurringRules()

  @Query("DELETE FROM sunday_reviews")
  suspend fun clearSundayReviews()

  @Query("DELETE FROM captured_alerts")
  suspend fun clearAlerts()

  @Query("DELETE FROM account_transfers")
  suspend fun clearTransfers()

  @Transaction
  suspend fun replaceAllFromBackup(
    bankAccounts: List<BankAccountEntity>,
    accountBalances: List<MonthlyAccountBalanceEntity>,
    transfers: List<AccountTransferEntity>,
    categories: List<CategoryEntity>,
    configs: List<MonthlyConfigEntity>,
    allocations: List<CategoryAllocationEntity>,
    transactions: List<TransactionEntity>,
    wishlist: List<WishlistItemEntity>,
    recurringRules: List<RecurringRuleEntity>,
  ) {
    clearTransactions()
    clearTransfers()
    clearAllocations()
    clearMonthlyConfigs()
    clearAccountBalances()
    clearBankAccounts()
    clearWishlist()
    clearRecurringRules()
    clearAlerts()
    clearSundayReviews()
    clearCategories()
    if (bankAccounts.isNotEmpty()) insertBankAccounts(bankAccounts)
    if (accountBalances.isNotEmpty()) upsertAccountBalances(accountBalances)
    transfers.forEach { insertTransfer(it) }
    insertCategories(categories)
    configs.forEach { upsertMonthlyConfig(it) }
    upsertAllocations(allocations)
    transactions.forEach { insertTransaction(it) }
    wishlist.forEach { insertWishlistItem(it) }
    recurringRules.forEach { upsertRecurringRule(it) }
  }
}
