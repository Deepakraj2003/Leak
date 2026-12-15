package com.example

import com.example.data.model.AccountTransferEntity
import com.example.data.model.BankAccountEntity
import com.example.data.model.CategoryAllocationEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.MonthlyAccountBalanceEntity
import com.example.data.model.MonthlyConfigEntity
import com.example.data.model.SpendTag
import com.example.data.model.TransactionEntity
import com.example.domain.BudgetMathEngine
import com.example.domain.SundayReviewGenerator
import com.example.domain.UpiNotificationParser
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LeakDomainTests {

  @Test
  fun `indian rupee formatting uses lakh grouping and exact paise`() {
    assertEquals("₹1,25,000", BudgetMathEngine.formatRupees(12_500_000L))
    assertEquals("₹1,500.50", BudgetMathEngine.formatRupees(150_050L))
    assertEquals("-₹450", BudgetMathEngine.formatRupees(-45_000L))
  }

  @Test
  fun `safe to spend today divides remaining budget across remaining days`() {
    val cal = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 22, 10, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val now = cal.timeInMillis // Dec 22 -> 10 days left (22..31 inclusive)
    val categories =
      listOf(
        CategoryEntity(id = 1, name = "Dining", iconKey = "restaurant", colorHex = 0xFFFBBF24L, sortOrder = 0),
        CategoryEntity(
          id = 2,
          name = "Savings",
          iconKey = "savings",
          colorHex = 0xFF34D399L,
          sortOrder = 1,
          isSavingsEnvelope = true,
        ),
      )
    val config = MonthlyConfigEntity("2026-12", incomePaise = 5_000_000L, workHoursPerMonth = 160)
    val allocs =
      listOf(
        CategoryAllocationEntity("2026-12", 1, 3_000_000L),
        CategoryAllocationEntity("2026-12", 2, 2_000_000L),
      )
    val earlierCal = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 10, 12, 0, 0)
    }
    val txns =
      listOf(
        TransactionEntity(
          id = 1,
          amountPaise = 1_000_000L, // ₹10,000 spent earlier in month
          categoryId = 1,
          tag = SpendTag.WANT,
          merchantName = "Zomato",
          timestampMillis = earlierCal.timeInMillis,
          yearMonth = "2026-12",
        )
      )

    val metrics =
      BudgetMathEngine.computeMonthMetrics(
        yearMonth = "2026-12",
        config = config,
        categories = categories,
        allocations = allocs,
        monthTransactions = txns,
        prevMonthConfig = null,
        prevMonthTransactions = emptyList(),
        nowMillis = now,
      )

    assertEquals(0L, metrics.unassignedPaise)
    assertEquals(10, metrics.daysLeft)
    // Remaining spendable = ₹30,000 - ₹10,000 = ₹20,000 ÷ 10 days = ₹2,000/day
    assertEquals(200_000L, metrics.safeToSpendTodayPaise)
  }

  @Test
  fun `upi notification parser extracts debit amount and merchant and ignores credits or otps`() {
    val gpay =
      UpiNotificationParser.parse(
        packageName = "com.google.android.apps.nbu.paisa.user",
        title = "Paid ₹450.50 to Blue Tokai Coffee",
        text = "Debited from HDFC Bank XX1234",
      )
    assertNotNull(gpay)
    assertEquals(45_050L, gpay!!.amountPaise)
    assertTrue(gpay.merchantName.contains("Blue Tokai"))

    val otp =
      UpiNotificationParser.parse(
        packageName = "com.google.android.apps.messaging",
        title = "HDFC Bank",
        text = "Your OTP for INR 1,500 transaction is 482910",
      )
    assertNull(otp)

    val credit =
      UpiNotificationParser.parse(
        packageName = "com.phonepe.app",
        title = "Money Received",
        text = "Received ₹1,200 from Rahul",
      )
    assertNull(credit)
  }

  @Test
  fun `sunday review surfaces biggest leak and budget action`() {
    val categories =
      listOf(
        CategoryEntity(id = 1, name = "Dining & Tea", iconKey = "restaurant", colorHex = 0xFFFBBF24L, sortOrder = 0),
        CategoryEntity(id = 2, name = "Savings", iconKey = "savings", colorHex = 0xFF34D399L, sortOrder = 1, isSavingsEnvelope = true),
      )
    val allocs =
      listOf(
        CategoryAllocationEntity("2026-12", 1, 500_000L),
        CategoryAllocationEntity("2026-12", 2, 500_000L),
      )
    val now = System.currentTimeMillis()
    val txns =
      listOf(
        TransactionEntity(
          id = 1,
          amountPaise = 250_000L,
          categoryId = 1,
          tag = SpendTag.WASTE,
          merchantName = "Late Night Delivery",
          timestampMillis = now - 3_600_000L,
          yearMonth = "2026-12",
        )
      )

    val review =
      SundayReviewGenerator.generate(
        weekKey = "2026-W50",
        yearMonth = "2026-12",
        categories = categories,
        allocations = allocs,
        monthTransactions = txns,
        prevMonthTransactions = emptyList(),
        wishlistItems = emptyList(),
        nowMillis = now,
      )

    assertEquals(1L, review.biggestLeakCategoryId)
    assertEquals(250_000L, review.biggestLeakPaise)
    assertTrue(review.recommendedActionText.contains("Trim Dining & Tea"))
  }

  @Test
  fun `bank account balances carry forward across months and reflect transfers`() {
    val accounts =
      listOf(
        BankAccountEntity(id = 1L, name = "Primary Spend", isPrimary = true, sortOrder = 0),
        BankAccountEntity(id = 2L, name = "Savings Bank", isPrimary = false, sortOrder = 1),
        BankAccountEntity(id = 3L, name = "Reserve Bank", isPrimary = false, sortOrder = 2),
      )
    val opening =
      listOf(
        MonthlyAccountBalanceEntity("2026-11", accountId = 1L, openingBalancePaise = 1_000_000L),
        MonthlyAccountBalanceEntity("2026-11", accountId = 2L, openingBalancePaise = 2_000_000L),
        MonthlyAccountBalanceEntity("2026-11", accountId = 3L, openingBalancePaise = 500_000L),
      )
    val now = System.currentTimeMillis()
    val txns =
      listOf(
        TransactionEntity(
          id = 1L,
          amountPaise = 200_000L,
          categoryId = 1L,
          accountId = 1L,
          paidForPrimary = false,
          tag = SpendTag.NEED,
          merchantName = "Groceries",
          timestampMillis = now,
          yearMonth = "2026-11",
        ),
        TransactionEntity(
          id = 2L,
          amountPaise = 150_000L,
          categoryId = 1L,
          accountId = 2L,
          paidForPrimary = true,
          tag = SpendTag.NEED,
          merchantName = "Pharmacy",
          timestampMillis = now,
          yearMonth = "2026-12",
        ),
        TransactionEntity(
          id = 3L,
          amountPaise = 50_000L,
          categoryId = 1L,
          accountId = 2L,
          paidForPrimary = false,
          tag = SpendTag.WANT,
          merchantName = "Book",
          timestampMillis = now,
          yearMonth = "2026-12",
        ),
      )
    val transfers =
      listOf(
        AccountTransferEntity(
          id = 1L,
          fromAccountId = 3L,
          toAccountId = 1L,
          amountPaise = 100_000L,
          note = "Top up primary",
          timestampMillis = now,
          yearMonth = "2026-12",
        )
      )

    val decSummaries =
      BudgetMathEngine.buildAccountBalances(
        yearMonth = "2026-12",
        accounts = accounts,
        allOpeningBalances = opening,
        allTransactions = txns,
        allTransfers = transfers,
      )
    assertEquals(3, decSummaries.size)
    // Account 1 carried forward ₹10,000 - ₹2,000 = ₹8,000 + ₹1,000 transfer in = ₹9,000
    assertEquals(800_000L, decSummaries[0].openingBalancePaise)
    assertTrue(decSummaries[0].isCarriedForward)
    assertEquals(900_000L, decSummaries[0].currentBalancePaise)
    // Account 2 carried forward ₹20,000 - ₹2,000 spent = ₹18,000; ₹1,500 paid for Primary
    assertEquals(2_000_000L, decSummaries[1].openingBalancePaise)
    assertEquals(1_800_000L, decSummaries[1].currentBalancePaise)
    assertEquals(150_000L, decSummaries[1].paidForPrimaryPaise)
    // Account 3 carried forward ₹5,000 - ₹1,000 transfer out = ₹4,000
    assertEquals(500_000L, decSummaries[2].openingBalancePaise)
    assertEquals(400_000L, decSummaries[2].currentBalancePaise)
  }
}
