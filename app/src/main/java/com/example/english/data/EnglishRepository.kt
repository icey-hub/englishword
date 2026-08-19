package com.codex.english.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

class EnglishRepository(private val store: EnglishStore) {
  suspend fun initialize(assetDictionary: String? = null) =
    withContext(Dispatchers.IO) {
      store.seedIfEmpty(BuiltinWords.words)
      if (store.countWords() < bundledDictionaryMinWords && !assetDictionary.isNullOrBlank()) {
        val (words, _) = WordImporter.parse("ecdict_core.csv", assetDictionary)
        if (words.isNotEmpty()) store.upsertWords(words)
      }
    }

  fun search(query: String): Flow<List<WordWithStudy>> {
    val cleaned = query.trim().lowercase()
    val pattern = if (cleaned.isBlank()) "%" else "%$cleaned%"
    val prefix = "$cleaned%"
    return store.changes.onStart { emit(store.changes.value) }.map {
      store.search(pattern, cleaned, prefix, 30)
    }.flowOn(Dispatchers.IO)
  }

  suspend fun searchOnce(query: String, limit: Int = 30): List<WordWithStudy> =
    withContext(Dispatchers.IO) {
      val cleaned = query.trim().lowercase()
      val pattern = if (cleaned.isBlank()) "%" else "%$cleaned%"
      val prefix = "$cleaned%"
      store.search(pattern, cleaned, prefix, limit)
    }

  fun notebook(filter: String, newestFirst: Boolean): Flow<List<WordWithStudy>> {
    val cleaned = filter.trim().lowercase()
    val pattern = if (cleaned.isBlank()) "" else "%$cleaned%"
    return store.changes.onStart { emit(store.changes.value) }.map {
      store.notebook(pattern, newestFirst)
    }.flowOn(Dispatchers.IO)
  }

  fun history(): Flow<List<String>> =
    store.changes.onStart { emit(store.changes.value) }.map {
      store.history(12)
    }.flowOn(Dispatchers.IO)

  fun stats(): Flow<StudyStats> =
    store.changes.onStart { emit(store.changes.value) }.map {
      val total = store.countWords()
      val tracked = store.countTracked()
      StudyStats(
        todayNew = dailyNewLimit,
        dueReview = store.countDue(EnglishDates.todayIso()),
        learning = store.countByStatus(StudyStatus.LEARNING),
        mastered = store.countByStatus(StudyStatus.MASTERED),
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

  suspend fun nextStudyQueue(limit: Int = dailyNewLimit, orderMode: StudyOrderMode = StudyOrderMode.SEQUENTIAL): List<WordWithStudy> =
    withContext(Dispatchers.IO) {
      val due = store.dueWords(EnglishDates.todayIso(), limit)
      val dueQueue = if (orderMode == StudyOrderMode.RANDOM) due.shuffled() else due
      if (dueQueue.size >= limit) dueQueue else dueQueue + store.nextNewWords(limit - dueQueue.size, orderMode)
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

  suspend fun importWords(fileName: String?, content: String): ImportReport =
    withContext(Dispatchers.Default) {
      val (words, skippedParser) = WordImporter.parse(fileName, content)
      if (words.isEmpty()) {
        ImportReport(0, skippedParser, "没有找到可导入的词条")
      } else {
        withContext(Dispatchers.IO) { store.upsertWords(words) }
        ImportReport(words.size, skippedParser, "已导入 ${words.size} 个单词")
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
        store.search("%$token%", token, "$token%", 2)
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
        store.search("%$term%", term, "$term%", 12)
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
    private const val bundledDictionaryMinWords = 15000
  }
}
