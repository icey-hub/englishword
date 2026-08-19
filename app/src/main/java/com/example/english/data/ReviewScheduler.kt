package com.codex.english.data

data class ReviewDecision(
  val stage: Int,
  val status: StudyStatus,
  val intervalDays: Long,
  val reviewDate: String,
)

object ReviewScheduler {
  private val intervals = longArrayOf(0L, 1L, 3L, 7L, 15L)

  fun schedule(
    currentStage: Int?,
    grade: StudyGrade,
    nowMillis: Long = System.currentTimeMillis(),
  ): ReviewDecision {
    val stage = (currentStage ?: 0).coerceIn(0, intervals.lastIndex)
    val nextStage =
      when (grade) {
        StudyGrade.FORGOT -> 0
        StudyGrade.FAMILIAR -> (stage + 1).coerceAtMost(3)
        StudyGrade.KNOWN -> (stage + 2).coerceAtMost(intervals.lastIndex)
      }
    val intervalDays = intervals[nextStage]
    return ReviewDecision(
      stage = nextStage,
      status = if (nextStage == intervals.lastIndex) StudyStatus.MASTERED else StudyStatus.LEARNING,
      intervalDays = intervalDays,
      reviewDate = EnglishDates.plusDaysIso(intervalDays, nowMillis),
    )
  }
}
