package com.codex.english.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.codex.english.data.EnglishRepository
import com.codex.english.data.ImportReport
import com.codex.english.data.StudyGrade
import com.codex.english.data.StudyOrderMode
import com.codex.english.data.StudyStats
import com.codex.english.data.WordWithStudy
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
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
  val dailyNewGoal: Int = 90,
  val studyOrderMode: StudyOrderMode = StudyOrderMode.SEQUENTIAL,
  val capturedPhotoCount: Int = 0,
  val lastImportMessage: String = "尚未导入外部词库",
  val searchResults: List<WordWithStudy> = emptyList(),
  val history: List<String> = emptyList(),
  val notebook: List<WordWithStudy> = emptyList(),
  val studyQueue: List<WordWithStudy> = emptyList(),
  val stats: StudyStats = StudyStats(todayNew = 90, dueReview = 0, learning = 0, mastered = 0, total = 0, unseen = 0),
  val snackbar: String? = null,
  val initialized: Boolean = false,
) {
  val quoteDate: String =
    LocalDate.now().format(DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH))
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
class MainScreenViewModel(private val repository: EnglishRepository, private val bundledDictionary: String? = null) : ViewModel() {
  private val selectedTab = MutableStateFlow(AppTab.Dictionary)
  private val homeFeature = MutableStateFlow(HomeFeature.Sentence)
  private val translationMode = MutableStateFlow(TranslationMode.Translate)
  private val dictionaryQuery = MutableStateFlow("")
  private val translationText = MutableStateFlow("")
  private val translationOutput = MutableStateFlow("")
  private val notebookFilter = MutableStateFlow("")
  private val notebookNewestFirst = MutableStateFlow(true)
  private val studyPanel = MutableStateFlow(StudyPanel.Session)
  private val dailyNewGoal = MutableStateFlow(90)
  private val studyOrderMode = MutableStateFlow(StudyOrderMode.SEQUENTIAL)
  private val capturedPhotoCount = MutableStateFlow(0)
  private val lastImportMessage = MutableStateFlow("尚未导入外部词库")
  private val snackbar = MutableStateFlow<String?>(null)
  private val initialized = MutableStateFlow(false)
  private val refreshQueueSignal = MutableStateFlow(0)

  private val searchResults =
    dictionaryQuery.flatMapLatest { query ->
      repository.search(query)
    }

  private val notebook =
    combine(notebookFilter, notebookNewestFirst) { filter, newestFirst -> filter to newestFirst }
      .flatMapLatest { (filter, newestFirst) ->
        repository.notebook(filter, newestFirst)
    }

