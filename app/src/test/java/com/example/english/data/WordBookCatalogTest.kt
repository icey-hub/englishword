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
  fun cet6AndPostgraduateTagsJoinTheirUnionBookWithoutDuplicates() {
    val cet6Only =
      WordBookCatalog.bookIdsFor(
        WordEntry("cet6", "六级", tag = "cet6", source = "ecdict"),
      )
    val postgraduateOnly =
      WordBookCatalog.bookIdsFor(
        WordEntry("postgraduate", "考研", tag = "ky", source = "ecdict"),
      )
    val shared =
      WordBookCatalog.bookIdsFor(
        WordEntry("shared", "共有", tag = "cet6 ky cet6", source = "ecdict"),
      )

    assertTrue(WordBookCatalog.CET6_POSTGRADUATE_ID in cet6Only)
    assertTrue(WordBookCatalog.CET6_POSTGRADUATE_ID in postgraduateOnly)
    assertEquals(1, shared.count { it == WordBookCatalog.CET6_POSTGRADUATE_ID })
    assertTrue(WordBookCatalog.CET6_ID in shared)
    assertTrue(WordBookCatalog.POSTGRADUATE_ID in shared)
  }

  @Test
  fun targetExamBooksAreProminentAndDescribeTheExpandedAsset() {
    assertEquals(
      listOf(
        WordBookCatalog.CET6_POSTGRADUATE_ID,
        WordBookCatalog.CET6_ID,
        WordBookCatalog.POSTGRADUATE_ID,
      ),
      WordBookCatalog.builtins.take(3).map { it.id },
    )
    assertTrue(WordBookCatalog.builtins.first { it.id == WordBookCatalog.CORE_ID }.descriptionEn.contains("40,000"))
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
