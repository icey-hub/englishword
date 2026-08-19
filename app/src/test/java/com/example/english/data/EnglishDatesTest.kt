package com.codex.english.data

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class EnglishDatesTest {
  @Test
  fun dayMonthLabelUsesChineseMonthDayOrder() {
    val timestamp =
      Calendar.getInstance().apply {
        set(2026, Calendar.AUGUST, 19, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
      }.timeInMillis

    assertEquals("8月19日", EnglishDates.dayMonthLabel(timestamp))
  }
}
