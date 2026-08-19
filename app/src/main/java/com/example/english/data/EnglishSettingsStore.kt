package com.codex.english.data

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class EnglishSettingsStore internal constructor(private val preferences: SharedPreferences) {
  private constructor(context: Context) :
    this(context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE))
  private val mutableSettings = MutableStateFlow(readSettings())

  val settings: StateFlow<AppSettings> = mutableSettings.asStateFlow()
  val current: AppSettings
    get() = mutableSettings.value

  /**
   * Kept as a source-compatible migration shim for callers from older builds.
   * The app UI is English-only, so a requested language is deliberately ignored.
   */
  fun setAppLanguage(@Suppress("UNUSED_PARAMETER") language: AppLanguage) = update { copy(appLanguage = AppLanguage.ENGLISH) }

  fun setWordBookId(bookId: String) = update { copy(wordBookId = bookId.trim().ifBlank { WordBookCatalog.CORE_ID }) }

  fun setDailyNewGoal(goal: Int) = update { copy(dailyNewGoal = goal) }

  fun setStudyOrderMode(mode: StudyOrderMode) = update { copy(studyOrderMode = mode) }

  fun setTranslationSource(language: TranslationLanguage) =
    update { copy(translationSource = language, translationTarget = language.opposite()) }

  fun setTranslationTarget(language: TranslationLanguage) =
    update { copy(translationSource = language.opposite(), translationTarget = language) }

  fun swapTranslationLanguages() =
    update { copy(translationSource = translationTarget, translationTarget = translationSource) }

  private fun update(transform: AppSettings.() -> AppSettings) {
    val updated = current.transform().normalized()
    preferences.edit()
      .putString(KEY_APP_LANGUAGE, updated.appLanguage.name)
      .putString(KEY_WORD_BOOK_ID, updated.wordBookId)
      .putInt(KEY_DAILY_NEW_GOAL, updated.dailyNewGoal)
      .putString(KEY_STUDY_ORDER_MODE, updated.studyOrderMode.name)
      .putString(KEY_TRANSLATION_SOURCE, updated.translationSource.name)
      .putString(KEY_TRANSLATION_TARGET, updated.translationTarget.name)
      .apply()
    mutableSettings.value = updated
  }

  private fun readSettings(): AppSettings {
    val settings =
      AppSettings(
        appLanguage = preferences.enumValue(KEY_APP_LANGUAGE, AppLanguage.ENGLISH),
        wordBookId = preferences.getString(KEY_WORD_BOOK_ID, WordBookCatalog.CORE_ID).orEmpty().ifBlank { WordBookCatalog.CORE_ID },
        dailyNewGoal = preferences.getInt(KEY_DAILY_NEW_GOAL, 90),
        studyOrderMode = preferences.enumValue(KEY_STUDY_ORDER_MODE, StudyOrderMode.SEQUENTIAL),
        translationSource = preferences.enumValue(KEY_TRANSLATION_SOURCE, TranslationLanguage.ENGLISH),
        translationTarget = preferences.enumValue(KEY_TRANSLATION_TARGET, TranslationLanguage.SIMPLIFIED_CHINESE),
      ).normalized()
    // Persist the migration so a legacy Chinese preference is not repeatedly
    // interpreted on every process start.
    if (preferences.getString(KEY_APP_LANGUAGE, null) != AppLanguage.ENGLISH.name) {
      preferences.edit().putString(KEY_APP_LANGUAGE, AppLanguage.ENGLISH.name).apply()
    }
    return settings
  }

  private inline fun <reified T : Enum<T>> SharedPreferences.enumValue(key: String, fallback: T): T =
    getString(key, null)?.let { stored -> enumValues<T>().firstOrNull { it.name == stored } } ?: fallback

  companion object {
    private const val PREFERENCES_NAME = "english_settings"
    private const val KEY_APP_LANGUAGE = "app_language"
    private const val KEY_WORD_BOOK_ID = "word_book_id"
    private const val KEY_DAILY_NEW_GOAL = "daily_new_goal"
    private const val KEY_STUDY_ORDER_MODE = "study_order_mode"
    private const val KEY_TRANSLATION_SOURCE = "translation_source"
    private const val KEY_TRANSLATION_TARGET = "translation_target"

    @Volatile
    private var instance: EnglishSettingsStore? = null

    fun get(context: Context): EnglishSettingsStore =
      instance ?: synchronized(this) {
        instance ?: EnglishSettingsStore(context).also { instance = it }
      }

    fun localizedContext(base: Context): Context {
      val preferences = base.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
      // Resources are always resolved in English. Chinese remains available as
      // dictionary/translation content, independent of the UI locale.
      preferences.edit().putString(KEY_APP_LANGUAGE, AppLanguage.ENGLISH.name).apply()
      val locale = Locale.forLanguageTag(AppLanguage.ENGLISH.languageTag)
      Locale.setDefault(locale)
      val configuration = Configuration(base.resources.configuration).apply {
        setLocale(locale)
        setLayoutDirection(locale)
      }
      return base.createConfigurationContext(configuration)
    }
  }
}
