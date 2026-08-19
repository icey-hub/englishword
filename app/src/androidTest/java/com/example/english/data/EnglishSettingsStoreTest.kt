package com.codex.english.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EnglishSettingsStoreTest {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private val preferences by lazy { context.getSharedPreferences("english_settings_test", Context.MODE_PRIVATE) }

  @Before
  fun clearBefore() {
    preferences.edit().clear().commit()
  }

  @After
  fun clearAfter() {
    preferences.edit().clear().commit()
  }

  @Test
  fun settingsPersistAcrossStoreInstances() {
    val first = EnglishSettingsStore(preferences)
    first.setAppLanguage(AppLanguage.ENGLISH)
    first.setWordBookId("ecdict.gre")
    first.setDailyNewGoal(120)
    first.setStudyOrderMode(StudyOrderMode.RANDOM)
    first.setTranslationSource(TranslationLanguage.SIMPLIFIED_CHINESE)

    val restored = EnglishSettingsStore(preferences).current

    assertEquals(AppLanguage.SIMPLIFIED_CHINESE, restored.appLanguage)
    assertEquals("ecdict.gre", restored.wordBookId)
    assertEquals(120, restored.dailyNewGoal)
    assertEquals(StudyOrderMode.RANDOM, restored.studyOrderMode)
    assertEquals(TranslationLanguage.SIMPLIFIED_CHINESE, restored.translationSource)
    assertEquals(TranslationLanguage.ENGLISH, restored.translationTarget)
    assertNotEquals(restored.translationSource, restored.translationTarget)
  }

  @Test
  fun invalidStoredValuesFallBackAndNormalize() {
    preferences.edit()
      .putString("app_language", "NOT_A_LANGUAGE")
      .putInt("daily_new_goal", 999)
      .putString("study_order_mode", "UNKNOWN")
      .putString("translation_source", TranslationLanguage.ENGLISH.name)
      .putString("translation_target", TranslationLanguage.ENGLISH.name)
      .commit()

    val restored = EnglishSettingsStore(preferences).current

    assertEquals(AppLanguage.SIMPLIFIED_CHINESE, restored.appLanguage)
    assertEquals(AppSettings.MAX_DAILY_NEW_GOAL, restored.dailyNewGoal)
    assertEquals(StudyOrderMode.SEQUENTIAL, restored.studyOrderMode)
    assertEquals(TranslationLanguage.ENGLISH, restored.translationSource)
    assertEquals(TranslationLanguage.SIMPLIFIED_CHINESE, restored.translationTarget)
  }

  @Test
  fun legacyEnglishInterfacePreferenceIsMigratedAndPersistedAsChinese() {
    preferences.edit()
      .putString("app_language", AppLanguage.ENGLISH.name)
      .commit()

    val restored = EnglishSettingsStore(preferences).current

    assertEquals(AppLanguage.SIMPLIFIED_CHINESE, restored.appLanguage)
    assertEquals(AppLanguage.SIMPLIFIED_CHINESE.name, preferences.getString("app_language", null))
  }
}
