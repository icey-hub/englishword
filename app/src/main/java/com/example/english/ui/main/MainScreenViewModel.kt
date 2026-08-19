package com.codex.english.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.codex.english.data.AppLanguage
import com.codex.english.data.AppSettings
import com.codex.english.data.EnglishRepository
import com.codex.english.data.EnglishDates
import com.codex.english.data.EnglishSettingsStore
import com.codex.english.data.ImportReport
import com.codex.english.data.StudyGrade
import com.codex.english.data.StudyOrderMode
import com.codex.english.data.StudyStats
import com.codex.english.data.TranslationLanguage
import com.codex.english.data.WordBook
import com.codex.english.data.WordBookCatalog
import com.codex.english.data.WordWithStudy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
  val selectedTab: AppTab = AppTab.Dictionary,
  val homeFeature: HomeFeature = HomeFeature.Sentence,
  val translationMode: TranslationMode = TranslationMode.Translate,
  val dictionaryQuery: String = "",
  val translationText: String = "",
  val translationOutput: String = "",
  val notebookFilter: String = "",
  val notebookNewestFirst: Boolean = true,
  val studyPanel: StudyPanel = StudyPanel.Session,
  val appLanguage: AppLanguage = AppLanguage.ENGLISH,
  val wordBookId: String = WordBookCatalog.CORE_ID,
  val wordBooks: List<WordBook> = emptyList(),
  val dailyNewGoal: Int = 90,
  val studyOrderMode: StudyOrderMode = StudyOrderMode.SEQUENTIAL,
  val translationSource: TranslationLanguage = TranslationLanguage.ENGLISH,
  val translationTarget: TranslationLanguage = TranslationLanguage.SIMPLIFIED_CHINESE,
  val capturedPhotoCount: Int = 0,
  val lastImportMessage: String = "No external dictionary imported",
  val searchResults: List<WordWithStudy> = emptyList(),
  val history: List<String> = emptyList(),
  val notebook: List<WordWithStudy> = emptyList(),
  val studyQueue: List<WordWithStudy> = emptyList(),
  val studySession: StudySessionUiState = StudySessionUiState(),
  val stats: StudyStats = StudyStats(newToday = 0, reviewedToday = 0, forgotToday = 0, dueReview = 0, learning = 0, mastered = 0, ignored = 0, total = 0, unseen = 0),
  val snackbar: String? = null,
  val initialized: Boolean = false,
) {
  val quoteDate: String =
    EnglishDates.dayMonthLabel()
}

enum class AppTab(val label: String) {
  Dictionary("词典"),
  Translate("翻译写作"),
  Notebook("生词笔记"),
  Study("学习"),
  Mine("我的"),
}

enum class HomeFeature(val label: String) {
  Sentence("每日一句"),
  Listening("每日听力"),
  Dubbing("每日配音"),
}

enum class TranslationMode(val label: String) {
  Translate("翻译"),
  Proofread("批改"),
  Simultaneous("同传"),
  Dialogue("对话"),
}

