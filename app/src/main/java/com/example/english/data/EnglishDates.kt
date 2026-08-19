package com.codex.english.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object EnglishDates {
  fun todayIso(nowMillis: Long = System.currentTimeMillis()): String =
    format(nowMillis, "yyyy-MM-dd", Locale.US)

  fun plusDaysIso(days: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val calendar = Calendar.getInstance().apply {
      timeInMillis = nowMillis
      add(Calendar.DAY_OF_YEAR, days.toInt())
    }
    return format(calendar.timeInMillis, "yyyy-MM-dd", Locale.US)
  }

  fun dayMonthLabel(nowMillis: Long = System.currentTimeMillis()): String =
    format(nowMillis, "M月d日", Locale.SIMPLIFIED_CHINESE)

  fun dateLabel(timestamp: Long): String = format(timestamp, "yyyy-MM-dd", Locale.US)

  fun startOfDayMillis(nowMillis: Long = System.currentTimeMillis()): Long =
    Calendar.getInstance().apply {
      timeInMillis = nowMillis
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

  fun startOfNextDayMillis(nowMillis: Long = System.currentTimeMillis()): Long =
    Calendar.getInstance().apply {
      timeInMillis = startOfDayMillis(nowMillis)
      add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis

  private fun format(timestamp: Long, pattern: String, locale: Locale): String =
    SimpleDateFormat(pattern, locale).format(Date(timestamp))
}
