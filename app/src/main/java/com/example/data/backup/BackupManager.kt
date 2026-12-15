package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.example.data.db.LeakDao
import com.example.data.model.AccountTransferEntity
import com.example.data.model.BankAccountEntity
import com.example.data.model.CategoryAllocationEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.MonthlyAccountBalanceEntity
import com.example.data.model.MonthlyConfigEntity
import com.example.data.model.RecurringRuleEntity
import com.example.data.model.SpendTag
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionSource
import com.example.data.model.WishlistItemEntity
import com.example.data.model.WishlistStatus
import com.example.data.model.WorthItStatus
import com.example.domain.LedgerDateUtils
import org.json.JSONArray
import org.json.JSONObject

class BackupManager(private val context: Context, private val dao: LeakDao) {

  suspend fun exportJsonToUri(uri: Uri): Result<Int> =
    runCatching {
      val bankAccounts = dao.getAllBankAccounts()
      val accountBalances = dao.getAllAccountBalances()
      val transfers = dao.getAllTransfers()
      val categories = dao.getAllCategories()
      val configs = dao.getAllMonthlyConfigs()
      val allocations = dao.getAllAllocations()
      val transactions = dao.getAllTransactions()
      val wishlist = dao.getAllWishlistItems()
      val recurring = dao.getAllRecurringRules()

      val root =
        JSONObject().apply {
          put("schemaVersion", 3)
          put("exportedAtMillis", System.currentTimeMillis())
          put(
            "bankAccounts",
            JSONArray().apply {
              bankAccounts.forEach { b ->
                put(
                  JSONObject().apply {
                    put("id", b.id)
                    put("name", b.name)
                    put("isPrimary", b.isPrimary)
                    put("sortOrder", b.sortOrder)
                    put("isArchived", b.isArchived)
                  }
                )
              }
            },
          )
          put(
            "accountBalances",
            JSONArray().apply {
              accountBalances.forEach { ab ->
                put(
                  JSONObject().apply {
                    put("yearMonth", ab.yearMonth)
                    put("accountId", ab.accountId)
                    put("openingBalancePaise", ab.openingBalancePaise)
                  }
                )
              }
            },
          )
          put(
            "transfers",
            JSONArray().apply {
              transfers.forEach { tr ->
                put(
                  JSONObject().apply {
                    put("id", tr.id)
                    put("fromAccountId", tr.fromAccountId)
                    put("toAccountId", tr.toAccountId)
                    put("amountPaise", tr.amountPaise)
                    put("note", tr.note)
                    put("timestampMillis", tr.timestampMillis)
                    put("yearMonth", tr.yearMonth)
                  }
                )
              }
            },
          )
          put(
            "categories",
            JSONArray().apply {
              categories.forEach { c ->
                put(
                  JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("iconKey", c.iconKey)
                    put("colorHex", c.colorHex)
                    put("sortOrder", c.sortOrder)
                    put("isSavingsEnvelope", c.isSavingsEnvelope)
                    put("isArchived", c.isArchived)
                  }
                )
              }
            },
          )
          put(
            "monthlyConfigs",
            JSONArray().apply {
              configs.forEach { m ->
                put(
                  JSONObject().apply {
                    put("yearMonth", m.yearMonth)
                    put("incomePaise", m.incomePaise)
                    put("workHoursPerMonth", m.workHoursPerMonth)
                  }
                )
              }
            },
          )
          put(
            "allocations",
            JSONArray().apply {
              allocations.forEach { a ->
                put(
                  JSONObject().apply {
                    put("yearMonth", a.yearMonth)
                    put("categoryId", a.categoryId)
                    put("allocatedPaise", a.allocatedPaise)
                  }
                )
              }
            },
          )
          put(
            "transactions",
            JSONArray().apply {
              transactions.forEach { t ->
                put(
                  JSONObject().apply {
                    put("id", t.id)
                    put("amountPaise", t.amountPaise)
                    put("categoryId", t.categoryId)
                    put("accountId", t.accountId)
                    put("paidForPrimary", t.paidForPrimary)
                    put("tag", t.tag.name)
                    put("merchantName", t.merchantName)
                    put("note", t.note)
                    put("timestampMillis", t.timestampMillis)
                    put("yearMonth", t.yearMonth)
                    put("source", t.source.name)
                    put("worthItStatus", t.worthItStatus.name)
                    if (t.worthItDueMillis != null) put("worthItDueMillis", t.worthItDueMillis)
                  }
                )
              }
            },
          )
          put(
            "wishlist",
            JSONArray().apply {
              wishlist.forEach { w ->
                put(
                  JSONObject().apply {
                    put("id", w.id)
                    put("title", w.title)
                    put("amountPaise", w.amountPaise)
                    put("categoryId", w.categoryId)
                    put("intendedTag", w.intendedTag.name)
                    put("waitHours", w.waitHours)
                    put("createdAtMillis", w.createdAtMillis)
                    put("unlockAtMillis", w.unlockAtMillis)
                    put("status", w.status.name)
                  }
                )
              }
            },
          )
          put(
            "recurringRules",
            JSONArray().apply {
              recurring.forEach { r ->
                put(
                  JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("amountPaise", r.amountPaise)
                    put("categoryId", r.categoryId)
                    put("accountId", r.accountId)
                    put("tag", r.tag.name)
                    put("dayOfMonth", r.dayOfMonth)
                    put("isActive", r.isActive)
                    if (r.lastPostedYearMonth != null) {
                      put("lastPostedYearMonth", r.lastPostedYearMonth)
                    }
                  }
                )
              }
            },
          )
        }

      context.contentResolver.openOutputStream(uri)?.use { stream ->
        stream.write(root.toString().toByteArray(Charsets.UTF_8))
      } ?: error("Unable to open output stream for backup URI")

      transactions.size
    }

  suspend fun importJsonFromUri(uri: Uri): Result<Int> =
    runCatching {
      val jsonText =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          stream.readBytes().toString(Charsets.UTF_8)
        } ?: error("Unable to open backup file")

      val root = JSONObject(jsonText)
      val bankAccounts = parseBankAccounts(root.optJSONArray("bankAccounts") ?: JSONArray())
      val accountBalances = parseAccountBalances(root.optJSONArray("accountBalances") ?: JSONArray())
      val transfers = parseTransfers(root.optJSONArray("transfers") ?: JSONArray())
      val categories = parseCategories(root.getJSONArray("categories"))
      val configs = parseConfigs(root.getJSONArray("monthlyConfigs"))
      val allocations = parseAllocations(root.getJSONArray("allocations"))
      val transactions = parseTransactions(root.getJSONArray("transactions"))
      val wishlist = parseWishlist(root.optJSONArray("wishlist") ?: JSONArray())
      val recurring = parseRecurring(root.optJSONArray("recurringRules") ?: JSONArray())

      dao.replaceAllFromBackup(
        bankAccounts = bankAccounts,
        accountBalances = accountBalances,
        transfers = transfers,
        categories = categories,
        configs = configs,
        allocations = allocations,
        transactions = transactions,
        wishlist = wishlist,
        recurringRules = recurring,
      )
      transactions.size
    }

  suspend fun exportCsvToUri(uri: Uri): Result<Int> =
    runCatching {
      val accounts = dao.getAllBankAccounts().associateBy { it.id }
      val categories = dao.getAllCategories().associateBy { it.id }
      val transactions = dao.getAllTransactions()
      val sb = StringBuilder()
      sb.appendLine("id,date,yearMonth,merchant,category,account,paidForPrimary,tag,amountPaise,amountRupees,source,worthIt,note")
      transactions.forEach { t ->
        val catName = categories[t.categoryId]?.name.orEmpty().replace("\"", "\"\"")
        val accName = accounts[t.accountId]?.name.orEmpty().replace("\"", "\"\"")
        val merchant = t.merchantName.replace("\"", "\"\"")
        val note = t.note.replace("\"", "\"\"")
        val date = LedgerDateUtils.formatDateTimeShort(t.timestampMillis)
        val rupees = String.format(java.util.Locale.US, "%.2f", t.amountPaise / 100.0)
        sb.appendLine(
          "${t.id},\"$date\",${t.yearMonth},\"$merchant\",\"$catName\",\"$accName\",${t.paidForPrimary},${t.tag.name},${t.amountPaise},$rupees,${t.source.name},${t.worthItStatus.name},\"$note\""
        )
      }
      context.contentResolver.openOutputStream(uri)?.use { stream ->
        stream.write(sb.toString().toByteArray(Charsets.UTF_8))
      } ?: error("Unable to write CSV")
      transactions.size
    }

  private fun parseBankAccounts(arr: JSONArray): List<BankAccountEntity> =
    (0 until arr.length()).map { i ->
      val o = arr.getJSONObject(i)
      BankAccountEntity(
        id = o.getLong("id"),
        name = o.getString("name"),
        isPrimary = o.optBoolean("isPrimary", i == 0),
        sortOrder = o.optInt("sortOrder", i),
        isArchived = o.optBoolean("isArchived", false),
      )
    }

  private fun parseAccountBalances(arr: JSONArray): List<MonthlyAccountBalanceEntity> =
    (0 until arr.length()).map { i ->
      val o = arr.getJSONObject(i)
      MonthlyAccountBalanceEntity(
        yearMonth = o.getString("yearMonth"),
        accountId = o.getLong("accountId"),
        openingBalancePaise = o.getLong("openingBalancePaise"),
      )
    }

  private fun parseTransfers(arr: JSONArray): List<AccountTransferEntity> =
    (0 until arr.length()).map { i ->
      val o = arr.getJSONObject(i)
      AccountTransferEntity(
        id = o.getLong("id"),
        fromAccountId = o.getLong("fromAccountId"),
        toAccountId = o.getLong("toAccountId"),
        amountPaise = o.getLong("amountPaise"),
        note = o.optString("note", ""),
        timestampMillis = o.getLong("timestampMillis"),
        yearMonth = o.getString("yearMonth"),
      )
    }

  private fun parseCategories(arr: JSONArray): List<CategoryEntity> =
    (0 until arr.length()).map { i ->
      val o = arr.getJSONObject(i)
      CategoryEntity(
        id = o.getLong("id"),
        name = o.getString("name"),
        iconKey = o.optString("iconKey", "wallet"),
        colorHex = o.optLong("colorHex", 0xFF34D399L),
        sortOrder = o.optInt("sortOrder", i),
        isSavingsEnvelope = o.optBoolean("isSavingsEnvelope", false),
        isArchived = o.optBoolean("isArchived", false),
      )
    }

  private fun parseConfigs(arr: JSONArray): List<MonthlyConfigEntity> =
    (0 until arr.length()).map { i ->
      val o = arr.getJSONObject(i)
      MonthlyConfigEntity(
        yearMonth = o.getString("yearMonth"),
        incomePaise = o.getLong("incomePaise"),
        workHoursPerMonth = o.optInt("workHoursPerMonth", 160),
      )
    }

  private fun parseAllocations(arr: JSONArray): List<CategoryAllocationEntity> =
    (0 until arr.length()).map { i ->
      val o = arr.getJSONObject(i)
      CategoryAllocationEntity(
        yearMonth = o.getString("yearMonth"),
        categoryId = o.getLong("categoryId"),
        allocatedPaise = o.getLong("allocatedPaise"),
      )
    }

  private fun parseTransactions(arr: JSONArray): List<TransactionEntity> =
    (0 until arr.length()).map { i ->
      val o = arr.getJSONObject(i)
      TransactionEntity(
        id = o.getLong("id"),
        amountPaise = o.getLong("amountPaise"),
        categoryId = o.getLong("categoryId"),
        accountId = o.optLong("accountId", 1L),
        paidForPrimary = o.optBoolean("paidForPrimary", false),
        tag = SpendTag.valueOf(o.getString("tag")),
        merchantName = o.optString("merchantName", ""),
        note = o.optString("note", ""),
        timestampMillis = o.getLong("timestampMillis"),
        yearMonth = o.getString("yearMonth"),
        source = TransactionSource.valueOf(o.optString("source", TransactionSource.MANUAL.name)),
        worthItStatus =
          WorthItStatus.valueOf(o.optString("worthItStatus", WorthItStatus.NONE.name)),
        worthItDueMillis = if (o.has("worthItDueMillis")) o.getLong("worthItDueMillis") else null,
      )
    }

  private fun parseWishlist(arr: JSONArray): List<WishlistItemEntity> =
    (0 until arr.length()).map { i ->
      val o = arr.getJSONObject(i)
      WishlistItemEntity(
        id = o.getLong("id"),
        title = o.getString("title"),
        amountPaise = o.getLong("amountPaise"),
        categoryId = o.getLong("categoryId"),
        intendedTag = SpendTag.valueOf(o.getString("intendedTag")),
        waitHours = o.optInt("waitHours", 48),
        createdAtMillis = o.getLong("createdAtMillis"),
        unlockAtMillis = o.getLong("unlockAtMillis"),
        status = WishlistStatus.valueOf(o.optString("status", WishlistStatus.COOLING.name)),
      )
    }

  private fun parseRecurring(arr: JSONArray): List<RecurringRuleEntity> =
    (0 until arr.length()).map { i ->
      val o = arr.getJSONObject(i)
      RecurringRuleEntity(
        id = o.getLong("id"),
        title = o.getString("title"),
        amountPaise = o.getLong("amountPaise"),
        categoryId = o.getLong("categoryId"),
        accountId = o.optLong("accountId", 1L),
        tag = SpendTag.valueOf(o.getString("tag")),
        dayOfMonth = o.optInt("dayOfMonth", 1),
        isActive = o.optBoolean("isActive", true),
        lastPostedYearMonth =
          if (o.has("lastPostedYearMonth")) o.getString("lastPostedYearMonth") else null,
      )
    }
}
