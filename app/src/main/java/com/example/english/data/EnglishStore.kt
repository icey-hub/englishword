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
    createStudyEventSchema(db)
    createNotebookSchema(db)
    createMetadataSchema(db)
    seedBuiltinWordBooks(db)
    createIndexes(db)
  }

  override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
    if (oldVersion < 3) {
      createWordBookSchema(db)
      seedBuiltinWordBooks(db)
      rebuildBuiltinLinks(db)
    }
    if (oldVersion < 4) {
      createStudyEventSchema(db)
      createNotebookSchema(db)
      normalizeLegacyWordFields(db)
      normalizeLegacyStudyRecords(db)
      migrateLegacyNotebook(db)
      createIndexes(db)
    }
    if (oldVersion < 5) {
      createMetadataSchema(db)
      seedBuiltinWordBooks(db)
      rebuildBuiltinLinks(db)
      createIndexes(db)
    }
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

  private fun createStudyEventSchema(db: SQLiteDatabase) {
    db.execSQL(
      """
        CREATE TABLE IF NOT EXISTS study_events (
          id INTEGER PRIMARY KEY AUTOINCREMENT,
          word TEXT NOT NULL,
          grade TEXT NOT NULL,
          reviewedAt INTEGER NOT NULL,
          wasNew INTEGER NOT NULL DEFAULT 0,
          previousStage INTEGER NOT NULL,
          nextStage INTEGER NOT NULL,
          nextReviewDate TEXT NOT NULL
        )
      """.trimIndent(),
    )
  }

  private fun createNotebookSchema(db: SQLiteDatabase) {
    db.execSQL(
      """
        CREATE TABLE IF NOT EXISTS notebook_words (
          word TEXT PRIMARY KEY NOT NULL,
          addedAt INTEGER NOT NULL
        )
      """.trimIndent(),
    )
  }

  private fun createMetadataSchema(db: SQLiteDatabase) {
    db.execSQL(
      """
        CREATE TABLE IF NOT EXISTS app_metadata (
          key TEXT PRIMARY KEY NOT NULL,
          value TEXT NOT NULL
        )
      """.trimIndent(),
    )
  }

  private fun normalizeLegacyStudyRecords(db: SQLiteDatabase) {
    db.execSQL("UPDATE study_records SET status = 'LEARNING' WHERE status = 'NEW'")
    db.execSQL("UPDATE study_records SET stage = 0 WHERE stage < 0")
    db.execSQL("UPDATE study_records SET stage = 4 WHERE stage > 4")
  }

  private fun normalizeLegacyWordFields(db: SQLiteDatabase) {
    listOf("translation", "definition", "example").forEach { column ->
      db.execSQL(
        """
          UPDATE words SET $column = trim(
            replace(
              replace(
                replace(
                  replace(replace(replace($column, '\r', ' '), '\n', ' '), '\t', ' '),
                  char(13), ' '
                ),
                char(10), ' '
              ),
              char(9), ' '
            )
          )
        """.trimIndent(),
      )
    }
  }

  private fun migrateLegacyNotebook(db: SQLiteDatabase) {
    db.execSQL(
      """
        INSERT OR IGNORE INTO notebook_words(word, addedAt)
        SELECT word, addedAt FROM study_records WHERE status != 'IGNORED'
      """.trimIndent(),
    )
  }

  private fun seedBuiltinWordBooks(db: SQLiteDatabase) {
    val now = System.currentTimeMillis()
    WordBookCatalog.builtins.forEach { book ->
      val values = book.toValues(now)
      db.insertWithOnConflict(
        "word_books",
        null,
        values,
        SQLiteDatabase.CONFLICT_IGNORE,
      )
      // Refresh names/descriptions introduced by a new app build while
      // preserving the user's enabled flag and original creation timestamp.
      values.remove("id")
      values.remove("enabled")
      values.remove("createdAt")
      db.update("word_books", values, "id = ?", arrayOf(book.id))
    }
  }

  private fun rebuildBuiltinLinks(db: SQLiteDatabase) {
    db.delete(
      "word_book_words",
      "bookId = ? OR bookId LIKE ?",
      arrayOf(WordBookCatalog.ALL_ID, "ecdict.%"),
    )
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
    db.execSQL("CREATE INDEX IF NOT EXISTS index_study_events_reviewed ON study_events(reviewedAt)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_study_events_word ON study_events(word)")
    db.execSQL("CREATE INDEX IF NOT EXISTS index_notebook_added ON notebook_words(addedAt DESC)")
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

  fun syncBundledWords(words: List<WordEntry>, bundledVersion: Int? = null) {
    writableDatabase.transaction {
      seedBuiltinWordBooks(this)
      delete("word_book_words", "bookId = ? OR bookId LIKE ?", arrayOf(WordBookCatalog.CORE_ID, "ecdict.%"))
      upsertWordsInTransaction(words, null)
      if (bundledVersion != null) {
        insertWithOnConflict(
          "app_metadata",
          null,
          ContentValues().apply {
            put("key", BUNDLED_DICTIONARY_VERSION_KEY)
            put("value", bundledVersion.toString())
          },
          SQLiteDatabase.CONFLICT_REPLACE,
        )
      }
    }
    notifyChange()
  }

  fun bundledDictionaryVersion(): Int =
    readableDatabase
      .rawQuery("SELECT value FROM app_metadata WHERE key = ?", arrayOf(BUNDLED_DICTIONARY_VERSION_KEY))
      .use { cursor -> if (cursor.moveToFirst()) cursor.getString(0).toIntOrNull() ?: 0 else 0 }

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
                     WHEN 'ecdict.cet6_ky' THEN 0
                     WHEN 'ecdict.cet6' THEN 1
                     WHEN 'ecdict.ky' THEN 2
                     WHEN 'ecdict.core' THEN 3
                     WHEN 'all' THEN 4
                     WHEN 'ecdict.cet4' THEN 5
                     WHEN 'ecdict.gk' THEN 6
                     WHEN 'ecdict.zk' THEN 7
                     WHEN 'ecdict.toefl' THEN 8
                     WHEN 'ecdict.ielts' THEN 9
                     WHEN 'ecdict.gre' THEN 10
                     ELSE 11
                   END,
                   word_books.nameEn COLLATE NOCASE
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

  fun recordStudyResult(record: StudyRecord, event: StudyEvent) {
    require(record.word == event.word) { "Study record and event must refer to the same word" }
    require(record.stage == event.nextStage) { "Study record and event must have the same next stage" }
    require(record.reviewDate == event.nextReviewDate) { "Study record and event must have the same review date" }
    require(record.stage in 0..4) { "Study stage must be between 0 and 4" }

    writableDatabase.transaction {
      require(scalarInt("SELECT COUNT(*) FROM words WHERE word = ?", arrayOf(record.word)) == 1) {
        "Cannot record a study result for an unknown word"
      }
      insertWithOnConflict("study_records", null, record.toValues(), SQLiteDatabase.CONFLICT_REPLACE)
      insertOrThrow("study_events", null, event.toValues())
    }
    notifyChange()
  }

  fun gradeWord(word: String, grade: StudyGrade, reviewedAt: Long): Boolean {
    val recorded =
      writableDatabase.transactionResult {
        val current =
          rawQuery(SELECT_WORD_JOIN + " WHERE words.word = ?", arrayOf(word))
            .use { cursor -> if (cursor.moveToFirst()) cursor.toWordWithStudy() else null }
            ?: return@transactionResult false
        val previousStage = (current.stage ?: 0).coerceIn(0, 4)
        val decision = ReviewScheduler.schedule(previousStage, grade, reviewedAt)
        val wasNew = current.status == null || current.status == StudyStatus.NEW
        val record =
          StudyRecord(
            word = word,
            status = decision.status,
            stage = decision.stage,
            reviewDate = decision.reviewDate,
            addedAt = current.addedAt ?: reviewedAt,
            updatedAt = reviewedAt,
          )
        val event =
          StudyEvent(
            word = word,
            grade = grade,
            reviewedAt = reviewedAt,
            wasNew = wasNew,
            previousStage = previousStage,
            nextStage = decision.stage,
            nextReviewDate = decision.reviewDate,
          )
        insertWithOnConflict("study_records", null, record.toValues(), SQLiteDatabase.CONFLICT_REPLACE)
        insertOrThrow("study_events", null, event.toValues())
        true
      }
    if (recorded) notifyChange()
    return recorded
  }

  fun addToNotebook(word: String, addedAt: Long = System.currentTimeMillis()): Boolean {
    if (readableDatabase.scalarInt("SELECT COUNT(*) FROM words WHERE word = ?", arrayOf(word)) == 0) return false
    val inserted =
      writableDatabase.insertWithOnConflict(
        "notebook_words",
        null,
        ContentValues().apply {
          put("word", word)
          put("addedAt", addedAt)
        },
        SQLiteDatabase.CONFLICT_IGNORE,
      ) != -1L
    if (inserted) notifyChange()
    return inserted
  }

  fun removeFromNotebook(word: String): Boolean {
    val removed = writableDatabase.delete("notebook_words", "word = ?", arrayOf(word)) > 0
    if (removed) notifyChange()
    return removed
  }

  fun isInNotebook(word: String): Boolean =
    readableDatabase.scalarInt("SELECT COUNT(*) FROM notebook_words WHERE word = ?", arrayOf(word)) > 0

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

  fun countStudyEvents(startInclusive: Long, endExclusive: Long): Int =
    readableDatabase.scalarInt(
      "SELECT COUNT(*) FROM study_events WHERE reviewedAt >= ? AND reviewedAt < ?",
      arrayOf(startInclusive.toString(), endExclusive.toString()),
    )

  fun countReviewedStudyEvents(startInclusive: Long, endExclusive: Long): Int =
    readableDatabase.scalarInt(
      "SELECT COUNT(*) FROM study_events WHERE reviewedAt >= ? AND reviewedAt < ? AND wasNew = 0",
      arrayOf(startInclusive.toString(), endExclusive.toString()),
    )

  fun countNewStudyEvents(startInclusive: Long, endExclusive: Long): Int =
    readableDatabase.scalarInt(
      "SELECT COUNT(*) FROM study_events WHERE reviewedAt >= ? AND reviewedAt < ? AND wasNew = 1",
      arrayOf(startInclusive.toString(), endExclusive.toString()),
    )

  fun countForgotStudyEvents(startInclusive: Long, endExclusive: Long): Int =
    readableDatabase.scalarInt(
      "SELECT COUNT(*) FROM study_events WHERE reviewedAt >= ? AND reviewedAt < ? AND grade = ?",
      arrayOf(startInclusive.toString(), endExclusive.toString(), StudyGrade.FORGOT.name),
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
        ""
      } else {
        "WHERE words.word LIKE ? ESCAPE '\' OR words.translation LIKE ? ESCAPE '\' OR words.definition LIKE ? ESCAPE '\'"
      }
    val args = if (filter.isBlank()) emptyArray() else arrayOf(filter, filter, filter)
    return readableDatabase
      .rawQuery(
        SELECT_NOTEBOOK_JOIN +
          """
            $where
            ORDER BY ${if (newestFirst) "notebook_words.addedAt DESC" else "words.word ASC"}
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

  private fun StudyEvent.toValues() =
    ContentValues().apply {
      put("word", word)
      put("grade", grade.name)
      put("reviewedAt", reviewedAt)
      put("wasNew", if (wasNew) 1 else 0)
      put("previousStage", previousStage)
      put("nextStage", nextStage)
      put("nextReviewDate", nextReviewDate)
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

  private inline fun <T> SQLiteDatabase.transactionResult(block: SQLiteDatabase.() -> T): T {
    beginTransaction()
    return try {
      val result = block()
      setTransactionSuccessful()
      result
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
    private const val DATABASE_VERSION = 5
    private const val BUNDLED_DICTIONARY_VERSION_KEY = "bundled_dictionary_version"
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
    private const val SELECT_NOTEBOOK_JOIN =
      """
        SELECT words.word, words.translation, words.phonetic, words.definition, words.pos, words.tag, words.example, words.source,
               study_records.status, study_records.stage, study_records.reviewDate, notebook_words.addedAt AS addedAt
        FROM notebook_words
        INNER JOIN words ON notebook_words.word = words.word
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
