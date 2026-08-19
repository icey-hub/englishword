package com.codex.english.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

class EnglishRepository(private val store: EnglishStore) {
  suspend fun initialize(
    assetDictionary: String? = null,
    assetDictionaryLoader: (() -> String?)? = null,
  ) =
    withContext(Dispatchers.IO) {
      if (store.countWords(WordBookCatalog.CORE_ID) < bundledDictionaryExpectedWords) {
        val content = assetDictionary ?: assetDictionaryLoader?.invoke()
        if (!content.isNullOrBlank()) {
          val (words, _) = WordImporter.parse("ecdict_core.csv", content, source = "ecdict")
          if (words.size == bundledDictionaryExpectedWords) {
            store.syncBundledWords(enrichBundledWords(words))
          }
        }
      }
      store.seedIfEmpty(BuiltinWords.words)
    }

  fun wordBooks(): Flow<List<WordBook>> =
    store.changes.onStart { emit(store.changes.value) }.map { store.wordBooks() }.flowOn(Dispatchers.IO)

  suspend fun wordBooksOnce(): List<WordBook> = withContext(Dispatchers.IO) { store.wordBooks() }

  fun search(query: String, bookId: String = WordBookCatalog.ALL_ID): Flow<List<WordWithStudy>> {
    val cleaned = query.trim().lowercase()
    val escaped = escapeLike(cleaned)
    val pattern = if (escaped.isBlank()) "%" else "%$escaped%"
    val prefix = "$escaped%"
    return store.changes.onStart { emit(store.changes.value) }.map {
      store.search(pattern, cleaned, prefix, 30, bookId)
    }.flowOn(Dispatchers.IO)
  }

  suspend fun searchOnce(query: String, limit: Int = 30, bookId: String = WordBookCatalog.ALL_ID): List<WordWithStudy> =
    withContext(Dispatchers.IO) {
      val cleaned = query.trim().lowercase()
      val escaped = escapeLike(cleaned)
      val pattern = if (escaped.isBlank()) "%" else "%$escaped%"
      val prefix = "$escaped%"
      store.search(pattern, cleaned, prefix, limit, bookId)
    }

  fun notebook(filter: String, newestFirst: Boolean): Flow<List<WordWithStudy>> {
    val cleaned = filter.trim().lowercase()
    val escaped = escapeLike(cleaned)
    val pattern = if (escaped.isBlank()) "" else "%$escaped%"
    return store.changes.onStart { emit(store.changes.value) }.map {
      store.notebook(pattern, newestFirst)
    }.flowOn(Dispatchers.IO)
  }

  fun history(): Flow<List<String>> =
    store.changes.onStart { emit(store.changes.value) }.map {
      store.history(12)
    }.flowOn(Dispatchers.IO)

  fun stats(bookId: String = WordBookCatalog.ALL_ID): Flow<StudyStats> =
    store.changes.onStart { emit(store.changes.value) }.map {
      val total = store.countWords(bookId)
      val tracked = store.countTracked(bookId)
      StudyStats(
        todayNew = dailyNewLimit,
        dueReview = store.countDue(EnglishDates.todayIso(), bookId),
        learning = store.countByStatus(StudyStatus.LEARNING, bookId),
        mastered = store.countByStatus(StudyStatus.MASTERED, bookId),
        total = total,
        unseen = (total - tracked).coerceAtLeast(0),
      )
    }.flowOn(Dispatchers.IO)

  suspend fun addHistory(query: String) =
    withContext(Dispatchers.IO) {
      val cleaned = query.trim().lowercase()
      if (cleaned.isNotBlank()) store.upsertHistory(SearchHistory(cleaned))
    }

  suspend fun clearHistory() =
    withContext(Dispatchers.IO) {
      store.clearHistory()
    }

  suspend fun addToNotebook(word: String) =
    withContext(Dispatchers.IO) {
      val cleaned = word.trim().lowercase()
      if (cleaned.isNotBlank()) {
        val now = System.currentTimeMillis()
        store.upsertStudy(StudyRecord(word = cleaned, status = StudyStatus.LEARNING, reviewDate = EnglishDates.todayIso(), updatedAt = now))
      }
    }

  suspend fun ignoreWord(word: String) =
    withContext(Dispatchers.IO) {
      val cleaned = word.trim().lowercase()
      if (cleaned.isNotBlank()) {
        store.upsertStudy(StudyRecord(word = cleaned, status = StudyStatus.IGNORED, reviewDate = EnglishDates.todayIso(), updatedAt = System.currentTimeMillis()))
      }
    }

  suspend fun nextStudyQueue(
    limit: Int = dailyNewLimit,
    orderMode: StudyOrderMode = StudyOrderMode.SEQUENTIAL,
    bookId: String = WordBookCatalog.ALL_ID,
  ): List<WordWithStudy> =
    withContext(Dispatchers.IO) {
      // Reviews are a global commitment: switching the source for new words must not hide due cards.
      val due = store.dueWords(EnglishDates.todayIso(), limit, WordBookCatalog.ALL_ID)
      val dueQueue = if (orderMode == StudyOrderMode.RANDOM) due.shuffled() else due
      if (dueQueue.size >= limit) dueQueue else dueQueue + store.nextNewWords(limit - dueQueue.size, orderMode, bookId)
    }

