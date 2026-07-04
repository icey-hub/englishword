package com.codex.english.data

import java.time.LocalDate

enum class StudyStatus {
  NEW,
  LEARNING,
  MASTERED,
  IGNORED,
}

enum class StudyGrade {
  FORGOT,
  FAMILIAR,
  KNOWN,
}

enum class StudyOrderMode {
  SEQUENTIAL,
  RANDOM,
}

data class WordEntry(
  val word: String,
  val translation: String,
  val phonetic: String = "",
  val definition: String = "",
  val pos: String = "",
  val tag: String = "",
  val example: String = "",
  val source: String = "builtin",
)

data class StudyRecord(
  val word: String,
  val status: StudyStatus = StudyStatus.NEW,
  val stage: Int = 0,
  val reviewDate: String = LocalDate.now().toString(),
  val addedAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

data class SearchHistory(
  val query: String,
  val timestamp: Long = System.currentTimeMillis(),
)

data class WordWithStudy(
  val word: String,
  val translation: String,
  val phonetic: String,
  val definition: String,
  val pos: String,
  val tag: String,
  val example: String,
  val source: String,
  val status: StudyStatus?,
  val stage: Int?,
  val reviewDate: String?,
  val addedAt: Long?,
)

data class DailyQuote(
  val dateLabel: String,
  val english: String,
  val chinese: String,
)

data class StudyStats(
  val todayNew: Int,
  val dueReview: Int,
  val learning: Int,
  val mastered: Int,
  val total: Int,
  val unseen: Int,
)

data class ImportReport(
  val imported: Int,
  val skipped: Int,
  val message: String,
)