  private val studyQueue =
    combine(refreshQueueSignal, dailyNewGoal, studyOrderMode) { _, goal, orderMode -> goal to orderMode }
      .flatMapLatest { (goal, orderMode) ->
        kotlinx.coroutines.flow.flow { emit(repository.nextStudyQueue(goal, orderMode)) }
    }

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
      dailyNewGoal,
      studyOrderMode,
      capturedPhotoCount,
      lastImportMessage,
      searchResults,
      repository.history(),
      notebook,
      studyQueue,
      repository.stats(),
      snackbar,
      initialized,
    ) { values ->
      @Suppress("UNCHECKED_CAST")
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
        dailyNewGoal = values[9] as Int,
        studyOrderMode = values[10] as StudyOrderMode,
        capturedPhotoCount = values[11] as Int,
        lastImportMessage = values[12] as String,
        searchResults = values[13] as List<WordWithStudy>,
        history = values[14] as List<String>,
        notebook = values[15] as List<WordWithStudy>,
        studyQueue = values[16] as List<WordWithStudy>,
        stats = (values[17] as StudyStats).copy(todayNew = values[9] as Int),
        snackbar = values[18] as String?,
        initialized = values[19] as Boolean,
      )
    }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MainUiState())

  init {
    viewModelScope.launch {
      repository.initialize(bundledDictionary)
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

  fun toggleNotebookSort() {
    notebookNewestFirst.value = !notebookNewestFirst.value
    snackbar.value = if (notebookNewestFirst.value) "生词本已按最近添加排序" else "生词本已按字母排序"
  }

  fun changeDailyGoal(delta: Int) {
    val next = (dailyNewGoal.value + delta).coerceIn(10, 200)
    if (next == dailyNewGoal.value) {
      snackbar.value = "每日新词范围为 10 到 200"
      return
    }
    dailyNewGoal.value = next
    refreshStudyQueue()
    snackbar.value = "每日新词已调整为 $next 个"
  }

  fun resetDailyGoal() {
    dailyNewGoal.value = 90
    refreshStudyQueue()
    snackbar.value = "每日新词已恢复为 90 个"
  }

  fun selectStudyOrderMode(mode: StudyOrderMode) {
    studyOrderMode.value = mode
    refreshStudyQueue()
    snackbar.value = "学习顺序已切换为${mode.labelText()}"
  }

  fun updateDictionaryQuery(value: String) {
    dictionaryQuery.value = value
  }

  fun submitDictionaryQuery() {
    val cleaned = dictionaryQuery.value.trim()
    if (cleaned.isBlank()) {
      snackbar.value = "请输入要查询的单词或中文"
      return
    }
    viewModelScope.launch {
      repository.addHistory(cleaned)
      val matches = repository.searchOnce(cleaned, 1)
      if (matches.isEmpty()) snackbar.value = "离线词库暂未找到：$cleaned"
    }
  }

  fun updateTranslationText(value: String) {
    translationText.value = value
  }

  fun runTranslationAction() {
    val text = translationText.value.trim()
    if (text.isBlank()) {
      snackbar.value = "请输入要处理的内容"
      return
    }
    viewModelScope.launch {
      translationOutput.value =
        when (translationMode.value) {
          TranslationMode.Translate -> repository.translateOffline(text)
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
      snackbar.value = "没有识别到语音内容"
      return
    }
    when (selectedTab.value) {
      AppTab.Dictionary -> {
        dictionaryQuery.value = cleaned
        submitDictionaryQuery()
      }
      AppTab.Translate -> {
        translationText.value = cleaned
        snackbar.value = "已识别：$cleaned"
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
      if (matches.isEmpty()) snackbar.value = "离线词库暂未找到：$word"
    }
  }

  fun clearHistory() {
    viewModelScope.launch { repository.clearHistory() }
  }

  fun addToNotebook(word: String) {
    viewModelScope.launch {
      repository.addToNotebook(word)
      snackbar.value = "已加入生词本：$word"
      refreshStudyQueue()
    }
  }

  fun ignoreWord(word: String) {
    viewModelScope.launch {
      repository.ignoreWord(word)
      snackbar.value = "已忽略：$word"
      refreshStudyQueue()
    }
  }

  fun grade(word: String, grade: StudyGrade) {
    viewModelScope.launch {
      repository.grade(word, grade)
      snackbar.value = when (grade) {
        StudyGrade.FORGOT -> "已安排今天复习"
        StudyGrade.FAMILIAR -> "已安排间隔复习"
        StudyGrade.KNOWN -> "已标记掌握"
      }
      refreshStudyQueue()
    }
  }

  fun startStudy() {
    studyPanel.value = StudyPanel.Session
    selectedTab.value = AppTab.Study
    viewModelScope.launch {
      val queue = repository.nextStudyQueue(dailyNewGoal.value, studyOrderMode.value)
      refreshStudyQueue()
      snackbar.value = queue.firstOrNull()?.word?.let { "开始学习：$it" } ?: "暂无学习队列，请先导入词库"
    }
  }

  fun importWords(fileName: String?, content: String) {
    viewModelScope.launch {
      val report: ImportReport = repository.importWords(fileName, content)
      lastImportMessage.value = "${report.message}，跳过 ${report.skipped} 条"
      snackbar.value = lastImportMessage.value
      refreshStudyQueue()
    }
  }

  fun importSampleWords() {
    viewModelScope.launch {
      val report = repository.importWords("sample.csv", sampleCsv)
      lastImportMessage.value = "${report.message}，跳过 ${report.skipped} 条"
      dictionaryQuery.value = "innovation"
      selectedTab.value = AppTab.Dictionary
      snackbar.value = "已导入示例词库，可直接查询 innovation"
      refreshStudyQueue()
    }
  }

  fun noteCameraCaptured(success: Boolean) {
    if (success) {
      capturedPhotoCount.value += 1
      snackbar.value = "已获取拍照预览 ${capturedPhotoCount.value} 次；当前离线版可继续语音查词或导入词库"
    } else {
      snackbar.value = "没有获取到照片"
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

  private fun proofread(text: String): String {
    val suggestions = mutableListOf<String>()
    if (text.isNotBlank() && text.first().isLowerCase()) suggestions += "句首建议大写：${text.replaceFirstChar { it.uppercase() }}"
    if (!text.trim().last().let { it == '.' || it == '?' || it == '!' }) suggestions += "句末建议补充标点。"
    if (Regex("\\s{2,}").containsMatchIn(text)) suggestions += "检测到多余空格，建议压缩为单个空格。"
    if (suggestions.isEmpty()) suggestions += "未发现明显格式问题。离线批改会检查大小写、标点和空格；语法深度批改可后续接入 AI。"
    return suggestions.joinToString("\n")
  }

  private fun dialogue(text: String): String =
    buildString {
      appendLine("You: $text")
      appendLine("English Coach: ${simpleReply(text)}")
      append("建议：把这句话朗读一遍，再点击发音对照。")
    }

  private suspend fun simultaneous(text: String): String =
    buildString {
      appendLine("同传记录：$text")
      appendLine()
      append(repository.translateOffline(text))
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

class MainScreenViewModelFactory(private val repository: EnglishRepository, private val bundledDictionary: String? = null) : ViewModelProvider.Factory {
  @Suppress("UNCHECKED_CAST")
  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    return MainScreenViewModel(repository, bundledDictionary) as T
  }
}
