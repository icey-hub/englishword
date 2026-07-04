package com.codex.english.data

import java.time.LocalDate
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
        dueReview = store.countDue(LocalDate.now().toString()),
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
        store.upsertStudy(StudyRecord(word = cleaned, status = StudyStatus.LEARNING, reviewDate = LocalDate.now().toString(), updatedAt = now))
      }
    }

  suspend fun ignoreWord(word: String) =
    withContext(Dispatchers.IO) {
      val cleaned = word.trim().lowercase()
      if (cleaned.isNotBlank()) {
        store.upsertStudy(StudyRecord(word = cleaned, status = StudyStatus.IGNORED, reviewDate = LocalDate.now().toString(), updatedAt = System.currentTimeMillis()))
      }
    }

  suspend fun nextStudyQueue(limit: Int = dailyNewLimit, orderMode: StudyOrderMode = StudyOrderMode.SEQUENTIAL): List<WordWithStudy> =
    withContext(Dispatchers.IO) {
      val due = store.dueWords(LocalDate.now().toString(), limit)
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
      val nextDate = LocalDate.now().plusDays(intervals[nextStage]).toString()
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

  suspend fun translateOffline(text: String): String =
    withContext(Dispatchers.IO) {
      val tokens = Regex("[A-Za-z][A-Za-z'-]*").findAll(text).map { it.value.lowercase().trim('\'', '-') }.distinct().take(16).toList()
      val matches = tokens.flatMap { token -> store.search(token, token, "$token%", 1) }.distinctBy { it.word }
      when {
        matches.isNotEmpty() ->
          matches.joinToString("\n") { word ->
            "${word.word}  ${word.phonetic}\n${word.translation}${if (word.example.isNotBlank()) "\n例句：${word.example}" else ""}"
          }
        text.length <= 32 ->
          store.search("%${text.lowercase()}%", text.lowercase(), "${text.lowercase()}%", 5).takeIf { it.isNotEmpty() }?.joinToString("\n") { "${it.word}: ${it.translation}" }
            ?: "离线词库暂未匹配到「$text」。可以导入更大的 CSV/TXT/JSON 词库扩展。"
        else -> "离线版当前做词典匹配，不做整句机器翻译。已识别 ${tokens.size} 个英文词，但词库中暂无匹配；可导入 ECDICT/自定义词库扩展。"
      }
    }

  companion object {
    const val dailyNewLimit = 90
    private const val bundledDictionaryMinWords = 15000
  }
}
