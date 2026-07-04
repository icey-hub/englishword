package com.codex.english.data

import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertTrue
import org.junit.Test

class WordImporterTest {
  @Test
  fun parseCsv_importsHeaderFields() {
    val csv =
      """
        word,translation,phonetic,definition,pos,tag,example
        derive,得到；源于,/dɪˈraɪv/,to get something from a source,vt. & vi.,cet6,We derive comfort from music.
      """.trimIndent()

    val (words, skipped) = WordImporter.parse("words.csv", csv)

    assertEquals(0, skipped)
    assertEquals(1, words.size)
    assertEquals("derive", words.first().word)
    assertEquals("得到；源于", words.first().translation)
    assertEquals("import", words.first().source)
  }

  @Test
  fun parseTxt_acceptsWordTranslationLines() {
    val (words, skipped) = WordImporter.parse("words.txt", "merge 合并；融合\ninvalid")

    assertEquals(0, skipped)
    assertEquals(1, words.size)
    assertEquals("merge", words.first().word)
  }

  @Test
  fun parseJson_skipsMissingTranslations() {
    val (words, skipped) =
      WordImporter.parse(
        "words.json",
        """[{"word":"eventually","translation":"最终"},{"word":"blank"}]""",
      )

    assertEquals(1, words.size)
    assertTrue(skipped >= 1)
  }

  @Test
  fun parseCsv_acceptsQuotedMultilineFields() {
    val csv =
      "word,translation,definition,example\n" +
        "complex,\"复杂的；合成的\",\"having many connected parts\nnot simple\",\"This is a \"\"complex\"\" example.\""

    val (words, skipped) = WordImporter.parse("ecdict.csv", csv)

    assertEquals(0, skipped)
    assertEquals(1, words.size)
    assertEquals("complex", words.first().word)
    assertTrue(words.first().definition.contains("not simple"))
    assertEquals("This is a \"complex\" example.", words.first().example)
  }
}
