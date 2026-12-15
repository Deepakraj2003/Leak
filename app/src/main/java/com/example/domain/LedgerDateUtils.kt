package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max

object LedgerDateUtils {

  fun currentYearMonth(nowMillis: Long = System.currentTimeMillis()): String {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1
    return String.format(Locale.US, "%04d-%02d", year, month)
  }

  fun yearMonthFromMillis(millis: Long): String = currentYearMonth(millis)

  fun nextYearMonth(yearMonth: String): String {
    val (y, m) = parseYearMonth(yearMonth)
    val cal = Calendar.getInstance().apply {
      set(Calendar.YEAR, y)
      set(Calendar.MONTH, m - 1)
      set(Calendar.DAY_OF_MONTH, 1)
      add(Calendar.MONTH, 1)
    }
    return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
  }

  fun previousYearMonth(yearMonth: String): String {
    val (y, m) = parseYearMonth(yearMonth)
    val cal = Calendar.getInstance().apply {
      set(Calendar.YEAR, y)
      set(Calendar.MONTH, m - 1)
      set(Calendar.DAY_OF_MONTH, 1)
      add(Calendar.MONTH, -1)
    }
    return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
  }

  fun trailingMonths(endYearMonth: String, count: Int): List<String> {
    val result = mutableListOf<String>()
    var cur = endYearMonth
    repeat(count) {
      result.add(0, cur)
      cur = previousYearMonth(cur)
    }
    return result
  }

  fun formatMonthLabel(yearMonth: String): String {
    val (y, m) = parseYearMonth(yearMonth)
    val cal = Calendar.getInstance().apply {
      set(Calendar.YEAR, y)
      set(Calendar.MONTH, m - 1)
      set(Calendar.DAY_OF_MONTH, 1)
    }
    return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
  }

  fun formatShortMonth(yearMonth: String): String {
    val (y, m) = parseYearMonth(yearMonth)
    val cal = Calendar.getInstance().apply {
      set(Calendar.YEAR, y)
      set(Calendar.MONTH, m - 1)
      set(Calendar.DAY_OF_MONTH, 1)
    }
    return SimpleDateFormat("MMM", Locale.getDefault()).format(cal.time)
  }

  fun daysInMonth(yearMonth: String): Int {
    val (y, m) = parseYearMonth(yearMonth)
    val cal = Calendar.getInstance().apply {
      set(Calendar.YEAR, y)
      set(Calendar.MONTH, m - 1)
      set(Calendar.DAY_OF_MONTH, 1)
    }
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
  }

  fun dayOfMonth(millis: Long): Int {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return cal.get(Calendar.DAY_OF_MONTH)
  }

  fun firstDayOfWeekOffset(yearMonth: String): Int {
    val (y, m) = parseYearMonth(yearMonth)
    val cal = Calendar.getInstance().apply {
      set(Calendar.YEAR, y)
      set(Calendar.MONTH, m - 1)
      set(Calendar.DAY_OF_MONTH, 1)
    }
    // Monday = 0 .. Sunday = 6
    val dow = cal.get(Calendar.DAY_OF_WEEK)
    return (dow + 5) % 7
  }

  fun daysLeftInclusive(yearMonth: String, nowMillis: Long = System.currentTimeMillis()): Int {
    val currentYm = currentYearMonth(nowMillis)
    val totalDays = daysInMonth(yearMonth)
    return when {
      yearMonth == currentYm -> max(1, totalDays - dayOfMonth(nowMillis) + 1)
      yearMonth > currentYm -> totalDays
      else -> 1
    }
  }

  fun currentWeekKey(nowMillis: Long = System.currentTimeMillis()): String {
    val cal = Calendar.getInstance().apply {
      firstDayOfWeek = Calendar.MONDAY
      timeInMillis = nowMillis
    }
    val year = cal.get(Calendar.YEAR)
    val week = cal.get(Calendar.WEEK_OF_YEAR)
    return String.format(Locale.US, "%04d-W%02d", year, week)
  }

  fun formatDateTimeShort(millis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return SimpleDateFormat("dd MMM · hh:mm a", Locale.getDefault()).format(cal.time)
  }

  fun formatDateShort(millis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return SimpleDateFormat("dd MMM", Locale.getDefault()).format(cal.time)
  }

  fun isToday(millis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
    val a = Calendar.getInstance().apply { timeInMillis = millis }
    val b = Calendar.getInstance().apply { timeInMillis = nowMillis }
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
      a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
  }

  fun parseYearMonth(yearMonth: String): Pair<Int, Int> {
    val parts = yearMonth.split("-")
    val y = parts.getOrNull(0)?.toIntOrNull() ?: 2026
    val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 12) ?: 1
    return y to m
  }
}
