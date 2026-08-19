package com.codex.english.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EnglishRepositoryTranslationTest {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private val databaseName = "english_translation_test.db"
  private lateinit var store: EnglishStore
  private lateinit var repository: EnglishRepository

  @Before
  fun setUp() = runBlocking {
    context.deleteDatabase(databaseName)
    store = EnglishStore(context, databaseName)
    repository = EnglishRepository(store)
    repository.initialize()
  }

  @After
  fun tearDown() {
    store.close()
    context.deleteDatabase(databaseName)
  }

  @Test
  fun translatesEnglishLookupToChinese() = runBlocking {
    val output =
      repository.translateOffline(
        "derive",
        TranslationLanguage.ENGLISH,
        TranslationLanguage.SIMPLIFIED_CHINESE,
      )

    assertTrue(output.contains("derive"))
    assertTrue(output.contains("得到"))
  }

  @Test
  fun translatesChineseMeaningToEnglishEntry() = runBlocking {
    val output =
      repository.translateOffline(
        "得到",
        TranslationLanguage.SIMPLIFIED_CHINESE,
        TranslationLanguage.ENGLISH,
      )

    assertTrue(output.contains("derive"))
  }

  @Test
  fun missingChineseLookupReturnsAChineseMessage() = runBlocking {
    val output =
      repository.translateOffline(
        "火星企鹅",
        TranslationLanguage.SIMPLIFIED_CHINESE,
        TranslationLanguage.ENGLISH,
      )

    assertTrue(output.startsWith("离线词库中没有找到"))
    assertFalse(output.contains("No matching English entry"))
  }

  @Test
  fun sameSourceAndTargetReturnsOriginalText() = runBlocking {
    val output =
      repository.translateOffline(
        "keep this",
        TranslationLanguage.ENGLISH,
        TranslationLanguage.ENGLISH,
      )

    assertEquals("keep this", output)
  }

  @Test
  fun sparseImportDoesNotEraseExistingRichFields() {
    store.upsertWords(
      listOf(
        WordEntry(
          word = "preserve",
          translation = "保留",
          phonetic = "/prɪˈzɜːrv/",
          definition = "to keep something",
          pos = "v.",
          tag = "cet4",
          example = "Preserve the useful context.",
          source = "curated",
        ),
      ),
    )
    store.ensureWordBook(WordBook("user.sparse", "稀疏导入", "Sparse import", isBuiltin = false))
    store.upsertWords(listOf(WordEntry(word = "preserve", translation = "保存", source = "import")), "user.sparse")

    val restored = store.exactWord("preserve")
    assertEquals("/prɪˈzɜːrv/", restored?.phonetic)
    assertEquals("to keep something", restored?.definition)
    assertEquals("v.", restored?.pos)
    assertEquals("Preserve the useful context.", restored?.example)
    assertEquals("curated", restored?.source)
  }
}