enum class StudyPanel(val label: String) {
  Session("开始学习"),
  WordList("单词列表"),
  Stats("进度统计"),
  Settings("学习设置"),
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainScreenViewModel(
  private val repository: EnglishRepository,
  private val settingsStore: EnglishSettingsStore,
  private val bundledDictionaryLoader: (() -> String?)? = null,
) : ViewModel() {
  private val selectedTab = MutableStateFlow(AppTab.Dictionary)
  private val homeFeature = MutableStateFlow(HomeFeature.Sentence)
  private val translationMode = MutableStateFlow(TranslationMode.Translate)
  private val dictionaryQuery = MutableStateFlow("")
  private val translationText = MutableStateFlow("")
  private val translationOutput = MutableStateFlow("")
  private val notebookFilter = MutableStateFlow("")
  private val notebookNewestFirst = MutableStateFlow(true)
  private val studyPanel = MutableStateFlow(StudyPanel.Session)
  private val capturedPhotoCount = MutableStateFlow(0)
  private val lastImportMessage = MutableStateFlow(message("尚未导入外部词库", "No external dictionary imported"))
  private val snackbar = MutableStateFlow<String?>(null)
  private val initialized = MutableStateFlow(false)
  private val refreshQueueSignal = MutableStateFlow(0)
  private val studySession = MutableStateFlow(StudySessionUiState())
  private var studySessionGeneration = 0

  private val searchResults =
    combine(dictionaryQuery, settingsStore.settings) { query, settings -> query to settings.wordBookId }
      .flatMapLatest { (query, bookId) ->
        repository.search(query, bookId)
    }

  private val notebook =
    combine(notebookFilter, notebookNewestFirst) { filter, newestFirst -> filter to newestFirst }
      .flatMapLatest { (filter, newestFirst) ->
        repository.notebook(filter, newestFirst)
    }

  private val studyQueue =
    combine(refreshQueueSignal, settingsStore.settings) { _, settings -> settings }
      .flatMapLatest { settings ->
        kotlinx.coroutines.flow.flow { emit(repository.nextStudyQueue(settings.dailyNewGoal, settings.studyOrderMode, settings.wordBookId)) }
    }

  private val stats =
    settingsStore.settings.flatMapLatest { settings -> repository.stats(settings.wordBookId) }

  val uiState: StateFlow<MainUiState> =
    combine(
      selectedTab,
      homeFeature,
      translationMode,
      dictionaryQuery,
      translationText,
      translationOutput,
      notebookFilter,
      notebookNewestFirst,
      studyPanel,
      settingsStore.settings,
      capturedPhotoCount,
      lastImportMessage,
      searchResults,
      repository.history(),
      notebook,
      studyQueue,
      stats,
      repository.wordBooks(),
      studySession,
      snackbar,
      initialized,
    ) { values ->
      @Suppress("UNCHECKED_CAST")
      val settings = values[9] as AppSettings
      MainUiState(
        selectedTab = values[0] as AppTab,
        homeFeature = values[1] as HomeFeature,
        translationMode = values[2] as TranslationMode,
        dictionaryQuery = values[3] as String,
        translationText = values[4] as String,
        translationOutput = values[5] as String,
        notebookFilter = values[6] as String,
        notebookNewestFirst = values[7] as Boolean,
        studyPanel = values[8] as StudyPanel,
        appLanguage = settings.appLanguage,
        dailyNewGoal = settings.dailyNewGoal,
        studyOrderMode = settings.studyOrderMode,
        translationSource = settings.translationSource,
        translationTarget = settings.translationTarget,
        wordBookId = settings.wordBookId,
        capturedPhotoCount = values[10] as Int,
        lastImportMessage = values[11] as String,
        searchResults = values[12] as List<WordWithStudy>,
        history = values[13] as List<String>,
        notebook = values[14] as List<WordWithStudy>,
        studyQueue = values[15] as List<WordWithStudy>,
        stats = values[16] as StudyStats,
        wordBooks = values[17] as List<WordBook>,
        studySession = values[18] as StudySessionUiState,
        snackbar = values[19] as String?,
        initialized = values[20] as Boolean,
      )
    }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MainUiState())

  init {
    viewModelScope.launch {
      repository.initialize(assetDictionaryLoader = bundledDictionaryLoader)
      val books = repository.wordBooksOnce()
      if (books.none { it.id == settingsStore.current.wordBookId && it.enabled }) {
        settingsStore.setWordBookId(WordBookCatalog.CORE_ID)
      }
      initialized.value = true
      refreshStudyQueue()
    }
  }

  fun selectTab(tab: AppTab) {
    selectedTab.value = tab
  }

  fun selectHomeFeature(feature: HomeFeature) {
    homeFeature.value = feature
  }

  fun selectTranslationMode(mode: TranslationMode) {
    translationMode.value = mode
    translationOutput.value = ""
  }

  fun selectStudyPanel(panel: StudyPanel) {
    studyPanel.value = panel
  }

