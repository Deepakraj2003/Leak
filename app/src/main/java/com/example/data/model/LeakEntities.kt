package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class SpendTag {
  NEED,
  WANT,
  WASTE,
}

enum class TransactionSource {
  MANUAL,
  NOTIFICATION,
  RECURRING,
  WISHLIST,
}

enum class WorthItStatus {
  NONE,
  PENDING,
  YES,
  MIXED,
  NO,
}

enum class AlertStatus {
  PENDING,
  CONFIRMED,
  DISMISSED,
}

enum class WishlistStatus {
  COOLING,
  READY,
  BOUGHT,
  SKIPPED,
}

@Entity(tableName = "bank_accounts")
data class BankAccountEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val isPrimary: Boolean = false,
  val sortOrder: Int = 0,
  val isArchived: Boolean = false,
)

@Entity(tableName = "monthly_account_balances", primaryKeys = ["yearMonth", "accountId"])
data class MonthlyAccountBalanceEntity(
  val yearMonth: String,
  val accountId: Long,
  val openingBalancePaise: Long,
)

@Entity(tableName = "categories")
data class CategoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val iconKey: String,
  val colorHex: Long,
  val sortOrder: Int,
  val isSavingsEnvelope: Boolean = false,
  val isArchived: Boolean = false,
)

@Entity(tableName = "monthly_configs")
data class MonthlyConfigEntity(
  @PrimaryKey val yearMonth: String,
  val incomePaise: Long,
  val workHoursPerMonth: Int,
)

@Entity(tableName = "category_allocations", primaryKeys = ["yearMonth", "categoryId"])
data class CategoryAllocationEntity(
  val yearMonth: String,
  val categoryId: Long,
  val allocatedPaise: Long,
)

@Entity(tableName = "transactions")
data class TransactionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val amountPaise: Long,
  val categoryId: Long,
  val accountId: Long = 1L,
  val paidForPrimary: Boolean = false,
  val tag: SpendTag,
  val merchantName: String,
  val note: String = "",
  val timestampMillis: Long,
  val yearMonth: String,
  val source: TransactionSource = TransactionSource.MANUAL,
  val worthItStatus: WorthItStatus = WorthItStatus.NONE,
  val worthItDueMillis: Long? = null,
)

@Entity(tableName = "captured_alerts")
data class CapturedAlertEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val packageName: String,
  val rawTitle: String,
  val rawText: String,
  val parsedAmountPaise: Long,
  val parsedMerchant: String,
  val suggestedCategoryId: Long?,
  val receivedAtMillis: Long,
  val status: AlertStatus = AlertStatus.PENDING,
  val fingerprint: String,
)

@Entity(tableName = "wishlist_items")
data class WishlistItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val amountPaise: Long,
  val categoryId: Long,
  val intendedTag: SpendTag,
  val waitHours: Int,
  val createdAtMillis: Long,
  val unlockAtMillis: Long,
  val status: WishlistStatus = WishlistStatus.COOLING,
)

@Entity(tableName = "recurring_rules")
data class RecurringRuleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val amountPaise: Long,
  val categoryId: Long,
  val accountId: Long = 1L,
  val tag: SpendTag,
  val dayOfMonth: Int,
  val isActive: Boolean = true,
  val lastPostedYearMonth: String? = null,
)

@Entity(tableName = "sunday_reviews")
data class SundayReviewEntity(
  @PrimaryKey val weekKey: String,
  val generatedAtMillis: Long,
  val biggestLeakCategoryId: Long?,
  val biggestLeakTitle: String,
  val biggestLeakPaise: Long,
  val winSummary: String,
  val recommendedActionText: String,
  val suggestedCategoryId: Long?,
  val suggestedDeltaPaise: Long,
  val applied: Boolean = false,
)

@Entity(tableName = "account_transfers")
data class AccountTransferEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val fromAccountId: Long,
  val toAccountId: Long,
  val amountPaise: Long,
  val note: String = "",
  val timestampMillis: Long,
  val yearMonth: String,
)
