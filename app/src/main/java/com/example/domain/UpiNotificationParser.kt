package com.example.domain

import kotlin.math.roundToLong

data class ParsedBankAlert(
  val amountPaise: Long,
  val merchantName: String,
  val fingerprint: String,
)

object UpiNotificationParser {

  val KNOWN_FINANCE_PACKAGES =
    setOf(
      "com.google.android.apps.nbu.paisa.user", // Google Pay
      "com.phonepe.app", // PhonePe
      "net.one97.paytm", // Paytm
      "in.org.npci.upiapp", // BHIM
      "com.dreamplug.androidapp", // CRED
      "com.amazon.mShop.android.shopping", // Amazon Pay
      "com.whatsapp", // WhatsApp Pay
      "com.snapwork.hdfc", // HDFC Bank
      "com.csam.icici.bank.imobile", // iMobile Pay
      "com.sbi.lotusintouch", // YONO SBI
      "com.axis.mobile", // Axis Mobile
      "com.msf.kbank.mobile", // Kotak 811 / Mobile
      "com.google.android.apps.messaging", // Google Messages (RCS/SMS notifications)
      "com.android.messaging",
      "com.samsung.android.messaging",
    )

  private val DEBIT_KEYWORDS =
    listOf(
      "paid",
      "debited",
      "sent",
      "spent",
      "charged",
      "transferred",
      "payment of",
      "upi",
      "debited by",
      "withdrawn",
    )

  private val IGNORE_KEYWORDS =
    listOf(
      "otp",
      "one time password",
      "verification code",
      "credited",
      "received",
      "cashback",
      "refund",
      "reward",
      "offer",
      "flat ",
      "win ",
      "requested",
      "request from",
      "decline",
      "failed",
    )

  private val AMOUNT_REGEX =
    Regex("""(?:₹|rs\.?|inr)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)

  private val MERCHANT_TO_REGEX =
    Regex(
      """(?:paid\s+to|sent\s+to|to|at|towards|merchant)\s+([A-Za-z0-9 &._'-]{2,36})""",
      RegexOption.IGNORE_CASE,
    )

  fun parse(packageName: String, title: String, text: String): ParsedBankAlert? {
    val combined = "$title $text".trim()
    if (combined.isBlank()) return null

    val lower = combined.lowercase()
    if (IGNORE_KEYWORDS.any { lower.contains(it) }) return null

    val isKnownApp = packageName in KNOWN_FINANCE_PACKAGES
    val hasDebitKeyword = DEBIT_KEYWORDS.any { lower.contains(it) }
    if (!isKnownApp && !hasDebitKeyword) return null
    if (!hasDebitKeyword) return null

    val amountMatch = AMOUNT_REGEX.find(combined) ?: return null
    val rawAmount = amountMatch.groupValues[1].replace(",", "")
    val amountRupees = rawAmount.toDoubleOrNull() ?: return null
    val paise = (amountRupees * 100.0).roundToLong()
    if (paise <= 0L || paise > 100_000_000L) return null

    val merchant = extractMerchant(title, text).take(36).ifBlank { "UPI Payment" }
    val fingerprint = "${packageName}|$paise|${merchant.lowercase()}"

    return ParsedBankAlert(
      amountPaise = paise,
      merchantName = merchant,
      fingerprint = fingerprint,
    )
  }

  private fun extractMerchant(title: String, text: String): String {
    val textMatch = MERCHANT_TO_REGEX.find(text)
    if (textMatch != null) {
      val candidate = cleanMerchant(textMatch.groupValues[1])
      if (candidate.isNotBlank()) return candidate
    }
    val titleMatch = MERCHANT_TO_REGEX.find(title)
    if (titleMatch != null) {
      val candidate = cleanMerchant(titleMatch.groupValues[1])
      if (candidate.isNotBlank()) return candidate
    }
    val cleanedTitle =
      title
        .replace(AMOUNT_REGEX, "")
        .replace(Regex("""(?i)\b(paid|sent|debited|upi|payment|successful)\b"""), "")
        .trim()
    return cleanMerchant(cleanedTitle)
  }

  private fun cleanMerchant(raw: String): String {
    return raw
      .split(Regex("""(?i)\s+(?:on|via|using|from|ref|upi|a/c|acct|xx)\b|\n|\.|,"""))
      .firstOrNull()
      .orEmpty()
      .trim()
      .replace(Regex("""\s+"""), " ")
  }
}