  fun selectWordBook(bookId: String) {
    viewModelScope.launch {
      val selected = repository.wordBooksOnce().firstOrNull { it.id == bookId && it.enabled }
      if (selected == null) {
        snackbar.value = message("无法切换到不可用的词书", "That word book is not available")
        return@launch
      }
      if (settingsStore.current.wordBookId == selected.id) return@launch
      resetStudySession()
      settingsStore.setWordBookId(selected.id)
      refreshStudyQueue()
      snackbar.value =
        message(
          "已切换词书：${selected.nameZh}",
          "Word book changed: ${selected.nameEn}",
        )
    }
  }

  fun toggleNotebookSort() {
    notebookNewestFirst.value = !notebookNewestFirst.value
    snackbar.value =
      if (notebookNewestFirst.value) {
        message("生词本已按最近添加排序", "Notebook sorted by newest")
      } else {
        message("生词本已按字母排序", "Notebook sorted alphabetically")
      }
  }

  fun changeDailyGoal(delta: Int) {
    val current = settingsStore.current.dailyNewGoal
    val next = (current + delta).coerceIn(AppSettings.MIN_DAILY_NEW_GOAL, AppSettings.MAX_DAILY_NEW_GOAL)
    if (next == current) {
      snackbar.value = message("每日新词范围为 10 到 200", "Daily new words must be between 10 and 200")
      return
    }
    resetStudySession()
    settingsStore.setDailyNewGoal(next)
    refreshStudyQueue()
    snackbar.value = message("每日新词已调整为 $next 个", "Daily new words set to $next")
  }

  fun resetDailyGoal() {
    if (settingsStore.current.dailyNewGoal == 90) return
    resetStudySession()
    settingsStore.setDailyNewGoal(90)
    refreshStudyQueue()
    snackbar.value = message("每日新词已恢复为 90 个", "Daily new words reset to 90")
  }

  fun selectStudyOrderMode(mode: StudyOrderMode) {
    if (settingsStore.current.studyOrderMode == mode) return
    resetStudySession()
    settingsStore.setStudyOrderMode(mode)
    refreshStudyQueue()
    snackbar.value = message("学习顺序已切换为${mode.labelText()}", "Study order changed to ${mode.englishLabel()}")
  }

  fun selectAppLanguage(@Suppress("UNUSED_PARAMETER") language: AppLanguage) {
    // Retain the callback for compatibility with older callers, but the
    // product intentionally exposes an English-only interface.
    settingsStore.setAppLanguage(AppLanguage.ENGLISH)
  }

  fun selectTranslationSource(language: TranslationLanguage) {
    settingsStore.setTranslationSource(language)
    translationOutput.value = ""
  }

  fun selectTranslationTarget(language: TranslationLanguage) {
    settingsStore.setTranslationTarget(language)
    translationOutput.value = ""
  }

  fun swapTranslationLanguages() {
    settingsStore.swapTranslationLanguages()
    translationOutput.value = ""
  }

  fun updateDictionaryQuery(value: String) {
    dictionaryQuery.value = value
  }

  fun submitDictionaryQuery() {
    val cleaned = dictionaryQuery.value.trim()
    if (cleaned.isBlank()) {
      snackbar.value = message("请输入要查询的单词或中文", "Enter an English word or Chinese meaning")
      return
    }
    viewModelScope.launch {
      repository.addHistory(cleaned)
      val matches = repository.searchOnce(cleaned, 1)
      if (matches.isEmpty()) snackbar.value = message("离线词库暂未找到：$cleaned", "No offline entry found: $cleaned")
    }
  }

  fun updateTranslationText(value: String) {
    translationText.value = value
  }

  fun runTranslationAction() {
    val text = translationText.value.trim()
    if (text.isBlank()) {
      snackbar.value = message("请输入要处理的内容", "Enter some text first")
      return
    }
    viewModelScope.launch {
      translationOutput.value =
        when (translationMode.value) {
          TranslationMode.Translate ->
            repository.translateOffline(
              text,
              settingsStore.current.translationSource,
              settingsStore.current.translationTarget,
            )
          TranslationMode.Proofread -> proofread(text)
          TranslationMode.Simultaneous -> simultaneous(text)
          TranslationMode.Dialogue -> dialogue(text)
        }
      if (translationMode.value == TranslationMode.Translate) repository.addHistory(text)
    }
  }

