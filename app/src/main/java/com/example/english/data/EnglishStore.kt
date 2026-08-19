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
    createWordBookSchema(db)
    seedBuiltinWordBooks(db)
    createIndexes(db)
  }

  override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
    if (oldVersion < 3) {
      createWordBookSchema(db)
      seedBuiltinWordBooks(db)
      rebuildBuiltinLinks(db)
    }
    if (oldVersion < 3) createIndexes(db)
  }

  private fun createWordBookSchema(db: SQLiteDatabase) {
    db.execSQL(
      """
        CREATE TABLE IF NOT EXISTS word_books (
          id TEXT PRIMARY KEY NOT NULL,
          nameZh TEXT NOT NULL,
          nameEn TEXT NOT NULL,
          descriptionZh TEXT NOT NULL DEFAULT '',
          descriptionEn TEXT NOT NULL DEFAULT '',
          source TEXT NOT NULL DEFAULT 'builtin',
          enabled INTEGER NOT NULL DEFAULT 1,
          isBuiltin INTEGER NOT NULL DEFAULT 1,
          createdAt INTEGER NOT NULL,
          updatedAt INTEGER NOT NULL
        )
      """.trimIndent(),
    )
    db.execSQL(
      """
        CREATE TABLE IF NOT EXISTS word_book_words (
          bookId TEXT NOT NULL,
          word TEXT NOT NULL,
          PRIMARY KEY (bookId, word)
        )
      """.trimIndent(),
    )
  }

  private fun seedBuiltinWordBooks(db: SQLiteDatabase) {
    val now = System.currentTimeMillis()
    WordBookCatalog.builtins.forEach { book ->
      db.insertWithOnConflict(
        "word_books",
        null,
        book.toValues(now),
        SQLiteDatabase.CONFLICT_IGNORE,
      )
    }
  }

  private fun rebuildBuiltinLinks(db: SQLiteDatabase) {
    db.delete("word_book_words", null, null)
    db.rawQuery("SELECT word, tag, source FROM words", null).use { cursor ->
      while (cursor.moveToNext()) {
        val entry =
          WordEntry(
            word = cursor.getString(0),
            translation = "",
            tag = cursor.getString(1),
            source = cursor.getString(2),
          )
        WordBookCatalog.bookIdsFor(entry).forEach { bookId ->
          db.insertWithOnConflict(
            "word_book_words",
            null,
            ContentValues().apply {
              put("bookId", bookId)
              put("word", entry.word)
            },
            SQLiteDatabase.CONFLICT_IGNORE,
          )
        }
      }
    }
  }

  private fun createIndexes(db: SQLiteDatabase) {
    db.execSQL("CREATE INDEX IF NOT EXISTS index_words_word ON words(word)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_words_translation ON words(translation)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_words_tag ON words(tag)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_word_book_words_book ON word_book_words(bookId)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_word_book_words_word ON word_book_words(word)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_study_status_review ON study_records(status, reviewDate)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_history_timestamp ON search_history(timestamp DESC)")
  }

  fun seedIfEmpty(words: List<WordEntry>) {
    if (countWords() == 0) {
      upsertWords(words)
    }
  }

  fun upsertWords(words: List<WordEntry>, bookId: String? = null) {
    if (bookId != null && bookId !in WordBookCatalog.builtins.map { it.id }) {
      // Custom import books are created by the repository before the batch is written.
      check(wordBookExists(bookId)) { "Unknown word book: $bookId" }
    }
    writableDatabase.transaction {
      upsertWordsInTransaction(words, bookId)
    }
    notifyChange()
  }

  fun syncBundledWords(words: List<WordEntry>) {
    writableDatabase.transaction {
      delete("word_book_words", "bookId = ? OR bookId LIKE ?", arrayOf(WordBookCatalog.CORE_ID, "ecdict.%"))
      upsertWordsInTransaction(words, null)
    }
    notifyChange()
  }

  private fun SQLiteDatabase.upsertWordsInTransaction(words: List<WordEntry>, bookId: String?) {
    val hasExistingRows = scalarInt("SELECT COUNT(*) FROM words") > 0
    words.forEach { word ->
      val merged = if (hasExistingRows) mergeWord(word) else word
      insertWithOnConflict("words", null, merged.toValues(), SQLiteDatabase.CONFLICT_REPLACE)
      (WordBookCatalog.bookIdsFor(word) + listOfNotNull(bookId)).forEach { targetBookId ->
        insertWithOnConflict(
          "word_book_words",
          null,
          ContentValues().apply {
            put("bookId", targetBookId)
            put("word", word.word)
          },
          SQLiteDatabase.CONFLICT_IGNORE,
        )
      }
    }
  }

  private fun SQLiteDatabase.mergeWord(incoming: WordEntry): WordEntry {
    rawQuery(
      "SELECT translation, phonetic, definition, pos, tag, example, source FROM words WHERE word = ?",
      arrayOf(incoming.word),
    ).use { cursor ->
      if (!cursor.moveToFirst()) return incoming
      val existingSource = cursor.getString(6)
      val officialSource = existingSource == "curated" || existingSource == "ecdict" || existingSource == "builtin"
      return incoming.copy(
        translation = incoming.translation.ifBlank { cursor.getString(0) },
        phonetic = incoming.phonetic.ifBlank { cursor.getString(1) },
        definition = incoming.definition.ifBlank { cursor.getString(2) },
        pos = incoming.pos.ifBlank { cursor.getString(3) },
        tag = if (incoming.source == "import" && officialSource) cursor.getString(4) else incoming.tag.ifBlank { cursor.getString(4) },
        example = incoming.example.ifBlank { cursor.getString(5) },
        source = if (existingSource == "curated" || (incoming.source == "import" && officialSource)) existingSource else incoming.source,
      )
    }
  }

  fun ensureWordBook(book: WordBook) {
    val now = System.currentTimeMillis()
    writableDatabase.insertWithOnConflict("word_books", null, book.toValues(now), SQLiteDatabase.CONFLICT_REPLACE)
    notifyChange()
  }

  fun wordBookExists(bookId: String): Boolean =
    readableDatabase.scalarInt("SELECT COUNT(*) FROM word_books WHERE id = ?", arrayOf(bookId)) > 0

  fun wordBooks(): List<WordBook> =
    readableDatabase
      .rawQuery(
        """
          SELECT word_books.id, word_books.nameZh, word_books.nameEn,
                 word_books.descriptionZh, word_books.descriptionEn,
                 COUNT(word_book_words.word), word_books.enabled, word_books.isBuiltin
          FROM word_books
          LEFT JOIN word_book_words ON word_books.id = word_book_words.bookId
          GROUP BY word_books.id
          ORDER BY CASE word_books.id
                     WHEN 'all' THEN 0
                     WHEN 'ecdict.core' THEN 1
                     WHEN 'ecdict.zk' THEN 2
                     WHEN 'ecdict.gk' THEN 3
                     WHEN 'ecdict.cet4' THEN 4
                     WHEN 'ecdict.cet6' THEN 5
                     WHEN 'ecdict.ky' THEN 6
                     WHEN 'ecdict.toefl' THEN 7
                     WHEN 'ecdict.ielts' THEN 8
                     WHEN 'ecdict.gre' THEN 9
                     ELSE 10
                   END,
                   word_books.nameZh COLLATE NOCASE
        """.trimIndent(),
        null,
      )
      .use { cursor ->
        buildList {
          while (cursor.moveToNext()) {
            add(
              WordBook(
                id = cursor.getString(0),
                nameZh = cursor.getString(1),
                nameEn = cursor.getString(2),
                descriptionZh = cursor.getString(3),
                descriptionEn = cursor.getString(4),
                wordCount = cursor.getInt(5),
                enabled = cursor.getInt(6) != 0,
                isBuiltin = cursor.getInt(7) != 0,
              ),
            )
          }
        }
      }

  fun setWordBookEnabled(bookId: String, enabled: Boolean) {
    writableDatabase.update("word_books", ContentValues().apply { put("enabled", if (enabled) 1 else 0) }, "id = ?", arrayOf(bookId))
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

  fun countWords(bookId: String = WordBookCatalog.ALL_ID): Int =
    readableDatabase.scalarInt("SELECT COUNT(*) FROM word_book_words WHERE bookId = ?", arrayOf(bookId))

  fun countByStatus(status: StudyStatus, bookId: String = WordBookCatalog.ALL_ID): Int =
    readableDatabase.scalarInt(
      "SELECT COUNT(*) FROM study_records JOIN word_book_words ON study_records.word = word_book_words.word WHERE study_records.status = ? AND word_book_words.bookId = ?",
      arrayOf(status.name, bookId),
    )

  fun countTracked(bookId: String = WordBookCatalog.ALL_ID): Int =
    readableDatabase.scalarInt(
      "SELECT COUNT(*) FROM study_records JOIN word_book_words ON study_records.word = word_book_words.word WHERE word_book_words.bookId = ?",
      arrayOf(bookId),
    )

  fun countDue(date: String, bookId: String = WordBookCatalog.ALL_ID): Int =
    readableDatabase.scalarInt(
      "SELECT COUNT(*) FROM study_records JOIN word_book_words ON study_records.word = word_book_words.word WHERE reviewDate <= ? AND status != ? AND word_book_words.bookId = ?",
      arrayOf(date, StudyStatus.IGNORED.name, bookId),
    )

  fun exactWord(word: String): WordWithStudy? =
    readableDatabase
      .rawQuery(SELECT_WORD_JOIN + " WHERE words.word = ?", arrayOf(word))
      .use { cursor -> if (cursor.moveToFirst()) cursor.toWordWithStudy() else null }

  fun search(query: String, plain: String, prefix: String, limit: Int, bookId: String = WordBookCatalog.ALL_ID): List<WordWithStudy> =
    readableDatabase
      .rawQuery(
        SELECT_WORD_JOIN_FOR_BOOK +
          """
            WHERE words.word LIKE ? ESCAPE '\' OR words.translation LIKE ? ESCAPE '\' OR words.definition LIKE ? ESCAPE '\'
            ORDER BY
              CASE
                WHEN words.word = ? THEN 0
                WHEN words.translation = ? THEN 1
                WHEN words.word LIKE ? ESCAPE '\' THEN 2
                WHEN words.word LIKE ? ESCAPE '\' THEN 3
                WHEN words.translation LIKE ? ESCAPE '\' THEN 4
                WHEN words.definition LIKE ? ESCAPE '\' THEN 5
                ELSE 6
              END,
              length(words.word),
              words.word
            LIMIT ?
          """.trimIndent(),
        arrayOf(bookId, query, query, query, plain, plain, prefix, query, query, query, limit.toString()),
      )
      .useWords()

  fun notebook(filter: String, newestFirst: Boolean): List<WordWithStudy> {
    val where =
      if (filter.isBlank()) {
        "WHERE study_records.status != ?"
      } else {
        "WHERE study_records.status != ? AND (words.word LIKE ? ESCAPE '\' OR words.translation LIKE ? ESCAPE '\' OR words.definition LIKE ? ESCAPE '\')"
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

  fun nextNewWords(limit: Int, orderMode: StudyOrderMode, bookId: String = WordBookCatalog.ALL_ID): List<WordWithStudy> {
    val orderBy =
      when (orderMode) {
        StudyOrderMode.SEQUENTIAL -> "words.word ASC"
        StudyOrderMode.RANDOM -> "RANDOM()"
      }
    return readableDatabase
      .rawQuery(
        SELECT_WORD_JOIN_FOR_BOOK +
          """
            WHERE study_records.word IS NULL
            ORDER BY $orderBy
            LIMIT ?
          """.trimIndent(),
        arrayOf(bookId, limit.toString()),
      )
      .useWords()
  }

  fun dueWords(date: String, limit: Int, bookId: String = WordBookCatalog.ALL_ID): List<WordWithStudy> =
    readableDatabase
      .rawQuery(
        SELECT_WORD_JOIN_FOR_BOOK +
          """
            WHERE study_records.reviewDate <= ? AND study_records.status != ?
            ORDER BY study_records.reviewDate ASC, study_records.updatedAt ASC
            LIMIT ?
          """.trimIndent(),
        arrayOf(bookId, date, StudyStatus.IGNORED.name, limit.toString()),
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

  private fun WordBook.toValues(now: Long) =
    ContentValues().apply {
      put("id", id)
      put("nameZh", nameZh)
      put("nameEn", nameEn)
      put("descriptionZh", descriptionZh)
      put("descriptionEn", descriptionEn)
      put("source", if (isBuiltin) "builtin" else "import")
      put("enabled", if (enabled) 1 else 0)
      put("isBuiltin", if (isBuiltin) 1 else 0)
      put("createdAt", now)
      put("updatedAt", now)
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
    private const val DATABASE_VERSION = 3
    private const val SELECT_WORD_JOIN =
      """
        SELECT words.word, words.translation, words.phonetic, words.definition, words.pos, words.tag, words.example, words.source,
               study_records.status, study_records.stage, study_records.reviewDate, study_records.addedAt
        FROM words
        LEFT JOIN study_records ON words.word = study_records.word
      """
    private const val SELECT_WORD_JOIN_FOR_BOOK =
      """
        SELECT words.word, words.translation, words.phonetic, words.definition, words.pos, words.tag, words.example, words.source,
               study_records.status, study_records.stage, study_records.reviewDate, study_records.addedAt
        FROM words
        INNER JOIN word_book_words ON words.word = word_book_words.word AND word_book_words.bookId = ?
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
