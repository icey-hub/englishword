package com.codex.english.ui.main

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.codex.english.data.EnglishQuotes
import com.codex.english.data.StudyGrade
import com.codex.english.data.WordWithStudy
import com.codex.english.theme.EnglishTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class StudySessionUiTest {
  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun questionShowsOnlyCurrentCardAndKeepsAnswerOutOfTheSemanticsTree() {
    var revealClicks = 0
    composeRule.setContent {
      EnglishTheme {
        MainScreenContent(
          state = studyState(StudySessionPhase.QUESTION, answerRevealed = false),
          actions = actions(onReveal = { revealClicks += 1 }),
        )
      }
    }

    composeRule.onNodeWithTag("study-card-word").assertTextEquals("alpha")
    composeRule.onNodeWithText("beta").assertDoesNotExist()
    composeRule.onNodeWithText("秘密释义").assertDoesNotExist()
    composeRule.onNodeWithTag("study-card-answer").assertDoesNotExist()
    composeRule.onNodeWithTag("study-grade-forgot").assertDoesNotExist()
    composeRule.onNodeWithTag("study-reveal-answer").assertIsDisplayed().performClick()
    composeRule.runOnIdle { assertEquals(1, revealClicks) }
  }

  @Test
  fun revealedAnswerShowsMeaningAndEnablesAllStudyActions() {
    composeRule.setContent {
      EnglishTheme {
        MainScreenContent(
          state = studyState(StudySessionPhase.ANSWER, answerRevealed = true),
          actions = actions(),
        )
      }
    }

    composeRule.onNodeWithTag("study-card-answer").assertIsDisplayed()
    composeRule.onNodeWithText("秘密释义").assertIsDisplayed()
    composeRule.onNodeWithTag("study-grade-forgot").assertIsDisplayed().assertIsEnabled()
    composeRule.onNodeWithTag("study-grade-familiar").assertIsDisplayed().assertIsEnabled()
    composeRule.onNodeWithTag("study-grade-known").assertIsDisplayed().assertIsEnabled()
    composeRule.onNodeWithText("忽略").assertIsDisplayed()
  }

  @Test
  fun minePageIsChineseOnlyAndDoesNotExposeAnInterfaceLanguageSwitch() {
    composeRule.setContent {
      EnglishTheme {
        MainScreenContent(
          state = MainUiState(selectedTab = AppTab.Mine, initialized = true),
          actions = actions(),
        )
      }
    }

    composeRule.onNodeWithText("导入词库").assertIsDisplayed()
    composeRule.onNodeWithText("Import dictionary").assertDoesNotExist()
    composeRule.onNodeWithText("Interface language").assertDoesNotExist()
    composeRule.onNodeWithText("界面语言").assertDoesNotExist()
  }

  @Test
  fun translationPageUsesChineseLanguageLabels() {
    composeRule.setContent {
      EnglishTheme {
        MainScreenContent(
          state = MainUiState(selectedTab = AppTab.Translate, initialized = true),
          actions = actions(),
        )
      }
    }

    composeRule.onNodeWithText("英语").assertIsDisplayed()
    composeRule.onNodeWithText("简体中文").assertIsDisplayed()
    composeRule.onNodeWithText("English").assertDoesNotExist()
  }

  @Test
  fun dailySentenceShowsEnglishOnceWithItsChineseMeaning() {
    val quote = EnglishQuotes.today()
    composeRule.setContent {
      EnglishTheme {
        MainScreenContent(
          state = MainUiState(initialized = true),
          actions = actions(),
        )
      }
    }

    composeRule.onAllNodesWithText(quote.english).assertCountEquals(1)
    composeRule.onNodeWithText(quote.chinese).assertIsDisplayed()
  }

  private fun studyState(phase: StudySessionPhase, answerRevealed: Boolean): MainUiState =
    MainUiState(
      selectedTab = AppTab.Study,
      studyPanel = StudyPanel.Session,
      studySession =
        StudySessionUiState(
          phase = phase,
          cards = listOf(card("alpha", "秘密释义"), card("beta", "第二张释义")),
          currentIndex = 0,
          answerRevealed = answerRevealed,
          totalCards = 2,
        ),
      initialized = true,
    )

  private fun card(word: String, translation: String): WordWithStudy =
    WordWithStudy(
      word = word,
      translation = translation,
      phonetic = "/$word/",
      definition = "definition for $word",
      pos = "n.",
      tag = "",
      example = "Example for $word.",
      source = "test",
      status = null,
      stage = null,
      reviewDate = null,
      addedAt = null,
    )

  private fun actions(onReveal: () -> Unit = {}): MainActions =
    MainActions(
      onSelectTab = {},
      onDictionaryQuery = {},
      onDictionarySubmit = {},
      onHomeFeature = {},
      onTranslationMode = {},
      onTranslationSource = {},
      onTranslationTarget = {},
      onSwapTranslationLanguages = {},
      onRunTranslation = {},
      onTranslationText = {},
      onNotebookFilter = {},
      onToggleNotebookSort = {},
      onStudyPanel = {},
      onStudyOrderMode = {},
      onWordBook = {},
      onAppLanguage = {},
      onStartStudy = {},
      onRevealStudyAnswer = onReveal,
      onChangeDailyGoal = {},
      onResetDailyGoal = {},
      onOpenWord = {},
      onUseHistory = {},
      onClearHistory = {},
      onAddNotebook = {},
      onRemoveNotebook = {},
      onIgnoreStudyWord = {},
      onGrade = { _: String, _: StudyGrade -> },
      onImport = { _: String?, _: String -> },
      onImportSample = {},
      onCameraCaptured = {},
      onDismissSnackbar = {},
      onSpeak = { _: String, _: Float, _: String -> },
      onListen = {},
      onCamera = {},
      onMessage = {},
    )
}
