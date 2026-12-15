package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AccountTransferEntity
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
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
  entities =
    [
      BankAccountEntity::class,
      MonthlyAccountBalanceEntity::class,
      AccountTransferEntity::class,
      CategoryEntity::class,
      MonthlyConfigEntity::class,
      CategoryAllocationEntity::class,
      TransactionEntity::class,
      CapturedAlertEntity::class,
      WishlistItemEntity::class,
      RecurringRuleEntity::class,
      SundayReviewEntity::class,
    ],
  version = 3,
  exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class LeakDatabase : RoomDatabase() {
  abstract fun leakDao(): LeakDao

  companion object {
    const val DATABASE_NAME = "leak_encrypted_ledger.db"

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `bank_accounts` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `name` TEXT NOT NULL,
              `isPrimary` INTEGER NOT NULL,
              `sortOrder` INTEGER NOT NULL,
              `isArchived` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `monthly_account_balances` (
              `yearMonth` TEXT NOT NULL,
              `accountId` INTEGER NOT NULL,
              `openingBalancePaise` INTEGER NOT NULL,
              PRIMARY KEY(`yearMonth`, `accountId`)
            )
            """.trimIndent()
          )
          db.execSQL(
            "ALTER TABLE `transactions` ADD COLUMN `accountId` INTEGER NOT NULL DEFAULT 1"
          )
          db.execSQL(
            "ALTER TABLE `transactions` ADD COLUMN `paidForPrimary` INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL(
            "ALTER TABLE `recurring_rules` ADD COLUMN `accountId` INTEGER NOT NULL DEFAULT 1"
          )
        }
      }

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `account_transfers` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `fromAccountId` INTEGER NOT NULL,
              `toAccountId` INTEGER NOT NULL,
              `amountPaise` INTEGER NOT NULL,
              `note` TEXT NOT NULL,
              `timestampMillis` INTEGER NOT NULL,
              `yearMonth` TEXT NOT NULL
            )
            """.trimIndent()
          )
        }
      }

    fun createEncrypted(context: Context, passphrase: ByteArray): LeakDatabase {
      System.loadLibrary("sqlcipher")
      val factory = SupportOpenHelperFactory(passphrase)
      return Room.databaseBuilder(
          context.applicationContext,
          LeakDatabase::class.java,
          DATABASE_NAME,
        )
        .openHelperFactory(factory)
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()
    }

    fun deleteDatabaseFiles(context: Context) {
      context.applicationContext.deleteDatabase(DATABASE_NAME)
    }

    fun createInMemoryForTest(context: Context): LeakDatabase {
      return Room.inMemoryDatabaseBuilder(context.applicationContext, LeakDatabase::class.java)
        .allowMainThreadQueries()
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
        .build()
    }
  }
}
