package com.codex.english.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class EnglishStore internal constructor(context: Context, databaseName: String = "english.db") :
  SQLiteOpenHelper(context, databaseName, null, DATABASE_VERSION) {
  private val versionSignal = MutableStateFlow(0)
  val changes: StateFlow<Int> = versionSignal

  override fun onCreate(db: SQLiteDatabase) {
    db.execSQL(
      """
        CREATE TABLE words (
          word TEXT PRIMARY KEY NOT NULL,
          translation TEXT NOT NULL,
          phonetic TEXT NOT NULL DEFAULT '',
          definition TEXT NOT NULL DEFAULT '',
          pos TEXT NOT NULL DEFAULT '',
          tag TEXT NOT NULL DEFAULT '',
          example TEXT NOT NULL DEFAULT '',
          source TEXT NOT NULL DEFAULT 'builtin'
        )
      """.trimIndent(),
    )
    db.execSQL(
      """
        CREATE TABLE study_records (
          word TEXT PRIMARY KEY NOT NULL,
          status TEXT NOT NULL,
          stage INTEGER NOT NULL DEFAULT 0,
          reviewDate TEXT NOT NULL,
          addedAt INTEGER NOT NULL,
          updatedAt INTEGER NOT NULL
        )
      """.trimIndent(),
    )
    db.execSQL(
      """
        CREATE TABLE search_history (
          query TEXT PRIMARY KEY NOT NULL,
          timestamp INTEGER NOT NULL
        )
      """.trimIndent(),
    )
    createIndexes(db)
  }

  override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
    if (oldVersion < 2) createIndexes(db)
  }

  private fun createIndexes(db: SQLiteDatabase) {
    db.execSQL("CREATE INDEX IF NOT EXISTS index_words_tag ON words(tag)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_study_status_review ON study_records(status, reviewDate)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_history_timestamp ON search_history(timestamp DESC)")
  }

  fun seedIfEmpty(words: List<WordEntry>) {
    if (countWords() == 0) {
      upsertWords(words)
    }
  }

  fun upsertWords(words: List<WordEntry>) {
    writableDatabase.transaction {
      words.forEach { word ->
        insertWithOnConflict("words", null, word.toValues(), SQLiteDatabase.CONFLICT_REPLACE)
      }
    }
    notifyChange()
  }

  fun upsertStudy(record: StudyRecord) {
    writableDatabase.insertWithOnConflict("study_records", null, record.toValues(), SQLiteDatabase.CONFLICT_REPLACE)
    notifyChange()
  }

  fun upsertHistory(history: SearchHistory) {
    writableDatabase.insertWithOnConflict("search_history", null, history.toValues(), SQLiteDatabase.CONFLICT_REPLACE)
    notifyChange()
  }

  fun clearHistory() {
    writableDatabase.delete("search_history", null, null)
    notifyChange()
  }

  fun countWords(): Int = readableDatabase.scalarInt("SELECT COUNT(*) FROM words")

  fun countByStatus(status: StudyStatus): Int =
    readableDatabase.scalarInt("SELECT COUNT(*) FROM study_records WHERE status = ?", arrayOf(status.name))

  fun countTracked(): Int = readableDatabase.scalarInt("SELECT COUNT(*) FROM study_records")

  fun countDue(date: String): Int =
    readableDatabase.scalarInt(
      "SELECT COUNT(*) FROM study_records WHERE reviewDate <= ? AND status != ?",
      arrayOf(date, StudyStatus.IGNORED.name),
    )

  fun exactWord(word: String): WordWithStudy? =
    readableDatabase
      .rawQuery(SELECT_WORD_JOIN + " WHERE words.word = ?", arrayOf(word))
      .use { cursor -> if (cursor.moveToFirst()) cursor.toWordWithStudy() else null }

  fun search(query: String, plain: String, prefix: String, limit: Int): List<WordWithStudy> =
    readableDatabase
      .rawQuery(
        SELECT_WORD_JOIN +
          """
            WHERE words.word LIKE ? OR words.translation LIKE ? OR words.definition LIKE ?
            ORDER BY
              CASE WHEN words.word = ? THEN 0 WHEN words.word LIKE ? THEN 1 ELSE 2 END,
              length(words.word),
              words.word
            LIMIT ?
          """.trimIndent(),
        arrayOf(query, query, query, plain, prefix, limit.toString()),
      )
      .useWords()

  fun notebook(filter: String, newestFirst: Boolean): List<WordWithStudy> {
    val where =
      if (filter.isBlank()) {
        "WHERE study_records.status != ?"
      } else {
        "WHERE study_records.status != ? AND (words.word LIKE ? OR words.translation LIKE ? OR words.definition LIKE ?)"
      }
    val args =
      if (filter.isBlank()) arrayOf(StudyStatus.IGNORED.name) else arrayOf(StudyStatus.IGNORED.name, filter, filter, filter)
    return readableDatabase
      .rawQuery(
        SELECT_WORD_JOIN +
          """
            $where
            ORDER BY ${if (newestFirst) "study_records.addedAt DESC" else "words.word ASC"}
          """.trimIndent(),
        args,
      )
      .useWords()
  }

  fun nextNewWords(limit: Int, orderMode: StudyOrderMode): List<WordWithStudy> {
    val orderBy =
      when (orderMode) {
        StudyOrderMode.SEQUENTIAL ->
          """
            CASE WHEN words.tag LIKE '%cet4%' THEN 0 WHEN words.tag LIKE '%cet6%' THEN 1 ELSE 2 END,
            words.word
          """.trimIndent()
        StudyOrderMode.RANDOM -> "RANDOM()"
      }
    return readableDatabase
      .rawQuery(
        SELECT_WORD_JOIN +
          """
            WHERE study_records.word IS NULL
            ORDER BY $orderBy
            LIMIT ?
          """.trimIndent(),
        arrayOf(limit.toString()),
      )
      .useWords()
  }

  fun dueWords(date: String, limit: Int): List<WordWithStudy> =
    readableDatabase
      .rawQuery(
        SELECT_WORD_JOIN +
          """
            WHERE study_records.reviewDate <= ? AND study_records.status != ?
            ORDER BY study_records.reviewDate ASC, study_records.updatedAt ASC
            LIMIT ?
          """.trimIndent(),
        arrayOf(date, StudyStatus.IGNORED.name, limit.toString()),
      )
      .useWords()

  fun history(limit: Int): List<String> =
    readableDatabase
      .rawQuery("SELECT query FROM search_history ORDER BY timestamp DESC LIMIT ?", arrayOf(limit.toString()))
      .use { cursor ->
        buildList {
          while (cursor.moveToNext()) add(cursor.getString(0))
        }
      }

  private fun notifyChange() {
    versionSignal.value += 1
  }

  private fun WordEntry.toValues() =
    ContentValues().apply {
      put("word", word)
      put("translation", translation)
      put("phonetic", phonetic)
      put("definition", definition)
      put("pos", pos)
      put("tag", tag)
      put("example", example)
      put("source", source)
    }

  private fun StudyRecord.toValues() =
    ContentValues().apply {
      put("word", word)
      put("status", status.name)
      put("stage", stage)
      put("reviewDate", reviewDate)
      put("addedAt", addedAt)
      put("updatedAt", updatedAt)
    }

  private fun SearchHistory.toValues() =
    ContentValues().apply {
      put("query", query)
      put("timestamp", timestamp)
    }

  private fun SQLiteDatabase.scalarInt(sql: String, args: Array<String> = emptyArray()): Int =
    rawQuery(sql, args).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }

  private inline fun SQLiteDatabase.transaction(block: SQLiteDatabase.() -> Unit) {
    beginTransaction()
    try {
      block()
      setTransactionSuccessful()
    } finally {
      endTransaction()
    }
  }

  private fun Cursor.useWords(): List<WordWithStudy> =
    use { cursor ->
      buildList {
        while (cursor.moveToNext()) add(cursor.toWordWithStudy())
      }
    }

  private fun Cursor.toWordWithStudy(): WordWithStudy =
    WordWithStudy(
      word = getString(getColumnIndexOrThrow("word")),
      translation = getString(getColumnIndexOrThrow("translation")),
      phonetic = getString(getColumnIndexOrThrow("phonetic")),
      definition = getString(getColumnIndexOrThrow("definition")),
      pos = getString(getColumnIndexOrThrow("pos")),
      tag = getString(getColumnIndexOrThrow("tag")),
      example = getString(getColumnIndexOrThrow("example")),
      source = getString(getColumnIndexOrThrow("source")),
      status = nullableString("status")?.let(StudyStatus::valueOf),
      stage = nullableInt("stage"),
      reviewDate = nullableString("reviewDate"),
      addedAt = nullableLong("addedAt"),
    )

  private fun Cursor.nullableString(column: String): String? {
    val index = getColumnIndex(column)
    return if (index >= 0 && !isNull(index)) getString(index) else null
  }

  private fun Cursor.nullableInt(column: String): Int? {
    val index = getColumnIndex(column)
    return if (index >= 0 && !isNull(index)) getInt(index) else null
  }

  private fun Cursor.nullableLong(column: String): Long? {
    val index = getColumnIndex(column)
    return if (index >= 0 && !isNull(index)) getLong(index) else null
  }

  companion object {
    private const val DATABASE_VERSION = 2
    private const val SELECT_WORD_JOIN =
      """
        SELECT words.word, words.translation, words.phonetic, words.definition, words.pos, words.tag, words.example, words.source,
               study_records.status, study_records.stage, study_records.reviewDate, study_records.addedAt
        FROM words
        LEFT JOIN study_records ON words.word = study_records.word
      """

    @Volatile private var instance: EnglishStore? = null

    fun get(context: Context): EnglishStore =
      instance
        ?: synchronized(this) {
          instance ?: EnglishStore(context.applicationContext).also { instance = it }
        }
  }
}
