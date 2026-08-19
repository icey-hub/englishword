package com.codex.english.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EnglishRepositoryStudyTest {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private val databaseName = "english_repository_study_test.db"
  private lateinit var store: EnglishStore
  private lateinit var repository: EnglishRepository

  @Before
  fun setUp() {
    context.deleteDatabase(databaseName)
    store = EnglishStore(context, databaseName)
    repository = EnglishRepository(store)
  }

  @After
  fun tearDown() {
    store.close()
    context.deleteDatabase(databaseName)
  }

  @Test
  fun gradingPersistsOneEventPerResultAndPreservesOriginalAddedAt() = runBlocking {
    val firstReviewAt = 1_700_000_000_000L
    val originalAddedAt = 1_234L
    store.upsertWords(listOf(word("preserved")))
    store.upsertStudy(
      StudyRecord(
        word = "preserved",
        status = StudyStatus.LEARNING,
        stage = 1,
        reviewDate = EnglishDates.todayIso(firstReviewAt),
        addedAt = originalAddedAt,
        updatedAt = 2_345L,
      ),
    )

    repository.grade("  PRESERVED  ", StudyGrade.FAMILIAR, firstReviewAt)
    repository.grade("preserved", StudyGrade.KNOWN, firstReviewAt + 1_000)

    val result = store.exactWord("preserved")
    assertEquals(StudyStatus.MASTERED, result?.status)
    assertEquals(4, result?.stage)
    assertEquals(originalAddedAt, result?.addedAt)
    assertEquals(2, store.countStudyEvents(firstReviewAt, firstReviewAt + 2_000))
    assertEquals(
      listOf(
        EventRow(
          StudyGrade.FAMILIAR,
          firstReviewAt,
          false,
          1,
          2,
          EnglishDates.plusDaysIso(3, firstReviewAt),
        ),
        EventRow(
          StudyGrade.KNOWN,
          firstReviewAt + 1_000,
          false,
          2,
          4,
          EnglishDates.plusDaysIso(15, firstReviewAt + 1_000),
        ),
      ),
      eventRows("preserved"),
    )
  }

  @Test
  fun retryingAForgottenNewCardConsumesOnlyOneNewWordSlot() = runBlocking {
    val nowMillis = 1_700_000_000_000L
    store.upsertWords(listOf(word("retry-once"), word("next-new")))

    repository.grade("retry-once", StudyGrade.FORGOT, nowMillis)
    repository.grade("retry-once", StudyGrade.FAMILIAR, nowMillis + 1_000)

    assertEquals(
      1,
      store.countNewStudyEvents(
        EnglishDates.startOfDayMillis(nowMillis),
        EnglishDates.startOfNextDayMillis(nowMillis),
      ),
    )
    assertEquals(2, store.countStudyEvents(nowMillis, nowMillis + 2_000))
    assertEquals(listOf(true, false), eventRows("retry-once").map { it.wasNew })
    assertEquals(
      listOf("next-new"),
      repository.nextStudyQueue(
        limit = 2,
        orderMode = StudyOrderMode.SEQUENTIAL,
        nowMillis = nowMillis + 2_000,
      ).map { it.word },
    )
  }

  @Test
  fun dailyNewQuotaCannotBeBypassedBySwitchingBooksOrRecreatingRepository() = runBlocking {
    val nowMillis = 1_700_000_000_000L
    val alpha = userBook("user.alpha")
    val beta = userBook("user.beta")
    store.ensureWordBook(alpha)
    store.ensureWordBook(beta)
    store.upsertWords(listOf(word("alpha-one"), word("due-global")), alpha.id)
    store.upsertWords(listOf(word("beta-one"), word("beta-two"), word("beta-three")), beta.id)

    repository.grade("alpha-one", StudyGrade.KNOWN, nowMillis)

    assertEquals(
      listOf("beta-one"),
      repository.nextStudyQueue(
        limit = 2,
        orderMode = StudyOrderMode.SEQUENTIAL,
        bookId = beta.id,
        nowMillis = nowMillis,
      ).map { it.word },
    )

    repository.grade("beta-one", StudyGrade.KNOWN, nowMillis + 1_000)
    store.upsertStudy(
      StudyRecord(
        word = "due-global",
        status = StudyStatus.LEARNING,
        stage = 1,
        reviewDate = EnglishDates.todayIso(nowMillis),
        addedAt = nowMillis - 10_000,
        updatedAt = nowMillis - 10_000,
      ),
    )

    val recreatedRepository = EnglishRepository(store)
    assertEquals(
      listOf("due-global"),
      recreatedRepository.nextStudyQueue(
        limit = 2,
        orderMode = StudyOrderMode.SEQUENTIAL,
        bookId = beta.id,
        nowMillis = nowMillis + 2_000,
      ).map { it.word },
    )
    assertEquals(
      2,
      store.countNewStudyEvents(
        EnglishDates.startOfDayMillis(nowMillis),
        EnglishDates.startOfNextDayMillis(nowMillis),
      ),
    )
  }

  @Test
  fun statsUseRealEventsAndConserveEveryWordState() = runBlocking {
    val nowMillis = EnglishDates.startOfDayMillis(System.currentTimeMillis()) + 3_600_000L
    store.upsertWords(
      listOf(
        word("newly-graded"),
        word("reviewed"),
        word("mastered-static"),
        word("ignored-static"),
        word("unseen"),
      ),
    )
    store.upsertStudy(
      StudyRecord(
        word = "reviewed",
        status = StudyStatus.LEARNING,
        stage = 1,
        reviewDate = EnglishDates.todayIso(nowMillis),
        addedAt = 10,
        updatedAt = 20,
      ),
    )
    store.upsertStudy(
      StudyRecord(
        word = "mastered-static",
        status = StudyStatus.MASTERED,
        stage = 4,
        reviewDate = EnglishDates.plusDaysIso(30, nowMillis),
        addedAt = 11,
        updatedAt = 21,
      ),
    )
    store.upsertStudy(
      StudyRecord(
        word = "ignored-static",
        status = StudyStatus.IGNORED,
        stage = 2,
        reviewDate = EnglishDates.todayIso(nowMillis),
        addedAt = 12,
        updatedAt = 22,
      ),
    )

    repository.grade("newly-graded", StudyGrade.KNOWN, nowMillis)
    repository.grade("reviewed", StudyGrade.FORGOT, nowMillis + 1_000)

    val stats = repository.stats().first()
    assertEquals(1, stats.newToday)
    assertEquals(1, stats.reviewedToday)
    assertEquals(1, stats.forgotToday)
    assertEquals(1, stats.dueReview)
    assertEquals(2, stats.learning)
    assertEquals(1, stats.mastered)
    assertEquals(1, stats.ignored)
    assertEquals(1, stats.unseen)
    assertEquals(5, stats.total)
    assertEquals(stats.total, stats.unseen + stats.learning + stats.mastered + stats.ignored)
  }

  @Test
  fun repositoryNotebookActionsDoNotCreateOrRewriteStudyRecords() = runBlocking {
    store.upsertWords(listOf(word("notebook-progress"), word("notebook-unseen")))
    val original =
      StudyRecord(
        word = "notebook-progress",
        status = StudyStatus.LEARNING,
        stage = 3,
        reviewDate = "2030-01-02",
        addedAt = 71,
        updatedAt = 72,
      )
    store.upsertStudy(original)

    repository.addToNotebook("  NOTEBOOK-PROGRESS ")
    repository.addToNotebook("notebook-progress")
    repository.addToNotebook("notebook-unseen")
    assertEquals(
      setOf("notebook-progress", "notebook-unseen"),
      repository.notebook("", newestFirst = true).first().mapTo(linkedSetOf()) { it.word },
    )
    assertProgress(original, store.exactWord("notebook-progress"))
    val unseenWhileSaved = store.exactWord("notebook-unseen")
    assertEquals(null, unseenWhileSaved?.status)
    assertEquals(null, unseenWhileSaved?.stage)

    repository.removeFromNotebook("notebook-progress")
    repository.removeFromNotebook("notebook-progress")
    assertFalse(store.isInNotebook("notebook-progress"))
    assertTrue(store.isInNotebook("notebook-unseen"))
    assertProgress(original, store.exactWord("notebook-progress"))
  }

  private fun eventRows(word: String): List<EventRow> =
    store.readableDatabase
      .rawQuery(
        "SELECT grade, reviewedAt, wasNew, previousStage, nextStage, nextReviewDate FROM study_events WHERE word = ? ORDER BY reviewedAt",
        arrayOf(word),
      )
      .use { cursor ->
        buildList {
          while (cursor.moveToNext()) {
            add(
              EventRow(
                grade = StudyGrade.valueOf(cursor.getString(0)),
                reviewedAt = cursor.getLong(1),
                wasNew = cursor.getInt(2) != 0,
                previousStage = cursor.getInt(3),
                nextStage = cursor.getInt(4),
                nextReviewDate = cursor.getString(5),
              ),
            )
          }
        }
      }

  private fun assertProgress(expected: StudyRecord, actual: WordWithStudy?) {
    assertEquals(expected.status, actual?.status)
    assertEquals(expected.stage, actual?.stage)
    assertEquals(expected.reviewDate, actual?.reviewDate)
    assertEquals(expected.addedAt, actual?.addedAt)
  }

  private fun word(value: String): WordEntry =
    WordEntry(word = value, translation = value, source = "import")

  private fun userBook(id: String): WordBook =
    WordBook(id = id, nameZh = id, nameEn = id, isBuiltin = false)

  private data class EventRow(
    val grade: StudyGrade,
    val reviewedAt: Long,
    val wasNew: Boolean,
    val previousStage: Int,
    val nextStage: Int,
    val nextReviewDate: String,
  )
}
