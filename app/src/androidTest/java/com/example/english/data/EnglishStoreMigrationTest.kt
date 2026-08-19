package com.codex.english.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EnglishStoreMigrationTest {
  private val context: Context = ApplicationProvider.getApplicationContext()
  private val databaseName = "english_migration_test.db"
  private val databaseFile: File
    get() = context.getDatabasePath(databaseName)

  @After
  fun cleanUp() {
    context.deleteDatabase(databaseName)
  }

  @Test
  fun upgradeFromV1_preservesRowsAndCreatesIndexes() {
    context.deleteDatabase(databaseName)
    databaseFile.parentFile?.mkdirs()
    val v1 = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(databaseFile, null)
    v1.execSQL("CREATE TABLE words (word TEXT PRIMARY KEY NOT NULL, translation TEXT NOT NULL, phonetic TEXT NOT NULL DEFAULT '', definition TEXT NOT NULL DEFAULT '', pos TEXT NOT NULL DEFAULT '', tag TEXT NOT NULL DEFAULT '', example TEXT NOT NULL DEFAULT '', source TEXT NOT NULL DEFAULT 'builtin')")
    v1.execSQL("CREATE TABLE study_records (word TEXT PRIMARY KEY NOT NULL, status TEXT NOT NULL, stage INTEGER NOT NULL DEFAULT 0, reviewDate TEXT NOT NULL, addedAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
    v1.execSQL("CREATE TABLE search_history (query TEXT PRIMARY KEY NOT NULL, timestamp INTEGER NOT NULL)")
    v1.execSQL("INSERT INTO words(word, translation) VALUES('sentinel', '哨兵')")
    v1.execSQL("INSERT INTO study_records(word, status, reviewDate, addedAt, updatedAt) VALUES('sentinel', 'LEARNING', '2026-08-19', 1, 1)")
    v1.execSQL("INSERT INTO search_history(query, timestamp) VALUES('sentinel', 1)")
    v1.version = 1
    v1.close()

    val upgraded = EnglishStore(context, databaseName)
    val db = upgraded.writableDatabase

    assertEquals(5, db.version)
    assertEquals(1, db.count("words"))
    assertEquals(1, db.count("study_records"))
    assertEquals(1, db.count("search_history"))
    val indexes = db.rawQuery("SELECT name FROM sqlite_master WHERE type='index'", null).use { cursor ->
      buildSet {
        while (cursor.moveToNext()) add(cursor.getString(0))
      }
    }
    assertTrue("index_words_tag" in indexes)
    assertTrue("index_study_status_review" in indexes)
    assertTrue("index_history_timestamp" in indexes)
    upgraded.close()
  }

  @Test
  fun upgradeFromV3_createsStudyHistoryAndMigratesLegacyNotebookWithoutLosingProgress() {
    context.deleteDatabase(databaseName)
    databaseFile.parentFile?.mkdirs()
    val v3 = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(databaseFile, null)
    v3.execSQL("CREATE TABLE words (word TEXT PRIMARY KEY NOT NULL, translation TEXT NOT NULL, phonetic TEXT NOT NULL DEFAULT '', definition TEXT NOT NULL DEFAULT '', pos TEXT NOT NULL DEFAULT '', tag TEXT NOT NULL DEFAULT '', example TEXT NOT NULL DEFAULT '', source TEXT NOT NULL DEFAULT 'builtin')")
    v3.execSQL("CREATE TABLE study_records (word TEXT PRIMARY KEY NOT NULL, status TEXT NOT NULL, stage INTEGER NOT NULL DEFAULT 0, reviewDate TEXT NOT NULL, addedAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
    v3.execSQL("CREATE TABLE search_history (query TEXT PRIMARY KEY NOT NULL, timestamp INTEGER NOT NULL)")
    v3.execSQL("CREATE TABLE word_books (id TEXT PRIMARY KEY NOT NULL, nameZh TEXT NOT NULL, nameEn TEXT NOT NULL, descriptionZh TEXT NOT NULL DEFAULT '', descriptionEn TEXT NOT NULL DEFAULT '', source TEXT NOT NULL DEFAULT 'builtin', enabled INTEGER NOT NULL DEFAULT 1, isBuiltin INTEGER NOT NULL DEFAULT 1, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
    v3.execSQL("CREATE TABLE word_book_words (bookId TEXT NOT NULL, word TEXT NOT NULL, PRIMARY KEY (bookId, word))")
    v3.execSQL("INSERT INTO words(word, translation) VALUES('legacy-new', '旧\\r新词')")
    v3.execSQL("INSERT INTO words(word, translation) VALUES('legacy-high', '高阶段')")
    v3.execSQL("INSERT INTO words(word, translation) VALUES('legacy-ignored', '已忽略')")
    v3.execSQL("INSERT INTO study_records(word, status, stage, reviewDate, addedAt, updatedAt) VALUES('legacy-new', 'NEW', -3, '2026-08-19', 11, 21)")
    v3.execSQL("INSERT INTO study_records(word, status, stage, reviewDate, addedAt, updatedAt) VALUES('legacy-high', 'MASTERED', 99, '2026-09-01', 12, 22)")
    v3.execSQL("INSERT INTO study_records(word, status, stage, reviewDate, addedAt, updatedAt) VALUES('legacy-ignored', 'IGNORED', 2, '2026-09-02', 13, 23)")
    v3.version = 3
    v3.close()

    val upgraded = EnglishStore(context, databaseName)
    val db = upgraded.writableDatabase

    assertEquals(5, db.version)
    assertEquals(setOf("study_events", "notebook_words", "app_metadata"), db.tables("study_events", "notebook_words", "app_metadata"))
    assertEquals(0, db.count("study_events"))
    assertEquals(setOf("legacy-new", "legacy-high"), db.textColumn("SELECT word FROM notebook_words", "word"))
    assertFalse("legacy-ignored" in db.textColumn("SELECT word FROM notebook_words", "word"))

    val normalizedNew = upgraded.exactWord("legacy-new")
    assertEquals("旧 新词", normalizedNew?.translation)
    assertEquals(StudyStatus.LEARNING, normalizedNew?.status)
    assertEquals(0, normalizedNew?.stage)
    assertEquals(11L, normalizedNew?.addedAt)
    val normalizedHigh = upgraded.exactWord("legacy-high")
    assertEquals(StudyStatus.MASTERED, normalizedHigh?.status)
    assertEquals(4, normalizedHigh?.stage)
    assertEquals("2026-09-01", normalizedHigh?.reviewDate)
    assertEquals(12L, normalizedHigh?.addedAt)

    val indexes = db.textColumn("SELECT name FROM sqlite_master WHERE type='index'", "name")
    assertTrue("index_study_events_reviewed" in indexes)
    assertTrue("index_study_events_word" in indexes)
    assertTrue("index_notebook_added" in indexes)
    upgraded.close()
  }

  @Test
  fun upgradeFromV2_keepsLegacyImportsOutOfOfficialBooksUntilBundledSync() = runBlocking {
    context.deleteDatabase(databaseName)
    databaseFile.parentFile?.mkdirs()
    val v2 = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(databaseFile, null)
    v2.execSQL("CREATE TABLE words (word TEXT PRIMARY KEY NOT NULL, translation TEXT NOT NULL, phonetic TEXT NOT NULL DEFAULT '', definition TEXT NOT NULL DEFAULT '', pos TEXT NOT NULL DEFAULT '', tag TEXT NOT NULL DEFAULT '', example TEXT NOT NULL DEFAULT '', source TEXT NOT NULL DEFAULT 'builtin')")
    v2.execSQL("CREATE TABLE study_records (word TEXT PRIMARY KEY NOT NULL, status TEXT NOT NULL, stage INTEGER NOT NULL DEFAULT 0, reviewDate TEXT NOT NULL, addedAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
    v2.execSQL("CREATE TABLE search_history (query TEXT PRIMARY KEY NOT NULL, timestamp INTEGER NOT NULL)")
    // Iteration 1 used the same source marker for bundled ECDICT rows and user imports.
    v2.execSQL("INSERT INTO words(word, translation, tag, source) VALUES('legacy-bundled', '旧内置', 'cet4', 'import')")
    v2.execSQL("INSERT INTO words(word, translation, tag, source) VALUES('legacy-user', '用户词条', 'gre', 'import')")
    v2.version = 2
    v2.close()

    val upgraded = EnglishStore(context, databaseName)
    assertEquals(2, upgraded.countWords(WordBookCatalog.ALL_ID))
    assertEquals(0, upgraded.countWords(WordBookCatalog.CORE_ID))
    assertEquals(0, upgraded.countWords("ecdict.gre"))

    EnglishRepository(upgraded).initialize(
      assetDictionary =
        "word,translation,tag\n" +
          "legacy-bundled,新版内置,cet4",
    )

    // A truncated bundled asset must never replace official membership.
    assertEquals(0, upgraded.countWords(WordBookCatalog.CORE_ID))
    assertEquals("旧内置", upgraded.exactWord("legacy-bundled")?.translation)

    upgraded.syncBundledWords(
      listOf(
        WordEntry(
          word = "legacy-bundled",
          translation = "新版内置",
          tag = "cet4",
          source = "ecdict",
        ),
      ),
    )

    assertEquals(2, upgraded.countWords(WordBookCatalog.ALL_ID))
    assertEquals(1, upgraded.countWords(WordBookCatalog.CORE_ID))
    assertEquals(1, upgraded.countWords("ecdict.cet4"))
    assertEquals(0, upgraded.countWords("ecdict.gre"))
    assertEquals("用户词条", upgraded.exactWord("legacy-user")?.translation)
    upgraded.close()
  }

  @Test
  fun upgradeFromV4_addsVersionedDictionaryMetadataWithoutLosingUserData() {
    context.deleteDatabase(databaseName)
    databaseFile.parentFile?.mkdirs()
    val v4 = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(databaseFile, null)
    v4.execSQL("CREATE TABLE words (word TEXT PRIMARY KEY NOT NULL, translation TEXT NOT NULL, phonetic TEXT NOT NULL DEFAULT '', definition TEXT NOT NULL DEFAULT '', pos TEXT NOT NULL DEFAULT '', tag TEXT NOT NULL DEFAULT '', example TEXT NOT NULL DEFAULT '', source TEXT NOT NULL DEFAULT 'builtin')")
    v4.execSQL("CREATE TABLE study_records (word TEXT PRIMARY KEY NOT NULL, status TEXT NOT NULL, stage INTEGER NOT NULL DEFAULT 0, reviewDate TEXT NOT NULL, addedAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
    v4.execSQL("CREATE TABLE search_history (query TEXT PRIMARY KEY NOT NULL, timestamp INTEGER NOT NULL)")
    v4.execSQL("CREATE TABLE word_books (id TEXT PRIMARY KEY NOT NULL, nameZh TEXT NOT NULL, nameEn TEXT NOT NULL, descriptionZh TEXT NOT NULL DEFAULT '', descriptionEn TEXT NOT NULL DEFAULT '', source TEXT NOT NULL DEFAULT 'builtin', enabled INTEGER NOT NULL DEFAULT 1, isBuiltin INTEGER NOT NULL DEFAULT 1, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
    v4.execSQL("CREATE TABLE word_book_words (bookId TEXT NOT NULL, word TEXT NOT NULL, PRIMARY KEY (bookId, word))")
    v4.execSQL("CREATE TABLE study_events (id INTEGER PRIMARY KEY AUTOINCREMENT, word TEXT NOT NULL, grade TEXT NOT NULL, reviewedAt INTEGER NOT NULL, wasNew INTEGER NOT NULL DEFAULT 0, previousStage INTEGER NOT NULL, nextStage INTEGER NOT NULL, nextReviewDate TEXT NOT NULL)")
    v4.execSQL("CREATE TABLE notebook_words (word TEXT PRIMARY KEY NOT NULL, addedAt INTEGER NOT NULL)")
    v4.execSQL("INSERT INTO words(word, translation, tag, source) VALUES('legacy-official', '旧内置', 'cet6', 'ecdict')")
    v4.execSQL("INSERT INTO words(word, translation, source) VALUES('personal-word', '用户词', 'import')")
    v4.execSQL("INSERT INTO study_records(word, status, stage, reviewDate, addedAt, updatedAt) VALUES('personal-word', 'LEARNING', 2, '2026-08-20', 10, 20)")
    v4.execSQL("INSERT INTO search_history(query, timestamp) VALUES('personal-word', 30)")
    v4.execSQL("INSERT INTO notebook_words(word, addedAt) VALUES('personal-word', 40)")
    v4.execSQL("INSERT INTO study_events(word, grade, reviewedAt, wasNew, previousStage, nextStage, nextReviewDate) VALUES('personal-word', 'FAMILIAR', 50, 1, 1, 2, '2026-08-20')")
    v4.execSQL("INSERT INTO word_books(id, nameZh, nameEn, descriptionEn, enabled, isBuiltin, createdAt, updatedAt) VALUES('ecdict.core', '旧核心', 'Old core', '20,000 entries', 0, 1, 1, 1)")
    v4.execSQL("INSERT INTO word_books(id, nameZh, nameEn, source, enabled, isBuiltin, createdAt, updatedAt) VALUES('user.keep', '保留', 'Keep', 'import', 1, 0, 2, 2)")
    v4.execSQL("INSERT INTO word_book_words(bookId, word) VALUES('ecdict.core', 'legacy-official')")
    v4.execSQL("INSERT INTO word_book_words(bookId, word) VALUES('user.keep', 'personal-word')")
    v4.version = 4
    v4.close()

    val upgraded = EnglishStore(context, databaseName)
    val db = upgraded.writableDatabase

    assertEquals(5, db.version)
    assertEquals(setOf("app_metadata"), db.tables("app_metadata"))
    assertEquals(0, upgraded.bundledDictionaryVersion())
    assertEquals("用户词", upgraded.exactWord("personal-word")?.translation)
    assertEquals(StudyStatus.LEARNING, upgraded.exactWord("personal-word")?.status)
    assertTrue(upgraded.isInNotebook("personal-word"))
    assertEquals(listOf("personal-word"), upgraded.history(10))
    assertEquals(1, upgraded.countStudyEvents(0, 100))
    assertEquals(1, upgraded.countWords("user.keep"))
    assertEquals(1, upgraded.countWords(WordBookCatalog.CORE_ID))
    assertEquals(1, upgraded.countWords(WordBookCatalog.CET6_POSTGRADUATE_ID))

    val refreshedCore = upgraded.wordBooks().first { it.id == WordBookCatalog.CORE_ID }
    assertEquals("ECDICT core", refreshedCore.nameEn)
    assertTrue(refreshedCore.descriptionEn.contains("40,000"))
    assertFalse(refreshedCore.enabled)
    upgraded.close()
  }

  private fun android.database.sqlite.SQLiteDatabase.count(table: String): Int =
    rawQuery("SELECT COUNT(*) FROM $table", null).use { cursor ->
      cursor.moveToFirst()
      cursor.getInt(0)
    }

  private fun android.database.sqlite.SQLiteDatabase.tables(vararg names: String): Set<String> =
    textColumn(
      "SELECT name FROM sqlite_master WHERE type='table' AND name IN (${names.joinToString { "?" }})",
      "name",
      names,
    )

  private fun android.database.sqlite.SQLiteDatabase.textColumn(
    sql: String,
    column: String,
    args: Array<out String> = emptyArray(),
  ): Set<String> =
    rawQuery(sql, args.map { it }.toTypedArray()).use { cursor ->
      buildSet {
        val columnIndex = cursor.getColumnIndexOrThrow(column)
        while (cursor.moveToNext()) add(cursor.getString(columnIndex))
      }
    }
}