  fun updateNotebookFilter(value: String) {
    notebookFilter.value = value
  }

  fun acceptSpeechResult(text: String) {
    val cleaned = text.trim()
    if (cleaned.isBlank()) {
      snackbar.value = message("没有识别到语音内容", "No speech was recognized")
      return
    }
    when (selectedTab.value) {
      AppTab.Dictionary -> {
        dictionaryQuery.value = cleaned
        submitDictionaryQuery()
      }
      AppTab.Translate -> {
        translationText.value = cleaned
        snackbar.value = message("已识别：$cleaned", "Recognized: $cleaned")
        if (translationMode.value == TranslationMode.Simultaneous) runTranslationAction()
      }
      AppTab.Notebook, AppTab.Study, AppTab.Mine -> {
        selectedTab.value = AppTab.Dictionary
        dictionaryQuery.value = cleaned
        submitDictionaryQuery()
      }
    }
  }

  fun useHistory(query: String) {
    dictionaryQuery.value = query
    viewModelScope.launch { repository.addHistory(query) }
  }

  fun openWord(word: String) {
    dictionaryQuery.value = word
    selectedTab.value = AppTab.Dictionary
    viewModelScope.launch {
      repository.addHistory(word)
      val matches = repository.searchOnce(word, 1)
      if (matches.isEmpty()) snackbar.value = message("离线词库暂未找到：$word", "No offline entry found: $word")
    }
  }

  fun clearHistory() {
    viewModelScope.launch { repository.clearHistory() }
  }

  fun addToNotebook(word: String) {
    viewModelScope.launch {
      repository.addToNotebook(word)
      snackbar.value = message("已加入生词本：$word", "Added to notebook: $word")
      refreshStudyQueue()
    }
  }

  fun removeFromNotebook(word: String) {
    viewModelScope.launch {
      repository.removeFromNotebook(word)
      snackbar.value = message("已移出生词本：$word", "Removed from notebook: $word")
    }
  }

  fun ignoreStudyWord(word: String) {
    val session = studySession.value
    val submitting = StudySessionReducer.beginSubmission(session, word) ?: return
    val card = requireNotNull(submitting.currentCard)

    val generation = studySessionGeneration
    val submittedIndex = session.currentIndex
    studySession.value = submitting
    viewModelScope.launch {
      try {
        repository.ignoreWord(card.word)
        if (generation != studySessionGeneration) return@launch

        val active = studySession.value
        if (
          active.phase != StudySessionPhase.ANSWER ||
          active.currentIndex != submittedIndex ||
          active.currentCard?.word != card.word
        ) return@launch

        studySession.value = StudySessionReducer.recordIgnored(active)
        snackbar.value = message("已忽略：${card.word}", "Ignored: ${card.word}")
        refreshStudyQueue()
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        if (generation == studySessionGeneration) {
          studySession.value = studySession.value.copy(isSubmitting = false)
          snackbar.value =
            message(
              "忽略单词失败：${error.message ?: "未知错误"}",
              "Could not ignore the word: ${error.message ?: "unknown error"}",
            )
        }
      }
    }
  }

  fun revealStudyAnswer() {
    studySession.value = StudySessionReducer.reveal(studySession.value)
  }

