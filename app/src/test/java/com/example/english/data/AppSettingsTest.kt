package com.codex.english.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AppSettingsTest {
  @Test
  fun normalized_clampsDailyGoalToSupportedRange() {
    assertEquals(AppSettings.MIN_DAILY_NEW_GOAL, AppSettings(dailyNewGoal = -1).normalized().dailyNewGoal)
    assertEquals(AppSettings.MAX_DAILY_NEW_GOAL, AppSettings(dailyNewGoal = 500).normalized().dailyNewGoal)
  }

  @Test
  fun normalized_keepsTranslationLanguagesDifferent() {
    val settings =
      AppSettings(
        translationSource = TranslationLanguage.ENGLISH,
        translationTarget = TranslationLanguage.ENGLISH,
      ).normalized()

    assertNotEquals(settings.translationSource, settings.translationTarget)
    assertEquals(TranslationLanguage.SIMPLIFIED_CHINESE, settings.translationTarget)
  }

  @Test
  fun normalized_migratesLegacyEnglishInterfaceToChinese() {
    val settings = AppSettings(appLanguage = AppLanguage.ENGLISH).normalized()

    assertEquals(AppLanguage.SIMPLIFIED_CHINESE, settings.appLanguage)
  }

  @Test
  fun opposite_isSymmetricForSupportedLanguages() {
    TranslationLanguage.entries.forEach { language ->
      assertEquals(language, language.opposite().opposite())
    }
  }
}
