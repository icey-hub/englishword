package com.codex.english.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WordBookAssetContractTest {
  private val context: Context = ApplicationProvider.getApplicationContext()

  @Test
  fun bundledAsset_hasExpectedRowsAndKnownTags() {
    val content =
      InstrumentationRegistry.getInstrumentation().targetContext.assets.open("ecdict_core.csv")
        .bufferedReader(Charsets.UTF_8).use { it.readText() }
    val (words, skipped) = WordImporter.parse("ecdict_core.csv", content, source = "ecdict")

    assertEquals(40_000, words.size)
    assertEquals(0, skipped)
    assertEquals(40_000, words.map { it.word }.toSet().size)
    assertTrue(words.all { it.source == "ecdict" })
    assertTrue(words.all { Regex("^[a-z][a-z'.-]{0,39}$").matches(it.word) })
    assertTrue(words.all { it.translation.isNotBlank() })
    assertTrue(words.count { it.definition.isNotBlank() } >= 39_800)
    assertTrue(words.count { it.phonetic.isNotBlank() } >= 39_000)
    assertFalse(
      words.any {
        it.translation.contains("<X>", ignoreCase = true) ||
          it.translation.contains("<DDX>", ignoreCase = true) ||
          it.translation.contains('\uFFFD')
      },
    )

    val expected =
      mapOf(
        "ecdict.zk" to 1_602,
        "ecdict.gk" to 3_677,
        "ecdict.cet4" to 3_849,
        WordBookCatalog.CET6_ID to 5_407,
        WordBookCatalog.POSTGRADUATE_ID to 4_801,
        WordBookCatalog.CET6_POSTGRADUATE_ID to 6_096,
        "ecdict.toefl" to 6_970,
        "ecdict.ielts" to 5_038,
        "ecdict.gre" to 7_504,
      )
    expected.forEach { (bookId, count) ->
      assertEquals(count, words.count { bookId in WordBookCatalog.bookIdsFor(it) })
    }

    val cet6 = words.filter { WordBookCatalog.CET6_ID in WordBookCatalog.bookIdsFor(it) }.mapTo(mutableSetOf()) { it.word }
    val postgraduate = words.filter { WordBookCatalog.POSTGRADUATE_ID in WordBookCatalog.bookIdsFor(it) }.mapTo(mutableSetOf()) { it.word }
    assertEquals(4_112, cet6.intersect(postgraduate).size)
    assertEquals(6_096, cet6.union(postgraduate).size)

    val requiredTargetEntries =
      setOf(
        "i.e.",
        "apologise",
        "genealogist",
        "goodby",
        "innovate",
        "overpass",
        "passerby",
        "retrospection",
        "rigour",
        "stereotyped",
        "sufficiency",
        "temperamental",
        "thriftless",
      )
    assertTrue(requiredTargetEntries.all { it in words.mapTo(mutableSetOf()) { word -> word.word } })
  }
}