  fun grade(word: String, grade: StudyGrade) {
    val session = studySession.value
    val submitting = StudySessionReducer.beginSubmission(session, word)
    if (submitting == null) {
      if (session.phase == StudySessionPhase.QUESTION) {
        snackbar.value = message("请先查看答案再评分", "Reveal the answer before grading")
      }
      return
    }
    val card = requireNotNull(submitting.currentCard)

    val generation = studySessionGeneration
    val submittedIndex = session.currentIndex
    studySession.value = submitting
    viewModelScope.launch {
      try {
        repository.grade(card.word, grade)
        if (generation != studySessionGeneration) return@launch

        val active = studySession.value
        if (
          active.phase != StudySessionPhase.ANSWER ||
          active.currentIndex != submittedIndex ||
          active.currentCard?.word != card.word
        ) {
          return@launch
        }

        val shouldRetry = grade == StudyGrade.FORGOT && card.word !in active.retriedWords
        studySession.value = StudySessionReducer.recordGrade(active, grade)
        if (shouldRetry) {
          snackbar.value = message("已加入本轮末尾再复习一次", "Added once more at the end of this session")
        }
        refreshStudyQueue()
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        if (generation == studySessionGeneration) {
          studySession.value = studySession.value.copy(isSubmitting = false)
          snackbar.value =
            message(
              "保存学习结果失败：${error.message ?: "未知错误"}",
              "Could not save the study result: ${error.message ?: "unknown error"}",
            )
        }
      }
    }
  }

  fun startStudy() {
    studyPanel.value = StudyPanel.Session
    selectedTab.value = AppTab.Study
    val generation = ++studySessionGeneration
    studySession.value = StudySessionUiState(phase = StudySessionPhase.LOADING)
    viewModelScope.launch {
      try {
        val settings = settingsStore.current
        val queue = repository.nextStudyQueue(settings.dailyNewGoal, settings.studyOrderMode, settings.wordBookId)
        if (generation != studySessionGeneration) return@launch
        studySession.value = StudySessionReducer.start(queue)
        refreshStudyQueue()
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        if (generation == studySessionGeneration) {
          studySession.value = StudySessionUiState()
          snackbar.value =
            message(
              "无法开始学习：${error.message ?: "未知错误"}",
              "Could not start studying: ${error.message ?: "unknown error"}",
            )
        }
      }
    }
  }

  fun importWords(fileName: String?, content: String) {
    viewModelScope.launch {
      val report: ImportReport = repository.importWords(fileName, content)
      report.bookId?.let { bookId ->
        if (settingsStore.current.wordBookId != bookId) resetStudySession()
        settingsStore.setWordBookId(bookId)
      }
      lastImportMessage.value =
        message(
          "${report.message}，跳过 ${report.skipped} 条",
          if (report.imported > 0) "Imported ${report.imported} words; skipped ${report.skipped}" else "No words were imported; skipped ${report.skipped}",
        )
      snackbar.value = lastImportMessage.value
      refreshStudyQueue()
    }
  }

  fun importSampleWords() {
    viewModelScope.launch {
      val report = repository.importWords("sample.csv", sampleCsv, "user.sample")
      report.bookId?.let { bookId ->
        if (settingsStore.current.wordBookId != bookId) resetStudySession()
        settingsStore.setWordBookId(bookId)
      }
      lastImportMessage.value = message("${report.message}，跳过 ${report.skipped} 条", "Imported ${report.imported} sample words; skipped ${report.skipped}")
      dictionaryQuery.value = "innovation"
      selectedTab.value = AppTab.Dictionary
      snackbar.value = message("已导入示例词库，可直接查询 innovation", "Sample dictionary imported. Try searching for innovation.")
      refreshStudyQueue()
    }
  }

  fun noteCameraCaptured(success: Boolean) {
    if (success) {
      capturedPhotoCount.value += 1
      snackbar.value =
        message(
          "已获取拍照预览 ${capturedPhotoCount.value} 次；OCR 将在后续迭代接入",
          "Captured ${capturedPhotoCount.value} camera previews. OCR will be added in a later iteration.",
        )
    } else {
      snackbar.value = message("没有获取到照片", "No photo was captured")
    }
  }

  fun dismissSnackbar() {
    snackbar.value = null
  }

  fun showMessage(message: String) {
    snackbar.value = message
  }

  fun refreshStudyQueue() {
    refreshQueueSignal.value += 1
  }

  private fun resetStudySession() {
    studySessionGeneration += 1
    studySession.value = StudySessionUiState()
  }

