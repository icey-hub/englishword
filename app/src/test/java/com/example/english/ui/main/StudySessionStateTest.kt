package com.codex.english.ui.main

import com.codex.english.data.StudyGrade
import com.codex.english.data.WordWithStudy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudySessionStateTest {
  @Test
  fun fixedSnapshotRevealsBeforeSubmissionAndRejectsDuplicateSubmission() {
    val source = mutableListOf(card("alpha"), card("beta"))
    val started = StudySessionReducer.start(source)
    source += card("gamma")

    assertEquals(listOf("alpha", "beta"), started.cards.map { it.word })
    assertNull(StudySessionReducer.beginSubmission(started, "alpha"))

    val revealed = StudySessionReducer.reveal(started)
    assertTrue(revealed.answerRevealed)
    val submitting = requireNotNull(StudySessionReducer.beginSubmission(revealed, "alpha"))
    assertTrue(submitting.isSubmitting)
    assertNull(StudySessionReducer.beginSubmission(submitting, "alpha"))

    val advanced = StudySessionReducer.recordGrade(submitting, StudyGrade.KNOWN)
    assertEquals("beta", advanced.currentCard?.word)
    assertFalse(advanced.answerRevealed)
    assertEquals(1, advanced.completed)
    assertEquals(1, advanced.known)
  }

  @Test
  fun forgotCardMovesToTheEndAndCanOnlyBeRetriedOnce() {
    var state = StudySessionReducer.start(listOf(card("alpha"), card("beta")))
    state = StudySessionReducer.reveal(state)
    state = requireNotNull(StudySessionReducer.beginSubmission(state, "alpha"))
    state = StudySessionReducer.recordGrade(state, StudyGrade.FORGOT)

    assertEquals(listOf("alpha", "beta", "alpha"), state.cards.map { it.word })
    assertEquals(setOf("alpha"), state.retriedWords)
    assertEquals("beta", state.currentCard?.word)

    state = submit(state, StudyGrade.KNOWN)
    assertEquals("alpha", state.currentCard?.word)
    state = submit(state, StudyGrade.FORGOT)

    assertEquals(StudySessionPhase.COMPLETED, state.phase)
    assertEquals(3, state.cards.size)
    assertEquals(3, state.completed)
    assertEquals(2, state.forgot)
    assertEquals(1, state.known)
  }

  @Test
  fun ignoringTheFinalCardCompletesTheSessionAndUpdatesSummary() {
    var state = StudySessionReducer.start(listOf(card("alpha")))
    state = StudySessionReducer.reveal(state)
    state = requireNotNull(StudySessionReducer.beginSubmission(state, "alpha"))
    state = StudySessionReducer.recordIgnored(state)

    assertEquals(StudySessionPhase.COMPLETED, state.phase)
    assertEquals(1, state.completed)
    assertEquals(1, state.ignored)
  }

  private fun submit(state: StudySessionUiState, grade: StudyGrade): StudySessionUiState {
    val revealed = StudySessionReducer.reveal(state)
    val submitting = requireNotNull(StudySessionReducer.beginSubmission(revealed, revealed.currentCard!!.word))
    return StudySessionReducer.recordGrade(submitting, grade)
  }

  private fun card(word: String): WordWithStudy =
    WordWithStudy(
      word = word,
      translation = "$word translation",
      phonetic = "",
      definition = "",
      pos = "",
      tag = "",
      example = "",
      source = "test",
      status = null,
      stage = null,
      reviewDate = null,
      addedAt = null,
    )
}
