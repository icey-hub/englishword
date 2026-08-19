package com.codex.english.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EnglishStudyStoreTest {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private val databaseName = "english_study_store_test.db"
  private lateinit var store: EnglishStore

  @Before
  fun setUp() {
    context.deleteDatabase(databaseName)
    store = EnglishStore(context, databaseName)
  }

  @After
  fun tearDown() {
    store.close()
    context.deleteDatabase(databaseName)
  }

  @Test
  fun studyRecordAndEventCommitTogetherAndRollBackTogether() {
    store.upsertWords(listOf(word("atomic")))
    val firstRecord =
      StudyRecord(
        word = "atomic",
        status = StudyStatus.LEARNING,
        stage = 1,
        reviewDate = "2026-08-20",
        addedAt = 101,
        updatedAt = 201,
      )
    store.recordStudyResult(
      firstRecord,
      StudyEvent(
        word = "atomic",
        grade = StudyGrade.FAMILIAR,
        reviewedAt = 201,
        wasNew = true,
        previousStage = 0,
        nextStage = 1,
        nextReviewDate = "2026-08-20",
      ),
    )

    assertEquals(1, store.countStudyEvents(0, 1_000))
    assertProgress(firstRecord, store.exactWord("atomic"))

    store.writableDatabase.execSQL(
      """
        CREATE TRIGGER reject_study_event
        BEFORE INSERT ON study_events
        BEGIN
          SELECT RAISE(ABORT, 'forced event failure');
        END
      """.trimIndent(),
    )
    val rejectedRecord =
      firstRecord.copy(
        stage = 3,
        reviewDate = "2026-08-26",
        updatedAt = 301,
      )
    val failure =
      runCatching {
        store.recordStudyResult(
          rejectedRecord,
          StudyEvent(
            word = "atomic",
            grade = StudyGrade.KNOWN,
            reviewedAt = 301,
            wasNew = false,
            previousStage = 1,
            nextStage = 3,
            nextReviewDate = "2026-08-26",
          ),
        )
      }

    assertTrue("The forced event insert failure must escape the transaction", failure.isFailure)
    assertEquals(1, store.countStudyEvents(0, 1_000))
    assertProgress(firstRecord, store.exactWord("atomic"))
  }

  @Test
  fun notebookMembershipIsIdempotentAndNeverChangesStudyProgress() {
    store.upsertWords(listOf(word("membership")))
    val progress =
      StudyRecord(
        word = "membership",
        status = StudyStatus.LEARNING,
        stage = 3,
        reviewDate = "2026-09-10",
        addedAt = 111,
        updatedAt = 222,
      )
    store.upsertStudy(progress)

    assertTrue(store.addToNotebook("membership", addedAt = 333))
    assertFalse("Adding the same notebook word twice must be a no-op", store.addToNotebook("membership", addedAt = 444))
    assertTrue(store.isInNotebook("membership"))
    val notebookWords = store.notebook("", newestFirst = true)
    assertEquals(listOf("membership"), notebookWords.map { it.word })
    assertEquals(333L, notebookWords.single().addedAt)
    assertProgress(progress, store.exactWord("membership"))

    assertTrue(store.removeFromNotebook("membership"))
    assertFalse("Removing an absent notebook word must be a no-op", store.removeFromNotebook("membership"))
    assertFalse(store.isInNotebook("membership"))
    assertTrue(store.notebook("", newestFirst = true).isEmpty())
    assertProgress(progress, store.exactWord("membership"))
  }

  @Test
  fun studyResultForUnknownWordIsRejectedWithoutCreatingAnOrphanEvent() {
    val record =
      StudyRecord(
        word = "missing",
        status = StudyStatus.LEARNING,
        stage = 1,
        reviewDate = "2026-08-20",
        addedAt = 101,
        updatedAt = 201,
      )

    val failure =
      runCatching {
        store.recordStudyResult(
          record,
          StudyEvent(
            word = "missing",
            grade = StudyGrade.FAMILIAR,
            reviewedAt = 201,
            wasNew = true,
            previousStage = 0,
            nextStage = 1,
            nextReviewDate = "2026-08-20",
          ),
        )
      }

    assertTrue(failure.isFailure)
    assertEquals(null, store.exactWord("missing"))
    assertEquals(0, store.countStudyEvents(0, 1_000))
  }

  private fun assertProgress(expected: StudyRecord, actual: WordWithStudy?) {
    assertEquals(expected.status, actual?.status)
    assertEquals(expected.stage, actual?.stage)
    assertEquals(expected.reviewDate, actual?.reviewDate)
    assertEquals(expected.addedAt, actual?.addedAt)
  }

  private fun word(value: String): WordEntry =
    WordEntry(word = value, translation = value, source = "ecdict")
}