  suspend fun grade(word: String, grade: StudyGrade) =
    withContext(Dispatchers.IO) {
      val cleaned = word.trim().lowercase()
      if (cleaned.isBlank()) return@withContext
      val current = store.exactWord(cleaned)
      val currentStage = current?.stage ?: 0
      val nextStage =
        when (grade) {
          StudyGrade.FORGOT -> 0
          StudyGrade.FAMILIAR -> (currentStage + 1).coerceAtMost(3)
          StudyGrade.KNOWN -> (currentStage + 2).coerceAtMost(4)
        }
      val intervals = listOf(0L, 1L, 3L, 7L, 15L)
      val nextDate = EnglishDates.plusDaysIso(intervals[nextStage])
      val status =
        when {
          grade == StudyGrade.FORGOT -> StudyStatus.LEARNING
          nextStage >= 4 -> StudyStatus.MASTERED
          else -> StudyStatus.LEARNING
        }
      store.upsertStudy(StudyRecord(word = cleaned, status = status, stage = nextStage, reviewDate = nextDate, updatedAt = System.currentTimeMillis()))
    }

  suspend fun importWords(fileName: String?, content: String, bookIdOverride: String? = null): ImportReport =
    withContext(Dispatchers.Default) {
      val (words, skippedParser) = WordImporter.parse(fileName, content)
      if (words.isEmpty()) {
        ImportReport(0, skippedParser, "没有找到可导入的词条")
      } else {
        val book = WordBookCatalog.customImportBook(fileName, bookIdOverride)
        withContext(Dispatchers.IO) {
          store.ensureWordBook(book)
          store.upsertWords(words, book.id)
        }
        ImportReport(words.size, skippedParser, "已导入 ${words.size} 个单词", book.id, book.nameZh)
      }
    }

  suspend fun translateOffline(
    text: String,
    source: TranslationLanguage = TranslationLanguage.ENGLISH,
    target: TranslationLanguage = source.opposite(),
  ): String =
    withContext(Dispatchers.IO) {
      val cleaned = text.trim()
      if (cleaned.isBlank()) return@withContext ""
      if (source == target) return@withContext cleaned

      when (source) {
        TranslationLanguage.ENGLISH -> translateEnglishToChinese(cleaned)
        TranslationLanguage.SIMPLIFIED_CHINESE -> translateChineseToEnglish(cleaned)
      }
    }

  private fun translateEnglishToChinese(text: String): String {
    val tokens =
      Regex("[A-Za-z][A-Za-z'-]*")
        .findAll(text)
        .map { it.value.lowercase().trim('\'', '-') }
        .filter { it.isNotBlank() }
        .distinct()
        .take(24)
        .toList()
    val matches =
      tokens.flatMap { token ->
        val escaped = escapeLike(token)
        store.search("%$escaped%", token, "$escaped%", 2)
          .filter { it.word == token || it.word.startsWith(token) }
          .take(1)
      }.distinctBy { it.word }

    return when {
      matches.isNotEmpty() ->
        matches.joinToString("\n\n") { word ->
          buildString {
            append(word.word)
            if (word.phonetic.isNotBlank()) append("  ${word.phonetic}")
            append("\n${word.translation}")
            if (word.example.isNotBlank()) append("\n例句：${word.example}")
          }
        }
      text.length <= 48 -> "离线词库暂未匹配到「$text」。可以导入更大的 CSV/TXT/JSON 词库扩展。"
      else -> "已识别 ${tokens.size} 个英文词，但离线词库中暂无匹配。当前离线模式提供词典级翻译，整句机器翻译将在在线服务配置后启用。"
    }
  }

  private fun translateChineseToEnglish(text: String): String {
    val terms =
      buildList {
        add(text)
        Regex("[\u3400-\u9FFF]{1,16}").findAll(text).map { it.value }.forEach(::add)
      }.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(16)
    val matches =
      terms.flatMap { term ->
        val escaped = escapeLike(term)
        store.search("%$escaped%", term, "$escaped%", 12)
          .filter { it.translation.contains(term, ignoreCase = true) }
      }.distinctBy { it.word }.take(12)

    return if (matches.isEmpty()) {
      "No matching English entry was found for “$text” in the offline dictionary. Try a shorter Chinese term or import a larger dictionary."
    } else {
      matches.joinToString("\n\n") { word ->
        buildString {
          append(word.translation)
          append("\n${word.word}")
          if (word.phonetic.isNotBlank()) append("  ${word.phonetic}")
          if (word.definition.isNotBlank()) append("\n${word.definition}")
        }
      }
    }
  }

  companion object {
    const val dailyNewLimit = 90
    private const val bundledDictionaryExpectedWords = 20_000
  }

  private fun escapeLike(value: String): String =
    value
      .replace("\\", "\\\\")
      .replace("%", "\\%")
      .replace("_", "\\_")

  private fun enrichBundledWords(words: List<WordEntry>): List<WordEntry> {
    val curated = BuiltinWords.words.associateBy { it.word }
    return words.map { entry ->
      val curatedEntry = curated[entry.word]
      if (curatedEntry == null) {
        entry
      } else {
        entry.copy(
          phonetic = entry.phonetic.ifBlank { curatedEntry.phonetic },
          definition = entry.definition.ifBlank { curatedEntry.definition },
          pos = entry.pos.ifBlank { curatedEntry.pos },
          example = entry.example.ifBlank { curatedEntry.example },
          source = "curated",
        )
      }
    }
  }
}
