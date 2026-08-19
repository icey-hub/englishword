package com.codex.english.data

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

enum class AppLanguage(val languageTag: String) {
  SIMPLIFIED_CHINESE("zh-CN"),
  ENGLISH("en"),
}

enum class TranslationLanguage(val languageTag: String) {
  ENGLISH("en-US"),
  SIMPLIFIED_CHINESE("zh-CN"),
  ;

  fun opposite(): TranslationLanguage =
    when (this) {
      ENGLISH -> SIMPLIFIED_CHINESE
      SIMPLIFIED_CHINESE -> ENGLISH
    }
}

data class AppSettings(
  val appLanguage: AppLanguage = AppLanguage.SIMPLIFIED_CHINESE,
  val wordBookId: String = WordBookCatalog.CORE_ID,
  val dailyNewGoal: Int = 90,
  val studyOrderMode: StudyOrderMode = StudyOrderMode.SEQUENTIAL,
  val translationSource: TranslationLanguage = TranslationLanguage.ENGLISH,
  val translationTarget: TranslationLanguage = TranslationLanguage.SIMPLIFIED_CHINESE,
) {
  fun normalized(): AppSettings {
    val source = translationSource
    return copy(
      // The product UI is intentionally Chinese-only. Keep AppLanguage in the
      // model for backwards-compatible preference reads, but migrate every
      // legacy English preference to Simplified Chinese at the boundary.
      appLanguage = AppLanguage.SIMPLIFIED_CHINESE,
      dailyNewGoal = dailyNewGoal.coerceIn(MIN_DAILY_NEW_GOAL, MAX_DAILY_NEW_GOAL),
      translationTarget = if (translationTarget == source) source.opposite() else translationTarget,
    )
  }

  companion object {
    const val MIN_DAILY_NEW_GOAL = 10
    const val MAX_DAILY_NEW_GOAL = 200
  }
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

data class WordBook(
  val id: String,
  val nameZh: String,
  val nameEn: String,
  val descriptionZh: String = "",
  val descriptionEn: String = "",
  val wordCount: Int = 0,
  val enabled: Boolean = true,
  val isBuiltin: Boolean = true,
)

data class StudyRecord(
  val word: String,
  val status: StudyStatus = StudyStatus.NEW,
  val stage: Int = 0,
  val reviewDate: String = EnglishDates.todayIso(),
  val addedAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

data class StudyEvent(
  val word: String,
  val grade: StudyGrade,
  val reviewedAt: Long,
  val wasNew: Boolean,
  val previousStage: Int,
  val nextStage: Int,
  val nextReviewDate: String,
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
  val newToday: Int,
  val reviewedToday: Int,
  val forgotToday: Int,
  val dueReview: Int,
  val learning: Int,
  val mastered: Int,
  val ignored: Int = 0,
  val total: Int,
  val unseen: Int,
)

data class ImportReport(
  val imported: Int,
  val skipped: Int,
  val message: String,
  val bookId: String? = null,
  val bookName: String? = null,
)
