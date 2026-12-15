package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.model.CapturedAlertEntity
import com.example.data.model.CategoryAllocationEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.MonthlyConfigEntity
import com.example.data.model.RecurringRuleEntity
import com.example.data.model.SundayReviewEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.WishlistItemEntity
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
  entities =
    [
      CategoryEntity::class,
      MonthlyConfigEntity::class,
      CategoryAllocationEntity::class,
      TransactionEntity::class,
      CapturedAlertEntity::class,
      WishlistItemEntity::class,
      RecurringRuleEntity::class,
      SundayReviewEntity::class,
    ],
  version = 1,
  exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class LeakDatabase : RoomDatabase() {
  abstract fun leakDao(): LeakDao

  companion object {
    const val DATABASE_NAME = "leak_encrypted_ledger.db"

    fun createEncrypted(context: Context, passphrase: ByteArray): LeakDatabase {
      System.loadLibrary("sqlcipher")
      val factory = SupportOpenHelperFactory(passphrase)
      return Room.databaseBuilder(
          context.applicationContext,
          LeakDatabase::class.java,
          DATABASE_NAME,
        )
        .openHelperFactory(factory)
        .fallbackToDestructiveMigration(dropAllTables = false)
        .build()
    }

    fun createInMemoryForTest(context: Context): LeakDatabase {
      return Room.inMemoryDatabaseBuilder(context.applicationContext, LeakDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    }
  }
}
