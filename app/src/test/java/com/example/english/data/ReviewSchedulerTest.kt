package com.codex.english.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewSchedulerTest {
  private val nowMillis = 1_700_000_000_000L

  @Test
  fun forgotResetsEveryStageAndSchedulesRetryToday() {
    (0..4).forEach { currentStage ->
      val decision = ReviewScheduler.schedule(currentStage, StudyGrade.FORGOT, nowMillis)

      assertDecision(
        decision = decision,
        expectedStage = 0,
        expectedStatus = StudyStatus.LEARNING,
        expectedIntervalDays = 0,
      )
    }
  }

  @Test
  fun familiarAdvancesLearningStagesButDoesNotMasterAWord() {
    val expectedStages = mapOf(0 to 1, 1 to 2, 2 to 3, 3 to 3, 4 to 3)

    expectedStages.forEach { (currentStage, expectedStage) ->
      val decision = ReviewScheduler.schedule(currentStage, StudyGrade.FAMILIAR, nowMillis)

      assertDecision(
        decision = decision,
        expectedStage = expectedStage,
        expectedStatus = StudyStatus.LEARNING,
        expectedIntervalDays = INTERVALS.getValue(expectedStage),
      )
    }
  }

  @Test
  fun knownAdvancesTwoStagesAndMastersAtStageFour() {
    val expectedStages = mapOf(0 to 2, 1 to 3, 2 to 4, 3 to 4, 4 to 4)

    expectedStages.forEach { (currentStage, expectedStage) ->
      val decision = ReviewScheduler.schedule(currentStage, StudyGrade.KNOWN, nowMillis)

      assertDecision(
        decision = decision,
        expectedStage = expectedStage,
        expectedStatus = if (expectedStage == 4) StudyStatus.MASTERED else StudyStatus.LEARNING,
        expectedIntervalDays = INTERVALS.getValue(expectedStage),
      )
    }
  }

  @Test
  fun missingAndOutOfRangeStagesAreNormalizedBeforeScheduling() {
    assertEquals(
      ReviewScheduler.schedule(0, StudyGrade.FAMILIAR, nowMillis),
      ReviewScheduler.schedule(null, StudyGrade.FAMILIAR, nowMillis),
    )
    assertEquals(
      ReviewScheduler.schedule(0, StudyGrade.KNOWN, nowMillis),
      ReviewScheduler.schedule(-99, StudyGrade.KNOWN, nowMillis),
    )
    assertEquals(
      ReviewScheduler.schedule(4, StudyGrade.KNOWN, nowMillis),
      ReviewScheduler.schedule(99, StudyGrade.KNOWN, nowMillis),
    )
  }

  private fun assertDecision(
    decision: ReviewDecision,
    expectedStage: Int,
    expectedStatus: StudyStatus,
    expectedIntervalDays: Long,
  ) {
    assertEquals(expectedStage, decision.stage)
    assertEquals(expectedStatus, decision.status)
    assertEquals(expectedIntervalDays, decision.intervalDays)
    assertEquals(EnglishDates.plusDaysIso(expectedIntervalDays, nowMillis), decision.reviewDate)
  }

  private companion object {
    val INTERVALS = mapOf(0 to 0L, 1 to 1L, 2 to 3L, 3 to 7L, 4 to 15L)
  }
}
