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

    assertEquals(20_000, words.size)
    assertEquals(0, skipped)
    assertEquals(20_000, words.map { it.word }.toSet().size)
    assertTrue(words.all { it.source == "ecdict" })
    assertFalse(
      words.any {
        it.translation.contains("<X>", ignoreCase = true) ||
          it.translation.contains("<DDX>", ignoreCase = true) ||
          it.translation.contains('\uFFFD')
      },
    )

    val expected =
      mapOf(
        "ecdict.zk" to 1_600,
        "ecdict.gk" to 3_674,
        "ecdict.cet4" to 3_846,
        "ecdict.cet6" to 5_406,
        "ecdict.ky" to 4_789,
        "ecdict.toefl" to 6_970,
        "ecdict.ielts" to 5_038,
        "ecdict.gre" to 7_504,
      )
    expected.forEach { (bookId, count) ->
      assertEquals(count, words.count { bookId in WordBookCatalog.bookIdsFor(it) })
    }
  }
}