  private fun proofread(text: String): String {
    val suggestions = mutableListOf<String>()
    if (text.isNotBlank() && text.first().isLowerCase()) {
      suggestions += message("句首建议大写：${text.replaceFirstChar { it.uppercase() }}", "Capitalize the first letter: ${text.replaceFirstChar { it.uppercase() }}")
    }
    if (!text.trim().last().let { it == '.' || it == '?' || it == '!' }) suggestions += message("句末建议补充标点。", "Add punctuation at the end of the sentence.")
    if (Regex("\\s{2,}").containsMatchIn(text)) suggestions += message("检测到多余空格，建议压缩为单个空格。", "Replace repeated spaces with a single space.")
    if (suggestions.isEmpty()) {
      suggestions += message(
        "未发现明显格式问题。离线批改会检查大小写、标点和空格；语法深度批改将在在线服务配置后启用。",
        "No obvious formatting issues were found. Offline proofreading checks capitalization, punctuation, and spacing; deeper grammar checks require an online service.",
      )
    }
    return suggestions.joinToString("\n")
  }

  private fun dialogue(text: String): String =
    buildString {
      appendLine("You: $text")
      appendLine("English Coach: ${simpleReply(text)}")
      append(message("建议：把这句话朗读一遍，再点击发音对照。", "Tip: read the sentence aloud, then compare it with text-to-speech."))
    }

  private suspend fun simultaneous(text: String): String =
    buildString {
      appendLine(message("同传记录：$text", "Interpretation transcript: $text"))
      appendLine()
      append(repository.translateOffline(text, settingsStore.current.translationSource, settingsStore.current.translationTarget))
    }

  private fun simpleReply(text: String): String {
    val lower = text.lowercase()
    return when {
      "hello" in lower || "hi" in lower -> "Hello! What word would you like to practice today?"
      "thank" in lower -> "You're welcome. Keep practicing a little every day."
      "study" in lower || "learn" in lower -> "Let's make it concrete: choose one word, say it, and use it in a sentence."
      else -> "Good. Try making it shorter and clearer, then speak it aloud."
    }
  }

  private fun StudyOrderMode.labelText(): String =
    when (this) {
      StudyOrderMode.SEQUENTIAL -> "顺序"
      StudyOrderMode.RANDOM -> "乱序"
    }

  private fun StudyOrderMode.englishLabel(): String =
    when (this) {
      StudyOrderMode.SEQUENTIAL -> "sequential"
      StudyOrderMode.RANDOM -> "random"
    }

  private fun message(chinese: String, english: String, language: AppLanguage = settingsStore.current.appLanguage): String =
    if (language == AppLanguage.ENGLISH) english else chinese

  private companion object {
    private val sampleCsv =
      """
        word,translation,phonetic,definition,pos,tag,example
        innovation,创新；革新,/ˌɪnəˈveɪʃn/,a new idea method or device,n.,cet4;cet6,Innovation often begins with a small question.
        sustainable,可持续的,/səˈsteɪnəbl/,able to continue without causing damage,adj.,cet6,We need a sustainable study routine.
        evaluate,评估；评价,/ɪˈvæljueɪt/,to judge the value or quality of something,v.,cet4;cet6,Evaluate your progress every week.
        fluent,流利的,/ˈfluːənt/,able to speak a language easily and well,adj.,cet4,She became fluent through daily speaking practice.
        revise,复习；修改,/rɪˈvaɪz/,to study again or change something to improve it,v.,cet4,Revise difficult words before sleep.
        accuracy,准确性,/ˈækjərəsi/,the quality of being correct,n.,cet4;cet6,Accuracy improves after repeated review.
      """.trimIndent()
  }
}

class MainScreenViewModelFactory(
  private val repository: EnglishRepository,
  private val settingsStore: EnglishSettingsStore,
  private val bundledDictionaryLoader: (() -> String?)? = null,
) : ViewModelProvider.Factory {
  @Suppress("UNCHECKED_CAST")
  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    return MainScreenViewModel(repository, settingsStore, bundledDictionaryLoader) as T
  }
}
