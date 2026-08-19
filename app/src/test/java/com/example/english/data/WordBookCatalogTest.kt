package com.codex.english.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordBookCatalogTest {
  @Test
  fun gkBookUsesTheRealEcdictGaokaoMeaning() {
    val book = WordBookCatalog.builtins.first { it.id == "ecdict.gk" }

    assertEquals("高考", book.nameZh)
    assertEquals("Gaokao", book.nameEn)
    assertFalse(book.nameZh.contains("高频"))
  }

  @Test
  fun tagsAreMatchedAsExactTokens() {
    val books =
      WordBookCatalog.bookIdsFor(
        WordEntry("tagged", "标签", tag = "cet40 cet4 grex", source = "ecdict"),
      )

    assertTrue("ecdict.cet4" in books)
    assertFalse("ecdict.gre" in books)
  }

  @Test
  fun userImportsNeverJoinOfficialBooksFromTags() {
    val books =
      WordBookCatalog.bookIdsFor(
        WordEntry("private", "用户", tag = "cet4 gre", source = "import"),
      )

    assertEquals(setOf(WordBookCatalog.ALL_ID), books)
  }
}
