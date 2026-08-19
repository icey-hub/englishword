package com.codex.english.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WordBookStoreTest {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private val databaseName = "english_word_book_store_test.db"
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
  fun selectedWordBookFiltersSearchAndStudyQueue() {
    store.upsertWords(
      listOf(
        word("cet-shared", tag = "cet4"),
        word("gre-shared", tag = "gre"),
        word("dual-shared", tag = "cet4 gre"),
      ),
    )

    assertEquals(
      setOf("cet-shared", "dual-shared"),
      store.search("%shared%", "shared", "shared%", 30, "ecdict.cet4").words(),
    )
    assertEquals(
      setOf("dual-shared", "gre-shared"),
      store.search("%shared%", "shared", "shared%", 30, "ecdict.gre").words(),
    )
    assertEquals(
      listOf("cet-shared", "dual-shared"),
      store.nextNewWords(30, StudyOrderMode.SEQUENTIAL, "ecdict.cet4").map { it.word },
    )
  }

  @Test
  fun wordBookCountsReflectMembershipWithoutDoubleCountingWords() {
    store.upsertWords(
      listOf(
        word("cet-only", tag = "cet4"),
        word("gre-only", tag = "gre"),
        word("dual-tagged", tag = "cet4 gre"),
        word("core-only"),
      ),
    )
    store.ensureWordBook(userBook("user.counts", "Counts"))
    store.upsertWords(
      listOf(
        WordEntry(word = "import-only", translation = "import-only", source = "import"),
        WordEntry(word = "dual-tagged", translation = "updated", source = "import"),
      ),
      "user.counts",
    )

    assertEquals(5, store.countWords(WordBookCatalog.ALL_ID))
    assertEquals(4, store.countWords(WordBookCatalog.CORE_ID))
    assertEquals(2, store.countWords("ecdict.cet4"))
    assertEquals(2, store.countWords("ecdict.gre"))
    assertEquals(2, store.countWords("user.counts"))

    val displayedCounts = store.wordBooks().associate { it.id to it.wordCount }
    assertEquals(5, displayedCounts.getValue(WordBookCatalog.ALL_ID))
    assertEquals(4, displayedCounts.getValue(WordBookCatalog.CORE_ID))
    assertEquals(2, displayedCounts.getValue("ecdict.cet4"))
    assertEquals(2, displayedCounts.getValue("ecdict.gre"))
    assertEquals(2, displayedCounts.getValue("user.counts"))
    assertEquals(
      WordBookCatalog.builtins.map { it.id },
      store.wordBooks().filter { it.isBuiltin }.map { it.id },
    )
  }

  @Test
  fun combinedTargetBookIsTheDeduplicatedCet6AndPostgraduateUnion() {
    store.upsertWords(
      listOf(
        word("cet6-only", tag = "cet6"),
        word("postgraduate-only", tag = "ky"),
        word("target-shared", tag = "cet6 ky"),
        word("unrelated", tag = "gre"),
      ),
    )

    assertEquals(2, store.countWords(WordBookCatalog.CET6_ID))
    assertEquals(2, store.countWords(WordBookCatalog.POSTGRADUATE_ID))
    assertEquals(3, store.countWords(WordBookCatalog.CET6_POSTGRADUATE_ID))
    assertEquals(
      setOf("cet6-only", "postgraduate-only", "target-shared"),
      store.search("%-%", "-", "-%", 30, WordBookCatalog.CET6_POSTGRADUATE_ID).words(),
    )
  }

  @Test
  fun userWordBooksRemainIsolatedFromEachOtherAndBuiltinBooks() {
    store.ensureWordBook(userBook("user.alpha", "Alpha"))
    store.ensureWordBook(userBook("user.beta", "Beta"))
    store.upsertWords(
      listOf(
        WordEntry(word = "alpha-only", translation = "alpha", tag = "cet4", source = "import"),
        WordEntry(word = "shared-import", translation = "shared", source = "import"),
      ),
      "user.alpha",
    )
    store.upsertWords(
      listOf(
        WordEntry(word = "beta-only", translation = "beta", tag = "gre", source = "import"),
        WordEntry(word = "shared-import", translation = "shared", source = "import"),
      ),
      "user.beta",
    )

    assertEquals(
      setOf("alpha-only"),
      store.search("%only%", "only", "only%", 30, "user.alpha").words(),
    )
    assertEquals(
      setOf("beta-only"),
      store.search("%only%", "only", "only%", 30, "user.beta").words(),
    )
    assertEquals(2, store.countWords("user.alpha"))
    assertEquals(2, store.countWords("user.beta"))
    assertEquals(3, store.countWords(WordBookCatalog.ALL_ID))
    assertEquals(0, store.countWords(WordBookCatalog.CORE_ID))
    assertEquals(0, store.countWords("ecdict.cet4"))
    assertEquals(0, store.countWords("ecdict.gre"))
  }

  @Test
  fun searchTreatsPercentAsLiteralText() = runBlocking {
    assertLiteralSearch(
      query = "%",
      literalWord = "literal-percent",
      literalTranslation = "discount 50% today",
      controlWord = "control-percent",
      controlTranslation = "discount 50x today",
    )
  }

  @Test
  fun searchTreatsUnderscoreAsLiteralText() = runBlocking {
    assertLiteralSearch(
      query = "_",
      literalWord = "literal-underscore",
      literalTranslation = "snake_case",
      controlWord = "control-underscore",
      controlTranslation = "snakeXcase",
    )
  }

  @Test
  fun searchTreatsBackslashAsLiteralText() = runBlocking {
    assertLiteralSearch(
      query = "\\",
      literalWord = "literal-backslash",
      literalTranslation = "folder\\child",
      controlWord = "control-backslash",
      controlTranslation = "folderXchild",
    )
  }

  @Test
  fun searchOrdersExactWordThenExactTranslationThenPrefixThenContains() = runBlocking {
    store.upsertWords(
      listOf(
        word("copycat"),
        word("catalog"),
        word("feline", translation = "cat"),
        word("cat"),
      ),
    )

    assertEquals(
      listOf("cat", "feline", "catalog", "copycat"),
      repository.searchOnce("cat").map { it.word },
    )
  }

  @Test
  fun bundledSyncIsIdempotentAndPreservesUserMembership() {
    store.ensureWordBook(userBook("user.keep", "Keep"))
    store.upsertWords(
      listOf(WordEntry(word = "overlap", translation = "用户释义", source = "import")),
      "user.keep",
    )
    val bundled =
      listOf(
        word("overlap", translation = "内置释义", tag = "cet4"),
        word("bundled-only", tag = "gre"),
      )

    store.syncBundledWords(bundled)
    store.syncBundledWords(bundled)

    assertEquals(2, store.countWords(WordBookCatalog.ALL_ID))
    assertEquals(2, store.countWords(WordBookCatalog.CORE_ID))
    assertEquals(1, store.countWords("ecdict.cet4"))
    assertEquals(1, store.countWords("ecdict.gre"))
    assertEquals(1, store.countWords("user.keep"))
  }

  @Test
  fun dueReviewsRemainInQueueWhenSwitchingWordBooks() = runBlocking {
    store.upsertWords(
      listOf(
        word("cet-new", tag = "cet4"),
        word("gre-due", tag = "gre"),
      ),
    )
    store.upsertStudy(
      StudyRecord(
        word = "gre-due",
        status = StudyStatus.LEARNING,
        reviewDate = "2000-01-01",
        updatedAt = 1,
      ),
    )

    assertEquals(
      listOf("gre-due", "cet-new"),
      repository.nextStudyQueue(2, StudyOrderMode.SEQUENTIAL, "ecdict.cet4").map { it.word },
    )
  }

  @Test
  fun userImportCannotReclassifyAnOfficialWord() {
    store.upsertWords(listOf(word("official", translation = "官方", tag = "cet4")))
    store.ensureWordBook(userBook("user.overlap", "Overlap"))

    store.upsertWords(
      listOf(
        WordEntry(
          word = "official",
          translation = "用户释义",
          tag = "gre",
          source = "import",
        ),
      ),
      "user.overlap",
    )

    val merged = store.exactWord("official")
    assertEquals("用户释义", merged?.translation)
    assertEquals("cet4", merged?.tag)
    assertEquals("ecdict", merged?.source)
    assertEquals(1, store.countWords("ecdict.cet4"))
    assertEquals(0, store.countWords("ecdict.gre"))
    assertEquals(1, store.countWords("user.overlap"))
  }

  private fun word(word: String, translation: String = word, tag: String = ""): WordEntry =
    WordEntry(word = word, translation = translation, tag = tag, source = "ecdict")

  private fun userBook(id: String, name: String): WordBook =
    WordBook(id = id, nameZh = name, nameEn = name, isBuiltin = false)

  private suspend fun assertLiteralSearch(
    query: String,
    literalWord: String,
    literalTranslation: String,
    controlWord: String,
    controlTranslation: String,
  ) {
    store.upsertWords(
      listOf(
        word(literalWord, translation = literalTranslation),
        word(controlWord, translation = controlTranslation),
      ),
    )

    assertEquals(listOf(literalWord), repository.searchOnce(query).map { it.word })
  }

  private fun List<WordWithStudy>.words(): Set<String> = mapTo(linkedSetOf()) { it.word }
}
