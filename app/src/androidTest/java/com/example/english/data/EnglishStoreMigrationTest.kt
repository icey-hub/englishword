package com.codex.english.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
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

    assertEquals(2, db.version)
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

  private fun android.database.sqlite.SQLiteDatabase.count(table: String): Int =
    rawQuery("SELECT COUNT(*) FROM $table", null).use { cursor ->
      cursor.moveToFirst()
      cursor.getInt(0)
    }
}
