package com.codex.english.ui.main

import com.codex.english.data.StudyGrade
import com.codex.english.data.WordWithStudy

enum class StudySessionPhase {
  IDLE,
  LOADING,
  QUESTION,
  ANSWER,
  EMPTY,
  COMPLETED,
}

data class StudySessionUiState(
  val phase: StudySessionPhase = StudySessionPhase.IDLE,
  val cards: List<WordWithStudy> = emptyList(),
  val currentIndex: Int = 0,
  val answerRevealed: Boolean = false,
  val isSubmitting: Boolean = false,
  val completed: Int = 0,
  val totalCards: Int = 0,
  val forgot: Int = 0,
  val familiar: Int = 0,
  val known: Int = 0,
  val ignored: Int = 0,
  val retriedWords: Set<String> = emptySet(),
) {
  val currentCard: WordWithStudy?
    get() = cards.getOrNull(currentIndex)
}

internal object StudySessionReducer {
  fun start(cards: List<WordWithStudy>): StudySessionUiState =
    if (cards.isEmpty()) {
      StudySessionUiState(phase = StudySessionPhase.EMPTY)
    } else {
      StudySessionUiState(
        phase = StudySessionPhase.QUESTION,
        cards = cards.toList(),
        totalCards = cards.size,
      )
    }

  fun reveal(state: StudySessionUiState): StudySessionUiState =
    if (state.phase == StudySessionPhase.QUESTION && state.currentCard != null && !state.isSubmitting) {
      state.copy(phase = StudySessionPhase.ANSWER, answerRevealed = true)
    } else {
      state
    }

  fun beginSubmission(state: StudySessionUiState, word: String): StudySessionUiState? =
    if (
      state.phase == StudySessionPhase.ANSWER &&
      state.answerRevealed &&
      !state.isSubmitting &&
      state.currentCard?.word == word
    ) {
      state.copy(isSubmitting = true)
    } else {
      null
    }

  fun recordGrade(state: StudySessionUiState, grade: StudyGrade): StudySessionUiState {
    requireSubmittingAnswer(state)
    val card = requireNotNull(state.currentCard)
    val shouldRetry = grade == StudyGrade.FORGOT && card.word !in state.retriedWords
    val nextCards = if (shouldRetry) state.cards + card else state.cards
    val nextRetriedWords = if (shouldRetry) state.retriedWords + card.word else state.retriedWords
    return advance(
      state = state,
      cards = nextCards,
      forgot = state.forgot + if (grade == StudyGrade.FORGOT) 1 else 0,
      familiar = state.familiar + if (grade == StudyGrade.FAMILIAR) 1 else 0,
      known = state.known + if (grade == StudyGrade.KNOWN) 1 else 0,
      ignored = state.ignored,
      retriedWords = nextRetriedWords,
    )
  }

  fun recordIgnored(state: StudySessionUiState): StudySessionUiState {
    requireSubmittingAnswer(state)
    return advance(
      state = state,
      cards = state.cards,
      forgot = state.forgot,
      familiar = state.familiar,
      known = state.known,
      ignored = state.ignored + 1,
      retriedWords = state.retriedWords,
    )
  }

  private fun advance(
    state: StudySessionUiState,
    cards: List<WordWithStudy>,
    forgot: Int,
    familiar: Int,
    known: Int,
    ignored: Int,
    retriedWords: Set<String>,
  ): StudySessionUiState {
    val nextIndex = state.currentIndex + 1
    return state.copy(
      phase = if (nextIndex >= cards.size) StudySessionPhase.COMPLETED else StudySessionPhase.QUESTION,
      cards = cards,
      currentIndex = nextIndex,
      answerRevealed = false,
      isSubmitting = false,
      completed = state.completed + 1,
      totalCards = cards.size,
      forgot = forgot,
      familiar = familiar,
      known = known,
      ignored = ignored,
      retriedWords = retriedWords,
    )
  }

  private fun requireSubmittingAnswer(state: StudySessionUiState) {
    require(state.phase == StudySessionPhase.ANSWER && state.answerRevealed && state.isSubmitting && state.currentCard != null) {
      "A revealed current card must be submitting before it can advance"
    }
  }
}
